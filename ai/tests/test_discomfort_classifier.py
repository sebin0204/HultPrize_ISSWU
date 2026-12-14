"""착용 후기 직접 입력 분류(/classify-discomfort, docs/api.md 2-4)를 확인함. 실제 LLM은 부르지 않음.

실제 LLM 정확도는 eval/run_discomfort_eval.py로 확인함 (예시 문장: eval/data/discomfort_examples.json)
실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import json
import os
import re
import sys
import unittest
from pathlib import Path
from unittest import mock
from unittest.mock import AsyncMock

from fastapi.testclient import TestClient

import discomfort_classifier
import main
import review_analyzer
from codes import DISCOMFORT_CODES, MATERIAL_CODES, TriggerCode
from tests.fakes import chat_response, fake_openai

client = TestClient(main.app)
CODES_MD = Path(__file__).resolve().parents[2] / "docs" / "codes.md"
EXAMPLES = Path(__file__).resolve().parents[1] / "eval" / "data" / "discomfort_examples.json"


def _env(**values):
    base = {k: v for k, v in os.environ.items() if k not in (review_analyzer.LLM_API_KEY_ENV, review_analyzer.LLM_MODEL_ENV)}
    base.update(values)
    return mock.patch.dict(os.environ, base, clear=True)


def _docs_discomfort_codes():
    """codes.md 4-2 표(화면 묶음 | 코드들)의 코드를 표 순서대로 모음."""
    codes, inside = [], False
    for line in CODES_MD.read_text(encoding="utf-8").splitlines():
        if line.startswith("### "):
            inside = line.startswith("### 4-2")
            continue
        if inside and line.startswith("|"):
            codes += re.findall(r"`([A-Z_]+)`", line)
    return codes


class DiscomfortCodesTests(unittest.TestCase):
    def test_codes_match_docs_4_2(self):
        self.assertEqual([c.value for c in DISCOMFORT_CODES], _docs_discomfort_codes())

    def test_no_material_codes(self):
        self.assertFalse(set(DISCOMFORT_CODES) & MATERIAL_CODES)

    def test_examples_use_allowed_labels(self):
        items = json.loads(EXAMPLES.read_text(encoding="utf-8"))["items"]
        self.assertGreaterEqual(len(items), 10)
        allowed = {c.value for c in DISCOMFORT_CODES} | {None}
        for item in items:
            self.assertIn(item["label"], allowed, item["id"])
            self.assertTrue(discomfort_classifier.is_valid_text(item["text"]), item["id"])


class ParseOutputTests(unittest.TestCase):
    def test_allowed_code(self):
        self.assertEqual(discomfort_classifier.parse_llm_output('{"code": "ROUGH_TEXTURE"}'), TriggerCode.ROUGH_TEXTURE)

    def test_null_and_missing_code(self):
        self.assertIsNone(discomfort_classifier.parse_llm_output('{"code": null}'))
        self.assertIsNone(discomfort_classifier.parse_llm_output("{}"))

    def test_code_block_is_unwrapped(self):
        self.assertEqual(discomfort_classifier.parse_llm_output('```json\n{"code": "NECK_TAG"}\n```'), TriggerCode.NECK_TAG)

    def test_material_or_unknown_code_becomes_null(self):
        # 소재 코드는 주지 않음 (api.md 2-4), 없는 코드도 실패 대신 null
        for raw in ('{"code": "WOOL"}', '{"code": "SHRINK"}', '{"code": ""}'):
            self.assertIsNone(discomfort_classifier.parse_llm_output(raw), raw)

    def test_broken_output_is_error(self):
        for raw in ("not json", '{"code": 3}', "[]"):
            with self.assertRaises(discomfort_classifier.DiscomfortClassificationError, msg=raw):
                discomfort_classifier.parse_llm_output(raw)


class ClassifyLLMCallTests(unittest.IsolatedAsyncioTestCase):
    async def test_uses_8_second_timeout_without_retry_and_json_mode(self):
        module, create = fake_openai(chat_response('{"code": "THICK_SEAM"}'))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            code = await discomfort_classifier.classify("  소매 끝 실밥이 계속 닿아요  ")
        self.assertEqual(code, TriggerCode.THICK_SEAM)
        client_kwargs = module.AsyncOpenAI.call_args.kwargs
        self.assertEqual(client_kwargs["timeout"], 8)
        self.assertEqual(client_kwargs["max_retries"], 0)
        request = create.call_args.kwargs
        self.assertEqual(request["response_format"], {"type": "json_object"})
        # 앞뒤 공백을 자른 문장만 보내고, 시스템 프롬프트는 분류용 프롬프트
        self.assertEqual(json.loads(request["messages"][1]["content"]), {"text": "소매 끝 실밥이 계속 닿아요"})
        self.assertEqual(request["messages"][0]["content"], discomfort_classifier.load_system_prompt())

    async def test_api_error_becomes_classification_error_without_text(self):
        module, _ = fake_openai(error=lambda cls: cls("요청 실패"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            with self.assertRaises(discomfort_classifier.DiscomfortClassificationError) as ctx:
                await discomfort_classifier.classify("개인적인 이야기가 담긴 문장")
        # 입력 문장은 개인적인 내용일 수 있어 예외 메시지에 넣지 않음
        self.assertNotIn("개인적인", str(ctx.exception))

    async def test_refusal_is_error(self):
        module, _ = fake_openai(chat_response(refusal="no"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            with self.assertRaises(discomfort_classifier.DiscomfortClassificationError):
                await discomfort_classifier.classify("까칠해졌어요")


class ClassifyEndpointTests(unittest.TestCase):
    def test_without_llm_env_returns_null(self):
        with _env():
            res = client.post("/classify-discomfort", json={"text": "까칠해졌어요"})
        self.assertEqual(res.status_code, 200)
        self.assertEqual(res.json(), {"code": None})

    def test_returns_code(self):
        classify = AsyncMock(return_value=TriggerCode.ROUGH_TEXTURE)
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(discomfort_classifier, "classify", new=classify):
            res = client.post("/classify-discomfort", json={"text": "세탁하고 나니 더 까칠해졌어요"})
        self.assertEqual(res.status_code, 200)
        self.assertEqual(res.json(), {"code": "ROUGH_TEXTURE"})

    def test_returns_null(self):
        classify = AsyncMock(return_value=None)
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(discomfort_classifier, "classify", new=classify):
            res = client.post("/classify-discomfort", json={"text": "세탁 후 줄었어요"})
        self.assertEqual(res.json(), {"code": None})

    def test_text_length_rules(self):
        # 앞뒤 공백을 자른 1~100자 (api.md 2-4). 키가 없어도 길이부터 확인함
        with _env():
            for text in ("", "   ", "가" * 101):
                res = client.post("/classify-discomfort", json={"text": text})
                self.assertEqual(res.status_code, 400, repr(text[:5]))
                self.assertEqual(res.json()["code"], "INVALID_INPUT")
            self.assertEqual(client.post("/classify-discomfort", json={"text": "  " + "가" * 100 + "  "}).status_code, 200)

    def test_missing_or_wrong_type_text_is_400(self):
        for body in ({}, {"text": None}, {"text": 3}):
            res = client.post("/classify-discomfort", json=body)
            self.assertEqual(res.status_code, 400, body)
            self.assertEqual(res.json()["code"], "INVALID_INPUT")

    def test_llm_failure_is_502(self):
        classify = AsyncMock(side_effect=discomfort_classifier.DiscomfortClassificationError("x"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(discomfort_classifier, "classify", new=classify):
            res = client.post("/classify-discomfort", json={"text": "까칠해졌어요"})
        self.assertEqual(res.status_code, 502)
        self.assertEqual(res.json()["code"], "ANALYSIS_FAILED")


if __name__ == "__main__":
    unittest.main()
