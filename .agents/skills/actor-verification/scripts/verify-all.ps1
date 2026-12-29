# Full ACTOR verification script
$ErrorActionPreference = "Continue"

Write-Host "==========================================" -ForegroundColor Cyan
Write-Host " Running ACTOR Full Platform Verification " -ForegroundColor Cyan
Write-Host "==========================================" -ForegroundColor Cyan

$root = Resolve-Path "$PSScriptRoot/../../../../"

# 1. Backend Compilation
Write-Host "`n[1/3] Compiling Backend (Java 21 / Maven)..." -ForegroundColor Yellow
mvn -f "$root/backend/pom.xml" compile -DskipTests
if ($LASTEXITCODE -eq 0) {
    Write-Host "[1/3] Backend compilation succeeded." -ForegroundColor Green
} else {
    Write-Host "[1/3] Backend compilation FAILED." -ForegroundColor Red
}

# 2. Frontend Build
Write-Host "`n[2/3] Building Frontend (Electron + React)..." -ForegroundColor Yellow
Push-Location "$root/frontend"
try {
    npm run build
    if ($LASTEXITCODE -eq 0) {
        Write-Host "[2/3] Frontend build succeeded." -ForegroundColor Green
    } else {
        Write-Host "[2/3] Frontend build FAILED." -ForegroundColor Red
    }
} finally {
    Pop-Location
}

# 3. Docker Compose Config Validation
Write-Host "`n[3/3] Validating Docker Compose configuration..." -ForegroundColor Yellow
Push-Location $root
try {
    # Use non-secret example values for parsing only; never fall back to runtime credentials.
    docker compose --env-file "$root/.env.example" config -q
    if ($LASTEXITCODE -eq 0) {
        Write-Host "[3/3] Docker Compose config valid." -ForegroundColor Green
    } else {
        Write-Host "[3/3] Docker Compose validation warning/error." -ForegroundColor Yellow
    }
} finally {
    Pop-Location
}

Write-Host "`nVerification complete." -ForegroundColor Cyan
