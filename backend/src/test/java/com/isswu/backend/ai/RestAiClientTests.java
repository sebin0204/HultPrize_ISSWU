package com.isswu.backend.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.DocumentExamples;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.config.AiProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import com.isswu.backend.code.GarmentType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.client.RestClient;

class RestAiClientTests {

    private static final AnalysisRequest REQUEST = new AnalysisRequest("상품명: 니트", List.of(), List.of("까슬해요"));
    private static final AnalysisRequest IMAGE_REQUEST = new AnalysisRequest("", List.of("aW1n"), List.of());

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger requests = new AtomicInteger();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedUpgrade = new AtomicReference<>();
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private volatile int status = 200;
    private volatile String response = "";
    private volatile long delayMillis;
    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(executor);
        server.createContext("/", exchange -> {
            requests.incrementAndGet();
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            receivedUpgrade.set(exchange.getRequestHeaders().getFirst("Upgrade"));
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    @Test
    void sendsRequestAndReadsResponseAsInDocument() throws Exception {
        response = DocumentExamples.apiExample("2-2").toString();

        AnalysisResult result = client(Duration.ofSeconds(5)).analyze(REQUEST);

        assertThat(objectMapper.readTree(receivedBody.get())).isEqualTo(objectMapper.readTree(
                "{\"productText\":\"상품명: 니트\",\"images\":[],\"reviews\":[\"까슬해요\"]}"));
        assertThat(receivedUpgrade.get()).isNull();
        assertThat(objectMapper.readTree(objectMapper.writeValueAsString(result)))
                .isEqualTo(DocumentExamples.apiExample("2-2"));
    }

    @Test
    void dropsUnknownCodesAndNormalizesScores() {
        response = """
                {"productName":"","unknownField":1,
                 "materials":[{"code":"SILK","percent":10},{"code":"WOOL","percent":30},{"code":"NYLON"}],
                 "detected":[{"code":"SILK","source":"REVIEW","evidence":"a"},
                             {"code":"WOOL","source":"GUESS","evidence":"b"},
                             {"code":"WOOL","source":"REVIEW","evidence":" "},
                             {"code":"WOOL","source":"REVIEW","evidence":"까슬해요"}],
                 "axisScores":{"ROUGHNESS":9,"HEAT":-1,"TAG":3,"SMELL":5}}
                """;

        AnalysisResult result = client(Duration.ofSeconds(5)).analyze(REQUEST);

        // 이름 없는 모르는 코드는 버리고, 비율 없는 소재는 남김
        assertThat(result.materials()).containsExactly(
                new AnalysisResult.Material(TriggerCode.WOOL, "울", 30),
                new AnalysisResult.Material(TriggerCode.NYLON, "나일론", null));
        assertThat(result.productName()).isNull();
        assertThat(result.category()).isNull();
        assertThat(result.detected()).containsExactly(
                new AnalysisResult.Detection(TriggerCode.WOOL, EvidenceSource.REVIEW, "까슬해요"));
        assertThat(result.axisScores())
                .containsEntry(AxisCode.ROUGHNESS, 5)
                .containsEntry(AxisCode.HEAT, 0)
                .containsEntry(AxisCode.TAG, 3)
                .containsEntry(AxisCode.SEAM, 0)
                .hasSize(AxisCode.values().length);
    }

    @Test
    void keepsMaterialsWithoutCodeOrPercent() {
        response = """
                {"productName":null,"category":"니트",
                 "materials":[{"code":null,"name":"면","percent":null},
                              {"code":"SILK","name":"실크","percent":20}],
                 "detected":[],"axisScores":{}}
                """;

        AnalysisResult result = client(Duration.ofSeconds(5)).analyze(REQUEST);

        assertThat(result.productName()).isNull();
        assertThat(result.category()).isEqualTo("니트");
        assertThat(result.materials()).containsExactly(
                new AnalysisResult.Material(null, "면", null),
                new AnalysisResult.Material(null, "실크", 20));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "400 | {\"code\":\"INVALID_INPUT\"}",
        "500 | error",
        "502 | {\"code\":\"ANALYSIS_FAILED\"}",
        "200 | not json",
        "200 | {}",
        "200 | {\"materials\":[],\"detected\":[]}"
    })
    void failsOnceOnBadResponse(int badStatus, String body) {
        status = badStatus;
        response = body;

        assertAnalysisFailed(client(Duration.ofSeconds(5)));
        assertThat(requests).hasValue(1);
    }

    @Test
    void failsWhenResponseIsTooSlow() {
        delayMillis = 3000;
        long started = System.nanoTime();

        assertAnalysisFailed(client(Duration.ofMillis(300)));
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(2));
    }

    @Test
    void failsWhenServiceIsDown() {
        RestAiClient client = client(Duration.ofSeconds(5));
        server.stop(0);

        assertAnalysisFailed(client);
        assertThat(client.isHealthy()).isFalse();
    }

    @Test
    void checksHealth() {
        response = "{\"status\":\"ok\"}";
        RestAiClient client = client(Duration.ofSeconds(5));

        assertThat(client.isHealthy()).isTrue();
        status = 503;
        assertThat(client.isHealthy()).isFalse();
    }

    @Test
    void waitsLongerForImages() throws Exception {
        response = DocumentExamples.apiExample("2-2").toString();
        delayMillis = 1000;
        RestAiClient client = client(Duration.ofMillis(300));

        assertThat(client.analyze(new AnalysisRequest("", List.of("aW1n"), List.of())).materials()).hasSize(3);
        assertAnalysisFailed(client);
    }

    @Test
    void asksForNewCaptureWhenAiRejectsImages() {
        status = 400;
        response = "{\"code\":\"INVALID_INPUT\",\"message\":\"분석할 내용이 없어요.\"}";

        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).analyze(IMAGE_REQUEST))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.code()).isEqualTo(ErrorCode.INVALID_INPUT);
                    assertThat(e.getMessage()).isEqualTo("옷 상품 정보나 후기가 보이는 화면을 올려 주세요");
                });
        assertThat(requests).hasValue(1);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "400 | not json",
        "400 | {\"code\":\"OTHER\"}",
        "422 | {\"code\":\"INVALID_INPUT\"}",
        "502 | {\"code\":\"ANALYSIS_FAILED\"}"
    })
    void failsImageAnalysisOnOtherErrors(int badStatus, String body) {
        status = badStatus;
        response = body;

        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).analyze(IMAGE_REQUEST))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.ANALYSIS_FAILED));
    }

    @Test
    void leavesDiscomfortUnclassifiedWhenAiIsDown() {
        AiProperties down = new AiProperties(
                "http://127.0.0.1:1", Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(1),
                Duration.ofSeconds(1), Duration.ofSeconds(1), "test");

        assertThat(new RestAiClient(RestClient.builder(), down).classifyDiscomfort("실밥")).isEmpty();
        assertThat(new RestAiClient(RestClient.builder(), down).classifyGarment("니트")).isEmpty();
    }

    @Test
    void classifiesGarmentAsInDocument() throws Exception {
        response = "{\"garmentType\":\"KNIT\"}";

        assertThat(client(Duration.ofSeconds(5)).classifyGarment("  " + "가".repeat(250) + " "))
                .contains(GarmentType.KNIT);
        // 이름은 앞 200자만 보냄
        assertThat(objectMapper.readTree(receivedBody.get()).get("name").asText()).isEqualTo("가".repeat(200));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "200 | {\"garmentType\":null}",
        "200 | {\"garmentType\":\"HAT\"}",
        "200 | not json",
        "404 | {\"detail\":\"Not Found\"}",
        "502 | {\"code\":\"ANALYSIS_FAILED\"}"
    })
    void leavesGarmentEmptyWhenAiGivesNone(int aiStatus, String body) {
        status = aiStatus;
        response = body;

        assertThat(client(Duration.ofSeconds(5)).classifyGarment("니트")).isEmpty();
    }

    @Test
    void leavesGarmentEmptyWhenAiIsTooSlow() {
        response = "{\"garmentType\":\"KNIT\"}";
        delayMillis = 2_000;

        assertThat(client(Duration.ofMillis(200)).classifyGarment("니트")).isEmpty();
    }

    private RestAiClient client(Duration timeout) {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        return new RestAiClient(RestClient.builder(), new AiProperties(baseUrl, Duration.ofSeconds(1), timeout, Duration.ofSeconds(10), timeout, timeout, "test"));
    }

    private static void assertAnalysisFailed(RestAiClient client) {
        assertThatThrownBy(() -> client.analyze(REQUEST))
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.code()).isEqualTo(ErrorCode.ANALYSIS_FAILED));
    }
}
