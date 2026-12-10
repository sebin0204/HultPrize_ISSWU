package com.isswu.backend.ai;

/** AI 분석 서비스 (docs/api.md 2절). */
public interface AiClient {

    /** 캡처에서 읽은 것이 없을 때 INVALID_INPUT과 함께 보내는 안내. */
    String UNREADABLE_CAPTURE_MESSAGE = "캡처에서 상품 정보를 읽지 못했어요. 소재란이나 리뷰가 잘 보이게 다시 올려 주세요";

    AnalysisResult analyze(AnalysisRequest request);

    /** 분석기 식별값. 바뀌면 캐시된 상품을 다시 분석함. */
    String version();
}
