# ACTOR — Strategische Roadmap

Stand: 2026-10-24
Diese Datei enthält historische Sprint-Roadmaps. Für den aktuellen Audit- und Umsetzungsstand ist `improvement-plan.md` maßgeblich.

---

## Executive Summary

ACTOR enthält Admin-UI, autonome Agenten-Pipeline, PO-freundliche VCS-Flows, Setup/Health-UX, Dokumentenverwaltung und MCP-Tool-Ausführung für GitHub, GitLab, JIRA, Obsidian und Custom-Verbindungen. Offen sind ein einheitliches Direktnachrichtenmodell, Freigaben/Audit für schreibende Tool-Aufrufe, Schutz der Custom-Endpunkte gegen SSRF, Frontend-API-Grenzen und Ladezeit. Die priorisierten nächsten Schritte betreffen zuerst Secret-Rotation und manuelle End-to-End-Prüfung. Fachliche Erweiterungen sind Kapazitätsplanung, Team-Definition-of-Done und Task-Abhängigkeiten. Siehe `improvement-plan.md` für Status, Reihenfolge und Abnahmekriterien.

---

## Kritische Bugs & Unstimmigkeiten

### Architektur-Unstimmigkeiten (sofort klären)

| # | Problem | Wo | Auswirkung | Status |
|---|---------|-----|-----------|--------|
| U-1 | `overview.md` sagt "Frontend: vollständig implementiert" aber `AdminAgents.tsx` und `AdminUsers.tsx` fehlen | `overview.md` vs `tasks.md` | Admins können keine Agenten/User konfigurieren | Resolved (Sprint 1) |
| U-2 | `agent_chat_messages` (V8-Migration) vs. proaktive Nachrichten in `direct_messages` — doppelter Kanal für Agentnachrichten | `agent-result-blocks.md` vs `agent-flows.md` | Unklare Datenhaltung, potenzielle Redundanz | Open |
| U-3 | `GitLabClient.getPullRequestInfo()` ist no-op → DevOps-Scheduler liefert für GitLab keine PR-Status-Updates | `GitLabClient.java` | GitLab-Teams bekommen kein Auto-FINISH | Resolved (Sprint 1) |
| U-4 | `fs:writeFile` IPC hat keine Pfad-Whitelist — jeder Pfad auf dem System beschreibbar | `main/index.ts` | **Sicherheitslücke**: Renderer kann beliebige Dateien schreiben | Resolved (Sprint 1) |
| U-5 | `BacklogController.createTask()` parst `authentication.getName()` als UUID — bricht, wenn JWT-Subject kein UUID ist | `BacklogController.java` | Task-Erstellung schlägt in bestimmten Deployments fehl | Resolved (Sprint 1) |
| U-6 | `notes` State in `useAppStore.ts` nutzt `localStorage` — verstößt gegen ADR-002 | `useAppStore.ts` | JWT-Sicherheitsmodell inkonsistent | Resolved (Sprint 1) |

### Bekannte Bugs (aus `others.md`) — alle behoben in Sprint 1

Alle zuvor gelisteten Bugs (KI-1, KI-2, KI-4, KI-7, KI-8, KI-12, KI-13) wurden in Sprint 1 (2026-04-29) behoben. Siehe `others.md → Known Issues` für Details.

---

## Roadmap-Übersicht

```
Phase 1 ──── Phase 2 ──── Phase 3 ──── Phase 4 ──── Phase 5
 Bugs &       Workflow      MCP Tool     KI-Intel-    Non-Tech
 Admin-UI     Innovation    Integration  ligenz       UX
 (Sprint 1)  (Sprint 2-3)  (Sprint 3-5) (Sprint 5-7) (laufend)
```

---

## Phase 1 — Bugs, Sicherheit & Admin-UI (Sprint 1, ~2 Wochen)

**Ziel:** System vollständig stabil und administrierbar machen.

### 1.1 Kritische Sicherheits-Fixes

- [x] **CORS-Härtung**: `SecurityConfig.java` — `allowedOrigins("app://*", "http://localhost:*")` statt `"*"`
- [x] **fs:writeFile Pfad-Whitelist**: `main/index.ts` — Nur Pfade innerhalb `app.getPath('userData')` + Projekt-Root erlaubt
- [x] **Notes → electron-store**: `useAppStore.ts` — notes aus `localStorage` in `electron-store` via IPC migrieren
- [x] **IPC Timeout**: `runAgent()` in `main/index.ts` — `spawn()` mit 120s Timeout + SIGTERM

### 1.2 UX-Stabilität

- [x] **Retry-Logik**: `api/client.ts` — Axios-Interceptor mit exponential backoff (3 Versuche, 1/2/4s) bei Network-Fehler vor Login
- [x] **Markdown-Rendering**: `DocDetail.tsx` — `react-markdown` + `remark-gfm` + `rehype-highlight` einbinden
- [x] **DocFileTree TEAM-Guard**: Upload/Erstellen-Buttons für TEAM-Scope nur für TEAM_ADMIN/ADMIN anzeigen
- [x] **Sprint-Retrospektive Fix**: `KI-12` — FINISH Tasks als „Done" zählen

### 1.3 Admin-UI (inzwischen umgesetzt)

- [x] **`AdminAgents.tsx`**: Agent-Liste + Edit-Modal (Name, SystemPrompt, MCP-Verbindungen) — `GET/PUT /agents/{id}`
- [x] **`AdminUsers.tsx`**: User-Liste + LLM-Settings-Panel — `GET/PUT /admin/users/{id}/llm-settings`
- [x] **Backend**: `GET /admin/users`, `PUT /admin/users/{id}/llm-settings` — Falls noch nicht implementiert
- [x] **Sidebar-Integration**: Admin-Sidebar-Einträge für `/admin-agents` und `/admin-users`

### 1.4 GitLab Fix

- [x] **`GitLabClient.getPullRequestInfo()`**: Implementierung via GitLab REST API v4 (`GET /projects/:id/merge_requests/:iid`)
- [x] **Pipeline-Status**: GitLab CI Pipeline-Status aus `GET /projects/:id/pipelines` auslesen

---

## Phase 2 — Kern-Workflow-Innovation (Sprint 2–3, ~4 Wochen)

**Ziel:** ACTOR's Kern-Differenzierungsmerkmal bauen: autonome Agent-Pipeline + Sprint-Intelligenz.

### 2.1 Autonome Agent-Pipeline (FUC-3) — HÖCHSTE PRIORITÄT

Das ist ACTORs stärkstes Alleinstellungsmerkmal. Aktuell muss der User jeden Agent manuell auslösen.

```
POST /api/v1/tasks/{taskId}/run-pipeline
Body: { "startColumn": "REQUIREMENT_ENGINEER", "stopBefore": "CODER" }
Response: SSE stream — pro Agent ein "step" event + finales "done" event
```

- [ ] **Backend**: `PipelineService` — iteriert durch Spalten, führt jeden Agent aus, übergibt Vorgänger-Ergebnis als Kontext
- [ ] **Pipeline-Control**: Pause/Resume/Cancel via `DELETE /tasks/{taskId}/pipeline`
- [ ] **Kontext-Kaskade**: Jedes Agenten-Ergebnis wird in den nächsten Agenten-Prompt injiziert
- [ ] **Frontend**: `PipelineProgress.tsx` — Live-Fortschrittsanzeige mit Spalten-Highlighting
- [ ] **Sicherheits-Guard**: CODER-Spalte standardmäßig ausgeschlossen (manueller Push-Step bleibt)

### 2.2 Sprint Burndown Chart

- [ ] **Backend**: `GET /teams/{teamId}/sprints/{sprintId}/burndown` → `{ date, remainingSP, idealSP }[]`
- [ ] **Frontend**: Burndown-Chart auf `SprintDetail.tsx` (Recharts oder D3)
- [ ] **Velocity-History**: `GET /teams/{teamId}/velocity` → letzte 5 Sprints mit SP-Werten

### 2.3 Real-Time Updates (FUC-1) — WebSocket

- [ ] **Backend**: Spring WebSocket (STOMP) — Topic `/topic/team/{teamId}`
- [ ] **Events**: `task.moved`, `task.created`, `comment.added`, `agent.completed`
- [ ] **Frontend**: Zustand-Store subscribes via SockJS/STOMP, patcht State live
- [ ] **Electron**: Haupt-Prozess leitet WebSocket-Events über IPC weiter (für System-Notifications)

### 2.4 Notification-System (FUC-8)

- [ ] **Notification-Glocke**: Sidebar-Badge + Popup-Liste für alle Benachrichtigungen
- [ ] **Electron-Notifications**: Native Desktop-Benachrichtigungen via `new Notification()` aus Main-Prozess
- [ ] **AgentNotification mark-read im Chat**: `POST /agent-notifications/mark-read` beim Öffnen des Agent-Chats aufrufen
- [ ] **Watcher-Benachrichtigungen**: Push wenn neuer Kommentar auf beobachteten Tasks

---

## Phase 3 — MCP Tool Use & Externe Integrationen (Sprint 3–5, ~6 Wochen)

**Ziel:** Agents von reinen Prompt-Systemen zu echten Tool-nutzenden AI-Agenten upgraden.

### 3.1 MCP als echtes Tool-System (ARCHITEKTUR-ÄNDERUNG)

Aktuell: MCP-Verbindungen werden gespeichert → Agents ignorieren sie.  
Ziel: Agents können aktiv JIRA, GitHub, Obsidian etc. über Claude Tool Use abfragen.

#### Architektur

```
Agent-Ausführung (AgentMessageService):
  1. MCP-Verbindungen des Agents laden (über AgentMcpMapping)
  2. Tool-Definitionen für jede Verbindung erstellen:
     - JIRA: search_issues(query), get_issue(key)
     - GITHUB: search_code(query), get_pr(number)
     - OBSIDIAN: search_notes(query), get_note(path)
  3. LLM mit tool_use=true aufrufen (Anthropic tool_use API)
  4. Tool-Calls ausführen (HTTP-Aufrufe an die MCP-Services)
  5. Tool-Ergebnisse in zweitem LLM-Call einbetten
```

- [ ] **`McpToolExecutor`**: Führt Tool-Calls für jede MCP-Provider-Art aus
- [ ] **Tool-Definitions per Provider**:
  - GitHub: `search_code`, `get_file`, `list_pull_requests`, `create_issue`
  - GitLab: analog zu GitHub
  - JIRA: `search_issues`, `get_issue`, `create_issue`, `add_comment`
  - Custom: Konfigurierbare OpenAPI-Schema-Basis
- [ ] **`AnthropicLlmClient` Tool Use**: `tools[]` + `tool_choice` in Anthropic SDK-Request
- [ ] **Tool-Ergebnis-Loop**: Bis zu 5 Tool-Call-Runden (Anthropic `stop_reason: tool_use`)
- [ ] **Obsidian MCP**: Über `mcp-obsidian` Server (lokal oder remote); Vault-Pfad konfigurierbar

### 3.2 Obsidian-Integration

- [ ] **MCP-Server-Setup**: Unterstützung für `mcp-obsidian` als MCP-Verbindung in ACTOR
- [ ] **Vault-Sync**: Dokumente aus Obsidian-Vault in ACTOR DocLib importieren
- [ ] **Bidirektional**: Agent-Ergebnisse aus AI_KNOWLEDGE_BASE zurück in Obsidian-Vault schreiben
- [ ] **Setup-Wizard**: Schritt-für-Schritt-Anleitung für Obsidian-Verbindung (nicht-technische User)

### 3.3 JIRA/Linear Integration (FUC-11)

- [ ] **Import**: `POST /teams/{teamId}/backlog/import { source: "JIRA", projectKey: "PROJ" }`
- [ ] **Mapping**: Jira-Issue → ACTOR-Task (title, description, priority, labels)
- [ ] **Bidirektional**: Task-Status-Updates zurück in Jira schreiben
- [ ] **UI**: Import-Wizard mit Issue-Auswahl + Preview

### 3.4 GitHub OAuth (FUC-4)

- [ ] **Backend**: Spring Security OAuth2 + GitHub OAuth App
- [ ] **Electron-Flow**: `window.electron.openExternal(authUrl)` → lokaler Callback-Server → Token
- [ ] **Account-Verknüpfung**: OAuth-Identity mit bestehendem User verknüpfen

### 3.5 OpenRouter Modell-Routing

- [ ] **Per-Agent-Modell**: Admin kann pro Agent ein anderes Modell wählen (z.B. GPT-4o für Coder, Claude für Architect)
- [ ] **Modell-Picker UI**: In AdminAgents.tsx — Dropdown mit verfügbaren Modellen
- [ ] **Cost-Tracking**: Geschätzte Token-Kosten pro Agent-Ausführung anzeigen

---

## Phase 4 — KI-Intelligenz & Memory (Sprint 5–7, ~6 Wochen)

**Ziel:** Agents lernen von der Teamarbeit und werden über Zeit smarter.

### 4.1 Agent Memory / Long-Term Context (FUC-7)

Agents sollen vergangene Entscheidungen des Teams kennen.

- [ ] **`AgentMemory`-Tabelle**: `(id, team_id, agent_role, summary, source_task_id, created_at)`
- [ ] **Memory-Extraktion**: Nach jeder Agent-Ausführung extrahiert ein kleiner LLM-Call Schlüsselentscheidungen
- [ ] **Memory-Injection**: Top-5 relevante Memories werden in jeden Agenten-Prompt eingefügt
- [ ] **„Merken"-Button**: User kann Agent-Kommentar explizit als Memory markieren
- [ ] **Admin-UI**: Memory-Liste pro Agent — einsehen, bearbeiten, löschen

### 4.2 AI Sprint Planner (FUC-5)

- [ ] **`SPRINT_PLANNER` Agent**: Analysiert Backlog + Team-Kapazität + Sprint-Goal
- [ ] **Endpoint**: `POST /teams/{id}/sprints/plan-suggestion`
- [ ] **Input**: Backlog-Snapshot, Team-Absenzkalender, Story-Point-Kapazität
- [ ] **Output**: Priorisierte Task-Liste mit Effort-Schätzungen + Dependency-Graph
- [ ] **Frontend**: Sprint-Planning-Page — "KI-Vorschlag" Button + akzeptieren/ablehnen

### 4.3 Code Review Agent (FUC-6)

- [ ] **`CODE_REVIEWER` Agent**: Analysiert PR-Diff für Korrektheit, Style, Security, Performance
- [ ] **Endpoint**: `POST /tasks/{id}/review-pr { prUrl }`
- [ ] **VCS-Diff-Fetch**: PR-Diff via GitHub/GitLab API laden
- [ ] **Inline-Comments**: Review-Kommentare zurück in GitHub/GitLab PR posten
- [ ] **ACTOR-Summary**: Review-Zusammenfassung als TaskAgentResult speichern

### 4.4 Audit Log (FUC-14)

- [ ] **`AuditEvent`-Tabelle**: `(team_id, user_id, action, entity_type, entity_id, timestamp, details JSONB)`
- [ ] **AOP-Aspekt**: `@AfterReturning` auf key Service-Methoden (Task-Move, Agent-Run, Doc-Delete)
- [ ] **Admin-UI**: Filterbarer Audit-Log (Zeitraum, User, Aktion)

### 4.5 Zeit-Tracking (FUC-9)

- [ ] **`TaskTimeEntry`-Tabelle**: `(task_id, user_id, start_at, end_at)`
- [ ] **Timer in TicketDetail**: Start/Stop-Button + aktuell verstrichene Zeit
- [ ] **Sprint-Velocity-Chart**: Story Points pro Zeit pro Spalte (Engpass-Analyse)

---

## Phase 5 — Non-Technical User Experience ✅ ABGESCHLOSSEN (2026-04-30)

**Ziel:** ACTOR für nicht-technische Entwickler und POs zugänglich machen.

### 5.1 Guided Setup Wizard

- [x] **Gesundheits-Dashboard** (`SystemStatusPanel` in `Connectivity.tsx`): Backend-Ping, DB-Status, LLM-Key-Status mit Ampel-Indikatoren
- [x] **Backend-Erreichbarkeit**: Klare Fehlermeldung wenn Backend down ("docker compose up -d" Hinweis)
- [x] **Health-Endpoint** Backend: `GET /api/v1/health/ping` (public) + `GET /api/v1/health/status` (auth): DB-Check via DataSource, LLM-Key-Check per User

### 5.2 Connectivity-UX Verbessern

- [x] **Token-Hinweise**: In MCP/VCS-Modals erklären welche Scopes für GitHub/GitLab/Jira benötigt werden
- [x] **Ampel-Status-Dashboard**: `SystemStatusPanel` mit farbcodierten Dots (grün/gelb/rot) für Backend, DB, LLM
- [x] **Klare Fehlermeldungen**: "Backend nicht erreichbar. Starte es mit `docker compose up -d`"

### 5.3 Agent-Konfiguration für POs

- [x] **Agent-Aktivierungs-Toggle** (`Power`-Button in `AdminAgents.tsx`): Einzelne Agenten per Klick aktivieren/deaktivieren
- [x] **Prompt-Templates** pro Agent-Rolle: Dropdown mit vorgefertigten Prompts (Standard RE, Microservices Architekt, Security Coder etc.)
- [x] **Backend**: `GET /agents/admin/all` (alle inkl. inaktive), `PATCH /agents/{id}/active` (Toggle)

### 5.4 Team Playbooks

- [x] **Frontend-Playbooks** (`PlaybookPanel` in `AdminAgents.tsx`): 4 Playbooks (Web Application, Microservices/API, Data Pipeline, Mobile App) — jedes konfiguriert alle relevanten Agenten per Batch-Update
- [x] **Playbook-Auswahl-UI**: Grid-Ansicht mit Icon, Label, Beschreibung; zeigt welche Agenten konfiguriert werden; "Playbook anwenden"-Button mit Sparkles-Icon

---

## Phase 6 — Infrastruktur & Scale ✅ ABGESCHLOSSEN (2026-04-30)

### 6.1 Backend Dockerfile

- [x] **Multi-Stage Build**: `maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`
- [x] **docker-compose**: Backend-Service mit Healthcheck + `depends_on: condition: service_healthy`; Docling + ClamAV als optionale Profile (`--profile docling`, `--profile clamav`)
- [x] **CI/CD**: `.github/workflows/ci.yml` — Build + Test (Postgres Service) + Docker Build; Frontend Type-Check + Build

### 6.2 Sicherheits-Härtung

- [x] **JWT-Blocklist**: In-Memory mit Expiry-Tracking (`ConcurrentHashMap<String, Instant>`) + `@Scheduled` Cleanup alle 15 min (kein Redis-Overhead nötig)
- [x] **Rate-Limiting**: Agent-Endpoints 5 Aufrufe/Minute pro User — `RateLimitInterceptor` auf `agent-message`, `run-pipeline`, `coder-action`, `review-pr`
- [x] **Structured Logging**: `logback-spring.xml` — Plain-Text für dev, JSON für prod-Profile
- [x] **Virus-Scan**: `ClamAvService` (clamd INSTREAM-Protokoll) — optional via `CLAMAV_ENABLED=true`; integriert in `FileStorageService` für alle Uploads

### 6.3 Multi-Team-Support

- [x] **User in mehreren Teams**: JWT enthält alle Team-IDs; `selectTeam()` im Store lädt Team-Daten vollständig neu
- [x] **Team-Switcher**: Sidebar-Bottom — Dropdown mit allen Teams, aktives Team markiert, direkt navigierbar

### 6.4 Docling-Integration

- [x] **PDF/DOCX → Markdown**: `DoclingService` + `docker-compose --profile docling`; `DOCLING_ENABLED=true` aktiviert Konvertierung bei Upload
- [x] **File-Preview**: PDF in `<iframe>` in `DocDetail.tsx`; extrahierter Markdown-Inhalt darunter

---

## Innovationen (Über den Scope hinaus)

Diese Features haben hohes strategisches Potenzial aber keinen festen Sprint.

### I-1: ACTOR als MCP-Server (umgekehrt)

ACTOR könnte selbst ein MCP-Server sein, damit Claude Desktop und andere Tools auf ACTOR-Daten zugreifen können:
- Obsidian kann ACTOR-Tasks als Notizen sehen
- Claude Desktop kann Tasks erstellen/lesen
- Cursor kann relevante ACTOR-Tasks als Code-Kontext nutzen

### I-2: Automatisierte Sprint-Retrospektive

Am Sprint-Ende generiert ein Agent automatisch:
- Was wurde erledigt (FINISH-Tasks mit Coder-Outputs)
- Was wurde gelernt (Agent-Kommentare mit hohem Signal)
- Was wurde geblockt (Tasks die mehrmals verschoben wurden)
- Maßnahmen-Vorschläge für den nächsten Sprint

### I-3: Predictive Velocity

ML-Modell (einfache Regression) das basierend auf:
- Task-Komplexität (Story Points)
- Team-Kapazität (Absenzen)
- Historische Velocity

den nächsten Sprint automatisch priorisiert.

### I-4: Code Intelligence

- Agent liest aktives Repository (nicht nur manuell hochgeladene Docs)
- Automatic README/Changelog-Generierung nach Merge
- Dependency-Update-Vorschläge (Security CVEs)

### I-5: Team-Gesundheits-Dashboard

Basierend auf Task-Flows, Agent-Nutzung, Sprint-Velocity:
- Wo stecken Tasks zu lange? (Spalten-Heatmap)
- Wer ist überlastet? (Task-Verteilung)
- Welche Agents werden zu wenig genutzt?

---

## Priorisierungs-Matrix

| Feature | Business Value | Aufwand | Risiko | Empfehlung |
|---------|---------------|---------|--------|------------|
| Admin-UI (AdminAgents/Users) | Hoch | Klein | Niedrig | **Sofort** |
| CORS + Sicherheits-Fixes | Hoch | Klein | Niedrig | **Sofort** |
| Autonome Pipeline (FUC-3) | Sehr Hoch | Mittel | Mittel | **Sprint 2** |
| MCP Tool Use | Sehr Hoch | Groß | Hoch | **Sprint 3** |
| Sprint Burndown | Mittel | Klein | Niedrig | **Sprint 2** |
| WebSocket Real-Time | Hoch | Mittel | Mittel | **Sprint 2** |
| Agent Memory | Hoch | Mittel | Mittel | **Sprint 5** |
| AI Sprint Planner | Hoch | Mittel | Niedrig | **Sprint 5** |
| JIRA Integration | Mittel | Mittel | Niedrig | **Sprint 4** |
| GitHub OAuth | Mittel | Mittel | Niedrig | **Sprint 4** |
| Setup Wizard | Hoch | Mittel | Niedrig | **Sprint 3** |
| Code Review Agent | Hoch | Groß | Mittel | **Sprint 6** |
| Multi-Model Support | Mittel | Mittel | Niedrig | **Sprint 5** |
| Audit Log | Mittel | Klein | Niedrig | **Sprint 5** |
| Backend Dockerfile | Hoch | Klein | Niedrig | **Sprint 3** |
| ACTOR als MCP-Server | Sehr Hoch (Innovation) | Groß | Mittel | **Phase 6** |

---

## Referenzen

| Thema | Datei |
|-------|-------|
| Bekannte Bugs | `others.md → Known Issues` |
| Geplante Features | `future-usecases.md` |
| Aktuelle Tasks | `tasks.md` |
| Agent-Flows | `agent-flows.md` |
| Admin-Setup | `admin-onboarding.md` |
| Agent-Result-Blöcke | `agent-result-blocks.md` |
