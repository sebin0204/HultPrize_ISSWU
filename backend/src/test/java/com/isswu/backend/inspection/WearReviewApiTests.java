package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.isswu.backend.DocumentExamples;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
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
class WearReviewApiTests {

    private static final MockMultipartFile IMAGE = new MockMultipartFile(
            "images", "label.png", MediaType.IMAGE_PNG_VALUE,
            new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
    private static final String UNCOMFORTABLE =
            "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"PRICKLY_TEXTURE\"]}";
    private static final String COMFORTABLE = "{\"feeling\":\"COMFORTABLE\"}";
    /** 분류되지 않는 직접 입력만 있는 불편 후기. 고른 코드가 없어 소재 규칙만 적용됨. */
    private static final String UNCLASSIFIED = "{\"feeling\":\"UNCOMFORTABLE\",\"otherText\":\"그냥 불편\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private AiClient aiClient;

    @Test
    void savesUncomfortableReviewWithChosenCodes() throws Exception {
        UUID guest = UUID.randomUUID();
        long reviewed = inspect(guest, TriggerCode.WOOL);
        long other = inspect(guest, TriggerCode.WOOL);

        JsonNode response = body(review(guest, reviewed, """
                {"feeling":"UNCOMFORTABLE","discomforts":["PRICKLY_TEXTURE","NECK_TIGHT","PRICKLY_TEXTURE"],
                 "bodyParts":["NECK","NECK"],"content":"  따가움  ","rating":2}""")
                .andExpect(status().isCreated()));

        assertThat(response).isEqualTo(objectMapper.readTree("{\"profileSuggestions\":[]}"));
        assertThat(jdbcTemplate.queryForMap("select * from wear_reviews where inspection_id = ?", reviewed))
                .containsEntry("feeling", "UNCOMFORTABLE")
                .containsEntry("discomforts", "[\"PRICKLY_TEXTURE\",\"NECK_TIGHT\"]")
                .containsEntry("other_text", null)
                .containsEntry("other_code", null)
                .containsEntry("body_parts", "[\"NECK\"]")
                .containsEntry("content", "따가움")
                .containsEntry("rating", 2);
        verify(aiClient, never()).classifyDiscomfort(any());
        JsonNode history = body(send(guest, get("/api/inspections"))).get("inspections");
        assertThat(history.get(0).get("inspectionId").asLong()).isEqualTo(other);
        assertThat(history.get(0).get("wearReviewed").asBoolean()).isFalse();
        assertThat(history.get(1).get("wearReviewed").asBoolean()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"feeling\":\"COMFORTABLE\"}",
        "{\"feeling\":\"COMFORTABLE\",\"discomforts\":[],\"otherText\":null,\"bodyParts\":[]}",
        "{\"feeling\":\"COMFORTABLE\",\"otherText\":\"   \",\"bodyParts\":null}"
    })
    void savesComfortableReview(String body) throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);

        review(guest, id, body).andExpect(status().isCreated());

        assertThat(jdbcTemplate.queryForMap("select * from wear_reviews where inspection_id = ?", id))
                .containsEntry("feeling", "COMFORTABLE")
                .containsEntry("discomforts", "[]")
                .containsEntry("other_text", null)
                .containsEntry("body_parts", "[]");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"discomforts\":[\"STATIC\"]}",
        "{\"feeling\":null,\"discomforts\":[\"STATIC\"]}",
        "{\"feeling\":\"BAD\"}",
        "{\"feedbacks\":[\"PRICKLY\"]}",
        "{\"feeling\":\"COMFORTABLE\",\"discomforts\":[\"STATIC\"]}",
        "{\"feeling\":\"COMFORTABLE\",\"otherText\":\"실밥\"}",
        "{\"feeling\":\"COMFORTABLE\",\"bodyParts\":[\"NECK\"]}",
        "{\"feeling\":\"UNCOMFORTABLE\"}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[],\"otherText\":\"  \",\"bodyParts\":[\"NECK\"]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"WOOL\"]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\",\"ACRYLIC\"],\"otherText\":\"실밥\"}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"ITCHY\"]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[null]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[0]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"bodyParts\":[\"HEAD\"]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"bodyParts\":[null]}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"rating\":0}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"rating\":6}",
        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"rating\":4.5}",
        "not json"
    })
    void rejectsInvalidReview(String body) throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);

        expectError(review(guest, id, body), 400, "INVALID_INPUT");

        assertThat(reviewCount(id)).isZero();
        verify(aiClient, never()).classifyDiscomfort(any());
    }

    @Test
    void limitsLengthOfMemoAndOtherText() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);
        String body = "{\"feeling\":\"UNCOMFORTABLE\",\"otherText\":\"%s\",\"content\":\"%s\"}";

        expectError(review(guest, id, body.formatted("가".repeat(101), "")), 400, "INVALID_INPUT");
        expectError(review(guest, id, body.formatted("가", "가".repeat(501))), 400, "INVALID_INPUT");
        // 길이는 앞뒤 공백을 자른 뒤에 셈
        review(guest, id, body.formatted("  " + "가".repeat(100) + "  ", "가".repeat(500)))
                .andExpect(status().isCreated());
    }

    @Test
    void savesOtherTextWithClassifiedCode() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);
        when(aiClient.classifyDiscomfort("소매 끝 실밥")).thenReturn(Optional.of(TriggerCode.THICK_SEAM));

        review(guest, id, "{\"feeling\":\"UNCOMFORTABLE\",\"otherText\":\"  소매 끝 실밥 \"}")
                .andExpect(status().isCreated());

        assertThat(jdbcTemplate.queryForMap("select * from wear_reviews where inspection_id = ?", id))
                .containsEntry("discomforts", "[]")
                .containsEntry("other_text", "소매 끝 실밥")
                .containsEntry("other_code", "THICK_SEAM");
    }

    @Test
    void doesNotSendOtherTextOfRejectedRequestToAi() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);
        review(guest, id, COMFORTABLE).andExpect(status().isCreated());
        String body = "{\"feeling\":\"UNCOMFORTABLE\",\"otherText\":\"실밥\"}";

        expectError(review(guest, id, body), 400, "INVALID_INPUT");
        expectError(review(UUID.randomUUID(), id, body), 404, "NOT_FOUND");

        verify(aiClient, never()).classifyDiscomfort(any());
    }

    @Test
    void acceptsRequestExampleOfDocument() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);

        review(guest, id, DocumentExamples.apiExample("1-7").toString()).andExpect(status().isCreated());
    }

    @Test
    void rejectsSecondReviewWithoutRaisingWeightAgain() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL");
        long id = inspect(guest, TriggerCode.WOOL);
        review(guest, id, UNCOMFORTABLE).andExpect(status().isCreated());

        JsonNode error = body(review(guest, id, COMFORTABLE).andExpect(status().isBadRequest()));

        assertThat(error.get("code").asText()).isEqualTo("INVALID_INPUT");
        assertThat(error.get("message").asText()).isEqualTo("이미 후기를 남긴 검사예요");
        assertThat(weight(guest, "WOOL")).isEqualTo(1.5);
    }

    @Test
    void savesOnlyOneOfConcurrentReviews() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL");
        long id = inspect(guest, TriggerCode.WOOL);
        int threads = 5;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        List<Integer> statuses = new ArrayList<>();
        try {
            Callable<Integer> request = () -> {
                start.await();
                return review(guest, id, UNCOMFORTABLE).andReturn().getResponse().getStatus();
            };
            List<Future<Integer>> futures =
                    IntStream.range(0, threads).mapToObj(i -> executor.submit(request)).toList();
            start.countDown();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(statuses).containsExactlyInAnyOrder(201, 400, 400, 400, 400);
        assertThat(weight(guest, "WOOL")).isEqualTo(1.5);
    }

    @Test
    void hidesInspectionOfOtherUser() throws Exception {
        long id = inspect(UUID.randomUUID(), TriggerCode.WOOL);

        expectError(review(UUID.randomUUID(), id, UNCOMFORTABLE), 404, "NOT_FOUND");
        expectError(review(UUID.randomUUID(), 999999, UNCOMFORTABLE), 404, "NOT_FOUND");
    }

    @Test
    void raisesWeightOfChosenCodesAndCautionMaterials() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL", "LINEN", "NECK_TAG", "STATIC", "THICK_SEAM");
        long comfortable = inspect(guest, TriggerCode.WOOL);
        long uncomfortable = inspect(guest, TriggerCode.WOOL, TriggerCode.NECK_TAG);
        when(aiClient.classifyDiscomfort("실밥")).thenReturn(Optional.of(TriggerCode.THICK_SEAM));

        review(guest, comfortable, COMFORTABLE).andExpect(status().isCreated());
        assertThat(weight(guest, "WOOL")).isEqualTo(1.0);

        review(guest, uncomfortable,
                        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],\"otherText\":\"실밥\"}")
                .andExpect(status().isCreated());
        // 고른 코드는 그 검사에서 안심이었어도 올림
        assertThat(weight(guest, "STATIC")).isEqualTo(1.5);
        assertThat(weight(guest, "THICK_SEAM")).isEqualTo(1.5);
        // 소재는 주의였던 것만 올림
        assertThat(weight(guest, "WOOL")).isEqualTo(1.5);
        assertThat(weight(guest, "LINEN")).isEqualTo(1.0);
        // 구조 항목은 주의였어도 고르지 않으면 올리지 않음
        assertThat(weight(guest, "NECK_TAG")).isEqualTo(1.0);
    }

    @Test
    void returnsNullWearReviewUntilReviewed() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);

        JsonNode inspection = body(send(guest, get("/api/inspections/" + id)));

        assertThat(inspection.has("wearReview")).isTrue();
        assertThat(inspection.get("wearReview").isNull()).isTrue();
    }

    @Test
    void returnsWearReviewAsSentWithClassifiedCode() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);
        String sent = "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"PRICKLY_TEXTURE\"],"
                + "\"otherText\":\"실밥\",\"bodyParts\":[\"NECK\",\"ARM\"],"
                + "\"content\":\"목 뒤가 따갑다고 함\",\"rating\":2}";
        when(aiClient.classifyDiscomfort("실밥")).thenReturn(Optional.of(TriggerCode.THICK_SEAM));
        review(guest, id, sent).andExpect(status().isCreated());

        ObjectNode returned = (ObjectNode) body(send(guest, get("/api/inspections/" + id))).get("wearReview");

        assertThat(returned.remove("createdAt").asText())
                .matches("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}");
        ObjectNode expected = (ObjectNode) objectMapper.readTree(sent);
        expected.put("otherCode", "THICK_SEAM");
        expected.put("shared", false);
        expected.put("shareable", false); // 게스트의 캡처 검사
        assertThat(returned).isEqualTo(expected);
    }

    @Test
    void fillsOmittedWearReviewFields() throws Exception {
        UUID guest = UUID.randomUUID();
        long id = inspect(guest, TriggerCode.WOOL);
        review(guest, id, COMFORTABLE).andExpect(status().isCreated());

        JsonNode returned = body(send(guest, get("/api/inspections/" + id))).get("wearReview");

        assertThat(returned.get("discomforts")).isEqualTo(objectMapper.createArrayNode());
        assertThat(returned.get("otherText").isNull()).isTrue();
        assertThat(returned.get("otherCode").isNull()).isTrue();
        assertThat(returned.get("bodyParts")).isEqualTo(objectMapper.createArrayNode());
        assertThat(returned.get("content").isNull()).isTrue();
        assertThat(returned.get("rating").isNull()).isTrue();
    }

    @Test
    void returnsEmptyListWithoutReviews() throws Exception {
        UUID guest = UUID.randomUUID();
        inspect(guest, TriggerCode.WOOL);

        assertThat(body(send(guest, get("/api/wear-reviews")).andExpect(status().isOk())))
                .isEqualTo(objectMapper.readTree("{\"reviews\":[]}"));
    }

    @Test
    void listsMyReviewsNewestFirst() throws Exception {
        UUID guest = UUID.randomUUID();
        long older = inspect(guest, TriggerCode.WOOL);
        long newer = inspect(guest, TriggerCode.WOOL);
        // 나중에 검사한 것에 먼저 후기를 남기고 시각을 바꿔, 검사 순서가 아니라 후기 시각으로 정렬하는지 확인함
        review(guest, newer, COMFORTABLE).andExpect(status().isCreated());
        review(guest, older, "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"],"
                        + "\"bodyParts\":[\"NECK\"],\"content\":\"따가움\",\"rating\":2}")
                .andExpect(status().isCreated());
        reviewedAt(newer, "2026-12-09 09:00:00");
        reviewedAt(older, "2026-12-10 09:00:00");

        JsonNode reviews = body(send(guest, get("/api/wear-reviews"))).get("reviews");

        assertThat(reviews).isEqualTo(objectMapper.readTree("""
                [{"inspectionId":%d,"productName":"니트","imageUrl":null,"feeling":"UNCOMFORTABLE",
                  "discomforts":["STATIC"],"otherText":null,"otherCode":null,"bodyParts":["NECK"],
                  "content":"따가움","rating":2,"createdAt":"2026-12-10T09:00:00","shared":false,"shareable":false},
                 {"inspectionId":%d,"productName":"니트","imageUrl":null,"feeling":"COMFORTABLE",
                  "discomforts":[],"otherText":null,"otherCode":null,"bodyParts":[],
                  "content":null,"rating":null,"createdAt":"2026-12-09T09:00:00","shared":false,"shareable":false}]"""
                .formatted(older, newer)));
    }

    @Test
    void listHasSameFieldsAsDocumentExample() throws Exception {
        UUID guest = UUID.randomUUID();
        review(guest, inspect(guest, TriggerCode.WOOL), UNCOMFORTABLE).andExpect(status().isCreated());

        JsonNode entry = body(send(guest, get("/api/wear-reviews"))).at("/reviews/0");

        List<String> actual = new ArrayList<>();
        entry.fieldNames().forEachRemaining(actual::add);
        List<String> expected = new ArrayList<>();
        DocumentExamples.apiExample("1-9").at("/reviews/0").fieldNames().forEachRemaining(expected::add);
        // 공유 관련 필드는 문서에 따로 적혀 있음
        expected.addAll(List.of("shared", "shareable"));
        assertThat(actual).containsExactlyElementsOf(expected);
    }

    @Test
    void listsOnlyOwnReviews() throws Exception {
        UUID other = UUID.randomUUID();
        review(other, inspect(other, TriggerCode.WOOL), UNCOMFORTABLE).andExpect(status().isCreated());
        UUID guest = UUID.randomUUID();
        long mine = inspect(guest, TriggerCode.WOOL);
        review(guest, mine, UNCOMFORTABLE).andExpect(status().isCreated());

        JsonNode reviews = body(send(guest, get("/api/wear-reviews"))).get("reviews");

        assertThat(reviews.findValues("inspectionId")).extracting(JsonNode::asLong).containsExactly(mine);
    }

    @Test
    void listsReviewsByTokenBeforeGuestId() throws Exception {
        UUID guest = UUID.randomUUID();
        review(guest, inspect(guest, TriggerCode.WOOL), UNCOMFORTABLE).andExpect(status().isCreated());
        String signup = "{\"nickname\":\"잇슈\",\"email\":\"%s@example.com\",\"password\":\"passw0rd1\"}"
                .formatted(UUID.randomUUID());
        // 게스트 ID 없이 가입해 후기가 없는 계정을 만듦
        String token = body(mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isCreated()))
                .get("accessToken")
                .asText();

        JsonNode response = body(send(guest, get("/api/wear-reviews").header("Authorization", "Bearer " + token)));

        assertThat(response.get("reviews")).isEmpty();
    }

    @Test
    void showsRelatedItemWithoutRaisingItsWeight() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL");
        long id = inspect(guest, Map.of(AxisCode.ROUGHNESS, 4), TriggerCode.WOOL, TriggerCode.ROUGH_TEXTURE);

        JsonNode inspection = body(send(guest, get("/api/inspections/" + id)));
        assertThat(inspection.at("/summary/cautionCount").asInt()).isEqualTo(2);
        assertThat(inspection.at("/summary/safeCount").asInt()).isZero();
        assertThat(inspection.at("/items/0/relatedAxis").isNull()).isTrue();
        assertThat(inspection.at("/items/1/code").asText()).isEqualTo("ROUGH_TEXTURE");
        assertThat(inspection.at("/items/1/relatedAxis").asText()).isEqualTo("ROUGHNESS");
        assertThat(inspection.at("/items/1/note").isNull()).isTrue();
        assertThat(inspection.get("highlightAxes")).isEqualTo(objectMapper.readTree("[\"ROUGHNESS\",\"HEAT\"]"));

        // 나중에 프로필에 넣어도, 고르지 않은 감각 항목은 올리지 않음
        saveProfile(guest, "WOOL", "ROUGH_TEXTURE");
        review(guest, id, UNCOMFORTABLE).andExpect(status().isCreated());
        assertThat(weight(guest, "WOOL")).isEqualTo(1.5);
        assertThat(weight(guest, "ROUGH_TEXTURE")).isEqualTo(1.0);
    }

    @Test
    void suggestsAtEveryThirdUncomfortableInspection() throws Exception {
        UUID guest = UUID.randomUUID();
        List<Integer> suggestedAt = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            // 한 검사에 근거가 여러 개여도 한 번만 셈
            long id = inspect(guest, TriggerCode.ACRYLIC, TriggerCode.ACRYLIC);
            JsonNode suggestions = body(review(guest, id, UNCLASSIFIED)).get("profileSuggestions");
            if (!suggestions.isEmpty()) {
                suggestedAt.add(i);
                assertThat(suggestions).isEqualTo(objectMapper.readTree(
                        "[{\"code\":\"ACRYLIC\",\"label\":\"아크릴\","
                                + "\"reason\":\"아크릴이 들어간 옷에서 불편 기록이 " + i + "번 있었어요\"}]"));
            }
            // 편했다는 후기와 후기가 없는 검사는 세지 않음
            review(guest, inspect(guest, TriggerCode.ACRYLIC), COMFORTABLE).andExpect(status().isCreated());
            inspect(guest, TriggerCode.ACRYLIC);
        }

        assertThat(suggestedAt).containsExactly(3, 6);
    }

    @Test
    void suggestsChosenCodesByTimesChosen() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "PRICKLY_TEXTURE");
        String chosen = "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"PRICKLY_TEXTURE\",\"ROUGH_TEXTURE\"]}";
        when(aiClient.classifyDiscomfort("까끌")).thenReturn(Optional.of(TriggerCode.ROUGH_TEXTURE));
        // STATIC은 매번 탐지되지만 고르지 않으므로 제안하지 않음
        review(guest, inspect(guest, TriggerCode.STATIC), chosen).andExpect(status().isCreated());
        review(guest, inspect(guest, TriggerCode.STATIC), "{\"feeling\":\"UNCOMFORTABLE\",\"otherText\":\"까끌\"}")
                .andExpect(status().isCreated());

        // 탐지되지 않은 검사여도 고른 횟수가 3번이면 제안함. 프로필에 있는 PRICKLY_TEXTURE는 빠짐
        JsonNode third = body(review(guest, inspect(guest), chosen)).get("profileSuggestions");

        assertThat(third).isEqualTo(objectMapper.readTree(
                "[{\"code\":\"ROUGH_TEXTURE\",\"label\":\"거친 소재\","
                        + "\"reason\":\"'거친 소재' 때문에 불편했던 기록이 3번 있었어요\"}]"));
        // 이번에 고르지 않은 코드는 횟수가 3이어도 다시 제안하지 않음
        JsonNode other = body(review(guest, inspect(guest),
                        "{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"]}"))
                .get("profileSuggestions");
        assertThat(other).isEmpty();
    }

    @Test
    void doesNotSuggestMaterialOfProfile() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL");
        for (int i = 0; i < 2; i++) {
            review(guest, inspect(guest, TriggerCode.WOOL, TriggerCode.LINEN), UNCOMFORTABLE);
        }

        JsonNode suggestions = body(review(
                        guest, inspect(guest, TriggerCode.WOOL, TriggerCode.LINEN), UNCOMFORTABLE))
                .get("profileSuggestions");

        // codes.md 순서: 소재 다음에 감각
        assertThat(suggestions.findValuesAsText("code")).containsExactly("LINEN", "PRICKLY_TEXTURE");
    }

    @Test
    void countsOnlyOwnInspections() throws Exception {
        UUID other = UUID.randomUUID();
        for (int i = 0; i < 2; i++) {
            review(other, inspect(other, TriggerCode.LINEN), UNCLASSIFIED);
        }
        UUID guest = UUID.randomUUID();

        JsonNode response = body(review(guest, inspect(guest, TriggerCode.LINEN), UNCLASSIFIED));

        assertThat(response.get("profileSuggestions")).isEmpty();
    }

    /** 주어진 코드가 탐지된 캡처 검사를 만듦. */
    private long inspect(UUID guest, TriggerCode... codes) throws Exception {
        return inspect(guest, Map.of(), codes);
    }

    private long inspect(UUID guest, Map<AxisCode, Integer> axisScores, TriggerCode... codes) throws Exception {
        List<AnalysisResult.Detection> detected = Arrays.stream(codes)
                .map(code -> new AnalysisResult.Detection(code, EvidenceSource.REVIEW, "근거"))
                .toList();
        when(aiClient.analyze(any())).thenReturn(new AnalysisResult("니트", null, List.of(), detected, axisScores));
        return body(mockMvc.perform(multipart("/api/inspections/capture")
                                .file(IMAGE)
                                .header("X-Guest-Id", guest.toString()))
                        .andExpect(status().isCreated()))
                .get("inspectionId")
                .asLong();
    }

    private void reviewedAt(long inspectionId, String time) {
        jdbcTemplate.update("update wear_reviews set created_at = ? where inspection_id = ?", time, inspectionId);
    }

    private void saveProfile(UUID guest, String... codes) throws Exception {
        String triggers = objectMapper.writeValueAsString(codes);
        send(guest, put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"triggers\":" + triggers + "}"))
                .andExpect(status().isOk());
    }

    private ResultActions review(UUID guest, long id, String body) throws Exception {
        return send(guest, post("/api/inspections/" + id + "/wear-review")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions send(UUID guest, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("X-Guest-Id", guest.toString()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void expectError(ResultActions result, int expectedStatus, String code) throws Exception {
        result.andExpect(status().is(expectedStatus));
        assertThat(body(result).get("code").asText()).isEqualTo(code);
    }

    private long reviewCount(long inspectionId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from wear_reviews where inspection_id = ?", Long.class, inspectionId);
    }

    private double weight(UUID guest, String code) {
        return jdbcTemplate.queryForObject(
                "select weight from profile_triggers where trigger_code = ? and user_id = "
                        + "(select id from users where guest_id = ?)",
                Double.class,
                code,
                guest.toString());
    }
}
