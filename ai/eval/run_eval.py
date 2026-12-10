"""리뷰 분석(F-07) 정확도 확인 스크립트.

실행 (ai 폴더에서):
    python eval/run_eval.py                       # 기본: eval/data/reviews_sample.json
    python eval/run_eval.py --data eval/data/my_labels.json --show-errors
    python eval/run_eval.py --data eval/data/regression.json --show-errors --strict   # 회귀 정답셋, 전부 맞아야 함

데이터 형식 (JSON):
    {
      "items": [
        {
          "id": "r-001",
          "synthetic": false,          # 필수. true(가상 데이터)는 정확도 집계에서 제외
          "productText": "울 30% ...", # 선택
          "review": "입으면 목이 까슬해요",
          "labels": ["WOOL"]           # 정답 TriggerCode 목록, 없으면 []
        }
      ]
    }

지표 (synthetic: false 항목만):
    - 정확도(exact match): 예측 코드 집합 == 정답 코드 집합인 리뷰 비율
    - 코드 단위 micro precision / recall / F1
LLM_API_KEY(OpenAI 키)와 LLM_MODEL이 필요함. 집계 대상이 0건이면 LLM을 호출하지 않음.
"""

import argparse
import asyncio
import json
import sys
from collections import Counter
from pathlib import Path
from typing import List

from pydantic import BaseModel

AI_DIR = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(AI_DIR))

from codes import TriggerCode  # noqa: E402
import product_analyzer  # noqa: E402
import review_analyzer  # noqa: E402

DEFAULT_DATA = AI_DIR / "eval" / "data" / "reviews_sample.json"


class EvalItem(BaseModel):
    id: str
    synthetic: bool
    productText: str = ""
    review: str
    labels: List[TriggerCode]


class EvalDataset(BaseModel):
    items: List[EvalItem]


def _ratio(a: int, b: int) -> float:
    return a / b if b else 0.0


async def _predict(item: EvalItem) -> set:
    detected = await review_analyzer.analyze_reviews([item.review], item.productText)
    # main.py와 같게: 리뷰의 소재 코드는 상품 정보에 있는 소재만 남김
    product = product_analyzer.analyze_product_text(item.productText)
    detected = review_analyzer.keep_materials_in_product(
        detected, product_analyzer.material_codes(product.materials, product.detected)
    )
    return {d.code.value for d in detected}


async def main() -> int:
    parser = argparse.ArgumentParser(description="F-07 리뷰 분석 정확도 확인")
    parser.add_argument("--data", type=Path, default=DEFAULT_DATA)
    parser.add_argument("--show-errors", action="store_true", help="틀린 항목 출력")
    parser.add_argument(
        "--strict", action="store_true", help="하나라도 틀리거나 분석에 실패하면 종료 코드 1 (회귀 정답셋 확인용)"
    )
    args = parser.parse_args()

    dataset = EvalDataset.model_validate(json.loads(args.data.read_text(encoding="utf-8")))
    real = [i for i in dataset.items if not i.synthetic]
    synthetic_count = len(dataset.items) - len(real)

    print(f"데이터: {args.data}")
    print(f"전체 {len(dataset.items)}건 / 집계 대상(실제) {len(real)}건 / 제외(가상) {synthetic_count}건")
    if not real:
        print("집계 대상이 없어 LLM을 호출하지 않음. 실제 리뷰를 synthetic: false로 라벨링해 추가할 것.")
        return 0
    if not review_analyzer.llm_enabled():
        print(
            f"{review_analyzer.LLM_API_KEY_ENV} 또는 {review_analyzer.LLM_MODEL_ENV} 환경변수가 없어 평가할 수 없음.",
            file=sys.stderr,
        )
        return 1

    exact = tp = fp = fn = failed = 0
    per_code = Counter()  # (code, "tp"|"fp"|"fn")
    for item in real:
        gold = {c.value for c in item.labels}
        try:
            pred = await _predict(item)
        except review_analyzer.ReviewAnalysisError as e:
            failed += 1
            pred = set()
            print(f"[실패] {item.id}: {e}", file=sys.stderr)

        exact += pred == gold
        for c in pred & gold:
            tp += 1; per_code[(c, "tp")] += 1
        for c in pred - gold:
            fp += 1; per_code[(c, "fp")] += 1
        for c in gold - pred:
            fn += 1; per_code[(c, "fn")] += 1

        if args.show_errors and pred != gold:
            print(f"[오답] {item.id} 정답={sorted(gold)} 예측={sorted(pred)} | {item.review}")

    precision, recall = _ratio(tp, tp + fp), _ratio(tp, tp + fn)
    f1 = _ratio(2 * precision * recall, precision + recall)
    print()
    print(f"정확도(exact match): {_ratio(exact, len(real)):.1%} ({exact}/{len(real)})")
    print(f"precision {precision:.1%} / recall {recall:.1%} / F1 {f1:.1%}")
    if failed:
        print(f"분석 실패 {failed}건 (빈 예측으로 집계)")

    codes = sorted({c for c, _ in per_code})
    if codes:
        print("\n코드별  TP  FP  FN")
        for c in codes:
            print(f"{c:<14}{per_code[(c, 'tp')]:>4}{per_code[(c, 'fp')]:>4}{per_code[(c, 'fn')]:>4}")
    if args.strict and (exact < len(real) or failed):
        print(f"\n[strict] {len(real) - exact}건이 정답과 다름", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))
