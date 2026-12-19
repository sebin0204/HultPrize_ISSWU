# Itchless 프론트엔드

React + Vite + TypeScript, 모바일 웹 기준(화면 폭 390px). 작업 규칙은 `AGENTS.md`를 따른다.

## 실행 (Windows PowerShell, 이 폴더에서)

```
npm install
npm run dev
```

브라우저에서 `http://localhost:5173`을 연다. 백엔드 없이 `src/mocks`의 가짜 데이터로 동작한다.

## 환경변수 (`.env.example`을 복사해 `.env`로 만든다)

| 이름 | 설명 |
|---|---|
| `VITE_API_BASE_URL` | 백엔드 주소. 없으면 개발 서버는 `http://localhost:8080`, 운영 빌드는 같은 주소의 `/api` |
| `VITE_USE_MOCK` | `true`면 mock, `false`면 실제 백엔드 호출. 없으면 개발 서버는 mock, 운영 빌드는 실제 백엔드 |

## 폴더

```
src/
  api/          # 타입(types.ts), 요청 공통 코드(client.ts), mock/실제 전환(index.ts)
  mocks/        # docs/api.md 예시를 옮긴 가짜 데이터와 가짜 API
  constants/    # 코드 → 한글 라벨·촉감 설명 (codes.ts 한 파일)
  components/   # Layout, ProfileEditor, AxisRadar, ErrorNotice
  pages/        # 온보딩, 검사 입력, 결과, 기록, 마이페이지
```

## 확인

```
npm run build   # 타입 검사 + 빌드
npm run lint
```
