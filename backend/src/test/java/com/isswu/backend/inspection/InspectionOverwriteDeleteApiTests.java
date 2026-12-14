package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.MockAiClient;
import com.isswu.backend.crawl.Cm29Fixtures;
import com.isswu.backend.crawl.PageFetcher;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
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

/** 같은 상품 재검사 덮어쓰기와 검사 기록 삭제 (docs/api.md 1-2, 1-5). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(InspectionOverwriteDeleteApiTests.MockAi.class)
class InspectionOverwriteDeleteApiTests {

    private static final String PRODUCT = "https://www.29cm.co.kr/products/123";
    private static final String OTHER_PRODUCT = "https://www.29cm.co.kr/products/456";
    private static final MockMultipartFile IMAGE = new MockMultipartFile(
            "images", "label.png", MediaType.IMAGE_PNG_VALUE,
            new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});

    @TestConfiguration
    static class MockAi {

        @Bean
        @Primary
        AiClient mockAiClient() {
            return new MockAiClient();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private PageFetcher fetcher;

    @BeforeEach
    void serveFakeShop() {
        when(fetcher.fetch(any())).thenAnswer(invocation -> {
            URI uri = invocation.getArgument(0);
            return uri.getHost().startsWith("review-api")
                    ? Cm29Fixtures.reviews("까슬해요")
                    : Cm29Fixtures.page("울 혼방 라운드 니트");
        });
    }

    @Test
    void overwritesRecordOfSameProductAndMovesItToTop() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"WOOL\"]");
        long first = inspect(guest, PRODUCT);
        long other = inspect(guest, OTHER_PRODUCT);
        jdbcTemplate.update("update inspections set created_at = '2026-01-01 00:00:00' where id = ?", first);
        jdbcTemplate.update("update inspections set created_at = '2026-01-02 00:00:00' where id = ?", other);
        saveProfile(guest, "[\"NECK_TAG\",\"LINEN\"]");

        // 링크 글자가 달라도 상품 번호가 같으면 같은 상품임
        JsonNode again = body(inspectResult(guest, PRODUCT + "?from=share").andExpect(status().isCreated()));

        assertThat(again.get("inspectionId").asLong()).isEqualTo(first);
        assertThat(again.get("createdAt").asText()).isGreaterThan("2026-01-02T00:00:00");
        assertThat(again.at("/product/url").asText()).isEqualTo(PRODUCT + "?from=share");
        assertThat(again.get("items").findValuesAsText("code")).containsExactlyInAnyOrder("NECK_TAG", "LINEN");
        assertThat(historyIds(guest)).containsExactly(first, other);
        assertThat(body(send(guest, get("/api/inspections/" + first)))).isEqualTo(again);
        assertThat(count("inspection_items", first)).isEqualTo(2);
        assertThat(count("inspection_detections", first)).isEqualTo(3);
    }

    @Test
    void overwritesOnlyTheNewestOfExistingDuplicates() throws Exception {
        UUID guest = UUID.randomUUID();
        long older = inspect(guest, PRODUCT);
        send(guest, post("/api/inspections/" + older + "/purchase")).andExpect(status().isNoContent());
        long newer = inspect(guest, PRODUCT);
        jdbcTemplate.update("update inspections set purchased = false where id = ?", older);

        assertThat(inspect(guest, PRODUCT)).isEqualTo(newer);
        assertThat(historyIds(guest)).containsExactlyInAnyOrder(older, newer);
    }

    @Test
    void keepsPurchasedRecordAndCreatesNewOne() throws Exception {
        UUID guest = UUID.randomUUID();
        long purchased = inspect(guest, PRODUCT);
        send(guest, post("/api/inspections/" + purchased + "/purchase")).andExpect(status().isNoContent());

        long created = inspect(guest, PRODUCT);

        assertThat(created).isNotEqualTo(purchased);
        assertThat(inspect(guest, PRODUCT)).isEqualTo(created);
        assertThat(historyIds(guest)).containsExactlyInAnyOrder(purchased, created);
    }

    @Test
    void keepsReviewedRecordAndCreatesNewOne() throws Exception {
        UUID guest = UUID.randomUUID();
        long reviewed = inspect(guest, PRODUCT);
        review(guest, reviewed);

        long created = inspect(guest, PRODUCT);

        assertThat(created).isNotEqualTo(reviewed);
        assertThat(historyIds(guest)).containsExactlyInAnyOrder(reviewed, created);
    }

    @Test
    void createsNewRecordForEveryCapture() throws Exception {
        UUID guest = UUID.randomUUID();

        assertThat(capture(guest)).isNotEqualTo(capture(guest));
        assertThat(historyIds(guest)).hasSize(2);
    }

    @Test
    void createsNewRecordForOtherProduct() throws Exception {
        UUID guest = UUID.randomUUID();

        assertThat(inspect(guest, PRODUCT)).isNotEqualTo(inspect(guest, OTHER_PRODUCT));
        assertThat(historyIds(guest)).hasSize(2);
    }

    @Test
    void separatesGuestsAndAccounts() throws Exception {
        UUID guest = UUID.randomUUID();
        long ofGuest = inspect(guest, PRODUCT);
        String signup = "{\"nickname\":\"잇슈\",\"email\":\"%s@example.com\",\"password\":\"passw0rd1\"}"
                .formatted(UUID.randomUUID());
        // 게스트 ID 없이 가입한 새 계정
        String token = body(mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signup))
                .andExpect(status().isCreated()))
                .get("accessToken")
                .asText();

        long ofAccount = body(send(guest, inspection(PRODUCT).header("Authorization", "Bearer " + token)))
                .get("inspectionId")
                .asLong();
        long ofOtherGuest = inspect(UUID.randomUUID(), PRODUCT);

        assertThat(List.of(ofGuest, ofAccount, ofOtherGuest)).doesNotHaveDuplicates();
        assertThat(historyIds(guest)).containsExactly(ofGuest);
    }

    @Test
    void deletesRecordWithPurchaseAndReviewButKeepsWeightAndCache() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "[\"WOOL\"]");
        long id = inspect(guest, PRODUCT);
        long kept = inspect(guest, OTHER_PRODUCT);
        send(guest, post("/api/inspections/" + id + "/purchase")).andExpect(status().isNoContent());
        review(guest, id);
        long cached = cacheRows();

        send(guest, delete("/api/inspections/" + id)).andExpect(status().isNoContent());

        assertThat(historyIds(guest)).containsExactly(kept);
        send(guest, get("/api/inspections/" + id)).andExpect(status().isNotFound());
        assertThat(body(send(guest, get("/api/wear-reviews"))).get("reviews")).isEmpty();
        for (String table : List.of("wear_reviews", "inspection_items", "inspection_detections")) {
            assertThat(count(table, id)).as(table).isZero();
        }
        assertThat(cacheRows()).isEqualTo(cached);
        assertThat(body(send(guest, get("/api/profile"))).get("triggers").toString()).isEqualTo("[\"WOOL\"]");
        assertThat(jdbcTemplate.queryForObject(
                        "select weight from profile_triggers where user_id = (select id from users where guest_id = ?)",
                        Double.class,
                        guest.toString()))
                .isEqualTo(1.5);
        send(guest, delete("/api/inspections/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void cannotDeleteRecordOfOtherUser() throws Exception {
        UUID owner = UUID.randomUUID();
        long id = inspect(owner, PRODUCT);

        JsonNode error = body(send(UUID.randomUUID(), delete("/api/inspections/" + id))
                .andExpect(status().isNotFound()));

        assertThat(error.get("code").asText()).isEqualTo("NOT_FOUND");
        assertThat(historyIds(owner)).containsExactly(id);
    }

    private static MockHttpServletRequestBuilder inspection(String url) {
        return post("/api/inspections")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"" + url + "\"}");
    }

    private ResultActions inspectResult(UUID guest, String url) throws Exception {
        return send(guest, inspection(url));
    }

    private long inspect(UUID guest, String url) throws Exception {
        return body(inspectResult(guest, url).andExpect(status().isCreated())).get("inspectionId").asLong();
    }

    private long capture(UUID guest) throws Exception {
        return body(send(guest, multipart("/api/inspections/capture").file(IMAGE)).andExpect(status().isCreated()))
                .get("inspectionId")
                .asLong();
    }

    private void review(UUID guest, long id) throws Exception {
        send(guest, post("/api/inspections/" + id + "/wear-review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"feeling\":\"UNCOMFORTABLE\",\"discomforts\":[\"PRICKLY_TEXTURE\"]}"))
                .andExpect(status().isCreated());
    }

    private void saveProfile(UUID guest, String triggers) throws Exception {
        send(guest, put("/api/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"triggers\":" + triggers + "}"))
                .andExpect(status().isOk());
    }

    private List<Long> historyIds(UUID guest) throws Exception {
        List<Long> ids = new ArrayList<>();
        body(send(guest, get("/api/inspections")))
                .get("inspections")
                .forEach(entry -> ids.add(entry.get("inspectionId").asLong()));
        return ids;
    }

    private long count(String table, long inspectionId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from " + table + " where inspection_id = ?", Long.class, inspectionId);
    }

    private long cacheRows() {
        return jdbcTemplate.queryForObject("select count(*) from analysis_cache", Long.class);
    }

    private ResultActions send(UUID guest, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("X-Guest-Id", guest.toString()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}
