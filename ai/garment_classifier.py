"""옷 종류 분류 (F-27, docs/api.md 2-5).

상품 이름 하나를 옷 종류 9개(codes.md 6장) 중 하나로 분류함. 이름만으로 알 수 없으면 None.
기준 문서: prompts/garment_classification.md

- 먼저 키워드로 찾음 (LLM 없이 바로, 같은 이름이면 항상 같은 결과)
  · 한국어 상품명은 마지막 낱말이 옷 종류라서("니트 원피스" = 원피스) 이름에서 가장 뒤에 나온 키워드를 씀
  · 같은 자리에서 끝나는 키워드가 여럿이면 긴 것을 씀("티셔츠"의 "셔츠", "후드티"의 "티"를 피함)
- 키워드가 없을 때만 LLM에 물음 (전체 4초 제한, 재시도 없음). 넘기면 GarmentClassificationError (→ 502)
- LLM이 9개 밖의 값을 주면 실패로 보지 않고 None으로 바꿈. JSON을 해석하지 못하면 GarmentClassificationError (→ 502)
"""

import asyncio
import json
import re
from pathlib import Path
from typing import List, Optional, Tuple

from pydantic import BaseModel, ValidationError

import review_analyzer
from codes import GarmentType

# api.md 2-5: 앞뒤 공백을 자른 1~200자
MAX_NAME_LENGTH = 200
# api.md 2-5: AI의 LLM 호출은 4초, 재시도 없음 (BE는 응답을 5초까지 기다림)
LLM_TIMEOUT_SECONDS = 4
LLM_MAX_RETRIES = 0

PROMPT_PATH = Path(__file__).parent / "prompts" / "garment_classification.md"
_PROMPT_RE = re.compile(r"<!-- PROMPT START -->\s*(.*?)\s*<!-- PROMPT END -->", re.S)

# 낱말 앞뒤가 한글·영문이 아닌지 (영문 키워드가 다른 단어의 일부로 잡히지 않게)
_EN_START = r"(?<![a-z])"
_EN_END = r"(?![a-z])"

# (옷 종류, 키워드 패턴). 순서는 상관없음: 이름에서 가장 뒤에 나온 것, 같으면 긴 것을 씀
_KEYWORDS: List[Tuple[GarmentType, str]] = [
    (GarmentType.KNIT, r"니트|스웨터|가디건|카디건|풀오버|터틀\s*넥|"
                       + _EN_START + r"(?:knit\w*|sweater|cardigan|pullover|turtle\s*neck)" + _EN_END),
    (GarmentType.SWEATSHIRT_HOODIE, r"맨투맨\s*티?|스웨트\s*셔츠|후드\s*(?:티|집업|짚업)?|후디|"
                                    + _EN_START + r"(?:sweatshirt|hoodie|hoody)" + _EN_END),
    (GarmentType.TSHIRT, r"티셔츠|(?:반팔|긴팔|크롭|롱슬리브|슬리브리스|헨리넥|로고|그래픽|레터링|포켓|"
                         r"베이직|라운드|브이넥|오버핏|무지)\s*티(?![가-힣])|롱\s*슬리브|"
                         r"(?<![가-힣])티(?![가-힣])|탱크\s*탑|나시|(?:반팔|긴팔)(?=\s*$)|"
                         + _EN_START + r"(?:t-?shirts?|tee|long\s*sleeve|tank\s*top)" + _EN_END),
    (GarmentType.SHIRT_BLOUSE, r"셔츠|남방|블라우스|" + _EN_START + r"(?:shirts?|blouse)" + _EN_END),
    (GarmentType.PANTS, r"팬츠|바지|슬랙스|청바지|진(?=\s*$)|데님\s*진|조거|레깅스|쇼츠|버뮤다|"
                        + _EN_START + r"(?:pants|trousers|slacks|jeans|joggers?|leggings|shorts)" + _EN_END),
    (GarmentType.SKIRT, r"스커트|치마|" + _EN_START + r"skirts?" + _EN_END),
    (GarmentType.DRESS, r"원피스|드레스|" + _EN_START + r"(?:dress|one\s*-?piece)" + _EN_END),
    (GarmentType.OUTER, r"코트|자켓|재킷|점퍼|블루종|패딩|다운|바람막이|아노락|파카|야상|무스탕|블레이저|"
                        r"트렌치|플리스|후리스|(?<![가-힣])집업|베스트(?!셀러)|조끼|"
                        + _EN_START + r"(?:coat|jacket|jumper|blouson|padding|parka|anorak|blazer|"
                        r"fleece|vest)" + _EN_END),
    (GarmentType.OTHER, r"점프\s*슈트|오버올|멜빵|셋업|파자마|잠옷|수영복|" + _EN_START + r"(?:jumpsuit|overalls?)" + _EN_END),
]
_KEYWORD_RES = [(code, re.compile(pattern, re.I)) for code, pattern in _KEYWORDS]

# 옷이 아닌 상품. 옷 키워드보다 뒤에 나오면("니트 비니", "후드 머플러") 옷이 아니라고 보고 None (LLM에도 묻지 않음)
_NOT_GARMENT_RE = re.compile(
    r"비니|모자|버킷\s*햇|볼\s*캡|머플러|목도리|스카프|넥워머|장갑|양말|삭스|가방|백팩|파우치|슬리퍼|신발|"
    + _EN_START + r"(?:beanie|hat|cap|muffler|scarf|gloves?|socks|bag)" + _EN_END,
    re.I,
)


class GarmentClassificationError(Exception):
    """LLM 호출 실패 또는 출력이 JSON/스키마 검증을 통과하지 못함 → ANALYSIS_FAILED."""


class _LLMOutput(BaseModel):
    # 9개 밖의 값은 전체 실패 대신 None으로 바꾸려고 str로 받음
    garmentType: Optional[str] = None


def load_system_prompt() -> str:
    match = _PROMPT_RE.search(PROMPT_PATH.read_text(encoding="utf-8"))
    if not match:
        raise RuntimeError(f"{PROMPT_PATH.name}에서 PROMPT START/END 구간을 찾지 못함")
    return match.group(1)


def is_valid_name(name: str) -> bool:
    """앞뒤 공백을 자른 길이가 1~200자인지."""
    return 1 <= len(name.strip()) <= MAX_NAME_LENGTH


def is_not_garment(name: str) -> bool:
    """옷이 아닌 상품 낱말이 이름에서 가장 뒤에 오는지 ("니트 비니"는 True, "비니 패턴 니트"는 False)."""
    last_item = max((m.end() for m in _NOT_GARMENT_RE.finditer(name)), default=-1)
    if last_item < 0:
        return False
    last_garment = max((m.end() for _, regex in _KEYWORD_RES for m in regex.finditer(name)), default=-1)
    return last_item > last_garment


def classify_by_keyword(name: str) -> Optional[GarmentType]:
    """이름에서 가장 뒤에 나온 옷 종류 키워드. 같은 자리에서 끝나면 긴 키워드. 없으면 None."""
    best: Optional[Tuple[int, int, GarmentType]] = None  # (끝 위치, 길이, 종류)
    for code, regex in _KEYWORD_RES:
        for m in regex.finditer(name):
            candidate = (m.end(), m.end() - m.start(), code)
            if best is None or candidate[:2] > best[:2]:
                best = candidate
    return best[2] if best else None


def parse_llm_output(raw_text: str) -> Optional[GarmentType]:
    try:
        output = _LLMOutput.model_validate(json.loads(review_analyzer._extract_json(raw_text)))
    except (json.JSONDecodeError, ValidationError) as e:
        raise GarmentClassificationError(f"LLM 출력 검증 실패: {type(e).__name__}") from None
    value = (output.garmentType or "").strip()
    return GarmentType(value) if value in GarmentType.__members__ else None


async def classify(name: str, use_llm: bool) -> Optional[GarmentType]:
    """키워드로 먼저 찾고, 없을 때만 LLM(use_llm=True일 때)에 물음."""
    name = name.strip()
    if is_not_garment(name):
        return None
    found = classify_by_keyword(name)
    if found is not None or not use_llm:
        return found
    user_content = json.dumps({"name": name}, ensure_ascii=False)
    try:
        # openai의 timeout은 연결·읽기 단계마다 따로 걸려 전체가 4초를 넘을 수 있으므로 전체 시간도 4초로 자름
        raw = await asyncio.wait_for(
            review_analyzer._call_llm(
                load_system_prompt(), user_content, timeout=LLM_TIMEOUT_SECONDS, max_retries=LLM_MAX_RETRIES
            ),
            timeout=LLM_TIMEOUT_SECONDS,
        )
    except asyncio.TimeoutError:
        raise GarmentClassificationError("LLM 호출 시간 초과") from None
    except review_analyzer.ReviewAnalysisError as e:
        raise GarmentClassificationError(str(e)) from None
    return parse_llm_output(raw)
