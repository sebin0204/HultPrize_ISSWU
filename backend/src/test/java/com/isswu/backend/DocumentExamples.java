package com.isswu.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** docs/api.md의 JSON 예시를 읽음. */
public final class DocumentExamples {

    private DocumentExamples() {
    }

    /** @param section 절 번호. 예: {@code 1-4} */
    public static JsonNode apiExample(String section) throws IOException {
        String document = Files.readString(Path.of("../docs/api.md"), StandardCharsets.UTF_8);
        Matcher heading = Pattern.compile("(?m)^### " + section + "\\.").matcher(document);
        if (!heading.find()) {
            throw new IllegalStateException("api.md에서 " + section + " 절을 찾지 못함");
        }
        Matcher block = Pattern.compile("```json\\R(.*?)```", Pattern.DOTALL).matcher(document);
        if (!block.find(heading.end())) {
            throw new IllegalStateException("api.md " + section + " 절에 JSON 예시가 없음");
        }
        return new ObjectMapper().readTree(block.group(1));
    }
}
