"""상품 정보 분석 (F-07: 상품 텍스트 부분).

productText(상품명, 혼용률, 상세 설명)에서 상품명, 소재 혼용률, 상품 정보 근거(source=PRODUCT)를 규칙으로 뽑음.
LLM을 쓰지 않아 키가 없어도 돌아가고, 같은 입력이면 항상 같은 결과가 나옴.

- 키워드는 docs/codes.md 1장의 '상품 정보 탐지 근거' 열을 옮긴 것
- evidence는 productText에서 잘라 낸 원문 그대로 (요약·수정 없음)
- 코드마다 근거를 하나만 남김 (혼용률 표기가 있으면 그것을 우선)
- materials에는 읽은 소재를 글에 나온 순서대로 담음 (docs/api.md 2-2)
  · 혼용률 숫자가 붙은 소재는 우리 코드에 없는 것(면·알파카 등)도 code=None, name=표기로 담음
  · 숫자가 없는 소재(예: "Acrylic / Nylon / Alpaca", "소재: 면")는 코드가 없어도 percent=None으로 담음. 숫자를 지어내지 않음
    (코드 없는 소재는 혼용률이 100%를 채우지 못했을 때만. "알파카 니트 / 아크릴 60% 울 40%"의 알파카는 넣지 않음)
    ("실크 터치", "캐시미어 같은 촉감"처럼 느낌을 빗댄 말과 "앞 면"처럼 소재가 아닌 '면'은 넣지 않음)
  · 기모 같은 가공 표기는 소재가 아니라 materials에 넣지 않음
  · 폴리아미드는 나일론과 같은 소재라 NYLON으로 봄 (materials 이름은 "나일론", 근거는 표기 그대로)
- 상품명은 '상품명:' 줄이나 짧은 첫 줄처럼 이름이 분명할 때만 주고 아니면 None. 설명 문장은 이름으로 쓰지 않음
  (캡처에서 옮긴 글만 있으면 '상품명:' 줄만 봄)
- 옷 종류(category)는 상품명 → 글 앞부분 → 글 전체 순서로 키워드를 찾음
- 확신이 낮으면 넣지 않음. 아직 다루지 않는 코드: NECK_TAG, THICK_SEAM, BACK_PRINT
  (상품 글만으로 오탐 없이 잡기 어려워 실제 상품 글을 더 본 뒤 정함)
- 감각(SENSATION) 코드는 리뷰에서만 찾음. 단 WARM_FABRIC만 docs/codes.md에 상품 정보 근거(기모, 보온, 두께감 두꺼움)가 있어 여기서도 잡음
"""

import re
from dataclasses import dataclass
from typing import Dict, List, Optional, Set, Tuple

from codes import MATERIAL_CODES, EvidenceSource, TriggerCode
from schemas import Detected, Material

def _alt(names: List[str]) -> str:
    return "|".join(names)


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
    TriggerCode.NYLON: [r"나일론", r"나이론", r"nylon", r"폴리아미드", r"polyamide"],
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

# 소재 코드별 화면 이름 (materials[].name에 씀)
_MATERIAL_LABELS: Dict[TriggerCode, str] = {
    TriggerCode.WOOL: "울",
    TriggerCode.ANGORA: "앙고라",
    TriggerCode.ACRYLIC: "아크릴",
    TriggerCode.POLYESTER: "폴리에스터",
    TriggerCode.NYLON: "나일론",
    TriggerCode.LINEN: "린넨",
    TriggerCode.SPANDEX: "스판덱스",
    TriggerCode.RAYON: "레이온",
}

# 우리 코드에는 없지만 혼용률에 같이 나오는 소재: (표기 패턴들, 화면 이름).
# 숫자를 엉뚱한 소재에 붙이지 않기 위해 필요하고, 숫자가 붙어 있으면 materials에도 담음
_OTHER_MATERIALS: List[Tuple[List[str], str]] = [
    ([_SOLO + r"면" + _NOT_HANGUL_AFTER, r"코튼", r"cotton"], "면"),
    ([_SOLO + r"견" + _NOT_HANGUL_AFTER, r"실크", r"silk"], "실크"),
    ([r"알파카", r"alpaca"], "알파카"),
    ([r"캐시미어", r"cashmere"], "캐시미어"),
    ([r"모달", r"modal"], "모달"),
    ([r"텐셀", r"tencel"], "텐셀"),
    ([r"리오셀", r"lyocell"], "리오셀"),
    ([r"아세테이트", r"acetate"], "아세테이트"),
    ([r"큐프라", r"cupro"], "큐프라"),
]
_OTHER_NAMES: List[str] = [name for names, _ in _OTHER_MATERIALS for name in names]
_OTHER_RES = [(re.compile(_alt(names), re.I), label) for names, label in _OTHER_MATERIALS]

# 혼용률 합이 이만큼이면 다 적힌 것으로 봄 (반올림 오차 허용)
_FULL_PERCENT = 99
# 숫자 없이 이름만 나온 코드 없는 소재를 materials에 담을 때 거르는 경우
# "실크 터치", "캐시미어 같은 촉감"처럼 느낌을 빗댄 말
_LIKENESS_AFTER = re.compile(r"\s*(?:터치|감|같|느낌|처럼|못지않|부럽지|라이크|-?like)", re.I)
# "앞 면", "한 면"처럼 쪽·겉을 뜻하는 '면'
_SIDE_BEFORE = re.compile(r"(?:앞|뒷|뒤|한|양|안|겉|속|측|단|정|윗|아랫|바깥|옆|두|세|네)\s+$")

# 옷 종류 키워드. 뜻이 겹치면 위쪽(구체적인 것)이 우선하고, 같은 글에서는 먼저 나온 것을 씀
_CATEGORIES: List[Tuple[str, str]] = [
    ("가디건", r"가디건|카디건|cardigan"),
    ("맨투맨", r"맨투맨|스웨트\s*셔츠|sweatshirt"),
    ("후드티", r"후드|후디|hoodie"),
    ("니트", r"니트|스웨터|knit|sweater"),
    ("플리스", r"플리스|후리스|fleece"),
    ("티셔츠", r"티셔츠|반팔티|긴팔티|t-?shirt"),
    ("블라우스", r"블라우스|blouse"),
    ("셔츠", r"셔츠|남방|shirt"),
    ("원피스", r"원피스|dress"),
    ("점프슈트", r"점프\s*슈트|jumpsuit"),
    ("청바지", r"청바지|데님\s*팬츠|jeans"),
    ("레깅스", r"레깅스|leggings"),
    ("팬츠", r"슬랙스|조거|팬츠|바지|pants|trousers"),
    ("스커트", r"스커트|치마|skirt"),
    ("코트", r"코트|coat"),
    ("패딩", r"패딩|padding"),
    ("자켓", r"자켓|재킷|jacket|점퍼|바람막이"),
    ("조끼", r"조끼|베스트|vest"),
]
_CATEGORY_RES = [(label, re.compile(pattern, re.I)) for label, pattern in _CATEGORIES]
_CATEGORY_FALLBACK_CHARS = 300  # 상품명이 없을 때 글 앞부분만 봄 (뒤쪽 설명의 코디 추천 등은 제외)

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
    # 원단 중량 표기: 헤비, 고중량, "9온스"·"12oz" 같은 무게
    TriggerCode.HEAVY_FABRIC: [r"헤비", r"(?<![a-z])heavy", r"고중량", r"\d+(?:\.\d+)?\s*(?:온스|oz)(?![a-z])"],
    TriggerCode.THICK_FABRIC: [_THICK_LEVEL, r"두꺼운\s*(?:원단|소재)"],
    TriggerCode.WARM_FABRIC: [_BRUSHED, r"보온", _THICK_LEVEL],
}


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

_LABELED_NAME = re.compile(r"^[ \t]*(?:상품명|제품명)[ \t]*[:：][ \t]*(?P<name>.+?)[ \t]*$", re.M)  # 값이 비면 다음 줄을 읽지 않음
_FIELD_LINE = re.compile(r"^\s*(?:소재|재질|혼용률|원단|색상|사이즈|제조|원산지)\s*[:：]")
_MAX_NAME_LEN = 100


@dataclass(frozen=True)
class ProductAnalysis:
    product_name: Optional[str]
    category: Optional[str]
    materials: List[Material]
    detected: List[Detected]


@dataclass(frozen=True)
class _PercentHit:
    code: Optional[TriggerCode]  # 우리 코드에 없는 소재(면 등)는 None
    name: str  # 화면 이름 (울, 면 ...)
    percent: float
    evidence: str
    pos: int  # 글 안에서의 위치. 표기 순서를 지키기 위함


def _resolve(name: str) -> Optional[Tuple[Optional[TriggerCode], str]]:
    """표기 → (코드 또는 None, 화면 이름). 아는 소재가 아니면 None."""
    for code, regex in _NAME_RES.items():
        if regex.fullmatch(name):
            return code, _MATERIAL_LABELS[code]
    for regex, label in _OTHER_RES:
        if regex.fullmatch(name):
            return None, label
    return None


def _percent_hits(text: str) -> List[_PercentHit]:
    best: List[_PercentHit] = []
    for pattern in (_NAME_FIRST, _PCT_FIRST):
        hits = []
        for m in pattern.finditer(text):
            percent = float(m.group("pct"))
            resolved = _resolve(m.group("name"))
            if 0 < percent <= 100 and resolved:
                hits.append(_PercentHit(resolved[0], resolved[1], percent, m.group(0), m.start()))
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


def _first_mention_match(text: str, regex: "re.Pattern[str]") -> Optional["re.Match[str]"]:
    for m in regex.finditer(text):
        if _NEGATION_AFTER.match(text, m.end()):
            continue
        return m
    return None


def _plain_material_mention(text: str, regex: "re.Pattern[str]", label: str) -> Optional["re.Match[str]"]:
    """숫자 없이 이름만 나온 코드 없는 소재의 첫 언급. 부정·느낌 비유·'앞 면' 같은 경우는 건너뜀."""
    for m in regex.finditer(text):
        if _NEGATION_AFTER.match(text, m.end()) or _LIKENESS_AFTER.match(text, m.end()):
            continue
        if label == "면" and _SIDE_BEFORE.search(text, 0, m.start()):
            continue
        return m
    return None


def _first_mention(text: str, regex: "re.Pattern[str]") -> Optional[str]:
    m = _first_mention_match(text, regex)
    return m.group(0) if m else None


def _clean_name(raw: str) -> str:
    return re.sub(r"\s+", " ", raw).strip()[:_MAX_NAME_LEN]


_SENTENCE_END = re.compile(r"(?:[.!?。]|[다요죠])$")
_MAX_LOOKS_LIKE_NAME_LEN = 60


def _looks_like_name(line: str) -> bool:
    """첫 줄이 상품명 같은지. 길거나 문장처럼 끝나거나 혼용률 숫자가 있으면 설명으로 보고 이름으로 쓰지 않음."""
    return len(line) <= _MAX_LOOKS_LIKE_NAME_LEN and "%" not in line and not _SENTENCE_END.search(line)


def extract_product_name(text: str, allow_first_line: bool = True) -> Optional[str]:
    """'상품명:' 줄이 있으면 그 값. 없으면 짧은 첫 줄만 이름으로 봄.
    첫 줄이 '소재:' 같은 항목 줄이거나 설명 문장이면 이름을 모른다고 보고 None.
    allow_first_line=False면 '상품명:' 줄만 씀. 캡처에서 옮긴 글은 이름이 분명할 때만 그 줄이 있으므로,
    첫 줄이 설명 문장의 일부("버튼의 온,오프 방식에 따라 …")여도 이름으로 쓰지 않음."""
    labeled = _LABELED_NAME.search(text)
    if labeled:
        return _clean_name(labeled.group("name")) or None
    if not allow_first_line:
        return None
    for line in text.splitlines():
        line = line.strip()
        if not line:
            continue
        if _FIELD_LINE.match(line) or not _looks_like_name(line):
            return None
        return _clean_name(line) or None
    return None


def extract_category(text: str, product_name: Optional[str]) -> Optional[str]:
    """옷 종류. 상품명에서 먼저 찾고, 없으면 글 앞부분, 그래도 없으면 글 전체에서 가장 먼저 나오는 키워드를 씀.
    앞부분을 먼저 보는 것은 뒤쪽 코디 추천 등을 피하려는 것이고, 앞부분에 옷 종류가 없을 때만 전체를 봄."""
    for source in (product_name or "", text[:_CATEGORY_FALLBACK_CHARS], text):
        best: Optional[Tuple[int, str]] = None
        for label, regex in _CATEGORY_RES:
            m = regex.search(source)
            if m and (best is None or m.start() < best[0]):
                best = (m.start(), label)
        if best:
            return best[1]
    return None


def material_codes(materials: List[Material], detected: List[Detected]) -> Set[TriggerCode]:
    """상품 정보에서 찾은 소재 코드 (혼용률의 소재 + 기모 같은 상품 글 표기). 리뷰의 소재 코드를 거를 때 씀."""
    found = {m.code for m in materials if m.code is not None}
    found |= {d.code for d in detected if d.code in MATERIAL_CODES}
    return found


def analyze_product_text(text: str, allow_first_line_name: bool = True) -> ProductAnalysis:
    text = text or ""
    positioned: List[Tuple[int, Material]] = []
    seen_keys = set()
    evidence_by_code: Dict[TriggerCode, str] = {}

    for hit in _percent_hits(text):
        key = hit.code or hit.name
        if key in seen_keys:
            continue
        seen_keys.add(key)
        positioned.append((hit.pos, Material(code=hit.code, name=hit.name, percent=int(hit.percent + 0.5))))
        if hit.code is not None:
            evidence_by_code[hit.code] = hit.evidence

    for code, regex in _MENTION_RES.items():
        if code in evidence_by_code:
            continue
        match = _first_mention_match(text, regex)
        if not match:
            continue
        evidence_by_code[code] = match.group(0)
        # 숫자 없이 이름만 나온 소재도 materials에 담음. 기모 같은 가공·구조 표기는 소재가 아니라 제외
        if code in _MATERIAL_LABELS and code not in seen_keys:
            seen_keys.add(code)
            positioned.append((match.start(), Material(code=code, name=_MATERIAL_LABELS[code], percent=None)))

    # 코드 없는 소재(면·알파카 등)도 숫자 없이 이름만 나오면 percent=None으로 담음 (docs/api.md 2-2).
    # 단 혼용률이 이미 100%를 채웠으면 상품명·설명에만 나온 이름("알파카 니트")은 실제 소재가 아니라고 보고 넣지 않음
    listed_percent = sum(m.percent or 0 for _, m in positioned)
    for regex, label in ([] if listed_percent >= _FULL_PERCENT else _OTHER_RES):
        if label in seen_keys:
            continue
        match = _plain_material_mention(text, regex, label)
        if match:
            seen_keys.add(label)
            positioned.append((match.start(), Material(code=None, name=label, percent=None)))

    detected = [
        Detected(code=code, source=EvidenceSource.PRODUCT, evidence=evidence)
        for code, evidence in evidence_by_code.items()
    ]
    product_name = extract_product_name(text, allow_first_line=allow_first_line_name)
    return ProductAnalysis(
        product_name=product_name,
        category=extract_category(text, product_name),
        materials=[material for _, material in sorted(positioned, key=lambda item: item[0])],
        detected=detected,
    )
