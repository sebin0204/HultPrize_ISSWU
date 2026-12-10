"""리뷰 분석(review_analyzer)의 LLM 출력 검증과 호출 설정을 확인함. 실제 LLM은 부르지 않음.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import os
import re
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import review_analyzer
from codes import EvidenceSource, TriggerCode
from review_analyzer import ReviewAnalysisError
from tests.fakes import chat_response, fake_openai

REVIEWS = ["입으면 목이 까슬해요", "배송이 빨라요"]


def _env(**values):
    base = {k: v for k, v in os.environ.items() if k not in (review_analyzer.LLM_API_KEY_ENV, review_analyzer.LLM_MODEL_ENV)}
    base.update(values)
    return mock.patch.dict(os.environ, base, clear=True)


class PromptTests(unittest.TestCase):
    """리뷰 분석 프롬프트가 허용 코드 표에 TriggerCode를 빠짐없이 싣고 있는지 확인함."""

    def test_prompt_lists_every_trigger_code(self):
        prompt = review_analyzer.load_system_prompt()
        listed = re.findall(r"^\|\s*([A-Z_]+)\s*\|", prompt, re.M)
        self.assertEqual(listed, [c.value for c in TriggerCode])

    def test_prompt_has_opposite_meaning_rule_for_static(self):
        prompt = review_analyzer.load_system_prompt()
        self.assertIn("정전기 방지", prompt)


class ParseLlmOutputTests(unittest.TestCase):
    def test_valid_item_becomes_review_detection(self):
        result = review_analyzer.parse_llm_output(
            '{"detected": [{"code": "WOOL", "evidence": "목이 까슬해요"}]}', REVIEWS
        )
        self.assertEqual(len(result), 1)
        self.assertEqual(
            (result[0].code, result[0].source, result[0].evidence),
            (TriggerCode.WOOL, EvidenceSource.REVIEW, "목이 까슬해요"),
        )

    def test_unknown_code_is_dropped(self):
        raw = '{"detected": [{"code": "COTTON", "evidence": "목이 까슬해요"}]}'
        self.assertEqual(review_analyzer.parse_llm_output(raw, REVIEWS), [])

    def test_evidence_not_in_reviews_is_dropped(self):
        raw = '{"detected": [{"code": "WOOL", "evidence": "목이 따가워요"}, {"code": "WOOL", "evidence": ""}]}'
        self.assertEqual(review_analyzer.parse_llm_output(raw, REVIEWS), [])

    def test_duplicates_are_removed(self):
        item = '{"code": "WOOL", "evidence": "목이 까슬해요"}'
        result = review_analyzer.parse_llm_output('{"detected": [%s, %s]}' % (item, item), REVIEWS)
        self.assertEqual(len(result), 1)

    def test_same_sentence_with_two_codes_keeps_both(self):
        raw = '{"detected": [{"code": "WOOL", "evidence": "까슬해요"}, {"code": "ACRYLIC", "evidence": "까슬해요"}]}'
        codes = [d.code for d in review_analyzer.parse_llm_output(raw, REVIEWS)]
        self.assertEqual(codes, [TriggerCode.WOOL, TriggerCode.ACRYLIC])

    def test_one_sentence_can_be_evidence_for_material_structure_and_sensation(self):
        reviews = ["울이라 그런지 목 뒤 태그가 따가워요"]
        raw = (
            '{"detected": ['
            '{"code": "WOOL", "evidence": "목 뒤 태그가 따가워요"},'
            '{"code": "NECK_TAG", "evidence": "목 뒤 태그가 따가워요"},'
            '{"code": "PRICKLY_TEXTURE", "evidence": "목 뒤 태그가 따가워요"}]}'
        )
        result = review_analyzer.parse_llm_output(raw, reviews)
        self.assertEqual(
            [d.code for d in result],
            [TriggerCode.WOOL, TriggerCode.NECK_TAG, TriggerCode.PRICKLY_TEXTURE],
        )
        self.assertEqual({d.evidence for d in result}, {"목 뒤 태그가 따가워요"})

    def test_new_codes_are_accepted(self):
        new_codes = [
            "NECK_TIGHT", "PATCH_TRIM", "THICK_FABRIC", "ROUGH_TEXTURE", "PRICKLY_TEXTURE",
            "CHAFING", "STATIC", "STIFF", "WARM_FABRIC",
        ]
        reviews = ["겨드랑이가 쓸려요"]
        for code in new_codes:
            with self.subTest(code=code):
                raw = '{"detected": [{"code": "%s", "evidence": "쓸려요"}]}' % code
                self.assertEqual([d.code.value for d in review_analyzer.parse_llm_output(raw, reviews)], [code])

    def test_code_fence_is_removed(self):
        raw = '```json\n{"detected": []}\n```'
        self.assertEqual(review_analyzer.parse_llm_output(raw, REVIEWS), [])

    def test_broken_output_raises(self):
        for raw in ("그냥 글", "[]", '{"detected": "x"}', '{"detected": [{"code": "WOOL"}]}'):
            with self.subTest(raw=raw):
                with self.assertRaises(ReviewAnalysisError):
                    review_analyzer.parse_llm_output(raw, REVIEWS)


class AnalyzeReviewsTests(unittest.IsolatedAsyncioTestCase):
    async def test_no_reviews_does_not_call_llm(self):
        module, create = fake_openai(chat_response())
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            self.assertEqual(await review_analyzer.analyze_reviews(["", "  "]), [])
        create.assert_not_called()

    async def test_without_llm_env_raises(self):
        with _env():
            with self.assertRaises(ReviewAnalysisError):
                await review_analyzer.analyze_reviews(REVIEWS)

    async def test_client_has_timeout_and_request_has_json_mode(self):
        module, create = fake_openai(chat_response('{"detected": [{"code": "WOOL", "evidence": "목이 까슬해요"}]}'))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            result = await review_analyzer.analyze_reviews(REVIEWS, "울 40%")
        self.assertEqual(len(result), 1)
        client_kwargs = module.AsyncOpenAI.call_args.kwargs
        self.assertEqual(client_kwargs["timeout"], review_analyzer.LLM_TIMEOUT_SECONDS)
        self.assertEqual(client_kwargs["max_retries"], review_analyzer.LLM_MAX_RETRIES)
        self.assertEqual(create.call_args.kwargs["response_format"], {"type": "json_object"})
        self.assertEqual(create.call_args.kwargs["model"], "m")

    async def test_failures_become_review_analysis_error(self):
        cases = {
            "api_error": dict(error=lambda api_error: api_error("boom")),
            "refusal": dict(response=chat_response(refusal="거절")),
            "cut_off": dict(response=chat_response(finish_reason="length")),
        }
        for name, kwargs in cases.items():
            with self.subTest(case=name):
                module, _ = fake_openai(**kwargs)
                with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
                    with self.assertRaises(ReviewAnalysisError):
                        await review_analyzer.analyze_reviews(REVIEWS)


class LoadEnvFileTests(unittest.TestCase):
    def _write(self, directory, content: bytes) -> Path:
        path = Path(directory) / ".env"
        path.write_bytes(content)
        return path

    def test_values_are_loaded_into_environment(self):
        with tempfile.TemporaryDirectory() as directory, mock.patch.dict(os.environ, {}, clear=True):
            path = self._write(directory, b"LLM_API_KEY=abc\nLLM_MODEL=model-x\n")
            review_analyzer.load_env_file(path)
            self.assertEqual((os.environ["LLM_API_KEY"], os.environ["LLM_MODEL"]), ("abc", "model-x"))

    def test_existing_environment_wins(self):
        with tempfile.TemporaryDirectory() as directory, mock.patch.dict(os.environ, {"LLM_MODEL": "from-env"}, clear=True):
            path = self._write(directory, b"LLM_MODEL=from-file\n")
            review_analyzer.load_env_file(path)
            self.assertEqual(os.environ["LLM_MODEL"], "from-env")

    def test_bom_from_notepad_is_handled(self):
        with tempfile.TemporaryDirectory() as directory, mock.patch.dict(os.environ, {}, clear=True):
            path = self._write(directory, "\ufeffLLM_API_KEY=abc\r\nLLM_MODEL=m\r\n".encode("utf-8"))
            review_analyzer.load_env_file(path)
            self.assertEqual((os.environ.get("LLM_API_KEY"), os.environ.get("LLM_MODEL")), ("abc", "m"))

    def test_missing_file_does_nothing(self):
        with tempfile.TemporaryDirectory() as directory, mock.patch.dict(os.environ, {}, clear=True):
            review_analyzer.load_env_file(Path(directory) / ".env")
            self.assertEqual(dict(os.environ), {})


if __name__ == "__main__":
    unittest.main()
