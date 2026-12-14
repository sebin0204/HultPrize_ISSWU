package com.isswu.backend.inspection;

import com.isswu.backend.ai.AiClient;
import com.isswu.backend.crawl.ProductLink;
import com.isswu.backend.crawl.ShopLinks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/** 링크 검사 때 상품의 옷 종류를 한 번만 분류해 둠 (docs/api.md 2-5). 실패해도 검사에는 영향이 없음. */
@Component
class GarmentClassifier {

    private static final Logger log = LoggerFactory.getLogger(GarmentClassifier.class);

    private final AiClient aiClient;
    private final ProductGarmentRepository repository;

    GarmentClassifier(AiClient aiClient, ProductGarmentRepository repository) {
        this.aiClient = aiClient;
        this.repository = repository;
    }

    void classifyIfMissing(ProductLink link, String productName) {
        try {
            if (!StringUtils.hasText(productName)
                    || repository.existsByShopAndProductNo(ShopLinks.SHOP_29CM, link.productId())) {
                return;
            }
            aiClient.classifyGarment(productName)
                    .ifPresent(type -> repository.save(
                            new ProductGarment(ShopLinks.SHOP_29CM, link.productId(), type)));
        } catch (RuntimeException e) {
            // 같은 상품이 동시에 저장된 경우 등. 다음 링크 검사 때 다시 확인함
            log.warn("옷 종류 저장 실패: {}", e.getClass().getSimpleName());
        }
    }
}
