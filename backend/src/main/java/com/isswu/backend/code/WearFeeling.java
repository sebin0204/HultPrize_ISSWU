package com.isswu.backend.code;

/** 착용 후 느낌 (docs/codes.md 4-1). */
public enum WearFeeling {
    COMFORTABLE("잘 입었어요"),
    UNCOMFORTABLE("불편했어요");

    private final String label;

    WearFeeling(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
