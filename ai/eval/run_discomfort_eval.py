"""착용 후기 직접 입력 분류(F-17, api.md 2-4) 정확도 확인 스크립트. 실제 LLM을 부름.

실행 (ai 폴더에서):
    python eval/run_discomfort_eval.py                       # 기본: eval/data/discomfort_examples.json
    python eval/run_discomfort_eval.py --strict              # 하나라도 틀리면 종료 코드 1

데이터 형식 (JSON):
    { "items": [ { "id": "d-001", "text": "까칠해졌어요", "label": "ROUGH_TEXTURE" } ] }
    label은 후기 불편 항목 16개(codes.md 4-2) 중 하나 또는 null

LLM_API_KEY(OpenAI 키)와 LLM_MODEL이 필요함 (ai/.env).
"""

import argparse
import asyncio
import json
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import discomfort_classifier  # noqa: E402
import review_analyzer  # noqa: E402

DEFAULT_DATA = Path(__file__).parent / "data" / "discomfort_examples.json"


async def run(items):
    results = []
    for item in items:
        started = time.perf_counter()
        try:
            code = await discomfort_classifier.classify(item["text"])
            predicted = code.value if code else None
            error = None
        except discomfort_classifier.DiscomfortClassificationError as e:
            predicted, error = None, str(e)
        results.append((item, predicted, error, time.perf_counter() - started))
    return results


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--data", type=Path, default=DEFAULT_DATA)
    parser.add_argument("--strict", action="store_true", help="하나라도 틀리면 종료 코드 1")
    args = parser.parse_args()

    if not review_analyzer.llm_enabled():
        print("LLM_API_KEY, LLM_MODEL이 없어 실행할 수 없음 (ai/.env 확인)")
        return 2

    items = json.loads(args.data.read_text(encoding="utf-8"))["items"]
    results = asyncio.run(run(items))

    correct = 0
    for item, predicted, error, seconds in results:
        ok = error is None and predicted == item["label"]
        correct += ok
        mark = "O" if ok else "X"
        detail = f"오류: {error}" if error else f"예측 {predicted} / 정답 {item['label']}"
        print(f"[{mark}] {item['id']} {item['text']}  →  {detail}  ({seconds:.1f}초)")

    slowest = max(seconds for *_, seconds in results)
    print(f"\n정확도 {correct}/{len(results)} ({correct / len(results):.0%}), 가장 오래 걸린 호출 {slowest:.1f}초")
    return 1 if args.strict and correct < len(results) else 0


if __name__ == "__main__":
    sys.exit(main())
