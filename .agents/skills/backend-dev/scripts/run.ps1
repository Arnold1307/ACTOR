# Runs Spring Boot backend locally
$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$backendDir = Resolve-Path "$scriptDir/../../../../backend"

Write-Host "Starting ACTOR Spring Boot Backend in $backendDir..." -ForegroundColor Cyan
mvn -f "$backendDir/pom.xml" spring-boot:run
