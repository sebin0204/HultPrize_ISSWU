package com.isswu.backend.inspection;

import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;

/**
 * 안심 항목의 안내 문구 (docs/api.md 1-4). 안심이 "문제없음"이 아니라 "찾지 못함"인 경우를 구분함.
 */
final class SafeNotes {

    static final String NO_MATERIAL_INFO = "소재 정보를 찾지 못했어요";
    static final String STRUCTURE_URL = "상품 정보와 리뷰에서 관련 내용을 찾지 못했어요";
    static final String STRUCTURE_CAPTURE = "캡처에서 관련 내용을 찾지 못했어요";
    static final String SENSATION_URL = "리뷰에서 관련 언급을 찾지 못했어요";
    static final String SENSATION_CAPTURE = "캡처에서 관련 언급을 찾지 못했어요";

    private SafeNotes() {
    }

    /**
     * @param code basis가 PROFILE이면 TriggerCode
     * @param hasMaterials 읽은 소재가 하나라도 있는지. 코드나 비율이 없는 소재도 셈
     * @return PROFILE의 SAFE 항목이 아니거나 안내할 것이 없으면 null
     */
    static String of(JudgeBasis basis, InspectionSource source, Verdict verdict, String code, boolean hasMaterials) {
        if (basis != JudgeBasis.PROFILE || verdict != Verdict.SAFE) {
            return null;
        }
        boolean url = source == InspectionSource.URL;
        return switch (TriggerCode.valueOf(code).type()) {
            case MATERIAL -> hasMaterials ? null : NO_MATERIAL_INFO;
            case STRUCTURE -> url ? STRUCTURE_URL : STRUCTURE_CAPTURE;
            case SENSATION -> url ? SENSATION_URL : SENSATION_CAPTURE;
        };
    }
}
