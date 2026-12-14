# 백엔드 PR 계획

아래 순서대로 진행함. PR 번호는 그대로 두고, PR 8(실제 AI 연동)을 PR 7(캡처 검사)보다 먼저 함.

| PR | 브랜치 | 상태 |
|---|---|---|
| 1 | `chore/be-setup` | ✅ 완료 |
| 2 | `feat/F-24-common-codes` | ✅ 완료 |
| 3 | `feat/F-03-profile` | ✅ 완료 |
| 4 | `feat/F-07-inspection-mock` | ✅ 완료 |
| 5 | `feat/F-08-judge` | ✅ 완료 |
| 6 | `feat/F-06-link-crawl` | ✅ 완료 |
| 8 | `feat/F-07-ai-client` | ✅ 완료 |
| 7 | `feat/F-05-capture` | ✅ 완료 |
| 9 | `feat/F-15-history-purchase` | ✅ 완료 |
| - | `feat/F-24-design-codes` | ✅ 완료 |
| - | `fix/F-08-note-name-materials` | ✅ 완료 |
| 10 | `feat/F-17-wear-review` | ✅ 완료 |
| 12 | `feat/F-24-auth` | ✅ 완료 |
| 11 | `chore/be-demo-hardening` | 진행 중 |
| 13 | `feat/F-17-wear-review-list` | ✅ 완료 |
| 14 | `feat/F-15-history-overwrite-delete` | ✅ 완료 |
| 15 | `feat/F-17-wear-review-discomfort` | ✅ 완료 (FE와 같은 날 머지) |
| 16 | `feat/F-25-community` | ✅ 완료 (FE와 따로 머지 가능) |

## 1. [chore] 백엔드 프로젝트 세팅 — 완료
Spring Boot 3 / Java 17 / Gradle, Docker MySQL, application.yml, .env 처리, springdoc(`/swagger-ui`)

## 2. [F-24] 공통 코드·에러 처리·게스트 식별 — 완료
codes.md의 enum(TriggerCode와 관련 축 매핑, AxisCode, Verdict, JudgeBasis 등), ErrorCode와 `{code, message}` 응답을 처리하는 `@RestControllerAdvice`, 처음 보는 `X-Guest-Id`면 users 자동 생성

## 3. [F-03] 프로필 저장·조회 API — 완료
`GET/PUT /api/profile`, `profile_triggers` 테이블, 빈 배열 저장(건너뛰기). weight 유지 규칙은 결정 사항대로

## 4. [F-07] 검사 API mock — 완료
`POST /api/inspections`, `POST /api/inspections/capture`, `GET /api/inspections/{id}`가 api.md 1-4 예시 JSON을 그대로 반환. 머지되면 FE에 알림

## 5. [F-08] 안심/주의 판정 로직 — 완료
AI mock(`AiClient` 인터페이스)에 연결해 mock 검사 API 교체. `detected`를 `code`별로 묶기, `PROFILE`/`DEFAULT` 분기, `items` 정렬(`CAUTION` 먼저 → weight 큰 순 → codes.md 순서), `highlightAxes`(순서는 codes.md의 축 순서)·`summary`, `inspections`·`inspection_items`·`inspection_detections` 저장, `GET /api/inspections/{id}`, 판정 로직 단위 테스트

## 6. [F-06] 상품 링크 수집 — 완료
지원 도메인 yml 관리, Jsoup 수집과 리뷰 API 호출, `UNSUPPORTED_SHOP` / `CRAWL_FAILED`, `analysis_cache`로 `product_url` 재사용, 시연 상품 미리 캐싱. 지원 쇼핑몰은 29CM

- 리뷰는 상품당 최대 100개, 본문만 사용. 차단되면 우회하지 않고 `CRAWL_FAILED`
- 시연 상품: 주의 2245061, 안심 3355094, 허리 밴딩 3445861, 예비 2803591 / 캡처 검사용 2752452(소재 텍스트 없음)
- 위험: Cloudflare 차단 가능성, 리뷰 API는 내부 API라 약관 검토 필요 (자세한 내용은 `AGENTS.md` 결정 사항)

## 8. [F-07] 실제 AI 서비스 연동 — 완료
`RestClient`로 `AI_BASE_URL`의 `/analyze`, `/health` 호출, timeout 설정, 실패 시 `ANALYSIS_FAILED`, 모르는 코드는 버림. mock을 실제 클라이언트로 교체

- 응답 대기 60초

## 7. [F-05] 캡처 검사 — 완료
multipart 이미지 최대 5장 검증, base64로 변환해 AI `/analyze` 호출, 이미지는 저장하지 않음

- 장당 8MB, PNG/JPEG/WEBP. 캡처 검사만 AI 응답을 150초까지 기다림
- [x] 캡처 읽기 실패 임시 기준을 없앰. 실제 AI로 확인하니 무관한 이미지는 상품명이 채워져 막지 못했고, 칭찬만 있는 후기 캡처만 거절했음. 글자를 못 읽으면 AI가 `400`을 줌
- [x] 옷과 무관한 이미지는 AI가 `400`을 줌 (#53). 안내 문구는 api.md 1-3을 따름 (#54)

## 9. [F-15] 검사 기록·구매 표시 — 완료
`GET /api/inspections`(최신순, `wearReviewed` 포함), `POST /api/inspections/{id}/purchase`(204)

## 디자인팀 합의 반영 (docs PR #30) — 완료
새 코드 9개와 `SENSATION` 유형, 라벨 변경, 프로필 `customNote`·`dailyImpact`, 결과의 `product.shopName`·`summary.reviewCount`·`items[].note`

- [ ] AI 쪽 코드표·프롬프트 작업이 끝나면 `AI_CACHE_VERSION`을 올림. 그 전에는 AI가 새 코드를 주지 않아 `SENSATION` 항목이 모두 `SAFE`로 나옴
- 착용 후기의 `rating`과 `feedbacks` 규칙(api.md 1-7)은 PR 10에서 함

## 안심 note·캡처 상품 이름·코드 없는 소재 (docs PR #33)
`items[].note`를 항목 종류와 검사 방식별 문구로, 캡처 상품 이름을 소재 조합까지, `materials`에 코드·비율 없는 소재 포함

- [ ] AI가 `materials`의 `name`·`code: null`·`percent: null`, `category`, `productName: null`을 주면 `AI_CACHE_VERSION`을 올림. 그 전에는 면처럼 코드에 없는 소재와 비율 없는 소재가 결과에 없음
- [ ] AI가 설명 문장을 `productName`으로 주지 않게 되면 40자·마침표 안전장치(`CaptureProductName`)를 지울지 정함

## 10. [F-17] 착용 후기·weight 상향·프로필 제안
`POST /api/inspections/{id}/wear-review`, 검사 기록의 `wearReviewed`를 실제 값으로 바꿈(PR 9에서는 항상 false), 불편 후기면 그 검사에서 `CAUTION`이었던 항목 weight +0.5, 프로필 추천은 결정 사항대로(3의 배수일 때만)

- 후기는 검사당 한 번, 메모는 500자, 제안 문구 규칙은 api.md 1-7 (docs PR #35)

## 12. [F-24] 회원가입·로그인 (PR 11보다 먼저 함)
`POST /api/auth/signup`, `POST /api/auth/login`, `GET /api/me`, JWT(7일)와 게스트 방식 함께 지원, 가입할 때 게스트 데이터 이어 붙이기 (api.md 0-2, 1-8)

## 13. [F-17] 내 착용 기록 (docs PR #72)
`GET /api/wear-reviews`: 내 착용 후기 전체를 후기 시각 최신순으로 줌 (api.md 1-9). 요약과 페이지 나누기는 없음. 검사 결과의 `wearReview`(docs PR #67)와 같은 값을 씀

## 14. [F-15] 재검사 덮어쓰기·기록 삭제 (docs PR #75)
같은 상품을 다시 링크 검사하면 구매 표시·후기가 없는 가장 최근 기록을 덮어쓰고, `DELETE /api/inspections/{id}`로 기록 하나를 지움 (api.md 1-2, 1-5). CORS에 `DELETE`를 추가함

## 15. [F-17] 착용 후기 불편 항목 선택·직접 입력 (docs PR #78)
`feedbacks`를 `feeling` + `discomforts` + `otherText`로 바꾸고 weight·제안 규칙을 바꿈 (api.md 1-7, 2-4). 예전 후기는 `scripts/migrate-wear-reviews.sql`로 옮김. AI의 `/classify-discomfort`가 없는 동안에는 `otherCode`가 `null`임

## 16. [F-25] 후기 공유와 커뮤니티 (docs PR #82)
- 닉네임 변경(F-24), 후기 공유, 비슷한 감각, 옷 종류, 후기 탭, 옷별 모아 보기, 결과지 후기 칸
- 옷 종류 분류(api.md 2-5)는 AI 엔드포인트가 올라와야 채워짐

## 11. [chore] 시연 안정화
시연 상품 캐시 seed, 에러 메시지·CORS 정리, Swagger와 api.md 일치 점검, 전체 흐름 통합 테스트

- [ ] 데모 계정을 미리 만듦. 비밀번호는 환경 변수로 받고 저장소에 올리지 않음
- [ ] 비율 없는 소재(예: "울 소재 니트")가 `CAUTION`으로 나오는지 확인. 판정은 AI의 `detected` 기준이므로 AI가 넣어 줘야 함
- 시연 리허설 후에는 `AI_CACHE_VERSION`을 올리지 않음. 다시 분석하면 같은 상품도 결과가 달라질 수 있음

### 데모 프로필 (확정)
- A안: `WOOL`, `PRICKLY_TEXTURE`, `NECK_TIGHT`
- `ai-6` 분석, 관련 주의 규칙(api.md 1-4) 적용 결과 (안심/주의)
  - 2245061: 0/5 (셋 + `ROUGH_TEXTURE`, `WARM_FABRIC`)
  - 3355094: 3/1 (`ROUGH_TEXTURE`)
  - 3445861: 3/0
  - 2803591: 1/3 (`WOOL`, `PRICKLY_TEXTURE`, `ROUGH_TEXTURE`)
  - 2752452: 1/4 (`WOOL`, `PRICKLY_TEXTURE`, `ROUGH_TEXTURE`, `WARM_FABRIC`)

### 분석 캐시와 대기 시간
- AI 대기 시간은 60초를 유지함 (`ai-4`에서 가장 오래 걸린 상품 20.4초)
- [x] `ai-4`의 오탐을 고치고 `ai-6`으로 시연 상품을 다시 분석함 (#53, #55)
- **AI 프롬프트는 이 버전으로 본선까지 고정**

### 본선 후 AI 개선 과제
본선까지는 AI 프롬프트를 고정하므로 지금 고치지 않음. A안과 프로필 없는 판정에는 영향이 없었음 (`ai-6` 기준)

- [ ] 2803591: "두께가 조금 더 얇았으면 좋겠어요"가 `THICK_FABRIC`으로 안 잡힘
- [ ] 2245061: "예민하신분들은 까끌거림때문에 안에 이너를…" 후기가 `ROUGH_TEXTURE`에서 빠짐
- [ ] 3355094: "너무 두껍지도 않지만 살짝 두꺼운편", "두께감있는 티셔츠"가 `THICK_FABRIC`으로 잡힘
