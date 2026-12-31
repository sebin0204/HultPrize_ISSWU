# 공통 코드 목록

FE, BE, AI가 모두 이 코드로 통신함. 화면에 보이는 한글은 `label`로만 쓰고, 저장·전송·비교는 항상 코드로 함.
코드를 추가하거나 바꿀 때는 이 파일을 먼저 수정하고 상대에게 공유함.

---

## 1. 체크 항목 (TriggerCode)

온보딩 체크 칩, AI 탐지 결과, 판정 항목에 공통으로 쓰임. `STRUCTURE`·`SENSATION` 코드는 착용 후기의 불편 항목에도 씀 (4-2).

- 코드 순서(정렬 기준)는 `MATERIAL` → `STRUCTURE` → `SENSATION` 표 순서를 따름
- 탐지 규칙: 리뷰 한 문장이 여러 코드의 근거가 될 수 있음 (예: 울 옷의 "따가워요" → `WOOL`과 `PRICKLY_TEXTURE` 둘 다). 놓치는 것보다 겹치는 게 안전함
- 탐지 규칙: 반대·부정 표현은 근거로 쓰지 않음 (예: "보풀이 거의 생기지 않아요", "너무 두껍지도 않지만")
- 탐지 규칙: 가능성 표현은 근거로 씀 (예: "민감하신 분들은 따가울 수도 있어요"). 놓치는 것보다 겹치는 게 안전함
- 탐지 규칙: 소재(`MATERIAL`) 코드는 상품 정보(혼용률·상품명·상세 설명)에 그 소재가 있을 때만 리뷰 근거를 붙임 (예: 기모 제품이 아닌 옷의 "털이 많이 빠져요"는 `BRUSHED` 근거가 아님). 촉감 자체는 `ROUGH_TEXTURE`, `PRICKLY_TEXTURE` 등 감각 코드로 잡음
- 탐지 규칙: 이 상품이 아닌 다른 옷이나 예전 구매 이야기는 근거로 쓰지 않음 (예: "작년에 옷이 두껍다고 해서 포기했는데"는 `THICK_FABRIC` 근거가 아님)

### 1-1. 소재 (type = `MATERIAL`)

| code | label | 관련 축 | 상품 정보 탐지 근거 | 리뷰 탐지 키워드 예시 |
|---|---|---|---|---|
| `WOOL` | 울 | ROUGHNESS, HEAT | 혼용률의 울·모·wool | 따가워요, 까슬해요, 간지러워요 |
| `ANGORA` | 앙고라 | ROUGHNESS | 혼용률의 앙고라·angora | 털이 날려요, 간지러워요 |
| `ACRYLIC` | 아크릴 | ROUGHNESS, HEAT | 혼용률의 아크릴·acrylic | 정전기, 까끌해요 |
| `POLYESTER` | 폴리에스터 | HEAT | 혼용률의 폴리·polyester | 땀이 차요, 답답해요 |
| `NYLON` | 나일론 | ROUGHNESS, HEAT | 혼용률의 나일론·nylon | 사각거려요, 바스락거려요 |
| `LINEN` | 린넨 | ROUGHNESS | 혼용률의 린넨·마·linen | 뻣뻣해요, 까칠해요 |
| `SPANDEX` | 스판덱스 | PRESSURE | 혼용률의 스판·폴리우레탄·spandex | 조여요, 쫀쫀해요 |
| `BRUSHED` | 기모 | ROUGHNESS, HEAT | 상품명·설명의 기모 | 털빠짐, 더워요 |
| `RAYON` | 레이온 | HEAT | 혼용률의 레이온·비스코스·rayon | 달라붙어요, 축축해요 |

### 1-2. 구조·부위 (type = `STRUCTURE`)

| code | label | 관련 축 | 상품 정보 탐지 근거 | 리뷰 탐지 키워드 예시 |
|---|---|---|---|---|
| `NECK_TAG` | 제품 태그 | TAG | 봉제 라벨 여부, 케어라벨 위치 | 목 뒤가 까슬해요, 태그 잘랐어요 |
| `THICK_SEAM` | 봉제선 | SEAM | 오버록·쌈솔 등 봉제 방식 | 솔기가 두꺼워요, 안쪽 박음질이 거슬려요 |
| `WAIST_BAND` | 허리 고무줄 | PRESSURE | 밴딩·고무줄 허리 표기 | 허리가 조여요, 자국이 남아요 |
| `CUFF_TIGHT` | 소매 조임 | PRESSURE | 시보리·립 소매 표기 | 손목이 조여요 |
| `NECK_TIGHT` | 넥라인 조임 | PRESSURE | 터틀넥, 폴라, 하이넥 | 목이 답답해요, 목 부분이 좁아요 |
| `BACK_PRINT` | 프린트 뒷면 | ROUGHNESS | 프린팅·나염 표기 | 프린트 안쪽이 거슬려요, 뻣뻣해요 |
| `EMBELLISHMENT` | 큐빅·단추 | ROUGHNESS | 큐빅·비즈·스팽글 표기 | 장식이 긁혀요 |
| `PATCH_TRIM` | 자수·와펜·레이스 | SEAM | 자수, 와펜, 패치, 레이스 표기 | 자수가 까끌해요, 와펜이 배겨요, 레이스가 따가워요 |
| `HEAVY_FABRIC` | 무거운 옷 | WEIGHT | 원단 중량 표기, 헤비 | 무거워요, 묵직해요, 고중량, 온스(oz) |
| `THICK_FABRIC` | 두꺼운 옷 | WEIGHT | 두께감 표의 두꺼움 | 두꺼워요 |

### 1-3. 감각 (type = `SENSATION`)

리뷰에서 주로 찾는 감각 항목임.

| code | label | 관련 축 | 상품 정보 탐지 근거 | 리뷰 탐지 키워드 예시 |
|---|---|---|---|---|
| `ROUGH_TEXTURE` | 거친 소재 | ROUGHNESS | - | 거칠어요, 까슬까슬해요, 투박해요 |
| `PRICKLY_TEXTURE` | 따가운 소재 | ROUGHNESS | - | 따가워요, 콕콕 찔러요, 가려워요 |
| `CHAFING` | 쓸림 | ROUGHNESS | - | 쓸려요, 살에 비벼져요, 겨드랑이가 쓸려요 |
| `STATIC` | 정전기 나는 소재 | ROUGHNESS | - (정전기 방지 문구는 탐지하지 않음) | 정전기 심해요, 찌릿해요 |
| `STIFF` | 뻣뻣한 소재 | ROUGHNESS | - | 뻣뻣해요, 빳빳해요, 딱딱해요 |
| `WARM_FABRIC` | 열감 | HEAT | 기모, 보온, 두께감 두꺼움 | 더워요, 땀 차요 |

---

## 2. 감각 축 (AxisCode)

감각 점수 게이지(5칸)의 6개 축. 점수는 **0~5 정수** (0 = 자극 없음, 5 = 매우 강함).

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
| `SAFE` | 안심 | 해당 항목이 상품 정보와 리뷰를 확인했는데 탐지되지 않음 |
| `CAUTION` | 주의 | 해당 항목이 상품 정보 또는 리뷰에서 탐지됨 |
| `UNKNOWN` | 확인 불가 | 항목을 판단할 정보를 읽지 못함 (소재 정보를 못 읽음, 캡처에서 관련 내용을 찾지 못함, 링크 검사인데 리뷰가 없음) |

- `SAFE`의 "탐지되지 않음"은 "문제없음"과 다름. 찾지 못한 경우는 `note`로 구분함 (api.md 1-4)
- `UNKNOWN`은 `basis = PROFILE`일 때만 나옴. 안심 개수와 주의 개수에 넣지 않고 따로 셈 (api.md 1-4)

### 3-2. 판정 기준 (JudgeBasis)

| code | 의미 |
|---|---|
| `PROFILE` | 사용자가 체크한 항목 기준으로 판정함. 내 기준 축 점수가 3 이상이면 그 축에서 탐지된 다른 `STRUCTURE`·`SENSATION` 코드도 `CAUTION`으로 추가함 (`MATERIAL`은 제외) (api.md 1-4) |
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

### 4-1. 느낌 (WearFeeling)

첫 질문. 둘 중 하나를 고름

| code | label |
|---|---|
| `COMFORTABLE` | 잘 입었어요 |
| `UNCOMFORTABLE` | 불편했어요 |

### 4-2. 불편 항목

`UNCOMFORTABLE`일 때 여러 개를 고름. 새 코드를 두지 않고 1장의 `STRUCTURE`·`SENSATION` TriggerCode를 그대로 씀. `MATERIAL` 코드는 쓰지 않음. label도 1장의 것을 씀

| 화면 묶음 | code |
|---|---|
| 촉감 | `ROUGH_TEXTURE`, `PRICKLY_TEXTURE`, `CHAFING`, `STATIC`, `STIFF` |
| 옷 구조 | `NECK_TAG`, `PATCH_TRIM`, `EMBELLISHMENT`, `BACK_PRINT`, `THICK_SEAM` |
| 무게·열감 | `HEAVY_FABRIC`, `THICK_FABRIC`, `WARM_FABRIC` |
| 압박감 | `NECK_TIGHT`, `CUFF_TIGHT`, `WAIST_BAND` |

- 직접 입력("그 외", `otherText`)을 AI가 분류한 `otherCode`도 위 16개 중 하나이거나 `null`임 (api.md 2-4)

### 4-3. 불편 부위 (BodyPart)

`UNCOMFORTABLE`일 때만 고름

| code | label |
|---|---|
| `NECK` | 넥 라인 |
| `SHOULDER` | 어깨 |
| `CHEST` | 가슴·배 |
| `BACK` | 등 |
| `ARM` | 팔·소매 |
| `WAIST` | 허리 라인 |
| `LEG` | 다리 |
| `OTHER` | 기타 |

- 불편 부위 "없음"은 코드 없이 빈 배열로 보냄

### 4-4. 예전 후기 옮기기

예전 느낌 코드(`feedbacks`)로 저장된 후기는 아래 표대로 한 번 옮김. `memo`(지금의 `content`), `rating`, 남긴 시각은 그대로 둠

| 예전 값 | `feeling` | `discomforts` | `bodyParts` |
|---|---|---|---|
| `PRICKLY` | `UNCOMFORTABLE` | `PRICKLY_TEXTURE` | 그대로 |
| `TICKLISH` | `UNCOMFORTABLE` | `PRICKLY_TEXTURE` | 그대로 |
| `TIGHT` (부위에 `NECK`) | `UNCOMFORTABLE` | `NECK_TIGHT` | 그대로 |
| `TIGHT` (부위에 `ARM`) | `UNCOMFORTABLE` | `CUFF_TIGHT` | 그대로 |
| `TIGHT` (부위에 `WAIST`) | `UNCOMFORTABLE` | `WAIST_BAND` | 그대로 |
| `COMFORTABLE` | `COMFORTABLE` | 빈 배열 | 빈 배열로 비움 |

- 한 후기에 값이 여러 개면 새 항목을 모두 합치고 같은 것은 한 번만 남김. `TIGHT`의 부위가 여러 개면 해당하는 항목을 모두 넣음
- `otherText`, `otherCode`는 `null`
- 옮기는 스크립트는 **표에 없는 값을 하나라도 만나면 아무것도 바꾸지 않고 멈춰서 알려 줌** (어느 검사의 어떤 값인지). 표에 없는 값: 모르는 느낌 코드, `TIGHT`인데 부위가 없거나 `NECK`·`ARM`·`WAIST` 밖의 부위가 있는 것, `COMFORTABLE`이 다른 느낌과 같이 있는 것

---

## 5. 에러 코드 (ErrorCode)

| code | HTTP | 의미 |
|---|---|---|
| `INVALID_INPUT` | 400 | 요청 형식이 잘못됨 |
| `UNSUPPORTED_SHOP` | 400 | 링크 수집을 지원하지 않는 쇼핑몰 → 캡처 업로드 안내. 알려진 쇼핑몰이면 응답에 `shopName`을 담음 (7-1) |
| `NOT_FOUND` | 404 | 대상이 없음 |
| `CRAWL_FAILED` | 502 | 상품 페이지 수집 실패 → 캡처 업로드 안내 |
| `ANALYSIS_FAILED` | 502 | AI 분석 실패 |
| `EMAIL_DUPLICATED` | 409 | 이미 가입된 이메일 |
| `INVALID_CREDENTIALS` | 401 | 로그인 실패 (이메일 또는 비밀번호가 맞지 않음) |
| `UNAUTHORIZED` | 401 | 토큰이 없거나 만료·위조됨 → 로그인 화면 안내 |

---

## 6. 옷 종류 (GarmentType)

상품 이름으로 AI가 분류함 (api.md 2-5). 분류하지 못했으면 `null`이며, 후기 탭 필터에서는 `OTHER`(기타)로 봄

| code | label |
|---|---|
| `TOP` | 상의 |
| `BOTTOM` | 하의 |
| `DRESS` | 원피스 |
| `OUTER` | 아우터 |
| `SOCKS` | 양말 |
| `HAT_GLOVE_SCARF` | 모자·장갑·목도리 |
| `OTHER` | 기타 |

- 위에 없는 옷(속옷, 수영복, 신발 등)은 `OTHER`
- 이 코드 교체는 **FE와 같은 날 머지함**
- 예전 코드로 저장된 상품은 BE가 한 번 옮김: `TSHIRT`, `KNIT`, `SHIRT_BLOUSE`, `SWEATSHIRT_HOODIE` → `TOP`, `PANTS`, `SKIRT` → `BOTTOM`, `DRESS`·`OUTER`·`OTHER`는 그대로

## 7. 쇼핑몰 (ShopCode)

상품은 **쇼핑몰 + 상품 번호**로 구분함. 링크에 붙은 값이 달라도 번호가 같으면 같은 상품임

| code | label |
|---|---|
| `29CM` | 29CM |

링크 검사를 지원하는 쇼핑몰은 29CM뿐임

### 7-1. 링크 검사를 지원하지 않는 쇼핑몰 (UNSUPPORTED_SHOP의 `shopName`)

`ShopCode`가 아님. 링크가 아래 쇼핑몰이면 `UNSUPPORTED_SHOP` 응답(api.md 0-3)의 `shopName`에 이름을 담아 FE가 안내 문구를 만들 수 있게 함. 상품 번호, 후기, 옷 종류 구분에는 쓰지 않음. 지원하지 않는 이유는 쇼핑몰마다 다름 (수집을 막거나, 리뷰를 읽을 수 없거나, 확인하지 못함). 그래서 문구에서 이유를 단정하지 않음

| shopName | 도메인 (정확히 일치하거나 그 하위 도메인) |
|---|---|
| 무신사 | `musinsa.com` |
| 에이블리 | `a-bly.com` |
| 지그재그 | `zigzag.kr` |
| 쿠팡 | `coupang.com` |
| W컨셉 | `wconcept.co.kr` |
| SSF샵 | `ssfshop.com` |
| LF몰 | `lfmall.co.kr` |
| 더한섬닷컴 | `thehandsome.com` |
| S.I.VILLAGE | `sivillage.com`, `shinsegaev.com` |
| 코오롱몰 | `kolonmall.com` |
| 스마트스토어 | `smartstore.naver.com` (`naver.com`의 다른 하위 도메인은 제외) |
| 브랜디 | `brandi.co.kr` |
| 4910 | `4910.kr` |
| 퀸잇 | `queenit.kr` |

- 목록에 없는 도메인은 `shopName`을 담지 않음
- 앱 공유 단축 링크(`*.onelink.me` 등)는 어느 쇼핑몰인지 알 수 없어 `shopName`을 담지 않음. 단 29CM 앱 공유 링크는 지원함
## 8. 후기 탭 소재 필터 (MaterialFilter)

후기 탭(api.md 1-10)의 소재 필터에만 쓰는 목록. 1장의 `MATERIAL` TriggerCode는 그대로이며, 이 목록은 감각 프로필에 저장하지 않고 안심/주의 판정에도 쓰지 않음

| code | label | 검사 결과의 소재를 맞추는 기준 |
|---|---|---|
| `COTTON` | 면 | `code`가 없고 이름이 `면`이거나 `순면`·`코튼`·`cotton`을 포함 |
| `LINEN` | 린넨 | `code` = `LINEN` |
| `POLYESTER` | 폴리에스터 | `code` = `POLYESTER` |
| `NYLON` | 나일론 | `code` = `NYLON`, 또는 `code`가 없고 이름이 `폴리아미드`·`polyamide`를 포함 |
| `RAYON` | 레이온 | `code` = `RAYON` |
| `WOOL` | 울 | `code` = `WOOL` |
| `CASHMERE` | 캐시미어 | `code`가 없고 이름이 `캐시미어`·`cashmere`를 포함 |
| `ACRYLIC` | 아크릴 | `code` = `ACRYLIC` |
| `SPANDEX` | 스판덱스 | `code` = `SPANDEX` |
| `ANGORA` | 앙고라 | `code` = `ANGORA` |
| `BRUSHED` | 기모 | `code` = `BRUSHED` |

**옷에 들어간 소재를 정하는 법**
- 검사 결과의 `materials`(1-4)와, 상품 정보에서 탐지한(`source = PRODUCT`) `MATERIAL` 코드를 합쳐서 봄 (기모처럼 `materials`에 없는 것이 있음). 리뷰에서만 탐지한 소재는 넣지 않음
- `materials`는 비율이 없어도(`percent: null`) 들어간 것으로 봄
- 영문 이름은 대소문자를 구분하지 않음
- 목록에 없는 소재(모달, 텐셀, 실크 등)는 필터로 고를 수 없음
