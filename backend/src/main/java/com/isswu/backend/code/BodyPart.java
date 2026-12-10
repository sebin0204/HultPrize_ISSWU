package com.isswu.backend.code;

/** 불편 부위 (docs/codes.md 4-2). */
public enum BodyPart {
    NECK("넥 라인"),
    SHOULDER("어깨"),
    CHEST("가슴·배"),
    BACK("등"),
    ARM("팔·소매"),
    WAIST("허리 라인"),
    LEG("다리"),
    OTHER("기타");

    private final String label;

    BodyPart(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
