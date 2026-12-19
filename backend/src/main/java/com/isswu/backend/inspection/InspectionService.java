package com.isswu.backend.inspection;

import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisRequest;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.crawl.CrawledProduct;
import com.isswu.backend.crawl.ProductLink;
import com.isswu.backend.crawl.ShopLinks;
import com.isswu.backend.profile.ProfileService;
import com.isswu.backend.user.User;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class InspectionService {

    private final AiClient aiClient;
    private final ShopLinks shopLinks;
    private final ProductAnalyzer productAnalyzer;
    private final ProfileService profileService;
    private final InspectionRepository inspectionRepository;
    private final InspectionMapper mapper;
    private final WearReviewRepository wearReviewRepository;
    private final TransactionTemplate transaction;
    private final SharedReviewService sharedReviewService;
    private final GarmentClassifier garmentClassifier;

    InspectionService(
            AiClient aiClient,
            ShopLinks shopLinks,
            ProductAnalyzer productAnalyzer,
            ProfileService profileService,
            InspectionRepository inspectionRepository,
            InspectionMapper mapper,
            WearReviewRepository wearReviewRepository,
            PlatformTransactionManager transactionManager,
            SharedReviewService sharedReviewService,
            GarmentClassifier garmentClassifier) {
        this.aiClient = aiClient;
        this.shopLinks = shopLinks;
        this.productAnalyzer = productAnalyzer;
        this.profileService = profileService;
        this.inspectionRepository = inspectionRepository;
        this.mapper = mapper;
        this.wearReviewRepository = wearReviewRepository;
        this.transaction = new TransactionTemplate(transactionManager);
        this.sharedReviewService = sharedReviewService;
        this.garmentClassifier = garmentClassifier;
    }

    /** 상품을 수집해 분석함 (F-06). 상품명과 이미지는 수집한 값을 씀. */
    public InspectionResponse inspectUrl(User user, String url) {
        ProductLink link = shopLinks.parse(url);
        // 단축 링크는 상품을 구분할 수 없어 저장하지 않고, 상품번호로 만든 기본 링크를 저장함
        String savedUrl = ShopLinks.isShortLink(url) ? link.canonicalUrl() : url;
        ProductAnalyzer.Entry entry = productAnalyzer.analyze(link);
        CrawledProduct product = entry.product();
        garmentClassifier.classifyIfMissing(link, product.name());
        // 캐시를 재사용해도 수집한 리뷰가 함께 저장돼 있어 같은 수가 나옴
        return save(
                user,
                InspectionSource.URL,
                product.name(),
                savedUrl,
                product.imageUrl(),
                product.reviews().size(),
                entry.analysis(),
                link);
    }

    /**
     * 캡처 이미지를 분석함 (F-05).
     *
     * @param images base64 이미지
     */
    public InspectionResponse inspectCapture(User user, List<String> images, String productName) {
        AnalysisResult analysis = aiClient.analyze(new AnalysisRequest("", images, List.of()));
        String name = CaptureProductName.decide(productName, analysis);
        return save(user, InspectionSource.CAPTURE, name, null, null, null, analysis, null);
    }

    @Transactional(readOnly = true)
    public InspectionResponse get(User user, long id) {
        Inspection inspection = findOwn(user, id);
        return mapper.toResponse(
                inspection,
                wearReviewRepository.findByInspectionId(id).orElse(null),
                sharedReviewService.resultSection(user, inspection));
    }

    /** 내 검사 기록 (F-15). */
    @Transactional(readOnly = true)
    public InspectionListResponse list(User user) {
        Set<Long> reviewed = wearReviewRepository.findReviewedInspectionIds(user.getId());
        return new InspectionListResponse(inspectionRepository.findHistory(user.getId()).stream()
                .map(inspection -> mapper.toListEntry(inspection, reviewed.contains(inspection.getId())))
                .toList());
    }

    /** 구매 표시 (F-16). 알림은 FE가 기록 화면에서 처리하므로 표시만 저장함. */
    @Transactional
    public void markPurchased(User user, long id) {
        // 같은 때에 다시 검사해 덮어쓰는 것을 막음
        profileService.lock(user);
        findOwn(user, id).markPurchased();
    }

    /** 검사 기록 하나를 착용 후기까지 완전히 지움 (api.md 1-5). weight와 분석 캐시는 그대로 둠. */
    @Transactional
    public void delete(User user, long id) {
        profileService.lock(user);
        Inspection inspection = findOwn(user, id);
        wearReviewRepository.findByInspectionId(id).ifPresent(wearReviewRepository::delete);
        inspectionRepository.delete(inspection);
    }

    /** 다른 사용자의 검사는 없는 것으로 봄. */
    private Inspection findOwn(User user, long id) {
        return inspectionRepository
                .findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    /** AI 호출이 DB 트랜잭션을 붙잡지 않도록 분석이 끝난 뒤에 저장함. */
    private InspectionResponse save(
            User user,
            InspectionSource source,
            String productName,
            String url,
            String imageUrl,
            Integer reviewCount,
            AnalysisResult analysis,
            ProductLink link) {
        return transaction.execute(status -> {
            // 덮어쓸 기록을 고르는 동안 같은 사용자의 구매 표시, 후기, 삭제, 다른 검사를 기다리게 함
            profileService.lock(user);
            Judge.Result judged = Judge.judge(profileService.getWeights(user), analysis, source, reviewCount);
            Inspection fresh =
                    mapper.toEntity(user, source, productName, url, imageUrl, reviewCount, analysis, judged);
            Inspection saved = link == null ? inspectionRepository.save(fresh) : saveOrOverwrite(user, link, fresh);
            // 새로 만든 검사에는 후기가 없고, 후기가 있는 기록을 덮어썼으면 그 후기가 그대로 있음 (api.md 1-2)
            return mapper.toResponse(
                    saved,
                    wearReviewRepository.findByInspectionId(saved.getId()).orElse(null),
                    sharedReviewService.resultSection(user, saved));
        });
    }

    /**
     * 같은 상품의 기록이 있으면 구매 표시나 후기와 상관없이 가장 최근 것을 덮어쓰고, 없으면 새로 만듦 (api.md 1-2).
     * 구매 표시, 후기, 후기의 공유 상태는 기록에 그대로 남음.
     */
    private Inspection saveOrOverwrite(User user, ProductLink link, Inspection fresh) {
        return inspectionRepository.findBySource(user.getId(), InspectionSource.URL).stream()
                .filter(inspection -> isSameProduct(inspection.getProductUrl(), link))
                .findFirst()
                .map(inspection -> {
                    inspection.overwriteWith(fresh);
                    return inspection;
                })
                .orElseGet(() -> inspectionRepository.save(fresh));
    }

    /** 저장된 링크는 사용자가 넣은 글자 그대로라 상품 번호로 비교함. */
    private boolean isSameProduct(String savedUrl, ProductLink link) {
        try {
            return shopLinks.parse(savedUrl).equals(link);
        } catch (ApiException e) {
            return false; // 지원 쇼핑몰 설정이 바뀌어 읽지 못하는 예전 링크
        }
    }
}
