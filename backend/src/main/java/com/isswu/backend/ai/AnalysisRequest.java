package com.isswu.backend.ai;

import java.util.List;

/** 분석 요청 (docs/api.md 2-1). {@code images}는 base64 문자열임. */
public record AnalysisRequest(String productText, List<String> images, List<String> reviews) {

    public static AnalysisRequest empty() {
        return new AnalysisRequest("", List.of(), List.of());
    }
}
