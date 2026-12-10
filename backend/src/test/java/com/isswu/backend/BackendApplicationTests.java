package com.isswu.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.isswu.backend.config.AiProperties;
import com.isswu.backend.config.CrawlProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BackendApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CrawlProperties crawlProperties;

    @Test
    void loadsSupportedShopDomains() {
        assertThat(crawlProperties.supportedDomains()).contains("www.29cm.co.kr");
    }

    @Autowired
    private AiProperties aiProperties;

    @Test
    void waitsLongerForImageAnalysis() {
        assertThat(aiProperties.timeout()).isEqualTo(Duration.ofSeconds(60));
        assertThat(aiProperties.imageTimeout()).isEqualTo(Duration.ofSeconds(150));
    }

    @Test
    void exposesApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void exposesSwaggerUi() throws Exception {
        mockMvc.perform(get("/swagger-ui"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }
}
