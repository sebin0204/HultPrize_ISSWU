package com.isswu.backend.ai;

/** AI 분석 서비스 (docs/api.md 2절). */
public interface AiClient {

    AnalysisResult analyze(AnalysisRequest request);

    /** 분석기 식별값. 바뀌면 캐시된 상품을 다시 분석함. */
    String version();
}
