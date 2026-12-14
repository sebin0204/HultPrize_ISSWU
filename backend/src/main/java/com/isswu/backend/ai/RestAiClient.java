package com.isswu.backend.ai;

import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.AiProperties;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * AI 분석 서비스 호출 (docs/api.md 2절). 재시도하지 않으며 실패는 ANALYSIS_FAILED임.
 * 다만 이미지를 보낸 요청에 AI가 INVALID_INPUT을 주면 캡처를 다시 올려 달라는 INVALID_INPUT으로 응답함.
 */
@Component
public class RestAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(RestAiClient.class);
    private static final int MAX_GARMENT_NAME = 200;
    private static final Duration HEALTH_TIMEOUT = Duration.ofSeconds(3);

    private final RestClient analyzeClient;
    private final RestClient imageAnalyzeClient;
    private final RestClient healthClient;
    private final RestClient classifyClient;
    private final RestClient garmentClient;
    private final String cacheVersion;

    public RestAiClient(RestClient.Builder builder, AiProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                // 기본값(HTTP/2)은 평문 연결에서 업그레이드를 시도하는데 uvicorn이 이때 본문을 읽지 못할 수 있음
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        this.analyzeClient = client(builder, httpClient, properties.baseUrl(), properties.timeout());
        this.imageAnalyzeClient = client(builder, httpClient, properties.baseUrl(), properties.imageTimeout());
        this.healthClient = client(builder, httpClient, properties.baseUrl(), HEALTH_TIMEOUT);
        this.classifyClient = client(builder, httpClient, properties.baseUrl(), properties.classifyTimeout());
        this.garmentClient = client(builder, httpClient, properties.baseUrl(), properties.garmentTimeout());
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
            // 이미지가 있으면 AI가 글자를 옮기는 호출을 한 번 더 해서 더 오래 걸림
            RestClient client = request.images().isEmpty() ? analyzeClient : imageAnalyzeClient;
            AiResponse response = client.post()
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
            if (!request.images().isEmpty() && isInvalidInput(e)) {
                throw new ApiException(ErrorCode.INVALID_INPUT, UNREADABLE_CAPTURE_MESSAGE);
            }
        } catch (RestClientException e) {
            log.warn("AI 분석 실패: {}", e.getMostSpecificCause().getClass().getSimpleName());
        }
        throw new ApiException(ErrorCode.ANALYSIS_FAILED);
    }

    @Override
    public Optional<TriggerCode> classifyDiscomfort(String text) {
        try {
            Classification response = classifyClient.post()
                    .uri("/classify-discomfort")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("text", text))
                    .retrieve()
                    .body(Classification.class);
            return response == null ? Optional.empty() : discomfortCode(response.code());
        } catch (RestClientResponseException e) {
            log.warn("후기 분류 실패: HTTP {}", e.getStatusCode().value());
        } catch (RuntimeException e) {
            // 분류에 실패해도 후기는 저장해야 함. 메시지에는 입력이 섞일 수 있어 종류만 남김
            log.warn("후기 분류 실패: {}", e.getClass().getSimpleName());
        }
        return Optional.empty();
    }

    @Override
    public Optional<GarmentType> classifyGarment(String productName) {
        try {
            Garment response = garmentClient.post()
                    .uri("/classify-garment")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("name", limit(productName.strip(), MAX_GARMENT_NAME)))
                    .retrieve()
                    .body(Garment.class);
            return response == null ? Optional.empty() : garmentType(response.garmentType());
        } catch (RestClientResponseException e) {
            log.warn("옷 종류 분류 실패: HTTP {}", e.getStatusCode().value());
        } catch (RuntimeException e) {
            log.warn("옷 종류 분류 실패: {}", e.getClass().getSimpleName());
        }
        return Optional.empty();
    }

    /** 글자 수는 코드 포인트로 셈. */
    private static String limit(String text, int length) {
        return text.codePointCount(0, text.length()) <= length
                ? text
                : text.substring(0, text.offsetByCodePoints(0, length));
    }

    private static Optional<GarmentType> garmentType(String code) {
        return Arrays.stream(GarmentType.values()).filter(value -> value.name().equals(code)).findFirst();
    }

    private record Garment(String garmentType) {
    }

    /** 불편 항목이 아닌 값(소재 코드, 모르는 코드)은 버림. */
    private static Optional<TriggerCode> discomfortCode(String code) {
        return Arrays.stream(TriggerCode.values())
                .filter(value -> value.type() != TriggerType.MATERIAL && value.name().equals(code))
                .findFirst();
    }

    private record Classification(String code) {
    }

    private static boolean isInvalidInput(RestClientResponseException e) {
        if (e.getStatusCode().value() != 400) {
            return false;
        }
        try {
            AiError error = e.getResponseBodyAs(AiError.class);
            return error != null && ErrorCode.INVALID_INPUT.name().equals(error.code());
        } catch (RestClientException | IllegalStateException unreadable) {
            return false;
        }
    }

    private record AiError(String code) {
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
