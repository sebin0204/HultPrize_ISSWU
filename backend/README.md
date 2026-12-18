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

## 데모 계정
`scripts/seed-demo.ps1`이 실제 API를 호출해 데모 계정(닉네임 잇슈), 프로필(`WOOL`, `PRICKLY_TEXTURE`, `NECK_TIGHT`), 미리 넣는 검사·후기 2건(2803591, 2752452)을 만듦. 여러 번 실행해도 이미 있는 것은 건너뜀.

서버를 실행한 상태에서 `backend/`의 PowerShell에서 실행함. 이메일과 비밀번호(8자 이상, 영문과 숫자 포함)는 직접 정하고 저장소에 적지 않음.

```powershell
$env:DEMO_EMAIL = Read-Host "데모 이메일"
$env:DEMO_PASSWORD = Read-Host "데모 비밀번호"
powershell -ExecutionPolicy Bypass -File scripts/seed-demo.ps1
```
- 서버 주소가 다르면 끝에 `-BaseUrl http://localhost:8090`처럼 붙임
- 상품이 `analysis_cache`에 없으면 AI 서비스와 29CM 요청이 필요함

### 시연·리허설 뒤 되돌리기
시연에서는 2245061을 검사 → 구매 표시 → 후기(불편했어요, **거친 소재**, 목)를 하고, 거친 소재(`ROUGH_TEXTURE`) 제안이 나옴. 미리 넣는 후기 2건이 거친 소재를 골라 두었기 때문에 이번이 세 번째임.
기록을 지우는 API가 없으므로 DB에서 되돌림. 데모 계정의 기록 중 seed가 처음 넣은 2803591, 2752452 검사와 후기만 남기고, 리허설에서 만든 검사·후기·구매 표시는 모두 지움(같은 상품을 다시 검사한 것 포함). 프로필도 seed 직후와 같게 되돌림(항목은 A안만, weight, `dailyImpact` 4, `customNote` 없음). 남기는 후기 2건의 별점은 3으로 맞춤.

**`wear_reviews.shared` 컬럼을 쓰므로, 새 서버를 한 번 켜서 컬럼이 생긴 뒤에 실행함.**

남기는 후기 2건은 기본으로 **공유를 켬** (시연에서 후기 탭에 보여야 함). seed만 한 직후에는 공유가 꺼져 있으므로, 후기 탭에 보이게 하려면 이 스크립트를 실행함. 같은 PowerShell에서(`DEMO_EMAIL`이 설정된 상태) 실행함.

```powershell
@("SET @email = '$env:DEMO_EMAIL';") + (Get-Content scripts/reset-demo.sql -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' }) |
    docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -u$MYSQL_USER $MYSQL_DATABASE'
```

#### 배포 서버에서
- 테스터의 후기 탭에 데모 후기가 섞이면 안 되므로 `reset-demo.sql`은 **공유 끔**(`@share = 0`)으로 실행함
- `seed-community-dev.ps1`은 **실행 금지** (로컬 개발용)
- `recreate-demo.ps1`은 마지막에 `reset-demo.sql`을 기본값(공유 켬)으로 실행하므로 배포 서버에서 쓰지 않음

```powershell
@("SET @email = '$env:DEMO_EMAIL';", "SET @share = 0;") + (Get-Content scripts/reset-demo.sql -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' }) |
    docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -u$MYSQL_USER $MYSQL_DATABASE'
```

### 착용 후기 형식 이전 (한 번만)
이전과 데모 계정 재생성을 한 번에 하려면 아래 스크립트를 실행함. 바뀔 건수를 보여 주고 확인을 받은 뒤 옮기며, 새 서버를 켜라고 하면 다른 창에서 `.\gradlew bootRun`을 실행함. 이메일과 비밀번호는 실행 중에 입력함(비밀번호는 화면에 보이지 않음).

```powershell
powershell -ExecutionPolicy Bypass -File scripts/recreate-demo.ps1
```

이전만 하려면 다음과 같이 함.
예전 느낌 코드로 저장한 후기가 있는 DB는 **새 서버를 켜기 전에** 옮김 (`docs/codes.md` 4-4). 먼저 `@apply = 0`으로 실행해 바뀔 건수를 확인하고, 이상이 없으면 `1`로 다시 실행함. 표에 없는 값이 있으면 아무것도 바꾸지 않고 멈춤. 옮긴 뒤에는 예전 버전의 서버를 켜지 않음.

```powershell
@("SET @apply = 0;") + (Get-Content scripts/migrate-wear-reviews.sql -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' }) |
    docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -t -u$MYSQL_USER $MYSQL_DATABASE'
```

### 2차 와이어 이전 (후기 글 `content`, 옷 종류 코드)
`wear_reviews.memo`는 `content`로, 예전 옷 종류 코드(`TSHIRT` 등)는 새 코드(`TOP`, `BOTTOM`)로 옮김 (`docs/api.md` 1-7, `docs/codes.md` 6장).
**새 서버를 켜기 전에** 먼저 `@apply = 0`으로 실행해 바뀔 건수를 확인하고, 이상이 없으면 `@apply = 1`로 실행함.
표에 없는 옷 종류 값이나 500자를 넘는 `memo`가 있으면 아무것도 바꾸지 않고 멈춤. `memo` 컬럼과 `analysis_cache`는 건드리지 않고, 여러 번 실행해도 됨.
`recreate-demo.ps1`은 이 이전을 함께 실행함.

```powershell
@("SET @apply = 0;") + (Get-Content scripts/migrate-wireframe-v2.sql -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' }) |
    docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -t -u$MYSQL_USER $MYSQL_DATABASE'
```

이미 저장한 검사 기록은 그대로이고(확인 불가 판정 없음), 다시 검사하면 새 규칙이 적용됨. 옷 종류는 AI 서버의 `/classify-garment`도 새 코드를 돌려줘야 분류됨.

### 판정 규칙이 바뀌면
저장된 검사 결과는 새 규칙으로 바뀌지 않고, seed는 있는 기록을 건너뜀. **`delete-demo.sql` → `seed-demo.ps1` 순서로 데모 계정을 새로 만듦.**
`delete-demo.sql`은 데모 이메일 계정과 그 프로필·검사·후기·구매 표시를 모두 지움(`analysis_cache`는 그대로).

`DEMO_EMAIL`, `DEMO_PASSWORD`를 설정한 PowerShell에서, 서버를 켠 상태로 실행함.

```powershell
@("SET @email = '$env:DEMO_EMAIL';") + (Get-Content scripts/delete-demo.sql -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' }) |
    docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -u$MYSQL_USER $MYSQL_DATABASE'
powershell -ExecutionPolicy Bypass -File scripts/seed-demo.ps1
```

## 후기 탭 테스트 데이터 (로컬 개발용)
**로컬 개발용이며 배포 서버에서 실행하지 않음.** 테스트 계정 3개(`community-dev1~3@example.com`)를 만들고 데모 상품에 공유 후기를 넣음.
백엔드와 AI 서버를 켠 상태로 실행하면 비밀번호를 물어봄. 값은 파일에 저장하지 않음.

```powershell
powershell -ExecutionPolicy Bypass -File scripts/seed-community-dev.ps1
```

지울 때 (테스트 계정 3개와 그 검사·후기만 지움):
```powershell
Get-Content scripts/delete-community-dev.sql -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' } |
    docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -t -u$MYSQL_USER $MYSQL_DATABASE'
```

## 분석 캐시 백업
시연 상품의 분석 결과는 `analysis_cache`에만 있고, 다시 분석하면 결과가 달라질 수 있으므로 백업해 둠.

**백업 파일은 저장소 밖에 둠. 29CM 리뷰 원문이 들어 있으므로 커밋하거나 올리지 않음.** 내 문서 폴더는 OneDrive로 동기화되는 PC가 있으므로, 아래는 홈 폴더의 `isswu-backup`을 씀.

백업 (`backend/`의 PowerShell):
```powershell
docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysqldump -u$MYSQL_USER --no-tablespaces --default-character-set=utf8mb4 --result-file=/tmp/analysis_cache.sql $MYSQL_DATABASE analysis_cache'
New-Item -ItemType Directory -Force "$HOME\isswu-backup" | Out-Null
docker compose cp mysql:/tmp/analysis_cache.sql "$HOME\isswu-backup\analysis_cache.sql"
```

되살리기 (**지금 `analysis_cache`를 백업 내용으로 통째로 바꿈**):
```powershell
docker compose cp "$HOME\isswu-backup\analysis_cache.sql" mysql:/tmp/analysis_cache.sql
docker compose exec -T mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD mysql -u$MYSQL_USER --default-character-set=utf8mb4 $MYSQL_DATABASE -e \"source /tmp/analysis_cache.sql\"'
```
되살린 결과를 쓰려면 `AI_CACHE_VERSION`이 백업할 때와 같아야 함 (지금은 `ai-6`).

## 테스트
`./gradlew test` (메모리 DB를 쓰므로 Docker가 필요 없음)
