"""/analyze 응답에서 상품 정보 분석이 어떻게 합쳐지는지 확인함. 실제 LLM은 부르지 않음.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import os
import unittest
from unittest import mock
from unittest.mock import AsyncMock

from fastapi.testclient import TestClient

import capture_analyzer
import main
import review_analyzer
from capture_analyzer import CaptureText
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
        # docs/api.md 2-2 예시: category, 코드 없는 소재(면)는 code null
        self.assertEqual(body["category"], "니트")
        self.assertEqual(body["materials"][2], {"code": None, "name": "면", "percent": 10})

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
        self.assertEqual(body["materials"], [
                {"code": "ACRYLIC", "name": "아크릴", "percent": 60},
                {"code": "WOOL", "name": "울", "percent": 40},
            ])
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

    def test_one_review_sentence_can_be_evidence_for_several_codes_with_new_codes(self):
        sentence = "울이라 그런지 터틀넥이 따가워요"
        reviews = [
            Detected(code=code, source=EvidenceSource.REVIEW, evidence=sentence)
            for code in (TriggerCode.WOOL, TriggerCode.NECK_TIGHT, TriggerCode.PRICKLY_TEXTURE)
        ]
        analyze = AsyncMock(return_value=reviews)
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"productText": "면 100% 터틀넥", "reviews": [sentence]})
        self.assertEqual(res.status_code, 200)
        body = res.json()
        # 상품 정보에 울이 없어(면 100%) 리뷰의 WOOL은 빠지고, 같은 문장의 구조·감각 코드는 남음
        self.assertEqual(
            [(d["code"], d["source"]) for d in body["detected"]],
            [("NECK_TIGHT", "PRODUCT"), ("NECK_TIGHT", "REVIEW"), ("PRICKLY_TEXTURE", "REVIEW")],
        )
        # ROUGHNESS는 후기 1건(2점). PRESSURE는 상품 정보(터틀넥 2점)와 후기(1건 2점)가 겹쳐 2 + 1 = 3
        self.assertEqual(body["axisScores"]["ROUGHNESS"], 2)
        self.assertEqual(body["axisScores"]["PRESSURE"], 3)

    def test_product_text_without_known_material_has_no_product_detection(self):
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"productText": "소재: 면 100%", "reviews": []}).json()
        # 면은 코드가 없어 materials에는 code null로 담기고, 탐지·점수에는 영향이 없음
        self.assertEqual(body["materials"], [{"code": None, "name": "면", "percent": 100}])
        self.assertEqual(body["detected"], [])
        self.assertEqual(set(body["axisScores"].values()), {0})

    def test_empty_product_text_has_no_product_parts(self):
        rough = Detected(code=TriggerCode.ROUGH_TEXTURE, source=EvidenceSource.REVIEW, evidence="입으면 목이 까슬해요")
        analyze = AsyncMock(return_value=[REVIEW, rough])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"productText": "", "reviews": ["입으면 목이 까슬해요"]}).json()
        self.assertEqual((body["productName"], body["category"], body["materials"]), (None, None, []))
        # 상품 정보가 없으면 리뷰의 소재 코드(WOOL)는 쓰지 않고 감각 코드만 남음
        self.assertEqual([(d["code"], d["source"]) for d in body["detected"]], [("ROUGH_TEXTURE", "REVIEW")])
        self.assertEqual(body["axisScores"]["ROUGHNESS"], 2)  # 까슬함 후기 1건

    def test_review_material_codes_need_the_material_in_product_text(self):
        # docs #50: 기모 제품이 아닌데 "털이 많이 빠지네요" → BRUSHED, 아크릴 없는 옷의 "까끌해요" → ACRYLIC 이 잡히던 문제
        shed = "한번 빨았는데 털이 많이 빠지네요"
        rough = "까끌까끌해요"
        found = [
            Detected(code=TriggerCode.BRUSHED, source=EvidenceSource.REVIEW, evidence=shed),
            Detected(code=TriggerCode.ACRYLIC, source=EvidenceSource.REVIEW, evidence=rough),
            Detected(code=TriggerCode.ROUGH_TEXTURE, source=EvidenceSource.REVIEW, evidence=rough),
            Detected(code=TriggerCode.WOOL, source=EvidenceSource.REVIEW, evidence=rough),
        ]
        analyze = AsyncMock(return_value=found)
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"productText": "소재: 울 50%, 면 50%", "reviews": [shed, rough]}).json()
        self.assertEqual(
            [(d["code"], d["source"]) for d in body["detected"]],
            [("WOOL", "PRODUCT"), ("ROUGH_TEXTURE", "REVIEW"), ("WOOL", "REVIEW")],
        )

    def test_brushed_in_product_text_keeps_brushed_review(self):
        shed = "털이 많이 빠지네요"
        analyze = AsyncMock(return_value=[Detected(code=TriggerCode.BRUSHED, source=EvidenceSource.REVIEW, evidence=shed)])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"productText": "기모 맨투맨\n소재: 면 100%", "reviews": [shed]}).json()
        self.assertIn(("BRUSHED", "REVIEW"), [(d["code"], d["source"]) for d in body["detected"]])

    def test_description_only_text_has_no_product_name(self):
        # 첫 줄이 설명 문장이면 이름을 만들지 않고 null. 옷 종류는 글에서 찾음
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post(
                "/analyze",
                json={"productText": "겨울에 입기 좋은 따뜻한 니트예요.\n소재: 면 60%, 아크릴 40%", "reviews": []},
            ).json()
        self.assertIsNone(body["productName"])
        self.assertEqual(body["category"], "니트")
        self.assertEqual(
            body["materials"],
            [{"code": None, "name": "면", "percent": 60}, {"code": "ACRYLIC", "name": "아크릴", "percent": 40}],
        )

    def test_analysis_failure_is_502(self):
        analyze = AsyncMock(side_effect=review_analyzer.ReviewAnalysisError("x"))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"productText": "울 30%", "reviews": ["a"]})
        self.assertEqual(res.status_code, 502)
        self.assertEqual(res.json()["code"], "ANALYSIS_FAILED")


    def test_images_only_capture_inspection(self):
        capture = CaptureText(
            product_text="상품명: 알파카 니트\n소재: 아크릴 60%, 울 40%",
            reviews=["입으면 목이 까슬해요"],
        )
        transcribe = AsyncMock(return_value=capture)
        analyze = AsyncMock(return_value=[REVIEW])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"images": ["abc"]})
        self.assertEqual(res.status_code, 200)
        body = res.json()
        self.assertEqual(body["productName"], "알파카 니트")
        self.assertEqual(body["materials"], [
                {"code": "ACRYLIC", "name": "아크릴", "percent": 60},
                {"code": "WOOL", "name": "울", "percent": 40},
            ])
        self.assertEqual(body["axisScores"]["ROUGHNESS"], 4)
        transcribe.assert_awaited_once_with(["abc"])
        analyze.assert_awaited_once_with(["입으면 목이 까슬해요"], capture.product_text)

    def test_capture_without_name_line_has_null_name_and_category_from_text(self):
        # 상품명 없이 설명 + 소재만 있는 캡처 (리허설에서 나온 경우)
        capture = CaptureText(
            product_text="버튼의 온,오프 방식에 따라 터틀넥부터 세일러카라 등\n다양하게 연출할 수 있어요.\n"
            + "가" * 300 + "\n부드러운 니트 소재\n소재: 울 30%, 아크릴 70%",
        )
        transcribe = AsyncMock(return_value=capture)
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post("/analyze", json={"images": ["abc"]}).json()
        self.assertIsNone(body["productName"])
        self.assertEqual(body["category"], "니트")

    def test_request_text_and_image_text_are_combined(self):
        capture = CaptureText(product_text="소재: 울 40%", reviews=["이미지 후기"])
        transcribe = AsyncMock(return_value=capture)
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            body = client.post(
                "/analyze",
                json={"productText": "알파카 니트", "reviews": ["요청 후기"], "images": ["abc"]},
            ).json()
        self.assertEqual(body["productName"], "알파카 니트")
        # 혼용률이 40%뿐이라 상품명의 알파카도 비율 없는 소재로 담김 (글 순서)
        self.assertEqual(
            body["materials"],
            [{"code": None, "name": "알파카", "percent": None}, {"code": "WOOL", "name": "울", "percent": 40}],
        )
        analyze.assert_awaited_once_with(["요청 후기", "이미지 후기"], "알파카 니트\n소재: 울 40%")

    def test_invalid_image_is_400(self):
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"images": ["이건 이미지가 아님"], "reviews": ["a"]})
        self.assertEqual(res.status_code, 400)
        self.assertEqual(res.json()["code"], "INVALID_INPUT")
        analyze.assert_not_called()

    def test_image_analysis_failure_is_502(self):
        transcribe = AsyncMock(side_effect=capture_analyzer.CaptureAnalysisError("x"))
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"images": ["abc"]})
        self.assertEqual(res.status_code, 502)
        self.assertEqual(res.json()["code"], "ANALYSIS_FAILED")
        analyze.assert_not_called()

    def test_image_without_any_text_is_400_and_skips_review_analysis(self):
        for capture in (CaptureText(), CaptureText(product_text="", reviews=[" "])):
            with self.subTest(capture=capture):
                transcribe = AsyncMock(return_value=capture)
                analyze = AsyncMock(return_value=[])
                with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
                    capture_analyzer, "transcribe_images", new=transcribe
                ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
                    res = client.post("/analyze", json={"images": ["abc"]})
                self.assertEqual(res.status_code, 400)
                self.assertEqual(res.json(), {"code": "INVALID_INPUT", "message": main.NO_TEXT_FOUND_MESSAGE})
                analyze.assert_not_called()

    def test_not_clothing_capture_is_400_and_skips_review_analysis(self):
        # 식당 메뉴처럼 옷과 상관없는 캡처는 글자가 있어도 "전부 안심"이 되지 않게 돌려보냄
        transcribe = AsyncMock(return_value=CaptureText(product_text="김치찌개 9,000원", is_clothing=False))
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"images": ["abc"]})
        self.assertEqual(res.status_code, 400)
        self.assertEqual(res.json(), {"code": "INVALID_INPUT", "message": main.NOT_CLOTHING_MESSAGE})
        analyze.assert_not_called()

    def test_clothing_capture_with_only_praise_is_normal(self):
        # 칭찬만 있는 옷 후기, 소재가 안 보이는 옷 상품 화면은 정상으로 받음
        transcribe = AsyncMock(return_value=CaptureText(reviews=["색이 예쁘고 잘 맞아요"], is_clothing=True))
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"images": ["abc"]})
        self.assertEqual(res.status_code, 200)
        analyze.assert_awaited_once()

    def test_image_with_text_but_nothing_found_is_normal_safe_result(self):
        transcribe = AsyncMock(return_value=CaptureText(product_text="소재: 면 100%"))
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"images": ["abc"]})
        self.assertEqual(res.status_code, 200)
        body = res.json()
        self.assertEqual(body["detected"], [])
        self.assertEqual(set(body["axisScores"].values()), {0})

    def test_empty_image_text_is_fine_when_request_has_its_own_text(self):
        transcribe = AsyncMock(return_value=CaptureText())
        analyze = AsyncMock(return_value=[])
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(
            capture_analyzer, "transcribe_images", new=transcribe
        ), mock.patch.object(review_analyzer, "analyze_reviews", new=analyze):
            res = client.post("/analyze", json={"productText": "알파카 니트", "images": ["abc"]})
        self.assertEqual(res.status_code, 200)

    def test_images_are_ignored_without_llm_env(self):
        with _env():
            body = client.post("/analyze", json={"images": ["abc"]}).json()
        self.assertEqual(body["productName"], "울 혼방 라운드 니트")


    def test_empty_request_is_400_with_or_without_llm_env(self):
        empty_bodies = [
            {},
            {"productText": "", "images": [], "reviews": []},
            {"productText": "  \n", "images": ["", "  "], "reviews": [" ", ""]},
        ]
        for env in ({}, {"LLM_API_KEY": "k", "LLM_MODEL": "m"}):
            for body in empty_bodies:
                with self.subTest(llm=bool(env), body=body):
                    with _env(**env):
                        res = client.post("/analyze", json=body)
                    self.assertEqual(res.status_code, 400)
                    self.assertEqual(res.json()["code"], "INVALID_INPUT")

    def test_request_with_only_one_field_is_not_empty(self):
        for body in ({"productText": "울 40%"}, {"reviews": ["까슬해요"]}, {"images": ["abc"]}):
            with self.subTest(body=body):
                with _env():
                    self.assertEqual(client.post("/analyze", json=body).status_code, 200)


if __name__ == "__main__":
    unittest.main()
