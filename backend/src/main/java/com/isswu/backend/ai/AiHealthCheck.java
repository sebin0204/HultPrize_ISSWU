package com.isswu.backend.ai;

import com.isswu.backend.config.AiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 서버를 시작할 때 AI 분석 서비스에 연결되는지 로그로 알림. 연결되지 않아도 서버는 시작함. */
@Component
@Order(0)
@ConditionalOnProperty(name = "app.ai.health-check-on-start", havingValue = "true")
class AiHealthCheck implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AiHealthCheck.class);

    private final RestAiClient client;
    private final AiProperties properties;

    AiHealthCheck(RestAiClient client, AiProperties properties) {
        this.client = client;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (client.isHealthy()) {
            log.info("AI 분석 서비스 연결 확인: {}", properties.baseUrl());
        } else {
            log.warn("AI 분석 서비스에 연결할 수 없음: {}", properties.baseUrl());
        }
    }
}
