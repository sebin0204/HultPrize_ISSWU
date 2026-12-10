"""6개 감각 축 점수(0~5) 계산. 기준 문서: prompts/axis_scoring.md

LLM을 쓰지 않는 규칙 기반 계산이라 같은 입력이면 항상 같은 점수가 나옴.
판정(안심/주의)은 하지 않음. 판정은 BE가 이 점수와 detected로 함.
"""

from typing import Iterable

from codes import MATERIAL_CODES, RELATED_AXES, AxisCode, EvidenceSource
from schemas import AxisScores, Detected, Material

MAX_SCORE = 5

# 관련 소재 혼용률 합(%) → 점수. 위에서부터 처음 맞는 줄을 씀
_MATERIAL_TIERS = ((60, 3), (30, 2), (1, 1))
_UNKNOWN_PERCENT_LEVEL = 1  # 소재는 적혀 있는데 혼용률 숫자가 없을 때
_STRUCTURE_LEVEL = 2  # 구조·부위 표기가 상품 정보에 있을 때
_REVIEW_LEVELS = {0: 0, 1: 2, 2: 3}  # 관련 불편 후기 수 → 점수. 3건 이상은 4
_REVIEW_MANY_LEVEL = 4


def compute_axis_scores(materials: Iterable[Material], detected: Iterable[Detected]) -> AxisScores:
    """상품 정보(혼용률, 구조 표기)와 후기 근거로 축별 점수를 계산함."""
    materials = list(materials)
    detected = list(detected)

    # 코드가 없는 소재(면 등)와 비율을 모르는 소재는 합산에서 빼고, 비율 모름은 product_codes로 처리함
    percent_by_code = {}
    for material in materials:
        if material.code is not None and material.percent is not None:
            percent_by_code[material.code] = max(percent_by_code.get(material.code, 0), material.percent)
    product_codes = {d.code for d in detected if d.source == EvidenceSource.PRODUCT}

    scores = {}
    for axis in AxisCode:
        product_level = max(
            _material_level(axis, percent_by_code, product_codes),
            _STRUCTURE_LEVEL if _has_structure(axis, product_codes) else 0,
        )
        review_level = _review_level(len(_review_evidences(axis, detected)))
        score = max(product_level, review_level)
        if product_level > 0 and review_level > 0:
            score += 1  # 상품 정보와 후기가 같은 축을 가리키면 한 단계 더 높임
        scores[axis.value] = min(score, MAX_SCORE)
    return AxisScores(**scores)


def _material_level(axis: AxisCode, percent_by_code: dict, product_codes: set) -> int:
    total = 0
    unknown_percent = False
    for code in MATERIAL_CODES:
        if axis not in RELATED_AXES[code]:
            continue
        if code in percent_by_code:
            total += percent_by_code[code]
        elif code in product_codes:
            unknown_percent = True
    total = min(total, 100)
    for minimum, level in _MATERIAL_TIERS:
        if total >= minimum:
            return level
    return _UNKNOWN_PERCENT_LEVEL if unknown_percent else 0


def _has_structure(axis: AxisCode, product_codes: set) -> bool:
    # 소재가 아닌 코드(구조·부위, 감각). 감각 코드는 WARM_FABRIC만 상품 정보에서 잡힘
    return any(code not in MATERIAL_CODES and axis in RELATED_AXES[code] for code in product_codes)


def _review_evidences(axis: AxisCode, detected: list) -> set:
    # 한 문장에 코드가 둘 붙어도 한 건으로 셈 (예: 울·아크릴 모두 걸린 "까슬거려요")
    return {d.evidence for d in detected if d.source == EvidenceSource.REVIEW and axis in RELATED_AXES[d.code]}


def _review_level(count: int) -> int:
    return _REVIEW_LEVELS.get(count, _REVIEW_MANY_LEVEL)
