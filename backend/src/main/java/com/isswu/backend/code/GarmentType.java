package com.isswu.backend.code;

/** 옷 종류 (docs/codes.md 6장). */
public enum GarmentType {
    TOP("상의"),
    BOTTOM("하의"),
    DRESS("원피스"),
    OUTER("아우터"),
    SOCKS("양말"),
    HAT_GLOVE_SCARF("모자·장갑·목도리"),
    OTHER("기타");

    private final String label;

    GarmentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
