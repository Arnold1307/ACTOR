# CLAUDE.md

## ACTOR — Agentic Collaboration Tool for Organized Runtimes

Electron Desktop-App: Kanban + AI-Agents + VCS Integration fuer Software-Teams.

## Tech Stack

| Layer        | Technology                     | Dir        |
|-------------|--------------------------------|------------|
| Frontend    | Electron 45 + React 19 + TypeScript 7 + Vite 8 | `/frontend` |
| Backend     | Spring Boot 4.2.0 (Java 25), Spring AI 2.1.0, Flyway 13.11.1 | `/backend` |
| Database    | PostgreSQL 16+ pgvector       | —          |
| LLM         | Claude API (Anthropic SDK)     | —          |
| AI CLI      | Claude Code CLI (Main process) | —          |
| VCS         | GitHub / GitLab REST APIs      | —          |

## Status

| Component | State                                                                                        |
|-----------|----------------------------------------------------------------------------------------------|
| Frontend  | Implementiert — alle Pages; AgentResultBlock (TEXT/CODE_DIFF/DOC_CHANGES/PR_STATUS/FEATURE_SUMMARY); VcsTokenWizard; FeatureSummaryBlock; CreatePRDialog; PipelineProgress; NotificationBell; DocLib |
| Backend   | Implementiert — DDD-Struktur, alle Controller/Service/Repository; SprintScheduler; TaskAgentResult + DevOpsScheduler + PushCodeService + FeatureSummaryService; listBranches |
| Database  | Flyway V1, V3–V9 in `db/migration` (V1 Basisschema; V3 Subtasks/Design, V4 Spec-Import-Quittungen, V5 Handoff-Quittungen, V6 Event-Ledger, V7 Skill Board, V8 company-brain, V9 `sdlc_event_outbox` für sdlc-event/v1); V2 `db/seed-dev`: Demo-Seed, nur Profil `dev`. Nächste freie Version: V10. Boot 4 braucht `spring-boot-flyway`, sonst laufen Migrationen spurlos nicht (2026-10-22) |

Stand 14.12.2026: Java 25 / Spring Boot 4.2.0 / Spring AI 2.1.0 / sdlc-contracts 2.2.0. Das Vertragspaket liegt vendored in `backend/libs/maven-repo` — Image-Build, CI und frische Klone brauchen keinen Zugang zum privaten Quell-Repo; neu einspielen mit `scripts/vendor-contracts.ps1`. Für die Test-Fixtures checkt die CI `Arnold1307/sdlc-contracts` über den Read-Only-Deploy-Key im Secret `CONTRACTS_DEPLOY_KEY`. Team-Zugriffsschutz greift über `TeamSecurity.canAccessTask` / `canAccessSprint` inkl. Sprint-Zuordnung bei `POST /api/v1/tasks` (`TaskService.create`), GitHub Actions CI ist grün. Davor, Stand 25.10.2026: Branch `fix/sprint-date-validation` in `main` gemergt; Security-Fixes, Lazy Loading, gemeinsamer Admin-Logout, Upload-Dateien werden beim Löschen eines Dokuments entfernt, CSP-blockierte Remote-Schrift entfernt, API-Auth- und Retry-Tests über IPC.

## Structure

```
ACTOR/
├── frontend/           → frontend/CLAUDE.md
├── backend/            → backend/CLAUDE.md
├── docker-compose.yml
├── .claude/docs/       → Detail-Dokumentation
└── CLAUDE.md           → this file
```

## Rules

- `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`
- JWT in `electron-store` via IPC — **never** localStorage
- `spawn()` only — never `exec()` with string interpolation
- DTOs always — never serialize JPA entities
- Secrets via env vars only — never hardcode, never commit `.env`
- Input validation on all API boundaries
- SLF4J only — no `System.out.println`

## Detail Docs

| Topic                     | File                                |
|---------------------------|-------------------------------------|
| Project Overview          | `.claude/docs/overview.md`          |
| Use Cases & Workflows     | `.claude/docs/usecases.md`          |
| Future Use Cases          | `.claude/docs/future-usecases.md`   |
| Next Steps / Roadmap      | `.claude/docs/next-steps.md`        |
| Dev Task Board            | `.claude/docs/tasks.md`             |
| System Design             | `.claude/docs/design.md`            |
| Security                  | `.claude/docs/security.md`          |
| REST API & DTOs           | `.claude/docs/api.md`               |
| Domain Model              | `.claude/docs/domain-model.md`      |
| Agent & LLM Flows         | `.claude/docs/agent-flows.md`       |
| Frontend Architecture     | `.claude/docs/frontend.md`          |
| Database & RAG            | `.claude/docs/database-rag.md`      |
| ADRs, Conventions, Issues | `.claude/docs/others.md`            |
| Backlog & Sprint UX       | `.claude/docs/backlog-sprint-ux.md` |
| Admin Setup & Onboarding  | `.claude/docs/admin-onboarding.md`  |

## Agents, Skills, Verification

- Claude-Agenten in `.claude/agents/`: `architect`, `backend`, `devops`, `frontend`, `quality-security`, `actor-electron-security` (Main-Prozess, Preload, IPC)
- Skills in `.claude/skills/`: `actor-backend`, `actor-endpoint`, `actor-frontend`, `actor-migration`, `actor-ipc-bridge` (Kanal zwischen Renderer und Main), `actor-agent-run` (Coder-Agent, Push, PR, Trailer), `actor-verify` — vor „fertig“ `actor-verify` befolgen
- Andere Agenten (Gemini, Antigravity) lesen `AGENTS.md` → `GEMINI.md` und `.agents/`; Regeln dort und hier synchron halten
- Neue Migration: Skill `actor-migration`; Schema nur in `db/migration`, Seeds nur in `db/seed-dev`

## Open Items

`TODO.md`: Alle Punkte aus Kapitel 8 und Abschnitt 5 sind erledigt — SpecLab-Import (factory-spec/v1, seit 4. November), company-brain/company-mcp als Agenten-Kontext (`McpToolExecutor`, V8), Review-Feedback-Receiver, ADR-Register (`AdrExportService`) und Design-Freigabe vor dem Coder-Agenten.
