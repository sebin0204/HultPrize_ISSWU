package com.isswu.backend.code;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 후기 탭 소재 필터 (docs/codes.md 8절). 판정과 감각 프로필에는 쓰지 않음. */
public enum MaterialFilter {
    COTTON("면"),
    LINEN("린넨"),
    POLYESTER("폴리에스터"),
    NYLON("나일론"),
    RAYON("레이온"),
    WOOL("울"),
    CASHMERE("캐시미어"),
    ACRYLIC("아크릴"),
    SPANDEX("스판덱스"),
    ANGORA("앙고라"),
    BRUSHED("기모");

    private final String label;

    MaterialFilter(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** codes.md에 코드가 있는 소재와 같은 이름의 필터. */
    public static Set<MaterialFilter> of(List<TriggerCode> materialCodes) {
        Set<MaterialFilter> filters = EnumSet.noneOf(MaterialFilter.class);
        materialCodes.stream()
                .filter(code -> code.type() == TriggerType.MATERIAL)
                .forEach(code -> filters.add(valueOf(code.name())));
        return filters;
    }

    /** 코드가 없는 소재를 이름으로 맞춤. 목록에 없는 소재면 비어 있음. */
    public static Set<MaterialFilter> ofName(String name) {
        Set<MaterialFilter> filters = EnumSet.noneOf(MaterialFilter.class);
        if (name == null) {
            return filters;
        }
        String lower = name.strip().toLowerCase(Locale.ROOT);
        if (lower.equals("면") || lower.contains("순면") || lower.contains("코튼") || lower.contains("cotton")) {
            filters.add(COTTON);
        }
        if (lower.contains("캐시미어") || lower.contains("cashmere")) {
            filters.add(CASHMERE);
        }
        if (lower.contains("폴리아미드") || lower.contains("polyamide")) {
            filters.add(NYLON);
        }
        return filters;
    }
}
