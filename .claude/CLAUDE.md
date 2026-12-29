# ACTOR — .claude Documentation Index

This directory contains AI-context documentation for the ACTOR project. All files here are intended to help Claude Code understand the project at a deep level across conversations.

## Folder Structure

```
.claude/
├── CLAUDE.md           ← This file (index)
├── docs/
│   ├── overview.md         Project overview, vision, and current status
│   ├── usecases.md         Implemented use cases and workflows (UC-1 through UC-9)
│   ├── design.md           System architecture, communication paths, security model
│   ├── domain-model.md     Entity relationships, field definitions, enums
│   ├── api.md              REST API contracts and DTO shapes (base: /api/v1)
│   ├── frontend.md         Electron/React stack, store, IPC, component map
│   ├── agent-flows.md      LLM call sequences, RAG integration, coder agent
│   ├── database-rag.md     PostgreSQL schema, Flyway migrations, pgvector RAG
│   ├── security.md         Auth, JWT, encryption, Electron security model
│   ├── next-steps.md       Immediate implementation roadmap (prioritized)
│   ├── future-usecases.md  Planned features and long-term vision
│   ├── tasks.md            Development task board and current sprint
│   ├── others.md           ADRs, conventions, environment setup, known issues
│   ├── backlog-sprint-ux.md  Backlog/Sprint UX: timeline, sprint detail, task creation
│   ├── doclib-v2-architecture.md  DocLib v2: Obsidian-like editor, wiki-links, conversion, agent context
│   ├── admin-onboarding.md Admin setup, team creation, PO invitation, LLM settings, agent management
│   ├── agent-result-blocks.md  Agent Result Blocks: per-agent result storage, Code-Diff view, push flow, DevOps PR monitoring
│   └── roadmap.md          Strategic roadmap: bugs, phases 1-6, MCP tool use, autonomous pipeline, non-tech UX
```

## Quick Reference

| Question                            | File                  |
|-------------------------------------|-----------------------|
| What does the app do?               | overview.md           |
| What can users do?                  | usecases.md           |
| How are components connected?       | design.md             |
| What are the DB tables?             | database-rag.md       |
| Which REST endpoints exist?         | api.md                |
| How does the AI agent work?         | agent-flows.md        |
| How is the frontend structured?     | frontend.md           |
| What needs to be built next?        | next-steps.md         |
| What features are planned?          | future-usecases.md    |
| What is currently being worked on?  | tasks.md              |
| Strategic roadmap & priorities?     | roadmap.md            |
| DocLib v2 architecture plan?        | doclib-v2-architecture.md |
| Admin setup & onboarding flow?      | admin-onboarding.md   |
| Agent Result Blocks plan?           | agent-result-blocks.md    |

## Status Summary (as of 2026-12-14)

| Component   | State                                                                                      |
|-------------|--------------------------------------------------------------------------------------------|
| Frontend    | **Phase 6 + Sprint 2.1 complete** — VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog, PipelineProgress, NotificationBell, Team-Switcher, PDF-Preview, alle prior phases |
| Backend     | **Phase 6 + Sprint 2.1 + WS-25 T4/T6/T8 complete** — FeatureSummaryService, listBranches, alpine Dockerfile, ClamAvService, JWT blocklist with expiry cleanup, rate limiting, `SdlcEventOutbox` (V9), `TeamSecurity.canAccessTask` / `canAccessSprint`, vendored `sdlc-contracts 2.2.0` |
| Database    | Flyway V1, V3–V9 in `db/migration` (V1 Basisschema inkl. agent_memory/audit_events/time_entries/agent_chat_messages; V3–V9 siehe `docs/database-rag.md`; V9 = `sdlc_event_outbox`); V2 Demo-Seed in `db/seed-dev`, nur Profil `dev`. Nächste freie Version: V10. Seit 2026-10-22 zieht der Pom `spring-boot-flyway`: ohne dieses Boot-4-Modul wurden nie Migrationen ausgeführt |
| Docker      | `docker-compose.yml` — backend + postgres + Docling (--profile docling) + ClamAV (--profile clamav); `.env.example` |
| CI/CD       | **GitHub Actions** — `.github/workflows/ci.yml` (grün) — Backend build+test inkl. Testcontainers-ITs (`-Pdocker`, seit 2026-10-22) + Docker build (mit vendored `sdlc-contracts`) + Frontend type-check/test/build |
| MCP         | Connections stored + used as tools via McpToolExecutor                                     |
| Pipeline    | **Autonomous pipeline built** — `PipelineService` + SSE stream + `PipelineProgress.tsx`    |
| Burndown    | **Sprint Burndown Chart** + **Column Distribution Chart** in `SprintDetail.tsx`             |
| Bell        | **Notification Bell** — `NotificationBell.tsx` in Sidebar, polls every 30s                 |
| VCS UX      | **VcsTokenWizard** (4-step PAT setup) + **FeatureSummaryBlock** + **CreatePRDialog**        |

## Project Agents and Skills

Use the specialized agents in `agents/` for focused tasks:

| Agent | Use for |
|---|---|
| `actor-architect` | Cross-layer design and API/IPC contracts |
| `actor-backend` | Spring Boot, Java, REST, security, persistence |
| `actor-frontend` | Electron, React, Zustand, and IPC |
| `actor-quality-security` | Read-only correctness and security review |
| `actor-electron-security` | Read-only review of Electron main, preload, IPC, and process launch |
| `actor-devops` | Docker Compose, CI, and infrastructure |

Skills in `skills/` provide repeatable workflows. Use `actor-endpoint` for REST contract changes, `actor-migration` for database schema changes, `actor-ipc-bridge` for IPC channels, `actor-agent-run` for agent runs, pushes, and commit trailers, `actor-backend` or `actor-frontend` for implementation workflows, and `actor-verify` for verification guidance.
