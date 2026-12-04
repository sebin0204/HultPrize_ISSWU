package com.isswu.backend.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 브라우저에서 API를 호출할 수 있는 FE 주소 목록. */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
