package com.isswu.backend.inspection;

import static org.assertj.core.api.Assertions.assertThat;

import com.isswu.backend.code.InspectionSource;
import com.isswu.backend.code.JudgeBasis;
import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;
import com.isswu.backend.code.Verdict;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** docs/api.md 1-4의 note 표. */
class SafeNotesTests {

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
        "WOOL, URL, true, 이 옷의 소재 구성에 울이 없어요",
        "WOOL, CAPTURE, true, 이 옷의 소재 구성에 울이 없어요",
        "ACRYLIC, URL, true, 이 옷의 소재 구성에 아크릴이 없어요",
        "NYLON, CAPTURE, true, 이 옷의 소재 구성에 나일론이 없어요",
        "POLYESTER, URL, true, 이 옷의 소재 구성에 폴리에스터가 없어요",
        "SPANDEX, URL, true, 이 옷의 소재 구성에 스판덱스가 없어요",
        "LINEN, URL, true, 이 옷의 소재 구성에 린넨이 없어요",
        "WOOL, URL, false, 소재 정보를 찾지 못했어요",
        "WOOL, CAPTURE, false, 소재 정보를 찾지 못했어요",
        "NECK_TAG, URL, true, 상품 정보와 리뷰에서 관련 내용을 찾지 못했어요",
        "NECK_TAG, CAPTURE, true, 캡처에서 관련 내용을 찾지 못했어요",
        "STATIC, URL, true, 리뷰에서 관련 언급을 찾지 못했어요",
        "STATIC, CAPTURE, true, 캡처에서 관련 언급을 찾지 못했어요"
    })
    void notesSafeProfileItems(String code, InspectionSource source, boolean hasMaterials, String expected) {
        assertThat(SafeNotes.of(JudgeBasis.PROFILE, source, Verdict.SAFE, code, hasMaterials)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
        "WOOL, URL, 소재 정보를 찾지 못했어요",
        "WOOL, CAPTURE, 소재 정보를 찾지 못했어요",
        "NECK_TAG, URL, 리뷰가 없어 확인하지 못했어요",
        "NECK_TAG, CAPTURE, 캡처에서 관련 내용을 찾지 못했어요",
        "STATIC, URL, 리뷰가 없어 확인하지 못했어요",
        "STATIC, CAPTURE, 캡처에서 관련 언급을 찾지 못했어요"
    })
    void notesUnknownProfileItems(String code, InspectionSource source, String expected) {
        assertThat(SafeNotes.of(JudgeBasis.PROFILE, source, Verdict.UNKNOWN, code, false)).isEqualTo(expected);
    }

    @Test
    void attachesParticleByFinalConsonant() {
        assertThat(SafeNotes.subjectParticle("아크릴")).isEqualTo("이");
        assertThat(SafeNotes.subjectParticle("울")).isEqualTo("이");
        assertThat(SafeNotes.subjectParticle("폴리에스터")).isEqualTo("가");
        assertThat(SafeNotes.subjectParticle("기모")).isEqualTo("가");
        assertThat(SafeNotes.subjectParticle("Wool")).isEqualTo("이(가)");
    }

    @Test
    void everyMaterialLabelGetsANoteWithParticle() {
        for (TriggerCode code : TriggerCode.values()) {
            if (code.type() == TriggerType.MATERIAL) {
                assertThat(SafeNotes.of(JudgeBasis.PROFILE, InspectionSource.URL, Verdict.SAFE, code.name(), true))
                        .isEqualTo("이 옷의 소재 구성에 " + code.label()
                                + SafeNotes.subjectParticle(code.label()) + " 없어요")
                        .doesNotContain("(");
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"PROFILE, CAUTION, STATIC", "DEFAULT, SAFE, SEAM", "DEFAULT, CAUTION, TAG"})
    void hasNoNoteOtherwise(JudgeBasis basis, Verdict verdict, String code) {
        for (InspectionSource source : InspectionSource.values()) {
            assertThat(SafeNotes.of(basis, source, verdict, code, false)).isNull();
        }
    }
}
