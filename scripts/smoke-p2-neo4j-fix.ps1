$ErrorActionPreference='Continue'
Write-Host 'SMOKE_START'
$headers=@{'x-user-id'='1'}
$tmpFile = Join-Path $PWD "tmp-smoke-$([guid]::NewGuid().ToString('N')).txt"
Set-Content -Path $tmpFile -Value "neo4j-password-fixed-smoke $(Get-Date -Format o)" -Encoding UTF8
$dbId=$null
$fileId=$null
try {
  $createBody = @{ database_name = "p2-smoke-$(Get-Random)"; description = 'P2 smoke after neo4j fix'; kb_type='milvus' } | ConvertTo-Json
  $createResp = Invoke-RestMethod -Uri 'http://localhost:8084/api/knowledge/databases' -Method Post -Headers $headers -ContentType 'application/json' -Body $createBody -TimeoutSec 20
  $dbId = $createResp.data.dbId
  Write-Host "DB_ID=$dbId"

  $uploadRaw = curl.exe -s -X POST "http://localhost:8084/api/knowledge/files/upload?dbId=$dbId" -H "x-user-id: 1" -F "file=@$tmpFile;type=text/plain;filename=smoke.txt"
  $uploadResp = $uploadRaw | ConvertFrom-Json
  if (-not $uploadResp.success -or -not $uploadResp.data) {
    throw "UPLOAD_FAILED code=$($uploadResp.code) msg=$($uploadResp.message)"
  }
  $fileId = $uploadResp.data.fileId
  Write-Host "FILE_ID=$fileId"

  $indexBody = @{ fileIds=@($fileId); params=@{} } | ConvertTo-Json -Depth 6
  $indexResp = Invoke-RestMethod -Uri "http://localhost:8084/api/knowledge/databases/$dbId/documents/index" -Method Post -Headers $headers -ContentType 'application/json' -Body $indexBody -TimeoutSec 90
  Write-Host "INDEX_OK=$($indexResp.success)"

  $graphId=$null
  for($i=0; $i -lt 24; $i++){
    Start-Sleep -Seconds 5
    $kb = Invoke-RestMethod -Uri "http://localhost:8084/api/knowledge/databases/$dbId" -Method Get -Headers $headers -TimeoutSec 20
    $graphId = $kb.data.additionalParams.graph_id
    if($graphId){ break }
    Write-Host "POLL_$i=NO_GRAPH_ID"
  }

  if(-not $graphId){ throw 'GRAPH_ID_NOT_FOUND_IN_ADDITIONAL_PARAMS' }
  Write-Host "GRAPH_ID=$graphId"

  $qBody = @{ keyword='neo4j-password-fixed-smoke'; threshold=0.2; hops=2; max_nodes=20 } | ConvertTo-Json
  try {
    $sem = Invoke-RestMethod -Uri "http://localhost:8087/api/graph/$graphId/query/semantic" -Method Post -ContentType 'application/json' -Body $qBody -TimeoutSec 30
    Write-Host 'GRAPH_SEMANTIC_OK=YES'
    Write-Host "GRAPH_SEMANTIC_LEN=$(([string]$sem.data).Length)"
  } catch {
    Write-Host "GRAPH_SEMANTIC_OK=NO ERR=$($_.Exception.Message)"
  }

  try {
    $stats = Invoke-RestMethod -Uri "http://localhost:8087/api/graph/$graphId/stats" -Method Get -TimeoutSec 20
    Write-Host "GRAPH_STATS_OK=YES NODES=$($stats.data.nodeCount) EDGES=$($stats.data.edgeCount)"
  } catch {
    Write-Host "GRAPH_STATS_OK=NO ERR=$($_.Exception.Message)"
  }
}
catch {
  Write-Host "SMOKE_ERR=$($_.Exception.Message)"
}
finally {
  if($fileId){
    try {
      Invoke-RestMethod -Uri "http://localhost:8084/api/knowledge/databases/$dbId/documents/$fileId" -Method Delete -Headers $headers -TimeoutSec 20 | Out-Null
      Write-Host 'FILE_CLEANUP=OK'
    } catch {
      Write-Host "FILE_CLEANUP=ERR $($_.Exception.Message)"
    }
  }
  if($dbId){
    try {
      Invoke-RestMethod -Uri "http://localhost:8084/api/knowledge/databases/$dbId" -Method Delete -Headers $headers -TimeoutSec 20 | Out-Null
      Write-Host 'DB_CLEANUP=OK'
    } catch {
      Write-Host "DB_CLEANUP=ERR $($_.Exception.Message)"
    }
  }
  if(Test-Path $tmpFile){ Remove-Item $tmpFile -Force }
  Write-Host 'SMOKE_END'
}
