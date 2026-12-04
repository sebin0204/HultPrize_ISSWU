package com.isswu.backend.inspection;

import com.isswu.backend.code.AxisCode;
import com.isswu.backend.code.EvidenceSource;
import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;
import com.isswu.backend.inspection.InspectionResponse.Evidence;
import com.isswu.backend.inspection.InspectionResponse.Item;
import com.isswu.backend.inspection.InspectionResponse.Material;
import com.isswu.backend.inspection.InspectionResponse.Product;
import com.isswu.backend.inspection.InspectionResponse.Summary;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** FE 연동용 고정 응답. docs/api.md 1-4 예시와 같으며, 판정 로직(F-08)을 연결하면 삭제함. */
final class MockInspection {

    static final InspectionResponse RESPONSE = new InspectionResponse(
            12,
            InspectionSource.URL,
            LocalDateTime.of(2026, 12, 10, 14, 30),
            new Product(
                    "울 혼방 라운드 니트",
                    "https://example.com/product/123",
                    "https://example.com/img.jpg",
                    List.of(material(TriggerCode.WOOL, 30), material(TriggerCode.ACRYLIC, 70))),
            new Summary(JudgeBasis.PROFILE, 3, 2),
            List.of(
                    item(TriggerCode.NECK_TAG, Verdict.CAUTION,
                            new Evidence(EvidenceSource.REVIEW, "목 뒤 태그가 따가워서 잘랐어요")),
                    item(TriggerCode.WOOL, Verdict.CAUTION,
                            new Evidence(EvidenceSource.PRODUCT, "울 30%"),
                            new Evidence(EvidenceSource.REVIEW, "입으면 목이 까슬해요")),
                    item(TriggerCode.WAIST_BAND, Verdict.SAFE),
                    item(TriggerCode.CUFF_TIGHT, Verdict.SAFE),
                    item(TriggerCode.BACK_PRINT, Verdict.SAFE)),
            axisScores(4, 1, 2, 1, 3, 2),
            List.of(AxisCode.ROUGHNESS, AxisCode.PRESSURE, AxisCode.TAG, AxisCode.HEAT),
            false);

    private MockInspection() {
    }

    private static Material material(TriggerCode code, int percent) {
        return new Material(code, code.label(), percent);
    }

    private static Item item(TriggerCode code, Verdict verdict, Evidence... evidences) {
        return new Item(code.name(), code.label(), verdict, List.of(evidences));
    }

    /** 점수는 AxisCode 선언 순서대로 받음. */
    private static Map<AxisCode, Integer> axisScores(int... scores) {
        Map<AxisCode, Integer> result = new EnumMap<>(AxisCode.class);
        for (AxisCode axis : AxisCode.values()) {
            result.put(axis, scores[axis.ordinal()]);
        }
        return result;
    }
}
