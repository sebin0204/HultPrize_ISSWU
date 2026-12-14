"""착용 후기 직접 입력 분류 (F-17, docs/api.md 2-4).

후기의 "그 외 (직접 입력)" 문장 하나를 후기 불편 항목 16개(codes.md 4-2) 중 가장 가까운 하나로 분류함.
맞는 것이 없거나 애매하면 None. 기준 문서: prompts/discomfort_classification.md

- LLM 호출은 8초 제한, 재시도 없음. 실패하거나 출력을 해석하지 못하면 DiscomfortClassificationError (→ 502)
- 16개가 아닌 코드(소재 코드, 없는 코드)는 실패로 보지 않고 None으로 바꿈
- 입력 문장은 개인적인 내용일 수 있어 로그·예외 메시지에 넣지 않음
"""

import json
import re
from pathlib import Path
from typing import Optional

from pydantic import BaseModel, ValidationError

import review_analyzer
from codes import DISCOMFORT_CODES, TriggerCode

# api.md 2-4: 앞뒤 공백을 자른 1~100자
MAX_TEXT_LENGTH = 100
# api.md 2-4: AI의 LLM 호출은 8초, 재시도 없음 (BE는 응답을 10초까지 기다림)
LLM_TIMEOUT_SECONDS = 8
LLM_MAX_RETRIES = 0

PROMPT_PATH = Path(__file__).parent / "prompts" / "discomfort_classification.md"
_PROMPT_RE = re.compile(r"<!-- PROMPT START -->\s*(.*?)\s*<!-- PROMPT END -->", re.S)

_ALLOWED = {code.value for code in DISCOMFORT_CODES}


class DiscomfortClassificationError(Exception):
    """LLM 호출 실패 또는 출력이 JSON/스키마 검증을 통과하지 못함 → ANALYSIS_FAILED."""


class _LLMOutput(BaseModel):
    # 16개 밖의 코드는 전체 실패 대신 None으로 바꾸려고 str로 받음
    code: Optional[str] = None


def load_system_prompt() -> str:
    match = _PROMPT_RE.search(PROMPT_PATH.read_text(encoding="utf-8"))
    if not match:
        raise RuntimeError(f"{PROMPT_PATH.name}에서 PROMPT START/END 구간을 찾지 못함")
    return match.group(1)


def is_valid_text(text: str) -> bool:
    """앞뒤 공백을 자른 길이가 1~100자인지."""
    return 1 <= len(text.strip()) <= MAX_TEXT_LENGTH


def parse_llm_output(raw_text: str) -> Optional[TriggerCode]:
    """LLM 출력 텍스트 → 16개 중 하나 또는 None.

    - JSON 파싱·스키마 검증 실패: DiscomfortClassificationError
    - 16개가 아닌 code(소재 코드, 없는 코드, 빈 문자열): None
    """
    try:
        output = _LLMOutput.model_validate(json.loads(review_analyzer._extract_json(raw_text)))
    except (json.JSONDecodeError, ValidationError) as e:
        raise DiscomfortClassificationError(f"LLM 출력 검증 실패: {type(e).__name__}") from None
    code = (output.code or "").strip()
    return TriggerCode(code) if code in _ALLOWED else None


async def classify(text: str) -> Optional[TriggerCode]:
    """직접 입력 문장을 분류함. LLM_API_KEY, LLM_MODEL이 있어야 함 (없을 때의 mock은 main.py가 처리)."""
    user_content = json.dumps({"text": text.strip()}, ensure_ascii=False)
    try:
        raw = await review_analyzer._call_llm(
            load_system_prompt(), user_content, timeout=LLM_TIMEOUT_SECONDS, max_retries=LLM_MAX_RETRIES
        )
    except review_analyzer.ReviewAnalysisError as e:
        # 예외 메시지에는 원인 종류만 있고 입력 문장은 없음
        raise DiscomfortClassificationError(str(e)) from None
    return parse_llm_output(raw)
