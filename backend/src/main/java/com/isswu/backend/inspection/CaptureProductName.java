package com.isswu.backend.inspection;

import com.isswu.backend.ai.AnalysisResult;
import java.util.List;
import org.springframework.util.StringUtils;

/** 캡처 검사의 상품 이름 (docs/api.md 1-4). 링크 검사는 수집한 상품명을 그대로 씀. */
final class CaptureProductName {

    private static final int MAX_AI_NAME_LENGTH = 40;
    private static final String UNKNOWN_CATEGORY = "옷";

    private CaptureProductName() {
    }

    /** @return 정할 수 없으면 null. FE가 대체 문구를 보여 줌 */
    static String decide(String requested, AnalysisResult analysis) {
        if (StringUtils.hasText(requested)) {
            return requested;
        }
        if (looksLikeName(analysis.productName())) {
            return analysis.productName();
        }
        return fromMaterials(analysis.materials(), analysis.category());
    }

    /** AI가 설명 문장을 이름으로 주는 경우를 거르는 안전장치. */
    private static boolean looksLikeName(String name) {
        return StringUtils.hasText(name)
                && name.codePointCount(0, name.length()) <= MAX_AI_NAME_LENGTH
                && !name.endsWith(".");
    }

    private static String fromMaterials(List<AnalysisResult.Material> materials, String category) {
        if (materials.isEmpty()) {
            return null;
        }
        // 겉감·안감처럼 같은 소재가 두 번 적힌 것은 혼방이 아님
        boolean blended = materials.stream().map(AnalysisResult.Material::label).distinct().count() > 1;
        return main(materials).label()
                + (blended ? " 혼방" : "")
                + " "
                + (StringUtils.hasText(category) ? category : UNKNOWN_CATEGORY);
    }

    /** 비율이 가장 높은 소재. 같거나 모두 비율이 없으면 먼저 적힌 소재. */
    private static AnalysisResult.Material main(List<AnalysisResult.Material> materials) {
        AnalysisResult.Material main = materials.get(0);
        for (AnalysisResult.Material material : materials) {
            if (material.percent() != null && (main.percent() == null || material.percent() > main.percent())) {
                main = material;
            }
        }
        return main;
    }
}
