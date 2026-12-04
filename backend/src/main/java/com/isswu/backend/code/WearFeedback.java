package com.isswu.backend.code;

/** 착용 후 느낌 (docs/codes.md 4-1). */
public enum WearFeedback {
    TICKLISH("간지러웠음"),
    PRICKLY("따가웠음"),
    TIGHT("조였음"),
    COMFORTABLE("잘 입음");

    private final String label;

    WearFeedback(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
