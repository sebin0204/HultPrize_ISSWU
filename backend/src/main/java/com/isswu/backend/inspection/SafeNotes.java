package com.isswu.backend.inspection;

import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.Verdict;

/**
 * 안심·확인 불가 항목의 안내 문구 (docs/api.md 1-4). 안심이 "문제없음"이 아니라 "찾지 못함"인 경우를 구분함.
 */
final class SafeNotes {

    static final String NO_MATERIAL_INFO = "소재 정보를 찾지 못했어요";
    static final String STRUCTURE_URL = "상품 정보와 리뷰에서 관련 내용을 찾지 못했어요";
    static final String STRUCTURE_CAPTURE = "캡처에서 관련 내용을 찾지 못했어요";
    static final String SENSATION_URL = "리뷰에서 관련 언급을 찾지 못했어요";
    static final String SENSATION_CAPTURE = "캡처에서 관련 언급을 찾지 못했어요";
    static final String NO_REVIEWS = "리뷰가 없어 확인하지 못했어요";

    private SafeNotes() {
    }

    /** 소재를 읽었는데 그 소재가 없을 때. 예: "이 옷의 소재 구성에 아크릴이 없어요" */
    static String notInMaterials(String materialName) {
        return "이 옷의 소재 구성에 " + materialName + subjectParticle(materialName) + " 없어요";
    }

    /** 마지막 글자에 받침이 있으면 "이", 없으면 "가". 한글이 아니면 "이(가)" */
    static String subjectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < '\uAC00' || last > '\uD7A3') {
            return "이(가)";
        }
        return (last - '\uAC00') % 28 == 0 ? "가" : "이";
    }

    /**
     * @param code basis가 PROFILE이면 TriggerCode
     * @param hasMaterials 읽은 소재가 하나라도 있는지. 코드나 비율이 없는 소재도 셈
     * @return PROFILE의 SAFE·UNKNOWN 항목이 아니면 null
     */
    static String of(JudgeBasis basis, InspectionSource source, Verdict verdict, String code, boolean hasMaterials) {
        if (basis != JudgeBasis.PROFILE || verdict == Verdict.CAUTION) {
            return null;
        }
        boolean url = source == InspectionSource.URL;
        return switch (TriggerCode.valueOf(code).type()) {
            case MATERIAL -> hasMaterials ? notInMaterials(TriggerCode.valueOf(code).label()) : NO_MATERIAL_INFO;
            // 링크 검사의 확인 불가는 리뷰가 0개인 경우뿐임
            case STRUCTURE -> url ? (verdict == Verdict.UNKNOWN ? NO_REVIEWS : STRUCTURE_URL) : STRUCTURE_CAPTURE;
            case SENSATION -> url ? (verdict == Verdict.UNKNOWN ? NO_REVIEWS : SENSATION_URL) : SENSATION_CAPTURE;
        };
    }
}
