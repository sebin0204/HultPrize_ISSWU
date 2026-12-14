# AI 분석 서비스 작업 규칙

루트의 `AGENTS.md` 공통 규칙을 먼저 따름. **이 폴더(`/ai`)만 수정함.**

## 기술 스택
- Python 3.11, FastAPI, Pydantic
- LLM / 비전 모델 API (키는 환경변수, 예: `LLM_API_KEY`)
- 실행: `uvicorn main:app --port 8000`

## 담당 기능
| 기능 ID | 내용 |
|---|---|
| F-05 | 캡처 이미지에서 상품명, 혼용률, 원단명, 태그 유형, 리뷰 문장 추출 (비전/OCR) |
| F-07 | 리뷰 문장에서 감각 관련 문장을 찾아 TriggerCode에 매핑 |
| F-13용 | 6개 축 점수(0~5) 산출 |
| F-17용 | 착용 후기 직접 입력 문장을 후기 불편 항목 16개 중 하나로 분류 (`/classify-discomfort`, 입력 문장은 로그에 남기지 않음) |
| F-27용 | 상품 이름을 옷 종류 9개 중 하나로 분류 (`/classify-garment`, 키워드 우선, 기준: `prompts/garment_classification.md`) |

## 입출력
- `docs/api.md`의 **2. BE ↔ AI** 형식을 정확히 따름
- 응답은 Pydantic 모델로 정의하고, LLM 출력은 JSON으로 받아 모델 검증을 통과한 것만 돌려줌

## 규칙
- `code`는 `docs/codes.md`의 TriggerCode만 허용함. 목록에 없는 코드는 버림
- `evidence`는 **원문 그대로** 반환함 (요약, 맞춤법 수정, 번역 금지)
- 상품 정보 근거는 해당 표기 그대로 (예: `울 30%`, `목 뒤 봉제 라벨`)
- 판정(안심/주의)은 하지 않음. 판정은 BE가 함
- 확신이 낮은 탐지는 넣지 않음 (리뷰에 감각 관련 표현이 실제로 있을 때만)
- 축 점수 기준
  - 소재 탐지는 혼용률이 높을수록 관련 축 점수를 높임
  - 같은 축의 불편 리뷰가 많을수록 점수를 높임
  - 기준은 `prompts/` 폴더에 문서로 남겨 두고 바꿀 때마다 갱신함

## 폴더 구성 (권장)
```
/ai
  main.py            # FastAPI 엔드포인트 (/analyze, /classify-discomfort, /classify-garment, /health)
  schemas.py         # 요청·응답 Pydantic 모델
  codes.py           # docs/codes.md를 옮긴 코드 목록
  prompts/           # 프롬프트 파일
  eval/              # 라벨링한 리뷰 데이터와 정확도 확인 스크립트
```

## 개발 순서
1. `/analyze`가 `docs/api.md` 2-2 예시 JSON을 그대로 돌려주는 **mock**부터 만듦 → BE가 바로 연동 가능
2. 리뷰 문장 분석(F-07) 프롬프트 작성, `eval/`의 라벨링 데이터로 정확도 확인
3. 캡처 이미지 분석(F-05)
4. 축 점수 산출
