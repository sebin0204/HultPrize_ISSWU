package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring의 업로드 크기 제한(장당 10MB, 요청 50MB)은 실제 서버에서만 적용돼 MockMvc로는 확인할 수 없음.
 * 이 경우도 INVALID_INPUT, 400이고 캡처 안내 문구가 나가야 함 (docs/api.md 1-3).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class CaptureUploadLimitTests {

    private static final String LIMIT_MESSAGE = "캡처는 5장까지, 한 장에 8MB 이하로 올려 주세요.";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void explainsFileLargerThanSpringLimit() throws Exception {
        byte[] eleven = new byte[11 * 1024 * 1024];

        HttpResponse<String> response = post(eleven);

        assertInvalid(response, LIMIT_MESSAGE);
    }

    @Test
    void explainsRequestMissingImagesPart() throws Exception {
        HttpResponse<String> response = post(null);

        assertInvalid(response, "캡처는 1~5장까지 올릴 수 있어요.");
    }

    private static void assertInvalid(HttpResponse<String> response, String message) throws Exception {
        assertThat(response.statusCode()).isEqualTo(400);
        JsonNode body = new ObjectMapper().readTree(response.body());
        assertThat(body.get("code").asText()).isEqualTo("INVALID_INPUT");
        assertThat(body.get("message").asText()).isEqualTo(message);
        assertThat(body.has("shopName")).isFalse();
    }

    /** {@code image}가 null이면 images 파트 없이 다른 필드만 보냄. */
    private HttpResponse<String> post(byte[] image) throws Exception {
        String boundary = "----capture" + UUID.randomUUID();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (image == null) {
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"productName\"\r\n\r\n니트\r\n")
                    .getBytes(StandardCharsets.UTF_8));
        } else {
            out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"images\"; filename=\"a.png\"\r\n"
                            + "Content-Type: image/png\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            out.write(image);
            out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/inspections/capture"))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("X-Guest-Id", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofByteArray(out.toByteArray()))
                .build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
    }
}
