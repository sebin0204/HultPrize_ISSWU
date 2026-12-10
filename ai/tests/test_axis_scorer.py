"""축 점수 계산(axis_scorer)과 코드→축 연결표를 확인함.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import re
import unittest
from pathlib import Path

from axis_scorer import compute_axis_scores
from codes import MATERIAL_CODES, RELATED_AXES, AxisCode, EvidenceSource, TriggerCode
from schemas import Detected, Material

CODES_MD = Path(__file__).resolve().parents[2] / "docs" / "codes.md"


def product(code, evidence="표기"):
    return Detected(code=code, source=EvidenceSource.PRODUCT, evidence=evidence)


def review(code, evidence):
    return Detected(code=code, source=EvidenceSource.REVIEW, evidence=evidence)


def scores(materials=(), detected=()):
    return compute_axis_scores(materials, detected).model_dump()


class AxisScoreTests(unittest.TestCase):
    def test_materials_without_code_or_percent(self):
        # 면처럼 코드가 없는 소재는 점수에 영향이 없고, 비율을 모르는 코드 소재는 '비율 모름'(1점)으로 셈
        materials = [
            Material(name="면", code=None, percent=100),
            Material(name="울", code=TriggerCode.WOOL, percent=None),
        ]
        result = scores(materials, [product(TriggerCode.WOOL, "울")])
        self.assertEqual(result["ROUGHNESS"], 1)
        self.assertEqual(scores([Material(name="면", code=None, percent=100)])["ROUGHNESS"], 0)

    def test_nothing_detected_gives_all_zero(self):
        self.assertEqual(set(scores().values()), {0})

    def test_material_percent_tiers(self):
        cases = [(0, 0), (1, 1), (29, 1), (30, 2), (59, 2), (60, 3), (100, 3)]
        for percent, expected in cases:
            with self.subTest(percent=percent):
                result = scores([Material(name="소재", code=TriggerCode.ANGORA, percent=percent)])
                self.assertEqual(result["ROUGHNESS"], expected)
                self.assertEqual(result["HEAT"], 0)

    def test_material_connected_to_two_axes_raises_both(self):
        result = scores([Material(name="소재", code=TriggerCode.WOOL, percent=70)])
        self.assertEqual((result["ROUGHNESS"], result["HEAT"]), (3, 3))

    def test_percents_of_materials_on_same_axis_are_summed(self):
        result = scores([Material(name="소재", code=TriggerCode.WOOL, percent=20), Material(name="소재", code=TriggerCode.LINEN, percent=20)])
        self.assertEqual(result["ROUGHNESS"], 2)  # 합 40%

    def test_percent_sum_is_capped_at_100(self):
        result = scores([Material(name="소재", code=TriggerCode.WOOL, percent=80), Material(name="소재", code=TriggerCode.ACRYLIC, percent=80)])
        self.assertEqual(result["ROUGHNESS"], 3)

    def test_material_without_percent_counts_as_level_one(self):
        result = scores(detected=[product(TriggerCode.WOOL, "울 혼방")])
        self.assertEqual(result["ROUGHNESS"], 1)

    def test_material_percent_wins_over_unknown_percent_marker(self):
        result = scores([Material(name="소재", code=TriggerCode.WOOL, percent=40)], [product(TriggerCode.WOOL, "울 40%")])
        self.assertEqual(result["ROUGHNESS"], 2)

    def test_structure_in_product_text_is_level_two(self):
        result = scores(detected=[product(TriggerCode.WAIST_BAND, "허리 밴딩")])
        self.assertEqual(result["PRESSURE"], 2)

    def test_new_structure_codes_are_connected_to_their_axes(self):
        cases = [
            (TriggerCode.NECK_TIGHT, "PRESSURE"),
            (TriggerCode.PATCH_TRIM, "SEAM"),
            (TriggerCode.HEAVY_FABRIC, "WEIGHT"),
            (TriggerCode.THICK_FABRIC, "WEIGHT"),
        ]
        for code, axis in cases:
            with self.subTest(code=code):
                result = scores(detected=[review(code, "후기 문장")])
                self.assertEqual(result[axis], 2)
                self.assertEqual(sum(result.values()), 2)

    def test_sensation_codes_raise_their_axes_from_reviews(self):
        cases = [
            (TriggerCode.ROUGH_TEXTURE, "ROUGHNESS"),
            (TriggerCode.PRICKLY_TEXTURE, "ROUGHNESS"),
            (TriggerCode.CHAFING, "ROUGHNESS"),
            (TriggerCode.STATIC, "ROUGHNESS"),
            (TriggerCode.STIFF, "ROUGHNESS"),
            (TriggerCode.WARM_FABRIC, "HEAT"),
        ]
        for code, axis in cases:
            with self.subTest(code=code):
                result = scores(detected=[review(code, "후기 문장")])
                self.assertEqual(result[axis], 2)
                self.assertEqual(sum(result.values()), 2)

    def test_material_and_sensation_on_one_sentence_count_once(self):
        # 울 옷의 "따가워요" → WOOL(ROUGHNESS, HEAT) + PRICKLY_TEXTURE(ROUGHNESS): 한 문장이라 ROUGHNESS는 1건
        sentence = "입으면 따가워요"
        result = scores(detected=[review(TriggerCode.WOOL, sentence), review(TriggerCode.PRICKLY_TEXTURE, sentence)])
        self.assertEqual((result["ROUGHNESS"], result["HEAT"]), (2, 2))

    def test_warm_fabric_in_product_text_is_level_two_on_heat(self):
        result = scores(detected=[product(TriggerCode.WARM_FABRIC, "기모")])
        self.assertEqual(result["HEAT"], 2)

    def test_review_count_levels(self):
        cases = [(0, 0), (1, 2), (2, 3), (3, 4), (6, 4)]
        for count, expected in cases:
            with self.subTest(count=count):
                detected = [review(TriggerCode.NECK_TAG, f"태그가 따가워요 {i}") for i in range(count)]
                self.assertEqual(scores(detected=detected)["TAG"], expected)

    def test_one_sentence_with_two_codes_counts_once(self):
        sentence = "엄청 까슬거려요"
        detected = [review(TriggerCode.WOOL, sentence), review(TriggerCode.ACRYLIC, sentence)]
        result = scores(detected=detected)
        self.assertEqual((result["ROUGHNESS"], result["HEAT"]), (2, 2))

    def test_product_and_review_on_same_axis_add_one_level(self):
        # 울 30% + 아크릴 70% (합 100 → 3), 울 후기 1건 (2) → 3 + 1
        result = scores(
            [Material(name="소재", code=TriggerCode.WOOL, percent=30), Material(name="소재", code=TriggerCode.ACRYLIC, percent=70)],
            [review(TriggerCode.WOOL, "입으면 목이 까슬해요")],
        )
        self.assertEqual(result["ROUGHNESS"], 4)

    def test_score_never_exceeds_five(self):
        detected = [review(TriggerCode.WOOL, f"까슬해요 {i}") for i in range(10)]
        result = scores([Material(name="소재", code=TriggerCode.WOOL, percent=100)], detected)
        self.assertEqual(result["ROUGHNESS"], 5)

    def test_unrelated_axes_stay_zero(self):
        result = scores([Material(name="소재", code=TriggerCode.POLYESTER, percent=100)])
        self.assertEqual(result["HEAT"], 3)
        for axis in ("ROUGHNESS", "PRESSURE", "WEIGHT", "SEAM", "TAG"):
            self.assertEqual(result[axis], 0)

    def test_result_has_all_six_axes_as_ints_in_range(self):
        result = scores([Material(name="소재", code=TriggerCode.WOOL, percent=50)])
        self.assertEqual(set(result), {axis.value for axis in AxisCode})
        for value in result.values():
            self.assertIsInstance(value, int)
            self.assertTrue(0 <= value <= 5)


class CodesMdSyncTests(unittest.TestCase):
    """코드→축 연결표(codes.py)가 docs/codes.md와 같은지 확인함."""

    @classmethod
    def setUpClass(cls):
        cls.rows = {}  # code -> (섹션, 관련 축 튜플)
        section = None
        for line in CODES_MD.read_text(encoding="utf-8").splitlines():
            if line.startswith("### 1-1"):
                section = "MATERIAL"
            elif line.startswith("### 1-2"):
                section = "STRUCTURE"
            elif line.startswith("### 1-3"):
                section = "SENSATION"
            elif line.startswith("## "):
                section = None
            match = re.match(r"\|\s*`([A-Z_]+)`\s*\|[^|]*\|([^|]*)\|", line)
            if section and match:
                axes = tuple(AxisCode(name.strip()) for name in match.group(2).split(","))
                cls.rows[match.group(1)] = (section, axes)

    def test_docs_table_was_parsed(self):
        self.assertEqual(len(self.rows), len(TriggerCode))
        self.assertEqual(len(self.rows), 25)  # 소재 9 + 구조·부위 10 + 감각 6

    def test_related_axes_match_docs(self):
        self.assertEqual({code.value: axes for code, axes in RELATED_AXES.items()}, {c: a for c, (_, a) in self.rows.items()})

    def test_material_codes_match_docs_section(self):
        docs_materials = {code for code, (section, _) in self.rows.items() if section == "MATERIAL"}
        self.assertEqual({code.value for code in MATERIAL_CODES}, docs_materials)


if __name__ == "__main__":
    unittest.main()
