package com.isswu.backend.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ErrorCodeTests {

    private static final Pattern ROW = Pattern.compile("^\\| `([A-Z_]+)` \\| (\\d{3}) \\|.*");

    @Test
    void matchesDocument() throws IOException {
        List<String> expected = Files.readAllLines(Path.of("../docs/codes.md"), StandardCharsets.UTF_8).stream()
                .map(ROW::matcher)
                .filter(Matcher::matches)
                .map(m -> m.group(1) + "|" + m.group(2))
                .toList();

        assertThat(Arrays.stream(ErrorCode.values()).map(c -> c.name() + "|" + c.status().value()))
                .containsExactlyElementsOf(expected);
    }
}
