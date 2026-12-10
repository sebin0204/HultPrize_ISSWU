package com.isswu.backend.inspection;

import com.isswu.backend.code.TriggerCode;
import com.isswu.backend.code.TriggerType;

/** 프로필 제안 문구 (docs/api.md 1-7). */
final class SuggestionReason {

    private static final char FIRST_SYLLABLE = '가';
    private static final char LAST_SYLLABLE = '힣';
    private static final int FINAL_CONSONANTS = 28;

    private SuggestionReason() {
    }

    static String of(TriggerCode code, long count) {
        String label = code.label();
        String found = code.type() == TriggerType.MATERIAL
                ? label + subjectParticle(label) + " 들어간 옷"
                : "'" + label + "' 항목이 발견된 옷";
        return found + "에서 불편 기록이 " + count + "번 있었어요";
    }

    private static String subjectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        boolean hasFinalConsonant = last >= FIRST_SYLLABLE
                && last <= LAST_SYLLABLE
                && (last - FIRST_SYLLABLE) % FINAL_CONSONANTS != 0;
        return hasFinalConsonant ? "이" : "가";
    }
}
