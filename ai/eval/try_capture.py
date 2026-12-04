"""캡처 이미지 한 장 이상을 실제 비전 모델에 넣어 옮겨 적은 결과를 확인하는 수동 시험용 스크립트.

사용 (ai 폴더에서, 환경변수 LLM_API_KEY·LLM_MODEL을 터미널에 먼저 설정):
  python eval/try_capture.py 캡처1.png 캡처2.jpg
옮겨 적은 글자(상품 글, 후기)를 그대로 출력함. 이미지와 눈으로 비교해 읽기 실수·빠뜨림을 확인할 것.
"""

import asyncio
import base64
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import capture_analyzer  # noqa: E402


def main(paths) -> None:
    if not paths:
        sys.exit("사용법: python eval/try_capture.py 이미지파일 [이미지파일 ...]")
    images = [base64.b64encode(Path(p).read_bytes()).decode("ascii") for p in paths]
    try:
        result = asyncio.run(capture_analyzer.transcribe_images(images))
    except (capture_analyzer.InvalidImageError, capture_analyzer.CaptureAnalysisError) as e:
        sys.exit(f"실패: {e}")

    print("=== productText ===")
    print(result.product_text or "(없음)")
    print(f"\n=== reviews ({len(result.reviews)}건) ===")
    for i, review in enumerate(result.reviews, 1):
        print(f"{i}. {review}")


if __name__ == "__main__":
    main(sys.argv[1:])
