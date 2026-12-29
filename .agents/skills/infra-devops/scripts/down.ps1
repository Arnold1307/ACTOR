# Stops Docker compose containers
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$composeDir = Resolve-Path "$scriptDir/../../../../"

Write-Host "Stopping Docker Compose containers..." -ForegroundColor Cyan
Push-Location $composeDir
try {
    docker compose down
} finally {
    Pop-Location
}
