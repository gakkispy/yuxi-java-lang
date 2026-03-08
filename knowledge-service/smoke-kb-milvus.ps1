param(
    [string]$BaseUrl = "http://localhost:8084",
    [int]$UserId = 1
)

$ErrorActionPreference = "Stop"

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Url,
        [string]$Body = $null
    )

    if ($null -ne $Body) {
        return curl.exe -s -X $Method $Url -H "Content-Type: application/json" -H "x-user-id: $UserId" -d $Body
    }

    return curl.exe -s -X $Method $Url -H "x-user-id: $UserId"
}

Write-Host "[1/4] Check Swagger endpoints..."
$apiCode = curl.exe -s -o NUL -w "%{http_code}" "$BaseUrl/v3/api-docs"
$uiCode = curl.exe -s -o NUL -w "%{http_code}" "$BaseUrl/swagger-ui/index.html"
if ($apiCode -ne "200" -or $uiCode -ne "200") {
    throw "Swagger check failed: /v3/api-docs=$apiCode, /swagger-ui/index.html=$uiCode"
}
Write-Host "  OK /v3/api-docs=$apiCode, /swagger-ui/index.html=$uiCode"

$kbName = "smoke-kb-$(Get-Date -Format yyyyMMddHHmmss)"
$payload = @{ name = $kbName; description = "smoke"; kbType = "milvus" } | ConvertTo-Json
$dbId = $null

try {
    Write-Host "[2/4] Create knowledge base..."
    $createRaw = Invoke-Api -Method "POST" -Url "$BaseUrl/api/knowledge/create" -Body $payload
    $createObj = $createRaw | ConvertFrom-Json
    if (-not $createObj.success) {
        throw "Create failed: $createRaw"
    }
    $dbId = $createObj.data.dbId
    Write-Host "  OK dbId=$dbId"

    Write-Host "[3/4] Get knowledge base..."
    $getRaw = Invoke-Api -Method "GET" -Url "$BaseUrl/api/knowledge/$dbId"
    $getObj = $getRaw | ConvertFrom-Json
    if (-not $getObj.success) {
        throw "Get failed: $getRaw"
    }
    Write-Host "  OK name=$($getObj.data.name), kbType=$($getObj.data.kbType)"
}
finally {
    if ($null -ne $dbId) {
        Write-Host "[4/4] Delete knowledge base..."
        $deleteRaw = Invoke-Api -Method "DELETE" -Url "$BaseUrl/api/knowledge/$dbId"
        $deleteObj = $deleteRaw | ConvertFrom-Json
        if (-not $deleteObj.success) {
            throw "Delete failed: $deleteRaw"
        }
        Write-Host "  OK dbId=$dbId"
    }
}

Write-Host "Smoke test passed."
