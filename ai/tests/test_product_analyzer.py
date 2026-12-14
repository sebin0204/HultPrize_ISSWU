"""상품 정보 분석(product_analyzer) 확인.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
실제 상품에서 가져온 소재 표기(쿠팡·에이블리)와 오탐을 막는 경우를 함께 확인함.
"""

import unittest

from codes import EvidenceSource, TriggerCode
from product_analyzer import analyze_product_text, extract_category, extract_product_name
from schemas import Material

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


def _named(text):
    return [(m.code.value if m.code else None, m.name, m.percent) for m in analyze_product_text(text).materials]


def _evidence(text):
    return [(d.code, d.evidence) for d in analyze_product_text(text).detected]


class MaterialPercentTests(unittest.TestCase):
    def test_name_then_percent(self):
        text = "울 30% 아크릴 70% 라운드 니트"
        self.assertEqual(_materials(text), [(W, 30), (AC, 70)])
        self.assertEqual(_evidence(text), [(W, "울 30%"), (AC, "아크릴 70%")])

    def test_real_cotton_with_polyurethane(self):
        # 유라비 케이시 라운드넥: 면은 코드가 없고(materials에는 code null로 담김), 폴리우레탄은 SPANDEX
        text = "소재: 면 97%, 폴리우레탄 3%"
        self.assertEqual(_materials(text), [(None, 97), (SP, 3)])
        self.assertEqual(_named(text), [(None, "면", 97), ("SPANDEX", "스판덱스", 3)])
        self.assertEqual(_evidence(text), [(SP, "폴리우레탄 3%")])

    def test_cotton_only_has_no_detection(self):
        analysis = analyze_product_text("소재: 면 100%")
        self.assertEqual(analysis.materials, [Material(code=None, name="면", percent=100)])
        self.assertEqual(analysis.detected, [])

    def test_percent_before_name(self):
        text = "혼용률: 55% 면 45% 폴리에스터"
        self.assertEqual(_materials(text), [(None, 55), (PO, 45)])

    def test_name_then_percent_without_comma(self):
        # "97% 폴리우레탄"처럼 앞 숫자를 뒤 소재에 붙이지 않음
        self.assertEqual(_materials("면 97% 폴리우레탄 3%"), [(None, 97), (SP, 3)])

    def test_span_abbreviation(self):
        # 29CM 등에서 스판덱스를 "Span"으로만 적는 경우
        self.assertEqual(_materials("Cotton 95%, Span 5%"), [(None, 95), (SP, 5)])
        self.assertEqual(_materials("SPAN 5% 면 95%"), [(SP, 5), (None, 95)])
        self.assertEqual(_materials("Spandex 5%"), [(SP, 5)])

    def test_out_of_range_percent_ignored(self):
        # 120%는 숫자로 쓰지 않음. 울이 언급은 됐으므로 비율 없는 소재로 담김
        self.assertEqual(_materials("울 120%"), [(W, None)])

    def test_materials_keep_text_order_and_use_display_names(self):
        text = "소재: 면 60%, 알파카 30%, 코튼 5%, 아크릴 10%"
        self.assertEqual(_named(text), [(None, "면", 60), (None, "알파카", 30), ("ACRYLIC", "아크릴", 10)])

    def test_same_non_code_material_is_listed_once(self):
        self.assertEqual(_named("Cotton 60% Alpaca 40% / 안감 면 100%"), [(None, "면", 60), (None, "알파카", 40)])

    def test_first_percent_per_code(self):
        self.assertEqual(_materials("겉감 울 30% 아크릴 70% / 안감 울 20% 폴리 80%")[:2], [(W, 30), (AC, 70)])


class MentionWithoutPercentTests(unittest.TestCase):
    def test_real_slash_list(self):
        # 쿠팡 보누맘
        text = "소재: 폴리에스터/나일론"
        self.assertEqual(_evidence(text), [(PO, "폴리에스터"), (NY, "나일론")])
        # 숫자가 없어도 코드 소재는 percent null로 materials에 담김
        self.assertEqual(_named(text), [("POLYESTER", "폴리에스터", None), ("NYLON", "나일론", None)])

    def test_real_english_list(self):
        # 에이블리 알파카 니트: 알파카는 코드 없음
        text = "소재: Acrylic / Nylon / Alpaca / wool"
        self.assertEqual(_evidence(text), [(W, "wool"), (AC, "Acrylic"), (NY, "Nylon")])
        # 알파카처럼 코드 없는 소재도 숫자 없이 담음. 글에 나온 순서
        self.assertEqual(
            _named(text),
            [("ACRYLIC", "아크릴", None), ("NYLON", "나일론", None), (None, "알파카", None), ("WOOL", "울", None)],
        )

    def test_brushed_without_percent_is_not_a_material(self):
        analysis = analyze_product_text("기모 안감 후드티\n소재: 폴리에스터 100%")
        self.assertEqual([m.code for m in analysis.materials], [PO])
        self.assertIn(BR, [d.code for d in analysis.detected])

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


class PlainNonCodeMaterialTests(unittest.TestCase):
    """비율 없이 적힌 코드 없는 소재(면 등)도 materials에 담음 (후기 탭 소재 필터, codes.md 8장)."""

    def test_cotton_without_percent(self):
        for text in ("소재: 면", "FABRIC : Cotton", "부드러운 면 소재의 기본 티셔츠", "코튼 / 폴리우레탄"):
            with self.subTest(text=text):
                self.assertIn((None, "면", None), _named(text))

    def test_cotton_without_percent_keeps_text_order(self):
        self.assertEqual(_named("소재: 면, 스판"), [(None, "면", None), ("SPANDEX", "스판덱스", None)])

    def test_not_added_when_percent_already_full(self):
        # 실제 29CM 3445861: 혼용률은 폴리 95 + 스판 5, 설명에만 "면·폴리 혼방"
        text = "FABRIC : Polyester 95%, Span 5%\n- 면·폴리 혼방의 와이드 골지 소재로 제작되어"
        self.assertEqual(_named(text), [("POLYESTER", "폴리에스터", 95), ("SPANDEX", "스판덱스", 5)])
        self.assertEqual(_named("알파카 니트\n소재: 아크릴 60%, 울 40%"), [("ACRYLIC", "아크릴", 60), ("WOOL", "울", 40)])

    def test_added_when_percent_incomplete(self):
        self.assertEqual(_named("겉감 울 40% / 안감 면"), [("WOOL", "울", 40), (None, "면", None)])

    def test_likeness_and_side_are_not_materials(self):
        for text in ("실크 터치 블라우스", "캐시미어 같은 촉감", "실크감 원단", "앞 면 프린트", "양 면 착용 가능", "면 없음"):
            with self.subTest(text=text):
                self.assertEqual(_named(text), [])

    def test_non_code_material_has_no_detection(self):
        self.assertEqual(analyze_product_text("소재: 면").detected, [])


class PolyamideTests(unittest.TestCase):
    """폴리아미드는 나일론과 같은 소재라 NYLON으로 봄. 근거는 표기 그대로."""

    def test_polyamide_percent_is_nylon(self):
        text = "소재: Polyamide 30%, Viscose 70%"
        self.assertEqual(_named(text), [("NYLON", "나일론", 30), ("RAYON", "레이온", 70)])
        self.assertEqual(_evidence(text), [(NY, "Polyamide 30%"), (RA, "Viscose 70%")])

    def test_korean_polyamide_without_percent(self):
        self.assertEqual(_evidence("소재: 폴리아미드/엘라스탄"), [(NY, "폴리아미드"), (SP, "엘라스탄")])

    def test_polyamide_is_not_polyester(self):
        self.assertNotIn(PO, [code for code, _ in _evidence("폴리아미드 100%")])


class FalsePositiveGuardTests(unittest.TestCase):
    def test_single_syllable_inside_other_words(self):
        for text in ["서울 30% 할인", "모자 100%", "마스크 포함", "서울시 성북구 발송"]:
            with self.subTest(text=text):
                self.assertEqual(analyze_product_text(text).detected, [])

    def test_brushed(self):
        # 기모는 소재(BRUSHED)이면서 열감(WARM_FABRIC)의 상품 정보 근거이기도 함
        self.assertEqual(_evidence("기모 맨투맨"), [(BR, "기모"), (TriggerCode.WARM_FABRIC, "기모")])
        for text in ["비기모 맨투맨", "무기모 티셔츠", "기모 없음"]:
            with self.subTest(text=text):
                self.assertEqual(analyze_product_text(text).detected, [])

    def test_embellishment_and_bands(self):
        text = "허리 밴딩 팬츠, 큐빅 장식, 소매 시보리"
        self.assertEqual(
            [c.value for c, _ in _evidence(text)],
            ["WAIST_BAND", "CUFF_TIGHT", "EMBELLISHMENT"],
        )

    def test_new_structure_codes(self):
        cases = [
            ("울 30% 터틀넥 니트", TriggerCode.NECK_TIGHT, "터틀넥"),
            ("목폴라 티셔츠 폴라 넥", TriggerCode.NECK_TIGHT, "폴라"),
            ("하이넥 가디건", TriggerCode.NECK_TIGHT, "하이넥"),
            ("꽃 자수 포인트 니트", TriggerCode.PATCH_TRIM, "자수"),
            ("와펜 패치 맨투맨", TriggerCode.PATCH_TRIM, "와펜"),
            ("레이스 트리밍 블라우스", TriggerCode.PATCH_TRIM, "레이스"),
            ("헤비 코튼 후드", TriggerCode.HEAVY_FABRIC, "헤비"),
            ("고중량 코튼 반팔", TriggerCode.HEAVY_FABRIC, "고중량"),
            ("9온스 코튼 티셔츠", TriggerCode.HEAVY_FABRIC, "9온스"),
            ("10.5oz 데님", TriggerCode.HEAVY_FABRIC, "10.5oz"),
            ("두께감: 두꺼움", TriggerCode.THICK_FABRIC, "두께감: 두꺼움"),
            ("두꺼운 소재라 따뜻해요", TriggerCode.THICK_FABRIC, "두꺼운 소재"),
            ("보온성이 좋은 니트", TriggerCode.WARM_FABRIC, "보온"),
        ]
        for text, code, evidence in cases:
            with self.subTest(text=text):
                self.assertIn((code, evidence), _evidence(text))

    def test_new_structure_codes_do_not_overreach(self):
        for text in ["폴라 플리스 자켓 면 100%", "레이스업 슈즈", "패치워크 데님", "두께감 두꺼움 보통 얇음", "자수 없음", "보온 없음"]:
            with self.subTest(text=text):
                codes = {c for c, _ in _evidence(text)}
                self.assertFalse(
                    codes & {TriggerCode.NECK_TIGHT, TriggerCode.PATCH_TRIM, TriggerCode.THICK_FABRIC, TriggerCode.WARM_FABRIC},
                    codes,
                )

    def test_thick_and_heavy_are_separate_codes(self):
        self.assertEqual({c for c, _ in _evidence("헤비 코튼 후드")}, {TriggerCode.HEAVY_FABRIC})
        self.assertEqual({c for c, _ in _evidence("두께감: 두꺼움")}, {TriggerCode.THICK_FABRIC, TriggerCode.WARM_FABRIC})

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
        self.assertEqual(
            (analysis.product_name, analysis.category, analysis.materials, analysis.detected), (None, None, [], [])
        )


class ProductNameTests(unittest.TestCase):
    def test_labeled_line(self):
        self.assertEqual(extract_product_name("상품명: 알파카 니트\n소재: 아크릴 60%, 울 40%"), "알파카 니트")

    def test_first_line(self):
        self.assertEqual(extract_product_name("\n  울 혼방 라운드 니트  \n소재: 울 30%"), "울 혼방 라운드 니트")

    def test_first_line_is_field_line(self):
        self.assertIsNone(extract_product_name("소재: 폴리에스터/나일론"))

    def test_description_sentence_is_not_a_name(self):
        # 설명 문장, 혼용률이 섞인 줄, 너무 긴 줄은 이름으로 쓰지 않음
        for text in ["부드럽고 따뜻해서 겨울에 입기 좋아요.", "겨울에 입기 좋은 니트입니다", "울 30% 아크릴 70%", "가" * 80]:
            with self.subTest(text=text):
                self.assertIsNone(extract_product_name(text))

    def test_labeled_name_wins_even_if_first_line_is_description(self):
        self.assertEqual(extract_product_name("부드러워요.\n상품명: 알파카 니트"), "알파카 니트")

    def test_empty_labeled_name_is_none(self):
        self.assertIsNone(extract_product_name("상품명: \n소재: 울 30%"))

    def test_first_line_not_used_when_disallowed(self):
        # 캡처에서 옮긴 글: '상품명:' 줄이 없으면 설명 첫 줄을 이름으로 쓰지 않음
        text = "버튼의 온,오프 방식에 따라 터틀넥부터 세일러카라 등\n소재: 울 30%"
        self.assertEqual(extract_product_name(text), "버튼의 온,오프 방식에 따라 터틀넥부터 세일러카라 등")
        self.assertIsNone(extract_product_name(text, allow_first_line=False))
        self.assertEqual(extract_product_name("상품명: 알파카 니트\n" + text, allow_first_line=False), "알파카 니트")

    def test_long_name_is_cut(self):
        self.assertEqual(len(extract_product_name("상품명: " + "가" * 300)), 100)


class CategoryTests(unittest.TestCase):
    def test_from_product_name(self):
        for name, expected in [
            ("울 혼방 라운드 니트", "니트"),
            ("기모 조거 팬츠", "팬츠"),
            ("오버핏 후드 집업", "후드티"),
            ("세아랑 점프슈트", "점프슈트"),
            ("롱 가디건", "가디건"),
            ("코튼 맨투맨", "맨투맨"),
        ]:
            with self.subTest(name=name):
                self.assertEqual(extract_category("", name), expected)

    def test_falls_back_to_start_of_text(self):
        self.assertEqual(extract_category("부드러운 가디건이에요\n소재: 울 30%", None), "가디건")

    def test_front_of_text_wins_over_later_mentions(self):
        # 앞부분에 옷 종류가 있으면 뒤쪽 코디 추천의 다른 옷 종류는 보지 않음
        self.assertEqual(extract_category("부드러운 가디건이에요\n" + "가" * 400 + " 슬랙스와 코디", None), "가디건")

    def test_falls_back_to_whole_text_when_front_has_none(self):
        # 캡처에서 상품명 없이 설명만 옮긴 경우: 설명 뒤쪽의 "니트"라도 씀
        self.assertEqual(extract_category("소재: 울 30%\n" + "가" * 400 + " 니트", None), "니트")

    def test_not_found_is_none(self):
        self.assertIsNone(extract_category("소재: 울 30%\n" + "가" * 400, None))
        self.assertIsNone(extract_category("", None))

    def test_analysis_includes_category(self):
        self.assertEqual(analyze_product_text("상품명: 알파카 니트\n소재: 울 30%").category, "니트")


if __name__ == "__main__":
    unittest.main()
