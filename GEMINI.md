# GEMINI.md — ACTOR Project Guide

## Overview

**ACTOR** (Agentic Collaboration Tool for Organized Runtimes) is an Electron desktop application tailored for software engineering teams. It bridges task management (Kanban, Sprints, Backlog) with autonomous multi-agent pipelines and VCS integrations (GitHub, GitLab, Bitbucket).

Every Kanban column corresponds to an AI specialist agent:
```
REQUIREMENT_ENGINEER → ANALYST → RESEARCHER → ARCHITECT → CODER → TESTER → SECURITY_REVIEWER → DEVOPS
```

---

## Tech Stack

| Layer | Technologies | Location |
|---|---|---|
| **Frontend** | Electron 45, React 19.3, TypeScript 7, Vite 8, Zustand 5, Tailwind CSS 4, Electron-Vite 6, Lucide-React | `/frontend` |
| **Backend** | Java 25, Spring Boot 4.2.0, Spring Security + JWT, Spring Data JPA/Hibernate 7, Spring AI 2.1.0, Flyway 13.11.1, springdoc 3.2.1, Jackson 2.22.4, OkHttp 5.5.1, Testcontainers 2.0.5 | `/backend` |
| **Database** | PostgreSQL 16 + `pgvector` | `docker-compose.yml` |
| **Infrastructure** | Docker Compose (PostgreSQL, ClamAV, Docling), GitHub Actions CI | `/` |
| **LLM & Agent Run** | Claude API (Anthropic SDK), OpenAI API, Claude Code CLI / Spring AI pipeline | Backend / IPC |

---

## Repository Structure

```text
ACTOR/
├── .agents/                 → AGY Customization root
│   ├── rules/               → Scoped workspace rules (coding standards, frontend, backend, devops)
│   ├── skills/              → Operational skills & scripts (frontend-dev, backend-dev, infra-devops, etc.)
│   ├── agents/              → Role definitions for subagents
│   └── docs/                → Mirror of canonical `.claude/docs/`; sync via `scripts/sync-agent-docs.ps1`
├── .claude/docs/            → Canonical project, architecture, and planning documentation
├── frontend/                → Electron + React desktop frontend
│   ├── src/main/            → Electron main process (BrowserWindow, IPC, startup, store)
│   ├── src/preload/         → Preload script with secure contextBridge
│   ├── src/renderer/        → React UI components (DDD domain folders: identity, team, work, collaboration, integration, shared)
│   ├── GEMINI.md            → Frontend-specific guidelines & architecture
│   └── package.json         → Scripts: dev, build, preview, test (Vitest)
├── backend/                 → Spring Boot 4 Java backend (DDD structure)
│   ├── src/main/java/com/actor/
│   │   ├── identity/        → User & Auth domains
│   │   ├── team/            → Team management
│   │   ├── work/            → Sprint, Backlog, Task, Agent execution
│   │   ├── collaboration/   → Team messaging & Document management
│   │   ├── integration/     → VCS (GitHub/GitLab), MCP, pgvector RAG
│   │   ├── llm/             → Anthropic & OpenAI LLM clients, Prompt builder
│   │   └── shared/          → Security, Config, Exceptions, Mappers
│   ├── GEMINI.md            → Backend-specific guidelines & architecture
│   └── pom.xml              → Maven build specification
├── docker-compose.yml       → PostgreSQL with pgvector, Docling, ClamAV
├── GEMINI.md                → This root instruction file
└── AGENTS.md                → Agent compatibility index
```

---

## Core Engineering Rules

### 1. Security & Desktop Isolation
- **Electron Security**: `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`. Never disable these.
- **Process Spawning**: Always use `spawn()` with argument arrays. **Never** use `exec()` with string interpolation.
- **Token Storage**: Store JWT tokens in `electron-store` via IPC (`window.electron.getAuthToken/setAuthToken`) — **never** in `localStorage`.
- **Zero Hardcoded Secrets**: Secrets and API keys must resolve via environment variables (`.env`). Never commit credentials.

### 2. Backend & Database Standards
- **Strict DTO Usage**: Always return and accept DTOs across API boundaries; never serialize JPA entities directly.
- **Transactions & Security**: Use `@Transactional` on all multi-step mutation methods. Enforce `@PreAuthorize("@teamSecurity.isMember(#teamId)")` on team endpoints.
- **Input Validation**: Annotate all incoming request models with `@Valid`, `@NotBlank`, `@Size`, etc.
- **Database Evolution**: Use Flyway migrations under `backend/src/main/resources/db/migration/`. `ddl-auto` is strictly set to `validate`.
- **Logging**: Use SLF4J (`@Slf4j`) with structured parameter placeholders. Avoid `System.out.println`.

### 3. Frontend Architecture
- **State & API**: Component logic communicates via `useAppStore` actions — never invoke API clients directly inside UI components.
- **Optimistic Updates**: Use `findTask()` and `patchTask()` helpers for fluid Kanban drag-and-drop operations.
- **Styling**: Tailwind CSS 4 uses theme tokens declared in `frontend/src/renderer/src/assets/index.css` (or main CSS) via `@theme`. No `tailwind.config.js`.

---

## Development & Build Commands

### Frontend
```bash
# Navigate to frontend
cd frontend

# Run Vite dev server with Electron
npm run dev

# Run Vitest test suite
npm test

# Build production distribution
npm run build
```

### Backend
```bash
# Navigate to backend
cd backend

# Compile without running tests
mvn compile -DskipTests

# Run unit and integration tests
mvn test

# Start Spring Boot application locally
mvn spring-boot:run
```

### Infrastructure (Docker)
```bash
# Start PostgreSQL (pgvector) in background
docker compose up -d postgres

# Check status of containers
docker compose ps

# Stop all containers
docker compose down
```

---

## Detailed Documentation Map

The canonical documentation is [.claude/docs/](.claude/docs); `.agents/docs/` is a synchronized mirror updated with `scripts/sync-agent-docs.ps1`.

All detailed specifications are indexed in [.agents/docs/](.agents/docs):

| Topic | File | Summary |
|---|---|---|
| Project Overview | [.agents/docs/overview.md](.agents/docs/overview.md) | Vision, features, and core architecture |
| Use Cases & Workflows | [.agents/docs/usecases.md](.agents/docs/usecases.md) | Implemented workflows UC-1 through UC-9 |
| System Architecture | [.agents/docs/design.md](.agents/docs/design.md) | Architecture layers, IPC, and security model |
| Domain Model | [.agents/docs/domain-model.md](.agents/docs/domain-model.md) | Entity relationships, schemas, and enums |
| REST API Contracts | [.agents/docs/api.md](.agents/docs/api.md) | Endpoints, query parameters, and DTO contracts |
| Agent Flows & Pipeline | [.agents/docs/agent-flows.md](.agents/docs/agent-flows.md) | LLM sequence flows, coder agent, and RAG |
| Frontend Architecture | [.agents/docs/frontend.md](.agents/docs/frontend.md) | Electron/React stack, IPC bridge, component hierarchy |
| Database & pgvector RAG | [.agents/docs/database-rag.md](.agents/docs/database-rag.md) | Flyway scripts, schema, vector search |
| Security Model | [.agents/docs/security.md](.agents/docs/security.md) | Auth, encryption, JWT blocklist, and Electron boundaries |
| Roadmap & Next Steps | [.agents/docs/roadmap.md](.agents/docs/roadmap.md) | Implementation milestones and planned features |
| Tasks & Sprint Status | [.agents/docs/tasks.md](.agents/docs/tasks.md) | Current development tasks and progress |
