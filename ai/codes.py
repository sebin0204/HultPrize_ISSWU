"""docs/codes.md를 옮긴 코드 목록. 코드를 바꿀 때는 docs/codes.md를 먼저 수정함."""

from enum import Enum


class TriggerCode(str, Enum):
    # 1-1. 소재 (MATERIAL)
    WOOL = "WOOL"
    ANGORA = "ANGORA"
    ACRYLIC = "ACRYLIC"
    POLYESTER = "POLYESTER"
    NYLON = "NYLON"
    LINEN = "LINEN"
    SPANDEX = "SPANDEX"
    BRUSHED = "BRUSHED"
    RAYON = "RAYON"
    # 1-2. 구조·부위 (STRUCTURE)
    NECK_TAG = "NECK_TAG"
    THICK_SEAM = "THICK_SEAM"
    WAIST_BAND = "WAIST_BAND"
    CUFF_TIGHT = "CUFF_TIGHT"
    NECK_TIGHT = "NECK_TIGHT"
    BACK_PRINT = "BACK_PRINT"
    EMBELLISHMENT = "EMBELLISHMENT"
    PATCH_TRIM = "PATCH_TRIM"
    HEAVY_FABRIC = "HEAVY_FABRIC"
    THICK_FABRIC = "THICK_FABRIC"
    # 1-3. 감각 (SENSATION)
    ROUGH_TEXTURE = "ROUGH_TEXTURE"
    PRICKLY_TEXTURE = "PRICKLY_TEXTURE"
    CHAFING = "CHAFING"
    STATIC = "STATIC"
    STIFF = "STIFF"
    WARM_FABRIC = "WARM_FABRIC"


# 소재(MATERIAL) 코드. 리뷰의 소재 코드는 상품 정보에 그 소재가 있을 때만 근거로 씀 (docs/codes.md 1장 탐지 규칙)
MATERIAL_CODES = frozenset({
    TriggerCode.WOOL, TriggerCode.ANGORA, TriggerCode.ACRYLIC, TriggerCode.POLYESTER, TriggerCode.NYLON,
    TriggerCode.LINEN, TriggerCode.SPANDEX, TriggerCode.BRUSHED, TriggerCode.RAYON,
})


# docs/codes.md 4-2. 착용 후기 불편 항목: 1장의 STRUCTURE·SENSATION 코드 16개, 화면 묶음 순서 그대로.
# 후기 직접 입력 분류(/classify-discomfort, api.md 2-4)는 이 중 하나나 null만 돌려줌 (소재 코드는 주지 않음)
DISCOMFORT_CODES = (
    TriggerCode.ROUGH_TEXTURE, TriggerCode.PRICKLY_TEXTURE, TriggerCode.CHAFING, TriggerCode.STATIC, TriggerCode.STIFF,
    TriggerCode.NECK_TAG, TriggerCode.PATCH_TRIM, TriggerCode.EMBELLISHMENT, TriggerCode.BACK_PRINT, TriggerCode.THICK_SEAM,
    TriggerCode.HEAVY_FABRIC, TriggerCode.THICK_FABRIC, TriggerCode.WARM_FABRIC,
    TriggerCode.NECK_TIGHT, TriggerCode.CUFF_TIGHT, TriggerCode.WAIST_BAND,
)


# docs/codes.md 6. 옷 종류 (GarmentType). /classify-garment(api.md 2-5)가 이 중 하나나 null을 돌려줌
class GarmentType(str, Enum):
    TSHIRT = "TSHIRT"
    KNIT = "KNIT"
    SHIRT_BLOUSE = "SHIRT_BLOUSE"
    SWEATSHIRT_HOODIE = "SWEATSHIRT_HOODIE"
    PANTS = "PANTS"
    SKIRT = "SKIRT"
    DRESS = "DRESS"
    OUTER = "OUTER"
    OTHER = "OTHER"


class AxisCode(str, Enum):
    ROUGHNESS = "ROUGHNESS"
    PRESSURE = "PRESSURE"
    WEIGHT = "WEIGHT"
    SEAM = "SEAM"
    TAG = "TAG"
    HEAT = "HEAT"


class EvidenceSource(str, Enum):
    PRODUCT = "PRODUCT"
    REVIEW = "REVIEW"


class ErrorCode(str, Enum):
    INVALID_INPUT = "INVALID_INPUT"
    ANALYSIS_FAILED = "ANALYSIS_FAILED"


# docs/codes.md 1. 트리거 코드의 "관련 축" 열을 그대로 옮김. 코드 순서도 codes.md와 같게 유지함
RELATED_AXES = {
    TriggerCode.WOOL: (AxisCode.ROUGHNESS, AxisCode.HEAT),
    TriggerCode.ANGORA: (AxisCode.ROUGHNESS,),
    TriggerCode.ACRYLIC: (AxisCode.ROUGHNESS, AxisCode.HEAT),
    TriggerCode.POLYESTER: (AxisCode.HEAT,),
    TriggerCode.NYLON: (AxisCode.ROUGHNESS, AxisCode.HEAT),
    TriggerCode.LINEN: (AxisCode.ROUGHNESS,),
    TriggerCode.SPANDEX: (AxisCode.PRESSURE,),
    TriggerCode.BRUSHED: (AxisCode.ROUGHNESS, AxisCode.HEAT),
    TriggerCode.RAYON: (AxisCode.HEAT,),
    TriggerCode.NECK_TAG: (AxisCode.TAG,),
    TriggerCode.THICK_SEAM: (AxisCode.SEAM,),
    TriggerCode.WAIST_BAND: (AxisCode.PRESSURE,),
    TriggerCode.CUFF_TIGHT: (AxisCode.PRESSURE,),
    TriggerCode.NECK_TIGHT: (AxisCode.PRESSURE,),
    TriggerCode.BACK_PRINT: (AxisCode.ROUGHNESS,),
    TriggerCode.EMBELLISHMENT: (AxisCode.ROUGHNESS,),
    TriggerCode.PATCH_TRIM: (AxisCode.SEAM,),
    TriggerCode.HEAVY_FABRIC: (AxisCode.WEIGHT,),
    TriggerCode.THICK_FABRIC: (AxisCode.WEIGHT,),
    TriggerCode.ROUGH_TEXTURE: (AxisCode.ROUGHNESS,),
    TriggerCode.PRICKLY_TEXTURE: (AxisCode.ROUGHNESS,),
    TriggerCode.CHAFING: (AxisCode.ROUGHNESS,),
    TriggerCode.STATIC: (AxisCode.ROUGHNESS,),
    TriggerCode.STIFF: (AxisCode.ROUGHNESS,),
    TriggerCode.WARM_FABRIC: (AxisCode.HEAT,),
}

# 소재(MATERIAL) 코드. 나머지는 구조·부위(STRUCTURE) 코드
MATERIAL_CODES = frozenset(
    {
        TriggerCode.WOOL,
        TriggerCode.ANGORA,
        TriggerCode.ACRYLIC,
        TriggerCode.POLYESTER,
        TriggerCode.NYLON,
        TriggerCode.LINEN,
        TriggerCode.SPANDEX,
        TriggerCode.BRUSHED,
        TriggerCode.RAYON,
    }
)
