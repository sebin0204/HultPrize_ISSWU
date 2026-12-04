package com.isswu.backend.ai;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import java.util.List;
import java.util.Map;

/** 분석 응답 (docs/api.md 2-2). */
public record AnalysisResult(
        String productName,
        List<Material> materials,
        List<Detection> detected,
        Map<AxisCode, Integer> axisScores) {

    public record Material(TriggerCode code, int percent) {
    }

    /** {@code evidence}는 원문 그대로임. */
    public record Detection(TriggerCode code, EvidenceSource source, String evidence) {
    }
}
