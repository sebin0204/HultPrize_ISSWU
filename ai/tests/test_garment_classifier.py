"""옷 종류 분류(/classify-garment, docs/api.md 2-5)를 확인함. 실제 LLM은 부르지 않음.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import asyncio
import os
import re
import sys
import unittest
from pathlib import Path
from unittest import mock
from unittest.mock import AsyncMock

from fastapi.testclient import TestClient

import garment_classifier
import main
import review_analyzer
from codes import GarmentType
from tests.fakes import chat_response, fake_openai

client = TestClient(main.app)
CODES_MD = Path(__file__).resolve().parents[2] / "docs" / "codes.md"

# (상품 이름, 기대 결과). 위 5개는 로컬 DB에 있는 실제 29CM 상품 이름
KEYWORD_EXAMPLES = [
    ("[27차]twist turtleneck knitwear_dry pink", GarmentType.TOP),
    ("울 블렌드 자수 터틀넥 니트", GarmentType.TOP),
    ("9oz USA Cotton Tubular Tee Grey", GarmentType.TOP),
    ("Vertical banding pants_2colors", GarmentType.BOTTOM),
    ("울 혼방 라운드 니트", GarmentType.TOP),
    # 마지막 낱말이 옷 종류
    ("니트 원피스", GarmentType.DRESS),
    ("셔츠 원피스", GarmentType.DRESS),
    ("데님 셔츠", GarmentType.TOP),
    ("하프 집업 맨투맨", GarmentType.TOP),
    ("니트 비니", GarmentType.HAT_GLOVE_SCARF),
    ("비니 패턴 니트", GarmentType.TOP),
    # 같은 자리에서 끝나면 긴 키워드 ("후드 집업"은 아우터 "집업"보다 긴 상의 키워드)
    ("라운드 반팔 티셔츠", GarmentType.TOP),
    ("오버핏 후드티", GarmentType.TOP),
    ("후드 집업", GarmentType.TOP),
    ("스웨트셔츠", GarmentType.TOP),
    # 종류별
    ("크롭 반팔티", GarmentType.TOP),
    ("[2PACK] 베이직 나시", GarmentType.TOP),
    ("캐시미어 블렌드 터틀넥", GarmentType.TOP),
    ("케이블 가디건", GarmentType.TOP),
    ("코튼 블라우스", GarmentType.TOP),
    ("와이드 데님 팬츠", GarmentType.BOTTOM),
    ("밴딩 슬랙스", GarmentType.BOTTOM),
    ("플리츠 스커트", GarmentType.BOTTOM),
    ("부츠컷 데님 팬츠", GarmentType.BOTTOM),
    ("울 블렌드 코트", GarmentType.OUTER),
    ("경량 패딩 조끼", GarmentType.OUTER),
    ("폴라 플리스 집업", GarmentType.OUTER),
    ("[3PACK] 울 양말", GarmentType.SOCKS),
    ("Cotton Crew Socks", GarmentType.SOCKS),
    ("울 머플러", GarmentType.HAT_GLOVE_SCARF),
    ("캐시미어 목도리", GarmentType.HAT_GLOVE_SCARF),
    ("니트 장갑", GarmentType.HAT_GLOVE_SCARF),
    ("코튼 버킷햇", GarmentType.HAT_GLOVE_SCARF),
    ("Logo Ball Cap", GarmentType.HAT_GLOVE_SCARF),
    ("점프슈트", GarmentType.OTHER),
    ("레더 첼시 부츠", GarmentType.OTHER),
    ("캔버스 스니커즈", GarmentType.OTHER),
]


def _env(**values):
    base = {k: v for k, v in os.environ.items() if k not in (review_analyzer.LLM_API_KEY_ENV, review_analyzer.LLM_MODEL_ENV)}
    base.update(values)
    return mock.patch.dict(os.environ, base, clear=True)


class GarmentTypeCodesTest(unittest.TestCase):
    def test_codes_match_docs_chapter_6(self):
        text = CODES_MD.read_text(encoding="utf-8")
        chapter = text.split("## 6. 옷 종류", 1)[1].split("\n## ", 1)[0]
        docs_codes = re.findall(r"^\| `([A-Z_]+)` \|", chapter, re.M)
        self.assertEqual(docs_codes, [g.value for g in GarmentType])


class KeywordTest(unittest.TestCase):
    def test_examples(self):
        for name, expected in KEYWORD_EXAMPLES:
            with self.subTest(name=name):
                self.assertEqual(garment_classifier.classify_by_keyword(name), expected)

    def test_no_keyword_is_none(self):
        for name in ("울 혼방 옷", "BASIC 2049", "프리티 걸"):
            with self.subTest(name=name):
                self.assertIsNone(garment_classifier.classify_by_keyword(name))

    def test_not_garment_when_item_word_is_last(self):
        self.assertTrue(garment_classifier.is_not_garment("니트 파우치"))
        self.assertTrue(garment_classifier.is_not_garment("레더 숄더백"))
        self.assertTrue(garment_classifier.is_not_garment("Canvas Tote Bag"))
        self.assertFalse(garment_classifier.is_not_garment("파우치 패턴 니트"))
        self.assertFalse(garment_classifier.is_not_garment("울 블렌드 코트"))

    def test_socks_and_hats_are_no_longer_not_garment(self):
        for name in ("니트 비니", "울 머플러", "울 양말", "니트 장갑"):
            with self.subTest(name=name):
                self.assertFalse(garment_classifier.is_not_garment(name))


class ParseTest(unittest.TestCase):
    def test_allowed_values(self):
        for code in GarmentType:
            with self.subTest(code=code):
                self.assertEqual(garment_classifier.parse_llm_output(f'{{"garmentType": "{code.value}"}}'), code)

    def test_null_or_unknown_becomes_none(self):
        # 예전 9개 코드(KNIT, PANTS 등)도 7개 밖이라 None
        for raw in ('{"garmentType": null}', "{}", '{"garmentType": "HAT"}', '{"garmentType": "top"}',
                    '{"garmentType": "KNIT"}', '{"garmentType": "PANTS"}'):
            with self.subTest(raw=raw):
                self.assertIsNone(garment_classifier.parse_llm_output(raw))

    def test_broken_output_is_error(self):
        for raw in ("니트", '{"garmentType": 3}'):
            with self.subTest(raw=raw):
                with self.assertRaises(garment_classifier.GarmentClassificationError):
                    garment_classifier.parse_llm_output(raw)


class ClassifyTest(unittest.IsolatedAsyncioTestCase):
    async def test_keyword_hit_does_not_call_llm(self):
        module, create = fake_openai(chat_response('{"garmentType": "OTHER"}'))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            self.assertEqual(await garment_classifier.classify("  울 혼방 라운드 니트 ", use_llm=True), GarmentType.TOP)
        create.assert_not_called()

    async def test_not_garment_does_not_call_llm(self):
        module, create = fake_openai(chat_response('{"garmentType": "TOP"}'))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            self.assertIsNone(await garment_classifier.classify("니트 파우치", use_llm=True))
        create.assert_not_called()

    async def test_no_keyword_asks_llm_with_4_second_timeout_without_retry(self):
        module, create = fake_openai(chat_response('{"garmentType": "OUTER"}'))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            self.assertEqual(await garment_classifier.classify("울 혼방 옷", use_llm=True), GarmentType.OUTER)
        kwargs = module.AsyncOpenAI.call_args.kwargs
        self.assertEqual(kwargs["timeout"], 4)
        self.assertEqual(kwargs["max_retries"], 0)
        self.assertIn('"name": "울 혼방 옷"', create.call_args.kwargs["messages"][-1]["content"])

    async def test_api_error_becomes_classification_error(self):
        module, _ = fake_openai(error=lambda cls: cls("요청 실패"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            with self.assertRaises(garment_classifier.GarmentClassificationError):
                await garment_classifier.classify("울 혼방 옷", use_llm=True)

    async def test_slow_llm_is_cut_at_4_seconds(self):
        async def slow(*args, **kwargs):
            await asyncio.sleep(10)
            return '{"garmentType": "OUTER"}'

        with mock.patch.object(garment_classifier, "LLM_TIMEOUT_SECONDS", 0.05), mock.patch.object(
            review_analyzer, "_call_llm", new=slow
        ):
            with self.assertRaises(garment_classifier.GarmentClassificationError):
                await garment_classifier.classify("울 혼방 옷", use_llm=True)

    def test_prompt_loads(self):
        self.assertIn("garmentType", garment_classifier.load_system_prompt())

    def test_prompt_lists_exactly_the_7_codes(self):
        prompt = garment_classifier.load_system_prompt()
        table = prompt.split("## 종류", 1)[1].split("\n## ", 1)[0]
        self.assertEqual(re.findall(r"^\| ([A-Z_]+) \|", table, re.M), [g.value for g in GarmentType])


class EndpointTest(unittest.TestCase):
    def test_without_llm_env_returns_null(self):
        with _env():
            res = client.post("/classify-garment", json={"name": "울 혼방 라운드 니트"})
        self.assertEqual((res.status_code, res.json()), (200, {"garmentType": None}))

    def test_returns_keyword_result(self):
        with _env(LLM_API_KEY="k", LLM_MODEL="m"):
            res = client.post("/classify-garment", json={"name": "Vertical banding pants_2colors"})
        self.assertEqual((res.status_code, res.json()), (200, {"garmentType": "BOTTOM"}))

    def test_name_length_rules(self):
        with _env(LLM_API_KEY="k", LLM_MODEL="m"):
            for name in ("", "   ", "가" * 201):
                with self.subTest(length=len(name)):
                    res = client.post("/classify-garment", json={"name": name})
                    self.assertEqual(res.status_code, 400)
                    self.assertEqual(res.json()["code"], "INVALID_INPUT")
            ok = client.post("/classify-garment", json={"name": "  " + "니트" * 100 + "  "})
            self.assertEqual(ok.status_code, 200)

    def test_missing_name_is_400(self):
        res = client.post("/classify-garment", json={})
        self.assertEqual((res.status_code, res.json()["code"]), (400, "INVALID_INPUT"))

    def test_llm_failure_is_502(self):
        classify = AsyncMock(side_effect=garment_classifier.GarmentClassificationError("x"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(garment_classifier, "classify", new=classify):
            res = client.post("/classify-garment", json={"name": "울 혼방 옷"})
        self.assertEqual((res.status_code, res.json()["code"]), (502, "ANALYSIS_FAILED"))


if __name__ == "__main__":
    unittest.main()
