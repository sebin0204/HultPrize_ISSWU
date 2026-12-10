package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import com.isswu.backend.ai.AnalysisResult;
import com.isswu.backend.ai.AnalysisResult.Material;
import com.isswu.backend.code.TriggerCode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CaptureProductNameTests {

    private static final Material COTTON = new Material(null, "면", 80);
    private static final Material POLYESTER = new Material(TriggerCode.POLYESTER, "폴리", 20);

    @Test
    void prefersRequestedNameThenAiName() {
        assertThat(name("내 니트", "AI 니트", "니트", COTTON)).isEqualTo("내 니트");
        assertThat(name(" ", "AI 니트", "니트", COTTON)).isEqualTo("AI 니트");
        assertThat(name(null, "AI 니트", null)).isEqualTo("AI 니트");
    }

    @Test
    void skipsAiNameThatLooksLikeSentence() {
        assertThat(name(null, "가".repeat(40), "니트", COTTON)).isEqualTo("가".repeat(40));
        assertThat(name(null, "가".repeat(41), "니트", COTTON)).isEqualTo("면 니트");
        assertThat(name(null, "부드럽게 입기 좋아요.", "니트", COTTON)).isEqualTo("면 니트");
    }

    @Test
    void buildsNameFromMaterialsAndCategory() {
        assertThat(name(null, null, "니트", COTTON)).isEqualTo("면 니트");
        assertThat(name(null, null, "니트", POLYESTER, COTTON)).isEqualTo("면 혼방 니트");
        assertThat(name(null, null, null, POLYESTER)).isEqualTo("폴리에스터 옷");
        // 겉감·안감의 같은 소재는 혼방이 아님
        assertThat(name(null, null, null, COTTON, COTTON)).isEqualTo("면 옷");
    }

    @Test
    void picksFirstOnTieAndPrefersKnownPercent() {
        Material wool = new Material(TriggerCode.WOOL, "울", null);
        Material linen = new Material(TriggerCode.LINEN, "린넨", null);
        Material half = new Material(null, "면", 50);

        assertThat(name(null, null, null, half, new Material(null, "실크", 50))).isEqualTo("면 혼방 옷");
        assertThat(name(null, null, null, wool, POLYESTER)).isEqualTo("폴리에스터 혼방 옷");
        assertThat(name(null, null, null, wool, linen)).isEqualTo("울 혼방 옷");
    }

    @Test
    void leavesNameEmptyWithoutMaterials() {
        assertThat(name(null, null, "니트")).isNull();
        assertThat(name(null, "설명 문장이에요.", null)).isNull();
    }

    private static String name(String requested, String aiName, String category, Material... materials) {
        return CaptureProductName.decide(
                requested, new AnalysisResult(aiName, category, List.of(materials), List.of(), Map.of()));
    }
}
