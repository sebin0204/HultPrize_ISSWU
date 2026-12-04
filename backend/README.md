# Backend

Java 17, Spring Boot 3.5, MySQL 8.4

## 실행
모든 명령은 `backend/` 폴더에서 실행함.

1. `.env.example`을 `.env`로 복사하고 `DB_PASSWORD`, `DB_ROOT_PASSWORD`를 채움
2. DB 실행: `docker compose up -d --wait`
3. 서버 실행: `./gradlew bootRun` (PowerShell은 `.\gradlew.bat bootRun`)
4. Swagger UI: http://localhost:8080/swagger-ui

## AI 분석 서비스
검사 API는 AI 분석 서비스가 필요함. `ai/README.md`를 따라 8000 포트로 실행함 (주소는 `.env`의 `AI_BASE_URL`).
AI 서비스에 LLM 키가 없으면 mock 결과가 옴. 키를 설정한 뒤에는 `.env`의 `AI_CACHE_VERSION`을 바꿔 캐시한 상품을 다시 분석함.

## 시연 상품 캐싱
`.env`에 `CRAWL_PRECACHE=true`를 넣고 서버를 실행하면 `application.yml`의 시연 상품을 미리 캐싱함.
이미 캐시에 있는 상품은 쇼핑몰에 다시 요청하지 않음. 새로 수집하려면 `analysis_cache`의 해당 행을 삭제함.

## 테스트
`./gradlew test` (메모리 DB를 쓰므로 Docker가 필요 없음)
