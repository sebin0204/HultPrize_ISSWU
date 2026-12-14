package com.isswu.backend.ai;

import com.isswu.backend.code.GarmentType;
import com.isswu.backend.code.TriggerCode;
import java.util.Optional;

/** AI 분석 서비스 (docs/api.md 2절). */
public interface AiClient {

    /** 캡처에서 읽은 것이 없을 때 INVALID_INPUT과 함께 보내는 안내. */
    String UNREADABLE_CAPTURE_MESSAGE = "옷 상품 정보나 후기가 보이는 화면을 올려 주세요";

    AnalysisResult analyze(AnalysisRequest request);

    /**
     * 착용 후기의 직접 입력을 불편 항목 하나로 분류함 (api.md 2-4). 맞는 것이 없거나 호출에 실패하면 비어 있음.
     * 직접 입력은 개인적인 내용일 수 있어 로그에 남기지 않음.
     */
    Optional<TriggerCode> classifyDiscomfort(String text);

    /** 상품 이름으로 옷 종류를 분류함 (api.md 2-5). 알 수 없거나 호출에 실패하면 비어 있음. */
    Optional<GarmentType> classifyGarment(String productName);

    /** 분석기 식별값. 바뀌면 캐시된 상품을 다시 분석함. */
    String version();
}
