package com.isswu.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.ai.AiClient;
import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.user.User;
import com.isswu.backend.user.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTests {

    private static final String PASSWORD = "example1234";
    private static final MockMultipartFile IMAGE = new MockMultipartFile(
            "images", "label.png", MediaType.IMAGE_PNG_VALUE,
            new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtTokens jwtTokens;

    @Value("${JWT_SECRET}")
    private String secret;

    @MockitoBean
    private AiClient aiClient;

    @Test
    void signsUpAndStoresHashedPasswordWithLowercaseEmail() throws Exception {
        String email = newEmail();

        JsonNode response = body(signup("  잇슈  ", email.toUpperCase(), PASSWORD, null)
                .andExpect(status().isCreated()));

        assertThat(response.at("/user/nickname").asText()).isEqualTo("잇슈");
        assertThat(response.at("/user/email").asText()).isEqualTo(email);
        User saved = userRepository.findByEmail(email).orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2").doesNotContain(PASSWORD);
        me(response.get("accessToken").asText())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("잇슈"))
                .andExpect(jsonPath("$.email").value(email));
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", delimiter = '|', value = {
        "null | a@b.co | example1234",
        "가 | a@b.co | example1234",
        "'  가  ' | a@b.co | example1234",
        "가나다라마바사아자차카 | a@b.co | example1234",
        "잇슈 | null | example1234",
        "잇슈 | ab.co | example1234",
        "잇슈 | a@b | example1234",
        "잇슈 | 'a @b.co' | example1234",
        "잇슈 | a@b.co | null",
        "잇슈 | a@b.co | abc1234",
        "잇슈 | a@b.co | abcdefgh",
        "잇슈 | a@b.co | 12345678",
        "잇슈 | a@b.co | 가나다라마바1234"
    })
    void rejectsInvalidSignup(String nickname, String email, String password) throws Exception {
        expectError(signup(nickname, email, password, null), 400, "INVALID_INPUT");
    }

    @Test
    void checksLengthLimits() throws Exception {
        String longDomain = "@" + "d".repeat(250) + ".co";
        expectError(signup("잇슈", "a" + longDomain, PASSWORD, null), 400, "INVALID_INPUT");
        // 64자 초과, 64자 이하지만 72바이트 초과
        expectError(signup("잇슈", newEmail(), "a1".repeat(32) + "x", null), 400, "INVALID_INPUT");
        expectError(signup("잇슈", newEmail(), "a1" + "가".repeat(24), null), 400, "INVALID_INPUT");

        signup("가나다라마바사아자차", newEmail(), "a1".repeat(32), null).andExpect(status().isCreated());
        signup("잇슈", newEmail(), "abcd1234", null).andExpect(status().isCreated());
    }

    @Test
    void rejectsDuplicatedEmailIgnoringCase() throws Exception {
        String email = newEmail();
        signup("잇슈", email, PASSWORD, null).andExpect(status().isCreated());

        JsonNode error = body(signup("다른이", email.toUpperCase(), PASSWORD, null).andExpect(status().is(409)));

        assertThat(error.get("code").asText()).isEqualTo("EMAIL_DUPLICATED");
        assertThat(error.get("message").asText()).isEqualTo("이미 가입된 이메일이에요");
    }

    @Test
    void createsOneAccountForConcurrentSignups() throws Exception {
        String email = newEmail();
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL");

        List<Integer> statuses = concurrently(5, () -> signup("잇슈", email, PASSWORD, guest)
                .andReturn()
                .getResponse()
                .getStatus());

        assertThat(statuses).containsExactlyInAnyOrder(201, 409, 409, 409, 409);
    }

    @Test
    void givesSameAnswerForUnknownEmailAndWrongPassword() throws Exception {
        String email = newEmail();
        signup("잇슈", email, PASSWORD, null).andExpect(status().isCreated());

        JsonNode wrongPassword = body(login(email, "wrong1234").andExpect(status().isUnauthorized()));
        JsonNode unknownEmail = body(login(newEmail(), PASSWORD).andExpect(status().isUnauthorized()));
        JsonNode tooLong = body(login(email, "a1".repeat(50)).andExpect(status().isUnauthorized()));

        assertThat(wrongPassword).isEqualTo(unknownEmail).isEqualTo(tooLong);
        assertThat(wrongPassword.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(wrongPassword.get("message").asText()).isEqualTo("이메일 또는 비밀번호가 맞지 않아요");
    }

    @Test
    void logsInIgnoringEmailCaseAndAuthorizationHeader() throws Exception {
        String email = newEmail();
        signup("잇슈", email, PASSWORD, null).andExpect(status().isCreated());

        JsonNode response = body(mockMvc.perform(json(post("/api/auth/login"),
                        Map.of("email", email.toUpperCase(), "password", PASSWORD))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken(1)))
                .andExpect(status().isOk()));

        me(response.get("accessToken").asText()).andExpect(jsonPath("$.email").value(email));
        mockMvc.perform(json(post("/api/auth/signup"),
                        Map.of("nickname", "새사람", "email", newEmail(), "password", PASSWORD))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer broken"))
                .andExpect(status().isCreated());
    }

    @Test
    void rejectsBlankLoginFields() throws Exception {
        expectError(login("", PASSWORD), 400, "INVALID_INPUT");
        expectError(login(newEmail(), ""), 400, "INVALID_INPUT");
        expectError(login("not-an-email", PASSWORD), 400, "INVALID_INPUT");
    }

    @Test
    void requiresValidTokenForMe() throws Exception {
        long userId = userRepository
                .findByEmail(body(signup("잇슈", newEmail(), PASSWORD, null)).at("/user/email").asText())
                .orElseThrow()
                .getId();
        String valid = jwtTokens.issue(userId);
        String otherKey = token(userId, Instant.now().plusSeconds(60), "another-secret-another-secret-123456");
        String unsigned = Jwts.builder().subject(Long.toString(userId)).compact();

        expectError(mockMvc.perform(get("/api/me")), 401, "UNAUTHORIZED");
        expectError(mockMvc.perform(get("/api/me").header("X-Guest-Id", UUID.randomUUID().toString())),
                401, "UNAUTHORIZED");
        for (String header : List.of(
                "Bearer " + expiredToken(userId),
                "Bearer " + otherKey,
                "Bearer " + unsigned,
                "Bearer " + valid + "x",
                "Bearer " + jwtTokens.issue(999999),
                "Bearer ",
                "Basic abc",
                valid,
                "")) {
            expectError(mockMvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, header)),
                    401, "UNAUTHORIZED");
        }
        me(valid).andExpect(status().isOk());
    }

    @Test
    void doesNotFallBackToGuestWithBadToken() throws Exception {
        long before = userRepository.count();

        expectError(
                mockMvc.perform(get("/api/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken(1))
                        .header("X-Guest-Id", UUID.randomUUID().toString())),
                401,
                "UNAUTHORIZED");

        assertThat(userRepository.count()).isEqualTo(before);
    }

    @Test
    void movesGuestDataToAccountAndDetachesGuestId() throws Exception {
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "WOOL");
        long inspectionId = inspect(guest);

        String token = body(signup("잇슈", newEmail(), PASSWORD, guest).andExpect(status().isCreated()))
                .get("accessToken")
                .asText();

        mockMvc.perform(bearer(get("/api/profile"), token)).andExpect(jsonPath("$.triggers[0]").value("WOOL"));
        mockMvc.perform(bearer(get("/api/inspections/" + inspectionId), token)).andExpect(status().isOk());
        // 토큰이 있으면 X-Guest-Id는 무시함
        mockMvc.perform(bearer(get("/api/inspections"), token).header("X-Guest-Id", UUID.randomUUID().toString()))
                .andExpect(jsonPath("$.inspections.length()").value(1));

        mockMvc.perform(get("/api/profile").header("X-Guest-Id", guest.toString()))
                .andExpect(jsonPath("$.triggers").isEmpty());
        mockMvc.perform(get("/api/inspections").header("X-Guest-Id", guest.toString()))
                .andExpect(jsonPath("$.inspections").isEmpty());
        expectError(mockMvc.perform(get("/api/inspections/" + inspectionId).header("X-Guest-Id", guest.toString())),
                404, "NOT_FOUND");
    }

    @Test
    void doesNotMergeGuestDataOnLoginAndKeepsGuestWhenSignupFails() throws Exception {
        String email = newEmail();
        String token = body(signup("잇슈", email, PASSWORD, null)).get("accessToken").asText();
        UUID guest = UUID.randomUUID();
        saveProfile(guest, "LINEN");

        expectError(signup("잇슈", email, PASSWORD, guest), 409, "EMAIL_DUPLICATED");
        login(email, PASSWORD).andExpect(status().isOk());

        mockMvc.perform(bearer(get("/api/profile"), token)).andExpect(jsonPath("$.triggers").isEmpty());
        mockMvc.perform(get("/api/profile").header("X-Guest-Id", guest.toString()))
                .andExpect(jsonPath("$.triggers[0]").value("LINEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", ""})
    void rejectsInvalidGuestIdOnSignup(String guestId) throws Exception {
        expectError(
                mockMvc.perform(json(post("/api/auth/signup"),
                                Map.of("nickname", "잇슈", "email", newEmail(), "password", PASSWORD))
                        .header("X-Guest-Id", guestId)),
                400,
                "INVALID_INPUT");
    }

    @Test
    void allowsAuthorizationHeaderFromFrontend() throws Exception {
        mockMvc.perform(options("/api/me")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
                .andExpect(status().isOk());
    }

    @Test
    void documentsBearerAuthentication() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/me'].get.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/me'].get.parameters").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/profile'].get.security[0].bearerAuth").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").doesNotExist());
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private String expiredToken(long userId) {
        return token(userId, Instant.now().minus(Duration.ofMinutes(1)), secret);
    }

    private static String token(long userId, Instant expiration, String key) {
        return Jwts.builder()
                .subject(Long.toString(userId))
                .expiration(Date.from(expiration))
                .signWith(Keys.hmacShaKeyFor(key.getBytes(StandardCharsets.UTF_8)), Jwts.SIG.HS256)
                .compact();
    }

    private ResultActions signup(String nickname, String email, String password, UUID guest) throws Exception {
        Map<String, String> body = new java.util.HashMap<>();
        body.put("nickname", nickname);
        body.put("email", email);
        body.put("password", password);
        MockHttpServletRequestBuilder request = json(post("/api/auth/signup"), body);
        if (guest != null) {
            request.header("X-Guest-Id", guest.toString());
        }
        return mockMvc.perform(request);
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(json(post("/api/auth/login"), Map.of("email", email, "password", password)));
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(bearer(get("/api/me"), token));
    }

    private static MockHttpServletRequestBuilder bearer(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Object body)
            throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
    }

    private void saveProfile(UUID guest, String code) throws Exception {
        mockMvc.perform(json(put("/api/profile"), Map.of("triggers", List.of(code)))
                        .header("X-Guest-Id", guest.toString()))
                .andExpect(status().isOk());
    }

    private long inspect(UUID guest) throws Exception {
        when(aiClient.analyze(any())).thenReturn(new AnalysisResult("니트", null, List.of(), List.of(), Map.of()));
        return body(mockMvc.perform(multipart("/api/inspections/capture")
                                .file(IMAGE)
                                .header("X-Guest-Id", guest.toString()))
                        .andExpect(status().isCreated()))
                .get("inspectionId")
                .asLong();
    }

    private static List<Integer> concurrently(int threads, Callable<Integer> request) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            List<Future<Integer>> futures = IntStream.range(0, threads)
                    .mapToObj(i -> executor.submit(() -> {
                        start.await();
                        return request.call();
                    }))
                    .toList();
            start.countDown();
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private void expectError(ResultActions result, int expectedStatus, String code) throws Exception {
        result.andExpect(status().is(expectedStatus)).andExpect(jsonPath("$.code").value(code));
    }
}
