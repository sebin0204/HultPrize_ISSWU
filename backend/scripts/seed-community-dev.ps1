# 로컬 개발용, 배포 서버에서 실행 금지
# 후기 탭이 비어 보이지 않게 테스트 계정 3개를 만들고 데모 상품에 공유 후기를 넣음. 여러 번 실행해도 됨.
# 이메일은 example.com이고 비밀번호는 실행할 때 입력함. 파일에는 값을 저장하지 않음.
# 지우는 방법은 delete-community-dev.sql (backend/README.md 참고).
# Windows PowerShell 5.1에서 한글이 깨지지 않도록 이 파일은 UTF-8(BOM)으로 저장함.
param(
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"

if (([Uri]$BaseUrl).Host -notin @("localhost", "127.0.0.1")) {
    throw "로컬 서버에서만 실행함: $BaseUrl"
}

# 비슷한 감각이 보이는 경우와 아닌 경우가 모두 나오게 함 (데모 프로필: WOOL, PRICKLY_TEXTURE, NECK_TIGHT)
$accounts = @(
    @{ email = "community-dev1@example.com"; nickname = "하늘"; triggers = @("PRICKLY_TEXTURE", "WOOL"); reviews = @(
            @{ product = "2245061"; feeling = "UNCOMFORTABLE"; discomforts = @("PRICKLY_TEXTURE"); bodyParts = @("NECK"); rating = 2; content = "목 쪽이 따가워서 오래 못 입었어요" },
            @{ product = "3355094"; feeling = "COMFORTABLE"; discomforts = @(); bodyParts = @(); rating = 5; content = "부드럽고 하루 종일 편했어요" },
            @{ product = "2803591"; feeling = "UNCOMFORTABLE"; discomforts = @("PRICKLY_TEXTURE", "NECK_TIGHT"); bodyParts = @("NECK"); rating = 1; content = "입히자마자 목을 긁어서 바로 벗겼어요" }) },
    @{ email = "community-dev2@example.com"; nickname = "바람결"; triggers = @("NECK_TIGHT", "NECK_TAG"); reviews = @(
            @{ product = "2245061"; feeling = "UNCOMFORTABLE"; discomforts = @("NECK_TAG"); bodyParts = @("NECK"); rating = 3; content = "태그를 잘라내야 입을 수 있었어요" },
            @{ product = "3445861"; feeling = "COMFORTABLE"; discomforts = @(); bodyParts = @(); rating = 4; content = "허리 밴딩이 부드러워요" }) },
    @{ email = "community-dev3@example.com"; nickname = "콩이"; triggers = @("LINEN", "WARM_FABRIC"); reviews = @(
            @{ product = "3355094"; feeling = "COMFORTABLE"; discomforts = @(); bodyParts = @(); rating = 4; content = "촉감이 순해서 만족해요" },
            @{ product = "2752452"; feeling = "UNCOMFORTABLE"; discomforts = @("WARM_FABRIC"); bodyParts = @(); rating = 2; content = "실내에서는 너무 더웠어요" },
            @{ product = "3445861"; feeling = "UNCOMFORTABLE"; discomforts = @("WAIST_BAND"); bodyParts = @("WAIST"); rating = 3; content = "앉으면 허리가 조금 조여요" }) }
)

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

$secure = Read-Host "테스트 계정 비밀번호 (8자 이상, 영문+숫자)" -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
try {
    $password = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)

    foreach ($account in $accounts) {
        $headers.Clear()
        $email = $account.email
        $login = Invoke-Api POST "/api/auth/login" @{ email = $email; password = $password } @(401)
        if ($login.status -eq 401) {
            $signup = @{ nickname = $account.nickname; email = $email; password = $password }
            $login = Invoke-Api POST "/api/auth/signup" $signup @(409)
            if ($login.status -eq 409) {
                throw "$email 계정이 다른 비밀번호로 있음. delete-community-dev.sql로 지우고 다시 실행함"
            }
            Write-Host "$email 계정을 만듦"
        }
        $headers.Authorization = "Bearer " + $login.body.accessToken
        Invoke-Api PUT "/api/profile" @{ triggers = $account.triggers } | Out-Null

        $existing = @{}
        foreach ($entry in @((Invoke-Api GET "/api/inspections").body.inspections)) {
            $url = (Invoke-Api GET "/api/inspections/$($entry.inspectionId)").body.product.url
            if ($url -match "/products/(\d+)$") { $existing[$Matches[1]] = $entry }
        }

        foreach ($review in $account.reviews) {
            $product = $review.product
            $entry = $existing[$product]
            if ($null -eq $entry) {
                $url = "https://www.29cm.co.kr/products/$product"
                $created = (Invoke-Api POST "/api/inspections" @{ url = $url }).body
                $entry = @{ inspectionId = $created.inspectionId; wearReviewed = $false }
            }
            $path = "/api/inspections/$($entry.inspectionId)/wear-review"
            if ($entry.wearReviewed) {
                Invoke-Api PUT "$path/shared" @{ shared = $true } | Out-Null
            } else {
                $body = @{ feeling = $review.feeling; discomforts = $review.discomforts; bodyParts = $review.bodyParts
                    rating = $review.rating; content = $review.content; shared = $true }
                Invoke-Api POST $path $body | Out-Null
                Write-Host "$($account.nickname): $product 공유 후기를 남김"
            }
        }
    }
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    $password = $null
    $headers.Clear()
}

Write-Host "후기 탭 테스트 데이터 준비 완료"
