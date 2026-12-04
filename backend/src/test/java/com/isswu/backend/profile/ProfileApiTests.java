package com.isswu.backend.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.user.User;
import com.isswu.backend.user.UserRepository;
import java.util.List;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileApiTests {

    private static final String HEADER = "X-Guest-Id";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProfileTriggerRepository profileTriggerRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void returnsEmptyProfileForNewGuest() throws Exception {
        getProfile(UUID.randomUUID())
                .andExpect(status().isOk())
                .andExpect(content().json("{\"triggers\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void savesProfileWithoutDuplicatesInCodeOrder() throws Exception {
        UUID guestId = UUID.randomUUID();
        String expected = "{\"triggers\":[\"WOOL\",\"NECK_TAG\"]}";

        putProfile(guestId, "{\"triggers\":[\"NECK_TAG\",\"WOOL\",\"WOOL\"]}")
                .andExpect(status().isOk())
                .andExpect(content().json(expected, JsonCompareMode.STRICT));
        getProfile(guestId).andExpect(content().json(expected, JsonCompareMode.STRICT));
    }

    @Test
    void keepsWeightOfRemainingTriggers() throws Exception {
        UUID guestId = UUID.randomUUID();
        putProfile(guestId, "{\"triggers\":[\"WOOL\",\"NECK_TAG\"]}").andExpect(status().isOk());
        User user = userRepository.findByGuestId(guestId).orElseThrow();
        jdbcTemplate.update(
                "update profile_triggers set weight = 2.5 where user_id = ? and trigger_code = 'WOOL'", user.getId());

        putProfile(guestId, "{\"triggers\":[\"WOOL\",\"ACRYLIC\"]}").andExpect(status().isOk());

        List<ProfileTrigger> saved = profileTriggerRepository.findByUserId(user.getId());
        assertThat(saved)
                .extracting(ProfileTrigger::getTriggerCode, ProfileTrigger::getWeight)
                .containsExactlyInAnyOrder(
                        tuple(TriggerCode.WOOL, 2.5),
                        tuple(TriggerCode.ACRYLIC, 1.0));
    }

    @Test
    void skipClearsProfile() throws Exception {
        UUID guestId = UUID.randomUUID();
        putProfile(guestId, "{\"triggers\":[\"WOOL\"]}").andExpect(status().isOk());

        putProfile(guestId, "{\"triggers\":[]}").andExpect(content().json("{\"triggers\":[]}", JsonCompareMode.STRICT));
        getProfile(guestId).andExpect(content().json("{\"triggers\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void separatesProfilesByGuest() throws Exception {
        putProfile(UUID.randomUUID(), "{\"triggers\":[\"WOOL\"]}").andExpect(status().isOk());

        getProfile(UUID.randomUUID()).andExpect(content().json("{\"triggers\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void handlesConcurrentSavesOfSameGuest() throws Exception {
        UUID guestId = UUID.randomUUID();
        getProfile(guestId).andExpect(status().isOk());
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            Callable<Integer> request = () -> {
                start.await();
                return putProfile(guestId, "{\"triggers\":[\"WOOL\",\"NECK_TAG\"]}")
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            List<Future<Integer>> futures = IntStream.range(0, threads)
                    .mapToObj(i -> executor.submit(request))
                    .toList();
            start.countDown();

            for (Future<Integer> future : futures) {
                assertThat(future.get()).isEqualTo(200);
            }
        } finally {
            executor.shutdownNow();
        }
        getProfile(guestId)
                .andExpect(content().json("{\"triggers\":[\"WOOL\",\"NECK_TAG\"]}", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"triggers\":null}",
        "{\"triggers\":[null]}",
        "{\"triggers\":[\"SILK\"]}",
        "{\"triggers\":[0]}",
        "{\"triggers\":\"WOOL\"}",
        "not json"
    })
    void rejectsInvalidBody(String body) throws Exception {
        putProfile(UUID.randomUUID(), body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void documentsGuestIdHeader() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/profile'].get.parameters[0].name").value(HEADER))
                .andExpect(jsonPath("$.paths['/api/profile'].get.parameters.length()").value(1));
    }

    private ResultActions getProfile(UUID guestId) throws Exception {
        return mockMvc.perform(get("/api/profile").header(HEADER, guestId.toString()));
    }

    private ResultActions putProfile(UUID guestId, String body) throws Exception {
        return mockMvc.perform(put("/api/profile")
                .header(HEADER, guestId.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
