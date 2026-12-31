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

### 0-2. 사용자 식별 (로그인 또는 게스트)
BE는 **토큰이 있으면 토큰 기준, 없으면 `X-Guest-Id` 기준**으로 사용자를 정함

**게스트**
- FE가 처음 실행 시 UUID를 만들어 로컬에 저장하고, 헤더로 보냄
- `X-Guest-Id: 3f2b...`
- BE는 처음 보는 ID면 사용자를 자동 생성함
- 가입하면서 계정에 이어 붙인 게스트 ID는 계정과 끊음. 같은 ID가 다시 오면 빈 게스트로 시작함 (토큰 없이 계정 데이터에 접근할 수 없음)

**로그인 사용자** (1-8)
- 로그인하거나 가입하면 JWT를 받고, 이후 요청에 `Authorization: Bearer <토큰>`으로 보냄
- 유효 기간은 7일. 리프레시 토큰은 없음
- 로그아웃 API는 없음. FE가 토큰을 지우면 끝. 이때 FE는 게스트용 UUID를 새로 만듦
- 만료되었거나 위조·손상된 토큰으로 일반 API를 부르면 게스트로 넘어가지 않고 `401 UNAUTHORIZED`를 줌. FE는 로그인 화면으로 보냄
- `POST /api/auth/signup`, `POST /api/auth/login`은 `Authorization` 헤더를 무시함 (만료된 토큰이 남아 있어도 로그인할 수 있게)
- 배포하면 HTTPS를 필수로 함 (비밀번호와 토큰이 오감)

### 0-3. 에러 응답
```json
{ "code": "UNSUPPORTED_SHOP", "message": "아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요.", "shopName": "무신사" }
```
- `shopName`은 `UNSUPPORTED_SHOP`일 때만 쓰는 **선택 필드**임. 알려진 미지원 쇼핑몰(codes.md 7-1)이면 그 이름이고, 아니거나 다른 에러면 필드를 빼서 위 기본 형식과 같음
- 요청 횟수 제한은 두지 않음 (`429`가 없음). 비용은 AI 사용 금액 한도로 관리함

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
- 지원 쇼핑몰은 **29CM만**임. 29CM 앱 공유 링크(`https://29cm.onelink.me/...`)도 받음. 지원 쇼핑몰 목록 API는 두지 않음. 지원 쇼핑몰은 FE 화면 문구로 안내함
- 지원하지 않는 링크는 `400 UNSUPPORTED_SHOP`임. 그 링크의 주소로는 요청하지 않음. 상품 설명을 붙여넣어 검사하는 방식이나 미지원 링크의 직접 수집은 제공하지 않음
  - 알려진 쇼핑몰(codes.md 7-1)이면 응답에 `shopName`을 담음. FE는 `shopName`으로 문구를 만들어 캡처 검사로 안내함. 예: "무신사 링크는 아직 검사할 수 없어요. 상세페이지를 캡처해서 검사해 주세요"
  - `shopName`이 없으면 기본 문구("아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요.")를 보여 줌
- 수집 실패(차단 등)는 `502 CRAWL_FAILED`임 → FE는 캡처 업로드로 안내함
- 분석에 몇 초 걸릴 수 있음 → FE는 로딩 화면을 보여 줌 (MVP는 동기 처리)

**같은 상품을 다시 검사하면** (링크 검사만)
- 같은 소유자(0-2의 로그인 사용자 또는 게스트)의 같은 상품(쇼핑몰 + 상품 번호) 기록이 있으면 새 기록을 만들지 않고 **가장 최근 것을 새 결과로 덮어씀**. 구매 표시(1-6)나 착용 후기(1-7)가 있어도 덮어씀
  - `inspectionId`는 그대로이고, `createdAt`은 지금 시각이 되어 기록 목록(1-5) 맨 위로 올라옴
  - 결과(상품 정보, 판정, 축 점수 등)는 지금 프로필로 새로 만든 것으로 모두 바뀜
  - **구매 표시(`purchased`), 착용 후기(`wearReview`), 후기의 공유 상태는 그대로 유지**함. 그래서 후기가 있는 기록을 덮어쓴 응답에는 그 후기가 `wearReview`에 담겨 있음
- 같은 상품의 기록이 없을 때만 새로 만듦. 한 소유자의 같은 상품 기록(링크 검사)은 하나뿐이라 같은 옷에 후기를 두 번 쓸 수 없고, 후기 공유 탭(1-10)에 같은 옷이 중복으로 올라가지 않음
- 상품 번호가 같으면 링크 글자(뒤에 붙은 값 등)가 달라도 같은 상품임
- 응답은 덮어쓴 경우에도 `201` + 검사 결과 객체로 같음
- 수집이나 분석에 실패하면 기존 기록은 바뀌지 않음
- 캡처 검사(1-3)는 매번 새 기록을 만듦
- 예전 규칙으로 이미 쌓인 같은 상품의 중복 기록은 자동으로 합치지 않음. 다시 검사하면 그중 가장 최근 것만 덮어씀

### 1-3. 캡처로 검사 (F-05)

**`POST /api/inspections/capture`** — `multipart/form-data`
| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `images` | file[] | O | 소재란·상세페이지·리뷰 캡처. 같은 필드 이름 `images`를 반복해서 보냄 (예: `images=@a.png`, `images=@b.png`). 최대 5장, 장당 8MB, 요청 전체 50MB, PNG/JPEG/WEBP |
| `productName` | string | X | 선택, 현재 FE는 보내지 않음 (입력칸을 만들지 않음). 보내면 `product.name`에 1순위로 씀 |

- 응답: `201` + **검사 결과 객체**
- 현재 FE는 사진을 1장만 보냄 (추가 사진 칸이 없음). 서버는 위 표대로 최대 5장까지 받음. *(FE가 여러 장을 보내게 되면 이 줄을 지움)*
- 장수 초과, 장당 용량 초과, 형식 불일치는 `400 INVALID_INPUT`임. 요청 전체가 50MB를 넘으면 서버 설정에서 거절됨
- 다음 두 경우는 `400 INVALID_INPUT`이며 `message`는 같음: "옷 상품 정보나 후기가 보이는 화면을 올려 주세요"
  - 캡처에서 상품 정보나 리뷰 글자를 읽지 못함
  - 옷 상품 정보나 옷 후기가 아닌 캡처(식당 메뉴, 안내문 등)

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
      { "code": "ACRYLIC", "label": "아크릴", "percent": 60 },
      { "code": null, "label": "면", "percent": 10 }
    ]
  },
  "summary": { "basis": "PROFILE", "safeCount": 4, "cautionCount": 3, "unknownCount": 0, "reviewCount": 100 },
  "items": [
    {
      "code": "NECK_TAG",
      "label": "제품 태그",
      "verdict": "CAUTION",
      "evidences": [
        { "source": "REVIEW", "text": "목 뒤 태그가 따가워서 잘랐어요" }
      ],
      "note": null,
      "relatedAxis": null
    },
    {
      "code": "WOOL",
      "label": "울",
      "verdict": "CAUTION",
      "evidences": [
        { "source": "PRODUCT", "text": "울 30%" },
        { "source": "REVIEW", "text": "입으면 목이 까슬해요" }
      ],
      "note": null,
      "relatedAxis": null
    },
    {
      "code": "ROUGH_TEXTURE",
      "label": "거친 소재",
      "verdict": "CAUTION",
      "evidences": [
        { "source": "REVIEW", "text": "원단이 좀 거칠어요" }
      ],
      "note": null,
      "relatedAxis": "ROUGHNESS"
    },
    { "code": "WAIST_BAND", "label": "허리 고무줄", "verdict": "SAFE", "evidences": [], "note": "상품 정보와 리뷰에서 관련 내용을 찾지 못했어요", "relatedAxis": null },
    { "code": "CUFF_TIGHT", "label": "소매 조임", "verdict": "SAFE", "evidences": [], "note": "상품 정보와 리뷰에서 관련 내용을 찾지 못했어요", "relatedAxis": null },
    { "code": "BACK_PRINT", "label": "프린트 뒷면", "verdict": "SAFE", "evidences": [], "note": "상품 정보와 리뷰에서 관련 내용을 찾지 못했어요", "relatedAxis": null },
    { "code": "STATIC", "label": "정전기 나는 소재", "verdict": "SAFE", "evidences": [], "note": "리뷰에서 관련 언급을 찾지 못했어요", "relatedAxis": null }
  ],
  "axisScores": { "ROUGHNESS": 4, "PRESSURE": 1, "WEIGHT": 2, "SEAM": 1, "TAG": 3, "HEAT": 2 },
  "highlightAxes": ["ROUGHNESS", "PRESSURE", "TAG", "HEAT"],
  "purchased": false,
  "wearReview": null
}
```
- `purchased`: 이 검사에 후기를 남기면 자동으로 `true`가 됨 (1-7). 사용자가 따로 표시하는 단계는 없음 (1-6)
- `items` 순서: 프로필 항목 `CAUTION`(내부 weight 큰 순, F-11) → 관련 `CAUTION`(`codes.md` 순서, 아래 "내 기준 축 관련 주의") → `SAFE` → `UNKNOWN`(`codes.md` 순서)
- `basis = DEFAULT`이면 `items`의 `code`는 축 코드(`ROUGHNESS` 등)이고, 축 점수 3 이상이면 `CAUTION`
- `highlightAxes`: 프로필에 체크한 항목과 관련된 축 (F-14 겹쳐 보기용). `DEFAULT`이면 빈 배열. 관련 주의로 추가한 항목의 축은 넣지 않음
- `safeCount + cautionCount + unknownCount` = `items` 개수. `unknownCount`는 `verdict = UNKNOWN`인 항목 수로, 없으면 `0` (아래 "확인 불가")
- `product.shopName`: 링크가 29CM이면 `"29CM"`. 캡처 검사는 `null`
- `summary.reviewCount`: 수집한 리뷰 수(정수). 캡처 검사는 `null`
- FE 참고: `axisScores`는 **6줄 막대(5칸)** 로 보여 줌(육각형 차트 아님). 점수만큼 칸을 채우고 옆에 라벨을 붙임. 0점 "언급이 없어요", 1~2점 "조금 언급돼요", 3~5점 "불편할 수 있어요"(빨강). "안전해요", "위험 지수" 같은 표현은 쓰지 않음
- FE 참고: `CAUTION` 카드에 "분석한 리뷰 n개에서 m번 언급됐어요"를 보여 줌. n은 `summary.reviewCount`, m은 그 항목 `evidences` 중 `source`가 `REVIEW`인 개수. 캡처 검사(`reviewCount`가 `null`)이거나 m이 0이면 이 문구를 숨김. 새 필드는 없음
- `product.materials`: 읽은 소재를 전부 담음. `codes.md`에 없는 소재는 `code`가 `null`이고 `label`은 AI가 준 `name`. 순서는 AI 응답을 따름. 비율을 모르는 소재는 `percent`가 `null`
- FE 참고: `percent`가 `null`인 소재는 소재 막대에서 빼고 목록에 "비율 정보 없음"으로 표시
- 안심/주의 판정에는 `code`가 있는 소재만 씀. 비율이 없어도 그대로 씀 (예: "울 소재 니트"면 `WOOL`은 `CAUTION` 대상)
- 상품 이름 규칙과 "소재 정보를 찾지 못했어요" 판단에는 `code`가 `null`이거나 `percent`가 `null`인 소재까지 전부 씀
- `evidences`는 원문만 담는 칸이므로 `note`의 문구를 `evidences`에 넣지 않음
- `CAUTION` 항목의 `evidences`는 **1개 이상**임. AI `detected`에 근거가 없어도 `product.materials`에 그 소재(`code`)가 있으면, BE가 `source = PRODUCT` 근거를 만들어 넣고 그 소재 항목은 `CAUTION`으로 봄(예외적으로 원문이 아닌 표기)
  - 비율이 있으면 "{소재 이름} {percent}%" (예: "앙고라 30%")
  - 비율이 없으면 "{소재 이름} (비율 표기 없음)" (예: "앙고라 (비율 표기 없음)")
  - `basis = DEFAULT`의 축 `CAUTION`에 `detected` 근거가 하나도 없으면, 그 축과 관련된 소재(`codes.md` 1장 "관련 축")를 `materials`에서 찾아 같은 형식으로 넣음
  - AI가 `detected`에 근거를 준 소재는 AI의 원문 근거를 그대로 쓰고 위 문구를 추가하지 않음

**`wearReview`** (객체, 후기를 안 썼으면 `null`)

이 검사에 사용자가 남긴 착용 후기(1-7). 링크·캡처 검사(1-2, 1-3) 응답에도 같은 필드가 있음. 새 기록이면 `null`이고, 같은 상품을 다시 검사해 후기가 있는 기록을 덮어썼으면(1-2) 그 후기가 담김

```json
"wearReview": {
  "feeling": "UNCOMFORTABLE",
  "discomforts": ["PRICKLY_TEXTURE"],
  "otherText": "소매 끝 실밥이 계속 닿아요",
  "otherCode": "THICK_SEAM",
  "bodyParts": ["NECK"],
  "content": "목 뒤가 따가워서 오래 못 입었어요",
  "rating": 2,
  "createdAt": "2026-12-11T10:00:00"
}
```
- `feeling`, `discomforts`, `otherText`, `bodyParts`, `content`, `rating`은 후기를 보낼 때(1-7)와 같은 값이고, `otherCode`(2-4)와 `createdAt`(후기를 남긴 시각)을 더함
- `otherText`, `otherCode`, `content`, `rating`은 없으면 `null`, `discomforts`, `bodyParts`는 안 골랐으면 빈 배열
- `content`는 공유를 켜면 다른 사람에게 보이는 글임. `otherText`는 공유해도 보이지 않음 (1-7)
- 검사 기록 목록(1-5)에는 넣지 않고 지금처럼 `wearReviewed`만 줌
- `wearReview`에는 `shared`와 `shareable`도 있음 (1-7 "후기 공유")

```json
"wearReview": { "shared": false, "shareable": true }
```

**`sharedReviews`** (객체, 캡처 검사는 `null`)

이 상품에 공유된 후기의 요약 (F-29). 결과지 "타인 후기" 탭이 이 상품의 후기 전체를 불러올 때 쓸 `shop`, `productId`와 탭에 붙일 개수를 줌. `GET /api/inspections/{id}`와 링크 검사(1-2) 응답에 있고, 값은 응답할 때마다 새로 셈. 판정에는 반영하지 않음

```json
"sharedReviews": {
  "shop": "29CM",
  "productId": 123,
  "totalCount": 3,
  "comfortableCount": 1,
  "uncomfortableCount": 2,
  "topDiscomforts": [{ "code": "PRICKLY_TEXTURE", "count": 2 }, { "code": "NECK_TAG", "count": 1 }],
  "similarCount": 1
}
```
- 요약 값의 규칙은 1-11의 `summary`와 같음
- 후기 목록은 담지 않음. "타인 후기" 탭은 `shop`, `productId`로 1-11(`GET /api/products/{shop}/{productId}/shared-reviews`)을 불러 그 상품의 공유 후기 전체를 보여 줌
- 공유 후기가 없으면 개수는 0, `topDiscomforts`는 빈 배열

**내 기준 축 관련 주의** (`basis = PROFILE`일 때만)

사용자가 고르지 않은 코드 때문에 내 기준 축 점수는 높은데 결과는 전부 안심으로 보이는 일을 막음

- `highlightAxes` 중 `axisScores`가 3 이상인 축이 있으면, 그 축에 연결된 코드(`codes.md` 1장 "관련 축") 중 이번 검사에서 탐지됐고 프로필에 없는 `STRUCTURE`·`SENSATION` 코드를 `CAUTION` 항목으로 추가함
- `MATERIAL` 코드는 추가하지 않음. 소재는 사용자가 온보딩에서 직접 고르는 항목이라, 고르지 않은 것은 상품 정보나 리뷰에 실제 불편·구조 근거가 있을 때만 알려 줌
- 그래서 축 점수가 소재 비율만으로 3 이상이면 추가되는 항목이 없을 수 있음
- 추가한 항목의 `code`, `label`은 그 코드의 것(예: `ROUGH_TEXTURE`, "거친 소재"), `evidences`는 그 코드의 탐지 근거 전부
- 한 코드가 여러 내 기준 축에 걸리면 한 번만 넣고, `relatedAxis`는 `codes.md` 2장 축 순서상 먼저인 축
- `cautionCount`에 포함함
- FE 표시 예: "주의 · 거친 소재 — 내 기준 '까슬거림'과 관련"

**`items[].relatedAxis`** (문자열, 선택)

위 규칙으로 추가한 항목이면 관련 축 코드(예: `ROUGHNESS`), 그 외에는 `null` (프로필 항목, `SAFE`, `DEFAULT` 판정)

**`items[].note`** (문자열, 선택)

`basis = PROFILE`이고 `verdict`가 `SAFE` 또는 `UNKNOWN`일 때만 아래 문구를 주고, 그 외에는 `null`. 안심이 "문제없음"이 아니라 "찾지 못함"인 경우를 구분해, 사용자가 근거 없이 안심하지 않게 함

**확인 불가 (`verdict = UNKNOWN`)**

프로필 항목이 탐지되지 않았을 때, 찾을 정보 자체를 읽지 못했으면 `SAFE`가 아니라 `UNKNOWN`으로 둠. 탐지된 항목은 항상 `CAUTION`임. `basis = DEFAULT`(축 항목)는 `UNKNOWN`을 쓰지 않음

| 항목 종류 | 상황 (탐지되지 않았을 때) | `source = URL` | `source = CAPTURE` |
|---|---|---|---|
| `MATERIAL` | `product.materials`에 소재가 있음 | `SAFE`, "이 옷의 소재 구성에 {소재 이름}이(가) 없어요" | 같음 |
| `MATERIAL` | `product.materials`가 비어 있음(`code`가 `null`인 소재도 없음) | `UNKNOWN`, "소재 정보를 찾지 못했어요" | 같음 |
| `STRUCTURE` | 링크 검사는 수집한 리뷰가 1개 이상 / 캡처에 없음 | `SAFE`, "상품 정보와 리뷰에서 관련 내용을 찾지 못했어요" | `UNKNOWN`, "캡처에서 관련 내용을 찾지 못했어요" |
| `SENSATION` | 링크 검사는 수집한 리뷰가 1개 이상 / 캡처에 없음 | `SAFE`, "리뷰에서 관련 언급을 찾지 못했어요" | `UNKNOWN`, "캡처에서 관련 언급을 찾지 못했어요" |
| `STRUCTURE`, `SENSATION` | 링크 검사인데 수집한 리뷰가 0개 (`summary.reviewCount = 0`) | `UNKNOWN`, "리뷰가 없어 확인하지 못했어요" | (캡처는 리뷰 개수가 없음) |

- `UNKNOWN` 항목의 `evidences`는 빈 배열, `relatedAxis`는 `null`
- `MATERIAL`의 `SAFE` 문구: `{소재 이름}`은 그 항목의 `label`(`codes.md` 1-1, 예: 울, 아크릴). 조사 "이/가"는 이름의 마지막 글자에 받침이 있으면 "이", 없으면 "가" (아크릴**이**, 나일론**이**, 울**이**, 폴리에스터**가**). `MATERIAL`의 `SAFE`도 `note`가 있음(`null`이 아님)
- 링크 검사에서 리뷰가 0개여도 `MATERIAL` 항목은 위 표대로 소재를 읽었는지로만 판정함
- 이 변경(`UNKNOWN`, `unknownCount`)과 `sharedReviews.preview` 제거는 **FE와 같은 날 머지함**
- 개수: `safeCount`(안심), `cautionCount`(주의)에 넣지 않고 `unknownCount`로 따로 셈. 화면의 "안심 n개 / 주의 n개"는 그대로이고, `unknownCount`가 0보다 크면 "확인 불가 n개"를 더해 보여 줌
- 관련 주의(`relatedAxis`): 영향 없음. 관련 주의는 이번 검사에서 **탐지된** 코드만 추가하는 규칙이라 탐지되지 않은 `UNKNOWN` 항목과 겹치지 않음
- 게이지: `axisScores`는 영향 없음. `highlightAxes`는 프로필 기준이라 `UNKNOWN` 항목의 축도 그대로 들어감. 항목별 점수는 API에 없음
- 이미 저장된 기록은 바뀌지 않음. 다시 검사하면(1-2) 새 규칙으로 만들어짐

캡처 검사 응답의 일부 예 (소재를 못 읽고 리뷰 언급을 못 찾은 경우):

```json
{
  "source": "CAPTURE",
  "summary": { "basis": "PROFILE", "safeCount": 0, "cautionCount": 1, "unknownCount": 2, "reviewCount": null },
  "items": [
    { "code": "NECK_TAG", "label": "제품 태그", "verdict": "CAUTION", "evidences": [{ "source": "PRODUCT", "text": "목 뒤 봉제 라벨" }], "note": null, "relatedAxis": null },
    { "code": "WOOL", "label": "울", "verdict": "UNKNOWN", "evidences": [], "note": "소재 정보를 찾지 못했어요", "relatedAxis": null },
    { "code": "STATIC", "label": "정전기 나는 소재", "verdict": "UNKNOWN", "evidences": [], "note": "캡처에서 관련 언급을 찾지 못했어요", "relatedAxis": null }
  ]
}
```

**`product.name` 결정 규칙**

링크 검사는 수집한 상품명을 씀. 캡처 검사는 요청의 `productName`(1-3)이 있으면 그것을 쓰고, 없으면 아래 순서를 따름

1. AI의 `productName`(2-2)
2. 없으면 `가장 비율 높은 소재의 label` + (소재가 2개 이상이면 ` 혼방`) + ` ` + `category`. `category`가 없으면 `옷`
   - `code`가 `null`인 소재도 포함해서 고르고 셈
   - 비율이 있는 소재를 우선함. 모두 비율이 없으면 먼저 적힌 소재를 씀
   - 비율이 같으면 AI가 먼저 준 소재(표기 순서)를 씀
3. 소재도 없으면 `null` (FE가 대체 문구 "이름을 확인하지 못한 상품"을 보여 줌)

예: `폴리에스터 혼방 니트`, `울 니트`, `폴리에스터 혼방 옷`, 면 100% → `면 니트`, 면 80% + 폴리에스터 20% → `면 혼방 니트`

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
      "unknownCount": 0,
      "purchased": true,
      "wearReviewed": false,
      "createdAt": "2026-12-10T14:30:00"
    }
  ]
}
```
- 최신순 정렬 (`createdAt` 기준. 덮어쓴 기록은 다시 검사한 시각, 1-2)
- `unknownCount`: 확인 불가 항목 수 (1-4). `purchased`는 후기를 남기면 `true`가 됨 (1-6, 1-7)
- `wearReviewed = false`인 기록에서 바로 후기를 쓸 수 있음 (구매 표시를 먼저 할 필요가 없음)

**`DELETE /api/inspections/{id}`** — 본문 없음. 기록 하나 삭제
- 응답: `204`
- 내 기록만 삭제할 수 있음. 남의 기록이거나 없는 `id`면 `404 NOT_FOUND` (존재 여부를 드러내지 않음)
- 완전히 삭제하며 되돌릴 수 없음. 그 기록의 구매 표시와 착용 후기도 함께 지워져 내 착용 기록(1-9)에서도 사라짐
- 공유한 후기였으면 후기 탭(1-10)과 옷별 모아 보기(1-11)에서도 사라짐
- 그 후기 때문에 올라간 프로필 weight(F-18)는 되돌리지 않음
- 프로필 제안 횟수(1-7)는 남아 있는 기록으로 셈. 그래서 삭제한 뒤에는 이미 받았던 제안이 같은 횟수에서 다시 나올 수 있음
- 상품 분석 캐시는 지우지 않음. 같은 상품을 다시 검사할 수 있음

### 1-6. 구매 표시 (F-16) — 더 이상 쓰지 않음

**`POST /api/inspections/{id}/purchase`** — 본문 없음
- 응답: `204`
- 사용자가 "구매했어요"를 누르는 단계는 없어짐. **후기를 남기면(1-7) 자동으로 `purchased = true`가 됨**. FE는 이 API를 호출하지 않음
- 호환을 위해 BE에 당분간 남겨 두며 동작은 그대로임. 없앨 때는 FE가 호출을 끊은 뒤 이 문서를 먼저 고쳐 별도로 제거함
- 응답의 `purchased` 필드(1-4, 1-5)는 그대로 둠. 후기가 있는 검사는 항상 `true`
- 며칠 뒤 후기 알림은 만들지 않음 (구매 표시가 없어서 알림 대상을 정할 수 없음)

### 1-7. 착용 후기 (F-17~F-19)

**`POST /api/inspections/{id}/wear-review`**

- 요청·응답 형식이 이전과 호환되지 않으므로 **BE와 FE는 같은 날 머지함**. 예전에 저장한 후기는 codes.md 4-4대로 옮김
- `memo`가 공개 후기 글 **`content`로 바뀌었고** 이전과 호환되지 않으므로 BE와 FE는 같은 날 머지함. 예전에 저장한 `memo`는 `content`로 그대로 옮김 (모두 공유가 꺼져 있어, 사용자가 공유를 켜기 전에는 공개되지 않음)
- 검사 기록에서 바로 후기를 쓸 수 있음. 후기를 저장하면 그 검사는 자동으로 구매 완료(`purchased = true`, 1-6)가 됨

```json
{
  "feeling": "UNCOMFORTABLE",
  "discomforts": ["PRICKLY_TEXTURE", "NECK_TAG"],
  "otherText": "소매 끝 실밥이 계속 닿아요",
  "bodyParts": ["NECK"],
  "content": "목 뒤가 따가워서 오래 못 입었어요",
  "rating": 2
}
```
```json
{ "feeling": "COMFORTABLE", "content": "하루 종일 편했어요", "rating": 5 }
```

| 필드 | 타입 | 필수 | 설명 |
|---|---|---|---|
| `feeling` | string | O | `COMFORTABLE` 또는 `UNCOMFORTABLE` (codes.md 4-1) |
| `discomforts` | string[] | X | 불편 항목 (codes.md 4-2). `UNCOMFORTABLE`일 때만. 같은 값은 한 번만 남김 |
| `otherText` | string | X | "그 외" 직접 입력. `UNCOMFORTABLE`일 때만. 앞뒤 공백을 자르고 100자 이하. 빈 글이면 안 보낸 것으로 봄 |
| `bodyParts` | string[] | X | 불편 부위 (codes.md 4-3). `UNCOMFORTABLE`일 때만 |
| `content` | string | X | 후기 글. `COMFORTABLE`, `UNCOMFORTABLE` 모두 쓸 수 있음. 앞뒤 공백을 자르고 최대 500자. 빈 글이면 안 보낸 것으로 봄. 분류하지 않으며, **공유를 켜면 다른 사람에게 그대로 보임** |
| `rating` | integer | X | 1~5 |
| `shared` | boolean | X | 후기 공유. 안 보내면 `false` (아래 "후기 공유") |

- `UNCOMFORTABLE`이면 `discomforts`와 `otherText` 중 하나는 있어야 함. 세부 코드 없이 `otherText`만 있어도 됨
- 다음은 `400 INVALID_INPUT`
  - `feeling`이 없음
  - `COMFORTABLE`인데 `discomforts`, `otherText`, `bodyParts` 중 하나라도 값이 있음 (빈 배열과 `null`은 괜찮음)
  - `UNCOMFORTABLE`인데 `discomforts`가 비어 있고 `otherText`도 없음
  - `discomforts`에 `MATERIAL` 코드나 없는 코드가 있음
  - `otherText`나 `content`가 길이를 넘음, `rating`이 1~5가 아님
- 같은 검사에 후기를 두 번 보내면 `400 INVALID_INPUT` (`message`: "이미 후기를 남긴 검사예요")

**`otherText` 분류 (`otherCode`)**
- `otherText`가 있으면 BE가 AI 분석 서비스(2-4)로 분류해 `otherCode`에 저장함. 맞는 코드가 없으면 `null`
- AI 호출이 실패하거나 시간을 넘겨도 후기는 저장하고 `otherCode`만 `null`로 둠. 나중에 다시 분류하지 않음
- 요청에 `otherCode`를 보내도 쓰지 않음
- `otherText`는 개인적인 내용일 수 있음. 로그에 남기지 않고, 분류와 본인의 후기 조회 말고는 쓰지 않음

- 응답: `201`
```json
{
  "profileSuggestions": [
    { "code": "ACRYLIC", "label": "아크릴", "reason": "아크릴이 들어간 옷에서 불편 기록이 3번 있었어요" }
  ]
}
```
- `reason`은 항목 종류에 따라 아래 문구를 씀. `N`은 아래 "프로필 추가 제안"에서 센 수

| 항목 종류 | 문구 | 예 |
|---|---|---|
| `MATERIAL` | `{label}이/가 들어간 옷에서 불편 기록이 N번 있었어요` (받침이 있으면 "이", 없으면 "가") | 아크릴이 들어간 옷에서 불편 기록이 3번 있었어요 |
| `STRUCTURE`, `SENSATION` | `'{label}' 때문에 불편했던 기록이 N번 있었어요` | '제품 태그' 때문에 불편했던 기록이 3번 있었어요 |

- "불편 기록"은 `feeling = UNCOMFORTABLE`인 후기임. **고른 코드**는 그 후기의 `discomforts`와 `otherCode`를 합친 것

**weight 상향 (F-18)** — 불편 기록을 남기면 아래 프로필 항목의 weight를 +0.5 올림. 한 후기에서 항목마다 한 번만

| 항목 종류 | 올리는 대상 |
|---|---|
| `STRUCTURE`, `SENSATION` | 프로필에 있고 이번 후기에서 고른 코드 (그 검사의 판정과 상관없음) |
| `MATERIAL` | 그 검사 결과에서 `CAUTION`인 프로필 항목 (`basis = PROFILE`일 때) |

**프로필 추가 제안 (F-19)**

| 항목 종류 | `N`으로 세는 것 | 이번에 제안할 수 있는 코드 |
|---|---|---|
| `STRUCTURE`, `SENSATION` | 그 코드를 고른 불편 기록 수 | 이번 후기에서 고른 코드 |
| `MATERIAL` | 그 소재가 탐지된 검사의 불편 기록 수 | 이번 검사에서 탐지된 소재 |

- 지금 프로필에 있는 코드는 제안하지 않음
- `N`이 3의 배수(3, 6, 9…)가 될 때만 제안함
- 횟수는 남아 있는 후기로 셈. 예전에 저장한 후기도 옮긴 값(codes.md 4-4)으로 같은 규칙에 따라 셈. 이미 올라간 weight는 다시 계산하지 않음
- `profileSuggestions`가 있으면 FE는 "프로필에 추가할까요?" 팝업을 보여 줌 (F-19)
- 사용자가 수락하면 FE는 `PUT /api/profile`로 항목을 추가해 저장함 (1-1처럼 모든 필드를 보냄)

**후기 공유 (F-25)**

- 공유할 수 있는 조건: 로그인 사용자이고, 링크 검사(`source = URL`)의 후기
- 게스트가 `shared: true`를 보내면 `401 UNAUTHORIZED`, 캡처 검사의 후기에 보내면 `400 INVALID_INPUT` (`message`: "캡처로 검사한 옷은 공유할 수 없어요"). 이때 후기는 저장하지 않음
- 조회 응답(1-4 `wearReview`, 1-9)의 `shared`는 지금 공유 중인지, `shareable`은 지금 사용자가 공유를 켤 수 있는지(위 조건)를 뜻함
- 게스트가 남긴 후기는 가입하면 계정에 이어지며 `shared = false`임. 가입한 뒤 켤 수 있음
- 공개 범위는 `spec.md` "공유 후기가 보이는 범위"를 따름. 공유하면 닉네임, 별점, `content`, 불편 항목, 불편 부위가 보이고 `otherText`는 보이지 않음

**`PUT /api/inspections/{id}/wear-review/shared`** — 작성한 후기의 공유를 켜고 끔
```json
{ "shared": true }
```
- 응답: `200` + 같은 형식
- `shared`가 없으면 `400 INVALID_INPUT`. 내 후기가 아니거나 후기가 없으면 `404 NOT_FOUND`
- 켤 때의 조건과 에러는 위와 같음. 끄는 것은 언제든 할 수 있음

### 1-8. 회원가입·로그인

이메일 인증, 비밀번호 찾기, 리프레시 토큰은 이번에 만들지 않음

**`POST /api/auth/signup`**
```json
{ "nickname": "잇슈", "email": "user@example.com", "password": "example1234" }
```
- 응답: `201`
```json
{ "accessToken": "<JWT>", "user": { "nickname": "잇슈", "email": "user@example.com" } }
```
- 요청에 `X-Guest-Id`가 함께 오면 그 게스트의 프로필과 검사 기록을 새 계정에 이어 붙임
- 비밀번호 확인 입력은 FE에서만 비교하고 서버로 보내지 않음
- 이어 붙인 게스트 ID는 계정과 끊음 (0-2)

**`POST /api/auth/login`**
```json
{ "email": "user@example.com", "password": "example1234" }
```
- 응답: `200` + 가입 응답과 같은 형식
- 로그인할 때는 게스트 데이터를 합치지 않음 (가입할 때만 이어 붙임)

**`GET /api/me`** (토큰 필요)
- 응답: `200`
```json
{ "nickname": "잇슈", "email": "user@example.com" }
```
- 홈의 "안녕하세요 ○○님"에 씀

**`PUT /api/me`** (토큰 필요) — 닉네임 변경. 마이페이지에서 씀
```json
{ "nickname": "새닉네임" }
```
- 응답: `200` + `GET /api/me`와 같은 형식
- 규칙은 가입 때와 같음 (아래 표). 틀리면 `400 INVALID_INPUT`
- 토큰이 없거나 만료·위조면 `401 UNAUTHORIZED`
- 다른 사람과 같은 닉네임도 쓸 수 있음

**검증 규칙**

| 필드 | 규칙 |
|---|---|
| `nickname` | 앞뒤 공백을 자르고 2~10자 |
| `email` | 형식 검사, 최대 254자. 소문자로 바꿔 저장하고, 이미 있으면 거절 |
| `password` | 8자 이상 64자 이하(UTF-8로 72바이트 이하), 영문과 숫자를 모두 포함 |

- 비밀번호는 BCrypt로 암호화해서 저장함
- JWT 비밀키는 환경 변수로 관리하고 저장소에 올리지 않음

**오류**

| 상황 | 응답 | `message` |
|---|---|---|
| 형식이 틀림 | `400 INVALID_INPUT` | |
| 이미 가입된 이메일 | `409 EMAIL_DUPLICATED` | 이미 가입된 이메일이에요 |
| 로그인 실패 | `401 INVALID_CREDENTIALS` | 이메일 또는 비밀번호가 맞지 않아요 |
| 토큰이 꼭 필요한 API(`GET /api/me`, `PUT /api/me`)에서 토큰이 없거나 만료·위조 | `401 UNAUTHORIZED` | |

- 로그인 실패는 이메일이 없는 경우와 비밀번호가 틀린 경우를 구분하지 않음

### 1-9. 내 착용 기록 (F-17)

**`GET /api/wear-reviews`**

로그인한 사용자(또는 게스트, 0-2)가 남긴 착용 후기 전체를 줌. 마이페이지 "내 착용 기록"용

```json
{
  "reviews": [
    {
      "inspectionId": 15,
      "productName": "울 혼방 라운드 니트",
      "imageUrl": "https://example.com/img.jpg",
      "feeling": "UNCOMFORTABLE",
      "discomforts": ["PRICKLY_TEXTURE"],
      "otherText": "소매 끝 실밥이 계속 닿아요",
      "otherCode": "THICK_SEAM",
      "bodyParts": ["NECK"],
      "content": "목 뒤가 따가워서 오래 못 입었어요",
      "rating": 2,
      "createdAt": "2026-12-11T10:00:00"
    },
    {
      "inspectionId": 14,
      "productName": null,
      "imageUrl": null,
      "feeling": "COMFORTABLE",
      "discomforts": [],
      "otherText": null,
      "otherCode": null,
      "bodyParts": [],
      "content": "하루 종일 편했어요",
      "rating": 5,
      "createdAt": "2026-12-10T18:20:00"
    },
    {
      "inspectionId": 12,
      "productName": "케이블 니트",
      "imageUrl": "https://example.com/img2.jpg",
      "feeling": "UNCOMFORTABLE",
      "discomforts": ["PRICKLY_TEXTURE", "CUFF_TIGHT"],
      "otherText": null,
      "otherCode": null,
      "bodyParts": ["NECK", "ARM"],
      "content": "입자마자 벗음",
      "rating": null,
      "createdAt": "2026-12-09T09:10:00"
    }
  ]
}
```
- `reviews`: 후기를 남긴 시각(`createdAt`) 최신순. `COMFORTABLE`(잘 입었어요) 후기도 포함
  - `feeling`, `discomforts`, `otherText`, `otherCode`, `bodyParts`, `content`, `rating`, `createdAt`의 값 규칙은 1-4의 `wearReview`와 같음 (`otherText`·`otherCode`·`content`·`rating`은 없으면 `null`, `discomforts`·`bodyParts`는 없으면 빈 배열)
  - `productName`, `imageUrl`은 그 검사의 값. 없으면 `null` (캡처 검사의 `imageUrl`은 `null`)
- 후기가 하나도 없으면 `{ "reviews": [] }`
- 페이지 나누기는 MVP에서 하지 않음
- 다른 사용자의 후기는 절대 포함하지 않음
- 1-5 검사 기록 목록은 바뀌지 않음
- 각 후기에 `shared`와 `shareable`(1-7 "후기 공유")도 있음

```json
{ "inspectionId": 15, "shared": true, "shareable": true }
```

**FE 참고**
- 마이페이지 "내 착용 기록" 카드: `reviews` 개수("후기 N개") + 전체 보기
- 전체 보기 화면: `reviews` 목록. 탭(전체 / 불편했던 옷 / 잘 맞았던 옷)과 탭 숫자는 `feeling`이 `COMFORTABLE`인지로 FE가 거르고 셈
- 목록의 한 줄을 누르면 결과지로 바로 가지 않고 후기 상세 창(만족도(`rating`)·느낌·불편 항목·직접 입력·부위·후기 글 전체)이 열리고, 거기서 "이 옷 결과지 보기"로 `GET /api/inspections/{inspectionId}` 화면으로 이동함
- 결과지 상품명 아래 "착용 후기 남김" 상태 줄의 "후기 보기"를 눌러도 같은 후기 상세 창이 열림 (1-4의 `wearReview` 사용)
- 후기 상세 창에서 공유를 켜고 끌 수 있음. `shareable = false`면 켜는 스위치를 쓰지 않음

### 1-10. 후기 탭 목록 (F-26, F-28)

**`GET /api/shared-reviews`** — 공유된 후기 전체. 게스트도 볼 수 있음

`GET /api/shared-reviews?page=1&similar=true&comfortable=true&garmentType=TOP,BOTTOM&material=WOOL,NYLON&excludeMyMaterials=true&minRating=4&q=니트`

| 쿼리 | 값 | 설명 (안 보내면 거르지 않음) |
|---|---|---|
| `page` | 1 이상 정수 (기본 1) | 한 번에 20개 |
| `similar` | `true`/`false` | 나와 비슷한 감각만 |
| `comfortable` | `true`/`false` | `true`면 잘 입었어요만 |
| `garmentType` | GarmentType, 쉼표로 여러 개 | 하나라도 맞으면 포함. `OTHER`는 분류하지 못한 상품(`null`)도 포함 |
| `material` | MaterialFilter(codes.md 8장), 쉼표로 여러 개 | 그 소재 중 하나라도 들어간 옷 |
| `excludeMyMaterials` | `true`/`false` | 내 프로필의 소재가 하나라도 들어간 옷과, **소재를 읽지 못한 옷**(`materials`가 빈 배열) 제외 |
| `minRating` | `3` 또는 `4` | 별점이 그 이상인 후기. 별점이 없는 후기는 빠짐 |
| `q` | 문자열 | 상품 이름 검색. 앞뒤 공백을 자르고, 공백으로 나눈 단어가 **모두** 상품 이름에 들어 있는 후기만 (대소문자 구분 안 함). 잘랐을 때 비어 있으면 안 보낸 것으로 봄. 이름이 `null`인 상품은 검색에 걸리지 않음 |

- 필터는 모두 함께 쓸 수 있고, 서로 다른 필터는 모두 만족해야 함
- 값이 위와 다르면 `400 INVALID_INPUT`. `q`는 잘랐을 때 50자를 넘으면 `400`
- 게스트이거나 프로필이 비어 있으면 `similar`는 쓰지 않고(보내도 무시) `similarAvailable`이 `false`임. `excludeMyMaterials`는 프로필에 소재가 있으면 게스트도 쓸 수 있음. 프로필에 소재가 없으면 아무것도 빼지 않음

```json
{
  "totalCount": 42,
  "page": 1,
  "hasNext": true,
  "similarAvailable": true,
  "reviews": [
    {
      "reviewId": 31,
      "nickname": "잇슈",
      "mine": false,
      "similarSense": true,
      "rating": 2,
      "feeling": "UNCOMFORTABLE",
      "discomforts": ["PRICKLY_TEXTURE"],
      "otherCode": "THICK_SEAM",
      "bodyParts": ["NECK"],
      "content": "목 뒤가 따가워서 오래 못 입었어요",
      "createdAt": "2026-12-11T10:00:00",
      "product": {
        "shop": "29CM",
        "productId": 123,
        "name": "울 혼방 라운드 니트",
        "url": "https://www.29cm.co.kr/products/123",
        "imageUrl": "https://example.com/img.jpg",
        "garmentType": "TOP",
        "materials": [{ "code": "WOOL", "label": "울", "percent": 30 }]
      }
    }
  ]
}
```
- 최신순 (후기를 남긴 시각). `totalCount`는 필터를 적용한 전체 개수
- `rating`, `otherCode`, `content`, `product.name`, `product.imageUrl`, `product.garmentType`은 없으면 `null`, `discomforts`, `bodyParts`, `product.materials`는 없으면 빈 배열
- `product.url`은 사용자가 넣은 링크가 아니라 **쇼핑몰 + 상품 번호로 만든 기본 링크**임 (붙은 값에 개인 정보가 섞이지 않게)
- `product.materials`의 형식은 1-4와 같음. 소재 필터와 `excludeMyMaterials`가 옷의 소재를 정하는 법은 `codes.md` 8장
- `content`는 작성자가 공유하기로 한 후기 글이라 그대로 나감. 응답에 `otherText`, 이메일, 작성자의 감각 프로필, 작성자의 검사 `inspectionId`는 없음
- `mine`: 내가 쓴 후기면 `true`
- `nickname`은 작성자의 **지금** 닉네임 (1-8에서 바꾸면 함께 바뀜)
- **FE 참고:** "내 기준으로 검사하기"는 `product.url`로 `POST /api/inspections`(1-2)를 부름

**나와 비슷한 감각 (F-26)** — `similarSense`
- 보는 사람과 쓴 사람의 감각 프로필에 같은 코드가 1개 이상이면 `true`. 둘 다 **지금** 프로필 기준
- 어떤 코드가 겹쳤는지는 주지 않음
- 내 후기, 게스트가 보는 경우, 프로필이 빈 경우는 `false`

### 1-11. 옷별 후기 모아 보기 (F-29)

**`GET /api/products/{shop}/{productId}/shared-reviews?page=1`** — 예: `/api/products/29CM/123/shared-reviews`

```json
{
  "summary": {
    "totalCount": 3,
    "comfortableCount": 1,
    "uncomfortableCount": 2,
    "topDiscomforts": [{ "code": "PRICKLY_TEXTURE", "count": 2 }, { "code": "NECK_TAG", "count": 1 }],
    "similarCount": 1
  },
  "page": 1,
  "hasNext": false,
  "similarAvailable": true,
  "reviews": []
}
```
- `reviews`: 그 상품의 공유 후기. 최신순, 20개씩. 형식은 1-10의 후기 카드
- `topDiscomforts`: 불편 후기에서 고른 항목(`discomforts` + `otherCode`)을 후기당 한 번씩 센 것. 많은 순(같으면 `codes.md` 순서)으로 3개까지
- `similarCount`: 나와 비슷한 감각인 **사람** 수(나는 제외). `similarAvailable`이 `false`면 `null`
- 공유 후기가 없는 상품은 `200`에 개수 0과 빈 배열
- `shop`이 `codes.md` 7장에 없거나 `productId`가 정수가 아니면 `400 INVALID_INPUT`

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
- 옷 상품 정보나 옷 후기가 아닌 캡처(식당 메뉴, 안내문 등)는 `400 INVALID_INPUT`. 칭찬만 있는 후기, 소재가 안 보이는 상품 화면은 정상 입력으로 받음
- 이미지가 5장을 넘거나 8MB를 넘거나 지원하지 않는 형식이거나 base64가 아니어도 `400 INVALID_INPUT`
- LLM 호출이 실패하거나 결과를 해석하지 못하면 `502 ANALYSIS_FAILED`
- 에러 본문은 0-3과 같은 `{ "code", "message" }` 형식
- 이미지가 있는 요청은 LLM 호출 제한 시간(30초, 재시도 1회)이 겹쳐 **최악의 경우 약 2분** 걸림 → BE의 AI 호출 제한 시간을 이보다 길게 둠

### 2-2. 분석 응답
```json
{
  "productName": "울 혼방 라운드 니트",
  "category": "니트",
  "materials": [
    { "code": "WOOL", "name": "울", "percent": 30 },
    { "code": "ACRYLIC", "name": "아크릴", "percent": 60 },
    { "code": null, "name": "면", "percent": 10 }
  ],
  "detected": [
    { "code": "WOOL", "source": "PRODUCT", "evidence": "울 30%" },
    { "code": "WOOL", "source": "REVIEW", "evidence": "입으면 목이 까슬해요" },
    { "code": "NECK_TAG", "source": "REVIEW", "evidence": "목 뒤 태그가 따가워서 잘랐어요" }
  ],
  "axisScores": { "ROUGHNESS": 4, "PRESSURE": 1, "WEIGHT": 2, "SEAM": 1, "TAG": 3, "HEAT": 2 }
}
```
- `productName`: 상품 이름이 분명하게 보일 때만 주고, 없으면 `null`. 설명 문장을 이름으로 쓰지 않음
- `category`(문자열, 선택): 글에 적힌 옷 종류(니트, 가디건, 티셔츠 등). 없으면 `null`
- `materials`: 읽은 소재를 전부 표기 순서대로 넣음. `name`은 소재 이름(예: 면). `codes.md`에 없는 소재는 `code`를 `null`로 줌
- `materials[].percent`: 비율이 적혀 있지 않으면 `null`. 비율이 없어도 `code`가 있는 소재는 `detected`에 넣음
- `code`는 반드시 `codes.md`의 TriggerCode만 사용 (모르는 코드는 버림. 단 `materials`는 위처럼 `code: null`로 남김)
- `detected`에는 `SENSATION` 코드와 새로 추가된 `STRUCTURE` 코드(`NECK_TIGHT`, `PATCH_TRIM`, `THICK_FABRIC`)도 올 수 있음
- 리뷰 한 문장이 여러 코드의 근거가 될 수 있음. 이때 같은 `evidence`를 코드마다 하나씩 넣음
- `evidence`는 **원문 그대로** (요약·수정 금지). 상품 정보는 해당 표기 그대로
- 같은 항목이 여러 근거로 나오면 `detected`에 여러 개 넣음
- 탐지된 게 없으면 `detected: []`
- `axisScores`는 6개 축 모두 포함, 0~5 정수

### 2-3. 상태 확인

**`GET /health`** → `{ "status": "ok" }`

### 2-4. 후기 직접 입력 분류 (F-17)

**`POST /classify-discomfort`**
```json
{ "text": "소매 끝 실밥이 계속 닿아요" }
```
- `text`: 착용 후기의 `otherText`(1-7). 앞뒤 공백을 자른 1~100자
- 응답: `200`
```json
{ "code": "THICK_SEAM" }
```
- `code`: 후기 불편 항목 16개(codes.md 4-2) 중 글에 가장 가까운 것 **하나**. 맞는 것이 없거나 애매하면 `null`. `MATERIAL` 코드는 주지 않음
- `text`가 비어 있거나 100자를 넘으면 `400 INVALID_INPUT`
- LLM 호출이 실패하거나 결과를 해석하지 못하면 `502 ANALYSIS_FAILED`
- LLM 키나 모델이 없으면(mock) `{ "code": null }`
- 시간 제한: AI의 LLM 호출은 8초, 재시도 없음. BE는 연결 3초, 응답 10초까지 기다리고 넘으면 `otherCode`를 `null`로 저장함
- `text`는 개인적인 내용일 수 있으므로 AI와 BE 모두 로그에 남기거나 저장해 두지 않음 (BE가 후기에 저장하는 것은 제외)

### 2-5. 옷 종류 분류 (F-27)

**`POST /classify-garment`**
```json
{ "name": "울 혼방 라운드 니트" }
```
- `name`: 상품 이름. 앞뒤 공백을 자른 1~200자 (넘으면 BE가 앞 200자만 보냄)
- 응답: `200`
```json
{ "garmentType": "TOP" }
```
- `garmentType`: codes.md 6장의 코드 하나. 옷이지만 위 종류에 없으면 `OTHER`, 이름만으로 알 수 없으면 `null`
- `name`이 비어 있거나 200자를 넘으면 `400 INVALID_INPUT`, 분류에 실패하면 `502 ANALYSIS_FAILED`
- LLM 키나 모델이 없으면(mock) `{ "garmentType": null }`
- 시간 제한: AI의 LLM 호출은 4초, 재시도 없음. BE는 연결 3초, 응답 5초까지 기다림
- BE는 **링크 검사 때** 그 상품의 옷 종류가 없으면 한 번 부름. 분류된 상품은 다시 부르지 않고, `null`이면 다음 링크 검사 때 다시 시도함
- 실패하거나 시간을 넘겨도 검사 결과는 그대로 줌
