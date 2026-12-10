# Backend

Java 17, Spring Boot 3.5, MySQL 8.4

## 실행
모든 명령은 `backend/` 폴더에서 실행함.

1. `.env.example`을 `.env`로 복사하고 `DB_PASSWORD`, `DB_ROOT_PASSWORD`, `JWT_SECRET`을 채움
2. DB 실행: `docker compose up -d --wait`
3. 서버 실행: `./gradlew bootRun` (PowerShell은 `.\gradlew.bat bootRun`)
4. Swagger UI: http://localhost:8080/swagger-ui

## JWT_SECRET
로그인 토큰을 서명하는 비밀키임. 없거나 32바이트보다 짧으면 서버가 시작하지 않음. 이미 `.env`가 있어도 한 번 추가해야 함.

아래 명령으로 무작위 값을 만들어 `.env`의 `JWT_SECRET=` 뒤에 붙임.

```powershell
$b = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Convert]::ToBase64String($b)
```
```bash
openssl rand -base64 48
```

- 각자 자기 값을 만듦. 값을 저장소, 메신저, 로그에 남기지 않음
- 값을 바꾸면 이미 발급한 토큰은 모두 못 쓰게 됨
- 배포할 때는 HTTPS를 써야 함 (비밀번호와 토큰이 오감)

## AI 분석 서비스
검사 API는 AI 분석 서비스가 필요함. `ai/README.md`를 따라 8000 포트로 실행함 (주소는 `.env`의 `AI_BASE_URL`).
AI 서비스에 LLM 키가 없으면 mock 결과가 옴. 키를 설정한 뒤에는 `.env`의 `AI_CACHE_VERSION`을 바꿔 캐시한 상품을 다시 분석함.

## 시연 상품 캐싱
`.env`에 `CRAWL_PRECACHE=true`를 넣고 서버를 실행하면 `application.yml`의 시연 상품을 미리 캐싱함.
이미 캐시에 있는 상품은 쇼핑몰에 다시 요청하지 않음. 새로 수집하려면 `analysis_cache`의 해당 행을 삭제함.

## 테스트
`./gradlew test` (메모리 DB를 쓰므로 Docker가 필요 없음)
