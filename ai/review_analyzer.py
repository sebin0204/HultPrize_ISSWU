"""리뷰 문장 분석 (F-07).

리뷰에서 감각 관련 불편 표현을 찾아 TriggerCode에 매핑함.
- 프롬프트: prompts/review_analysis.md
- LLM: OpenAI. 키는 환경변수 LLM_API_KEY, 모델 이름은 LLM_MODEL.
  ai/.env가 있으면 import할 때 읽어서 환경변수로 넣음 (이미 설정된 환경변수가 우선)
  둘 중 하나라도 없으면 llm_enabled()가 False → main.py가 mock 응답을 돌려줌
- LLM 출력은 JSON으로 받아 Pydantic 검증을 통과한 것만 돌려줌
"""

import asyncio
import json
import os
import re
from pathlib import Path
from typing import List, Set

from dotenv import load_dotenv
from pydantic import BaseModel, ValidationError

from codes import MATERIAL_CODES, EvidenceSource, TriggerCode
from schemas import Detected

ENV_FILE = Path(__file__).parent / ".env"


def load_env_file(path: Path = ENV_FILE) -> None:
    """path의 .env를 읽어 환경변수로 넣음. 파일이 없으면 아무것도 안 함. 이미 있는 환경변수는 덮어쓰지 않음.

    메모장 등이 붙이는 BOM이 있어도 읽도록 utf-8-sig로 읽음.
    """
    load_dotenv(path, override=False, encoding="utf-8-sig")


load_env_file()

LLM_API_KEY_ENV = "LLM_API_KEY"
LLM_MODEL_ENV = "LLM_MODEL"

# 호출 한 번의 제한 시간(초)과 재시도 횟수. 시간이 지나면 ANALYSIS_FAILED(502)로 끝냄
LLM_TIMEOUT_SECONDS = 30
LLM_MAX_RETRIES = 1

# 리뷰가 많으면 한 번에 보내지 않고 REVIEW_CHUNK_SIZE개씩 나눠 동시에 보냄 (100개를 한 번에 보내면 30초를 넘김).
# 한 번에 동시에 보내는 호출은 MAX_PARALLEL_CALLS개까지
REVIEW_CHUNK_SIZE = 25
MAX_PARALLEL_CALLS = 6

PROMPT_PATH = Path(__file__).parent / "prompts" / "review_analysis.md"
_PROMPT_RE = re.compile(r"<!-- PROMPT START -->\s*(.*?)\s*<!-- PROMPT END -->", re.S)

_TRIGGER_CODES = {c.value for c in TriggerCode}


class ReviewAnalysisError(Exception):
    """LLM 호출 실패 또는 출력이 JSON/스키마 검증을 통과하지 못함 → ANALYSIS_FAILED."""


class _LLMDetection(BaseModel):
    # code는 str로 받고, TriggerCode가 아닌 항목은 전체 실패 대신 개별로 버림
    code: str
    evidence: str


class _LLMOutput(BaseModel):
    detected: List[_LLMDetection]


def _env(name: str) -> str:
    return os.environ.get(name, "").strip()


def llm_enabled() -> bool:
    """키와 모델 이름이 모두 있어야 LLM을 씀."""
    return bool(_env(LLM_API_KEY_ENV) and _env(LLM_MODEL_ENV))


def load_system_prompt() -> str:
    match = _PROMPT_RE.search(PROMPT_PATH.read_text(encoding="utf-8"))
    if not match:
        raise RuntimeError(f"{PROMPT_PATH.name}에서 PROMPT START/END 구간을 찾지 못함")
    return match.group(1)


def _extract_json(text: str) -> str:
    """코드 블록(```json ... ```)으로 감싸 온 경우 벗겨 냄."""
    text = text.strip()
    fenced = re.match(r"^```(?:json)?\s*(.*?)\s*```$", text, re.S)
    return fenced.group(1) if fenced else text


def parse_llm_output(raw_text: str, reviews: List[str]) -> List[Detected]:
    """LLM 출력 텍스트 → 검증된 Detected 목록.

    - JSON 파싱·스키마 검증 실패: ReviewAnalysisError
    - TriggerCode가 아닌 code: 해당 항목만 버림
    - evidence가 리뷰 원문에 그대로 들어 있지 않음: 해당 항목만 버림
    """
    try:
        output = _LLMOutput.model_validate(json.loads(_extract_json(raw_text)))
    except (json.JSONDecodeError, ValidationError) as e:
        raise ReviewAnalysisError(f"LLM 출력 검증 실패: {type(e).__name__}") from e

    result: List[Detected] = []
    seen = set()
    for item in output.detected:
        evidence = item.evidence.strip()
        if item.code not in _TRIGGER_CODES:
            continue
        if not evidence or not any(evidence in review for review in reviews):
            continue
        key = (item.code, evidence)
        if key in seen:
            continue
        seen.add(key)
        result.append(
            Detected(code=TriggerCode(item.code), source=EvidenceSource.REVIEW, evidence=evidence)
        )
    return result


async def _call_llm(
    system_prompt: str,
    user_content: str,
    timeout: float = LLM_TIMEOUT_SECONDS,
    max_retries: int = LLM_MAX_RETRIES,
) -> str:
    """LLM을 한 번 불러 JSON 문자열을 받음. 제한 시간·재시도는 리뷰 분석 기준이 기본이고,
    후기 직접 입력 분류(discomfort_classifier)는 더 짧게 넘김 (api.md 2-4)."""
    import openai  # 키가 있을 때만 필요

    client = openai.AsyncOpenAI(api_key=_env(LLM_API_KEY_ENV), timeout=timeout, max_retries=max_retries)
    try:
        response = await client.chat.completions.create(
            model=_env(LLM_MODEL_ENV),
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_content},
            ],
            response_format={"type": "json_object"},
        )
    except openai.APIError as e:
        # 메시지에 요청 정보가 섞일 수 있어 예외 종류만 남김
        raise ReviewAnalysisError(f"LLM 호출 실패: {type(e).__name__}") from None

    if not response.choices:
        raise ReviewAnalysisError("LLM 응답이 비어 있음")
    choice = response.choices[0]
    if choice.message.refusal:
        raise ReviewAnalysisError("LLM이 요청을 거절함")
    if choice.finish_reason == "length":
        raise ReviewAnalysisError("LLM 출력이 길이 제한에서 잘림")
    return choice.message.content or ""


def keep_materials_in_product(detected: List[Detected], product_materials: Set[TriggerCode]) -> List[Detected]:
    """리뷰 근거 중 소재 코드는 상품 정보에 그 소재가 있을 때만 남김 (docs/codes.md 1장 탐지 규칙).

    예: 기모 제품이 아닌데 "털이 많이 빠지네요"가 BRUSHED로 잡히거나, 아크릴이 없는 옷의 "까끌해요"가
    ACRYLIC으로 잡히는 것을 막음. 같은 문장의 감각 코드(ROUGH_TEXTURE 등)는 그대로 둠.
    프롬프트에도 같은 규칙이 있지만 LLM이 어길 수 있어 코드에서 한 번 더 거름.
    """
    return [d for d in detected if d.code not in MATERIAL_CODES or d.code in product_materials]


def split_reviews(reviews: List[str], size: int = REVIEW_CHUNK_SIZE) -> List[List[str]]:
    """리뷰를 size개씩 순서대로 나눔."""
    return [reviews[i : i + size] for i in range(0, len(reviews), size)]


async def _analyze_chunk(
    system_prompt: str, product_text: str, chunk: List[str], limiter: asyncio.Semaphore
) -> List[Detected]:
    user_content = json.dumps({"productText": product_text, "reviews": chunk}, ensure_ascii=False)
    async with limiter:
        raw_text = await _call_llm(system_prompt, user_content)
    return parse_llm_output(raw_text, chunk)


async def analyze_reviews(reviews: List[str], product_text: str = "") -> List[Detected]:
    """리뷰 목록을 분석해 source=REVIEW인 Detected 목록을 돌려줌. LLM_API_KEY, LLM_MODEL이 있어야 함.

    리뷰가 REVIEW_CHUNK_SIZE개를 넘으면 나눠서 동시에 분석하고 결과를 이어 붙임 (순서는 리뷰 순서).
    한 조각이라도 실패하면 나머지를 멈추고 전체가 실패함(ReviewAnalysisError).
    """
    reviews = [r for r in reviews if r and r.strip()]
    if not reviews:
        return []
    if not llm_enabled():
        raise ReviewAnalysisError(f"{LLM_API_KEY_ENV} 또는 {LLM_MODEL_ENV} 환경변수가 없음")

    system_prompt = load_system_prompt()
    limiter = asyncio.Semaphore(MAX_PARALLEL_CALLS)
    tasks = [
        asyncio.create_task(_analyze_chunk(system_prompt, product_text, chunk, limiter))
        for chunk in split_reviews(reviews)
    ]
    try:
        chunk_results = await asyncio.gather(*tasks)
    except BaseException:
        for task in tasks:
            task.cancel()
        await asyncio.gather(*tasks, return_exceptions=True)
        raise

    result: List[Detected] = []
    seen = set()
    for detected in chunk_results:
        for item in detected:
            key = (item.code, item.evidence)
            if key not in seen:
                seen.add(key)
                result.append(item)
    return result
