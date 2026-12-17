# 후기 형식과 후기 글(content), 옷 종류 코드를 옮기고 데모 계정을 다시 만든 뒤, 2245061에서 거친 소재 제안을 확인하고 seed 직후 상태로 되돌림.
# 이메일과 비밀번호는 실행할 때 입력받으며 파일에 남기지 않음. 실행법은 backend/README.md 참고.
param([string]$BaseUrl = "http://localhost:8080")

$ErrorActionPreference = "Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)
# 서버처럼 DB_NAME이 설정돼 있으면 그 DB를 씀
$db = if ($env:DB_NAME) { $env:DB_NAME } else { '$MYSQL_DATABASE' }

function Invoke-Sql($prefix, $file) {
    @($prefix) + (Get-Content $file -Encoding UTF8 | Where-Object { $_ -notmatch '^\s*--' }) |
        docker compose exec -T mysql sh -c "MYSQL_PWD=`$MYSQL_PASSWORD mysql -t -u`$MYSQL_USER $db"
    if ($LASTEXITCODE -ne 0) { throw "SQL 실패: $file" }
}

Write-Host "== 1. 후기 형식 이전(예전 느낌 코드): 바뀔 건수 확인"
Invoke-Sql "SET @apply = 0;" "scripts/migrate-wear-reviews.sql"
Write-Host "== 1-2. 후기 글(memo -> content)과 옷 종류 코드 이전: 바뀔 건수 확인"
Invoke-Sql "SET @apply = 0;" "scripts/migrate-wireframe-v2.sql"
if ((Read-Host "위 내용대로 옮길까요? (y/N)") -eq "y") {
    Invoke-Sql "SET @apply = 1;" "scripts/migrate-wear-reviews.sql"
    Invoke-Sql "SET @apply = 1;" "scripts/migrate-wireframe-v2.sql"
} else { Write-Host "옮기지 않고 끝냄"; exit 1 }

Write-Host "== 2. 새 서버 확인"
while ($true) {
    try {
        $docs = (Invoke-WebRequest "$BaseUrl/v3/api-docs" -UseBasicParsing).Content
        if ($docs -notmatch "unknownCount") { throw "예전 버전 서버임" }
        break
    } catch {
        Read-Host "예전 서버가 켜져 있으면 끄고, 다른 창의 backend에서 .\gradlew bootRun 을 실행한 뒤 Enter ($($_.Exception.Message))" | Out-Null
    }
}

# 비밀번호는 화면에 보이지 않게 받고, seed-demo.ps1에 넘길 때와 로그인할 때만 평문으로 바꿈
$env:DEMO_EMAIL = Read-Host "데모 이메일"
$password = Read-Host "데모 비밀번호" -AsSecureString
function Get-PlainPassword { (New-Object Net.NetworkCredential("", $password)).Password }
if ($env:DEMO_EMAIL -match "['\\]") { throw "이메일에 따옴표나 역슬래시는 쓸 수 없음" }
$email = $env:DEMO_EMAIL.Trim().ToLower()

try {
    Write-Host "== 3. 데모 계정 지우고 다시 만들기"
    Invoke-Sql "SET @email = '$email';" "scripts/delete-demo.sql"
    # 환경 변수로 넘기고 seed가 끝나면 바로 지움
    try {
        $env:DEMO_PASSWORD = Get-PlainPassword
        powershell -NoProfile -ExecutionPolicy Bypass -File scripts/seed-demo.ps1 -BaseUrl $BaseUrl
        if ($LASTEXITCODE -ne 0) { throw "seed 실패" }
    } finally {
        Remove-Item Env:DEMO_PASSWORD -ErrorAction SilentlyContinue
    }

    Write-Host "== 4. 2245061 후기(거친 소재)로 제안 확인"
    $headers = @{}
    function Invoke-Api($method, $path, $body) {
        $p = @{ Method = $method; Uri = "$BaseUrl$path"; Headers = $headers; UseBasicParsing = $true }
        if ($null -ne $body) {
            $p.ContentType = "application/json; charset=utf-8"
            $p.Body = [Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Compress))
        }
        $r = Invoke-WebRequest @p
        if ($r.RawContentStream.Length) { [Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray()) | ConvertFrom-Json }
    }
    $token = (Invoke-Api POST "/api/auth/login" @{ email = $env:DEMO_EMAIL; password = (Get-PlainPassword) }).accessToken
    $headers.Authorization = "Bearer $token"
    $id = (Invoke-Api POST "/api/inspections" @{ url = "https://www.29cm.co.kr/products/2245061" }).inspectionId
    $result = Invoke-Api POST "/api/inspections/$id/wear-review" @{ feeling = "UNCOMFORTABLE"; discomforts = @("ROUGH_TEXTURE"); bodyParts = @("NECK") }
    if (@($result.profileSuggestions).code -contains "ROUGH_TEXTURE") {
        Write-Host "확인: 거친 소재 제안이 뜸" -ForegroundColor Green
    } else {
        Write-Host "실패: 거친 소재 제안이 없음" -ForegroundColor Red
    }
    $result.profileSuggestions | ForEach-Object { Write-Host "  $($_.code): $($_.reason)" }

    Write-Host "== 5. 확인용 검사를 지우고 seed 직후 상태로 되돌리기 (데모 후기 공유는 켬)"
    Invoke-Sql "SET @email = '$email';" "scripts/reset-demo.sql"
    $left = @((Invoke-Api GET "/api/inspections" $null).inspections)
    Write-Host "데모 계정 검사 $($left.Count)건. 끝"
} finally {
    Remove-Item Env:DEMO_EMAIL -ErrorAction SilentlyContinue
}
