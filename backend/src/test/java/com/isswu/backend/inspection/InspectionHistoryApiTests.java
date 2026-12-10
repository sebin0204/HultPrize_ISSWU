package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.DocumentExamples;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.MockAiClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(InspectionHistoryApiTests.MockAi.class)
class InspectionHistoryApiTests {

    private static final String HEADER = "X-Guest-Id";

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

    @Test
    void returnsEmptyListForNewGuest() throws Exception {
        send(UUID.randomUUID(), get("/api/inspections"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"inspections\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void listsOwnInspectionsNewestFirst() throws Exception {
        UUID guest = UUID.randomUUID();
        long first = inspect(guest, "첫 번째");
        long second = inspect(guest, "두 번째");
        long third = inspect(guest, "세 번째");
        inspect(UUID.randomUUID(), "남의 검사");
        // 번호 순서가 아니라 검사 시각으로 정렬하는지 확인함
        jdbcTemplate.update("update inspections set created_at = '2030-01-01 00:00:00' where id = ?", first);

        JsonNode list = history(guest);

        assertThat(ids(list)).containsExactly(first, third, second);
        JsonNode latest = list.get(0);
        assertThat(latest.get("productName").asText()).isEqualTo("첫 번째");
        assertThat(latest.get("createdAt").asText()).isEqualTo("2030-01-01T00:00:00");
        // 프로필이 비어 있어 6개 축 중 3점 이상인 2개가 주의임
        assertThat(latest.get("safeCount").asInt()).isEqualTo(4);
        assertThat(latest.get("cautionCount").asInt()).isEqualTo(2);
        assertThat(latest.get("purchased").asBoolean()).isFalse();
        assertThat(latest.get("wearReviewed").asBoolean()).isFalse();
    }

    @Test
    void hasSameFieldsAsDocumentExample() throws Exception {
        UUID guest = UUID.randomUUID();
        inspect(guest, "니트");

        JsonNode example = DocumentExamples.apiExample("1-5").get("inspections").get(0);

        assertThat(fieldNames(history(guest).get(0))).containsExactlyElementsOf(fieldNames(example));
    }

    @Test
    void marksPurchaseOnlyForThatInspection() throws Exception {
        UUID guest = UUID.randomUUID();
        long bought = inspect(guest, "산 옷");
        long other = inspect(guest, "안 산 옷");

        send(guest, post("/api/inspections/" + bought + "/purchase"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        send(guest, post("/api/inspections/" + bought + "/purchase")).andExpect(status().isNoContent());

        send(guest, get("/api/inspections/" + bought)).andExpect(jsonPath("$.purchased").value(true));
        send(guest, get("/api/inspections/" + other)).andExpect(jsonPath("$.purchased").value(false));
        assertThat(history(guest).get(1).get("purchased").asBoolean()).isTrue();
    }

    @Test
    void cannotMarkInspectionOfOtherUser() throws Exception {
        UUID owner = UUID.randomUUID();
        long id = inspect(owner, "니트");

        expectError(send(UUID.randomUUID(), post("/api/inspections/" + id + "/purchase")), 404, "NOT_FOUND");
        expectError(send(owner, post("/api/inspections/999999/purchase")), 404, "NOT_FOUND");
        expectError(send(owner, post("/api/inspections/abc/purchase")), 400, "INVALID_INPUT");
        expectError(mockMvc.perform(get("/api/inspections")), 400, "INVALID_INPUT");
        send(owner, get("/api/inspections/" + id)).andExpect(jsonPath("$.purchased").value(false));
    }

    private long inspect(UUID guest, String productName) throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "images", "a.png", MediaType.IMAGE_PNG_VALUE,
                new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
        return body(mockMvc.perform(multipart("/api/inspections/capture")
                                .file(image)
                                .param("productName", productName)
                                .header(HEADER, guest.toString()))
                        .andExpect(status().isCreated()))
                .get("inspectionId")
                .asLong();
    }

    private JsonNode history(UUID guest) throws Exception {
        return body(send(guest, get("/api/inspections")).andExpect(status().isOk())).get("inspections");
    }

    private static List<Long> ids(JsonNode list) {
        List<Long> ids = new ArrayList<>();
        list.forEach(entry -> ids.add(entry.get("inspectionId").asLong()));
        return ids;
    }

    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }

    private ResultActions send(UUID guest, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HEADER, guest.toString()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void expectError(ResultActions result, int expectedStatus, String code) throws Exception {
        result.andExpect(status().is(expectedStatus)).andExpect(jsonPath("$.code").value(code));
    }
}
