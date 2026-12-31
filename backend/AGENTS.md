# Backend 작업 규칙

루트의 `AGENTS.md` 공통 규칙을 먼저 따름. **이 폴더(`/backend`)만 수정함.**

## 기술 스택
- Java 17, Spring Boot 3.x, Gradle
- Spring Data JPA, MySQL (로컬 개발은 Docker MySQL)
- springdoc-openapi (Swagger UI: `/swagger-ui`)
- 상품 페이지 수집: Jsoup (JS로 늦게 로드되는 리뷰는 해당 쇼핑몰의 리뷰 API 요청을 분석해 호출)
- AI 분석 서비스 호출: `RestClient` 또는 `WebClient`, 주소는 환경변수 `AI_BASE_URL`

## 담당 기능
| 기능 ID | 내용 |
|---|---|
| F-03, F-04 | 프로필 저장·조회 (빈 배열 = 건너뛰기) |
| F-06 | 상품 링크 수집 → AI 분석 호출 |
| F-05 | 캡처 이미지 수신 → AI 분석 호출 (OCR·분석은 AI 서비스가 함) |
| F-08, F-10 | 안심/주의 판정 |
| F-11 | 주의 항목 정렬 (내부 weight) |
| F-15~F-19 | 검사 기록, 구매 표시, 착용 후기, weight 상향, 프로필 추가 제안 |
| F-24 | 게스트 사용자 (`X-Guest-Id` 헤더), 회원가입·로그인, 닉네임 변경 |
| F-25~F-29 | 후기 공유, 나와 비슷한 감각, 옷 종류, 후기 탭, 옷별 모아 보기 |

## 판정 규칙 (F-08, F-10)
1. AI 분석 응답의 `detected`를 `code`별로 묶음
2. 프로필에 항목이 있으면 (`basis = PROFILE`)
   - 프로필의 각 항목마다: `detected`에 같은 `code`가 있으면 `CAUTION`, 없으면 `SAFE`
   - `evidences`에는 해당 `code`의 근거를 모두 넣음
3. 프로필이 비어 있으면 (`basis = DEFAULT`)
   - 6개 축마다: `axisScores` 값이 3 이상이면 `CAUTION`, 아니면 `SAFE`
   - 근거는 그 축과 관련된 `detected` 항목의 근거를 넣음 (관련 축은 `codes.md` 참고)
4. `items` 정렬: 프로필 `CAUTION`(weight 큰 순 → 같으면 `codes.md` 순서) → 관련 `CAUTION`(`codes.md` 순서) → `SAFE`
5. `highlightAxes`: 프로필 항목들의 관련 축을 중복 없이 모음 (관련 주의 항목의 축은 넣지 않음)
6. 내 기준 축 관련 주의 (`PROFILE`일 때만): `highlightAxes` 중 점수가 3 이상인 축에 연결된 `STRUCTURE`·`SENSATION` 코드가 탐지됐고 프로필에 없으면 `CAUTION`으로 추가함. `MATERIAL`은 제외. `relatedAxis`에 관련 축을 담고, 착용 후기 weight는 올리지 않음

## weight 규칙 (F-11, F-18, F-19)
- 프로필 항목 기본 weight = 1.0 (사용자에게 노출하지 않음)
- 불편 후기(`UNCOMFORTABLE`)가 남으면 프로필 항목의 weight를 +0.5. 구조·감각은 그 후기에서 고른 코드, 소재는 그 검사에서 `CAUTION`이었던 것 (api.md 1-7)
- 프로필에 없는 항목은 3번마다 `profileSuggestions`로 제안함. 구조·감각은 고른 횟수, 소재는 탐지 횟수

## DB 테이블 (초안)
| 테이블 | 주요 컬럼 |
|---|---|
| `users` | id, guest_id(UUID, unique), nickname, email(unique), password_hash, custom_note, daily_impact, created_at (계정 정보는 게스트면 null) |
| `profile_triggers` | id, user_id, trigger_code, weight(default 1.0) |
| `inspections` | id, user_id, source, product_name, product_url, image_url, materials_json, axis_scores_json, basis, purchased, created_at |
| `inspection_items` | id, inspection_id, code, verdict, evidences_json, sort_order, related_axis |
| `wear_reviews` | id, inspection_id(unique), feeling, discomforts, other_text, other_code, body_parts, content, rating, shared(default false), created_at |
| `analysis_cache` | id, product_url(unique), analysis_json, created_at |
| `product_garments` | id, shop, product_no (둘이 unique), garment_type |

## 시연 안정성
- 같은 `product_url`은 `analysis_cache`에 저장한 분석 결과를 재사용함 (시연 상품은 미리 캐싱)
- 지원 쇼핑몰 도메인은 설정 파일(`application.yml`)로 관리함 (목록 조회 API는 없음)
- 지원하지 않는 도메인 → `UNSUPPORTED_SHOP`, 수집 실패 → `CRAWL_FAILED`

## 개발 순서
1. 프로젝트·DB 세팅, 게스트 식별, 프로필 API
2. **mock 검사 API**: AI 호출 없이 `docs/api.md` 1-4 예시 JSON을 그대로 돌려줌 → FE가 바로 붙일 수 있게 함
3. AI 분석 서비스도 처음엔 mock(고정 JSON)으로 두고 판정 로직(F-08, F-10) 구현
4. 지원 쇼핑몰 1곳 링크 수집 구현
5. 실제 AI 서비스 연동, 기록·후기 기능

## 결정 사항
위의 내용을 보충하는 결정임.

### 링크 수집 (F-06)
- 지원 쇼핑몰은 29CM. 도메인은 `application.yml`에서 관리하며, 빈 목록이어도 서버가 정상 동작해야 함
- 상품 페이지는 JDK `HttpClient` 기본 요청으로 받고 Jsoup은 파싱에만 씀
- 리뷰는 리뷰 API(`review-api.29cm.co.kr/api/v4/reviews`)로 상품당 최대 100개까지 가져오고 본문(`contents`)만 씀. ID, 회원번호, 키·몸무게는 저장하지 않음
- 상품마다 소재 위치가 달라 상품명·설명·상품정보 표를 통째로 `productText`로 AI에 넘김. 소재가 없어도 리뷰로 분석을 진행함
- 같은 상품은 `analysis_cache`를 재사용해 쇼핑몰 요청을 최소화함
- 차단되면 우회하지 않고 `CRAWL_FAILED`로 응답해 캡처 검사로 안내함
- 입력한 주소로 직접 요청하지 않는 것이 원칙이고, 예외는 29CM 앱 공유 단축 링크(`https://29cm.onelink.me/...`, 호스트가 정확히 일치할 때만) 하나뿐임. GET을 1번만 보내고(리다이렉트 미추적, 재시도 없음, 5초) 3xx의 `Location`에서 상품번호만 꺼냄. 받지 못하거나 상품 링크가 아니면 `CRAWL_FAILED`. 검사 기록에는 단축 링크가 아니라 `https://www.29cm.co.kr/products/{번호}`를 저장하고, 로그에는 단축 링크와 `Location`(추적 파라미터)을 남기지 않음
- 알려진 미지원 쇼핑몰 목록(`shopName`)은 `KnownShops`에서만 관리하고, 바꿀 때는 `docs/codes.md` 7-1도 함께 고침

### 29CM 수집의 위험 (2026-12-04 확인)
- 차단 위험: Cloudflare를 쓰며 `curl` 기본 요청은 403이었음. Java 기본 요청은 통과했지만 언제든 막힐 수 있고, 배포 서버 IP에서는 확인하지 않음. 시연 상품은 반드시 미리 캐싱함
- 약관: 리뷰 API는 공개 문서가 없는 내부 API이며 이용약관은 검토하지 않음. 서비스화 전에 약관 검토나 제휴 확인이 필요함
- `robots.txt`는 `/products/`를 허용함 (리뷰 API 도메인에는 `robots.txt`가 없음)

### AI 분석 서비스 (F-07)
- 분석 응답은 링크 검사 60초, 이미지를 보내는 캡처 검사 150초까지 기다림. 실패하면 `ANALYSIS_FAILED`이며 BE는 재시도하지 않음
- 모르는 코드는 해당 항목만 버리고, 빠진 축 점수는 0, 범위를 벗어난 점수는 0~5로 맞춤
- AI에 보내는 리뷰는 본문뿐이며 작성자 정보는 보내지 않음
- 분석이 실패해도 수집한 내용은 `analysis_cache`에 남겨 다시 수집하지 않음
- AI 서비스에 LLM 키가 없으면 mock 응답이 오고 그대로 캐싱됨. 키를 설정한 뒤에는 `AI_CACHE_VERSION`을 바꿔 다시 분석함

### 캡처 검사 (F-05)
- 캡처 이미지는 저장하지 않음. AI 분석 서비스에 넘기면 끝
- 최대 5장, 장당 8MB, PNG/JPEG/WEBP만 받음. 형식은 파일 이름이 아니라 내용으로 확인하고, 어긋나면 AI를 부르지 않고 `INVALID_INPUT`
- 업로드한 파일은 디스크에 쓰지 않고 메모리에서만 다룸
- 이미지 형식·개수·용량 오류는 `INVALID_INPUT`(400)이고, 원인별 문구는 `CaptureImages`에서만 관리함. Spring이 업로드 크기로 거절하는 경우와 `images`가 없는 경우는 `GlobalExceptionHandler`가 같은 문구를 씀
- 캡처에서 글자를 못 읽었는지는 AI가 판단함(`400`). 백엔드는 읽은 결과가 비어 있어도 거절하지 않음 (칭찬만 있는 후기 캡처도 정상 검사)
- 이미지를 보낸 요청에 AI가 `400 INVALID_INPUT`을 주면 같은 안내의 `INVALID_INPUT`으로 응답함
- 캡처 검사의 `inspections.image_url`은 `null`
- AI의 `productName`이 40자를 넘거나 마침표로 끝나면 설명 문장으로 보고 이름으로 쓰지 않음 (`CaptureProductName`)
- 안심 항목의 안내 문구는 `SafeNotes`에서만 관리함
- 안심 소재 항목의 note는 "이 옷의 소재 구성에 {소재 이름}이(가) 없어요"이고 조사는 받침으로 정함. `note`는 저장하지 않고 응답할 때 만들므로 이미 저장된 기록에서도 새 문구로 보임 (판정은 그대로)

### 회원가입·로그인
- Spring Security 필터는 쓰지 않음. `CurrentUserArgumentResolver`에서 토큰과 `X-Guest-Id`를 처리함
- 가입하면 게스트 행을 그대로 계정으로 바꾸고 `guest_id`는 새 무작위 UUID로 덮어씀 (`ddl-auto`가 `NOT NULL`을 풀지 못함). 게스트 조회는 `email is null`인 행만 봄
- `JWT_SECRET`은 기본값을 두지 않음. 비밀번호, 토큰, 비밀키는 로그에 남기지 않음
- 요청 검증은 `AuthRules`에서 직접 함 (검증 애너테이션은 거절한 값을 예외 메시지에 남김)

### 프로필 (F-03)
- `PUT /api/profile`로 전체 교체할 때 기존 항목의 weight는 유지함
- 새로 추가된 항목은 1.0, 빠진 항목은 삭제함
- `customNote`, `dailyImpact`는 `users`에 저장만 하고 판정에는 쓰지 않음. `dailyImpact`는 정수만 받음
- `customNote`는 앞뒤 공백을 잘라 저장하고, 남는 글이 없으면 `null`. 200자 제한은 자른 뒤에 적용함

### 판정 (F-08)
- `basis = DEFAULT`의 근거는 `codes.md`의 "관련 축" 표를 역으로 써서, 축별로 관련 항목의 `detected` 근거를 모음
- `reviewCount`는 검사 시점의 수집 리뷰 수를 `inspections.review_count`에 저장함. `shopName`과 `items[].note`는 저장하지 않고 응답할 때 만듦

### 확인 불가 (UNKNOWN, 판정표는 api.md 1-4)
- 프로필 기준 검사에서만 씀. 소재를 못 읽은 소재 항목, 캡처의 구조·감각 항목, 리뷰 0개 링크 검사의 구조·감각 항목이 해당함. `DEFAULT`는 쓰지 않음
- 정렬은 주의 → 안심 → 확인 불가. 이미 저장된 기록은 그대로 두고 다시 검사하면 새 규칙을 적용함
- 후기 탭의 상품 이름 검색(`q`)은 공백으로 나눈 단어가 모두 들어 있어야 맞고 대소문자를 구분하지 않음. 50자를 넘으면 `INVALID_INPUT`

### 검사 기록 (F-15, F-16)
- 다른 사용자의 검사를 조회하면 `NOT_FOUND`
- 구매 표시는 `purchased` 플래그만 저장함. 착용 후기 알림은 FE가 기록 화면에서 처리함
- 같은 상품을 다시 링크 검사하면 구매 표시나 후기와 상관없이 같은 소유자의 가장 최근 기록을 덮어씀. 구매 표시, 후기, 공유 상태는 그대로이고 응답의 `wearReview`에 기존 후기가 담김 (api.md 1-2). 예전 규칙으로 쌓인 중복은 정리하지 않음(배포 DB는 새로 만들고 로컬은 recreate-demo.ps1로 정리). 저장된 `product_url`은 넣은 글자 그대로라 상품 번호로 비교함
- 덮어쓰기, 구매 표시, 삭제, 후기는 사용자 행을 잠가 차례로 처리함 (`ProfileService.lock`)
- 기록 삭제(api.md 1-5)는 후기까지 지우고, weight와 `analysis_cache`는 그대로 둠

### 착용 후기와 프로필 제안 (F-17, F-19)
- `wear_reviews.discomforts`, `wear_reviews.body_parts`는 JSON 문자열 컬럼으로 저장함
- 제안 횟수: 구조·감각 코드는 그 코드를 고른(`discomforts` + `other_code`) 불편 후기 수, 소재 코드는 그 소재가 탐지된 검사의 불편 후기 수
- 이 횟수가 3의 배수(3, 6, 9...)가 되는 순간에만 `profileSuggestions`에 넣음
- 거절 기록용 API나 컬럼은 만들지 않음
- 후기는 검사당 한 번. 후기를 저장하면 `purchased`가 자동으로 true가 됨 (구매 표시 API는 동작만 남겨 둠)
- `content`(예전 `memo`)는 앞뒤 공백을 잘라 저장하고 남는 글이 없으면 `null`. 500자 제한은 자른 뒤에 적용함
- 제안은 지금 프로필에 없는 코드 중, 구조·감각은 이번 후기에서 고른 것, 소재는 이번 검사에서 탐지된 것만 넣음
- `otherText` 분류(api.md 2-4)는 DB 잠금 밖에서 하고 실패하면 `other_code`만 null로 저장함. 직접 입력은 로그에 남기지 않고, 거절할 요청이면 AI에 보내지 않음

### 후기 공유와 커뮤니티 (F-25~F-29)
- 공개 응답은 `SharedReviewResponses`의 값만 내보냄. 후기 글(`content`)은 나가지만 직접 입력, 이메일, 감각 프로필, 작성자의 검사 ID는 담지 않음
- 상품은 저장된 링크에서 읽은 쇼핑몰+상품 번호로 구분하고, 공개하는 링크는 그 번호로 만든 기본 링크임
- 공유 후기 조회는 전부 읽어 메모리에서 거르고 나눔. MVP 규모 전제이며 후기가 많아지면 DB 조회로 바꿔야 함
- 옷 종류는 링크 검사 때 상품당 한 번 분류해 `product_garments`에 저장함. 실패해도 검사는 정상이고 다음 링크 검사 때 다시 부름
- 결과지의 `sharedReviews`는 저장하지 않고 응답할 때 계산함

### 탐지 결과 저장
- `inspection_items`는 판정 결과만 담으므로, AI가 탐지한 항목 전체를 검사마다 아래 테이블에 따로 저장함
- 프로필 항목 여부나 `basis`와 상관없이 `detected`의 모든 근거를 한 행씩 저장함

| 테이블 | 주요 컬럼 |
|---|---|
| `inspection_detections` | id, inspection_id, code(TriggerCode), source(EvidenceSource), evidence(원문, TEXT) |

- 횟수를 셀 때는 같은 검사에 같은 `code`가 여러 행이어도 1번으로 셈 (`inspection_id` 기준 중복 제거)
