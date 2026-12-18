package com.isswu.backend.code;

/** 판정 결과 (docs/codes.md 3-1). */
public enum Verdict {
    SAFE("안심"),
    CAUTION("주의"),
    UNKNOWN("확인 불가");

    private final String label;

    Verdict(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
