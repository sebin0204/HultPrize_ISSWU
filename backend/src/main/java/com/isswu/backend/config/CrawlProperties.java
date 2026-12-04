package com.isswu.backend.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 링크 수집 설정.
 *
 * @param supportedDomains 지원 쇼핑몰 도메인. 비어 있으면 모든 링크가 UNSUPPORTED_SHOP임
 * @param demoProductUrls 시연 상품 링크. 서버를 시작할 때 미리 캐싱할 대상
 */
@ConfigurationProperties(prefix = "app.crawl")
public record CrawlProperties(List<String> supportedDomains, List<String> demoProductUrls) {

    public CrawlProperties {
        supportedDomains = supportedDomains == null ? List.of() : List.copyOf(supportedDomains);
        demoProductUrls = demoProductUrls == null ? List.of() : List.copyOf(demoProductUrls);
    }
}
