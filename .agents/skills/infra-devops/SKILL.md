---
name: infra-devops
description: Use this skill when inspecting, starting, stopping, or managing Docker containers (PostgreSQL pgvector, Docling, ClamAV) for the ACTOR platform.
---

# Infrastructure & DevOps Skill

Provides instructions and scripts to manage Docker containers and infrastructure services defined in `docker-compose.yml`.

## Services
- `postgres`: PostgreSQL 16 with pgvector extension (Port `5432`)
- `backend`: ACTOR Spring Boot backend container (Port `8080`)
- `docling`: Document extraction service (Port `5001`, Profile `docling`)
- `clamav`: Antivirus daemon (Port `3310`, Profile `clamav`)

## Available Commands & Scripts

### 1. Check Container Health & Status
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/infra-devops/scripts/status.ps1
```
Or directly:
```bash
docker compose ps
```

### 2. Start PostgreSQL Container
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/infra-devops/scripts/up.ps1
```
Or directly:
```bash
docker compose up -d postgres
```

### 3. Stop All Containers
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/infra-devops/scripts/down.ps1
```
Or directly:
```bash
docker compose down
```
