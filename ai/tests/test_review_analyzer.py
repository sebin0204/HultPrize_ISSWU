"""리뷰 분석(review_analyzer)의 LLM 출력 검증과 호출 설정을 확인함. 실제 LLM은 부르지 않음.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import asyncio
import json
import os
import re
import sys
import tempfile
import unittest
from pathlib import Path
from unittest import mock

import review_analyzer
from codes import EvidenceSource, TriggerCode
from schemas import Detected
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

    def test_pilling_is_not_a_keyword_of_any_code(self):
        """보풀은 촉감이 아니라서 허용 코드 표의 예시에 없어야 함 (규칙 문장에는 '매핑하지 않음'으로만 나옴)."""
        prompt = review_analyzer.load_system_prompt()
        rows = [line for line in prompt.splitlines() if re.match(r"^\|\s*[A-Z_]+\s*\|", line)]
        self.assertFalse([row for row in rows if "보풀" in row])
        self.assertIn("보풀이 생기거나 덜 생긴다는 표현", prompt)

    def test_prompt_excludes_negated_expressions(self):
        prompt = review_analyzer.load_system_prompt()
        self.assertIn("너무 두껍지도 않지만", prompt)
        self.assertIn("거의 생기지 않는 편", prompt)

    def test_prompt_has_demo_retest_rules(self):
        """docs #50 재시험에서 나온 4가지 규칙이 프롬프트에 있는지 확인함 (실제 탐지는 eval/try_demo.py로 확인)."""
        prompt = review_analyzer.load_system_prompt()
        self.assertIn("`productText`에 그 소재가 있을 때만", prompt)
        self.assertIn("작년에 옷이 두껍다고 해서 포기했는데", prompt)
        self.assertIn("9온스 고중량 코튼 특유의 묵직하면서도", prompt)
        self.assertIn("사아알짝 까끌한데 신경 쓰일 정도는 아니에요", prompt)

    def test_prompt_limits_thick_and_warm(self):
        """두께는 두껍다는 말, 열감은 덥거나 땀 차는 불편이 있을 때만 (실제 탐지는 eval/data/regression.json으로 확인)."""
        prompt = review_analyzer.load_system_prompt()
        for phrase in ("적당한 두께감", "두께감이 딱 좋습니다", "따뜻하고 색감이 좋아요", "정말 따뜻할 거 같아요", "도톰해요"):
            self.assertIn(phrase, prompt)

    def test_regression_dataset_is_valid(self):
        """회귀 정답셋이 run_eval.py 형식과 codes.md 코드만 쓰는지 확인함 (LLM은 부르지 않음)."""
        sys.path.insert(0, str(Path(review_analyzer.__file__).parent / "eval"))
        import run_eval

        path = Path(review_analyzer.__file__).parent / "eval" / "data" / "regression.json"
        dataset = run_eval.EvalDataset.model_validate(json.loads(path.read_text(encoding="utf-8")))
        self.assertTrue(dataset.items)
        self.assertFalse(any(item.synthetic for item in dataset.items))
        self.assertEqual(len({item.id for item in dataset.items}), len(dataset.items))

    def test_prompt_maps_possibility_warnings(self):
        prompt = review_analyzer.load_system_prompt()
        self.assertIn("조금 따가울 수도 있어요", prompt)
        self.assertIn("걱정했는데 괜찮아요", prompt)  # 이쪽은 계속 제외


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

    async def test_reviews_are_split_into_chunks_and_results_are_merged_in_order(self):
        reviews = [f"리뷰 {i}번 목이 까슬해요" for i in range(60)]  # 25 + 25 + 10

        def answer_for_first_review(*_args, **kwargs):
            sent = json.loads(kwargs["messages"][1]["content"])
            self.assertLessEqual(len(sent["reviews"]), review_analyzer.REVIEW_CHUNK_SIZE)
            self.assertEqual(sent["productText"], "울 40%")
            first = sent["reviews"][0]
            return chat_response(json.dumps({"detected": [{"code": "WOOL", "evidence": first}]}, ensure_ascii=False))

        module, create = fake_openai(chat_response())
        create.side_effect = answer_for_first_review
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            result = await review_analyzer.analyze_reviews(reviews, "울 40%")
        self.assertEqual(create.await_count, 3)
        self.assertEqual([d.evidence for d in result], [reviews[0], reviews[25], reviews[50]])

    async def test_one_failed_chunk_fails_everything_and_stops_the_rest(self):
        reviews = [f"리뷰 {i}번" for i in range(60)]
        module, create = fake_openai(chat_response())
        calls = []

        async def flaky(*_args, **kwargs):
            sent = json.loads(kwargs["messages"][1]["content"])
            calls.append(sent["reviews"][0])
            if sent["reviews"][0] == reviews[25]:
                raise module.APIError("boom")
            await asyncio.sleep(10)  # 다른 조각은 오래 걸림 → 실패하면 취소돼야 함
            return chat_response('{"detected": []}')

        create.side_effect = flaky
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            started = asyncio.get_running_loop().time()
            with self.assertRaises(ReviewAnalysisError):
                await review_analyzer.analyze_reviews(reviews)
            self.assertLess(asyncio.get_running_loop().time() - started, 5)
        self.assertEqual(len(calls), 3)

    async def test_chunks_run_at_the_same_time(self):
        reviews = [f"리뷰 {i}번" for i in range(100)]  # 4조각
        module, create = fake_openai(chat_response())

        async def slow(*_args, **_kwargs):
            await asyncio.sleep(0.3)
            return chat_response('{"detected": []}')

        create.side_effect = slow
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            started = asyncio.get_running_loop().time()
            await review_analyzer.analyze_reviews(reviews)
            elapsed = asyncio.get_running_loop().time() - started
        self.assertEqual(create.await_count, 4)
        self.assertLess(elapsed, 0.9)  # 차례로 하면 1.2초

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


class KeepMaterialsInProductTests(unittest.TestCase):
    def test_material_codes_not_in_product_are_dropped_and_others_kept(self):
        sentence = "까끌해요"
        found = [
            Detected(code=c, source=EvidenceSource.REVIEW, evidence=sentence)
            for c in (TriggerCode.ACRYLIC, TriggerCode.WOOL, TriggerCode.ROUGH_TEXTURE, TriggerCode.NECK_TAG)
        ]
        kept = review_analyzer.keep_materials_in_product(found, {TriggerCode.WOOL})
        self.assertEqual([d.code for d in kept], [TriggerCode.WOOL, TriggerCode.ROUGH_TEXTURE, TriggerCode.NECK_TAG])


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
