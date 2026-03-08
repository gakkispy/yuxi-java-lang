param(
    [string]$ServiceUrl = "http://localhost:8084",
    [int]$UserId = 1,
    [string]$EnvFile = ".env",
    [string]$EmbeddingUrl = "https://api.siliconflow.cn/v1/embeddings",
    [string]$EmbeddingModel = "BAAI/bge-m3",
    [switch]$CompileFirst,
    [switch]$KeepArtifacts
)

$ErrorActionPreference = "Stop"

function Load-DotEnvFile {
    param([string]$Path)

    if (-not (Test-Path $Path)) {
        Write-Host "[WARN] .env file not found: $Path"
        return
    }

    Get-Content $Path | ForEach-Object {
        $line = $_.Trim()
        if (-not $line -or $line.StartsWith("#")) {
            return
        }

        $idx = $line.IndexOf("=")
        if ($idx -le 0) {
            return
        }

        $key = $line.Substring(0, $idx).Trim()
        $value = $line.Substring($idx + 1).Trim()

        if (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'"))) {
            $value = $value.Substring(1, $value.Length - 2)
        }

        [Environment]::SetEnvironmentVariable($key, $value, "Process")
    }
}

function Invoke-JsonApi {
    param(
        [string]$Method,
        [string]$Url,
        [string]$Body
    )

    $headers = @{ "x-user-id" = "$UserId" }
    if ($Body) {
        return Invoke-RestMethod -Uri $Url -Method $Method -Headers $headers -ContentType "application/json" -Body $Body -TimeoutSec 60
    }
    return Invoke-RestMethod -Uri $Url -Method $Method -Headers $headers -TimeoutSec 60
}

$root = Resolve-Path (Join-Path $PSScriptRoot "..")
Push-Location $root

$createdDbId = $null
$fileIds = @()
$tempFiles = @()

try {
    if ($CompileFirst) {
        Write-Host "[INFO] Compiling knowledge-service..."
        mvn -pl knowledge-service -DskipTests clean compile | Out-Host
    }

    Load-DotEnvFile -Path $EnvFile

    if ([string]::IsNullOrWhiteSpace($env:SILICONFLOW_API_KEY) -and -not [string]::IsNullOrWhiteSpace($env:siliconflow_api_key)) {
        $env:SILICONFLOW_API_KEY = $env:siliconflow_api_key
    }

    if ([string]::IsNullOrWhiteSpace($env:KNOWLEDGE_EMBEDDING_ENABLED)) {
        $env:KNOWLEDGE_EMBEDDING_ENABLED = "true"
    }
    if ([string]::IsNullOrWhiteSpace($env:KNOWLEDGE_EMBEDDING_API_URL)) {
        $env:KNOWLEDGE_EMBEDDING_API_URL = $EmbeddingUrl
    }
    if ([string]::IsNullOrWhiteSpace($env:KNOWLEDGE_EMBEDDING_MODEL)) {
        $env:KNOWLEDGE_EMBEDDING_MODEL = $EmbeddingModel
    }

    if ([string]::IsNullOrWhiteSpace($env:SILICONFLOW_API_KEY) -and [string]::IsNullOrWhiteSpace($env:KNOWLEDGE_EMBEDDING_API_KEY)) {
        throw "No embedding API key found. Provide SILICONFLOW_API_KEY (or siliconflow_api_key) or KNOWLEDGE_EMBEDDING_API_KEY in .env"
    }

    Write-Host "[INFO] Checking embedding provider connectivity..."
    $embedKey = if (-not [string]::IsNullOrWhiteSpace($env:KNOWLEDGE_EMBEDDING_API_KEY)) { $env:KNOWLEDGE_EMBEDDING_API_KEY } else { $env:SILICONFLOW_API_KEY }
    $embedBody = @{ model = $env:KNOWLEDGE_EMBEDDING_MODEL; input = "语义检索连通性测试" } | ConvertTo-Json -Compress
    $embedResp = Invoke-RestMethod -Uri $env:KNOWLEDGE_EMBEDDING_API_URL -Method Post -Headers @{ Authorization = "Bearer $embedKey"; "Content-Type" = "application/json" } -Body $embedBody -TimeoutSec 30
    if (-not $embedResp.data -or -not $embedResp.data[0].embedding) {
        throw "Embedding API returned empty vector"
    }
    $embeddingDim = $embedResp.data[0].embedding.Count

    Write-Host "[INFO] Running semantic retrieval regression..."
    $kbName = "semantic-real-" + (Get-Date -Format yyyyMMddHHmmss)
    $createPayload = @{ database_name = $kbName; description = "semantic-real-regression"; kb_type = "milvus" } | ConvertTo-Json -Compress
    $createKb = Invoke-JsonApi -Method "POST" -Url "$ServiceUrl/api/knowledge/databases" -Body $createPayload
    if (-not $createKb.success) {
        throw "Create KB failed: $($createKb | ConvertTo-Json -Compress)"
    }

    $createdDbId = $createKb.data.dbId

    $docs = @(
        @{ name = "cat.txt"; text = "猫是常见家庭宠物，喜欢抓老鼠，也常与人互动。" },
        @{ name = "car.txt"; text = "汽车发动机需要定期更换机油并检查火花塞。" },
        @{ name = "finance.txt"; text = "资产负债表用于展示企业财务状况。" },
        @{ name = "network.txt"; text = "TCP三次握手用于建立可靠连接。" },
        @{ name = "biology.txt"; text = "线粒体是细胞的能量工厂。" },
        @{ name = "astronomy.txt"; text = "木星是太阳系中体积最大的行星。" }
    )

    foreach ($doc in $docs) {
        $path = Join-Path $root "knowledge-service/tmp-$($doc.name)"
        Set-Content -Path $path -Value $doc.text -Encoding UTF8
        $tempFiles += $path

        $uploadRaw = curl.exe -s -X POST "$ServiceUrl/api/knowledge/files/upload?dbId=$createdDbId" -H "x-user-id: $UserId" -F "file=@$path"
        $upload = $uploadRaw | ConvertFrom-Json
        if (-not $upload.success) {
            throw "Upload failed for $($doc.name): $($upload | ConvertTo-Json -Compress)"
        }

        $fileIds += $upload.data.fileId
    }

    $indexBody = @{ fileIds = $fileIds; params = @{ parser_type = "default" } } | ConvertTo-Json -Compress
    $indexResult = Invoke-JsonApi -Method "POST" -Url "$ServiceUrl/api/knowledge/databases/$createdDbId/documents/index" -Body $indexBody
    if (-not $indexResult.success) {
        throw "Index failed: $($indexResult | ConvertTo-Json -Compress)"
    }

    $queries = @(
        "家里养的喵星人通常是什么类型的动物？",
        "哪份文档提到了会抓老鼠的宠物？",
        "与家庭宠物猫相关的信息在哪个文档里？"
    )

    $results = @()
    foreach ($query in $queries) {
        $queryBody = @{ query = $query; meta = @{ top_k = 1 } } | ConvertTo-Json -Compress
        $queryResult = Invoke-JsonApi -Method "POST" -Url "$ServiceUrl/api/knowledge/databases/$createdDbId/query" -Body $queryBody

        $mode = $null
        $topSource = $null
        if ($queryResult.data -and $queryResult.data.result) {
            $mode = $queryResult.data.result.mode
            if ($queryResult.data.result.hits -and $queryResult.data.result.hits.Count -gt 0) {
                $topSource = $queryResult.data.result.hits[0].source
            }
        }

        $results += [PSCustomObject]@{
            query = $query
            mode = $mode
            topSource = $topSource
            topIsCat = ($topSource -eq "tmp-cat.txt")
        }
    }

    $vectorCount = ($results | Where-Object { $_.mode -eq "vector" }).Count
    $catTopCount = ($results | Where-Object { $_.topIsCat }).Count

    $summary = [PSCustomObject]@{
        success = ($vectorCount -eq $queries.Count -and $catTopCount -eq $queries.Count)
        embeddingDim = $embeddingDim
        dbId = $createdDbId
        indexedFiles = $fileIds.Count
        vectorModeCount = $vectorCount
        catTopCount = $catTopCount
        results = $results
    }

    $summaryJson = $summary | ConvertTo-Json -Depth 6
    Write-Output $summaryJson

    if (-not $summary.success) {
        throw "Semantic regression failed: vectorModeCount=$vectorCount, catTopCount=$catTopCount"
    }
}
finally {
    if ($createdDbId) {
        foreach ($fileId in $fileIds) {
            try {
                curl.exe -s -X DELETE "$ServiceUrl/api/knowledge/databases/$createdDbId/documents/$fileId" -H "x-user-id: $UserId" | Out-Null
            }
            catch {
            }
        }

        if (-not $KeepArtifacts) {
            try {
                curl.exe -s -X DELETE "$ServiceUrl/api/knowledge/databases/$createdDbId" -H "x-user-id: $UserId" | Out-Null
            }
            catch {
            }
        }
    }

    if (-not $KeepArtifacts) {
        foreach ($file in $tempFiles) {
            Remove-Item -Path $file -ErrorAction SilentlyContinue
        }
    }

    Pop-Location
}
