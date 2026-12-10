package com.isswu.backend.ai;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import java.util.List;
import java.util.Map;

/** 분석 응답 (docs/api.md 2-2). {@code productName}과 {@code category}는 읽지 못했으면 null임. */
public record AnalysisResult(
        String productName,
        String category,
        List<Material> materials,
        List<Detection> detected,
        Map<AxisCode, Integer> axisScores) {

    /**
     * 읽은 소재 하나. codes.md에 없는 소재는 {@code code}가 null이고, 비율이 적혀 있지 않으면 {@code percent}가 null임.
     */
    public record Material(TriggerCode code, String name, Integer percent) {

        /** 화면과 상품 이름에 쓰는 소재 이름. */
        public String label() {
            return code != null ? code.label() : name;
        }
    }

    /** {@code evidence}는 원문 그대로임. */
    public record Detection(TriggerCode code, EvidenceSource source, String evidence) {
    }
}
