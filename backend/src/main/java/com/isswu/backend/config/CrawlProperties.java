package com.isswu.backend.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 링크 수집 설정. 지원 도메인 목록은 비어 있을 수 있음. */
@ConfigurationProperties(prefix = "app.crawl")
public record CrawlProperties(List<String> supportedDomains) {

    public CrawlProperties {
        supportedDomains = supportedDomains == null ? List.of() : List.copyOf(supportedDomains);
    }
}
