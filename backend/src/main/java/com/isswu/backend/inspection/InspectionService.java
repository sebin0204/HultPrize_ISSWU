package com.isswu.backend.inspection;

import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisRequest;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.crawl.CrawledProduct;
import com.isswu.backend.crawl.ShopLinks;
import com.isswu.backend.profile.ProfileService;
import com.isswu.backend.user.User;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class InspectionService {

    private final AiClient aiClient;
    private final ShopLinks shopLinks;
    private final ProductAnalyzer productAnalyzer;
    private final ProfileService profileService;
    private final InspectionRepository inspectionRepository;
    private final InspectionMapper mapper;
    private final WearReviewRepository wearReviewRepository;

    InspectionService(
            AiClient aiClient,
            ShopLinks shopLinks,
            ProductAnalyzer productAnalyzer,
            ProfileService profileService,
            InspectionRepository inspectionRepository,
            InspectionMapper mapper,
            WearReviewRepository wearReviewRepository) {
        this.aiClient = aiClient;
        this.shopLinks = shopLinks;
        this.productAnalyzer = productAnalyzer;
        this.profileService = profileService;
        this.inspectionRepository = inspectionRepository;
        this.mapper = mapper;
        this.wearReviewRepository = wearReviewRepository;
    }

    /** 상품을 수집해 분석함 (F-06). 상품명과 이미지는 수집한 값을 씀. */
    public InspectionResponse inspectUrl(User user, String url) {
        ProductAnalyzer.Entry entry = productAnalyzer.analyze(shopLinks.parse(url));
        CrawledProduct product = entry.product();
        // 캐시를 재사용해도 수집한 리뷰가 함께 저장돼 있어 같은 수가 나옴
        return save(
                user,
                InspectionSource.URL,
                product.name(),
                url,
                product.imageUrl(),
                product.reviews().size(),
                entry.analysis());
    }

    /**
     * 캡처 이미지를 분석함 (F-05).
     *
     * @param images base64 이미지
     */
    public InspectionResponse inspectCapture(User user, List<String> images, String productName) {
        AnalysisResult analysis = aiClient.analyze(new AnalysisRequest("", images, List.of()));
        if (isUnreadable(analysis)) {
            throw new ApiException(ErrorCode.INVALID_INPUT, AiClient.UNREADABLE_CAPTURE_MESSAGE);
        }
        String name = CaptureProductName.decide(productName, analysis);
        return save(user, InspectionSource.CAPTURE, name, null, null, null, analysis);
    }

    /**
     * 아무것도 읽지 못한 캡처가 "전부 안심"으로 보이지 않게 막음. AI가 글자를 못 읽었을 때 400을 주기 전까지의 임시 기준임.
     */
    private static boolean isUnreadable(AnalysisResult analysis) {
        return !StringUtils.hasText(analysis.productName())
                && !StringUtils.hasText(analysis.category())
                && analysis.materials().isEmpty()
                && analysis.detected().isEmpty();
    }

    @Transactional(readOnly = true)
    public InspectionResponse get(User user, long id) {
        return mapper.toResponse(findOwn(user, id));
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
        findOwn(user, id).markPurchased();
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
            AnalysisResult analysis) {
        Judge.Result judged = Judge.judge(profileService.getWeights(user), analysis);
        Inspection saved = inspectionRepository.save(
                mapper.toEntity(user, source, productName, url, imageUrl, reviewCount, analysis, judged));
        return mapper.toResponse(saved);
    }
}
