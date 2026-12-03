# Backend

Java 17, Spring Boot 3.5, MySQL 8.4

## 실행
모든 명령은 `backend/` 폴더에서 실행함.

1. `.env.example`을 `.env`로 복사하고 `DB_PASSWORD`, `DB_ROOT_PASSWORD`를 채움
2. DB 실행: `docker compose up -d --wait`
3. 서버 실행: `./gradlew bootRun` (PowerShell은 `.\gradlew.bat bootRun`)
4. Swagger UI: http://localhost:8080/swagger-ui

## 테스트
`./gradlew test` (메모리 DB를 쓰므로 Docker가 필요 없음)
