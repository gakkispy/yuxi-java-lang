# PowerShell script to clean up gRPC files
# Run this from the java/ directory

Write-Host "===== gRPC Cleanup Script =====" -ForegroundColor Cyan

# Check if we're in the right directory
if (-not (Test-Path "pom.xml")) {
    Write-Host "Error: Please run this script from the java/ directory" -ForegroundColor Red
    exit 1
}

Write-Host "`nStarting gRPC cleanup..." -ForegroundColor Yellow

# 1. Remove proto module
Write-Host "`n[1/3] Removing proto module..." -ForegroundColor Green
if (Test-Path "proto") {
    Remove-Item -Recurse -Force "proto"
    Write-Host "  ✓ Removed proto/ directory" -ForegroundColor Green
} else {
    Write-Host "  - proto/ directory not found (already removed?)" -ForegroundColor Gray
}

# 2. Remove grpc directories from all services
Write-Host "`n[2/3] Removing gRPC service implementations..." -ForegroundColor Green

$services = @(
    @{name="auth-service"; path="auth-service/src/main/java/com/yuxi/auth/grpc"},
    @{name="user-service"; path="user-service/src/main/java/com/yuxi/userservice/grpc"},
    @{name="chat-service"; path="chat-service/src/main/java/com/yuxi/chatservice/grpc"},
    @{name="knowledge-service"; path="knowledge-service/src/main/java/com/yuxi/knowledgeservice/grpc"},
    @{name="graph-service"; path="graph-service/src/main/java/com/yuxi/graphservice/grpc"},
    @{name="system-service"; path="system-service/src/main/java/com/yuxi/systemservice/grpc"},
    @{name="task-service"; path="task-service/src/main/java/com/yuxi/taskservice/grpc"},
    @{name="agent-service"; path="agent-service/src/main/java/com/yuxi/agentservice/agent/grpc"}
)

$removedCount = 0
foreach ($service in $services) {
    if (Test-Path $service.path) {
        Remove-Item -Recurse -Force $service.path
        Write-Host "  ✓ Removed gRPC files from $($service.name)" -ForegroundColor Green
        $removedCount++
    } else {
        Write-Host "  - $($service.name): gRPC files not found" -ForegroundColor Gray
    }
}

# 3. Verify cleanup
Write-Host "`n[3/3] Verifying cleanup..." -ForegroundColor Green

# Check for remaining .proto files
$protoFiles = Get-ChildItem -Recurse -Filter "*.proto" -ErrorAction SilentlyContinue
if ($protoFiles.Count -eq 0) {
    Write-Host "  ✓ No .proto files found" -ForegroundColor Green
} else {
    Write-Host "  ⚠ Warning: Found $($protoFiles.Count) .proto files:" -ForegroundColor Yellow
    $protoFiles | ForEach-Object { Write-Host "    - $($_.FullName)" -ForegroundColor Yellow }
}

# Check for remaining grpc directories
$grpcDirs = Get-ChildItem -Recurse -Directory -Filter "grpc" -ErrorAction SilentlyContinue | 
    Where-Object { $_.FullName -like "*\src\main\java\*" }
if ($grpcDirs.Count -eq 0) {
    Write-Host "  ✓ No gRPC directories found" -ForegroundColor Green
} else {
    Write-Host "  ⚠ Warning: Found $($grpcDirs.Count) gRPC directories:" -ForegroundColor Yellow
    $grpcDirs | ForEach-Object { Write-Host "    - $($_.FullName)" -ForegroundColor Yellow }
}

# Summary
Write-Host "`n===== Cleanup Summary =====" -ForegroundColor Cyan
Write-Host "  • Proto module: removed" -ForegroundColor Green
Write-Host "  • gRPC service files: $removedCount services cleaned" -ForegroundColor Green
Write-Host "`n✅ gRPC cleanup completed!" -ForegroundColor Green

Write-Host "`nNext steps:" -ForegroundColor Yellow
Write-Host "  1. Manually update java/pom.xml to remove:" -ForegroundColor White
Write-Host "     - <module>proto</module> from <modules>" -ForegroundColor Gray
Write-Host "     - protobuf-maven-plugin.version property" -ForegroundColor Gray
Write-Host "     - proto dependency from dependencyManagement" -ForegroundColor Gray
Write-Host "     - protobuf-maven-plugin from pluginManagement" -ForegroundColor Gray
Write-Host "     - os-maven-plugin extension" -ForegroundColor Gray
Write-Host "`n  2. Run: mvn clean install" -ForegroundColor White
Write-Host "`n  3. Commit changes: git add -A && git commit -m 'chore: remove gRPC files'" -ForegroundColor White

Write-Host "`nSee GRPC_CLEANUP_GUIDE.md for detailed instructions." -ForegroundColor Cyan
