package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.DocumentExamples;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.MockAiClient;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.MaterialFilter;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.crawl.Cm29Fixtures;
import com.isswu.backend.crawl.PageFetcher;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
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
@Import(SharedReviewApiTests.MockAi.class)
class SharedReviewApiTests {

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

    private static final AtomicLong PRODUCTS = new AtomicLong(700_000);
    /** 상품 번호별 가짜 상품 이름. 없으면 "시험 니트". */
    private static final Map<Long, String> NAMES = new java.util.concurrent.ConcurrentHashMap<>();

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

    /** 토큰이 있으면 계정, 없으면 게스트. */
    private record Person(String header, String value, String email) {
    }

    @BeforeEach
    void clearSharedReviews() {
        reset(aiClient);
        jdbcTemplate.update("delete from analysis_cache");
        jdbcTemplate.update("delete from product_garments");
        jdbcTemplate.update("update wear_reviews set shared = false");
        NAMES.clear();
        when(fetcher.fetch(any())).thenAnswer(invocation -> {
            URI uri = invocation.getArgument(0);
            if (uri.getHost().startsWith("review-api")) {
                return Cm29Fixtures.reviews("까슬해요");
            }
            String id = uri.getPath().replaceAll("\\D+", "");
            return Cm29Fixtures.page(NAMES.getOrDefault(id.isEmpty() ? 0L : Long.parseLong(id), "시험 니트"));
        });
    }

    @Test
    void turnsSharingOnAndOff() throws Exception {
        Person author = account("작성자");
        long inspection = inspect(author, newProduct(), List.of(), List.of());

        send(author, review(inspection, "\"feeling\":\"COMFORTABLE\"")).andExpect(status().isCreated());
        JsonNode mine = ok(author, get("/api/inspections/" + inspection));
        assertThat(mine.at("/wearReview/shared").asBoolean()).isFalse();
        assertThat(mine.at("/wearReview/shareable").asBoolean()).isTrue();
        assertThat(total(author, "")).isZero();

        assertThat(ok(author, share(inspection, true)).toString()).isEqualTo("{\"shared\":true}");
        assertThat(total(author, "")).isEqualTo(1);
        assertThat(ok(author, get("/api/wear-reviews")).at("/reviews/0/shared").asBoolean()).isTrue();

        assertThat(ok(author, share(inspection, false)).toString()).isEqualTo("{\"shared\":false}");
        assertThat(total(author, "")).isZero();
        expectError(send(author, put(sharedPath(inspection))
                .contentType(MediaType.APPLICATION_JSON).content("{}")), 400, "INVALID_INPUT");
    }

    @Test
    void rejectsSharingByGuestCaptureAndStranger() throws Exception {
        Person guest = guest();
        long guestInspection = inspect(guest, newProduct(), List.of(), List.of());
        // 거절하면 후기도 저장하지 않음
        expectError(send(guest, review(guestInspection, "\"feeling\":\"COMFORTABLE\",\"shared\":true")),
                401, "UNAUTHORIZED");
        assertThat(ok(guest, get("/api/inspections/" + guestInspection)).get("wearReview").isNull()).isTrue();
        send(guest, review(guestInspection, "\"feeling\":\"COMFORTABLE\"")).andExpect(status().isCreated());
        expectError(send(guest, share(guestInspection, true)), 401, "UNAUTHORIZED");
        ok(guest, share(guestInspection, false));
        assertThat(ok(guest, get("/api/wear-reviews")).at("/reviews/0/shareable").asBoolean()).isFalse();

        Person author = account("작성자");
        long capture = body(send(author, multipart("/api/inspections/capture").file(IMAGE)))
                .get("inspectionId").asLong();
        JsonNode error = body(send(author, review(capture, "\"feeling\":\"COMFORTABLE\",\"shared\":true")));
        assertThat(error.get("code").asText()).isEqualTo("INVALID_INPUT");
        assertThat(error.get("message").asText()).isEqualTo("캡처로 검사한 옷은 공유할 수 없어요");
        send(author, review(capture, "\"feeling\":\"COMFORTABLE\"")).andExpect(status().isCreated());
        expectError(send(author, share(capture, true)), 400, "INVALID_INPUT");
        JsonNode result = ok(author, get("/api/inspections/" + capture));
        assertThat(result.at("/wearReview/shareable").asBoolean()).isFalse();
        assertThat(result.get("sharedReviews").isNull()).isTrue();

        Person stranger = account("낯선이");
        expectError(send(stranger, share(capture, true)), 404, "NOT_FOUND");
        expectError(send(stranger, share(capture, false)), 404, "NOT_FOUND");
        long unreviewed = inspect(author, newProduct(), List.of(), List.of());
        expectError(send(author, share(unreviewed, true)), 404, "NOT_FOUND");
    }

    @Test
    void neverExposesPrivateValues() throws Exception {
        Person author = account("작성자");
        send(author, put("/api/profile").contentType(MediaType.APPLICATION_JSON)
                .content("{\"triggers\":[\"WOOL\",\"NECK_TIGHT\"],\"customNote\":\"비밀프로필메모\",\"dailyImpact\":5}"))
                .andExpect(status().isOk());
        long product = newProduct();
        long inspection = inspect(author, product, List.of(), List.of(), "?utm_source=private-query");
        doReturn(Optional.of(TriggerCode.THICK_SEAM)).when(aiClient).classifyDiscomfort(anyString());
        send(author, review(inspection, "\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"ROUGH_TEXTURE\"],"
                + "\"otherText\":\"비밀직접입력\",\"bodyParts\":[\"NECK\"],\"content\":\"공개후기글\",\"rating\":2,\"shared\":true"))
                .andExpect(status().isCreated());

        Person viewer = account("보는이");
        profile(viewer, "[\"WOOL\"]");
        List<JsonNode> responses = new ArrayList<>();
        for (Person person : List.of(viewer, guest())) {
            responses.add(ok(person, get("/api/shared-reviews")));
            responses.add(ok(person, get("/api/products/29CM/" + product + "/shared-reviews")));
            long own = inspect(person, product, List.of(), List.of());
            responses.add(ok(person, get("/api/inspections/" + own)).get("sharedReviews"));
        }
        // 세 번째마다 있는 결과지 요약에는 후기 목록이 없음
        for (int i = 0; i < responses.size(); i++) {
            if (i % 3 != 2) {
                assertThat(responses.get(i).toString()).contains("작성자", "https://www.29cm.co.kr/products/" + product);
            }
        }
        assertThat(responses).allSatisfy(response -> assertThat(response.toString())
                .doesNotContain("비밀", author.email(), "utm_source", "memo", "otherText", "email",
                        "inspectionId", "customNote", "dailyImpact", "triggers", "weight"));

        // 후기 글은 공유한 글이라 목록과 옷별 후기에는 나가고, 결과지 요약에는 후기가 없음
        assertThat(responses.get(0).toString()).contains("공개후기글");
        assertThat(responses.get(1).toString()).contains("공개후기글");
        // 문서 예시와 같은 필드만 내보냄
        assertThat(fieldNames(responses.get(0))).isEqualTo(fieldNames(DocumentExamples.apiExample("1-10")));
        assertThat(fieldNames(responses.get(0).at("/reviews/0")))
                .isEqualTo(fieldNames(DocumentExamples.apiExample("1-10").at("/reviews/0")));
        assertThat(fieldNames(responses.get(1))).isEqualTo(fieldNames(DocumentExamples.apiExample("1-11")));
        JsonNode card = responses.get(0).at("/reviews/0");
        assertThat(card.get("otherCode").asText()).isEqualTo("THICK_SEAM");
        assertThat(card.get("mine").asBoolean()).isFalse();
    }

    @Test
    void changesNickname() throws Exception {
        Person author = account("처음");
        sharedReview(author, newProduct(), "\"feeling\":\"COMFORTABLE\"");

        assertThat(ok(author, nickname("  새이름 ")).get("nickname").asText()).isEqualTo("새이름");
        assertThat(ok(author, get("/api/me")).get("nickname").asText()).isEqualTo("새이름");
        assertThat(ok(guest(), get("/api/shared-reviews")).at("/reviews/0/nickname").asText()).isEqualTo("새이름");

        for (String invalid : List.of("\"가\"", "\"가나다라마바사아자차카\"", "\"   \"", "null")) {
            expectError(send(author, put("/api/me").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"nickname\":" + invalid + "}")), 400, "INVALID_INPUT");
        }
        expectError(send(guest(), nickname("게스트")), 401, "UNAUTHORIZED");
        ok(account("다른이"), nickname("새이름")); // 중복 허용
    }

    @Test
    void filtersReviews() throws Exception {
        Person author = account("작성자");
        profile(author, "[\"ROUGH_TEXTURE\"]");
        Person other = account("남남");
        profile(other, "[\"STATIC\"]");

        long knit = newProduct();
        garment(GarmentType.TOP);
        sharedReview(author, knit, "\"feeling\":\"COMFORTABLE\",\"rating\":5",
                List.of(new AnalysisResult.Material(TriggerCode.WOOL, "울", 30)), List.of());
        long pants = newProduct();
        garment(GarmentType.BOTTOM);
        sharedReview(other, pants, "\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"CHAFING\"],\"rating\":3",
                List.of(new AnalysisResult.Material(null, "폴리아미드", 100)), List.of());
        long unknown = newProduct();
        garment(null);
        sharedReview(other, unknown, "\"feeling\":\"COMFORTABLE\"");

        Person viewer = account("보는이");
        profile(viewer, "[\"ROUGH_TEXTURE\",\"WOOL\"]");

        assertThat(products(viewer, "")).containsExactly(unknown, pants, knit); // 최신순
        assertThat(products(viewer, "?comfortable=true")).containsExactly(unknown, knit);
        assertThat(products(viewer, "?comfortable=false")).containsExactly(unknown, pants, knit);
        assertThat(products(viewer, "?similar=true")).containsExactly(knit);
        assertThat(products(viewer, "?garmentType=TOP,BOTTOM")).containsExactly(pants, knit);
        assertThat(products(viewer, "?garmentType=OTHER")).containsExactly(unknown);
        assertThat(products(viewer, "?material=WOOL,NYLON")).containsExactly(pants, knit);
        assertThat(products(viewer, "?material=COTTON")).isEmpty();
        assertThat(products(viewer, "?minRating=3")).containsExactly(pants, knit);
        assertThat(products(viewer, "?minRating=4")).containsExactly(knit);
        assertThat(products(viewer, "?excludeMyMaterials=true")).containsExactly(pants);
        assertThat(products(viewer, "?comfortable=true&similar=true&garmentType=TOP&material=WOOL&minRating=4"))
                .containsExactly(knit);
        assertThat(products(viewer, "?comfortable=true&garmentType=BOTTOM")).isEmpty();
        assertThat(total(viewer, "?comfortable=true")).isEqualTo(2);
    }

    @Test
    void searchesProductNames() throws Exception {
        Person author = account("작성자");
        long knit = newProduct();
        NAMES.put(knit, "울 혼방 라운드 니트");
        long pants = newProduct();
        NAMES.put(pants, "코튼 와이드 팬츠");
        long english = newProduct();
        NAMES.put(english, "Cashmere Knit Cardigan");
        sharedReview(author, knit, "\"feeling\":\"COMFORTABLE\"");
        sharedReview(author, pants, "\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"STATIC\"]");
        sharedReview(author, english, "\"feeling\":\"COMFORTABLE\"");
        Person viewer = guest();

        assertThat(products(viewer, "?q=니트")).containsExactly(knit);
        // 공백으로 나눈 단어가 모두 들어 있으면 순서와 상관없이 맞음
        assertThat(products(viewer, "?q=울 니트")).containsExactly(knit);
        assertThat(products(viewer, "?q=니트 울")).containsExactly(knit);
        assertThat(products(viewer, "?q=울 팬츠")).isEmpty();
        // 대소문자를 구분하지 않고 앞뒤 공백은 자름
        assertThat(products(viewer, "?q=  CASHMERE knit ")).containsExactly(english);
        // 비어 있으면 안 보낸 것으로 봄
        assertThat(products(viewer, "?q=   ")).containsExactly(english, pants, knit);
        // 다른 필터와 함께 씀
        assertThat(products(viewer, "?q=니트&comfortable=true")).containsExactly(knit);
        assertThat(products(viewer, "?q=팬츠&comfortable=true")).isEmpty();
        assertThat(total(viewer, "?q=니트")).isEqualTo(1);
        // 이름이 없는 상품은 검색에 걸리지 않음
        jdbcTemplate.update("update inspections set product_name = null where product_url like ?", "%/products/" + knit);
        assertThat(products(viewer, "?q=니트")).isEmpty();
        assertThat(products(viewer, "")).hasSize(3);
    }

    @Test
    void limitsSearchTextToFiftyCharacters() throws Exception {
        assertThat(products(guest(), "?q=" + "가".repeat(50))).isEmpty();
        assertThat(products(guest(), "?q= " + "가".repeat(50) + " ")).isEmpty(); // 자른 뒤 50자
        expectError(send(guest(), get("/api/shared-reviews?q=" + "가".repeat(51))), 400, "INVALID_INPUT");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "page=0", "page=-1", "page=a", "similar=yes", "comfortable=1", "garmentType=HAT", "material=SILK",
        "material=WOOL,", "excludeMyMaterials=", "minRating=2", "minRating=5"
    })
    void rejectsUnknownFilterValues(String query) throws Exception {
        expectError(send(guest(), get("/api/shared-reviews?" + query)), 400, "INVALID_INPUT");
    }

    @Test
    void pagesByTwentyWithTotalCount() throws Exception {
        Person author = account("작성자");
        long product = newProduct();
        for (int i = 0; i < 21; i++) {
            sharedReview(author, product, "\"feeling\":\"COMFORTABLE\"");
        }

        JsonNode first = ok(author, get("/api/shared-reviews"));
        assertThat(first.get("totalCount").asInt()).isEqualTo(21);
        assertThat(first.get("page").asInt()).isEqualTo(1);
        assertThat(first.get("hasNext").asBoolean()).isTrue();
        assertThat(first.get("reviews")).hasSize(20);
        JsonNode second = ok(author, get("/api/shared-reviews?page=2"));
        assertThat(second.get("totalCount").asInt()).isEqualTo(21);
        assertThat(second.get("hasNext").asBoolean()).isFalse();
        assertThat(second.get("reviews")).hasSize(1);
        assertThat(second.at("/reviews/0/reviewId").asLong())
                .isLessThan(first.at("/reviews/19/reviewId").asLong());
        assertThat(ok(author, get("/api/shared-reviews?page=3")).get("reviews")).isEmpty();
        JsonNode ofProduct = ok(author, get("/api/products/29CM/" + product + "/shared-reviews?page=2"));
        assertThat(ofProduct.at("/summary/totalCount").asInt()).isEqualTo(21);
        assertThat(ofProduct.get("reviews")).hasSize(1);
    }

    @Test
    void comparesSensesWithCurrentProfiles() throws Exception {
        long product = newProduct();
        Person viewer = account("보는이");
        profile(viewer, "[\"WOOL\",\"STATIC\"]");
        sharedReview(viewer, product, "\"feeling\":\"COMFORTABLE\"");
        Person similar = account("비슷");
        profile(similar, "[\"STATIC\",\"CHAFING\"]");
        sharedReview(similar, product, "\"feeling\":\"COMFORTABLE\"");
        sharedReview(similar, product, "\"feeling\":\"COMFORTABLE\"");
        Person different = account("다름");
        profile(different, "[\"LINEN\"]");
        sharedReview(different, product, "\"feeling\":\"COMFORTABLE\"");
        String path = "/api/products/29CM/" + product + "/shared-reviews";

        JsonNode mine = ok(viewer, get(path));
        assertThat(mine.get("similarAvailable").asBoolean()).isTrue();
        assertThat(mine.at("/summary/similarCount").asInt()).isEqualTo(1); // 사람 수이고 나는 뺌
        assertThat(mine.get("reviews")).extracting(card -> card.get("similarSense").asBoolean())
                .containsExactly(false, true, true, false);
        assertThat(mine.get("reviews")).extracting(card -> card.get("mine").asBoolean())
                .containsExactly(false, false, false, true);
        assertThat(total(viewer, "?similar=true")).isEqualTo(2);

        for (Person person : List.of(account("빈프로필"), guest())) {
            JsonNode response = ok(person, get(path + "?similar=true"));
            assertThat(response.get("similarAvailable").asBoolean()).isFalse();
            assertThat(response.at("/summary/similarCount").isNull()).isTrue();
            assertThat(total(person, "?similar=true")).isEqualTo(4);
            assertThat(response.get("reviews")).allSatisfy(
                    card -> assertThat(card.get("similarSense").asBoolean()).isFalse());
        }

        profile(similar, "[\"LINEN\"]");
        assertThat(ok(viewer, get(path)).at("/summary/similarCount").asInt()).isZero();
    }

    @Test
    void excludesDislikedAndUnreadMaterials() throws Exception {
        Person author = account("작성자");
        long wool = newProduct();
        sharedReview(author, wool, "\"feeling\":\"COMFORTABLE\"",
                List.of(new AnalysisResult.Material(TriggerCode.WOOL, "wool", null)), List.of());
        long brushed = newProduct(); // 상품 정보에서만 탐지한 소재
        sharedReview(author, brushed, "\"feeling\":\"COMFORTABLE\"",
                List.of(new AnalysisResult.Material(null, "Cotton", 100)),
                List.of(new AnalysisResult.Detection(TriggerCode.BRUSHED, EvidenceSource.PRODUCT, "기모")));
        long reviewOnly = newProduct(); // 리뷰에서만 탐지한 소재는 옷의 소재로 보지 않음
        sharedReview(author, reviewOnly, "\"feeling\":\"COMFORTABLE\"",
                List.of(new AnalysisResult.Material(null, "모달", 100)),
                List.of(new AnalysisResult.Detection(TriggerCode.BRUSHED, EvidenceSource.REVIEW, "기모 같아요")));
        long unread = newProduct();
        sharedReview(author, unread, "\"feeling\":\"COMFORTABLE\"");
        String exclude = "?excludeMyMaterials=true";

        Person noProfile = guest();
        assertThat(products(noProfile, exclude)).containsExactly(unread, reviewOnly, brushed, wool);
        Person noMaterial = guest();
        profile(noMaterial, "[\"STATIC\"]");
        assertThat(products(noMaterial, exclude)).containsExactly(unread, reviewOnly, brushed, wool);
        Person disliking = guest();
        profile(disliking, "[\"WOOL\",\"BRUSHED\"]");
        assertThat(products(disliking, exclude)).containsExactly(reviewOnly);
        assertThat(products(noProfile, "?material=BRUSHED")).containsExactly(brushed);
        assertThat(products(noProfile, "?material=COTTON")).containsExactly(brushed);
    }

    @Test
    void matchesMaterialNamesAsInCodes() {
        Map<String, MaterialFilter> expected = Map.of(
                "면", MaterialFilter.COTTON, "순면", MaterialFilter.COTTON, "코튼 혼방", MaterialFilter.COTTON,
                "COTTON", MaterialFilter.COTTON, "폴리아미드", MaterialFilter.NYLON,
                "Polyamide", MaterialFilter.NYLON, "캐시미어", MaterialFilter.CASHMERE,
                "Cashmere", MaterialFilter.CASHMERE);

        expected.forEach((name, filter) -> assertThat(MaterialFilter.ofName(name)).containsExactly(filter));
        for (String name : List.of("모달", "실크", "화면", "표면", "아세테이트")) {
            assertThat(MaterialFilter.ofName(name)).isEmpty();
        }
    }

    @Test
    void summarizesProductAndPreviewsTwoNewestOnResult() throws Exception {
        long product = newProduct();
        String path = "/api/products/29CM/" + product + "/shared-reviews";
        Person viewer = account("보는이");
        long own = inspect(viewer, product, List.of(), List.of());

        JsonNode none = ok(viewer, get("/api/inspections/" + own)).get("sharedReviews");
        assertThat(none.get("totalCount").asInt()).isZero();
        assertThat(none.get("productId").asLong()).isEqualTo(product);
        assertThat(none.has("preview")).isFalse();
        assertThat(none.get("topDiscomforts")).isEmpty();
        assertThat(ok(viewer, get(path)).at("/summary/totalCount").asInt()).isZero();

        sharedReview(account("편한이"), product, "\"feeling\":\"COMFORTABLE\"");
        uncomfortable(product, "[\"CHAFING\",\"STATIC\"]", null);
        uncomfortable(product, "[\"CHAFING\",\"ROUGH_TEXTURE\"]", TriggerCode.CHAFING);
        uncomfortable(product, "[\"NECK_TIGHT\"]", TriggerCode.STATIC);
        uncomfortable(product, "[\"CHAFING\"]", null);

        JsonNode summary = ok(viewer, get(path)).get("summary");
        assertThat(summary.get("totalCount").asInt()).isEqualTo(5);
        assertThat(summary.get("comfortableCount").asInt()).isEqualTo(1);
        assertThat(summary.get("uncomfortableCount").asInt()).isEqualTo(4);
        // 개수가 같으면 codes.md 순서. 한 후기 안에서 겹치면 한 번만 셈
        assertThat(summary.get("topDiscomforts").toString()).isEqualTo(
                "[{\"code\":\"CHAFING\",\"count\":3},{\"code\":\"STATIC\",\"count\":2},"
                        + "{\"code\":\"NECK_TIGHT\",\"count\":1}]");

        JsonNode section = ok(viewer, get("/api/inspections/" + own)).get("sharedReviews");
        assertThat(section.get("totalCount").asInt()).isEqualTo(5);
        assertThat(section.has("preview")).isFalse(); // 목록은 1-11로 불러옴
        // 링크 검사 응답에도 담김
        assertThat(body(send(viewer, link(product, ""))).at("/sharedReviews/totalCount").asInt()).isEqualTo(5);

        expectError(send(viewer, get("/api/products/MUSINSA/1/shared-reviews")), 400, "INVALID_INPUT");
        expectError(send(viewer, get("/api/products/29CM/abc/shared-reviews")), 400, "INVALID_INPUT");
    }

    @Test
    void removesSharedReviewWithInspection() throws Exception {
        Person author = account("작성자");
        long product = newProduct();
        long inspection = sharedReview(author, product, "\"feeling\":\"COMFORTABLE\"");

        send(author, delete("/api/inspections/" + inspection)).andExpect(status().isNoContent());

        assertThat(total(author, "")).isZero();
        assertThat(ok(author, get("/api/products/29CM/" + product + "/shared-reviews"))
                .at("/summary/totalCount").asInt()).isZero();
    }

    @Test
    void classifiesGarmentOncePerProduct() throws Exception {
        long product = newProduct();
        Person person = guest();

        // 분류를 못 해도 검사는 정상이고 다음 검사 때 다시 부름
        send(person, link(product, "")).andExpect(status().isCreated());
        doReturn(Optional.of(GarmentType.TOP)).when(aiClient).classifyGarment("시험 니트");
        send(person, link(product, "")).andExpect(status().isCreated());
        send(guest(), link(product, "")).andExpect(status().isCreated());

        verify(aiClient, times(2)).classifyGarment("시험 니트");
        assertThat(jdbcTemplate.queryForObject("select garment_type from product_garments", String.class))
                .isEqualTo("TOP");
        send(person, multipart("/api/inspections/capture").file(IMAGE)).andExpect(status().isCreated());
        verify(aiClient, times(2)).classifyGarment(anyString());
    }

    @Test
    void keepsInspectionWhenGarmentClassificationBreaks() throws Exception {
        doThrow(new IllegalStateException("boom")).when(aiClient).classifyGarment(anyString());

        send(guest(), link(newProduct(), "")).andExpect(status().isCreated());
    }

    private static long newProduct() {
        return PRODUCTS.incrementAndGet();
    }

    private Person guest() {
        return new Person("X-Guest-Id", UUID.randomUUID().toString(), null);
    }

    private Person account(String nickname) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        JsonNode response = body(mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("nickname", nickname, "email", email, "password", "abcd1234"))))
                .andExpect(status().isCreated()));
        return new Person(HttpHeaders.AUTHORIZATION, "Bearer " + response.get("accessToken").asText(), email);
    }

    private void profile(Person person, String triggers) throws Exception {
        send(person, put("/api/profile").contentType(MediaType.APPLICATION_JSON)
                .content("{\"triggers\":" + triggers + "}")).andExpect(status().isOk());
    }

    private void garment(GarmentType type) {
        doReturn(Optional.ofNullable(type)).when(aiClient).classifyGarment(anyString());
    }

    private static MockHttpServletRequestBuilder link(long product, String query) {
        return post("/api/inspections").contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://www.29cm.co.kr/products/" + product + query + "\"}");
    }

    private long inspect(Person person, long product, List<AnalysisResult.Material> materials,
            List<AnalysisResult.Detection> detections) throws Exception {
        return inspect(person, product, materials, detections, "");
    }

    private long inspect(Person person, long product, List<AnalysisResult.Material> materials,
            List<AnalysisResult.Detection> detections, String query) throws Exception {
        jdbcTemplate.update("delete from analysis_cache");
        doReturn(new AnalysisResult("시험 니트", null, materials, detections, Map.of()))
                .when(aiClient).analyze(any());
        return body(send(person, link(product, query)).andExpect(status().isCreated()))
                .get("inspectionId").asLong();
    }

    private static MockHttpServletRequestBuilder review(long inspection, String fields) {
        return post("/api/inspections/" + inspection + "/wear-review")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{" + fields + "}");
    }

    private long sharedReview(Person person, long product, String fields) throws Exception {
        return sharedReview(person, product, fields, List.of(), List.of());
    }

    private long sharedReview(Person person, long product, String fields,
            List<AnalysisResult.Material> materials, List<AnalysisResult.Detection> detections) throws Exception {
        long inspection = inspect(person, product, materials, detections);
        send(person, review(inspection, fields + ",\"shared\":true")).andExpect(status().isCreated());
        return inspection;
    }

    private void uncomfortable(long product, String discomforts, TriggerCode other) throws Exception {
        String text = "";
        if (other != null) {
            doReturn(Optional.of(other)).when(aiClient).classifyDiscomfort(anyString());
            text = ",\"otherText\":\"직접\"";
        }
        sharedReview(account("불편"), product,
                "\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":" + discomforts + text);
    }

    private static String sharedPath(long inspection) {
        return "/api/inspections/" + inspection + "/wear-review/shared";
    }

    private static MockHttpServletRequestBuilder share(long inspection, boolean shared) {
        return put(sharedPath(inspection)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"shared\":" + shared + "}");
    }

    private static MockHttpServletRequestBuilder nickname(String nickname) {
        return put("/api/me").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"" + nickname + "\"}");
    }

    private int total(Person person, String query) throws Exception {
        return ok(person, get("/api/shared-reviews" + query)).get("totalCount").asInt();
    }

    private List<Long> products(Person person, String query) throws Exception {
        List<Long> products = new ArrayList<>();
        ok(person, get("/api/shared-reviews" + query)).get("reviews")
                .forEach(card -> products.add(card.at("/product/productId").asLong()));
        return products;
    }

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    private ResultActions send(Person person, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(person.header(), person.value()));
    }

    private JsonNode ok(Person person, MockHttpServletRequestBuilder request) throws Exception {
        return body(send(person, request).andExpect(status().isOk()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void expectError(ResultActions result, int expectedStatus, String code) throws Exception {
        assertThat(result.andReturn().getResponse().getStatus()).isEqualTo(expectedStatus);
        assertThat(body(result).get("code").asText()).isEqualTo(code);
    }
}
