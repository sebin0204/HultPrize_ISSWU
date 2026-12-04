"""/analyze 응답에서 상품 정보 분석이 어떻게 합쳐지는지 확인함. 실제 LLM은 부르지 않음.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import os
import unittest
from unittest import mock
from unittest.mock import AsyncMock

from fastapi.testclient import TestClient

import main
import review_analyzer
from codes import EvidenceSource, TriggerCode
from schemas import Detected

client = TestClient(main.app)

REVIEW = Detected(code=TriggerCode.WOOL, source=EvidenceSource.REVIEW, evidence="입으면 목이 까슬해요")


def _env(**values):
    base = {k: v for k, v in os.environ.items() if k not in (review_analyzer.LLM_API_KEY_ENV, review_analyzer.LLM_MODEL_ENV)}
    base.update(values)
    return mock.patch.dict(os.environ, base, clear=True)


class AnalyzeEndpointTests(unittest.TestCase):
    def test_without_llm_env_returns_mock_as_is(self):
        with _env():
            body = client.post("/analyze", json={"productText": "면 100%", "reviews": ["x"]}).json()
        self.assertEqual(body["productName"], "울 혼방 라운드 니트")

    def test_product_text_is_analyzed_and_reviews_are_appended(self):
        analyze = AsyncMock(return_value=[REVIEW])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post(
                "/analyze",
                json={"productText": "알파카 니트\n소재: 아크릴 60%, 울 40%", "reviews": ["입으면 목이 까슬해요"]},
            )
        self.assertEqual(res.status_code, 200)
        body = res.json()
        self.assertEqual(body["productName"], "알파카 니트")
        self.assertEqual(body["materials"], [{"code": "ACRYLIC", "percent": 60}, {"code": "WOOL", "percent": 40}])
        self.assertEqual(
            [(d["code"], d["source"], d["evidence"]) for d in body["detected"]],
            [
                ("ACRYLIC", "PRODUCT", "아크릴 60%"),
                ("WOOL", "PRODUCT", "울 40%"),
                ("WOOL", "REVIEW", "입으면 목이 까슬해요"),
            ],
        )
        # 아크릴 60 + 울 40 → 합 100%(3점), 울 후기 1건(2점) → 3 + 1. 울·아크릴은 ROUGHNESS와 HEAT에 연결됨
        self.assertEqual(
            body["axisScores"],
            {"ROUGHNESS": 4, "PRESSURE": 0, "WEIGHT": 0, "SEAM": 0, "TAG": 0, "HEAT": 4},
        )

    def test_product_text_without_known_material_has_no_product_detection(self):
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"productText": "소재: 면 100%", "reviews": []}).json()
        self.assertEqual(body["materials"], [])
        self.assertEqual(body["detected"], [])
        self.assertEqual(set(body["axisScores"].values()), {0})

    def test_empty_product_text_keeps_mock_product_parts(self):
        analyze = AsyncMock(return_value=[REVIEW])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"productText": "", "reviews": ["입으면 목이 까슬해요"]}).json()
        self.assertEqual(body["productName"], "울 혼방 라운드 니트")
        sources = [(d["code"], d["source"]) for d in body["detected"]]
        self.assertEqual(sources, [("WOOL", "PRODUCT"), ("WOOL", "REVIEW")])
        self.assertEqual(body["axisScores"]["ROUGHNESS"], 4)  # mock 소재 울 30 + 아크릴 70 (3점) + 울 후기 (2점)

    def test_analysis_failure_is_502(self):
        analyze = AsyncMock(side_effect=review_analyzer.ReviewAnalysisError("x"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"productText": "울 30%", "reviews": ["a"]})
        self.assertEqual(res.status_code, 502)
        self.assertEqual(res.json()["code"], "ANALYSIS_FAILED")


if __name__ == "__main__":
    unittest.main()
