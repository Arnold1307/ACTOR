# Checks Docker compose status
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$composeDir = Resolve-Path "$scriptDir/../../../../"

Write-Host "Checking Docker Compose containers in $composeDir..." -ForegroundColor Cyan
Push-Location $composeDir
try {
    docker compose ps
} finally {
    Pop-Location
}
