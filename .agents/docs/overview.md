# ACTOR — Project Overview

## What is ACTOR?

**ACTOR** (Agentic Collaboration Tool for Organized Runtimes) is an Electron desktop application for software development teams. It combines a Kanban task board with an AI agent pipeline, turning the classic column-based workflow into a structured multi-agent processing system.

The core idea: **every Kanban column is an AI agent**. When a developer moves a task from "Backlog" to "Architect", an AI architect agent is ready to analyze the task and generate architectural decisions — without leaving the board.

---

## Vision

Replace the fragmented workflow of Jira + ChatGPT + GitHub by unifying:
- **Task management** (Kanban, Sprint planning, Backlog)
- **AI-assisted analysis** (8 specialized agents per development phase)
- **Code generation** (Coder agent pushes branches and PRs automatically)
- **Team collaboration** (shared chat, document library)
- **VCS integration** (GitHub, GitLab, Bitbucket)

**Target users:** Small to mid-sized software teams (5–30 people) using agile workflows.

---

## Core Features (Implemented in Frontend)

### 1. Kanban Board with Agent Pipeline
The board has 8 fixed columns, each mapped to a specialist AI agent:

```
REQUIREMENT_ENGINEER → ANALYST → RESEARCHER → ARCHITECT → CODER → TESTER → SECURITY_REVIEWER → DEVOPS
```

- Drag & drop tasks between columns (optimistic updates)
- Agent auto-selects when task moves to a column
- Agent output saved as task comments

### 2. AI Agents (8 specialist roles)

| Agent                | Column               | Purpose                                   |
|----------------------|----------------------|-------------------------------------------|
| Requirements Engineer| REQUIREMENT_ENGINEER | User stories, acceptance criteria         |
| Business Analyst     | ANALYST              | Feasibility, technical analysis           |
| Researcher           | RESEARCHER           | Technology research, options comparison   |
| Solution Architect   | ARCHITECT            | Architecture decisions, ADRs              |
| Coder                | CODER                | Code generation, branch creation, PRs     |
| Tester               | TESTER               | Test plans, test cases                    |
| Security Reviewer    | SECURITY_REVIEWER    | OWASP checks, vulnerability analysis      |
| DevOps Engineer      | DEVOPS               | CI/CD, infrastructure, deployment         |

### 3. Coder Agent (VCS Integration)
- Generates complete, production-ready code from task description
- Creates a branch in the team's GitHub/GitLab/Bitbucket repository
- Pushes generated files automatically
- Opens a Pull Request with task title and description

### 4. Sprint & Backlog Management
- Create and manage sprints with start/end dates and goals
- Backlog for unassigned tasks
- Move tasks from backlog into active sprint
- Sprint status: PLANNED → ACTIVE → COMPLETED

### 5. RAG-Powered Agent Context
- All tasks, agent comments, and team documents are embedded (OpenAI `text-embedding-3-small`)
- When an agent processes a task, similar documents are retrieved via pgvector
- Agent prompts are automatically enriched with relevant team knowledge

### 6. Document Library (DocLib)
- Four scopes: **Unternehmen** (company-wide), **Team** (admin-managed), **Gruppe** (tagged groups), **Persönlich** (private)
- Upload PDF, TXT, Markdown, Word documents (≤ 20 MB) or write Markdown inline
- All members can upload to COMPANY, GROUP, and PERSONAL scopes; TEAM scope requires TEAM_ADMIN
- Full-text indexed for RAG — agents automatically use relevant docs
- GROUP documents optionally tagged with a `groupName` (e.g. "Backend", "Frontend")

### 7. Team Collaboration
- Team chat (Messages page) with unread count tracking
- Dashboard shows: assigned tasks, sprint overview, document count, unread messages
- Team member management: invite, remove, role assignment

### 8. VCS & MCP Connections
- **VCS Connections:** GitHub, GitLab, Bitbucket — for Coder Agent operations
- **MCP Connections:** Personal API tokens (GitHub, GitLab, Jira, Custom) — for agent tool integrations
- Tokens encrypted with AES-256 in the database, never exposed via API

### 9. PO-Friendly VCS Integration
- VcsTokenWizard: 4-stufiger geführter Setup-Assistent für GitHub/GitLab PAT mit Scope-Erklärungen
- FeatureSummaryBlock: Plain-English-Zusammenfassung des Entwicklungsfortschritts im Review-Stadium
- CreatePRDialog: Vorausgefülltes PR-Erstellungs-Modal mit Branch-Dropdown
- `GET /vcs/{id}/branches`: Branches einer VCS-Verbindung abrufen

---

## Tech Stack

| Layer        | Technology                              |
|-------------|------------------------------------------|
| Desktop App  | Electron 32 (Main + Renderer process)  |
| Frontend UI  | React 18 + TypeScript 5 + Tailwind CSS 3 |
| State Mgmt   | Zustand 5                               |
| HTTP Client  | axios (JWT interceptor)                  |
| Drag & Drop  | @dnd-kit/core + @dnd-kit/sortable       |
| Routing      | react-router-dom v6 (HashRouter)        |
| Build Tool   | electron-vite 2.x                       |
| Backend      | Spring Boot 4 (Java 25)                 |
| Security     | Spring Security + JWT (BCrypt 12)       |
| Persistence  | Spring Data JPA + PostgreSQL 16         |
| Migrations   | Flyway                                  |
| Vector DB    | pgvector (cosine similarity, 1536-dim)  |
| LLM          | Claude API via Anthropic Java SDK       |
| Embeddings   | OpenAI `text-embedding-3-small` via OpenRouter |
| VCS APIs     | GitHub REST v3, GitLab REST v4         |
| Secrets Mgmt | AES-256 encryption in DB; electron-store for client |

---

## Architecture in One Picture

```
┌──────────────────────────────────────────────────────────────┐
│                    Electron Desktop App                       │
│                                                               │
│  Main Process                    Renderer Process            │
│  ├─ BrowserWindow                ├─ React 18 UI              │
│  ├─ electron-store (JWT, URL)    ├─ Zustand Store            │
│  ├─ Claude CLI (fallback)        ├─ axios API client         │
│  └─ IPC (contextBridge)          └─ Tailwind dark theme      │
│                    │ HTTP/JSON + JWT                          │
└────────────────────┼─────────────────────────────────────────┘
                     │
                     ▼
          ┌──────────────────────┐
          │   Spring Boot 4 API  │
          │   :8080 /api/v1      │
          │   JWT Auth           │
          │   DDD package layout │
          └──┬────────┬──────────┘
             │        │
     ┌───────┘        └──────────┐
     ▼                           ▼
┌──────────┐              ┌─────────────────┐
│PostgreSQL│              │  Claude API +   │
│16 +      │              │  OpenRouter     │
│pgvector  │              │  (Anthropic SDK)│
└──────────┘              └─────────────────┘
                                 │
                    ┌────────────┘
                    ▼
         ┌──────────────────┐
         │ GitHub / GitLab  │
         │ REST APIs (VCS)  │
         └──────────────────┘
```

---

## Current Status (2026-05-22)

| Component   | Status           | Details                                          |
|-------------|------------------|--------------------------------------------------|
| Frontend    | Vollständig      | Alle Pages inkl. VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog, PipelineProgress, NotificationBell |
| Backend     | Vollständig      | DDD-Struktur, alle Controller/Service/Repository; Flyway V1–V8; FeatureSummaryService, listBranches |
| Database    | Vollständig      | Flyway V1–V8, pgvector, Seed-Daten (13 User, 3 Teams, 9 Sprints) |
| Docker      | Vollständig      | `docker-compose.yml` — Backend + Postgres + Docling (--profile docling) + ClamAV (--profile clamav) |
| CI/CD       | Vollständig      | GitHub Actions — Backend Build+Test + Docker Build + Frontend Type-Check |
| Tests       | Nicht gestartet  | Test-Strategie definiert (Testcontainers) |

---

## Key Constraints

- `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true` — Electron security non-negotiable
- JWT stored in `electron-store` (main process only), never in `localStorage`
- All agent calls go through backend (`POST /agent-message`) — no direct LLM calls from renderer
- Tokens (VCS, MCP) encrypted with AES-256 — never returned in API responses
- DTOs always — JPA entities never serialized directly
- `spawn()` only for CLI calls — never `exec()` with string interpolation
- `SLF4J` only — no `System.out.println`
