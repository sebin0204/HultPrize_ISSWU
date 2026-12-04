package com.isswu.backend.code;

/** 감각 축 (docs/codes.md 2절). 선언 순서는 문서를 따름. */
public enum AxisCode {
    ROUGHNESS("까슬거림"),
    PRESSURE("압박"),
    WEIGHT("무게"),
    SEAM("솔기/봉제"),
    TAG("태그/라벨"),
    HEAT("열감(통기)");

    private final String label;

    AxisCode(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
