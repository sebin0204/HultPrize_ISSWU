package com.isswu.backend.inspection;

import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.AnalysisResult.Detection;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.inspection.InspectionResponse.Evidence;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** 안심/주의 판정 (F-08, F-10, F-11). */
final class Judge {

    private static final int CAUTION_SCORE = 3;

    private Judge() {
    }

    record Result(JudgeBasis basis, List<JudgedItem> items) {
    }

    /**
     * {@code code}는 basis가 PROFILE이면 TriggerCode, DEFAULT이면 AxisCode임. {@code relatedAxis}는 내 기준 축 때문에
     * 추가한 항목에만 있고 그 외에는 null임.
     */
    record JudgedItem(String code, Verdict verdict, List<Evidence> evidences, AxisCode relatedAxis) {

        JudgedItem(String code, Verdict verdict, List<Evidence> evidences) {
            this(code, verdict, evidences, null);
        }
    }

    /**
     * @param weights 프로필 항목별 내부 weight. 비어 있으면 일반 기준으로 판정함
     * @param source 검사 입력 방식. 탐지되지 않은 항목이 안심인지 확인 불가인지는 무엇을 읽었는지에 따라 달라짐
     * @param reviewCount 수집한 리뷰 수. 캡처 검사는 null
     */
    static Result judge(
            Map<TriggerCode, Double> weights, AnalysisResult analysis, InspectionSource source, Integer reviewCount) {
        return weights.isEmpty() ? judgeByAxes(analysis) : judgeByProfile(weights, analysis, source, reviewCount);
    }

    /** 프로필 항목들의 관련 축을 중복 없이 codes.md의 축 순서로 모음. */
    static List<AxisCode> highlightAxes(Collection<TriggerCode> profile) {
        EnumSet<AxisCode> axes = EnumSet.noneOf(AxisCode.class);
        profile.forEach(code -> axes.addAll(code.relatedAxes()));
        return List.copyOf(axes);
    }

    private static Result judgeByProfile(
            Map<TriggerCode, Double> weights, AnalysisResult analysis, InspectionSource source, Integer reviewCount) {
        // codes.md 순서로 만든 뒤 안정 정렬함: CAUTION(weight 큰 순) → SAFE → UNKNOWN
        Comparator<JudgedItem> order = Comparator
                .comparingInt((JudgedItem item) -> rank(item.verdict()))
                .thenComparingDouble(item -> item.verdict() == Verdict.CAUTION
                        ? -weights.get(TriggerCode.valueOf(item.code()))
                        : 0);

        List<JudgedItem> profileItems = weights.keySet().stream()
                .sorted()
                .map(code -> {
                    List<Evidence> evidences = evidences(analysis, code::equals);
                    if (evidences.isEmpty()) {
                        // AI가 근거를 빠뜨렸어도 소재 목록에 있으면 그 소재는 주의임 (api.md 1-4)
                        evidences = materialEvidences(analysis, code::equals);
                    }
                    Verdict verdict = evidences.isEmpty() ? undetected(code, analysis, source, reviewCount) : Verdict.CAUTION;
                    return new JudgedItem(code.name(), verdict, evidences);
                })
                .sorted(order)
                .toList();
        // 프로필 CAUTION → 관련 CAUTION → SAFE → UNKNOWN
        List<JudgedItem> items = new ArrayList<>(profileItems);
        int firstSafe = (int) profileItems.stream().filter(item -> item.verdict() == Verdict.CAUTION).count();
        items.addAll(firstSafe, relatedItems(weights.keySet(), analysis));
        return new Result(JudgeBasis.PROFILE, List.copyOf(items));
    }

    private static int rank(Verdict verdict) {
        return switch (verdict) {
            case CAUTION -> 0;
            case SAFE -> 1;
            case UNKNOWN -> 2;
        };
    }

    /**
     * 탐지되지 않은 프로필 항목 (api.md 1-4 "확인 불가"). 찾을 정보를 읽지 못했으면 안심이 아니라 확인 불가임.
     * 소재는 읽은 소재가 하나도 없을 때, 구조·감각은 캡처 검사이거나 링크 검사인데 리뷰가 0개일 때임.
     */
    private static Verdict undetected(
            TriggerCode code, AnalysisResult analysis, InspectionSource source, Integer reviewCount) {
        boolean unreadable = code.type() == TriggerType.MATERIAL
                ? analysis.materials().isEmpty()
                : source == InspectionSource.CAPTURE || Integer.valueOf(0).equals(reviewCount);
        return unreadable ? Verdict.UNKNOWN : Verdict.SAFE;
    }

    /**
     * 점수가 3 이상인 내 기준 축에서 탐지됐지만 프로필에 없는 항목 (api.md 1-4). 소재는 사용자가 직접 고르는 항목이라
     * 넣지 않음. codes.md 순서임.
     */
    private static List<JudgedItem> relatedItems(Set<TriggerCode> profile, AnalysisResult analysis) {
        List<AxisCode> highAxes = highlightAxes(profile).stream()
                .filter(axis -> analysis.axisScores().getOrDefault(axis, 0) >= CAUTION_SCORE)
                .toList();
        return analysis.detected().stream()
                .map(Detection::code)
                .filter(code -> code.type() != TriggerType.MATERIAL && !profile.contains(code))
                .distinct()
                .sorted()
                .flatMap(code -> highAxes.stream()
                        .filter(code.relatedAxes()::contains)
                        .findFirst()
                        .map(axis -> new JudgedItem(
                                code.name(), Verdict.CAUTION, evidences(analysis, code::equals), axis))
                        .stream())
                .toList();
    }

    private static Result judgeByAxes(AnalysisResult analysis) {
        Stream<JudgedItem> items = Arrays.stream(AxisCode.values())
                .map(axis -> {
                    boolean caution = analysis.axisScores().getOrDefault(axis, 0) >= CAUTION_SCORE;
                    // 리뷰 한 문장이 여러 코드의 근거일 수 있어 같은 축에서는 한 번만 담음
                    List<Evidence> evidences = evidences(analysis, code -> code.relatedAxes().contains(axis))
                            .stream().distinct().toList();
                    if (caution && evidences.isEmpty()) {
                        // 주의 항목의 근거는 1개 이상이어야 하므로 관련 소재를 근거로 씀 (api.md 1-4)
                        evidences = materialEvidences(analysis, code -> code.relatedAxes().contains(axis));
                    }
                    return new JudgedItem(axis.name(), caution ? Verdict.CAUTION : Verdict.SAFE, evidences);
                });
        // 안정 정렬이므로 같은 판정 안에서는 codes.md 순서가 유지됨
        return new Result(
                JudgeBasis.DEFAULT,
                items.sorted(Comparator.comparing((JudgedItem item) -> item.verdict() != Verdict.CAUTION)).toList());
    }

    private static List<Evidence> evidences(AnalysisResult analysis, Predicate<TriggerCode> matches) {
        return analysis.detected().stream()
                .filter(detection -> matches.test(detection.code()))
                .map(Judge::toEvidence)
                .toList();
    }

    /**
     * 탐지 근거는 없지만 읽은 소재 목록에 있는 소재의 상품 정보 근거 (api.md 1-4).
     * 비율이 있으면 "앙고라 30%", 없으면 "앙고라 (비율 표기 없음)". 코드 없는 소재는 판정에 쓰지 않음.
     */
    static List<Evidence> materialEvidences(AnalysisResult analysis, Predicate<TriggerCode> matches) {
        return analysis.materials().stream()
                .filter(material -> material.code() != null && matches.test(material.code()))
                .map(material -> new Evidence(
                        EvidenceSource.PRODUCT,
                        material.name() + (material.percent() == null ? " (비율 표기 없음)" : " " + material.percent() + "%")))
                .toList();
    }

    private static Evidence toEvidence(Detection detection) {
        return new Evidence(detection.source(), detection.evidence());
    }
}
