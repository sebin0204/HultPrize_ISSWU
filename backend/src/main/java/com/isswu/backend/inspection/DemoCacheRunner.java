package com.isswu.backend.inspection;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.config.CrawlProperties;
import com.isswu.backend.crawl.ShopLinks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 시연 상품을 서버 시작 때 미리 캐싱함. 이미 캐시에 있는 상품은 요청하지 않음. */
@Component
@Order(1)
@ConditionalOnProperty(name = "app.crawl.precache-on-start", havingValue = "true")
class DemoCacheRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoCacheRunner.class);

    private final CrawlProperties properties;
    private final ShopLinks shopLinks;
    private final ProductAnalyzer analyzer;

    DemoCacheRunner(CrawlProperties properties, ShopLinks shopLinks, ProductAnalyzer analyzer) {
        this.properties = properties;
        this.shopLinks = shopLinks;
        this.analyzer = analyzer;
    }

    @Override
    public void run(ApplicationArguments args) {
        for (String url : properties.demoProductUrls()) {
            try {
                analyzer.analyze(shopLinks.parse(url));
                log.info("시연 상품 캐시 준비: {}", url);
            } catch (ApiException e) {
                // 쇼핑몰에서 차단됐거나 AI 서비스가 실패했으므로 남은 상품은 요청하지 않음
                log.warn("시연 상품 캐싱 중단: {} {}", e.code(), url);
                return;
            }
        }
    }
}
