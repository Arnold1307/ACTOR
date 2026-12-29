# Runs frontend dev server
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$frontendDir = Resolve-Path "$scriptDir/../../../../frontend"

Write-Host "Starting ACTOR Frontend dev server in $frontendDir..." -ForegroundColor Cyan
Push-Location $frontendDir
try {
    npm run dev
} finally {
    Pop-Location
}
