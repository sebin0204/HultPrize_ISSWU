package com.isswu.backend.inspection;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InspectionMockApiTests {

    private static final String HEADER = "X-Guest-Id";
    private static final MockMultipartFile IMAGE =
            new MockMultipartFile("images", "label.png", MediaType.IMAGE_PNG_VALUE, new byte[] {1, 2, 3});

    @Autowired
    private MockMvc mockMvc;

    @Test
    void urlInspectionReturnsDocumentExample() throws Exception {
        expectExample(perform(postUrl("{\"url\":\"https://example.com/product/123\"}")), 201);
    }

    @Test
    void captureInspectionReturnsDocumentExample() throws Exception {
        expectExample(perform(multipart("/api/inspections/capture").file(IMAGE).file(IMAGE)), 201);
        expectExample(perform(multipart("/api/inspections/capture").file(IMAGE).param("productName", "니트")), 201);
    }

    @Test
    void getReturnsDocumentExample() throws Exception {
        expectExample(perform(get("/api/inspections/12")), 200);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"url\":\"\"}", "not json"})
    void rejectsInvalidUrlRequest(String body) throws Exception {
        expectInvalidInput(perform(postUrl(body)));
    }

    @Test
    void rejectsCaptureWithoutImage() throws Exception {
        expectInvalidInput(perform(multipart("/api/inspections/capture").param("productName", "니트")));
        expectInvalidInput(perform(multipart("/api/inspections/capture")
                .file(new MockMultipartFile("images", new byte[0]))));
    }

    @Test
    void rejectsNonNumericId() throws Exception {
        expectInvalidInput(perform(get("/api/inspections/abc")));
    }

    @Test
    void requiresGuestId() throws Exception {
        expectInvalidInput(mockMvc.perform(get("/api/inspections/12")));
    }

    private MockHttpServletRequestBuilder postUrl(String body) {
        return post("/api/inspections").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HEADER, UUID.randomUUID().toString()));
    }

    private void expectExample(ResultActions result, int expectedStatus) throws Exception {
        result.andExpect(status().is(expectedStatus))
                .andExpect(content().json(documentExample(), JsonCompareMode.STRICT));
    }

    private void expectInvalidInput(ResultActions result) throws Exception {
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    /** docs/api.md 1-4 절의 JSON 예시를 읽음. */
    private static String documentExample() throws IOException {
        String document = Files.readString(Path.of("../docs/api.md"), StandardCharsets.UTF_8);
        Matcher matcher = Pattern.compile("### 1-4\\..*?```json\\R(.*?)```", Pattern.DOTALL).matcher(document);
        if (!matcher.find()) {
            throw new IllegalStateException("api.md에서 1-4 예시를 찾지 못함");
        }
        return matcher.group(1);
    }
}
