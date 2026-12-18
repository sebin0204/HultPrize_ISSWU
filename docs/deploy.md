# 배포 가이드 (인터뷰용, AWS EC2 한 대)

인터뷰 대상자가 휴대폰으로 써 볼 수 있게 EC2 한 대(Ubuntu 24.04)에 올리는 방법입니다.
구성은 `mysql`, `backend`, `ai`, `caddy` 4개 컨테이너이고, 프론트는 빌드한 정적 파일을 Caddy가 서빙합니다.
파일은 모두 `deploy/`에 있습니다 (`docker-compose.prod.yml`, `Caddyfile`, `backend.Dockerfile`, `caddy.Dockerfile`, `.env.example`, `seed-demo.sh`).

- 밖으로 열리는 포트는 Caddy의 **80, 443뿐**입니다. mysql·backend·ai는 compose 내부 네트워크로만 연결됩니다.
- `/api/*`는 backend, 나머지는 프론트 정적 파일입니다 (없는 경로는 `index.html`).
- 서버 메모리가 2~4GB라서 백엔드 JVM은 `-Xmx512m`, MySQL은 `innodb_buffer_pool_size=128M`, AI는 워커 1개로 제한했습니다.
- 로컬 개발용 `backend/docker-compose.yml`(프로젝트 이름 `isswu`)과 운영용(`isswu-prod`)은 볼륨이 섞이지 않습니다.

## 0. 준비

| 항목 | 값 |
|---|---|
| 리전 | **시드니 (`ap-southeast-2`)** |
| 인스턴스 | Ubuntu 24.04, 메모리 2~4GB (스왑 2GB 추가), 디스크 20GB 이상 |
| 보안 그룹(인바운드) | 80, 443은 모두에게. 22(SSH)는 **내 IP만** |
| 탄력적 IP | 인스턴스에 **반드시 연결** (재시작해도 주소가 바뀌지 않게) |
| 접속 주소 | 도메인 없이 sslip.io를 씀. 탄력적 IP의 점을 하이픈으로 바꾸고 `.sslip.io`를 붙임. 예: `13.54.12.34` → `DOMAIN=13-54-12-34.sslip.io` |

### 리전이 시드니인 이유와 주의할 점
- AWS **무료 플랜**은 처음 정해진 리전만 쓸 수 있어서 시드니로 정했습니다. **서울 리전은 유료 플랜으로 전환해야** 쓸 수 있습니다.
- 한국에서 접속하면 서울보다 응답이 **조금 느릴 수 있습니다.** 특히 캡처 분석은 원래 오래 걸리는 작업이라 로딩 화면이 더 길게 느껴질 수 있습니다.
- **29CM 수집이 해외(호주) IP에서 막힐 수 있습니다.** 첫 배포 때 아래 "처음 배포 7)"로 **꼭 확인**합니다.
  막혀도 **캡처 검사는 그대로 됩니다** (LLM만 쓰고 29CM를 부르지 않음). 그럴 때는 인터뷰를 캡처 검사 중심으로 진행합니다.

### 주소 (sslip.io)
- 도메인을 따로 사지 않아도 sslip.io 주소로 Caddy가 HTTPS 인증서를 자동으로 받습니다. 휴대폰 브라우저에서 경고 없이 열립니다.
- **IP가 바뀌면 주소도 바뀝니다.** 그래서 탄력적 IP를 꼭 연결합니다. 탄력적 IP 없이 인스턴스를 멈췄다 켜면 IP와 주소가 달라져 접속과 인증서가 모두 깨집니다.
- 서버를 지울 때는 **탄력적 IP도 릴리스**해야 합니다 (아래 "본선 이후 정리").

## 1. 처음 배포

### 1) Docker 설치
```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
# 한 번 로그아웃했다가 다시 접속해야 sudo 없이 docker를 쓸 수 있음
docker compose version
```

### 2) 레포 받기
```bash
git clone <레포 주소> isswu
cd isswu
```

### 3) 스왑 2GB 만들기
그레이들로 백엔드를 빌드할 때 메모리가 모자라 서버가 멈추는 것을 막습니다. 서버를 다시 켜도 유지되게 `/etc/fstab`에도 넣습니다.
```bash
sudo fallocate -l 2G /swapfile
sudo chmod 600 /swapfile
sudo mkswap /swapfile
sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
free -h   # Swap 줄이 2.0Gi인지 확인
```

### 4) `.env` 만들기 (값은 직접 넣음)
`.env`는 서버에서만 만들고 **커밋하지 않습니다** (`.gitignore`가 막음). `.env.example`에는 이름만 있고 값은 비어 있습니다.

값을 `nano`에 붙여 넣는 대신, 아래처럼 **`read -rsp`로 입력받으면 셸 기록(history)에 값이 남지 않고 화면에도 보이지 않습니다.**
(`-s`는 입력을 숨기고, `-r`은 역슬래시를 그대로 둡니다. DB 비밀번호와 JWT 키는 서버에서 무작위로 만듭니다.)
```bash
cd ~/isswu/deploy
read -rp  "DOMAIN (예: 13-54-12-34.sslip.io): " DOMAIN
read -rp  "LLM_MODEL: " LLM_MODEL
read -rsp "LLM_API_KEY (입력이 보이지 않음): " LLM_API_KEY; echo
DB_PASSWORD="$(openssl rand -hex 24)"
DB_ROOT_PASSWORD="$(openssl rand -hex 24)"
JWT_SECRET="$(openssl rand -hex 48)"

umask 077   # 만들어지는 파일을 나만 읽게 함
cat > .env <<EOF
DOMAIN=$DOMAIN
DB_NAME=isswu
DB_USERNAME=isswu
DB_PASSWORD=$DB_PASSWORD
DB_ROOT_PASSWORD=$DB_ROOT_PASSWORD
JWT_SECRET=$JWT_SECRET
LLM_API_KEY=$LLM_API_KEY
LLM_MODEL=$LLM_MODEL
AI_CACHE_VERSION=ai-6
CRAWL_PRECACHE=true
EOF
chmod 600 .env
ls -l .env   # -rw------- 인지 확인
unset DOMAIN LLM_MODEL LLM_API_KEY DB_PASSWORD DB_ROOT_PASSWORD JWT_SECRET
```
- 값을 화면에 출력하는 `cat .env` 같은 명령은 쓰지 않습니다. 확인이 필요하면 `grep -c . .env`(줄 수) 정도만 봅니다.
- 나중에 값을 고칠 때도 `nano .env`로 열기만 하고 값을 채팅이나 로그에 붙이지 않습니다. 파일 권한은 항상 `chmod 600`입니다.
- DB 비밀번호를 바꾸면 이미 만들어진 DB의 비밀번호와 어긋나므로, 처음 `up` 한 뒤에는 `DB_PASSWORD`, `DB_ROOT_PASSWORD`를 바꾸지 않습니다.

| 이름 | 넣을 값 |
|---|---|
| `DOMAIN` | 접속 주소 (https 없이). 예: `13-54-12-34.sslip.io` |
| `DB_PASSWORD`, `DB_ROOT_PASSWORD` | 무작위 값. `openssl rand -hex 24` (위 스크립트가 만듦) |
| `JWT_SECRET` | 32바이트 이상 무작위 값. `openssl rand -hex 48` (위 스크립트가 만듦) |
| `LLM_API_KEY`, `LLM_MODEL` | AI 분석에 쓰는 키와 모델 |
| `DB_NAME`, `DB_USERNAME` | 기본값(`isswu`) 그대로 |
| `AI_CACHE_VERSION` | 기본값 그대로. 바꾸면 캐시한 상품을 다시 분석함 |
| `CRAWL_PRECACHE` | `true`면 서버를 켤 때 시연 상품을 미리 캐싱함 |

- `LLM_API_KEY`가 없으면 AI는 mock 응답을 주고 그것이 그대로 캐싱되므로 compose가 시작되지 않게 막아 두었습니다.
- 비밀 값은 로그나 채팅에 붙이지 않습니다.

### 5) 켜기
```bash
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps   # 4개 모두 healthy가 될 때까지 기다림
```
- 처음에는 이미지를 빌드하느라 5~15분 걸립니다 (백엔드 그레이들 빌드, 프론트 `npm ci`).
- 백엔드가 `healthy`가 되기까지 1~2분이 더 걸립니다. 이때 시연 상품 미리 캐싱이 함께 돕니다.
- 문제가 있으면 `docker compose -f docker-compose.prod.yml logs backend` (또는 `ai`, `caddy`, `mysql`)로 봅니다.

### 6) 주소 접속 확인
- 휴대폰이나 PC 브라우저에서 `https://<DOMAIN>`을 엽니다. 첫 화면(로그인·회원가입)이 나와야 합니다.
- 인증서를 받지 못하면: 보안 그룹에서 80, 443이 열려 있는지, `.env`의 `DOMAIN` 오타가 없는지 확인하고 `docker compose -f docker-compose.prod.yml logs caddy`를 봅니다.
- 개발용 문서(`/swagger-ui`)는 운영에서 꺼져 있습니다.

### 7) 29CM 링크 검사가 서버에서 되는지 확인
29CM는 차단 위험이 있어서, **서버 IP에서 실제로 되는지** 꼭 한 번 확인합니다.
```bash
curl -sS -X POST "https://<DOMAIN>/api/inspections" \
  -H "Content-Type: application/json" \
  -H "X-Guest-Id: $(cat /proc/sys/kernel/random/uuid)" \
  -d '{"url":"https://www.29cm.co.kr/products/3355094"}' | head -c 300; echo
```
- 검사 결과(JSON, `"source":"URL"`)가 오면 됩니다. 시연 상품은 미리 캐싱되어 있으면 쇼핑몰을 부르지 않고 바로 답합니다.
- `"code":"CRAWL_FAILED"`가 오면 서버 IP가 막힌 것입니다. 우회하지 않습니다. 앱의 "캡처로 검사하기"로 안내하고, 인터뷰 시나리오를 캡처 검사 중심으로 바꿉니다.
- 캡처 검사는 AI(LLM)만 쓰므로 29CM와 상관없이 됩니다.

## 2. 데모 계정

서버는 리눅스라 PowerShell용 `backend/scripts/seed-demo.ps1` 대신 같은 일을 하는 **`deploy/seed-demo.sh`**를 씁니다 (curl, python3 필요. 우분투에 기본으로 있음).
이메일과 비밀번호는 환경 변수로만 받고, 스크립트나 저장소에 넣지 않습니다. 아래처럼 `read -rsp`로 받으면 셸 기록에 값이 남지 않습니다
(`export DEMO_PASSWORD=...`처럼 값을 직접 쓰지 않습니다).

```bash
cd ~/isswu/deploy
read -rp  "데모 이메일: " DEMO_EMAIL
read -rsp "데모 비밀번호 (입력이 보이지 않음): " DEMO_PASSWORD; echo
export DEMO_EMAIL DEMO_PASSWORD
./seed-demo.sh "https://<DOMAIN>"
unset DEMO_EMAIL DEMO_PASSWORD
```
- 여러 번 실행해도 됩니다 (이미 있는 것은 건너뜀).
- 계정, 프로필(A안), 상품 2건(2803591, 2752452)의 검사와 후기가 만들어집니다. 후기를 남기면 자동으로 구매 완료가 됩니다.
- 서버에서 29CM가 막혀 있으면 검사 단계에서 실패합니다 (위 7번).

시연 뒤에 데모 계정을 처음 상태로 되돌리고 **후기 공유는 끕니다** (`@share = 0`). 서버를 한 번 켠 뒤에 실행합니다.
```bash
cd ~/isswu/deploy
{ echo "SET @email = '$DEMO_EMAIL'; SET @share = 0;"; grep -v '^\s*--' ../backend/scripts/reset-demo.sql; } \
  | docker compose -f docker-compose.prod.yml exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"'
```
(`DEMO_EMAIL`은 소문자로 입력해야 합니다.) 데모 계정을 지우려면 같은 방식으로 `../backend/scripts/delete-demo.sql`을 넣습니다.

**`backend/scripts/seed-community-dev.ps1`은 서버에서 실행하지 않습니다.** 로컬 개발용 가짜 계정을 만드는 스크립트입니다.
공유 후기는 인터뷰 대상자가 직접 쓴 것만 후기 탭에 보이게 둡니다.

## 3. 업데이트
```bash
cd ~/isswu
git pull
cd deploy
docker compose -f docker-compose.prod.yml up -d --build
docker compose -f docker-compose.prod.yml ps
```
- 바뀐 서비스만 다시 빌드·재시작됩니다. DB 데이터는 볼륨에 그대로 남습니다.
- 스키마 이전 스크립트(`backend/scripts/migrate-*.sql`)가 필요한 변경이면 PR 설명을 따릅니다.
- 같은 상품을 다시 분석해야 하면 `.env`의 `AI_CACHE_VERSION`을 바꾸고 `up -d`를 다시 합니다.

## 4. 백업

서버 홈 폴더(레포 밖)에 덤프를 저장합니다. **백업 파일에는 이메일 등 개인정보가 들어 있으므로 레포에 넣거나 공유하지 않습니다.**
```bash
cd ~/isswu/deploy
docker compose -f docker-compose.prod.yml exec -T mysql sh -c \
  'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction --no-tablespaces "$MYSQL_DATABASE"' \
  > ~/isswu-backup-$(date +%F).sql
chmod 600 ~/isswu-backup-*.sql
ls -lh ~/isswu-backup-*.sql
```
복원은 같은 데이터베이스가 비어 있을 때만 합니다.
```bash
docker compose -f docker-compose.prod.yml exec -T mysql sh -c \
  'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" "$MYSQL_DATABASE"' < ~/isswu-backup-YYYY-MM-DD.sql
```

## 5. 자주 보는 것
```bash
docker compose -f docker-compose.prod.yml ps          # 상태
docker compose -f docker-compose.prod.yml logs -f backend
docker stats --no-stream                               # 메모리 (전체 합이 1GB 안팎이면 정상)
free -h
```
- 재부팅해도 `restart: unless-stopped`라 컨테이너가 다시 올라옵니다.
- 인터뷰 대상자가 입력한 값(이메일, 후기 글, 기준 문장)은 서버 DB에 저장됩니다. 캡처 이미지는 서버에 저장하지 않지만 AI(LLM) 사업자에게는 전송됩니다.

## 6. 본선 이후 정리 (순서대로)

1. 필요한 데이터가 있으면 먼저 **백업**(위 4)을 받고 내 PC로 내려받은 뒤, 서버의 백업 파일을 지웁니다.
2. 서비스를 멈추고 **데이터를 지웁니다**. 이 서버의 운영용 프로젝트(`isswu-prod`)에서만 실행합니다. 로컬 PC에서는 `-v`를 쓰지 않습니다.
   ```bash
   cd ~/isswu/deploy
   docker compose -f docker-compose.prod.yml down -v
   ```
3. AWS 콘솔에서 **시드니(`ap-southeast-2`) 리전**으로 바꾼 뒤 **EC2 인스턴스를 종료(Terminate)**합니다. 연결된 EBS 볼륨이 함께 지워지는지 확인합니다.
4. **탄력적 IP를 릴리스(Release)**합니다 (EC2 → 탄력적 IP → 작업 → 릴리스). 인스턴스를 지워도 IP를 릴리스하지 않으면 요금이 계속 나옵니다. 이 IP로 만든 sslip.io 주소도 함께 쓸 수 없게 됩니다.
5. 보안 그룹, 키 페어 등 이 배포용으로 만든 것을 정리합니다.
6. 결제 대시보드에서 남은 요금이 없는지 확인합니다.

## 7. 로컬에서 운영 구성 확인하기 (선택)

로컬 개발 DB(`backend/docker-compose.yml`의 `isswu_mysql-data`)와 `analysis_cache`는 건드리지 않고, **별도 프로젝트 이름과 별도 볼륨**으로 확인합니다.
```bash
cd deploy
# 값은 임시 파일에만 (레포 밖). DOMAIN=localhost이면 Caddy의 로컬 인증서를 씀. 브라우저/curl이 경고하므로 curl은 -k
docker compose -p isswu-prodcheck -f docker-compose.prod.yml --env-file <임시 env 파일> up -d --build
curl -k https://localhost/
# 끝나면 확인용 프로젝트만 지움 (-p isswu-prodcheck 확인 필수)
docker compose -p isswu-prodcheck -f docker-compose.prod.yml --env-file <임시 env 파일> down -v
```
80, 443 포트가 이미 쓰이고 있으면 실행되지 않습니다.
