"""캡처 이미지 분석 (F-05).

이미지(상품 상세, 리뷰 화면 캡처)에서 **보이는 글자를 그대로 옮겨 적기만** 함.
코드 매핑과 점수는 글자로 바꾼 뒤 기존 분석(product_analyzer, review_analyzer, axis_scorer)이 함.
- 프롬프트: prompts/capture_analysis.md
- LLM: OpenAI 비전 입력. 키는 LLM_API_KEY, 모델 이름은 LLM_MODEL (리뷰 분석과 같음)
- 이미지 형식·개수·크기가 잘못되면 InvalidImageError(INVALID_INPUT), LLM 실패는 CaptureAnalysisError(ANALYSIS_FAILED)
"""

import base64
import binascii
import json
import os
import re
from dataclasses import dataclass, field
from pathlib import Path
from typing import List, Optional, Tuple

from pydantic import BaseModel, ValidationError

from review_analyzer import LLM_API_KEY_ENV, LLM_MODEL_ENV, llm_enabled

PROMPT_PATH = Path(__file__).parent / "prompts" / "capture_analysis.md"
_PROMPT_RE = re.compile(r"<!-- PROMPT START -->\s*(.*?)\s*<!-- PROMPT END -->", re.S)
_DATA_URL_RE = re.compile(r"^data:image/[A-Za-z0-9.+-]+;base64,", re.I)

# 글이 많은 캡처 여러 장은 30초를 넘길 수 있어 리뷰 분석보다 길게 기다리고, 대신 재시도하지 않음.
# 비전 60초 + 리뷰 분석 최대 60초(30초 x 2회) = 약 2분으로, 백엔드 제한 150초 안에 끝남
VISION_TIMEOUT_SECONDS = 60
VISION_MAX_RETRIES = 0

MAX_IMAGES = 5
MAX_IMAGE_BYTES = 8 * 1024 * 1024
MAX_PRODUCT_TEXT_CHARS = 20000
MAX_REVIEWS = 50


class InvalidImageError(Exception):
    """이미지가 base64가 아니거나, 지원하지 않는 형식이거나, 너무 크거나 많음 → INVALID_INPUT."""


class CaptureAnalysisError(Exception):
    """LLM 호출 실패 또는 출력이 JSON/스키마 검증을 통과하지 못함 → ANALYSIS_FAILED."""


@dataclass
class CaptureText:
    """이미지에서 옮겨 적은 글자. product_text는 상품 정보, reviews는 후기 한 건씩."""

    product_text: str = ""
    reviews: List[str] = field(default_factory=list)
    # 옷 상품 정보나 옷 후기 화면인지. 식당 메뉴처럼 옷과 상관없는 이미지면 False (모델이 답하지 않으면 True로 봄)
    is_clothing: bool = True


class _VisionOutput(BaseModel):
    isClothing: Optional[bool] = None
    productText: Optional[str] = None
    reviews: Optional[List[str]] = None


def _env(name: str) -> str:
    return os.environ.get(name, "").strip()


def load_system_prompt() -> str:
    match = _PROMPT_RE.search(PROMPT_PATH.read_text(encoding="utf-8"))
    if not match:
        raise RuntimeError(f"{PROMPT_PATH.name}에서 PROMPT START/END 구간을 찾지 못함")
    return match.group(1)


def _sniff_mime(data: bytes) -> Optional[str]:
    if data.startswith(b"\x89PNG\r\n\x1a\n"):
        return "image/png"
    if data.startswith(b"\xff\xd8\xff"):
        return "image/jpeg"
    if data[:4] == b"RIFF" and data[8:12] == b"WEBP":
        return "image/webp"
    return None


def decode_images(images: List[str]) -> List[Tuple[str, str]]:
    """base64 이미지 목록 → (mime, base64) 목록. 빈 문자열은 무시함. 잘못된 것이 하나라도 있으면 InvalidImageError."""
    cleaned = [_DATA_URL_RE.sub("", image.strip()) for image in images if image and image.strip()]
    if len(cleaned) > MAX_IMAGES:
        raise InvalidImageError(f"이미지는 최대 {MAX_IMAGES}장까지 받음")

    result = []
    for encoded in cleaned:
        try:
            raw = base64.b64decode(encoded, validate=True)
        except (binascii.Error, ValueError) as e:
            raise InvalidImageError("base64 형식이 아님") from e
        if not raw or len(raw) > MAX_IMAGE_BYTES:
            raise InvalidImageError("이미지 크기가 올바르지 않음")
        mime = _sniff_mime(raw)
        if mime is None:
            raise InvalidImageError("PNG, JPEG, WEBP만 지원함")
        result.append((mime, encoded))
    return result


def _extract_json(text: str) -> str:
    """코드 블록(```json ... ```)으로 감싸 온 경우 벗겨 냄."""
    text = text.strip()
    fenced = re.match(r"^```(?:json)?\s*(.*?)\s*```$", text, re.S)
    return fenced.group(1) if fenced else text


def parse_vision_output(raw_text: str) -> CaptureText:
    """LLM 출력 텍스트 → CaptureText. JSON/스키마 검증 실패 시 CaptureAnalysisError."""
    try:
        output = _VisionOutput.model_validate(json.loads(_extract_json(raw_text)))
    except (json.JSONDecodeError, ValidationError) as e:
        raise CaptureAnalysisError(f"LLM 출력 검증 실패: {type(e).__name__}") from e

    reviews = []
    seen = set()
    for review in output.reviews or []:
        review = review.strip()
        if review and review not in seen:
            seen.add(review)
            reviews.append(review)
    return CaptureText(
        product_text=(output.productText or "").strip()[:MAX_PRODUCT_TEXT_CHARS],
        reviews=reviews[:MAX_REVIEWS],
        is_clothing=output.isClothing is not False,
    )


async def _call_vision(system_prompt: str, images: List[Tuple[str, str]]) -> str:
    import openai  # 키가 있을 때만 필요

    content = [{"type": "text", "text": "아래 이미지의 글자를 규칙대로 옮겨 적어 JSON으로 답하세요."}]
    for mime, encoded in images:
        content.append({"type": "image_url", "image_url": {"url": f"data:{mime};base64,{encoded}"}})

    client = openai.AsyncOpenAI(
        api_key=_env(LLM_API_KEY_ENV), timeout=VISION_TIMEOUT_SECONDS, max_retries=VISION_MAX_RETRIES
    )
    try:
        response = await client.chat.completions.create(
            model=_env(LLM_MODEL_ENV),
            messages=[
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": content},
            ],
            response_format={"type": "json_object"},
        )
    except openai.APIError as e:
        # 메시지에 요청 정보(이미지)가 섞일 수 있어 예외 종류만 남김
        raise CaptureAnalysisError(f"LLM 호출 실패: {type(e).__name__}") from None

    if not response.choices:
        raise CaptureAnalysisError("LLM 응답이 비어 있음")
    choice = response.choices[0]
    if choice.message.refusal:
        raise CaptureAnalysisError("LLM이 요청을 거절함")
    if choice.finish_reason == "length":
        raise CaptureAnalysisError("LLM 출력이 길이 제한에서 잘림")
    return choice.message.content or ""


async def transcribe_images(images: List[str]) -> CaptureText:
    """이미지 속 글자를 옮겨 적음. 이미지가 없으면 LLM을 부르지 않고 빈 결과를 돌려줌."""
    decoded = decode_images(images)
    if not decoded:
        return CaptureText()
    if not llm_enabled():
        raise CaptureAnalysisError(f"{LLM_API_KEY_ENV} 또는 {LLM_MODEL_ENV} 환경변수가 없음")
    raw_text = await _call_vision(load_system_prompt(), decoded)
    return parse_vision_output(raw_text)
