---
trigger:
  path: "{docker-compose.yml,.github/**,Dockerfile,backend/Dockerfile}"
---

# DevOps & Infrastructure Rules

These rules apply when configuring containers, environment variables, CI/CD, or deployment files.

---

## 1. Container Architecture
- Primary local stack is defined in `docker-compose.yml`:
  - `postgres`: PostgreSQL 16 with pgvector (`pgvector/pgvector:pg16`) on port `5432`.
  - `backend`: ACTOR Spring Boot backend on port `8080`.
  - `docling`: Docling document conversion service on port `5001` (under profile `docling`).
  - `clamav`: ClamAV antivirus daemon on port `3310` (under profile `clamav`).

---

## 2. Secrets & Environment Variables
- Never commit active API keys, encryption keys, or passwords.
- Provide sensible defaults or documentation in `.env.example`.
- Key environment variables:
  - `JWT_SECRET`: 256-bit secret string for token signing
  - `ENCRYPTION_KEY`: 256-bit AES key for database field encryption
  - `ANTHROPIC_API_KEY`: API key for Anthropic Claude integration
  - `DB_USER` / `DB_PASSWORD`: PostgreSQL credentials

---

## 3. Verification Commands
- `docker compose ps`: Check container status and health.
- `docker compose up -d postgres`: Start the database container.
- `docker compose logs -f backend`: Follow logs for the backend container.
