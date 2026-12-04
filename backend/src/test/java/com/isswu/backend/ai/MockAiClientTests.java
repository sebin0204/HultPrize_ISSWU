package com.isswu.backend.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.isswu.backend.DocumentExamples;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class MockAiClientTests {

    @Test
    void returnsDocumentExample() throws IOException {
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode actual = objectMapper.readTree(
                objectMapper.writeValueAsString(new MockAiClient().analyze(AnalysisRequest.empty())));

        assertThat(actual).isEqualTo(DocumentExamples.apiExample("2-2"));
    }
}
