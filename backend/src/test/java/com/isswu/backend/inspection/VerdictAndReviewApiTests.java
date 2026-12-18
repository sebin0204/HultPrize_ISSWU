package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.MockAiClient;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.crawl.Cm29Fixtures;
import com.isswu.backend.crawl.PageFetcher;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 확인 불가 판정(docs/api.md 1-4), 후기 작성 시 구매 완료와 후기 글(1-7). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(VerdictAndReviewApiTests.MockAi.class)
class VerdictAndReviewApiTests {

    @TestConfiguration
    static class MockAi {

        @Bean
        @Primary
        AiClient mockAiClient() {
            return spy(new MockAiClient());
        }
    }

    private static final MockMultipartFile IMAGE = new MockMultipartFile(
            "images", "label.png", MediaType.IMAGE_PNG_VALUE,
            new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
    private static final String UNREADABLE_MATERIAL = "소재 정보를 찾지 못했어요";
    private static final String NO_REVIEWS = "리뷰가 없어 확인하지 못했어요";
    private static final String CAPTURE_SENSATION = "캡처에서 관련 언급을 찾지 못했어요";
    private static final String CAPTURE_STRUCTURE = "캡처에서 관련 내용을 찾지 못했어요";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private PageFetcher fetcher;

    @Autowired
    private AiClient aiClient;

    @BeforeEach
    void resetMocks() {
        org.mockito.Mockito.reset(aiClient);
        jdbcTemplate.update("delete from analysis_cache");
    }

    @Test
    void marksUnreadItemsUnknownForCapture() throws Exception {
        UUID guest = guestWithProfile("[\"WOOL\",\"NECK_TAG\",\"STATIC\"]");
        analysis(List.of(), List.of(new AnalysisResult.Detection(
                TriggerCode.NECK_TAG, EvidenceSource.PRODUCT, "목 뒤 봉제 라벨")));

        JsonNode result = capture(guest);

        assertThat(verdicts(result)).containsExactly("NECK_TAG:CAUTION", "WOOL:UNKNOWN", "STATIC:UNKNOWN");
        assertThat(item(result, "WOOL").get("note").asText()).isEqualTo(UNREADABLE_MATERIAL);
        assertThat(item(result, "STATIC").get("note").asText()).isEqualTo(CAPTURE_SENSATION);
        assertThat(item(result, "STATIC").get("evidences")).isEmpty();
        assertThat(item(result, "STATIC").get("relatedAxis").isNull()).isTrue();
        assertThat(result.at("/summary/safeCount").asInt()).isZero();
        assertThat(result.at("/summary/cautionCount").asInt()).isEqualTo(1);
        assertThat(result.at("/summary/unknownCount").asInt()).isEqualTo(2);

        JsonNode listed = ok(guest, get("/api/inspections")).at("/inspections/0");
        assertThat(listed.get("safeCount").asInt()).isZero();
        assertThat(listed.get("cautionCount").asInt()).isEqualTo(1);
        assertThat(listed.get("unknownCount").asInt()).isEqualTo(2);
        // 확인 불가 항목의 축도 highlightAxes에 그대로 들어감
        assertThat(result.get("highlightAxes")).isNotEmpty();
    }

    @Test
    void keepsMaterialSafeWhenCaptureReadMaterials() throws Exception {
        UUID guest = guestWithProfile("[\"LINEN\",\"NECK_TAG\"]");
        analysis(List.of(new AnalysisResult.Material(null, "면", 100)), List.of());

        JsonNode result = capture(guest);

        assertThat(verdicts(result)).containsExactly("LINEN:SAFE", "NECK_TAG:UNKNOWN");
        assertThat(item(result, "LINEN").get("note").asText()).isEqualTo("이 옷의 소재 구성에 린넨이 없어요");
        assertThat(item(result, "NECK_TAG").get("note").asText()).isEqualTo(CAPTURE_STRUCTURE);
    }

    @Test
    void cautionsProfileMaterialReadWithoutPercentEvenWhenAiGaveNoEvidence() throws Exception {
        UUID guest = guestWithProfile("[\"ANGORA\",\"ACRYLIC\",\"WOOL\"]");
        analysis(List.of(new AnalysisResult.Material(TriggerCode.ANGORA, "앙고라", null),
                new AnalysisResult.Material(TriggerCode.ACRYLIC, "아크릴", 18)), List.of());

        JsonNode result = capture(guest);

        assertThat(verdicts(result)).containsExactly("ANGORA:CAUTION", "ACRYLIC:CAUTION", "WOOL:SAFE");
        assertThat(item(result, "ANGORA").get("evidences")).hasSize(1);
        assertThat(item(result, "ANGORA").at("/evidences/0/source").asText()).isEqualTo("PRODUCT");
        assertThat(item(result, "ANGORA").at("/evidences/0/text").asText()).isEqualTo("앙고라 (비율 표기 없음)");
        assertThat(item(result, "ACRYLIC").at("/evidences/0/text").asText()).isEqualTo("아크릴 18%");
        assertThat(item(result, "ANGORA").get("note").isNull()).isTrue();
        // 응답의 모든 주의 항목에는 근거가 하나 이상 있음
        for (JsonNode each : result.get("items")) {
            if ("CAUTION".equals(each.get("verdict").asText())) {
                assertThat(each.get("evidences")).isNotEmpty();
            }
        }
    }

    @Test
    void marksSensationAndStructureUnknownForLinkWithoutReviews() throws Exception {
        UUID guest = guestWithProfile("[\"STATIC\",\"LINEN\",\"NECK_TAG\",\"WOOL\"]");
        analysis(List.of(new AnalysisResult.Material(TriggerCode.WOOL, "울", 30)), List.of(
                new AnalysisResult.Detection(TriggerCode.WOOL, EvidenceSource.PRODUCT, "울 30%")));
        serveReviews();

        JsonNode result = link(guest, 910_001);

        assertThat(result.at("/summary/reviewCount").asInt()).isZero();
        // 소재는 읽었으니 판정대로: 울은 상품 정보로 주의, 린넨은 안심(note 없음)
        assertThat(verdicts(result))
                .containsExactly("WOOL:CAUTION", "LINEN:SAFE", "NECK_TAG:UNKNOWN", "STATIC:UNKNOWN");
        assertThat(item(result, "LINEN").get("note").asText()).isEqualTo("이 옷의 소재 구성에 린넨이 없어요");
        assertThat(item(result, "NECK_TAG").get("note").asText()).isEqualTo(NO_REVIEWS);
        assertThat(item(result, "STATIC").get("note").asText()).isEqualTo(NO_REVIEWS);
        assertThat(result.at("/summary/unknownCount").asInt()).isEqualTo(2);
    }

    @Test
    void keepsSafeForLinkWithReviews() throws Exception {
        UUID guest = guestWithProfile("[\"STATIC\",\"NECK_TAG\"]");
        analysis(List.of(new AnalysisResult.Material(null, "면", 100)), List.of());
        serveReviews("무난해요");

        JsonNode result = link(guest, 910_002);

        assertThat(verdicts(result)).containsExactly("NECK_TAG:SAFE", "STATIC:SAFE");
        assertThat(item(result, "STATIC").get("note").asText()).isEqualTo("리뷰에서 관련 언급을 찾지 못했어요");
        assertThat(result.at("/summary/unknownCount").asInt()).isZero();
    }

    @Test
    void linkWithoutMaterialsMarksMaterialUnknown() throws Exception {
        UUID guest = guestWithProfile("[\"WOOL\",\"STATIC\"]");
        analysis(List.of(), List.of());
        serveReviews("무난해요");

        JsonNode result = link(guest, 910_003);

        assertThat(verdicts(result)).containsExactly("STATIC:SAFE", "WOOL:UNKNOWN");
        assertThat(item(result, "WOOL").get("note").asText()).isEqualTo(UNREADABLE_MATERIAL);
    }

    @Test
    void neverUsesUnknownWithoutProfile() throws Exception {
        UUID guest = UUID.randomUUID();
        analysis(List.of(), List.of());

        JsonNode result = capture(guest);

        assertThat(result.at("/summary/basis").asText()).isEqualTo("DEFAULT");
        assertThat(result.at("/summary/unknownCount").asInt()).isZero();
        assertThat(result.get("items")).allSatisfy(
                item -> assertThat(item.get("verdict").asText()).isIn("SAFE", "CAUTION"));
    }

    @Test
    void doesNotChangeStoredRecords() throws Exception {
        UUID guest = guestWithProfile("[\"WOOL\",\"STATIC\"]");
        analysis(List.of(), List.of());
        JsonNode created = capture(guest);
        assertThat(created.at("/summary/unknownCount").asInt()).isEqualTo(2);

        // 예전 규칙으로 저장된 기록처럼 SAFE로 바꿔 둠. 다시 계산하지 않고 저장된 판정을 그대로 보여 줌
        jdbcTemplate.update("update inspection_items set verdict = 'SAFE' where verdict = 'UNKNOWN'");
        JsonNode stored = ok(guest, get("/api/inspections/" + created.get("inspectionId").asLong()));

        assertThat(verdicts(stored)).containsExactly("WOOL:SAFE", "STATIC:SAFE");
        assertThat(stored.at("/summary/safeCount").asInt()).isEqualTo(2);
        assertThat(stored.at("/summary/unknownCount").asInt()).isZero();
        assertThat(item(stored, "WOOL").get("note").asText()).isEqualTo(UNREADABLE_MATERIAL);
    }

    @Test
    void marksPurchasedWhenReviewIsWritten() throws Exception {
        UUID guest = UUID.randomUUID();
        analysis(List.of(), List.of());
        serveReviews("무난해요");
        long id = link(guest, 910_004).get("inspectionId").asLong();
        assertThat(ok(guest, get("/api/inspections/" + id)).get("purchased").asBoolean()).isFalse();

        send(guest, review(id, "{\"feeling\":\"COMFORTABLE\"}")).andExpect(status().isCreated());

        assertThat(ok(guest, get("/api/inspections/" + id)).get("purchased").asBoolean()).isTrue();
        JsonNode listed = ok(guest, get("/api/inspections")).at("/inspections/0");
        assertThat(listed.get("purchased").asBoolean()).isTrue();
        assertThat(listed.get("wearReviewed").asBoolean()).isTrue();
    }

    @Test
    void keepsPurchaseEndpointWorking() throws Exception {
        UUID guest = UUID.randomUUID();
        analysis(List.of(), List.of());
        serveReviews("무난해요");
        long id = link(guest, 910_005).get("inspectionId").asLong();

        send(guest, post("/api/inspections/" + id + "/purchase")).andExpect(status().isNoContent());

        assertThat(ok(guest, get("/api/inspections/" + id)).get("purchased").asBoolean()).isTrue();
    }

    @Test
    void rejectsContentOverFiveHundredAfterTrim() throws Exception {
        UUID guest = UUID.randomUUID();
        analysis(List.of(), List.of());
        long over = capture(guest).get("inspectionId").asLong();
        long limit = capture(guest).get("inspectionId").asLong();

        ResultActions rejected = send(guest, review(over,
                "{\"feeling\":\"COMFORTABLE\",\"content\":\"" + "가".repeat(501) + "\"}"));
        assertThat(rejected.andReturn().getResponse().getStatus()).isEqualTo(400);
        // 거절한 요청은 저장하지 않음
        assertThat(ok(guest, get("/api/inspections/" + over)).get("wearReview").isNull()).isTrue();

        // 앞뒤 공백을 자른 뒤 500자이면 괜찮음
        send(guest, review(limit, "{\"feeling\":\"COMFORTABLE\",\"content\":\"  " + "가".repeat(500) + "  \"}"))
                .andExpect(status().isCreated());
        assertThat(ok(guest, get("/api/inspections/" + limit)).at("/wearReview/content").asText())
                .isEqualTo("가".repeat(500));
    }

    @Test
    void acceptsContentForBothFeelingsAndDropsBlank() throws Exception {
        UUID guest = UUID.randomUUID();
        analysis(List.of(), List.of());
        long comfortable = capture(guest).get("inspectionId").asLong();
        long uncomfortable = capture(guest).get("inspectionId").asLong();
        long blank = capture(guest).get("inspectionId").asLong();

        send(guest, review(comfortable, "{\"feeling\":\"COMFORTABLE\",\"content\":\"하루 종일 편했어요\"}"))
                .andExpect(status().isCreated());
        send(guest, review(uncomfortable,
                "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"content\":\"정전기가 심했어요\"}"))
                .andExpect(status().isCreated());
        send(guest, review(blank, "{\"feeling\":\"COMFORTABLE\",\"content\":\"   \"}")).andExpect(status().isCreated());

        assertThat(ok(guest, get("/api/inspections/" + comfortable)).at("/wearReview/content").asText())
                .isEqualTo("하루 종일 편했어요");
        assertThat(ok(guest, get("/api/inspections/" + uncomfortable)).at("/wearReview/content").asText())
                .isEqualTo("정전기가 심했어요");
        assertThat(ok(guest, get("/api/inspections/" + blank)).at("/wearReview/content").isNull()).isTrue();
        assertThat(ok(guest, get("/api/wear-reviews")).toString()).doesNotContain("\"memo\"");
    }

    private void analysis(List<AnalysisResult.Material> materials, List<AnalysisResult.Detection> detections) {
        doReturn(new AnalysisResult("시험 니트", "니트", materials, detections, Map.of()))
                .when(aiClient)
                .analyze(any());
    }

    /** 상품 페이지와 리뷰 API의 가짜 응답. */
    private void serveReviews(String... reviews) {
        doAnswer(invocation -> {
                    URI uri = invocation.getArgument(0);
                    return uri.getHost().startsWith("review-api")
                            ? Cm29Fixtures.reviews(reviews)
                            : Cm29Fixtures.page("시험 니트");
                })
                .when(fetcher)
                .fetch(any());
    }

    private UUID guestWithProfile(String triggers) throws Exception {
        UUID guest = UUID.randomUUID();
        send(guest, put("/api/profile").contentType(MediaType.APPLICATION_JSON)
                .content("{\"triggers\":" + triggers + "}")).andExpect(status().isOk());
        return guest;
    }

    private JsonNode capture(UUID guest) throws Exception {
        return body(send(guest, multipart("/api/inspections/capture").file(IMAGE)).andExpect(status().isCreated()));
    }

    private JsonNode link(UUID guest, long product) throws Exception {
        jdbcTemplate.update("delete from analysis_cache");
        return body(send(guest, post("/api/inspections").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://www.29cm.co.kr/products/" + product + "\"}"))
                .andExpect(status().isCreated()));
    }

    private static MockHttpServletRequestBuilder review(long inspection, String json) {
        return post("/api/inspections/" + inspection + "/wear-review")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    /** 응답의 items 순서대로 "코드:판정". */
    private static List<String> verdicts(JsonNode result) {
        return result.get("items").findValuesAsText("code").stream()
                .map(code -> code + ":" + item(result, code).get("verdict").asText())
                .toList();
    }

    private static JsonNode item(JsonNode result, String code) {
        for (JsonNode item : result.get("items")) {
            if (item.get("code").asText().equals(code)) {
                return item;
            }
        }
        throw new AssertionError("항목이 없음: " + code);
    }

    private ResultActions send(UUID guest, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("X-Guest-Id", guest.toString()));
    }

    private JsonNode ok(UUID guest, MockHttpServletRequestBuilder request) throws Exception {
        return body(send(guest, request).andExpect(status().isOk()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
