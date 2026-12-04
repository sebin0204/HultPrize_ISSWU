package com.isswu.backend.ai;

import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.AiProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** AI 분석 서비스 호출 (docs/api.md 2절). 실패는 모두 ANALYSIS_FAILED이며 재시도하지 않음. */
@Component
public class RestAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(RestAiClient.class);
    private static final Duration HEALTH_TIMEOUT = Duration.ofSeconds(3);

    private final RestClient analyzeClient;
    private final RestClient healthClient;
    private final String cacheVersion;

    public RestAiClient(RestClient.Builder builder, AiProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                // 기본값(HTTP/2)은 평문 연결에서 업그레이드를 시도하는데 uvicorn이 이때 본문을 읽지 못할 수 있음
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        this.analyzeClient = client(builder, httpClient, properties.baseUrl(), properties.timeout());
        this.healthClient = client(builder, httpClient, properties.baseUrl(), HEALTH_TIMEOUT);
        this.cacheVersion = properties.cacheVersion();
    }

    private static RestClient client(RestClient.Builder builder, HttpClient httpClient, String baseUrl, Duration timeout) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(timeout);
        return builder.clone().baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public AnalysisResult analyze(AnalysisRequest request) {
        try {
            AiResponse response = analyzeClient.post()
                    .uri("/analyze")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiResponse.class);
            if (response != null && response.isComplete()) {
                return response.toResult();
            }
            log.warn("AI 분석 실패: 응답에 필요한 값이 없음");
        } catch (RestClientResponseException e) {
            // 응답 본문에는 입력이 섞일 수 있어 상태 코드만 남김
            log.warn("AI 분석 실패: HTTP {}", e.getStatusCode().value());
        } catch (RestClientException e) {
            log.warn("AI 분석 실패: {}", e.getMostSpecificCause().getClass().getSimpleName());
        }
        throw new ApiException(ErrorCode.ANALYSIS_FAILED);
    }

    @Override
    public String version() {
        return cacheVersion;
    }

    /** {@code GET /health}가 성공하면 true. */
    boolean isHealthy() {
        try {
            healthClient.get().uri("/health").retrieve().toBodilessEntity();
            return true;
        } catch (RestClientException e) {
            return false;
        }
    }
}
