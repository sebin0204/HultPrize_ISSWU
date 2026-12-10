package com.isswu.backend.ai;

/** AI 분석 서비스 (docs/api.md 2절). */
public interface AiClient {

    /** 캡처에서 읽은 것이 없을 때 INVALID_INPUT과 함께 보내는 안내. */
    String UNREADABLE_CAPTURE_MESSAGE = "옷 상품 정보나 후기가 보이는 화면을 올려 주세요";

    AnalysisResult analyze(AnalysisRequest request);

    /** 분석기 식별값. 바뀌면 캐시된 상품을 다시 분석함. */
    String version();
}
