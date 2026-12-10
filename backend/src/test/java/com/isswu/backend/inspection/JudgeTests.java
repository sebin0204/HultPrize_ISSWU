package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.AnalysisResult.Detection;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.inspection.InspectionResponse.Evidence;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JudgeTests {

    private static final Detection WOOL_PRODUCT = new Detection(TriggerCode.WOOL, EvidenceSource.PRODUCT, "울 30%");
    private static final Detection TAG_REVIEW = new Detection(TriggerCode.NECK_TAG, EvidenceSource.REVIEW, "태그가 따가워요");
    private static final Detection WOOL_REVIEW = new Detection(TriggerCode.WOOL, EvidenceSource.REVIEW, "까슬해요");

    @Test
    void groupsAllEvidencesByProfileCode() {
        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0, TriggerCode.LINEN, 1.0),
                analysis(Map.of(), WOOL_PRODUCT, TAG_REVIEW, WOOL_REVIEW));

        assertThat(result.basis()).isEqualTo(JudgeBasis.PROFILE);
        assertThat(result.items()).containsExactly(
                new Judge.JudgedItem("WOOL", Verdict.CAUTION, List.of(
                        new Evidence(EvidenceSource.PRODUCT, "울 30%"),
                        new Evidence(EvidenceSource.REVIEW, "까슬해요"))),
                new Judge.JudgedItem("LINEN", Verdict.SAFE, List.of()));
    }

    @Test
    void sortsCautionFirstThenByWeightThenByCodeOrder() {
        Judge.Result result = Judge.judge(
                Map.of(
                        TriggerCode.ANGORA, 5.0, // SAFE는 weight가 커도 CAUTION 뒤에서 codes.md 순서를 따름
                        TriggerCode.POLYESTER, 1.0,
                        TriggerCode.LINEN, 9.0,
                        TriggerCode.WOOL, 1.0,
                        TriggerCode.ACRYLIC, 1.0,
                        TriggerCode.NECK_TAG, 1.5),
                analysis(
                        Map.of(),
                        detect(TriggerCode.ACRYLIC),
                        detect(TriggerCode.NECK_TAG),
                        detect(TriggerCode.WOOL)));

        assertThat(result.items())
                .extracting(Judge.JudgedItem::code)
                .containsExactly("NECK_TAG", "WOOL", "ACRYLIC", "ANGORA", "POLYESTER", "LINEN");
    }

    @ParameterizedTest
    @CsvSource({"0, SAFE", "2, SAFE", "3, CAUTION", "5, CAUTION"})
    void usesScoreThreeAsDefaultCautionLine(int score, Verdict expected) {
        Judge.Result result = Judge.judge(Map.of(), analysis(Map.of(AxisCode.SEAM, score)));

        assertThat(result.items())
                .filteredOn(item -> item.code().equals("SEAM"))
                .extracting(Judge.JudgedItem::verdict)
                .containsExactly(expected);
    }

    @Test
    void judgesEveryAxisWhenProfileIsEmpty() {
        Judge.Result result = Judge.judge(Map.of(), analysis(Map.of(AxisCode.TAG, 3, AxisCode.HEAT, 5)));

        assertThat(result.basis()).isEqualTo(JudgeBasis.DEFAULT);
        assertThat(result.items())
                .extracting(Judge.JudgedItem::code, Judge.JudgedItem::verdict)
                .containsExactly(
                        tuple("TAG", Verdict.CAUTION),
                        tuple("HEAT", Verdict.CAUTION),
                        tuple("ROUGHNESS", Verdict.SAFE),
                        tuple("PRESSURE", Verdict.SAFE),
                        tuple("WEIGHT", Verdict.SAFE),
                        tuple("SEAM", Verdict.SAFE));
    }

    @Test
    void collectsAxisEvidencesFromRelatedCodes() {
        Judge.Result result = Judge.judge(Map.of(), analysis(Map.of(), WOOL_PRODUCT, TAG_REVIEW));

        assertThat(evidenceTexts(result, "ROUGHNESS")).containsExactly("울 30%");
        assertThat(evidenceTexts(result, "HEAT")).containsExactly("울 30%");
        assertThat(evidenceTexts(result, "TAG")).containsExactly("태그가 따가워요");
        assertThat(evidenceTexts(result, "SEAM")).isEmpty();
    }

    @Test
    void listsSharedSentenceOncePerAxis() {
        Detection wool = new Detection(TriggerCode.WOOL, EvidenceSource.REVIEW, "따가워요");
        Detection prickly = new Detection(TriggerCode.PRICKLY_TEXTURE, EvidenceSource.REVIEW, "따가워요");

        Judge.Result result = Judge.judge(Map.of(), analysis(Map.of(), wool, prickly));

        assertThat(evidenceTexts(result, "ROUGHNESS")).containsExactly("따가워요");
    }

    @Test
    void marksEverythingSafeWhenNothingIsDetected() {
        Judge.Result result = Judge.judge(Map.of(TriggerCode.WOOL, 1.0), analysis(Map.of()));

        assertThat(result.items()).containsExactly(new Judge.JudgedItem("WOOL", Verdict.SAFE, List.of()));
    }

    @Test
    void highlightsRelatedAxesInAxisOrderWithoutDuplicates() {
        assertThat(Judge.highlightAxes(
                        List.of(TriggerCode.NECK_TAG, TriggerCode.WOOL, TriggerCode.WAIST_BAND, TriggerCode.ACRYLIC)))
                .containsExactly(AxisCode.ROUGHNESS, AxisCode.PRESSURE, AxisCode.TAG, AxisCode.HEAT);
    }

    @ParameterizedTest
    @CsvSource({"2, 0", "3, 1", "5, 1"})
    void addsRelatedItemOnlyWhenMyAxisScoresThreeOrMore(int score, int added) {
        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0),
                analysis(Map.of(AxisCode.ROUGHNESS, score), detect(TriggerCode.ROUGH_TEXTURE)));

        assertThat(result.items()).filteredOn(item -> item.relatedAxis() != null).hasSize(added);
    }

    @Test
    void doesNotAddRelatedItemForAxisOutsideProfile() {
        // 울의 관련 축은 까슬거림·열감이라 압박 점수가 높아도 넥라인 조임은 넣지 않음
        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0),
                analysis(Map.of(AxisCode.PRESSURE, 5), detect(TriggerCode.NECK_TIGHT)));

        assertThat(result.items()).extracting(Judge.JudgedItem::code).containsExactly("WOOL");
    }

    @Test
    void neverAddsMaterialAsRelatedItem() {
        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0),
                analysis(
                        Map.of(AxisCode.ROUGHNESS, 5, AxisCode.HEAT, 5),
                        detect(TriggerCode.ACRYLIC),
                        detect(TriggerCode.POLYESTER),
                        detect(TriggerCode.BRUSHED)));

        assertThat(result.items()).extracting(Judge.JudgedItem::code).containsExactly("WOOL");
    }

    @Test
    void addsEachRelatedCodeOnceWithAllItsEvidences() {
        Detection first = new Detection(TriggerCode.ROUGH_TEXTURE, EvidenceSource.REVIEW, "거칠어요");
        Detection second = new Detection(TriggerCode.ROUGH_TEXTURE, EvidenceSource.REVIEW, "까슬해요");

        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0),
                analysis(Map.of(AxisCode.ROUGHNESS, 4, AxisCode.HEAT, 4), first, second));

        assertThat(result.items()).filteredOn(item -> item.relatedAxis() != null).containsExactly(new Judge.JudgedItem(
                "ROUGH_TEXTURE",
                Verdict.CAUTION,
                List.of(
                        new Evidence(EvidenceSource.REVIEW, "거칠어요"),
                        new Evidence(EvidenceSource.REVIEW, "까슬해요")),
                AxisCode.ROUGHNESS));
    }

    @Test
    void putsRelatedItemsBetweenProfileCautionAndSafeInCodeOrder() {
        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0, TriggerCode.LINEN, 3.0, TriggerCode.PRICKLY_TEXTURE, 2.0),
                analysis(
                        Map.of(AxisCode.ROUGHNESS, 4, AxisCode.HEAT, 3),
                        detect(TriggerCode.WARM_FABRIC),
                        detect(TriggerCode.ROUGH_TEXTURE),
                        detect(TriggerCode.BACK_PRINT),
                        detect(TriggerCode.PRICKLY_TEXTURE),
                        detect(TriggerCode.WOOL)));

        assertThat(result.items())
                .extracting(Judge.JudgedItem::code, Judge.JudgedItem::relatedAxis)
                .containsExactly(
                        tuple("PRICKLY_TEXTURE", null),
                        tuple("WOOL", null),
                        tuple("BACK_PRINT", AxisCode.ROUGHNESS),
                        tuple("ROUGH_TEXTURE", AxisCode.ROUGHNESS),
                        tuple("WARM_FABRIC", AxisCode.HEAT),
                        tuple("LINEN", null));
    }

    @Test
    void doesNotAddRelatedItemsWithoutProfile() {
        Judge.Result result = Judge.judge(
                Map.of(), analysis(Map.of(AxisCode.ROUGHNESS, 5), detect(TriggerCode.ROUGH_TEXTURE)));

        assertThat(result.items()).hasSize(AxisCode.values().length).allMatch(item -> item.relatedAxis() == null);
    }

    private static Detection detect(TriggerCode code) {
        return new Detection(code, EvidenceSource.REVIEW, code.label());
    }

    private static AnalysisResult analysis(Map<AxisCode, Integer> axisScores, Detection... detected) {
        return new AnalysisResult("상품", null, List.of(), List.of(detected), axisScores);
    }

    private static List<String> evidenceTexts(Judge.Result result, String code) {
        return result.items().stream()
                .filter(item -> item.code().equals(code))
                .flatMap(item -> item.evidences().stream())
                .map(Evidence::text)
                .toList();
    }
}
