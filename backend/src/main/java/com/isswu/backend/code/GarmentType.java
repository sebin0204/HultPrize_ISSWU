package com.isswu.backend.code;

/** 옷 종류 (docs/codes.md 6절). */
public enum GarmentType {
    TSHIRT("티셔츠"),
    KNIT("니트"),
    SHIRT_BLOUSE("셔츠·블라우스"),
    SWEATSHIRT_HOODIE("맨투맨·후드"),
    PANTS("바지"),
    SKIRT("스커트"),
    DRESS("원피스"),
    OUTER("아우터"),
    OTHER("기타");

    private final String label;

    GarmentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
