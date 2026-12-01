# 공통 코드 목록

FE, BE, AI가 모두 이 코드로 통신함. 화면에 보이는 한글은 `label`로만 쓰고, 저장·전송·비교는 항상 코드로 함.
코드를 추가하거나 바꿀 때는 이 파일을 먼저 수정하고 상대에게 공유함.

---

## 1. 체크 항목 (TriggerCode)

온보딩 체크 칩, AI 탐지 결과, 판정 항목에 공통으로 쓰임.

### 1-1. 소재 (type = `MATERIAL`)

| code | label | 관련 축 | 상품 정보 탐지 근거 | 리뷰 탐지 키워드 예시 |
|---|---|---|---|---|
| `WOOL` | 울 | ROUGHNESS, HEAT | 혼용률의 울·모·wool | 따가워요, 까슬해요, 간지러워요 |
| `ANGORA` | 앙고라 | ROUGHNESS | 혼용률의 앙고라·angora | 털이 날려요, 간지러워요 |
| `ACRYLIC` | 아크릴 | ROUGHNESS, HEAT | 혼용률의 아크릴·acrylic | 보풀, 정전기, 까끌해요 |
| `POLYESTER` | 폴리에스터 | HEAT | 혼용률의 폴리·polyester | 땀이 차요, 답답해요 |
| `NYLON` | 나일론 | ROUGHNESS, HEAT | 혼용률의 나일론·nylon | 사각거려요, 바스락거려요 |
| `LINEN` | 린넨 | ROUGHNESS | 혼용률의 린넨·마·linen | 뻣뻣해요, 까칠해요 |
| `SPANDEX` | 스판덱스 | PRESSURE | 혼용률의 스판·폴리우레탄·spandex | 조여요, 쫀쫀해요 |
| `BRUSHED` | 기모 | ROUGHNESS, HEAT | 상품명·설명의 기모 | 털빠짐, 더워요 |
| `RAYON` | 레이온 | HEAT | 혼용률의 레이온·비스코스·rayon | 달라붙어요, 축축해요 |

### 1-2. 구조·부위 (type = `STRUCTURE`)

| code | label | 관련 축 | 상품 정보 탐지 근거 | 리뷰 탐지 키워드 예시 |
|---|---|---|---|---|
| `NECK_TAG` | 목 뒤 태그 | TAG | 봉제 라벨 여부, 케어라벨 위치 | 목 뒤가 까슬해요, 태그 잘랐어요 |
| `THICK_SEAM` | 두꺼운 솔기 | SEAM | 오버록·쌈솔 등 봉제 방식 | 솔기가 두꺼워요, 안쪽 박음질이 거슬려요 |
| `WAIST_BAND` | 허리 고무줄 | PRESSURE | 밴딩·고무줄 허리 표기 | 허리가 조여요, 자국이 남아요 |
| `CUFF_TIGHT` | 소매 조임 | PRESSURE | 시보리·립 소매 표기 | 손목이 조여요 |
| `BACK_PRINT` | 프린트 뒷면 | ROUGHNESS | 프린팅·나염 표기 | 프린트 안쪽이 거슬려요, 뻣뻣해요 |
| `EMBELLISHMENT` | 큐빅·장식 | ROUGHNESS | 큐빅·비즈·스팽글 표기 | 장식이 긁혀요 |
| `HEAVY_FABRIC` | 무겁고 두꺼운 옷 | WEIGHT | 원단 중량·두께 표기, 헤비·두꺼운 | 무거워요, 두꺼워요 |

---

## 2. 감각 축 (AxisCode)

육각형 차트의 6개 축. 점수는 **0~5 정수** (0 = 자극 없음, 5 = 매우 강함).

| code | label |
|---|---|
| `ROUGHNESS` | 까슬거림 |
| `PRESSURE` | 압박 |
| `WEIGHT` | 무게 |
| `SEAM` | 솔기/봉제 |
| `TAG` | 태그/라벨 |
| `HEAT` | 열감(통기) |

---

## 3. 판정 관련

### 3-1. 판정 결과 (Verdict)

| code | label | 의미 |
|---|---|---|
| `SAFE` | 안심 | 해당 항목이 상품에서 탐지되지 않음 |
| `CAUTION` | 주의 | 해당 항목이 상품 정보 또는 리뷰에서 탐지됨 |

### 3-2. 판정 기준 (JudgeBasis)

| code | 의미 |
|---|---|
| `PROFILE` | 사용자가 체크한 항목 기준으로 판정함 |
| `DEFAULT` | 프로필이 비어 있어 6개 축 기준으로 판정함 (축 점수 3 이상이면 `CAUTION`) |

### 3-3. 근거 출처 (EvidenceSource)

| code | 의미 |
|---|---|
| `PRODUCT` | 상품 정보(혼용률, 상세 설명, 캡처 OCR)에서 찾음 |
| `REVIEW` | 리뷰 문장에서 찾음 |

### 3-4. 검사 입력 방식 (InspectionSource)

| code | 의미 |
|---|---|
| `URL` | 상품 링크 입력 (F-06) |
| `CAPTURE` | 캡처 업로드 (F-05) |

---

## 4. 착용 후기 (F-17)

### 4-1. 느낌 (WearFeedback)

| code | label |
|---|---|
| `TICKLISH` | 간지러웠음 |
| `PRICKLY` | 따가웠음 |
| `TIGHT` | 조였음 |
| `COMFORTABLE` | 잘 입음 |

### 4-2. 불편 부위 (BodyPart)

| code | label |
|---|---|
| `NECK` | 목 |
| `SHOULDER` | 어깨 |
| `CHEST` | 가슴·배 |
| `BACK` | 등 |
| `ARM` | 팔·소매 |
| `WAIST` | 허리 |
| `LEG` | 다리 |
| `OTHER` | 기타 |

---

## 5. 에러 코드 (ErrorCode)

| code | HTTP | 의미 |
|---|---|---|
| `INVALID_INPUT` | 400 | 요청 형식이 잘못됨 |
| `UNSUPPORTED_SHOP` | 400 | 링크 수집을 지원하지 않는 쇼핑몰 → 캡처 업로드 안내 |
| `NOT_FOUND` | 404 | 대상이 없음 |
| `CRAWL_FAILED` | 502 | 상품 페이지 수집 실패 → 캡처 업로드 안내 |
| `ANALYSIS_FAILED` | 502 | AI 분석 실패 |
