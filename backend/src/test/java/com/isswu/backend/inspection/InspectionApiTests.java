package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.isswu.backend.DocumentExamples;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisRequest;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.ai.MockAiClient;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import com.isswu.backend.crawl.Cm29Fixtures;
import com.isswu.backend.crawl.PageFetcher;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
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

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(InspectionApiTests.MockAi.class)
class InspectionApiTests {

    @TestConfiguration
    static class MockAi {

        @Bean
        @Primary
        AiClient mockAiClient() {
            return spy(new MockAiClient());
        }
    }

    private static final String HEADER = "X-Guest-Id";
    private static final String URL = "https://www.29cm.co.kr/products/123";
    private static final MockMultipartFile IMAGE =
            new MockMultipartFile(
                    "images", "label.png", MediaType.IMAGE_PNG_VALUE,
                    new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});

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
    void serveFakeShop() {
        reset(aiClient);
        jdbcTemplate.update("delete from analysis_cache");
        when(fetcher.fetch(any())).thenAnswer(invocation -> {
            URI uri = invocation.getArgument(0);
            return uri.getHost().startsWith("review-api")
                    ? Cm29Fixtures.reviews("까슬해요")
                    : Cm29Fixtures.page("울 혼방 라운드 니트");
        });
    }

    @Test
    void judgesByProfileAsInDocumentExample() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"WOOL\",\"NECK_TAG\",\"WAIST_BAND\",\"CUFF_TIGHT\",\"BACK_PRINT\",\"STATIC\"]");
        // 예시는 제품 태그가 울보다 위에 있으므로 weight를 올려 둠
        jdbcTemplate.update(
                "update profile_triggers set weight = 1.5 where trigger_code = 'NECK_TAG' and user_id = "
                        + "(select id from users where guest_id = ?)",
                guest.toString());
        // 1-4 예시의 관련 주의(거친 소재)는 2-2 예시에 없는 리뷰 근거에서 나옴
        AnalysisResult sample = new MockAiClient().analyze(null);
        List<AnalysisResult.Detection> detected = new ArrayList<>(sample.detected());
        detected.add(new AnalysisResult.Detection(TriggerCode.ROUGH_TEXTURE, EvidenceSource.REVIEW, "원단이 좀 거칠어요"));
        doReturn(new AnalysisResult(
                        sample.productName(), sample.category(), sample.materials(), detected, sample.axisScores()))
                .when(aiClient)
                .analyze(any());

        JsonNode created = body(send(guest, postUrl()).andExpect(status().isCreated()));

        ObjectNode expected = (ObjectNode) DocumentExamples.apiExample("1-4");
        expected.set("inspectionId", created.get("inspectionId"));
        expected.set("createdAt", created.get("createdAt"));
        ((ObjectNode) expected.get("product")).put("url", URL);
        ((ObjectNode) expected.get("summary")).put("reviewCount", 1); // 가짜 상점의 리뷰는 1개
        // 공유 후기 칸은 문서에 따로 적혀 있음. 공유한 후기가 없는 게스트의 값
        expected.set("sharedReviews", objectMapper.readTree("""
                {"shop":"29CM","productId":123,"totalCount":0,"comfortableCount":0,"uncomfortableCount":0,
                 "topDiscomforts":[],"similarCount":null}"""));
        assertThat(created).isEqualTo(expected);
    }

    @Test
    void returnsSavedResultEvenAfterProfileChanges() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"WOOL\"]");
        JsonNode created = body(send(guest, postUrl()));
        saveProfile(guest, "[\"LINEN\"]");

        JsonNode found = body(send(guest, get("/api/inspections/" + created.get("inspectionId").asLong()))
                .andExpect(status().isOk()));

        assertThat(found).isEqualTo(created);
    }

    @Test
    void judgesByAxesWhenProfileIsEmpty() throws Exception {
        UUID guest = UUID.randomUUID();
        JsonNode created = body(send(guest, postUrl()));

        send(guest, get("/api/inspections/" + created.get("inspectionId").asLong()))
                .andExpect(jsonPath("$.summary.basis").value("DEFAULT"))
                .andExpect(jsonPath("$.summary.cautionCount").value(2))
                .andExpect(jsonPath("$.summary.safeCount").value(4))
                .andExpect(jsonPath("$.items[0].code").value("ROUGHNESS"))
                .andExpect(jsonPath("$.items[0].label").value("까슬거림"))
                .andExpect(jsonPath("$.items[1].code").value("TAG"))
                .andExpect(jsonPath("$.highlightAxes").isEmpty());
    }

    @Test
    void keepsReviewCountWhenCacheIsReused() throws Exception {
        // when(...)으로 다시 설정하면 기존 응답이 null 주소로 실행돼 doAnswer를 씀
        doAnswer(invocation -> {
                    URI uri = invocation.getArgument(0);
                    return uri.getHost().startsWith("review-api")
                            ? Cm29Fixtures.reviews("까슬해요", "편해요", "")
                            : Cm29Fixtures.page("니트");
                })
                .when(fetcher)
                .fetch(any());
        send(UUID.randomUUID(), postUrl())
                .andExpect(jsonPath("$.summary.reviewCount").value(2))
                .andExpect(jsonPath("$.product.shopName").value("29CM"));

        UUID guest = UUID.randomUUID();
        JsonNode cached = body(send(guest, postUrl()));
        assertThat(cached.at("/summary/reviewCount").asInt()).isEqualTo(2);
        // 분석기가 바뀌어 다시 분석해도 같은 수임
        jdbcTemplate.update("update analysis_cache set analysis_json = "
                + "replace(analysis_json, '\"analyzer\":\"mock\"', '\"analyzer\":\"old\"')");
        send(UUID.randomUUID(), postUrl()).andExpect(jsonPath("$.summary.reviewCount").value(2));
        send(guest, get("/api/inspections/" + cached.get("inspectionId").asLong()))
                .andExpect(jsonPath("$.summary.reviewCount").value(2));

        verify(fetcher, times(2)).fetch(any());
    }

    @Test
    void addsNotesToSafeItems() throws Exception {
        doReturn(new AnalysisResult(
                        "니트",
                        null,
                        List.of(),
                        List.of(new AnalysisResult.Detection(
                                TriggerCode.PRICKLY_TEXTURE, EvidenceSource.REVIEW, "따가워요")),
                        Map.of()))
                .when(aiClient).analyze(any());
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"PRICKLY_TEXTURE\",\"STATIC\",\"LINEN\"]");

        send(guest, postUrl())
                .andExpect(jsonPath("$.items[0].code").value("PRICKLY_TEXTURE"))
                .andExpect(jsonPath("$.items[0].note").value(nullValue()))
                .andExpect(jsonPath("$.items[1].code").value("STATIC"))
                .andExpect(jsonPath("$.items[1].verdict").value("SAFE"))
                .andExpect(jsonPath("$.items[1].note").value("리뷰에서 관련 언급을 찾지 못했어요"))
                .andExpect(jsonPath("$.items[1].evidences").isEmpty())
                // 소재를 못 읽은 소재 항목은 안심이 아니라 확인 불가이고 맨 뒤임
                .andExpect(jsonPath("$.items[2].code").value("LINEN"))
                .andExpect(jsonPath("$.items[2].verdict").value("UNKNOWN"))
                .andExpect(jsonPath("$.items[2].note").value("소재 정보를 찾지 못했어요"))
                .andExpect(jsonPath("$.summary.safeCount").value(1))
                .andExpect(jsonPath("$.summary.cautionCount").value(1))
                .andExpect(jsonPath("$.summary.unknownCount").value(1));
    }

    @Test
    void savesCaptureWithoutUrlAndImage() throws Exception {
        String guest = UUID.randomUUID().toString();

        mockMvc.perform(multipart("/api/inspections/capture")
                        .file(IMAGE)
                        .param("productName", "내 니트")
                        .header(HEADER, guest))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.source").value("CAPTURE"))
                .andExpect(jsonPath("$.product.name").value("내 니트"))
                .andExpect(jsonPath("$.product.url").isEmpty())
                .andExpect(jsonPath("$.product.shopName").value(nullValue()))
                .andExpect(jsonPath("$.summary.reviewCount").value(nullValue()))
                .andExpect(jsonPath("$.product.imageUrl").isEmpty());
        mockMvc.perform(multipart("/api/inspections/capture").file(IMAGE).header(HEADER, guest))
                .andExpect(jsonPath("$.product.name").value("울 혼방 라운드 니트"));
    }

    @Test
    void sendsCaptureImagesToAiAsBase64() throws Exception {
        mockMvc.perform(multipart("/api/inspections/capture")
                        .file(IMAGE)
                        .file(IMAGE)
                        .param("productName", "니트")
                        .header(HEADER, UUID.randomUUID().toString()))
                .andExpect(status().isCreated());

        String encoded = "iVBORw0KGgo=";
        verify(aiClient).analyze(new AnalysisRequest("", List.of(encoded, encoded), List.of()));
        verify(fetcher, never()).fetch(any());
    }

    @Test
    void acceptsCaptureWithNothingDetected() throws Exception {
        // 칭찬만 있는 후기 캡처. 글자를 못 읽은 경우는 AI가 400을 줌 (RestAiClientTests)
        doReturn(analysis("", List.of())).when(aiClient).analyze(any());

        mockMvc.perform(multipart("/api/inspections/capture").file(IMAGE).header(HEADER, UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product.name").value(nullValue()));
    }

    @ParameterizedTest
    @CsvSource({"면 100%, false", "'', true"})
    void acceptsCaptureWhenAnythingWasRead(String productName, boolean hasMaterial) throws Exception {
        List<AnalysisResult.Material> materials =
                hasMaterial ? List.of(new AnalysisResult.Material(null, "면", null)) : List.of();
        doReturn(analysis(productName, materials)).when(aiClient).analyze(any());

        mockMvc.perform(multipart("/api/inspections/capture").file(IMAGE).header(HEADER, UUID.randomUUID().toString()))
                .andExpect(status().isCreated());
    }

    @Test
    void acceptsCaptureWhenOnlyCategoryWasRead() throws Exception {
        doReturn(new AnalysisResult(null, "니트", List.of(), List.of(), Map.of())).when(aiClient).analyze(any());

        // 소재가 없으면 category만으로 이름을 만들지 않음
        mockMvc.perform(multipart("/api/inspections/capture").file(IMAGE).header(HEADER, UUID.randomUUID().toString()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product.name").value(nullValue()));
    }

    @Test
    void namesCaptureAndShowsMaterialsWithoutCodeOrPercent() throws Exception {
        doReturn(new AnalysisResult(
                        null,
                        "니트",
                        List.of(
                                new AnalysisResult.Material(null, "면", null),
                                new AnalysisResult.Material(TriggerCode.WOOL, "wool", null)),
                        List.of(new AnalysisResult.Detection(TriggerCode.WOOL, EvidenceSource.PRODUCT, "울 소재")),
                        Map.of()))
                .when(aiClient).analyze(any());
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"WOOL\",\"LINEN\"]");

        JsonNode created = body(mockMvc.perform(
                        multipart("/api/inspections/capture").file(IMAGE).header(HEADER, guest.toString()))
                .andExpect(status().isCreated()));

        assertThat(created.at("/product/name").asText()).isEqualTo("면 혼방 니트");
        assertThat(created.at("/product/materials")).isEqualTo(objectMapper.readTree(
                "[{\"code\":null,\"label\":\"면\",\"percent\":null},"
                        + "{\"code\":\"WOOL\",\"label\":\"울\",\"percent\":null}]"));
        // 비율이 없어도 판정에는 씀
        assertThat(created.at("/items/0/code").asText()).isEqualTo("WOOL");
        assertThat(created.at("/items/0/verdict").asText()).isEqualTo("CAUTION");
        // 소재를 읽었는데 그 소재가 없으면 안심이고, 없다는 안내가 붙음
        assertThat(created.at("/items/1/verdict").asText()).isEqualTo("SAFE");
        assertThat(created.at("/items/1/note").asText()).isEqualTo("이 옷의 소재 구성에 린넨이 없어요");
        send(guest, get("/api/inspections"))
                .andExpect(jsonPath("$.inspections[0].productName").value("면 혼방 니트"));
    }

    private static AnalysisResult analysis(String productName, List<AnalysisResult.Material> materials) {
        return new AnalysisResult(productName, null, materials, List.of(), Map.of());
    }

    @Test
    void rejectsUnsupportedCaptureWithoutCallingAi() throws Exception {
        MockMultipartFile text = new MockMultipartFile("images", "a.png", MediaType.IMAGE_PNG_VALUE, "text".getBytes());
        String guest = UUID.randomUUID().toString();

        // 5장 중 한 장만 형식이 틀려도 전체를 거절하고 원인을 알려 줌
        expectError(
                        mockMvc.perform(
                                multipart("/api/inspections/capture").file(IMAGE).file(text).header(HEADER, guest)),
                        400,
                        "INVALID_INPUT")
                .andExpect(jsonPath("$.message").value("PNG, JPEG, WEBP 이미지만 올릴 수 있어요."));
        expectError(
                        mockMvc.perform(multipart("/api/inspections/capture")
                                .file(IMAGE).file(IMAGE).file(IMAGE).file(IMAGE).file(IMAGE).file(IMAGE)
                                .header(HEADER, guest)),
                        400,
                        "INVALID_INPUT")
                .andExpect(jsonPath("$.message").value("캡처는 1~5장까지 올릴 수 있어요."));
        verify(aiClient, never()).analyze(any());
    }

    @Test
    void savesEveryDetectionRegardlessOfProfile() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"LINEN\"]");

        long id = body(send(guest, postUrl())).get("inspectionId").asLong();

        assertThat(jdbcTemplate.queryForList(
                        "select code from inspection_detections where inspection_id = ? order by id", String.class, id))
                .containsExactly("WOOL", "WOOL", "NECK_TAG");
    }

    @Test
    void hidesInspectionOfOtherUser() throws Exception {
        long id = body(send(UUID.randomUUID(), postUrl())).get("inspectionId").asLong();

        expectError(send(UUID.randomUUID(), get("/api/inspections/" + id)), 404, "NOT_FOUND");
        expectError(send(UUID.randomUUID(), get("/api/inspections/999999")), 404, "NOT_FOUND");
    }

    @Test
    void requestsShopOnceForSameProduct() throws Exception {
        send(UUID.randomUUID(), postUrl(URL)).andExpect(status().isCreated());

        send(UUID.randomUUID(), postUrl(URL + "?utm_source=share"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.product.url").value(URL + "?utm_source=share"))
                .andExpect(jsonPath("$.product.imageUrl").value("https://example.com/img.jpg"));

        verify(fetcher, times(2)).fetch(any()); // 상품 페이지와 리뷰 API 한 번씩
    }

    @Test
    void reanalyzesWithoutCrawlingWhenAnalyzerChanges() throws Exception {
        send(UUID.randomUUID(), postUrl()).andExpect(status().isCreated());
        jdbcTemplate.update("update analysis_cache set analysis_json = "
                + "replace(analysis_json, '\"analyzer\":\"mock\"', '\"analyzer\":\"old\"')");

        send(UUID.randomUUID(), postUrl()).andExpect(status().isCreated());

        verify(fetcher, times(2)).fetch(any());
        assertThat(jdbcTemplate.queryForObject("select analysis_json from analysis_cache", String.class))
                .contains("\"analyzer\":\"mock\"", "까슬해요")
                .doesNotContain("abc*****", "1234567", "46kg");
    }

    @Test
    void doesNotCacheOrSaveWhenBlocked() throws Exception {
        doThrow(new ApiException(ErrorCode.CRAWL_FAILED)).when(fetcher).fetch(any());
        long before = count("inspections");

        expectError(send(UUID.randomUUID(), postUrl()), 502, "CRAWL_FAILED");

        assertThat(count("analysis_cache")).isZero();
        assertThat(count("inspections")).isEqualTo(before);
    }

    @Test
    void keepsCrawledProductWhenAnalysisFails() throws Exception {
        doThrow(new ApiException(ErrorCode.ANALYSIS_FAILED)).when(aiClient).analyze(any());
        expectError(send(UUID.randomUUID(), postUrl()), 502, "ANALYSIS_FAILED");

        reset(aiClient);
        send(UUID.randomUUID(), postUrl()).andExpect(status().isCreated());

        verify(fetcher, times(2)).fetch(any()); // 다시 수집하지 않음
    }

    @Test
    void rejectsUnsupportedShopWithoutRequest() throws Exception {
        // 목록에 없는 쇼핑몰은 shopName 필드가 아예 없음
        expectError(send(UUID.randomUUID(), postUrl("https://example.com/product/123")), 400, "UNSUPPORTED_SHOP");
        send(UUID.randomUUID(), postUrl("https://blog.naver.com/abc/1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.shopName").doesNotExist());

        verify(fetcher, never()).fetch(any());
    }

    @Test
    void namesKnownUnsupportedShopWithoutRequest() throws Exception {
        send(UUID.randomUUID(), postUrl("https://www.musinsa.com/products/3000000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_SHOP"))
                .andExpect(jsonPath("$.message").value("아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요."))
                .andExpect(jsonPath("$.shopName").value("무신사"));
        send(UUID.randomUUID(), postUrl("https://m.musinsa.com/products/3000000"))
                .andExpect(jsonPath("$.shopName").value("무신사"));
        send(UUID.randomUUID(), postUrl("https://smartstore.naver.com/a/products/1"))
                .andExpect(jsonPath("$.shopName").value("스마트스토어"));

        verify(fetcher, never()).fetch(any());
    }

    @Test
    void otherErrorsHaveNoShopName() throws Exception {
        send(UUID.randomUUID(), postUrl("니트 링크"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.shopName").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"url\":\"\"}", "not json"})
    void rejectsInvalidUrlRequest(String body) throws Exception {
        expectError(
                send(UUID.randomUUID(), post("/api/inspections").contentType(MediaType.APPLICATION_JSON).content(body)),
                400,
                "INVALID_INPUT");
    }

    @Test
    void rejectsCaptureWithoutImage() throws Exception {
        String guest = UUID.randomUUID().toString();

        expectError(
                        mockMvc.perform(multipart("/api/inspections/capture")
                                .param("productName", "니트")
                                .header(HEADER, guest)),
                        400,
                        "INVALID_INPUT")
                .andExpect(jsonPath("$.message").value("캡처는 1~5장까지 올릴 수 있어요."));
        expectError(
                        mockMvc.perform(multipart("/api/inspections/capture")
                                .file(new MockMultipartFile("images", new byte[0]))
                                .header(HEADER, guest)),
                        400,
                        "INVALID_INPUT")
                .andExpect(jsonPath("$.message").value("PNG, JPEG, WEBP 이미지만 올릴 수 있어요."));
    }

    @Test
    void rejectsNonNumericIdAndMissingGuestId() throws Exception {
        expectError(send(UUID.randomUUID(), get("/api/inspections/abc")), 400, "INVALID_INPUT");
        expectError(mockMvc.perform(get("/api/inspections/1")), 400, "INVALID_INPUT");
    }

    private void saveProfile(UUID guest, String triggers) throws Exception {
        send(guest, put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"triggers\":" + triggers + "}"))
                .andExpect(status().isOk());
    }

    private MockHttpServletRequestBuilder postUrl() {
        return postUrl(URL);
    }

    private MockHttpServletRequestBuilder postUrl(String url) {
        return post("/api/inspections")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"" + url + "\"}");
    }

    private long count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Long.class);
    }

    private ResultActions send(UUID guest, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HEADER, guest.toString()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private ResultActions expectError(ResultActions result, int expectedStatus, String code) throws Exception {
        return result.andExpect(status().is(expectedStatus)).andExpect(jsonPath("$.code").value(code));
    }
}
