package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.AnalysisResult.Detection;
import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.InspectionSource;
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
        Judge.Result result = judge(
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
        Judge.Result result = judge(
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
        Judge.Result result = judge(Map.of(), analysis(Map.of(AxisCode.SEAM, score)));

        assertThat(result.items())
                .filteredOn(item -> item.code().equals("SEAM"))
                .extracting(Judge.JudgedItem::verdict)
                .containsExactly(expected);
    }

    @Test
    void judgesEveryAxisWhenProfileIsEmpty() {
        Judge.Result result = judge(Map.of(), analysis(Map.of(AxisCode.TAG, 3, AxisCode.HEAT, 5)));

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
        Judge.Result result = judge(Map.of(), analysis(Map.of(), WOOL_PRODUCT, TAG_REVIEW));

        assertThat(evidenceTexts(result, "ROUGHNESS")).containsExactly("울 30%");
        assertThat(evidenceTexts(result, "HEAT")).containsExactly("울 30%");
        assertThat(evidenceTexts(result, "TAG")).containsExactly("태그가 따가워요");
        assertThat(evidenceTexts(result, "SEAM")).isEmpty();
    }

    @Test
    void listsSharedSentenceOncePerAxis() {
        Detection wool = new Detection(TriggerCode.WOOL, EvidenceSource.REVIEW, "따가워요");
        Detection prickly = new Detection(TriggerCode.PRICKLY_TEXTURE, EvidenceSource.REVIEW, "따가워요");

        Judge.Result result = judge(Map.of(), analysis(Map.of(), wool, prickly));

        assertThat(evidenceTexts(result, "ROUGHNESS")).containsExactly("따가워요");
    }

    @Test
    void marksEverythingSafeWhenNothingIsDetected() {
        Judge.Result result = judge(Map.of(TriggerCode.WOOL, 1.0), analysis(Map.of()));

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
        Judge.Result result = judge(
                Map.of(TriggerCode.WOOL, 1.0),
                analysis(Map.of(AxisCode.ROUGHNESS, score), detect(TriggerCode.ROUGH_TEXTURE)));

        assertThat(result.items()).filteredOn(item -> item.relatedAxis() != null).hasSize(added);
    }

    @Test
    void doesNotAddRelatedItemForAxisOutsideProfile() {
        // 울의 관련 축은 까슬거림·열감이라 압박 점수가 높아도 넥라인 조임은 넣지 않음
        Judge.Result result = judge(
                Map.of(TriggerCode.WOOL, 1.0),
                analysis(Map.of(AxisCode.PRESSURE, 5), detect(TriggerCode.NECK_TIGHT)));

        assertThat(result.items()).extracting(Judge.JudgedItem::code).containsExactly("WOOL");
    }

    @Test
    void neverAddsMaterialAsRelatedItem() {
        Judge.Result result = judge(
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

        Judge.Result result = judge(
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
        Judge.Result result = judge(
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
        Judge.Result result = judge(
                Map.of(), analysis(Map.of(AxisCode.ROUGHNESS, 5), detect(TriggerCode.ROUGH_TEXTURE)));

        assertThat(result.items()).hasSize(AxisCode.values().length).allMatch(item -> item.relatedAxis() == null);
    }

    private static Detection detect(TriggerCode code) {
        return new Detection(code, EvidenceSource.REVIEW, code.label());
    }

    @Test
    void profileMaterialInMaterialsWithoutDetectionIsCautionNotSafe() {
        // AI가 materials에는 담고 detected에는 빠뜨린 경우: 안심이 아니라 주의이고 근거를 만들어 넣음
        AnalysisResult analysis = analysis(
                List.of(new AnalysisResult.Material(TriggerCode.ANGORA, "앙고라", null),
                        new AnalysisResult.Material(TriggerCode.ACRYLIC, "아크릴", 18),
                        new AnalysisResult.Material(null, "면", 10)),
                Map.of());

        Judge.Result result = judge(Map.of(TriggerCode.ANGORA, 1.0, TriggerCode.ACRYLIC, 1.0, TriggerCode.WOOL, 1.0), analysis);

        assertThat(result.items()).containsExactly(
                new Judge.JudgedItem("ANGORA", Verdict.CAUTION,
                        List.of(new Evidence(EvidenceSource.PRODUCT, "앙고라 (비율 표기 없음)"))),
                new Judge.JudgedItem("ACRYLIC", Verdict.CAUTION,
                        List.of(new Evidence(EvidenceSource.PRODUCT, "아크릴 18%"))),
                new Judge.JudgedItem("WOOL", Verdict.SAFE, List.of()));
    }

    @Test
    void keepsAiEvidenceWhenDetectionExists() {
        AnalysisResult analysis = analysis(
                List.of(new AnalysisResult.Material(TriggerCode.ANGORA, "앙고라", null)),
                Map.of(),
                new Detection(TriggerCode.ANGORA, EvidenceSource.PRODUCT, "Angora"));

        Judge.Result result = judge(Map.of(TriggerCode.ANGORA, 1.0), analysis);

        // AI의 원문 근거가 있으면 그것만 쓰고 만든 문구를 더하지 않음
        assertThat(result.items()).containsExactly(new Judge.JudgedItem(
                "ANGORA", Verdict.CAUTION, List.of(new Evidence(EvidenceSource.PRODUCT, "Angora"))));
    }

    @Test
    void doesNotUseMaterialsWithoutCodeAsEvidence() {
        AnalysisResult analysis = analysis(List.of(new AnalysisResult.Material(null, "앙고라", null)), Map.of());

        Judge.Result result = judge(Map.of(TriggerCode.ANGORA, 1.0), analysis);

        assertThat(verdictOf(result, TriggerCode.ANGORA)).isEqualTo(Verdict.SAFE);
    }

    @Test
    void defaultAxisCautionWithoutDetectionUsesRelatedMaterials() {
        AnalysisResult analysis = analysis(
                List.of(new AnalysisResult.Material(TriggerCode.ANGORA, "앙고라", null),
                        new AnalysisResult.Material(TriggerCode.SPANDEX, "스판덱스", 46)),
                Map.of(AxisCode.ROUGHNESS, 4, AxisCode.PRESSURE, 3));

        Judge.Result result = judge(Map.of(), analysis);

        Judge.JudgedItem roughness = result.items().get(0);
        assertThat(roughness.code()).isEqualTo("ROUGHNESS");
        assertThat(roughness.verdict()).isEqualTo(Verdict.CAUTION);
        assertThat(roughness.evidences())
                .containsExactly(new Evidence(EvidenceSource.PRODUCT, "앙고라 (비율 표기 없음)"));
        assertThat(result.items().get(1).evidences())
                .containsExactly(new Evidence(EvidenceSource.PRODUCT, "스판덱스 46%"));
    }

    @ParameterizedTest
    @CsvSource({"URL, 10", "URL, 0", "CAPTURE, "})
    void everyCautionItemHasAtLeastOneEvidence(InspectionSource source, Integer reviewCount) {
        // 탐지가 없거나, 소재만 있거나, 점수만 높은 여러 입력을 프로필 기준과 일반 기준으로 모두 확인함
        List<AnalysisResult> analyses = List.of(
                // AI의 축 점수는 materials와 detected로 계산하므로 둘 다 비었는데 점수만 높은 응답은 다루지 않음
                analysis(List.of(new AnalysisResult.Material(TriggerCode.ACRYLIC, "아크릴", 60)),
                        Map.of(AxisCode.ROUGHNESS, 5, AxisCode.HEAT, 3)),
                analysis(List.of(), Map.of(AxisCode.TAG, 4), TAG_REVIEW),
                analysis(List.of(new AnalysisResult.Material(TriggerCode.ANGORA, "앙고라", null),
                                new AnalysisResult.Material(TriggerCode.WOOL, "울", 30)),
                        Map.of(AxisCode.ROUGHNESS, 4)),
                analysis(List.of(new AnalysisResult.Material(TriggerCode.NYLON, "나일론", null)),
                        Map.of(AxisCode.ROUGHNESS, 5, AxisCode.TAG, 3), TAG_REVIEW, WOOL_REVIEW));
        List<Map<TriggerCode, Double>> profiles = List.of(
                Map.of(),
                Map.of(TriggerCode.ANGORA, 1.0, TriggerCode.WOOL, 1.0, TriggerCode.NYLON, 2.0),
                Map.of(TriggerCode.NECK_TAG, 1.0, TriggerCode.STATIC, 1.0));

        for (AnalysisResult analysis : analyses) {
            for (Map<TriggerCode, Double> profile : profiles) {
                Judge.Result result = Judge.judge(profile, analysis, source, reviewCount);
                assertThat(result.items())
                        .filteredOn(item -> item.verdict() == Verdict.CAUTION)
                        .allSatisfy(item -> assertThat(item.evidences()).as(item.code()).isNotEmpty());
            }
        }
    }

    /** docs/api.md 1-4 "확인 불가" 표. 소재 코드는 STATIC이 아닌 WOOL, 구조는 NECK_TAG, 감각은 STATIC임. */
    @ParameterizedTest
    @CsvSource({
        // 소재를 읽음: 링크·캡처, 리뷰 유무와 상관없이 안심
        "URL, 10, true, WOOL, SAFE",
        "URL, 0, true, WOOL, SAFE",
        "CAPTURE, , true, WOOL, SAFE",
        // 소재를 못 읽음
        "URL, 10, false, WOOL, UNKNOWN",
        "URL, 0, false, WOOL, UNKNOWN",
        "CAPTURE, , false, WOOL, UNKNOWN",
        // 구조: 리뷰를 본 링크 검사만 안심
        "URL, 10, true, NECK_TAG, SAFE",
        "URL, 10, false, NECK_TAG, SAFE",
        "URL, 0, true, NECK_TAG, UNKNOWN",
        "CAPTURE, , true, NECK_TAG, UNKNOWN",
        "CAPTURE, , false, NECK_TAG, UNKNOWN",
        // 감각
        "URL, 10, true, STATIC, SAFE",
        "URL, 0, true, STATIC, UNKNOWN",
        "CAPTURE, , true, STATIC, UNKNOWN"
    })
    void judgesUndetectedProfileItems(
            InspectionSource source, Integer reviewCount, boolean hasMaterials, TriggerCode code, Verdict expected) {
        AnalysisResult analysis = analysis(
                hasMaterials ? List.of(new AnalysisResult.Material(null, "면", 100)) : List.of(), Map.of());

        Judge.Result result = Judge.judge(Map.of(code, 1.0), analysis, source, reviewCount);

        assertThat(verdictOf(result, code)).isEqualTo(expected);
    }

    @Test
    void detectedItemsAreCautionEvenWhenNothingWasRead() {
        // 캡처에서 소재를 못 읽었어도 상품 정보에서 탐지한 소재와 구조는 주의임
        AnalysisResult analysis = analysis(List.of(), Map.of(), WOOL_PRODUCT, TAG_REVIEW);

        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.WOOL, 1.0, TriggerCode.NECK_TAG, 1.0), analysis, InspectionSource.CAPTURE, null);

        assertThat(result.items()).extracting(Judge.JudgedItem::verdict)
                .containsExactly(Verdict.CAUTION, Verdict.CAUTION);
    }

    @Test
    void ordersCautionThenSafeThenUnknown() {
        // 리뷰가 0개인 링크 검사: 소재(린넨)는 읽었으니 안심, 감각(정전기)은 확인 불가, 울은 상품 정보로 주의
        AnalysisResult analysis = analysis(Map.of(), WOOL_PRODUCT);

        Judge.Result result = Judge.judge(
                Map.of(TriggerCode.STATIC, 1.0, TriggerCode.LINEN, 1.0, TriggerCode.WOOL, 1.0),
                analysis,
                InspectionSource.URL,
                0);

        assertThat(result.items()).extracting(Judge.JudgedItem::code, Judge.JudgedItem::verdict).containsExactly(
                tuple("WOOL", Verdict.CAUTION), tuple("LINEN", Verdict.SAFE), tuple("STATIC", Verdict.UNKNOWN));
        assertThat(result.items().get(2).evidences()).isEmpty();
        assertThat(result.items().get(2).relatedAxis()).isNull();
    }

    @Test
    void neverUsesUnknownByAxes() {
        Judge.Result result = Judge.judge(Map.of(), analysis(List.of(), Map.of()), InspectionSource.CAPTURE, null);

        assertThat(result.basis()).isEqualTo(JudgeBasis.DEFAULT);
        assertThat(result.items()).extracting(Judge.JudgedItem::verdict).containsOnly(Verdict.SAFE);
    }

    private static AnalysisResult analysis(Map<AxisCode, Integer> axisScores, Detection... detected) {
        return analysis(List.of(new AnalysisResult.Material(null, "면", 100)), axisScores, detected);
    }

    private static AnalysisResult analysis(
            List<AnalysisResult.Material> materials, Map<AxisCode, Integer> axisScores, Detection... detected) {
        return new AnalysisResult("상품", null, materials, List.of(detected), axisScores);
    }

    /** 소재를 읽은 링크 검사이고 리뷰가 있음. */
    private static Judge.Result judge(Map<TriggerCode, Double> weights, AnalysisResult analysis) {
        return Judge.judge(weights, analysis, InspectionSource.URL, 10);
    }

    private static Verdict verdictOf(Judge.Result result, TriggerCode code) {
        return result.items().stream()
                .filter(item -> item.code().equals(code.name()))
                .findFirst()
                .orElseThrow()
                .verdict();
    }

    private static List<String> evidenceTexts(Judge.Result result, String code) {
        return result.items().stream()
                .filter(item -> item.code().equals(code))
                .flatMap(item -> item.evidences().stream())
                .map(Evidence::text)
                .toList();
    }
}
