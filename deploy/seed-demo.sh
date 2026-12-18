#!/usr/bin/env bash
# 서버(리눅스)에서 데모 계정을 만듦. backend/scripts/seed-demo.ps1과 같은 일을 함 (PowerShell이 없는 서버용).
# 여러 번 실행해도 됨 (이미 있는 것은 건너뜀). 필요한 것: curl, python3
# 이메일과 비밀번호는 환경 변수로만 받음. 값을 스크립트나 저장소에 넣지 않음. 실행법은 docs/deploy.md 참고.
#   read -r -p "데모 이메일: " DEMO_EMAIL; read -r -s -p "데모 비밀번호: " DEMO_PASSWORD; echo
#   export DEMO_EMAIL DEMO_PASSWORD; ./seed-demo.sh https://접속주소
set -euo pipefail
export PYTHONUTF8=1

BASE_URL="${1:?첫 번째 인자로 주소를 넣음. 예: https://13-54-12-34.sslip.io}"
BASE_URL="${BASE_URL%/}"
: "${DEMO_EMAIL:?환경 변수 DEMO_EMAIL을 설정해야 함}"
: "${DEMO_PASSWORD:?환경 변수 DEMO_PASSWORD를 설정해야 함}"

NICKNAME="잇슈"
DAILY_IMPACT=4
RATING=3   # reset-demo.sql의 별점과 같아야 함
PROFILE='["WOOL","PRICKLY_TEXTURE","NECK_TIGHT"]'
SEEDS=("2803591|목이 따갑다고 함" "2752452|입자마자 벗음")

TOKEN=""
STATUS=""
BODY=""

# api METHOD PATH [JSON] -> STATUS와 BODY를 채움. 2xx가 아니면 허용한 상태(ALLOWED) 외에는 멈춤
api() {
  local method="$1" path="$2" data="${3:-}" allowed="${4:-}" out
  local args=(-sS -m 200 -X "$method" "$BASE_URL$path" -H "Content-Type: application/json; charset=utf-8" -w $'\n%{http_code}')
  [ -n "$TOKEN" ] && args+=(-H "Authorization: Bearer $TOKEN")
  [ -n "$data" ] && args+=(--data-binary "$data")
  out="$(curl "${args[@]}")" || { echo "서버에 연결할 수 없음: $BASE_URL" >&2; exit 1; }
  STATUS="${out##*$'\n'}"
  BODY="${out%$'\n'*}"
  if [[ ! "$STATUS" =~ ^2 ]] && [[ " $allowed " != *" $STATUS "* ]]; then
    echo "$method $path 실패: $STATUS $BODY" >&2
    exit 1
  fi
}

# 파이썬으로 JSON을 만들고 읽음 (값에 따옴표나 특수문자가 있어도 안전함)
json() { python3 -c "import json,sys; print(json.dumps(json.loads(sys.argv[1])))" "$1"; }
field() { python3 -c "import json,sys; d=json.loads(sys.argv[1]); print(eval('d'+sys.argv[2]))" "$BODY" "$1"; }
cred_json() {
  python3 -c "import json,os,sys; d={'email':os.environ['DEMO_EMAIL'],'password':os.environ['DEMO_PASSWORD']}; \
d.update({'nickname':sys.argv[1]} if sys.argv[1] else {}); print(json.dumps(d))" "$1"
}

# 1. 계정
api POST /api/auth/login "$(cred_json "")" 401
if [ "$STATUS" = "401" ]; then
  api POST /api/auth/signup "$(cred_json "$NICKNAME")" 409
  [ "$STATUS" = "409" ] && { echo "이미 가입된 이메일인데 DEMO_PASSWORD가 맞지 않음" >&2; exit 1; }
  echo "계정을 만듦"
else
  echo "계정이 이미 있음"
fi
TOKEN="$(field "['accessToken']")"

# 2. 프로필 (시연 중에 제안을 수락해 달라졌으면 A안으로 되돌림)
api GET /api/profile
SAME="$(python3 -c "import json,sys; d=json.loads(sys.argv[1]); print(sorted(d['triggers'])==sorted(json.loads(sys.argv[2])) and d.get('dailyImpact')==int(sys.argv[3]))" "$BODY" "$PROFILE" "$DAILY_IMPACT")"
if [ "$SAME" = "True" ]; then
  echo "프로필이 이미 A안임"
else
  PUT="$(python3 -c "import json,sys; d=json.loads(sys.argv[1]); print(json.dumps({'triggers':json.loads(sys.argv[2]),'customNote':d.get('customNote'),'dailyImpact':int(sys.argv[3])}))" "$BODY" "$PROFILE" "$DAILY_IMPACT")"
  api PUT /api/profile "$PUT"
  echo "프로필을 저장함"
fi

# 3. 검사와 후기 (후기를 남기면 자동으로 구매 완료)
for seed in "${SEEDS[@]}"; do
  product="${seed%%|*}"
  content="${seed#*|}"
  api GET /api/inspections
  # 같은 상품의 기록을 찾음 (후기가 있는지도 함께)
  FOUND="$(python3 - "$BODY" "$product" <<'PY'
import json, sys
for e in json.loads(sys.argv[1])["inspections"]:
    print(e["inspectionId"], e.get("wearReviewed"), e.get("productUrl", ""))
PY
)"
  inspection_id=""
  reviewed="False"
  while read -r id rv url; do
    [ -z "${id:-}" ] && continue
    api GET "/api/inspections/$id"
    if [ "$(python3 -c "import json,re,sys; print(bool(re.search(r'/products/$product\$', json.loads(sys.argv[1])['product']['url'])))" "$BODY")" = "True" ]; then
      inspection_id="$id"; reviewed="$rv"; break
    fi
  done <<< "$FOUND"
  if [ -z "$inspection_id" ]; then
    api POST /api/inspections "{\"url\":\"https://www.29cm.co.kr/products/$product\"}"
    inspection_id="$(field "['inspectionId']")"
    reviewed="False"
    echo "$product 검사함"
  else
    echo "$product 검사가 이미 있음"
  fi
  if [ "$reviewed" != "True" ]; then
    REVIEW="$(python3 -c "import json,sys; print(json.dumps({'feeling':'UNCOMFORTABLE','discomforts':['PRICKLY_TEXTURE','ROUGH_TEXTURE'],'bodyParts':['NECK'],'content':sys.argv[1],'rating':int(sys.argv[2])}))" "$content" "$RATING")"
    api POST "/api/inspections/$inspection_id/wear-review" "$REVIEW"
    echo "$product 후기를 남김"
  fi
done

echo "데모 계정 준비 완료"
