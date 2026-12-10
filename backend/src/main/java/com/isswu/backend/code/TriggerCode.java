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
    NECK_TAG("제품 태그", TriggerType.STRUCTURE, AxisCode.TAG),
    THICK_SEAM("봉제선", TriggerType.STRUCTURE, AxisCode.SEAM),
    WAIST_BAND("허리 고무줄", TriggerType.STRUCTURE, AxisCode.PRESSURE),
    CUFF_TIGHT("소매 조임", TriggerType.STRUCTURE, AxisCode.PRESSURE),
    NECK_TIGHT("넥라인 조임", TriggerType.STRUCTURE, AxisCode.PRESSURE),
    BACK_PRINT("프린트 뒷면", TriggerType.STRUCTURE, AxisCode.ROUGHNESS),
    EMBELLISHMENT("큐빅·단추", TriggerType.STRUCTURE, AxisCode.ROUGHNESS),
    PATCH_TRIM("자수·와펜·레이스", TriggerType.STRUCTURE, AxisCode.SEAM),
    HEAVY_FABRIC("무거운 옷", TriggerType.STRUCTURE, AxisCode.WEIGHT),
    THICK_FABRIC("두꺼운 옷", TriggerType.STRUCTURE, AxisCode.WEIGHT),
    ROUGH_TEXTURE("거친 소재", TriggerType.SENSATION, AxisCode.ROUGHNESS),
    PRICKLY_TEXTURE("따가운 소재", TriggerType.SENSATION, AxisCode.ROUGHNESS),
    CHAFING("쓸림", TriggerType.SENSATION, AxisCode.ROUGHNESS),
    STATIC("정전기 나는 소재", TriggerType.SENSATION, AxisCode.ROUGHNESS),
    STIFF("뻣뻣한 소재", TriggerType.SENSATION, AxisCode.ROUGHNESS),
    WARM_FABRIC("열감", TriggerType.SENSATION, AxisCode.HEAT);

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
