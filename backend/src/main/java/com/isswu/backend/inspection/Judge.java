package com.isswu.backend.inspection;

import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.AnalysisResult.Detection;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;
import com.isswu.backend.code.Verdict;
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

    /** @param weights 프로필 항목별 내부 weight. 비어 있으면 일반 기준으로 판정함 */
    static Result judge(Map<TriggerCode, Double> weights, AnalysisResult analysis) {
        return weights.isEmpty() ? judgeByAxes(analysis) : judgeByProfile(weights, analysis);
    }

    /** 프로필 항목들의 관련 축을 중복 없이 codes.md의 축 순서로 모음. */
    static List<AxisCode> highlightAxes(Collection<TriggerCode> profile) {
        EnumSet<AxisCode> axes = EnumSet.noneOf(AxisCode.class);
        profile.forEach(code -> axes.addAll(code.relatedAxes()));
        return List.copyOf(axes);
    }

    private static Result judgeByProfile(Map<TriggerCode, Double> weights, AnalysisResult analysis) {
        // codes.md 순서로 만든 뒤 안정 정렬함: CAUTION 먼저, 그 안에서는 weight 큰 순
        Comparator<JudgedItem> order = Comparator
                .comparing((JudgedItem item) -> item.verdict() != Verdict.CAUTION)
                .thenComparingDouble(item -> item.verdict() == Verdict.CAUTION
                        ? -weights.get(TriggerCode.valueOf(item.code()))
                        : 0);

        List<JudgedItem> profileItems = weights.keySet().stream()
                .sorted()
                .map(code -> {
                    List<Evidence> evidences = evidences(analysis, code::equals);
                    return new JudgedItem(code.name(), evidences.isEmpty() ? Verdict.SAFE : Verdict.CAUTION, evidences);
                })
                .sorted(order)
                .toList();
        // 프로필 CAUTION → 관련 CAUTION → SAFE
        List<JudgedItem> items = new ArrayList<>(profileItems);
        int firstSafe = (int) profileItems.stream().filter(item -> item.verdict() == Verdict.CAUTION).count();
        items.addAll(firstSafe, relatedItems(weights.keySet(), analysis));
        return new Result(JudgeBasis.PROFILE, List.copyOf(items));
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
                .map(axis -> new JudgedItem(
                        axis.name(),
                        analysis.axisScores().getOrDefault(axis, 0) >= CAUTION_SCORE
                                ? Verdict.CAUTION
                                : Verdict.SAFE,
                        // 리뷰 한 문장이 여러 코드의 근거일 수 있어 같은 축에서는 한 번만 담음
                        evidences(analysis, code -> code.relatedAxes().contains(axis)).stream().distinct().toList()));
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

    private static Evidence toEvidence(Detection detection) {
        return new Evidence(detection.source(), detection.evidence());
    }
}
