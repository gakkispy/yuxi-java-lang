# PowerShell build script for Windows

param(
    [Parameter(Position=0)]
    [string]$Command = "help"
)

function Show-Help {
    Write-Host "`nYuxi-Know Java Microservices - Build Script" -ForegroundColor Cyan
    Write-Host "============================================`n" -ForegroundColor Cyan
    Write-Host "Usage: .\build.ps1 <command>`n" -ForegroundColor Yellow
    Write-Host "Commands:" -ForegroundColor Green
    Write-Host "  help          - Show this help message"
    Write-Host "  build         - Build all services"
    Write-Host "  clean         - Clean all build artifacts"
    Write-Host "  install       - Install all services to local Maven repo"
    Write-Host "  test          - Run tests for all services"
    Write-Host "  proto         - Generate code from proto files"
    Write-Host "  run-auth      - Run auth-service"
    Write-Host "  run-user      - Run user-service"
    Write-Host "  docker-up     - Start all infrastructure services"
    Write-Host "  docker-down   - Stop all Docker services"
    Write-Host "  dev-setup     - Setup complete dev environment"
    Write-Host ""
}

function Build-All {
    Write-Host "Building all services..." -ForegroundColor Green
    mvn clean package -DskipTests
}

function Clean-All {
    Write-Host "Cleaning all build artifacts..." -ForegroundColor Green
    mvn clean
}

function Install-All {
    Write-Host "Installing all services..." -ForegroundColor Green
    mvn clean install
}

function Test-All {
    Write-Host "Running tests..." -ForegroundColor Green
    mvn test
}

function Generate-Proto {
    Write-Host "Generating code from proto files..." -ForegroundColor Green
    Push-Location proto
    mvn clean compile
    Pop-Location
}

function Run-AuthService {
    Write-Host "Running auth-service..." -ForegroundColor Green
    Push-Location auth-service
    mvn spring-boot:run
    Pop-Location
}

function Run-UserService {
    Write-Host "Running user-service..." -ForegroundColor Green
    Push-Location user-service
    mvn spring-boot:run
    Pop-Location
}

function Start-Docker {
    Write-Host "Starting all infrastructure services..." -ForegroundColor Green
    Push-Location ..
    docker compose up -d nacos postgres redis milvus neo4j minio
    Pop-Location
}

function Stop-Docker {
    Write-Host "Stopping all Docker services..." -ForegroundColor Green
    Push-Location ..
    docker compose down
    Pop-Location
}

function Setup-Dev {
    Write-Host "Setting up development environment..." -ForegroundColor Cyan
    Start-Docker
    Start-Sleep -Seconds 10
    Generate-Proto
    Install-All
    Write-Host "`nDevelopment environment ready!" -ForegroundColor Green
}

# Main script
switch ($Command.ToLower()) {
    "help" { Show-Help }
    "build" { Build-All }
    "clean" { Clean-All }
    "install" { Install-All }
    "test" { Test-All }
    "proto" { Generate-Proto }
    "run-auth" { Run-AuthService }
    "run-user" { Run-UserService }
    "docker-up" { Start-Docker }
    "docker-down" { Stop-Docker }
    "dev-setup" { Setup-Dev }
    default {
        Write-Host "Unknown command: $Command" -ForegroundColor Red
        Show-Help
    }
}
