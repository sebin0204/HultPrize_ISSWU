package com.isswu.backend.ai;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 입력과 관계없이 docs/api.md 2-2 예시를 돌려줌. 실제 AI 서비스를 연동하면 교체함. */
@Component
public class MockAiClient implements AiClient {

    private static final AnalysisResult RESULT = new AnalysisResult(
            "울 혼방 라운드 니트",
            List.of(
                    new AnalysisResult.Material(TriggerCode.WOOL, 30),
                    new AnalysisResult.Material(TriggerCode.ACRYLIC, 70)),
            List.of(
                    new AnalysisResult.Detection(TriggerCode.WOOL, EvidenceSource.PRODUCT, "울 30%"),
                    new AnalysisResult.Detection(TriggerCode.WOOL, EvidenceSource.REVIEW, "입으면 목이 까슬해요"),
                    new AnalysisResult.Detection(
                            TriggerCode.NECK_TAG, EvidenceSource.REVIEW, "목 뒤 태그가 따가워서 잘랐어요")),
            Map.of(
                    AxisCode.ROUGHNESS, 4,
                    AxisCode.PRESSURE, 1,
                    AxisCode.WEIGHT, 2,
                    AxisCode.SEAM, 1,
                    AxisCode.TAG, 3,
                    AxisCode.HEAT, 2));

    @Override
    public AnalysisResult analyze(AnalysisRequest request) {
        return RESULT;
    }

    @Override
    public String version() {
        return "mock";
    }
}
