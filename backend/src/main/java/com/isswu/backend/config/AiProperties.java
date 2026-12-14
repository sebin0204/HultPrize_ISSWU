package com.isswu.backend.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 분석 서비스 설정.
 *
 * @param timeout 글만 보내는 분석(링크 검사)의 응답을 기다리는 시간
 * @param imageTimeout 이미지를 보내는 분석(캡처 검사)의 응답을 기다리는 시간
 * @param classifyTimeout 착용 후기 직접 입력 분류의 응답을 기다리는 시간
 * @param garmentTimeout 옷 종류 분류의 응답을 기다리는 시간
 * @param cacheVersion 캐시한 분석의 식별값. 바꾸면 저장해 둔 수집 내용으로 다시 분석함
 */
@ConfigurationProperties(prefix = "app.ai")
public record AiProperties(String baseUrl, Duration connectTimeout, Duration timeout, Duration imageTimeout,
        Duration classifyTimeout, Duration garmentTimeout, String cacheVersion) {
}
