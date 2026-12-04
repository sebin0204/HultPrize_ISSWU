package com.isswu.backend.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 분석 서비스 설정.
 *
 * @param timeout 분석 응답을 기다리는 시간
 * @param cacheVersion 캐시한 분석의 식별값. 바꾸면 저장해 둔 수집 내용으로 다시 분석함
 */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(String baseUrl, Duration connectTimeout, Duration timeout, String cacheVersion) {
}
