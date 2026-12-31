# Development Tasks

Current work items for the ACTOR project. Update this file as tasks are started, completed, or discovered.

---

## Status Legend

| Symbol | Meaning          |
|--------|------------------|
| [ ]    | Not started      |
| [~]    | In progress      |
| [x]    | Done             |
| [!]    | Blocked          |

---

## Current State (as of 2026-10-25)

Admin-UI, VCS workflows, agent pipeline, onboarding, documentation, and database migrations are implemented. The previous 2026-04-29 summary below is historical. The current audit and authoritative priorities are in `improvement-plan.md`.

## Current Review Plan (2026-10-25)

### Completed in this audit

- [x] Frontend toolchain upgraded to TypeScript 7.0.2, Vite 8.3.5, and `@vitejs/plugin-react` 6.1.2; production chunking migrated to Rolldown.
- [x] Backend OkHttp upgraded to 5.5.1 and `org.json` to 20260814; conflicting test-only `android-json` removed.
- [x] Updated Flyway to 13.11.1, springdoc to 3.2.0, Jackson 2 BOM to 2.22.4 (patched CVE-2026-110879), and AspectJ Weaver to 1.9.26.
- [x] Frontend CI now uses Node 24 LTS and runs the test suite; before this, CI used EOL Node 20 and skipped frontend tests.
- [x] Team-switch race fixed with a regression test; demo-only routes are excluded from production builds.
- [x] Removed committed credential fallback values from runtime and Docker configuration; tests use test-only credentials.
- [x] Fixed direct-message recipient validation so messages cannot be created for users outside the target team; added service regression tests.
- [x] Added route-level lazy loading for login, admin, agent, sprint, task, and document screens. Root renderer entry fell from 1,462 KB to 297 KB raw; estimated initial JS assets fell from ~2,090 KB to ~927 KB raw.
- [x] Completed the component API-boundary cleanup: setup, profile updates, pipeline cancellation, and AI sprint suggestions now use API modules/store actions; added store action regression tests. No direct HTTP calls remain in TSX components.
- [x] Reviewed the proposed `agent_chat_messages` / `direct_messages` consolidation. These tables represent separate user-agent and user-user aggregates with different participant and authorization rules; no database migration is justified. A shared inbox can be revisited as a read-model feature if product requirements call for it.
- [x] Removed a blocked Google Fonts stylesheet request from the Electron renderer. The strict CSP rejected the remote font, so the UI now uses a native system font stack and works offline without widening CSP permissions.
- [x] Manual local UI smoke test: demo login, dashboard, and sprint board render. Read-only API check found two teams and seven text-only documents; no logo URLs are configured. Fixed missing admin logout access by adding a shared logout action to the sidebar; a store test covers local session clearing.
- [x] Fixed document deletion leaving uploaded files orphaned: file removal runs after the database transaction commits; regression tests protect the commit ordering, generated filename boundary, and existing upload validation coverage.
- [x] Added API-client regressions: requests read the bearer token from the Electron IPC bridge and omit the authorization header when no token exists; network failures retry at most three times, while timeouts are not retried. Fixed the Vitest setup to attach its Electron mock to jsdom's existing `window`, preserving `window.location` for Axios.

### Doing — next priorities

| Priority | Work | Acceptance |
|---|---|---|
| P0 | Rotate exposed JWT, encryption, and LLM credentials; re-encrypt stored integration secrets before changing the AES key; plan Git-history cleanup | No previously committed credential remains valid; existing VCS/MCP secrets remain decryptable through rotation |
| P1 | Finish manual smoke testing of document/PDF download, logos, and an agent run (D-4) | Needs a file/PDF test document, configured logo assets, and an LLM key; login, dashboard, sprint board, and text-document API list work |
| Done | Move component-level API calls behind API/store boundaries (F-2) | No direct HTTP calls in TSX components; API intent covered by store action tests |
| Done | Measure gzip transfer size after route splitting | Entry/runtime/vendor JS totals ~186 KB gzip; keep rich-text code route-lazy and only split further if profiling identifies an oversized route |
| Done | Assess `agent_chat_messages` / `direct_messages` overlap (U-2) | Documented distinct domain semantics; no schema consolidation required |

### Product and engineering improvements to plan

- Product: team capacity planning from absences and velocity; user-approved sprint suggestions.
- Product: configurable team Definition of Done, task dependencies, blocker reasons, and sprint risk forecast.
- Product: task templates and intake forms for recurring work; lightweight GitHub/JIRA import with duplicate detection.
- Agent workflow: extend the existing MCP tool execution with per-team allowlists, user approval for writes, audit history, run cancellation, retry/resume, and token/cost budgets.
- Security: validate custom MCP endpoint URLs and block loopback/private/link-local targets to reduce SSRF exposure.
- Engineering: generated API types from OpenAPI; Electron end-to-end tests for login, team switching, Kanban, and document access.
- Engineering: dependency update automation with lockfile, audit, build, and test gates; remove remaining direct API calls and untyped error handling.

See `improvement-plan.md` for the risk assessment, feature ordering, and official dependency references.

---

## Sprint 1 — Bugs, Sicherheit & Admin-UI (Sofort)

### Sicherheits-Fixes (Kritisch)

- [x] **CORS-Härtung**: War bereits korrekt (`app://.` + `http://localhost:*` in `SecurityConfig.java`) (KI-4)
- [x] **fs:writeFile Pfad-Whitelist**: `main/index.ts` → `isAllowedPath()` prüft gegen `app.getPath('userData')` + alle Projekt-Pfade (U-4)
- [x] **Notes → electron-store**: `useAppStore.ts` + `store.ts` + `main/index.ts` + `preload/index.ts` + `env.d.ts` — inkl. localStorage-Migration (KI-3, ADR-002)
- [x] **IPC Timeout**: `runAgent()` hatte bereits `{ timeout: 120000 }` im spawn-Aufruf (KI-7)

### UX-Fixes

- [x] **Retry-Logik**: `api/client.ts` → Axios-Interceptor mit exponential backoff 1s/2s/4s bei Network-Error (KI-1)
- [x] **Markdown-Rendering**: `DocDetail.tsx` nutzte bereits `react-markdown` + `remark-gfm` (KI-2 — bereits behoben)
- [x] **DocFileTree TEAM-Guard**: `Documentation.tsx` L165 — `currentUserTeamRole === 'TEAM_ADMIN'` statt `user?.role === 'TEAM_ADMIN'` (KI-8)
- [x] **Sprint-Retrospektive**: `SprintDocumentService.java` nutzte bereits `TaskColumn.FINISH` korrekt (KI-12 — bereits behoben)
- [x] **UUID-Parsing**: `BacklogController` — JWT-Filter setzt UUID als Principal, `authentication.getName()` liefert korrekte UUID (KI-13 — kein Bug)

### Admin-UI

- [x] **`AdminAgents.tsx`**: Bereits vollständig implementiert (`/admin-agents`) ✓
- [x] **`AdminUsers.tsx`**: Bereits vollständig implementiert (`/admin-users`) ✓
- [x] **Backend Admin-Endpoints**: `GET/PUT /admin/users`, `GET/PUT /agents/{id}` bereits implementiert ✓
- [x] **Admin-Sidebar + Router**: Beide Routen bereits verdrahtet ✓

### GitLab Fix

- [x] **`GitLabClient.getPullRequestInfo()`**: Implementiert via `GET /projects/:id/merge_requests/:iid` (U-3)
- [x] **GitLab Pipeline-Status**: `getPipelineStatus()` via `GET /projects/:id/pipelines?ref=branch` implementiert

### Docs-Fix

- [x] **`overview.md` korrigiert**: Admin-UI-Status auf "Missing" gesetzt (2026-04-29)

---

## Sprint 2 — Kern-Workflow-Innovation

### Autonome Agent-Pipeline (FUC-3) — Höchste Priorität

- [x] **`PipelineService`**: Iteriert Kanban-Spalten, führt jeden Agent aus, übergibt Vorgänger-Ergebnis als Kontext
- [x] **Pipeline-API**: `POST /tasks/{taskId}/run-pipeline { startColumn?, stopBefore? }` → SSE stream
- [x] **Pipeline-Control**: `DELETE /tasks/{taskId}/pipeline` zum Abbrechen
- [x] **Kontext-Kaskade**: Jedes Agent-Ergebnis wird in den nächsten Agenten-Prompt injiziert (3000 Zeichen)
- [x] **Frontend `PipelineProgress.tsx`**: Live-Fortschrittsanzeige mit Spalten-Highlighting und Stopp
- [x] **Kein CODER-Zwang**: `stopBefore` wählbar (Standard: vor CODER); fehlende Agenten werden übersprungen (stage-skipped)
- [x] **Integration**: In `TaskDetail.tsx` + `TicketDetail.tsx` eingebaut

### Sprint Burndown Chart

- [x] **Backend**: `GET /teams/{teamId}/sprints/{sprintId}/burndown` → `{ totalPoints, completedPoints, ideal[], actual[] }`
- [x] **Frontend**: SVG-Burndown-Chart in `SprintDetail.tsx` (kein recharts nötig)
- [ ] **Velocity-History**: `GET /teams/{teamId}/velocity` → letzte 5 Sprints als Balkendiagramm auf Dashboard

### Real-Time Updates (FUC-1)

- [ ] **Backend WebSocket**: Spring STOMP — Topic `/topic/team/{teamId}`
- [ ] **Events**: `task.moved`, `task.created`, `comment.added`, `agent.completed`, `sprint.updated`
- [ ] **Frontend STOMP-Client**: Zustand-Store empfängt Events, patcht State live (optimistisch überlagern)

### Notification-System (FUC-8)

- [x] **Notification-Glocke**: `NotificationBell.tsx` in Sidebar — Badge + Popup mit Liste, mark-all-read, Navigation zu Task
- [x] **Auto-Poll**: alle 30 Sekunden `GET /agent-notifications/unread-count`
- [ ] **Electron-Notifications**: Native Desktop-Benachrichtigungen aus Main-Prozess via IPC
- [ ] **AgentNotification mark-read im Chat**: `POST /agent-notifications/mark-read` beim Öffnen des Agent-Chats
- [ ] **Watcher-Benachrichtigungen**: Push bei neuem Kommentar auf beobachteten Tasks

---

## Sprint 2.1 — PO-Friendly VCS Integration

### VCS-Token-Setup & Feature-Summary

- [x] **`GET /vcs/{id}/branches`**: VcsClient + Endpunkt zum Auflisten von Repository-Branches (16d3571)
- [x] **Null-Guard listBranches**: Guard gegen leeren Response-Body in `VcsClient.listBranches()` (d17ab2e)
- [x] **`FEATURE_SUMMARY`-Typ**: Neuer AgentResult-Typ + Summary-Datensätze (ddf4833)
- [x] **`FeatureSummaryService`**: Plain-English LLM-Zusammenfassung für Review-Stage (cd9001b)
- [x] **FeatureSummaryService Fixes**: Null-Guards, LlmClient-Fehler abfangen, Regex als Konstante (32f7d03)
- [x] **`VcsTokenWizard`**: 4-stufiger geführter PAT-Setup für GitHub/GitLab (4d27da0)
- [x] **`FeatureSummaryBlock`**: UI-Komponente für Review-Stage in TaskDetail/TicketDetail (85e926f)
- [x] **`CreatePRDialog`**: Vorausgefülltes PR-Erstellungs-Modal mit Branch-Dropdown (10c8c97)

---

## Sprint 3 — MCP Tool Use & Setup-Wizard

### MCP als echtes Tool-System (Architektur-Änderung)

- [ ] **`McpToolExecutor`**: Führt Tool-Calls für jede MCP-Provider-Art aus (HTTP + JSON)
- [ ] **Tool-Definitionen GitHub**: `search_code`, `get_file`, `list_pull_requests`, `create_issue`
- [ ] **Tool-Definitionen JIRA**: `search_issues`, `get_issue`, `create_issue`, `add_comment`
- [ ] **Tool-Definitionen Obsidian**: `search_notes`, `get_note`, `write_note` (via mcp-obsidian)
- [ ] **Tool-Definitionen Custom**: Konfigurierbare REST-API-Basis via OpenAPI-Schema
- [ ] **`AnthropicLlmClient` Tool Use**: `tools[]` + `tool_choice` + `stop_reason: tool_use` Loop (bis 5 Runden)
- [ ] **Agent-Tool-Mapping**: Admin kann in AdminAgents.tsx Tool-fähige MCP-Verbindungen pro Agent aktivieren
- [ ] **Obsidian-Setup-Wizard**: Schritt-für-Schritt für mcp-obsidian-Verbindung

### Setup-Wizard (Non-Technical UX)

- [ ] **`SetupWizard.tsx`**: Schrittweiser Onboarding-Assistent nach erstem Start
  - Step 1: Dependency-Check (Git, Docker, Claude CLI) mit One-Click-Install-Links
  - Step 2: Docker-Backend-Start mit einem Klick aus der App (spawnt `docker-compose up`)
  - Step 3: API-Key-Setup mit Erklärungen pro Schlüssel
  - Step 4: Team erstellen + ersten Sprint anlegen
  - Step 5: Mini-Tutorial — Task erstellen → Agent ausführen
- [ ] **Backend-Start-Button**: In Settings-Page einen „Backend starten"-Button einbauen
- [ ] **Gesundheits-Dashboard**: Status-Ampeln für Backend, DB, LLM, MCP-Verbindungen

### Backend Dockerfile

- [ ] **Multi-Stage Build**: `maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`
- [ ] **docker-compose Backend-Service**: Healthcheck + `depends_on: postgres`
- [ ] **Startup-Script**: `docker-compose up` aus Electron Main-Prozess mit Status-Feedback

---

## Sprint 4 — Externe Integrationen

### JIRA/Linear Import (FUC-11)

- [ ] **Import-Endpoint**: `POST /teams/{teamId}/backlog/import { source: "JIRA", projectKey: "PROJ" }`
- [ ] **JIRA-Client**: Issues abrufen, Mapping Jira-Issue → ACTOR-Task
- [ ] **UI**: Import-Wizard mit Issue-Auswahl + Vorschau
- [ ] **Bidirektional**: ACTOR-Task-Status zurück in JIRA schreiben (optional)

### GitHub OAuth (FUC-4)

- [ ] **Backend**: Spring Security OAuth2 Client + GitHub OAuth App
- [ ] **Electron-Flow**: `openExternal(authUrl)` → lokaler Express-Callback-Server → Token einfangen
- [ ] **Account-Verknüpfung**: OAuth-Identity mit bestehendem User-Account verknüpfen

### Connectivity-UX Verbessern

- [ ] **MCP-Verbindungs-Wizard**: Schritt-für-Schritt UI für GitHub, JIRA, Obsidian (Token-Erklärung + Berechtigungen)
- [ ] **VCS-Verbindungs-Wizard**: Analog — inkl. Repo-URL-Format-Hilfe
- [ ] **Verbindungs-Status-Dashboard**: Alle Verbindungen auf einen Blick mit Ampel + letztem Test-Zeitstempel
- [ ] **Klare Fehlermeldungen**: Technische Errors (Network Error, 401, 403) in nutzerfreundliche Texte übersetzen

---

## Sprint 5 — KI-Intelligenz

### Agent Memory (FUC-7)

- [ ] **`AgentMemory`-Tabelle**: V9-Migration — `(id, team_id, agent_role, summary, source_task_id, created_at)`
- [ ] **Memory-Extraktion**: Nach Agent-Ausführung → Mini-LLM-Call extrahiert Schlüsselentscheidung
- [ ] **Memory-Injection**: Top-3 relevante Memories in jeden Agenten-Prompt einbetten
- [ ] **„Merken"-Button**: User markiert Agent-Kommentar als Memory
- [ ] **Memory-Verwaltung**: Admin-UI zur Anzeige + Bearbeitung + Löschung von Memories

### AI Sprint Planner (FUC-5)

- [ ] **`SPRINT_PLANNER` Agent**: Analyisiert Backlog + Team-Kapazität + Sprint-Ziel
- [ ] **Endpoint**: `POST /teams/{id}/sprints/plan-suggestion`
- [ ] **Frontend**: „KI-Vorschlag"-Button in SprintPlanning.tsx + akzeptieren/ablehnen

### Multi-Model Support (FUC-13)

- [ ] **Per-Agent-Modell-Picker**: In AdminAgents.tsx Dropdown mit verfügbaren OpenRouter-Modellen
- [ ] **`LlmProvider`-Enum**: ANTHROPIC, OPENAI, GOOGLE, OLLAMA
- [ ] **Ollama-Support**: Lokale Modelle für air-gapped Umgebungen

### Audit Log (FUC-14)

- [ ] **`AuditEvent`-Tabelle**: V10-Migration
- [ ] **AOP-Aspekt**: `@AfterReturning` auf key Service-Methoden (Task-Move, Agent-Run, Doc-Delete)
- [ ] **Admin-UI**: Filterbarer Audit-Log

---

## Sprint 6 — Code Review & Zeit-Tracking

### Code Review Agent (FUC-6)

- [ ] **`CODE_REVIEWER` Agent**: Analysiert PR-Diff für Korrektheit, Style, Security, Performance
- [ ] **Endpoint**: `POST /tasks/{id}/review-pr { prUrl }`
- [ ] **VCS-Diff-Fetch**: PR-Diff via GitHub/GitLab API holen
- [ ] **Inline-Comments**: Review-Kommentare zurück in GitHub/GitLab PR posten
- [ ] **ACTOR-Summary**: Review-Zusammenfassung als `TaskAgentResult` (neuer Typ: `CODE_REVIEW`)

### Zeit-Tracking (FUC-9)

- [ ] **`TaskTimeEntry`-Tabelle**: V11-Migration
- [ ] **Timer in TicketDetail**: Start/Stop-Button
- [ ] **Spalten-Heatmap**: Wo verbringen Tasks die meiste Zeit? (Engpass-Analyse)

---

## Backlog (Unscheduled / Langfristig)

- [ ] ACTOR als MCP-Server (eigener MCP-Endpoint für Claude Desktop / Cursor / Obsidian)
- [ ] Automatisierte Sprint-Retrospektive (Agent generiert Retro-Dokument beim Sprint-Abschluss)
- [ ] Predictive Velocity (ML-basierte Sprint-Kapazitätsschätzung)
- [ ] JWT-Blocklist mit Redis (statt In-Memory)
- [ ] Rate-Limiting auf Agent-Endpoints (5 Calls/Min pro User)
- [ ] Structured JSON Logging (Logback JSON Encoder)
- [ ] API-Dokumentation (SpringDoc / OpenAPI 3.0)
- [ ] Multi-Team-Support (User in mehreren Teams, Team-Switcher)
- [ ] Docling-Integration (PDF/DOCX → Markdown via Docling-serve)
- [ ] File-Preview (PDF in `<iframe>` im DocDetail)
- [ ] Virus-Scan (ClamAV vor Datei-Speicherung)
- [ ] CI/CD Pipeline (GitHub Actions: Build + Test + Docker Push)
- [ ] GitHub OAuth Login (FUC-4)
- [ ] Team Playbooks / Templates (FUC-10)
- [ ] Mobile Companion App (FUC-12)
- [ ] Team-Gesundheits-Dashboard (Task-Flow-Heatmap, Überlastungs-Analyse)

---

## Discovered Issues / Tech Debt

| ID  | Beschreibung | Priorität | Status |
|-----|---|---|---|
| U-1 | `overview.md` markiert Admin-UI als fertig obwohl AdminAgents/AdminUsers fehlen | Hoch | Resolved (Sprint 1) |
| U-2 | `agent_chat_messages` (Tabelle in V1) vs. proaktive Nachrichten in `direct_messages` — doppelter Kanal | Mittel | Open |
| U-3 | `GitLabClient.getPullRequestInfo()` ist no-op — GitLab-Teams kein Auto-FINISH | Mittel | Resolved (Sprint 1) |
| U-4 | `fs:writeFile` IPC ohne Pfad-Whitelist — beliebige Systempfade schreibbar | Hoch | Resolved (Sprint 1) |
| U-5 | `BacklogController` UUID-Parsing aus JWT-Subject kann in Deployments brechen | Mittel | Resolved (Sprint 1) |
| U-6 | notes State nutzt `localStorage` statt `electron-store` (ADR-002-Verletzung) | Mittel | Resolved (Sprint 1) |
| TD-1 | Sprint-Datums-Validierung: Client-Check (`frontend/src/renderer/src/work/sprintValidation.ts`) + dieselben Regeln im Backend (`SprintService.validateDates()` fuer `create()` und `planNextSprint()`); `update()` prueft bewusst nur Enddatum-_ueber-Startdatum + Ueberschneidung (ausgenommener eigener Sprint), damit laufende/abgeschlossene Sprints korrigierbar bleiben | Niedrig | Resolved (2026-10-22) |
| TD-2 | `runAgent()` IPC ohne Timeout-Handling | Niedrig | Resolved (Sprint 1) |
| TD-3 | Dokument-Erfassung scheiterte fuer selbst-registrierte User — Ursache war **nicht** die Embedding-API (die laeuft `@Async` und faengt Fehler), sondern `requireScopePermission`: `AuthService.register()` liess `can_upload_team=false` (Schema-Default), damit 403-Body statt Dokument. Register setzt jetzt `team_role='TEAM_ADMIN'` + Upload-Flags (wie `TeamService.create()`) | Hoch | Resolved (2026-10-22) |
| TD-4 | Selbst-registrierte User waren kein TEAM_ADMIN ihres automatisch erzeugten Teams (403 auf `POST /teams/{teamId}/members`). Doppelter Fehler: `register()` schrieb kein `team_role`, **und** `TeamSecurity.isTeamAdmin()` wertete nur den JWT-Claim (user.role) + PRODUCT_OWNER aus — die von `TeamService.create()` geschriebenen TEAM_ADMIN-Memberships wurden nie gelesen. Beides behoben (DB-Check jetzt `IN ('TEAM_ADMIN','PRODUCT_OWNER')`) | Mittel | Resolved (2026-10-22) |
| TD-5 | Unbekannte Pfade lieferten 500 statt 404: `NoResourceFoundException` hatte keinen Handler und fiel in `handleGeneric`. Eigener `@ExceptionHandler` mit 404 + DEBUG-Log ergaenzt | Mittel | Resolved (2026-10-22) |
| TD-6 | CI fuehrte die Integrationstests nicht aus (`mvn -B verify` ohne `-Pdocker`). `ci.yml` nutzt jetzt `mvn -B verify -Pdocker`; ubuntu-latest hat Docker fuer Testcontainers | Mittel | Resolved (2026-10-22) |
| TD-7 | Agent-Docs-Familie committen: Entscheidung fiel auf "alles" (9887d55). Vor dem Commit: `GITLAB_ACCESS_TOKEN`-Wert in `.agents/mcp_config.json` geleert (Original ausserhalb des Repos gesichert), 25 absolute `file:///C:/...`-Links in `AGENTS.md`/`GEMINI.md` relativiert | Mittel | Resolved (2026-10-22) |
| TD-8 | `.agents/docs/` ist ein Spiegel von `.claude/docs/`; `.claude/docs` ist kanonisch, da das Backend diese Knowledge-Base nutzt. `scripts/sync-agent-docs.ps1` synchronisiert Markdown-Dateien | Mittel | Resolved (2026-10-24) |
| S-1 | `GET /uploads/**` war ohne Auth erreichbar; Team-Dokumente lagen dort. Behoben: nur Logos öffentlich, Dokumente über `GET /teams/{id}/documents/{docId}/file` mit Login | Hoch | Resolved (2026-10-24) |
| S-2 | Flyway `V2__seed_data.sql` legte Demo-User mit bekanntem Passwort-Hash in jeder Umgebung an. Seed liegt in `db/seed-dev`, nur Profil `dev`. `FlywayLegacyV2UpgradeIntegrationTest` belegt den Upgrade-Pfad; bei bestehender V2-Historie ist einmalig `Flyway.repair()` nötig (D-9) | Hoch | Resolved (2026-10-24) |
| B-0 | Security-Regeln für `/uploads` ohne Context-Path `/api/v1` griffen nie → anonyme Logo-Abrufe 403 | Mittel | Resolved (2026-10-24) |
| TD-9 | `electron-store` 12 ist ESM-only; der CJS-Main-Build lädt den Default-Export explizit über `.default` (D-3) | Mittel | Resolved (2026-10-24) |
| S-5 | Runtime- und Docker-Defaults enthielten veröffentlichte JWT-, AES- und LLM-Credentials. Fallbacks entfernt; Rotation erforderlich, AES-Secrets zuerst neu verschlüsseln. Dieses Repository enthält den früheren Stand nicht mehr | Kritisch | Mitigated; rotation open (2026-10-24) |
| S-6 | Direktnachrichten-Endpunkt prüfte Teammitgliedschaft nur beim Absender, nicht beim Empfänger. Empfänger-Guard im Service + Regressionstests ergänzt | Mittel | Resolved (2026-10-25) |
| TD-10 | Schneller Teamwechsel ließ verspätete API-Antworten falsche Teamdaten in den Store schreiben. Team-ID-Guard + Regressionstest ergänzt | Hoch | Resolved (2026-10-24) |
| TD-11 | Mock-Demo-Routen waren in Produktionsbuilds erreichbar | Niedrig | Resolved (2026-10-24) |

---

## Done

### Infrastructure & Database

- [x] `docker-compose.yml` with pgvector/pg16 + postgres service
- [x] `docker/init.sql` with `CREATE EXTENSION IF NOT EXISTS vector;`
- [x] Flyway **V1__init_schema.sql**: konsolidiertes Schema inkl. `agent_chat_messages`, `agent_memory`, `audit_events`, `task_time_entries`
- [x] Flyway **V2__seed_data.sql**: Demo-Seed — Agents, 13 Users, 3 Teams, Sprints, Tasks, Comments, Documents
- [x] `application.yml` with all env vars (JWT_SECRET, ENCRYPTION_KEY, ANTHROPIC_API_KEY, DB_*)
- [x] **Boot-4-Start behoben (2026-10-22):** Pom zieht `spring-boot-flyway` — ohne das Boot-4-Modul wurde `flyway-core` nie auto-konfiguriert, es lief also **keine einzige Migration**. `spring.jackson.serialization.write-dates-as-timestamps` nach `spring.jackson.datatype.datetime.*` verschoben (Jackson 3 = `tools.jackson`), sonst bricht der Context-Start mit Binding-Fehler ab.
- [x] **Integrationstests wieder ausfuehrbar (2026-10-22):** `-Pdocker` ueberschreibt die `excludedGroups`-Property (vorher inert leeres Tag → alle ITs immer uebersprungen), `spring-boot-restclient` als Test-Dependency ergaenzt (`NoClassDefFoundError: RestTemplateBuilder`), `AbstractIntegrationTest`-Container laeuft pro JVM statt pro Klasse (sonst 30-s-Timeouts auf toter JDBC-URL). Stand nach TD-3/4/5: **112 Tests, 0 Fehler** (`mvn -o verify -Pdocker`, BUILD SUCCESS) — alle 7 IT-Klassen gruen, inkl. `DocumentIntegrationTest` 2/2 und `TeamIntegrationTest` 3/3; Default-`verify` ohne Docker unveraendert gruen.

> **Korrigiert 2026-10-22:** `backend/src/main/resources/db/migration/` enthaelt nur **V1 und V2** (on Disk und in HEAD bestaetigt).
> Die frueheren Eintraege "Flyway V1–V8", "V3: 13 users ..." und "V8: agent_chat_messages" waren falsch — V3–V11 existieren
> nicht; der Seed-Inhalt ist vollstaendig in V1 und V2 enthalten. Gleiches gilt fuer "time_entries": die Tabelle heisst
> `task_time_entries` (V1 Zeile 261).

### Backend — Core

- [x] DDD package structure: identity, team, work, collaboration, integration, llm, shared
- [x] `SecurityConfig` (JWT filter chain, CORS for Electron `file://` origin)
- [x] `JwtService` + `JwtAuthenticationFilter`
- [x] `EncryptionService` (AES-256 for VCS/MCP tokens and LLM API keys)
- [x] `GlobalExceptionHandler`
- [x] `TeamSecurity` bean (`@PreAuthorize("@teamSecurity.isMember(#teamId)")`)

### Backend — Identity Domain

- [x] `User` entity + `UserRepository`
- [x] `AuthService` (register, login, logout with token blocklist)
- [x] `AuthController` (`/auth/register`, `/auth/login`, `/auth/logout`)
- [x] `UserController` (`/users/me`, `PUT /users/me`, `/users/me/teams`, `/users/me/logo`)
- [x] `UserAbsence` entity + `UserAbsenceRepository`
- [x] `GET /users/me/absences`, `POST /users/me/absences`, `DELETE /users/me/absences/{id}`

### Backend — Team Domain

- [x] `Team` entity + `Backlog` entity (auto-created with team)
- [x] `TeamRepository` + `BacklogRepository`
- [x] `TeamService` (CRUD, member management, role assignment)
- [x] `TeamController` (all team + member endpoints)
- [x] `InvitationService` + `InvitationController`
- [x] `AdminTeamController` (`GET/POST /admin/teams`, ADMIN-only)

### Backend — Work Domain

- [x] `Sprint` entity + `SprintRepository` (custom queries for scheduler + overlap check)
- [x] `SprintService` (create with overlap validation, complete, plan next, moveTaskToSprint with COMPLETED guard)
- [x] `SprintController` (all sprint endpoints)
- [x] `SprintScheduler` — hourly auto-activation + auto-expiry + task carry-over
- [x] `BacklogService` + `BacklogController`
- [x] `Task` + `TaskComment` entities
- [x] `TaskService` (CRUD, move, assign, comment, watchers)
- [x] `TaskController` (all task endpoints)

### Backend — Agent / LLM

- [x] `Agent` entity + `AgentRepository`
- [x] `AgentController` (list, get, Admin CRUD)
- [x] `LlmClient` interface
- [x] `AnthropicLlmClient` (Anthropic Java SDK, streaming + sync)
- [x] `OpenAiLlmClient` (OpenRouter/OpenAI-compatible, streaming + sync)
- [x] `PromptBuilder`
- [x] `AgentMessageService` (full pipeline: RAG → prompt → LLM → save comment → index)
- [x] `AgentMessageService` SSE streaming endpoint (`/tasks/{id}/agent-stream`)
- [x] `CoderAgentService` (code gen → parse → push → PR)
- [x] FINISH column guard (backend throws on any LLM call for FINISH tasks)

### Backend — RAG

- [x] `EmbeddingDocumentRepository` (pgvector native query, cosine similarity)
- [x] `EmbeddingService` (embed via `text-embedding-3-small` through OpenRouter)
- [x] `RagService` (retrieve top-5 similar, team-scoped)
- [x] `RagIndexingService` (`@EventListener` on task/comment/document events)
- [x] `RagController` (`POST /rag/reindex/{teamId}`, Admin only)

### Backend — Collaboration

- [x] `Message` + `MessageRead` entities
- [x] `MessageService` + `MessageController`
- [x] `Document` entity + `DocumentRepository`
- [x] `FileStorageService`
- [x] `DocumentService` (text extraction: Apache Tika for PDF/DOC)
- [x] `DocumentController` (CRUD + multipart upload + scope permissions)
- [x] `FileController` (serve `/uploads/` files)
- [x] `DirectMessage` entity + `DirectMessageService` + `DirectMessageController`

### Backend — Integrations

- [x] `VcsConnection` entity + repository + service + controller
- [x] `McpConnection` entity + repository + service + controller
- [x] `VcsClient` interface + `GitHubClient` + `GitLabClient` + `VcsClientFactory`
- [x] MCP connection test logic (per-provider HTTP ping)

### Frontend — Core

- [x] Electron 32 + React 18 + TypeScript 5 + Vite setup
- [x] `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`
- [x] `electron-store` for JWT token (encrypted) + user profile + backendUrl
- [x] `contextBridge` IPC bridge (preload) — all allowed channels locked
- [x] axios client with JWT interceptor and 401 handling
- [x] Zustand store with all async actions + optimistic updates
- [x] Startup dependency check (git + claude CLI) → `SetupScreen`

### Frontend — Pages

- [x] Login/Register page
- [x] Dashboard: My tasks (FINISH filtered), sprints, doku count, unread messages, watched tasks
- [x] Sprint (Kanban board): SSE streaming, FINISH guard, Sprint abschließen button, total SP in header
- [x] SprintPlanning.tsx: SM-only, task selection, sprint creation
- [x] Backlog: task list, create sprint (with overlap error), drag-to-sprint zones (COMPLETED disabled), SP totals
- [x] TaskDetail (full-page): edit, streaming, @-mention, velocity, coder, FINISH guard
- [x] TicketDetail (modal): same as TaskDetail, plus watchers
- [x] TicketCard: velocity circle badge + assignee avatar in footer
- [x] Personal (team members, invite, role assignment, direct chat)
- [x] PersonalDetails (Mein Profil): avatar, editable name, absence calendar (week/month/year)
- [x] Messages (team chat): messages list, send, unread count, mark-read
- [x] DocLib / Documentation (Obsidian-style editor): file tree, scope tabs, markdown editor, wiki-links
- [x] DocDetail (viewer/edit/delete)
- [x] Connectivity (VCS + MCP connection management)
- [x] Settings (backend URL, logout)
- [x] AdminTeams (ADMIN only: team list, create team + PO invitation)
- [x] AcceptInvitation (deep-link registration flow)

### Documentation

- [x] All `.claude/docs/` files updated to reflect 2026-04-29 state
- [x] Flyway migration docs updated (V1–V3 consolidated, old V4–V15 removed)
- [x] ADRs added: ADR-013 (SprintScheduler), ADR-014 (no overlapping sprints), ADR-015 (auto carry-over)
- [x] Seed data documented: 13 users, 3 teams, 9 sprints, 35+ tasks
- [x] **Agent-Docs-Familie versioniert (2026-10-22, TD-7):** `AGENTS.md`/`GEMINI.md` (Root, Backend, Frontend), `docs/docs.md` und `.agents/` (41 Dateien: rules, skills, agents, docs-Mirror, `mcp_config.json`) committet. `GITLAB_ACCESS_TOKEN`-Wert vorher geleert (Secret-Regel), 25 `file:///C:/`-Links relativiert. Die Mirror-Synchronisierung ist unter TD-8 geregelt.
- [x] **Verbesserungsplan D-3 bis D-9 dokumentiert (2026-10-24):** D-3, D-5, D-6, D-8 und D-9 erledigt; D-4 teilweise manuell geprüft. Sprint-Board, Agent-Lauf, PDF/Download und Logo-Abrufe bleiben offene Prüfungen. Details: `improvement-plan.md`.
