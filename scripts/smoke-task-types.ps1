$ErrorActionPreference='Continue'
$headers=@{'x-user-id'='1'}
$tmp = "tmp-task-types-$([guid]::NewGuid().ToString('N')).txt"
Set-Content $tmp "task type smoke $(Get-Date -Format o)"
$dbId=$null
$fileId=$null

function Wait-TaskTerminal([string]$taskId,[int]$maxPoll=20){
  for($i=0; $i -lt $maxPoll; $i++){
    Start-Sleep -Seconds 2
    try {
      $t = Invoke-RestMethod -Uri "http://localhost:8085/api/tasks/$taskId" -Method Get -TimeoutSec 10
      $status = $t.data.status
      $progress = $t.data.progress
      $msg = $t.data.message
      Write-Host "TASK=$taskId POLL_$i STATUS=$status PROGRESS=$progress MSG=$msg"
      if($status -in @('completed','failed','cancelled')) { return $status }
    } catch {
      Write-Host "TASK=$taskId POLL_$i ERR=$($_.Exception.Message)"
    }
  }
  return 'timeout'
}

try {
  $createBody = @{ database_name = "task-types-$(Get-Random)"; description='task types smoke'; kb_type='milvus' } | ConvertTo-Json
  $create = Invoke-RestMethod -Uri 'http://localhost:8084/api/knowledge/databases' -Method Post -Headers $headers -ContentType 'application/json' -Body $createBody -TimeoutSec 20
  $dbId = $create.data.dbId
  Write-Host "DB_ID=$dbId"

  $uploadRaw = curl.exe -s -X POST "http://localhost:8084/api/knowledge/files/upload?dbId=$dbId" -H "x-user-id: 1" -F "file=@$tmp;type=text/plain;filename=smoke.txt"
  $upload = $uploadRaw | ConvertFrom-Json
  if(-not $upload.success){ throw "UPLOAD_FAIL code=$($upload.code) msg=$($upload.message)" }
  $fileId = $upload.data.fileId
  Write-Host "FILE_ID=$fileId"

  $indexTaskReq = @{ taskType='knowledge_index'; userId=1; priority=5; params=@{ dbId=$dbId; fileId=$fileId; parserType='default' } } | ConvertTo-Json -Depth 6
  $indexTaskResp = Invoke-RestMethod -Uri 'http://localhost:8085/api/tasks' -Method Post -ContentType 'application/json' -Body $indexTaskReq -TimeoutSec 20
  $indexTaskId = $indexTaskResp.data.taskId
  Write-Host "INDEX_TASK_ID=$indexTaskId"
  $indexStatus = Wait-TaskTerminal -taskId $indexTaskId
  Write-Host "INDEX_TASK_FINAL=$indexStatus"

  $ingestTaskReq = @{ taskType='knowledge_ingest'; userId=1; priority=5; params=@{ dbId=$dbId; fileId=$fileId; parserType='default' } } | ConvertTo-Json -Depth 6
  $ingestTaskResp = Invoke-RestMethod -Uri 'http://localhost:8085/api/tasks' -Method Post -ContentType 'application/json' -Body $ingestTaskReq -TimeoutSec 20
  $ingestTaskId = $ingestTaskResp.data.taskId
  Write-Host "INGEST_TASK_ID=$ingestTaskId"
  $ingestStatus = Wait-TaskTerminal -taskId $ingestTaskId
  Write-Host "INGEST_TASK_FINAL=$ingestStatus"
}
catch {
  Write-Host "SMOKE_ERR=$($_.Exception.Message)"
  if($_.ErrorDetails.Message){ Write-Host "SMOKE_ERR_BODY=$($_.ErrorDetails.Message)" }
}
finally {
  if($fileId -and $dbId){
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
  if(Test-Path $tmp){ Remove-Item $tmp -Force }
}
