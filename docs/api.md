# API 명세

- 코드 값은 모두 [`codes.md`](./codes.md)를 따름
- 형식을 바꿀 때는 **코드보다 이 문서를 먼저 고치고** 상대에게 공유함
- 구현 후 BE는 Swagger(`/swagger-ui`)에도 같은 내용이 보이게 함

---

## 0. 공통

### 0-1. 주소
| 서비스 | 로컬 주소 | 담당 |
|---|---|---|
| BE (Spring Boot) | `http://localhost:8080` | BE |
| AI 분석 (FastAPI) | `http://localhost:8000` | FE&AI |

FE는 BE만 호출함. AI 분석 서비스는 BE만 호출함.

### 0-2. 사용자 식별 (MVP: 게스트)
- FE가 처음 실행 시 UUID를 만들어 로컬에 저장하고, 모든 요청에 헤더로 보냄
- `X-Guest-Id: 3f2b...`
- BE는 처음 보는 ID면 사용자를 자동 생성함

### 0-3. 에러 응답
```json
{ "code": "UNSUPPORTED_SHOP", "message": "아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요." }
```

---

## 1. BE ↔ FE (앱 API)

### 1-1. 감각 프로필 (F-01, F-03, F-04)

**`GET /api/profile`**
```json
{ "triggers": ["WOOL", "NECK_TAG", "WAIST_BAND"], "customNote": "목에 닿는 옷은 오래 못 입어요", "dailyImpact": 4 }
```
- `customNote`, `dailyImpact`는 값이 없어도 필드를 빼지 않고 `null`로 줌
- 건너뛰기한 사용자는 `{ "triggers": [], "customNote": null, "dailyImpact": null }`

**`PUT /api/profile`** — 요청 본문은 GET 응답과 같은 형식, 전체 교체
```json
{ "triggers": ["WOOL", "NECK_TAG"], "customNote": "목에 닿는 옷은 오래 못 입어요", "dailyImpact": 4 }
```
- 응답: `200` + 저장된 프로필
- 건너뛰기 = `{ "triggers": [] }`로 저장 (전체 교체이므로 `customNote`, `dailyImpact`는 `null`이 됨)
- FE는 GET으로 받은 값에 바뀐 부분을 합쳐서 모든 필드를 보냄. 1-7 팝업에서 항목을 추가할 때도 마찬가지

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `triggers` | string[] | O | TriggerCode 목록 |
| `customNote` | string | X | 온보딩 '나만의 기준', 최대 200자. 판정에는 쓰지 않음 |
| `dailyImpact` | integer | X | 온보딩 '일상 영향', 1~5. 판정에는 쓰지 않음 |

### 1-2. 링크로 검사 (F-06)

**`POST /api/inspections`**
```json
{ "url": "https://example.com/product/123" }
```
- 응답: `201` + **검사 결과 객체**(1-4 참고)
- 실패 시 `UNSUPPORTED_SHOP` 또는 `CRAWL_FAILED` → FE는 캡처 업로드로 안내함
- 지원 쇼핑몰 목록 API는 두지 않음. 지원 쇼핑몰은 FE 화면 문구로 안내함
- 분석에 몇 초 걸릴 수 있음 → FE는 로딩 화면을 보여 줌 (MVP는 동기 처리)

### 1-3. 캡처로 검사 (F-05)

**`POST /api/inspections/capture`** — `multipart/form-data`
| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `images` | file[] | O | 소재란·상세페이지·리뷰 캡처, 최대 5장, 장당 8MB, PNG/JPEG/WEBP |
| `productName` | string | X | 사용자가 입력한 상품명 |

- 응답: `201` + **검사 결과 객체**
- 캡처에서 상품 정보나 리뷰 글자를 읽지 못하면 `400 INVALID_INPUT` (`message`로 다시 올려 달라고 안내)

### 1-4. 검사 결과 객체 (F-08~F-10, F-13, F-14)

**`GET /api/inspections/{id}`** 도 같은 형식
```json
{
  "inspectionId": 12,
  "source": "URL",
  "createdAt": "2026-12-10T14:30:00",
  "product": {
    "name": "울 혼방 라운드 니트",
    "url": "https://example.com/product/123",
    "imageUrl": "https://example.com/img.jpg",
    "shopName": "29CM",
    "materials": [
      { "code": "WOOL", "label": "울", "percent": 30 },
      { "code": "ACRYLIC", "label": "아크릴", "percent": 70 }
    ]
  },
  "summary": { "basis": "PROFILE", "safeCount": 4, "cautionCount": 2, "reviewCount": 100 },
  "items": [
    {
      "code": "NECK_TAG",
      "label": "제품 태그",
      "verdict": "CAUTION",
      "evidences": [
        { "source": "REVIEW", "text": "목 뒤 태그가 따가워서 잘랐어요" }
      ],
      "note": null
    },
    {
      "code": "WOOL",
      "label": "울",
      "verdict": "CAUTION",
      "evidences": [
        { "source": "PRODUCT", "text": "울 30%" },
        { "source": "REVIEW", "text": "입으면 목이 까슬해요" }
      ],
      "note": null
    },
    { "code": "WAIST_BAND", "label": "허리 고무줄", "verdict": "SAFE", "evidences": [], "note": null },
    { "code": "CUFF_TIGHT", "label": "소매 조임", "verdict": "SAFE", "evidences": [], "note": null },
    { "code": "BACK_PRINT", "label": "프린트 뒷면", "verdict": "SAFE", "evidences": [], "note": null },
    { "code": "STATIC", "label": "정전기 나는 소재", "verdict": "SAFE", "evidences": [], "note": "리뷰에서 관련 언급을 찾지 못했어요" }
  ],
  "axisScores": { "ROUGHNESS": 4, "PRESSURE": 1, "WEIGHT": 2, "SEAM": 1, "TAG": 3, "HEAT": 2 },
  "highlightAxes": ["ROUGHNESS", "PRESSURE", "TAG", "HEAT"],
  "purchased": false
}
```
- `items` 순서: `CAUTION` 먼저(내부 weight 큰 순, F-11), 그다음 `SAFE`
- `basis = DEFAULT`이면 `items`의 `code`는 축 코드(`ROUGHNESS` 등)이고, 축 점수 3 이상이면 `CAUTION`
- `highlightAxes`: 프로필에 체크한 항목과 관련된 축 (F-14 겹쳐 보기용). `DEFAULT`이면 빈 배열
- `safeCount + cautionCount` = `items` 개수
- `product.shopName`: 링크가 29CM이면 `"29CM"`. 캡처 검사는 `null`
- `summary.reviewCount`: 수집한 리뷰 수(정수). 캡처 검사는 `null`
- `items[].note`(문자열, 선택): `basis = PROFILE`이고 `SENSATION` 코드가 `SAFE`이면 `"리뷰에서 관련 언급을 찾지 못했어요"`, 그 외에는 `null`
- `evidences`는 원문만 담는 칸이므로 `note`의 문구를 `evidences`에 넣지 않음

### 1-5. 검사 기록 (F-15)

**`GET /api/inspections`**
```json
{
  "inspections": [
    {
      "inspectionId": 12,
      "productName": "울 혼방 라운드 니트",
      "imageUrl": "https://example.com/img.jpg",
      "safeCount": 3,
      "cautionCount": 2,
      "purchased": true,
      "wearReviewed": false,
      "createdAt": "2026-12-10T14:30:00"
    }
  ]
}
```
- 최신순 정렬

### 1-6. 구매 표시 (F-16)

**`POST /api/inspections/{id}/purchase`** — 본문 없음
- 응답: `204`
- BE가 며칠 뒤 착용 후기 알림 대상으로 등록함 (MVP는 앱 내 알림 목록으로 대체 가능)

### 1-7. 착용 후기 (F-17~F-19)

**`POST /api/inspections/{id}/wear-review`**
```json
{ "feedbacks": ["PRICKLY"], "bodyParts": ["NECK"], "memo": "목 뒤가 따갑다고 함", "rating": 2 }
```
- `feedbacks`: 1개 이상 필수. `bodyParts`, `memo`, `rating`은 선택
- `COMFORTABLE`은 다른 느낌과 같이 보낼 수 없음
- `feedbacks`가 없거나 비어 있거나, `COMFORTABLE`이 다른 느낌과 같이 오면 `400 INVALID_INPUT`
- `rating`: 1~5 정수
- 응답: `201`
```json
{
  "profileSuggestions": [
    { "code": "ACRYLIC", "label": "아크릴", "reason": "아크릴이 들어간 옷에서 불편 기록이 3번 있었어요" }
  ]
}
```
- `profileSuggestions`가 있으면 FE는 "프로필에 추가할까요?" 팝업을 보여 줌 (F-19)
- 사용자가 수락하면 FE는 `PUT /api/profile`로 항목을 추가해 저장함 (1-1처럼 모든 필드를 보냄)

---

## 2. BE ↔ AI (분석 서비스)

### 2-1. 분석 요청

**`POST /analyze`**
```json
{
  "productText": "상품명, 혼용률, 상세 설명 등 수집한 텍스트 전체",
  "images": ["<base64>", "<base64>"],
  "reviews": ["목 부분이 까슬해요", "세탁하니 보풀이 생겨요"]
}
```
- 링크 검사: `productText` + `reviews` 위주, `images`는 상세페이지가 통이미지일 때만
- 캡처 검사: `images` 위주, 나머지는 빈 값 가능
- `images`는 base64 문자열, **최대 5장, 장당 8MB(디코딩 후), PNG/JPEG/WEBP만** 가능
- `productText`, `images`, `reviews`가 **모두 비어 있으면** `400 INVALID_INPUT`
- 이미지가 5장을 넘거나 8MB를 넘거나 지원하지 않는 형식이거나 base64가 아니어도 `400 INVALID_INPUT`
- LLM 호출이 실패하거나 결과를 해석하지 못하면 `502 ANALYSIS_FAILED`
- 에러 본문은 0-3과 같은 `{ "code", "message" }` 형식
- 이미지가 있는 요청은 LLM 호출 제한 시간(30초, 재시도 1회)이 겹쳐 **최악의 경우 약 2분** 걸림 → BE의 AI 호출 제한 시간을 이보다 길게 둠

### 2-2. 분석 응답
```json
{
  "productName": "울 혼방 라운드 니트",
  "materials": [
    { "code": "WOOL", "percent": 30 },
    { "code": "ACRYLIC", "percent": 70 }
  ],
  "detected": [
    { "code": "WOOL", "source": "PRODUCT", "evidence": "울 30%" },
    { "code": "WOOL", "source": "REVIEW", "evidence": "입으면 목이 까슬해요" },
    { "code": "NECK_TAG", "source": "REVIEW", "evidence": "목 뒤 태그가 따가워서 잘랐어요" }
  ],
  "axisScores": { "ROUGHNESS": 4, "PRESSURE": 1, "WEIGHT": 2, "SEAM": 1, "TAG": 3, "HEAT": 2 }
}
```
- `code`는 반드시 `codes.md`의 TriggerCode만 사용 (모르는 코드는 버림)
- `detected`에는 `SENSATION` 코드와 새로 추가된 `STRUCTURE` 코드(`NECK_TIGHT`, `PATCH_TRIM`, `THICK_FABRIC`)도 올 수 있음
- 리뷰 한 문장이 여러 코드의 근거가 될 수 있음. 이때 같은 `evidence`를 코드마다 하나씩 넣음
- `evidence`는 **원문 그대로** (요약·수정 금지). 상품 정보는 해당 표기 그대로
- 같은 항목이 여러 근거로 나오면 `detected`에 여러 개 넣음
- 탐지된 게 없으면 `detected: []`
- `axisScores`는 6개 축 모두 포함, 0~5 정수

### 2-3. 상태 확인

**`GET /health`** → `{ "status": "ok" }`
