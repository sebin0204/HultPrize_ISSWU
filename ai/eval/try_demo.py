"""시연 상품 몇 개를 실제 분석 흐름으로 돌려 보고 결과를 보기 좋게 출력하는 확인 스크립트.

실행 (ai 폴더에서):
    python eval/try_demo.py                               # 기본: eval/data/demo_products.json
    python eval/try_demo.py --data eval/data/my_products.json

데이터 형식 (JSON):
    { "items": [ { "id": "demo-1", "productText": "울 30% ...", "reviews": ["입으면 목이 까슬해요"] } ] }

LLM_API_KEY(OpenAI 키)와 LLM_MODEL이 필요함 (리뷰 분석에 씀). main.py의 /analyze와 같은 순서로 분석함:
상품 글 분석(product_analyzer) → 리뷰 분석(review_analyzer) → 축 점수(axis_scorer).
"""

import argparse
import asyncio
import json
import sys
from pathlib import Path
from typing import List

from pydantic import BaseModel, Field

AI_DIR = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(AI_DIR))

import axis_scorer  # noqa: E402
import product_analyzer  # noqa: E402
import review_analyzer  # noqa: E402

DEFAULT_DATA = AI_DIR / "eval" / "data" / "demo_products.json"


class DemoItem(BaseModel):
    id: str
    productText: str = ""
    reviews: List[str] = Field(default_factory=list)


class DemoDataset(BaseModel):
    items: List[DemoItem]


async def analyze(item: DemoItem) -> dict:
    product = product_analyzer.analyze_product_text(item.productText)
    review_detected = await review_analyzer.analyze_reviews(item.reviews, item.productText)
    # main.py와 같게: 리뷰의 소재 코드는 상품 정보에 있는 소재만 남김
    review_detected = review_analyzer.keep_materials_in_product(
        review_detected, product_analyzer.material_codes(product.materials, product.detected)
    )
    detected = product.detected + review_detected
    return {
        "productName": product.product_name,
        "category": product.category,
        "materials": [(m.code.value if m.code else "-", m.name, m.percent) for m in product.materials],
        "detected": [(d.code.value, d.source.value, d.evidence) for d in detected],
        "axisScores": axis_scorer.compute_axis_scores(product.materials, detected).model_dump(),
    }


def print_result(item: DemoItem, result: dict) -> None:
    print(f"\n=== {item.id}: {result['productName'] or '(상품명 없음)'} / 종류: {result['category'] or '-'}")
    print(
        "소재:",
        ", ".join(f"{name}({code}) {pct if pct is not None else '비율 없음'}{'%' if pct is not None else ''}" for code, name, pct in result["materials"])
        or "-",
    )
    print("축 점수:", " ".join(f"{axis}={score}" for axis, score in result["axisScores"].items()))
    print("탐지:")
    if not result["detected"]:
        print("  (없음)")
    for code, source, evidence in result["detected"]:
        print(f"  [{source:7}] {code:16} {evidence}")


async def main() -> int:
    parser = argparse.ArgumentParser(description="시연 상품 분석 결과 확인")
    parser.add_argument("--data", type=Path, default=DEFAULT_DATA)
    args = parser.parse_args()

    if not review_analyzer.llm_enabled():
        print("LLM_API_KEY와 LLM_MODEL이 필요함 (ai/.env 확인)")
        return 1
    dataset = DemoDataset.model_validate(json.loads(args.data.read_text(encoding="utf-8")))
    for item in dataset.items:
        try:
            print_result(item, await analyze(item))
        except review_analyzer.ReviewAnalysisError as e:
            print(f"\n=== {item.id}: 분석 실패 ({e})")
    return 0


if __name__ == "__main__":
    raise SystemExit(asyncio.run(main()))
