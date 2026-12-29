---
name: backend-dev
description: Use this skill when compiling, testing, packaging, or running the ACTOR Spring Boot (Java 25) backend.
---

# Backend Development Skill

Provides procedures and scripts to compile, test, package, and run the ACTOR Spring Boot backend.

## Available Commands & Scripts

### 1. Compile & Syntax Check
Compiles Java sources without executing the test suite:
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/backend-dev/scripts/compile.ps1
```
Or directly:
```bash
mvn -f backend/pom.xml compile -DskipTests
```

### 2. Run Test Suite
Executes unit and integration tests (note: integration tests require Docker/Testcontainers):
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/backend-dev/scripts/test.ps1
```
Or directly:
```bash
mvn -f backend/pom.xml test
```

### 3. Launch Spring Boot Server
Starts the application locally on port 8080:
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/backend-dev/scripts/run.ps1
```
Or directly:
```bash
mvn -f backend/pom.xml spring-boot:run
```

## Diagnostics & Troubleshooting
- Ensure JDK 25 is set in your environment: `java -version`.
- If database connection fails, ensure PostgreSQL is running (`docker compose up -d postgres`).
- For Flyway checksum mismatches, inspect `src/main/resources/db/migration/`.
