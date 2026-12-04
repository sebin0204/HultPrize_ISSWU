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

    InspectionService(
            AiClient aiClient,
            ShopLinks shopLinks,
            ProductAnalyzer productAnalyzer,
            ProfileService profileService,
            InspectionRepository inspectionRepository,
            InspectionMapper mapper) {
        this.aiClient = aiClient;
        this.shopLinks = shopLinks;
        this.productAnalyzer = productAnalyzer;
        this.profileService = profileService;
        this.inspectionRepository = inspectionRepository;
        this.mapper = mapper;
    }

    /** 상품을 수집해 분석함 (F-06). 상품명과 이미지는 수집한 값을 씀. */
    public InspectionResponse inspectUrl(User user, String url) {
        ProductAnalyzer.Entry entry = productAnalyzer.analyze(shopLinks.parse(url));
        CrawledProduct product = entry.product();
        return save(user, InspectionSource.URL, product.name(), url, product.imageUrl(), entry.analysis());
    }

    /** 이미지 전달(F-05) 전이라 빈 요청으로 분석함. 사용자가 입력한 상품명이 있으면 그것을 씀. */
    public InspectionResponse inspectCapture(User user, String productName) {
        AnalysisResult analysis = aiClient.analyze(AnalysisRequest.empty());
        String name = StringUtils.hasText(productName) ? productName : analysis.productName();
        return save(user, InspectionSource.CAPTURE, StringUtils.hasText(name) ? name : null, null, null, analysis);
    }

    @Transactional(readOnly = true)
    public InspectionResponse get(User user, long id) {
        return inspectionRepository
                .findByIdAndUserId(id, user.getId())
                .map(mapper::toResponse)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    /** AI 호출이 DB 트랜잭션을 붙잡지 않도록 분석이 끝난 뒤에 저장함. */
    private InspectionResponse save(
            User user,
            InspectionSource source,
            String productName,
            String url,
            String imageUrl,
            AnalysisResult analysis) {
        Judge.Result judged = Judge.judge(profileService.getWeights(user), analysis);
        Inspection saved = inspectionRepository.save(
                mapper.toEntity(user, source, productName, url, imageUrl, analysis, judged));
        return mapper.toResponse(saved);
    }
}
