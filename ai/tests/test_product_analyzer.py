"""상품 정보 분석(product_analyzer) 확인.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
실제 상품에서 가져온 소재 표기(쿠팡·에이블리)와 오탐을 막는 경우를 함께 확인함.
"""

import unittest

from codes import EvidenceSource, TriggerCode
from product_analyzer import analyze_product_text, extract_product_name

W, AC, PO, NY, LI, SP, BR, RA = (
    TriggerCode.WOOL,
    TriggerCode.ACRYLIC,
    TriggerCode.POLYESTER,
    TriggerCode.NYLON,
    TriggerCode.LINEN,
    TriggerCode.SPANDEX,
    TriggerCode.BRUSHED,
    TriggerCode.RAYON,
)


def _materials(text):
    return [(m.code, m.percent) for m in analyze_product_text(text).materials]


def _evidence(text):
    return [(d.code, d.evidence) for d in analyze_product_text(text).detected]


class MaterialPercentTests(unittest.TestCase):
    def test_name_then_percent(self):
        text = "울 30% 아크릴 70% 라운드 니트"
        self.assertEqual(_materials(text), [(W, 30), (AC, 70)])
        self.assertEqual(_evidence(text), [(W, "울 30%"), (AC, "아크릴 70%")])

    def test_real_cotton_with_polyurethane(self):
        # 유라비 케이시 라운드넥: 면은 코드가 없고, 폴리우레탄은 SPANDEX
        text = "소재: 면 97%, 폴리우레탄 3%"
        self.assertEqual(_materials(text), [(SP, 3)])
        self.assertEqual(_evidence(text), [(SP, "폴리우레탄 3%")])

    def test_cotton_only_has_no_detection(self):
        analysis = analyze_product_text("소재: 면 100%")
        self.assertEqual(analysis.materials, [])
        self.assertEqual(analysis.detected, [])

    def test_percent_before_name(self):
        text = "혼용률: 55% 면 45% 폴리에스터"
        self.assertEqual(_materials(text), [(PO, 45)])

    def test_name_then_percent_without_comma(self):
        # "97% 폴리우레탄"처럼 앞 숫자를 뒤 소재에 붙이지 않음
        self.assertEqual(_materials("면 97% 폴리우레탄 3%"), [(SP, 3)])

    def test_span_abbreviation(self):
        # 29CM 등에서 스판덱스를 "Span"으로만 적는 경우
        self.assertEqual(_materials("Cotton 95%, Span 5%"), [(SP, 5)])
        self.assertEqual(_materials("SPAN 5% 면 95%"), [(SP, 5)])
        self.assertEqual(_materials("Spandex 5%"), [(SP, 5)])

    def test_out_of_range_percent_ignored(self):
        self.assertEqual(_materials("울 120%"), [])

    def test_first_percent_per_code(self):
        self.assertEqual(_materials("겉감 울 30% 아크릴 70% / 안감 울 20% 폴리 80%")[:2], [(W, 30), (AC, 70)])


class MentionWithoutPercentTests(unittest.TestCase):
    def test_real_slash_list(self):
        # 쿠팡 보누맘
        text = "소재: 폴리에스터/나일론"
        self.assertEqual(_evidence(text), [(PO, "폴리에스터"), (NY, "나일론")])
        self.assertEqual(analyze_product_text(text).materials, [])

    def test_real_english_list(self):
        # 에이블리 알파카 니트: 알파카는 코드 없음
        text = "소재: Acrylic / Nylon / Alpaca / wool"
        self.assertEqual(_evidence(text), [(W, "wool"), (AC, "Acrylic"), (NY, "Nylon")])
        self.assertEqual(analyze_product_text(text).materials, [])

    def test_real_blend_list(self):
        # 쿠팡 유니프랜드: 폴리우레탄이 POLYESTER로 새지 않아야 함
        text = "소재: 면혼방 (면, 레이온, 폴리에스터, 폴리우레탄)"
        codes = [code for code, _ in _evidence(text)]
        self.assertEqual(sorted(c.value for c in codes), sorted(["RAYON", "POLYESTER", "SPANDEX"]))

    def test_percent_evidence_preferred_over_plain_mention(self):
        text = "울 혼방 니트 / 울 30% 아크릴 70%"
        self.assertEqual(_evidence(text), [(W, "울 30%"), (AC, "아크릴 70%")])

    def test_wool_blend_word(self):
        self.assertEqual(_evidence("울혼방 가디건"), [(W, "울")])


class FalsePositiveGuardTests(unittest.TestCase):
    def test_single_syllable_inside_other_words(self):
        for text in ["서울 30% 할인", "모자 100%", "마스크 포함", "서울시 성북구 발송"]:
            with self.subTest(text=text):
                self.assertEqual(analyze_product_text(text).detected, [])

    def test_brushed(self):
        self.assertEqual(_evidence("기모 맨투맨"), [(BR, "기모")])
        for text in ["비기모 맨투맨", "무기모 티셔츠", "기모 없음"]:
            with self.subTest(text=text):
                self.assertEqual(analyze_product_text(text).detected, [])

    def test_embellishment_and_bands(self):
        text = "허리 밴딩 팬츠, 큐빅 장식, 소매 시보리"
        self.assertEqual(
            [c.value for c, _ in _evidence(text)],
            ["WAIST_BAND", "CUFF_TIGHT", "EMBELLISHMENT"],
        )

    def test_negated_material(self):
        self.assertEqual(analyze_product_text("아크릴 무함유 순면 100%").detected, [])

    def test_span_inside_english_words(self):
        for text in ["Spanish style 100%", "lifespan", "wingspan 30%", "Spanner"]:
            with self.subTest(text=text):
                self.assertEqual(analyze_product_text(text).detected, [])

    def test_business_is_not_beads(self):
        self.assertEqual(analyze_product_text("비즈니스 캐주얼").detected, [])


class EvidenceTests(unittest.TestCase):
    def test_every_evidence_is_verbatim_substring(self):
        text = "상품명: 울 혼방 니트\n소재: 울 30%, 아크릴 70%\n기모 안감, 허리 밴딩, 큐빅"
        analysis = analyze_product_text(text)
        self.assertTrue(analysis.detected)
        for d in analysis.detected:
            self.assertIn(d.evidence, text)
            self.assertEqual(d.source, EvidenceSource.PRODUCT)

    def test_empty_text(self):
        analysis = analyze_product_text("")
        self.assertEqual((analysis.product_name, analysis.materials, analysis.detected), ("", [], []))


class ProductNameTests(unittest.TestCase):
    def test_labeled_line(self):
        self.assertEqual(extract_product_name("상품명: 알파카 니트\n소재: 아크릴 60%, 울 40%"), "알파카 니트")

    def test_first_line(self):
        self.assertEqual(extract_product_name("\n  울 혼방 라운드 니트  \n소재: 울 30%"), "울 혼방 라운드 니트")

    def test_first_line_is_field_line(self):
        self.assertEqual(extract_product_name("소재: 폴리에스터/나일론"), "")

    def test_long_name_is_cut(self):
        self.assertEqual(len(extract_product_name("가" * 300)), 100)


if __name__ == "__main__":
    unittest.main()
