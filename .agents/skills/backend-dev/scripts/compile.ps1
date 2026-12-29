# Compiles backend without running tests
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Resolve-Path "$scriptDir/../../../../backend"

Write-Host "Compiling ACTOR Backend in $backendDir..." -ForegroundColor Cyan
mvn -f "$backendDir/pom.xml" compile -DskipTests
