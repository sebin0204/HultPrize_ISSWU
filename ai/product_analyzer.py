"""상품 정보 분석 (F-07: 상품 텍스트 부분).

productText(상품명, 혼용률, 상세 설명)에서 상품명, 소재 혼용률, 상품 정보 근거(source=PRODUCT)를 규칙으로 뽑음.
LLM을 쓰지 않아 키가 없어도 돌아가고, 같은 입력이면 항상 같은 결과가 나옴.

- 키워드는 docs/codes.md 1장의 '상품 정보 탐지 근거' 열을 옮긴 것
- evidence는 productText에서 잘라 낸 원문 그대로 (요약·수정 없음)
- 코드마다 근거를 하나만 남김 (혼용률 표기가 있으면 그것을 우선)
- 혼용률 숫자가 없는 소재(예: "Acrylic / Nylon")는 detected에만 넣고 materials에는 넣지 않음.
  materials.percent가 정수 필수라 숫자를 지어내지 않기 위함
- 확신이 낮으면 넣지 않음. 아직 다루지 않는 코드: NECK_TAG, THICK_SEAM, BACK_PRINT
  (상품 글만으로 오탐 없이 잡기 어려워 실제 상품 글을 더 본 뒤 정함)
- 감각(SENSATION) 코드는 리뷰에서만 찾음. 단 WARM_FABRIC만 docs/codes.md에 상품 정보 근거(기모, 보온, 두께감 두꺼움)가 있어 여기서도 잡음
"""

import re
from dataclasses import dataclass
from typing import Dict, List, Optional

from codes import EvidenceSource, TriggerCode
from schemas import Detected, Material

# 한 글자 이름(울·모·마·면·견)은 앞뒤에 한글이 붙으면 다른 낱말의 일부로 보고 제외함 (예: 서울, 모자)
_SOLO = r"(?<![가-힣A-Za-z])"
_NOT_HANGUL_AFTER = r"(?![가-힣])"

# 소재 코드별 이름
_MATERIAL_NAMES: Dict[TriggerCode, List[str]] = {
    TriggerCode.WOOL: [
        r"램스울",
        r"메리노",
        r"양모",
        _SOLO + r"울(?:(?=혼방)|(?![가-힣]))",
        _SOLO + r"모" + _NOT_HANGUL_AFTER,
        r"wool",
    ],
    TriggerCode.ANGORA: [r"앙고라", r"angora"],
    TriggerCode.ACRYLIC: [r"아크릴", r"acrylic"],
    TriggerCode.POLYESTER: [r"폴리에스(?:터|테르)", r"폴리(?!우레탄|아미드)", r"polyester"],
    TriggerCode.NYLON: [r"나일론", r"나이론", r"nylon"],
    TriggerCode.LINEN: [r"린넨", r"리넨", _SOLO + r"마" + _NOT_HANGUL_AFTER, r"linen"],
    TriggerCode.SPANDEX: [
        r"스판덱스",
        r"스판",
        r"폴리우레탄",
        r"엘라스탄",
        r"spandex",
        r"(?<![a-z])span(?![a-z])",  # "Span 5%" 표기. Spanish·lifespan 같은 영어 단어는 제외
        r"elastane",
    ],
    TriggerCode.RAYON: [r"레이온", r"비스코스", r"rayon", r"viscose"],
}

# 우리 코드에는 없지만 혼용률에 같이 나오는 소재. 숫자를 엉뚱한 소재에 붙이지 않기 위해 필요함
_OTHER_NAMES: List[str] = [
    _SOLO + r"면" + _NOT_HANGUL_AFTER,
    _SOLO + r"견" + _NOT_HANGUL_AFTER,
    r"코튼", r"cotton", r"실크", r"silk", r"알파카", r"alpaca", r"캐시미어", r"cashmere",
    r"모달", r"modal", r"텐셀", r"tencel", r"리오셀", r"lyocell", r"아세테이트", r"acetate",
    r"큐프라", r"cupro", r"폴리아미드", r"polyamide",
]

_BRUSHED = r"(?<![비무노])기모"
# 상품 정보의 "두께감: 두꺼움" 표기. 선택지를 나열한 줄("두께감 두꺼움 보통 얇음")은 제외함
_THICK_LEVEL = r"두께감\s*[:：]?\s*(?:매우\s*)?(?:두꺼움|두툼|도톰)(?!\s*[/,·]?\s*(?:보통|중간|얇))"

# 혼용률이 없는 구조·부위 키워드. 잘못 넣는 것보다 놓치는 편이 낫도록 뜻이 분명한 것만 둠
_STRUCTURE_NAMES: Dict[TriggerCode, List[str]] = {
    TriggerCode.BRUSHED: [_BRUSHED],
    TriggerCode.WAIST_BAND: [
        r"허리\s*(?:밴딩|밴드|고무줄)",
        r"(?:밴딩|고무줄)\s*(?:허리|팬츠|바지|스커트)",
        r"고무줄",
    ],
    TriggerCode.CUFF_TIGHT: [r"소매\s*(?:시보리|립|밴딩)", r"(?:시보리|립)\s*소매"],
    TriggerCode.NECK_TIGHT: [
        r"터틀\s*넥",
        r"폴라(?!\s*(?:플리스|리스|폴리스|로이드))",  # 폴라 플리스는 목 모양이 아니라 원단 이름
        r"하이\s*넥",
        r"turtle\s*neck",
        r"high\s*neck",
    ],
    TriggerCode.EMBELLISHMENT: [r"큐빅", r"비즈(?!니스)", r"스팽글"],
    TriggerCode.PATCH_TRIM: [r"자수", r"와펜", r"패치(?!\s*워크)", r"레이스(?!\s*업)", r"embroider\w*"],
    TriggerCode.HEAVY_FABRIC: [r"헤비", r"(?<![a-z])heavy"],
    TriggerCode.THICK_FABRIC: [_THICK_LEVEL, r"두꺼운\s*(?:원단|소재)"],
    TriggerCode.WARM_FABRIC: [_BRUSHED, r"보온", _THICK_LEVEL],
}


def _alt(names: List[str]) -> str:
    return "|".join(names)


_ALL_MATERIAL_NAMES = _alt([n for names in _MATERIAL_NAMES.values() for n in names] + _OTHER_NAMES)
_PCT = r"(?P<pct>\d{1,3}(?:\.\d+)?)\s*%"
# "울 30%" 형태와 "30% 울" 형태. 한 상품 글은 보통 한 가지 형태로 쓰므로 하나만 고름
_NAME_FIRST = re.compile(r"(?P<name>" + _ALL_MATERIAL_NAMES + r")\s*" + _PCT, re.I)
_PCT_FIRST = re.compile(_PCT + r"\s*(?P<name>" + _ALL_MATERIAL_NAMES + r")", re.I)

_NAME_RES = {code: re.compile(_alt(names), re.I) for code, names in _MATERIAL_NAMES.items()}

# 코드 순서대로 근거를 찾기 위한 키워드 표 (소재 + 구조)
_MENTION_RES: Dict[TriggerCode, "re.Pattern[str]"] = {}
for _code in TriggerCode:
    _names = _MATERIAL_NAMES.get(_code) or _STRUCTURE_NAMES.get(_code)
    if _names:
        _MENTION_RES[_code] = re.compile(_alt(_names), re.I)

# "기모 없음"처럼 뒤에서 부정하는 경우는 근거로 쓰지 않음
_NEGATION_AFTER = re.compile(r"\s*(?:없|미포함|불포함|제외|무첨가|무함유|미사용|사용하지|들어가지)")

_LABELED_NAME = re.compile(r"^\s*(?:상품명|제품명)\s*[:：]\s*(?P<name>.+?)\s*$", re.M)
_FIELD_LINE = re.compile(r"^\s*(?:소재|재질|혼용률|원단|색상|사이즈|제조|원산지)\s*[:：]")
_MAX_NAME_LEN = 100


@dataclass(frozen=True)
class ProductAnalysis:
    product_name: str
    materials: List[Material]
    detected: List[Detected]


@dataclass(frozen=True)
class _PercentHit:
    code: Optional[TriggerCode]  # 우리 코드에 없는 소재(면 등)는 None
    percent: float
    evidence: str


def _code_of(name: str) -> Optional[TriggerCode]:
    for code, regex in _NAME_RES.items():
        if regex.fullmatch(name):
            return code
    return None


def _percent_hits(text: str) -> List[_PercentHit]:
    best: List[_PercentHit] = []
    for pattern in (_NAME_FIRST, _PCT_FIRST):
        hits = []
        for m in pattern.finditer(text):
            percent = float(m.group("pct"))
            if 0 < percent <= 100:
                hits.append(_PercentHit(_code_of(m.group("name")), percent, m.group(0)))
        if _is_better(hits, best):
            best = hits
    return best


def _is_better(hits: List[_PercentHit], best: List[_PercentHit]) -> bool:
    """많이 잡은 쪽을 고르고, 같으면 합이 100에 가까운 쪽을 고름."""
    if len(hits) != len(best):
        return len(hits) > len(best)
    if not hits:
        return False
    return abs(sum(h.percent for h in hits) - 100) < abs(sum(h.percent for h in best) - 100)


def _first_mention(text: str, regex: "re.Pattern[str]") -> Optional[str]:
    for m in regex.finditer(text):
        if _NEGATION_AFTER.match(text, m.end()):
            continue
        return m.group(0)
    return None


def _clean_name(raw: str) -> str:
    return re.sub(r"\s+", " ", raw).strip()[:_MAX_NAME_LEN]


def extract_product_name(text: str) -> str:
    """'상품명:' 줄이 있으면 그 값, 없으면 첫 줄. 첫 줄이 '소재:' 같은 항목 줄이면 모른다고 보고 빈 문자열."""
    labeled = _LABELED_NAME.search(text)
    if labeled:
        return _clean_name(labeled.group("name"))
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        return "" if _FIELD_LINE.match(line) else _clean_name(line)
    return ""


def analyze_product_text(text: str) -> ProductAnalysis:
    text = text or ""
    materials: List[Material] = []
    evidence_by_code: Dict[TriggerCode, str] = {}

    for hit in _percent_hits(text):
        if hit.code is None or hit.code in evidence_by_code:
            continue
        evidence_by_code[hit.code] = hit.evidence
        materials.append(Material(code=hit.code, percent=int(hit.percent + 0.5)))

    for code, regex in _MENTION_RES.items():
        if code in evidence_by_code:
            continue
        evidence = _first_mention(text, regex)
        if evidence:
            evidence_by_code[code] = evidence

    detected = [
        Detected(code=code, source=EvidenceSource.PRODUCT, evidence=evidence)
        for code, evidence in evidence_by_code.items()
    ]
    return ProductAnalysis(product_name=extract_product_name(text), materials=materials, detected=detected)
