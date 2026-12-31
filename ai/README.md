# AI 분석 서비스

상품 정보, 캡처 이미지, 리뷰를 받아 감각 불편 요소(`TriggerCode`)와 6개 축 점수를 돌려주는 FastAPI 서버임.
요청·응답 형식은 `docs/api.md`의 "2. BE ↔ AI", 코드 목록은 `docs/codes.md`를 따름.
판정(안심/주의)은 하지 않음. 판정은 백엔드가 함.

## 실행 (Windows PowerShell)

처음 한 번:
```
cd ai
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -r requirements.txt
pip install httpx          # 테스트(TestClient)에 필요함
```

서버 실행:
```
cd ai
.venv\Scripts\Activate.ps1
uvicorn main:app --port 8000
```

- 상태 확인: `GET http://localhost:8000/health` → `{"status": "ok"}`
- 분석: `POST http://localhost:8000/analyze` (문서: http://localhost:8000/docs)
- 후기 직접 입력 분류: `POST http://localhost:8000/classify-discomfort` `{"text": "까칠해졌어요"}` → `{"code": "ROUGH_TEXTURE"}` (F-17, `docs/api.md` 2-4). 키나 모델이 없으면 `{"code": null}`
- 옷 종류 분류: `POST http://localhost:8000/classify-garment` `{"name": "울 혼방 라운드 니트"}` → `{"garmentType": "KNIT"}` (F-27, `docs/api.md` 2-5). 키워드로 먼저 찾고 없을 때만 LLM(4초). 키나 모델이 없으면 `{"garmentType": null}`

## LLM 키 설정

키는 코드, 채팅, 커밋에 적지 않음. 아래 둘 중 하나로 넣음.

**1. `ai/.env` 파일 (권장)** — 서버, eval, try_capture가 시작할 때 자동으로 읽음
```
LLM_API_KEY=<발급받은 키>
LLM_MODEL=<사용할 모델 이름>
```
- 따옴표를 쓰지 않고 `=` 앞뒤에 공백을 두지 않음. `.env`는 `.gitignore`에 있어 커밋되지 않음
- 이미 터미널에 설정한 환경변수가 있으면 그 값이 `.env`보다 우선함

**2. 터미널 환경변수** — 새 터미널을 열면 다시 설정해야 함
```
$env:LLM_API_KEY = "<발급받은 키>"
$env:LLM_MODEL = "<사용할 모델 이름>"
```

| 상태 | `/analyze` 동작 |
|---|---|
| `LLM_API_KEY` 또는 `LLM_MODEL` 없음 | `docs/api.md` 2-2 예시(mock)를 그대로 돌려줌 |
| 둘 다 있음 | 이미지 → 글자 옮기기(F-05), 후기 분석(F-07), 상품 글 분석, 축 점수 계산(F-13) |

## 분석 흐름 (키가 있을 때)

1. `images`가 있으면 비전 모델이 글자만 옮겨 적음 (`capture_analyzer.py`)
2. 요청의 `productText`·`reviews`와 이미지에서 옮긴 글을 합침
3. 후기에서 감각 불편 표현을 코드로 분류 (`review_analyzer.py`, LLM)
4. 상품 글에서 상품명(분명할 때만, 아니면 null), 옷 종류, 소재(표기 순서·코드 없는 소재·비율 없는 소재 포함), 구조 표기를 찾음 (`product_analyzer.py`, 규칙 기반)
5. 위 결과로 6개 축 점수를 계산 (`axis_scorer.py`, 규칙 기반)

`evidence`는 항상 입력 글 속 원문 그대로임. 목록에 없는 코드는 버림.
기준 문서: `prompts/` 폴더 (`review_analysis.md`, `capture_analysis.md`, `axis_scoring.md`).

## 에러 응답

| 상황 | HTTP | code |
|---|---|---|
| 요청 형식 오류, `productText`·`images`·`reviews`가 모두 비어 있음, 이미지가 base64가 아니거나 PNG/JPEG/WEBP가 아님, 5장 초과, 장당 8MB 초과 | 400 | `INVALID_INPUT` |
| 이미지에서 글자를 하나도 못 읽었고(`productText`·`reviews` 모두 없음) 요청에도 글이 없음 | 400 | `INVALID_INPUT` (message를 그대로 보여 주면 됨) |
| 이미지가 옷 상품 정보나 옷 후기가 아님(식당 메뉴·안내문 등, `isClothing: false`)이고 요청에도 글이 없음. 칭찬만 있는 후기, 소재가 안 보이는 옷 상품 화면은 정상 | 400 | `INVALID_INPUT` |
| LLM 호출 실패, 제한 시간 초과, 출력 형식 오류 | 502 | `ANALYSIS_FAILED` |

후기 분석은 한 번에 30초까지 기다리고, 실패하면 1번 더 시도함 (`review_analyzer.py`의 `LLM_TIMEOUT_SECONDS`,
`LLM_MAX_RETRIES`). 이미지 읽기는 60초까지 기다리고 다시 시도하지 않음 (`capture_analyzer.py`의 `VISION_TIMEOUT_SECONDS`,
`VISION_MAX_RETRIES`). 리뷰는 25개씩 나눠 동시에 보내므로(`REVIEW_CHUNK_SIZE`, 100개면 4번을 한꺼번에) 리뷰가 많아도
후기 분석은 보통 한 번 걸리는 시간만큼 걸림. 이미지가 있으면 이미지 → 후기 순서로 호출하므로 최악의 경우 응답까지
약 2분(이미지 60초 + 후기 30초 × 2회)이 걸림. 후기 분석 한 단계만 보면 최악 약 1분.
백엔드의 AI 호출 제한 시간은 이보다 길게 잡거나, 짧게 잡고 실패를 `ANALYSIS_FAILED`처럼 처리해야 함.

## Docker로 실행

저장소 루트에서 실행함.
```
docker build -t isswu-ai ./ai
docker run --rm -p 8000:8000 --env-file ai/.env isswu-ai
```
- 확인: `http://localhost:8000/health`
- 키는 이미지에 들어가지 않음. 실행할 때 `--env-file ai/.env`로 넘김. 키가 없으면 mock 응답이 나옴
- `--env-file`은 따옴표를 벗겨 주지 않으므로 `.env`의 값에 따옴표를 쓰지 않음 (`LLM_MODEL=gpt-6-luna`처럼)
- 8000번을 다른 프로그램이 쓰고 있으면 `-p 8001:8000`처럼 앞의 숫자를 바꿈
- `.dockerignore`로 키(`.env`)·가상환경·테스트·eval 데이터는 이미지에서 뺌

## 테스트

```
cd ai
python -m unittest discover -s tests -t . -v
```
실제 LLM은 부르지 않음. `docs/codes.md`와 `codes.py`가 어긋나면 `tests/test_codes_sync.py`가 실패함.

## 정확도 확인 (eval)

라벨링한 후기로 후기 분석 정확도를 확인함. 실제 LLM을 부르므로 키가 필요함.
```
cd ai
python eval/run_eval.py              # 전체
python eval/run_eval.py --show-errors
```
프롬프트나 탐지 규칙을 고친 뒤에는 지금까지 문제가 됐던 문장을 모은 회귀 정답셋이 **전부** 맞는지 확인함
(틀리면 종료 코드 1). 새로 고친 문장은 `eval/data/regression.json`에 정답과 함께 추가함.
```
python eval/run_eval.py --data eval/data/regression.json --show-errors --strict
```
캡처 이미지가 실제로 읽히는지 직접 보려면:
```
python eval/try_capture.py 캡처1.png 캡처2.jpg
```
옮겨 적은 글을 이미지와 눈으로 비교함.

시연 상품 몇 개를 실제 분석 흐름(상품 글 → 후기 → 축 점수)으로 돌려 보고 탐지 결과를 눈으로 확인하려면:
```
python eval/try_demo.py                          # 기본: eval/data/demo_products.json (임시 상품 5개)
python eval/try_demo.py --data eval/data/my_products.json
```
`demo_products.json`은 형식 예시용 가상 데이터이므로 실제 시연 상품의 상품 글과 후기로 바꿔서 씀.

후기 직접 입력 분류(F-17)의 정확도는 예시 문장(`eval/data/discomfort_examples.json`)으로 확인함. 실제 LLM을 부름
```
python eval/run_discomfort_eval.py            # 문장별 예측·정답·걸린 시간, 정확도
python eval/run_discomfort_eval.py --strict   # 하나라도 틀리면 종료 코드 1
```

## 폴더 구성

```
main.py               # FastAPI 엔드포인트 (/analyze, /classify-discomfort, /classify-garment, /health)
schemas.py            # 요청·응답 Pydantic 모델
codes.py              # docs/codes.md를 옮긴 코드 목록
capture_analyzer.py   # 캡처 이미지 글자 옮기기 (F-05)
review_analyzer.py    # 후기 분석 (F-07)
product_analyzer.py   # 상품 글 분석 (소재·상품명)
axis_scorer.py        # 6개 축 점수
discomfort_classifier.py  # 후기 직접 입력 분류 (F-17)
prompts/              # 프롬프트와 점수 기준 문서
eval/                 # 라벨링 데이터와 확인 스크립트
tests/                # 단위 테스트
```
