package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.DocumentExamples;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** 실제 AI 클라이언트로 가짜 AI 서버를 불러 직접 입력 분류를 확인함 (docs/api.md 2-4). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WearReviewClassifyTests {

    private static final HttpServer AI = startAi();

    private static volatile int status;
    private static volatile String response;
    private static volatile long delayMillis;
    private static volatile String received;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void fakeAi(DynamicPropertyRegistry registry) {
        registry.add("app.ai.base-url", () -> "http://127.0.0.1:" + AI.getAddress().getPort());
        registry.add("app.ai.classify-timeout", () -> "500ms");
    }

    private static HttpServer startAi() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            String analysis = DocumentExamples.apiExample("2-2").toString();
            server.createContext("/analyze", exchange -> {
                exchange.getRequestBody().readAllBytes();
                byte[] bytes = analysis.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.createContext("/classify-discomfort", exchange -> {
                received = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.setExecutor(Executors.newCachedThreadPool());
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopAi() {
        AI.stop(0);
    }

    @BeforeEach
    void answerWithCode() {
        status = 200;
        response = "{\"code\":\"THICK_SEAM\"}";
        delayMillis = 0;
        received = null;
    }

    @Test
    void storesCodeFromAi() throws Exception {
        assertThat(reviewAndReadOtherCode()).isEqualTo("THICK_SEAM");
        assertThat(objectMapper.readTree(received))
                .isEqualTo(objectMapper.readTree("{\"text\":\"소매 끝 실밥\"}"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "200 | {\"code\":null}",
        "200 | {\"code\":\"WOOL\"}",
        "200 | {\"code\":\"ITCHY\"}",
        "200 | not json",
        "404 | {\"detail\":\"Not Found\"}",
        "502 | {\"code\":\"ANALYSIS_FAILED\"}"
    })
    void savesReviewWithoutCodeWhenAiGivesNone(int aiStatus, String body) throws Exception {
        status = aiStatus;
        response = body;

        assertThat(reviewAndReadOtherCode()).isNull();
    }

    @Test
    void savesReviewWithoutCodeWhenAiIsTooSlow() throws Exception {
        delayMillis = 2_000;

        assertThat(reviewAndReadOtherCode()).isNull();
    }

    /** 직접 입력만 있는 후기를 남기고 저장된 other_code를 돌려줌. */
    private String reviewAndReadOtherCode() throws Exception {
        UUID guest = UUID.randomUUID();
        MockMultipartFile image = new MockMultipartFile(
                "images", "label.png", MediaType.IMAGE_PNG_VALUE,
                new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
        long id = objectMapper.readTree(mockMvc.perform(multipart("/api/inspections/capture")
                                .file(image)
                                .header("X-Guest-Id", guest.toString()))
                        .andExpect(status().isCreated())
                        .andReturn()
                        .getResponse()
                        .getContentAsString(StandardCharsets.UTF_8))
                .get("inspectionId")
                .asLong();

        mockMvc.perform(post("/api/inspections/" + id + "/wear-review")
                        .header("X-Guest-Id", guest.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feeling\":\"UNCOMFORTABLE\",\"otherText\":\"소매 끝 실밥\"}"))
                .andExpect(status().isCreated());

        return jdbcTemplate.queryForObject(
                "select other_code from wear_reviews where inspection_id = ?", String.class, id);
    }
}
