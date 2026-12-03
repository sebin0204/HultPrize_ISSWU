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
    BACK_PRINT = "BACK_PRINT"
    EMBELLISHMENT = "EMBELLISHMENT"
    HEAVY_FABRIC = "HEAVY_FABRIC"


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
