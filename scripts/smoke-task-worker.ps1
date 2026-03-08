$ErrorActionPreference='Continue'
$headers=@{'x-user-id'='1'}
$tmp = "tmp-task-smoke-$([guid]::NewGuid().ToString('N')).txt"
Set-Content $tmp "task worker smoke $(Get-Date -Format o)"
$dbId=$null
$fileId=$null
$taskId=$null

try {
  $createBody = @{ database_name = "task-smoke-$(Get-Random)"; description='task worker smoke'; kb_type='milvus' } | ConvertTo-Json
  $create = Invoke-RestMethod -Uri 'http://localhost:8084/api/knowledge/databases' -Method Post -Headers $headers -ContentType 'application/json' -Body $createBody -TimeoutSec 20
  $dbId = $create.data.dbId
  Write-Host "DB_ID=$dbId"

  $uploadRaw = curl.exe -s -X POST "http://localhost:8084/api/knowledge/files/upload?dbId=$dbId" -H "x-user-id: 1" -F "file=@$tmp;type=text/plain;filename=smoke.txt"
  $upload = $uploadRaw | ConvertFrom-Json
  if(-not $upload.success){ throw "UPLOAD_FAIL code=$($upload.code) msg=$($upload.message)" }
  $fileId = $upload.data.fileId
  Write-Host "FILE_ID=$fileId"

  $procBody = @{ fileId=$fileId; parserType='default'; options=@{} } | ConvertTo-Json -Depth 5
  $proc = Invoke-RestMethod -Uri "http://localhost:8084/api/knowledge/files/process?dbId=$dbId" -Method Post -Headers $headers -ContentType 'application/json' -Body $procBody -TimeoutSec 20
  $taskId = $proc.data
  Write-Host "TASK_ID=$taskId"

  for($i=0; $i -lt 20; $i++){
    Start-Sleep -Seconds 2
    try {
      $t = Invoke-RestMethod -Uri "http://localhost:8085/api/tasks/$taskId" -Method Get -TimeoutSec 10
      $status = $t.data.status
      $progress = $t.data.progress
      $msg = $t.data.message
      Write-Host "POLL_$i STATUS=$status PROGRESS=$progress MSG=$msg"
      if($status -in @('completed','failed','cancelled')) { break }
    } catch {
      Write-Host "POLL_$i TASK_QUERY_ERR=$($_.Exception.Message)"
    }
  }
}
catch {
  Write-Host "SMOKE_ERR=$($_.Exception.Message)"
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
