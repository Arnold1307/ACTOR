# Starts PostgreSQL container in background
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$composeDir = Resolve-Path "$scriptDir/../../../../"

Write-Host "Starting postgres container with pgvector..." -ForegroundColor Cyan
Push-Location $composeDir
try {
    docker compose up -d postgres
} finally {
    Pop-Location
}
