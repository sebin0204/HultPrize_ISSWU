# 시연용 데모 계정을 실제 API로 만듦. 여러 번 실행해도 됨 (이미 있는 것은 건너뜀).
# 이메일과 비밀번호는 환경 변수 DEMO_EMAIL, DEMO_PASSWORD로 받음. 실행 방법은 backend/README.md 참고.
# Windows PowerShell 5.1에서 한글이 깨지지 않도록 이 파일은 UTF-8(BOM)으로 저장함.
param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"

$nickname = "잇슈"
$triggers = @("WOOL", "PRICKLY_TEXTURE", "NECK_TIGHT")
$dailyImpact = 4
# 후기 탭의 "별점 3점 이상"에도 보이게 함. reset-demo.sql의 별점과 같아야 함
$rating = 3
$seeds = @(
    @{ product = "2803591"; memo = "목이 따갑다고 함" },
    @{ product = "2752452"; memo = "입자마자 벗음" }
)

if (-not $env:DEMO_EMAIL -or -not $env:DEMO_PASSWORD) {
    throw "환경 변수 DEMO_EMAIL, DEMO_PASSWORD를 설정해야 함 (backend/README.md 참고)"
}

$headers = @{}

# 성공하면 @{ status; body }, 4xx·5xx면 $allowed에 있는 상태만 돌려주고 나머지는 멈춤
function Invoke-Api($method, $path, $body, [int[]]$allowed = @()) {
    $request = @{ Method = $method; Uri = "$BaseUrl$path"; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 90 }
    if ($null -ne $body) {
        $request.ContentType = "application/json; charset=utf-8"
        $request.Body = [Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $body -Depth 5))
    }
    try {
        $response = Invoke-WebRequest @request
        $status = [int]$response.StatusCode
        $text = [Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
    } catch [System.Net.WebException] {
        if ($null -eq $_.Exception.Response) { throw "서버에 연결할 수 없음: $BaseUrl" }
        $status = [int]$_.Exception.Response.StatusCode
        $stream = $_.Exception.Response.GetResponseStream()
        if ($stream.CanSeek) { $stream.Position = 0 }
        $text = (New-Object IO.StreamReader($stream, [Text.Encoding]::UTF8)).ReadToEnd()
        if ($allowed -notcontains $status) { throw "$method $path 실패: $status $text" }
    }
    $parsed = if ($text) { $text | ConvertFrom-Json } else { $null }
    return @{ status = $status; body = $parsed }
}

# 1. 계정
$credentials = @{ email = $env:DEMO_EMAIL; password = $env:DEMO_PASSWORD }
$login = Invoke-Api POST "/api/auth/login" $credentials @(401)
if ($login.status -eq 401) {
    $signup = @{ nickname = $nickname; email = $env:DEMO_EMAIL; password = $env:DEMO_PASSWORD }
    $login = Invoke-Api POST "/api/auth/signup" $signup @(409)
    if ($login.status -eq 409) { throw "이미 가입된 이메일인데 DEMO_PASSWORD가 맞지 않음" }
    Write-Host "계정을 만듦"
} else {
    Write-Host "계정이 이미 있음"
}
$headers.Authorization = "Bearer " + $login.body.accessToken

# 2. 프로필 (시연 중에 제안을 수락해 달라졌으면 A안으로 되돌림)
$profile = (Invoke-Api GET "/api/profile").body
$same = ($profile.dailyImpact -eq $dailyImpact) -and
    ((@($profile.triggers) | Sort-Object) -join ",") -eq (($triggers | Sort-Object) -join ",")
if ($same) {
    Write-Host "프로필이 이미 A안임"
} else {
    Invoke-Api PUT "/api/profile" @{ triggers = $triggers; customNote = $profile.customNote; dailyImpact = $dailyImpact } |
        Out-Null
    Write-Host "프로필을 저장함"
}

# 3. 검사, 구매 표시, 후기
$existing = @{}
foreach ($entry in @((Invoke-Api GET "/api/inspections").body.inspections)) {
    $url = (Invoke-Api GET "/api/inspections/$($entry.inspectionId)").body.product.url
    if ($url -match "/products/(\d+)$") { $existing[$Matches[1]] = $entry }
}

foreach ($seed in $seeds) {
    $product = $seed.product
    $entry = $existing[$product]
    if ($null -eq $entry) {
        $created = (Invoke-Api POST "/api/inspections" @{ url = "https://www.29cm.co.kr/products/$product" }).body
        $entry = @{ inspectionId = $created.inspectionId; purchased = $false; wearReviewed = $false }
        Write-Host "$product 검사함"
    } else {
        Write-Host "$product 검사가 이미 있음"
    }
    if (-not $entry.purchased) {
        Invoke-Api POST "/api/inspections/$($entry.inspectionId)/purchase" | Out-Null
        Write-Host "$product 구매 표시함"
    }
    if (-not $entry.wearReviewed) {
        $review = @{ feeling = "UNCOMFORTABLE"; discomforts = @("PRICKLY_TEXTURE", "ROUGH_TEXTURE"); bodyParts = @("NECK")
            memo = $seed.memo; rating = $rating }
        Invoke-Api POST "/api/inspections/$($entry.inspectionId)/wear-review" $review | Out-Null
        Write-Host "$product 후기를 남김"
    }
}

Write-Host "데모 계정 준비 완료"
