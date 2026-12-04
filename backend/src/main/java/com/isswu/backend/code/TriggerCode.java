package com.isswu.backend.code;

import java.util.List;

/** 체크 항목 코드 (docs/codes.md 1절). 선언 순서는 문서를 따르며 정렬 기준으로도 씀. */
public enum TriggerCode {
    WOOL("울", TriggerType.MATERIAL, AxisCode.ROUGHNESS, AxisCode.HEAT),
    ANGORA("앙고라", TriggerType.MATERIAL, AxisCode.ROUGHNESS),
    ACRYLIC("아크릴", TriggerType.MATERIAL, AxisCode.ROUGHNESS, AxisCode.HEAT),
    POLYESTER("폴리에스터", TriggerType.MATERIAL, AxisCode.HEAT),
    NYLON("나일론", TriggerType.MATERIAL, AxisCode.ROUGHNESS, AxisCode.HEAT),
    LINEN("린넨", TriggerType.MATERIAL, AxisCode.ROUGHNESS),
    SPANDEX("스판덱스", TriggerType.MATERIAL, AxisCode.PRESSURE),
    BRUSHED("기모", TriggerType.MATERIAL, AxisCode.ROUGHNESS, AxisCode.HEAT),
    RAYON("레이온", TriggerType.MATERIAL, AxisCode.HEAT),
    NECK_TAG("목 뒤 태그", TriggerType.STRUCTURE, AxisCode.TAG),
    THICK_SEAM("두꺼운 솔기", TriggerType.STRUCTURE, AxisCode.SEAM),
    WAIST_BAND("허리 고무줄", TriggerType.STRUCTURE, AxisCode.PRESSURE),
    CUFF_TIGHT("소매 조임", TriggerType.STRUCTURE, AxisCode.PRESSURE),
    BACK_PRINT("프린트 뒷면", TriggerType.STRUCTURE, AxisCode.ROUGHNESS),
    EMBELLISHMENT("큐빅·장식", TriggerType.STRUCTURE, AxisCode.ROUGHNESS),
    HEAVY_FABRIC("무겁고 두꺼운 옷", TriggerType.STRUCTURE, AxisCode.WEIGHT);

    private final String label;
    private final TriggerType type;
    private final List<AxisCode> relatedAxes;

    TriggerCode(String label, TriggerType type, AxisCode... relatedAxes) {
        this.label = label;
        this.type = type;
        this.relatedAxes = List.of(relatedAxes);
    }

    public String label() {
        return label;
    }

    public TriggerType type() {
        return type;
    }

    public List<AxisCode> relatedAxes() {
        return relatedAxes;
    }
}
