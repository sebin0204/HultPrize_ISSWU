package com.isswu.backend.ai;

/** AI 분석 서비스 (docs/api.md 2절). */
public interface AiClient {

    AnalysisResult analyze(AnalysisRequest request);
}
