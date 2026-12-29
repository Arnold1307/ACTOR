# Compiles and bundles frontend
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$frontendDir = Resolve-Path "$scriptDir/../../../../frontend"

Write-Host "Compiling ACTOR Frontend in $frontendDir..." -ForegroundColor Cyan
Push-Location $frontendDir
try {
    npm run build
} finally {
    Pop-Location
}
