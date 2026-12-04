package com.isswu.backend.ai;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.TriggerCode;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** AI 응답을 받은 그대로 담음. 코드를 문자열로 받아 모르는 코드는 해당 항목만 버림. */
record AiResponse(String productName, List<Material> materials, List<Detection> detected, Map<String, Integer> axisScores) {

    private static final int MAX_SCORE = 5;

    record Material(String code, Integer percent) {
    }

    record Detection(String code, String source, String evidence) {
    }

    boolean isComplete() {
        return materials != null && detected != null && axisScores != null;
    }

    AnalysisResult toResult() {
        List<AnalysisResult.Material> knownMaterials = materials.stream()
                .filter(Objects::nonNull)
                .filter(material -> material.percent() != null)
                .flatMap(material -> parse(TriggerCode.class, material.code())
                        .map(code -> new AnalysisResult.Material(code, material.percent()))
                        .stream())
                .toList();
        List<AnalysisResult.Detection> knownDetections = detected.stream()
                .filter(Objects::nonNull)
                .filter(detection -> detection.evidence() != null && !detection.evidence().isBlank())
                .flatMap(detection -> parse(TriggerCode.class, detection.code())
                        .flatMap(code -> parse(EvidenceSource.class, detection.source())
                                .map(source -> new AnalysisResult.Detection(code, source, detection.evidence())))
                        .stream())
                .toList();
        Map<AxisCode, Integer> scores = new EnumMap<>(AxisCode.class);
        for (AxisCode axis : AxisCode.values()) {
            Integer score = axisScores.get(axis.name());
            scores.put(axis, score == null ? 0 : Math.max(0, Math.min(score, MAX_SCORE)));
        }
        return new AnalysisResult(productName, knownMaterials, knownDetections, scores);
    }

    private static <E extends Enum<E>> Optional<E> parse(Class<E> type, String value) {
        for (E constant : type.getEnumConstants()) {
            if (constant.name().equals(value)) {
                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }
}
