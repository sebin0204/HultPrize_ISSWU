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
| F-24 | 게스트 사용자 (`X-Guest-Id` 헤더) |

## 판정 규칙 (F-08, F-10)
1. AI 분석 응답의 `detected`를 `code`별로 묶음
2. 프로필에 항목이 있으면 (`basis = PROFILE`)
   - 프로필의 각 항목마다: `detected`에 같은 `code`가 있으면 `CAUTION`, 없으면 `SAFE`
   - `evidences`에는 해당 `code`의 근거를 모두 넣음
3. 프로필이 비어 있으면 (`basis = DEFAULT`)
   - 6개 축마다: `axisScores` 값이 3 이상이면 `CAUTION`, 아니면 `SAFE`
   - 근거는 그 축과 관련된 `detected` 항목의 근거를 넣음 (관련 축은 `codes.md` 참고)
4. `items` 정렬: `CAUTION` 먼저, 그 안에서는 weight 큰 순 → 같으면 `codes.md` 순서
5. `highlightAxes`: 프로필 항목들의 관련 축을 중복 없이 모음

## weight 규칙 (F-11, F-18, F-19)
- 프로필 항목 기본 weight = 1.0 (사용자에게 노출하지 않음)
- 착용 후기에서 `COMFORTABLE`이 아닌 느낌이 기록되면, 그 검사에서 `CAUTION`이었던 항목의 weight를 +0.5
- 프로필에 없는 항목이 불편 후기가 남은 검사에서 3번 이상 탐지되면 `profileSuggestions`로 제안함

## DB 테이블 (초안)
| 테이블 | 주요 컬럼 |
|---|---|
| `users` | id, guest_id(UUID, unique), created_at |
| `profile_triggers` | id, user_id, trigger_code, weight(default 1.0) |
| `inspections` | id, user_id, source, product_name, product_url, image_url, materials_json, axis_scores_json, basis, purchased, created_at |
| `inspection_items` | id, inspection_id, code, verdict, evidences_json, sort_order |
| `wear_reviews` | id, inspection_id, feedbacks, body_parts, memo, created_at |
| `analysis_cache` | id, product_url(unique), analysis_json, created_at |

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
