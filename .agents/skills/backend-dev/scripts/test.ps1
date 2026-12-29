# Runs backend test suite
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Resolve-Path "$scriptDir/../../../../backend"

Write-Host "Running ACTOR Backend tests in $backendDir..." -ForegroundColor Cyan
mvn -f "$backendDir/pom.xml" test
