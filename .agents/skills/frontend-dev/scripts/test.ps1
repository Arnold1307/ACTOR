# Runs frontend tests via Vitest
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$frontendDir = Resolve-Path "$scriptDir/../../../../frontend"

Write-Host "Running ACTOR Frontend tests in $frontendDir..." -ForegroundColor Cyan
Push-Location $frontendDir
try {
    npm test
} finally {
    Pop-Location
}
