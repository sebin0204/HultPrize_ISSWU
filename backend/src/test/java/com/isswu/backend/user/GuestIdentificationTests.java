package com.isswu.backend.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.common.error.ApiException;
import com.isswu.backend.common.error.ErrorCode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(GuestIdentificationTests.ProbeController.class)
class GuestIdentificationTests {

    private static final String HEADER = "X-Guest-Id";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GuestUserService guestUserService;

    @Test
    void createsUserOnlyOnFirstRequest() throws Exception {
        UUID guestId = UUID.randomUUID();
        long before = userRepository.count();

        mockMvc.perform(get("/test/me").header(HEADER, guestId.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(guestId.toString()));
        mockMvc.perform(get("/test/me").header(HEADER, guestId.toString().toUpperCase()))
                .andExpect(content().string(guestId.toString()));

        assertThat(userRepository.count()).isEqualTo(before + 1);
    }

    @Test
    void createsOneUserForConcurrentFirstRequests() throws Exception {
        UUID guestId = UUID.randomUUID();
        long before = userRepository.count();
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            Callable<Long> request = () -> {
                start.await();
                return guestUserService.findOrCreate(guestId).getId();
            };
            List<Future<Long>> futures = IntStream.range(0, threads)
                    .mapToObj(i -> executor.submit(request))
                    .toList();
            start.countDown();

            List<Long> ids = new ArrayList<>();
            for (Future<Long> future : futures) {
                ids.add(future.get());
            }
            assertThat(ids.stream().collect(Collectors.toSet())).hasSize(1);
            assertThat(userRepository.count()).isEqualTo(before + 1);
        } finally {
            executor.shutdownNow();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "1-1-1-1-1"})
    void rejectsInvalidGuestId(String guestId) throws Exception {
        mockMvc.perform(get("/test/me").header(HEADER, guestId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void rejectsMissingGuestId() throws Exception {
        mockMvc.perform(get("/test/me"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"SILK\"", "0", "not json"})
    void rejectsInvalidCodeInBody(String body) throws Exception {
        mockMvc.perform(post("/test/code").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void respondsWithErrorCodeOfApiException() throws Exception {
        mockMvc.perform(get("/test/fail"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("CRAWL_FAILED"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void returnsNotFoundForUnknownPath() throws Exception {
        mockMvc.perform(get("/api/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void documentsGuestIdHeader() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/test/me'].get.parameters.length()").value(1))
                .andExpect(jsonPath("$.paths['/test/me'].get.parameters[0].name").value(HEADER));
    }

    @RestController
    static class ProbeController {

        @GetMapping("/test/me")
        String me(@CurrentUser User user) {
            return user.getGuestId().toString();
        }

        @PostMapping("/test/code")
        TriggerCode code(@RequestBody TriggerCode code) {
            return code;
        }

        @GetMapping("/test/fail")
        void fail() {
            throw new ApiException(ErrorCode.CRAWL_FAILED);
        }
    }
}
