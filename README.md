# 안다 (Anda)

**옷이 고통이 아닌 취향이 되도록.** 감각이 예민한 사람이 옷을 사기 전에 불편할 수 있는 점을 확인하는 모바일 웹 서비스입니다.

쇼핑몰에는 태그, 솔기, 안감처럼 피부에 닿는 정보가 거의 없습니다. 안다는 상품 링크나 캡처를 받아 소재, 구조, 구매 리뷰를 분석하고, 사용자가 고른 기준에 따라 **안심**과 **주의**를 근거와 함께 보여 줍니다.

Hult Prize ISSWU팀 프로젝트 (2026.12, 본선 시연용 MVP)

<p>
  <img src="docs/images/onboarding.png" width="300" alt="불편한 소재를 고르는 온보딩 화면">
  <img src="docs/images/result.png" width="300" alt="감각 점수와 주의 항목을 보여 주는 결과 화면">
</p>

## 주요 기능

- **내 기준 고르기:** 불편한 소재와 구조를 고릅니다. 건너뛰면 일반 기준으로 판정합니다.
- **링크·캡처 검사:** 29CM 상품 링크를 넣거나 상품 정보와 리뷰 캡처를 올립니다.
- **결과 확인:** 까슬거림, 압박, 무게, 솔기/봉제, 태그/라벨, 열감의 6개 점수와 주의 항목별 근거를 봅니다.
- **기록과 후기:** 검사 기록을 저장하고 착용 후기를 남기거나 다른 사용자와 공유합니다.

## 구조

```mermaid
flowchart TD
    U["모바일 웹"] -->|HTTPS| C["Caddy<br/>프론트 정적 파일, API 연결"]
    C -->|/api| B["Spring Boot<br/>상품 수집, 안심/주의 판정, 계정·기록"]
    B --> D[("MySQL")]
    B --> A["FastAPI<br/>캡처·리뷰·소재 분석, 점수 계산"]
    A --> L["LLM API"]
```

| 영역 | 사용 기술 |
|---|---|
| 프론트엔드 | React, TypeScript, Vite |
| 백엔드 | Java 17, Spring Boot 3.5, MySQL 8.4 |
| AI 분석 | Python, FastAPI, LLM API |
| 배포 | AWS EC2, Docker Compose, Caddy |

## AI 결과를 믿을 수 있게 한 방법

- **역할 분리:** LLM은 캡처의 글자를 옮기고 리뷰에서 불편 표현을 찾습니다. 점수 계산과 안심/주의 판정은 정해진 규칙이 합니다.
- **근거 확인:** AI가 뽑은 리뷰 문장이 원문에 그대로 없으면 버립니다. 정해진 목록에 없는 항목도 버립니다.
- **모르면 모른다고 표시:** 소재나 리뷰를 읽지 못한 항목은 안심이 아니라 "확인 불가"로 구분합니다.
- **오판 재발 방지:** 잘못 판정했던 문장을 모아 두고, 분석 기준을 바꿀 때 다시 확인합니다. ([확인 방법](ai/README.md))

## 로컬 실행

화면만 볼 때는 프론트엔드만 실행하면 됩니다. 개발 서버는 기본으로 예시 데이터를 씁니다.

```bash
cd frontend
npm install
npm run dev     # http://localhost:5173
```

전체를 연결하려면 AI 서버, 백엔드, 프론트엔드 순서로 실행합니다. 환경변수와 자세한 방법은 [AI](ai/README.md), [백엔드](backend/README.md), [프론트엔드](frontend/README.md) 문서에 있습니다.

## 폴더와 개발 담당

| 폴더 | 내용 | 담당 |
|---|---|---|
| `frontend/` | 모바일 웹 화면 | [dagumm](https://github.com/dagumm) |
| `ai/` | AI 분석 서버 | [dagumm](https://github.com/dagumm) |
| `backend/` | API, 상품 수집, 판정, DB | [sebin0204](https://github.com/sebin0204) |
| `deploy/` | EC2 배포 설정 | [sebin0204](https://github.com/sebin0204) |
| `docs/` | 기능, API, 코드, 배포 문서 | 공동 |

## 문서

- [기능명세서](docs/spec.md)
- [API 명세](docs/api.md)
- [공통 코드](docs/codes.md)
- [배포 가이드](docs/deploy.md)

> 안다의 결과는 옷을 고를 때 참고하는 정보이며, 의학적 판단이 아닙니다.
