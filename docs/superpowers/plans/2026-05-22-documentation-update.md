# Dokumentations-Update Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** README.md und CHANGELOG.md neu erstellen sowie alle `.claude/docs/*.md`-Dateien auf Stand 2026-05-22 bringen.

**Architecture:** Reine Markdown-Dateioperationen — kein Code, keine Tests. Jede Task ist atomar: Datei schreiben, prüfen, committen. Reihenfolge: neue Root-Dateien zuerst (README, CHANGELOG), dann `.claude/docs/`-Updates, dann CLAUDE.md-Statustabellen.

**Tech Stack:** Markdown, Keep a Changelog (keepachangelog.com/de/1.0.0), git

---

## Dateiübersicht

| Datei | Aktion | Beschreibung |
|---|---|---|
| `README.md` | Neu erstellen | Projektübersicht, Tech-Stack, Schnellstart (Deutsch) |
| `CHANGELOG.md` | Neu erstellen | Keep a Changelog, Deutsch, Versionen 0.1.0–0.7.0 + Unveröffentlicht |
| `.claude/docs/overview.md` | Aktualisieren | Status-Tabelle auf 2026-05-22; neue Features ergänzen |
| `.claude/docs/tasks.md` | Aktualisieren | 0.7.0-Features als erledigte Items eintragen |
| `.claude/docs/next-steps.md` | Aktualisieren | Datum aktualisieren; erledigte P2-Punkte abhaken |
| `.claude/docs/roadmap.md` | Aktualisieren | Datum auf 2026-05-22 |
| `.claude/docs/frontend.md` | Aktualisieren | VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog in Komponentenliste |
| `.claude/docs/api.md` | Aktualisieren | `GET /vcs/{id}/branches` + Feature-Summary-Endpunkte ergänzen |
| `CLAUDE.md` | Aktualisieren | Status-Tabelle: Flyway-Version, neue Komponenten |
| `.claude/CLAUDE.md` | Aktualisieren | Status-Tabelle synchronisieren |

---

## Task 1: README.md erstellen

**Files:**
- Create: `README.md`

- [ ] **Schritt 1: README.md schreiben**

Inhalt der Datei:

```markdown
# ACTOR — Agentic Collaboration Tool for Organized Runtimes

ACTOR ist eine Electron-Desktop-Anwendung für Software-Teams, die ein KI-gestütztes Kanban-Board mit VCS-Integration und autonomer Agenten-Pipeline kombiniert.

## Was ist ACTOR?

Jede Kanban-Spalte ist ein KI-Agent. Wenn ein Entwickler eine Aufgabe in die Spalte „Architect" verschiebt, analysiert ein KI-Architekt die Aufgabe sofort und erstellt Architekturentscheidungen — ohne die Anwendung zu verlassen. ACTOR ersetzt den fragmentierten Workflow aus Jira + ChatGPT + GitHub durch ein einheitliches System für Task-Management, KI-Analyse, Code-Generierung und VCS-Integration.

**Zielgruppe:** Kleine bis mittelgroße Software-Teams (5–30 Personen) mit agilen Workflows.

---

## Kern-Features

- **Kanban-Board mit Agenten-Pipeline** — 8 Spalten, jede mit einem spezialisierten KI-Agenten (Requirements Engineer, Analyst, Researcher, Architect, Coder, Tester, Security Reviewer, DevOps)
- **Autonome Agenten-Pipeline** — Ein Klick startet alle Agenten sequenziell; jedes Ergebnis fließt als Kontext in den nächsten Prompt
- **Coder-Agent** — Generiert vollständigen Code, erstellt Branches, pusht Dateien und öffnet Pull Requests automatisch
- **PO-freundliche VCS-Integration** — Geführter Token-Setup-Assistent (VcsTokenWizard) für GitHub und GitLab, Feature-Summary auf Plain English
- **RAG-gestützte Agenten** — pgvector-Embeddings aus Tasks, Kommentaren und Dokumenten reichern jeden Agenten-Prompt automatisch an
- **Dokumentationsbibliothek** — Obsidian-ähnlicher Editor mit Wiki-Links, 4 Sichtbarkeitsebenen (Company/Team/Group/Personal), PDF-Vorschau
- **Sprint-Management** — Backlog, Sprint-Planung, Burndown-Chart, automatische Aktivierung und Carry-Over
- **Infrastruktur-ready** — Docker Compose, GitHub Actions CI/CD, optionale ClamAV-Virenprüfung und Docling-PDF-Konvertierung

---

## Tech Stack

| Layer | Technologie |
|---|---|
| Desktop | Electron 41 |
| Frontend | React 18 + TypeScript 5 + Tailwind CSS 4 |
| State-Management | Zustand 5 |
| HTTP-Client | axios 1.9 (JWT-Interceptor) |
| Drag & Drop | @dnd-kit/core + @dnd-kit/sortable |
| Backend | Spring Boot 3 (Java 21) |
| Sicherheit | Spring Security + JWT (BCrypt 12) |
| Persistenz | Spring Data JPA + PostgreSQL 16 |
| Migrationen | Flyway |
| Vektor-DB | pgvector (Cosinus-Ähnlichkeit, 1536-dim) |
| LLM | Claude API (Anthropic Java SDK) |
| Embeddings | OpenAI text-embedding-3-small (via OpenRouter) |
| VCS-APIs | GitHub REST v3, GitLab REST v4 |
| Secrets | AES-256 in DB; electron-store für Client |

---

## Architektur

```
┌──────────────────────────────────────────────────────────────┐
│                    Electron Desktop App                       │
│                                                               │
│  Main Process                    Renderer Process            │
│  ├─ BrowserWindow                ├─ React 18 UI              │
│  ├─ electron-store (JWT, URL)    ├─ Zustand Store            │
│  └─ IPC (contextBridge)          └─ axios API-Client         │
│                    │ HTTP/JSON + JWT                          │
└────────────────────┼─────────────────────────────────────────┘
                     │
                     ▼
          ┌──────────────────────┐
          │   Spring Boot 3 API  │
          │   :8080 /api/v1      │
          │   JWT Auth           │
          │   DDD-Paketstruktur  │
          └──┬────────┬──────────┘
             │        │
     ┌───────┘        └──────────┐
     ▼                           ▼
┌──────────┐              ┌─────────────────┐
│PostgreSQL│              │  Claude API +   │
│16 +      │              │  OpenRouter     │
│pgvector  │              │  (Anthropic SDK)│
└──────────┘              └────────┬────────┘
                                   │
                      ┌────────────┘
                      ▼
           ┌──────────────────┐
           │ GitHub / GitLab  │
           │ REST APIs (VCS)  │
           └──────────────────┘
```

---

## Voraussetzungen

- **Docker Desktop** — für PostgreSQL (und optionale Backend-Container)
- **Java 21+** — für das Backend
- **Node.js 20+** und **npm 10+** — für das Frontend
- **Claude API Key** — [console.anthropic.com](https://console.anthropic.com)
- **OpenRouter API Key** — für Embeddings ([openrouter.ai](https://openrouter.ai))

---

## Schnellstart

```bash
# 1. Repository klonen
git clone <repo-url>
cd ACTOR

# 2. Umgebungsvariablen setzen
cp .env.example .env
# .env befüllen: JWT_SECRET, ENCRYPTION_KEY, ANTHROPIC_API_KEY, OPENROUTER_API_KEY, DB_PASSWORD

# 3. Datenbank starten
docker compose up -d postgres

# 4. Backend starten
cd backend
./mvnw spring-boot:run

# 5. Frontend starten (in neuem Terminal)
cd frontend
npm install
npm run dev
```

Die Anwendung öffnet sich automatisch als Electron-Fenster. Beim ersten Start wird ein Setup-Assistent angezeigt.

---

## Entwicklung

### Backend

```bash
cd backend
./mvnw spring-boot:run       # Entwicklungsmodus starten
./mvnw test                  # Tests ausführen (benötigt laufende DB)
./mvnw package -DskipTests   # Produktions-JAR bauen
```

### Frontend

```bash
cd frontend
npm run dev          # Entwicklungsmodus (Electron + Vite HMR)
npm run build        # Produktions-Build
npm run typecheck    # TypeScript prüfen
```

### Vollständiges Docker-Setup

```bash
# Nur Postgres
docker compose up -d postgres

# Backend + Postgres
docker compose up -d

# + Docling (PDF/DOCX → Markdown-Konvertierung)
docker compose --profile docling up -d

# + ClamAV (Virenscanner für Datei-Uploads)
docker compose --profile clamav up -d
```

---

## Projektstruktur

```
ACTOR/
├── frontend/              Electron + React + TypeScript
│   ├── src/main/          Electron Main Process (IPC, electron-store)
│   ├── src/preload/       contextBridge (sichere IPC-Brücke)
│   └── src/renderer/      React UI (Pages, Komponenten, Stores)
├── backend/               Spring Boot + Java 21 (DDD-Paketstruktur)
│   ├── src/main/java/     Domains: identity, team, work, collaboration, integration, llm
│   └── src/main/resources/db/migration/  Flyway-Migrationen V1–V8
├── docker-compose.yml     Postgres + Backend + optionale Profile
├── .env.example           Pflichtfelder für Konfiguration
├── .github/workflows/     CI/CD (Build + Test + Docker)
└── .claude/docs/          Technische Dokumentation
```

---

## Weiterführende Dokumentation

| Thema | Datei |
|---|---|
| Projektübersicht & Vision | `.claude/docs/overview.md` |
| Anwendungsfälle (UC-1 bis UC-9) | `.claude/docs/usecases.md` |
| Systemarchitektur | `.claude/docs/design.md` |
| REST API & DTOs | `.claude/docs/api.md` |
| Frontend-Architektur | `.claude/docs/frontend.md` |
| Agenten & LLM-Flows | `.claude/docs/agent-flows.md` |
| Datenbank & RAG | `.claude/docs/database-rag.md` |
| Sicherheitsmodell | `.claude/docs/security.md` |
| Roadmap & offene Punkte | `.claude/docs/roadmap.md` |
| Admin-Setup & Onboarding | `.claude/docs/admin-onboarding.md` |
```

- [ ] **Schritt 2: Prüfen** — Datei lesen und sicherstellen, dass alle Sections vorhanden und korrekt sind.

- [ ] **Schritt 3: Committen**

```bash
git add README.md
git commit -m "docs: add README.md"
```

---

## Task 2: CHANGELOG.md erstellen

**Files:**
- Create: `CHANGELOG.md`

- [ ] **Schritt 1: CHANGELOG.md schreiben**

Inhalt der Datei:

```markdown
# Changelog

Alle wesentlichen Änderungen an diesem Projekt werden in dieser Datei dokumentiert.

Das Format basiert auf [Keep a Changelog](https://keepachangelog.com/de/1.0.0/).

---

## [Unveröffentlicht]

### Geplant
- Sprint 3: MCP Tool Use — echte Tool-Calls aus Agenten heraus (GitHub, JIRA, Obsidian)
- Sprint 3: Setup-Wizard — schrittweiser Onboarding-Assistent nach erstem Start
- Sprint 2: WebSocket Real-Time-Updates (Spring STOMP, `/topic/team/{teamId}`)
- Sprint 2: Electron-Desktop-Benachrichtigungen (native Notifications aus Main-Prozess)
- Sprint 2: AgentNotification mark-read beim Öffnen des Agent-Chats
- Sprint 5: Agent Memory — Schlüsselentscheidungen teamübergreifend merken und wiederverwenden

---

## [0.7.0] — 2026-05

### Hinzugefügt
- **VcsTokenWizard**: 4-stufiger geführter Setup-Assistent für GitHub/GitLab Personal Access Tokens mit Scope-Erklärungen
- **FeatureSummaryService**: LLM-generierte Plain-English-Zusammenfassung des Entwicklungsfortschritts für den Review-Stage
- **FeatureSummaryBlock**: UI-Komponente zur Darstellung der Feature-Summary im Review-Stadium von TaskDetail/TicketDetail
- **CreatePRDialog**: Vorausgefülltes PR-Erstellungs-Modal mit Branch-Dropdown (befüllt aus `GET /vcs/{id}/branches`)
- `GET /vcs/{id}/branches`: Neuer Endpunkt — listet alle Branches einer VCS-Verbindung auf
- `GET /tasks/{id}/feature-summary`: Neuer Endpunkt — gibt LLM-generierte Feature-Summary zurück
- Neuer AgentResult-Typ: `FEATURE_SUMMARY` mit strukturierten Summary-Datensätzen

### Behoben
- Null-Guard in `VcsClient.listBranches()` bei leerem Response-Body
- Null-Guards in `FeatureSummaryService`; `LlmClient`-Fehler werden abgefangen und geloggt
- Regex-Pattern in `FeatureSummaryService` als Konstante extrahiert

---

## [0.6.0] — 2026-04

### Hinzugefügt
- **Backend Dockerfile**: Multi-Stage Build (`maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`)
- **docker-compose**: Backend-Service mit Healthcheck + `depends_on: condition: service_healthy`
- **Optionale Docker-Profile**: `--profile docling` (PDF/DOCX → Markdown via Docling) + `--profile clamav` (Virenscanner)
- **GitHub Actions CI/CD**: Backend Build + Test (Postgres Service-Container) + Docker Build; Frontend TypeScript-Check + Build
- **JWT-Blocklist**: In-Memory mit Ablauf-Tracking (`ConcurrentHashMap<String, Instant>`) + `@Scheduled` Cleanup alle 15 Minuten
- **Rate-Limiting**: `RateLimitInterceptor` — 5 Aufrufe/Minute pro User auf allen Agenten-Endpunkten (`agent-message`, `run-pipeline`, `trigger-coder`, `review-pr`)
- **Strukturiertes Logging**: `logback-spring.xml` — Plain-Text für dev-Profil, JSON für prod-Profil
- **ClamAvService**: Virenprüfung per clamd INSTREAM-Protokoll vor Datei-Speicherung (optional via `CLAMAV_ENABLED=true`)
- **Team-Switcher**: Sidebar-Bottom-Dropdown zum Wechsel zwischen mehreren Teams — aktives Team markiert, direkt navigierbar
- **Multi-Team-Support**: JWT enthält alle Team-IDs; `selectTeam()` im Store lädt Team-Daten vollständig neu
- **DoclingService**: PDF/DOCX → Markdown-Konvertierung bei Upload wenn `DOCLING_ENABLED=true`
- **PDF-Vorschau**: `<iframe>`-Einbettung in `DocDetail.tsx`; extrahierter Markdown-Inhalt darunter

---

## [0.5.0] — 2026-04

### Hinzugefügt
- **Gesundheits-Dashboard**: `SystemStatusPanel` in `Connectivity.tsx` — Ampel-Indikatoren (grün/gelb/rot) für Backend, Datenbank und LLM-Key
- **Health-Endpunkte**: `GET /api/v1/health/ping` (öffentlich, für Docker-Healthcheck) + `GET /api/v1/health/status` (auth: DB-Check + LLM-Key-Status pro User)
- **Agent-Aktivierungs-Toggle**: `Power`-Button in `AdminAgents.tsx`; Backend: `PATCH /agents/{id}/active`
- **Prompt-Templates**: Dropdown pro Agent-Rolle mit vorgefertigten System-Prompts (Standard RE, Microservices-Architekt, Security-Coder u.a.)
- **Backend**: `GET /agents/admin/all` — alle Agenten inkl. inaktiver
- **Team-Playbooks** (`PlaybookPanel` in `AdminAgents.tsx`): 4 Playbooks (Web Application, Microservices/API, Data Pipeline, Mobile App) — konfigurieren alle relevanten Agenten per Batch-Update; Grid-Ansicht mit Vorschau der betroffenen Agenten

---

## [0.4.0] — 2026-04

### Hinzugefügt
- **Autonome Agenten-Pipeline**: `PipelineService` — iteriert Kanban-Spalten, führt jeden Agenten aus, übergibt Vorgänger-Ergebnis als Kontext (3000 Zeichen)
- **Pipeline-API**: `POST /tasks/{taskId}/run-pipeline { startColumn?, stopBefore? }` → SSE-Stream (pro Agent ein `step`-Event + finales `done`-Event)
- **Pipeline-Control**: `DELETE /tasks/{taskId}/pipeline` zum Abbrechen; fehlende Agenten werden als `stage-skipped` übersprungen
- **`PipelineProgress.tsx`**: Live-Fortschrittsanzeige in TaskDetail/TicketDetail mit Spalten-Highlighting + Stopp-Button
- **Sprint-Burndown-Chart**: SVG-Chart (ohne externe Bibliothek) in `SprintDetail.tsx`
- **Burndown-API**: `GET /teams/{teamId}/sprints/{sprintId}/burndown` → `{ totalPoints, completedPoints, ideal[], actual[] }`
- **Notification Bell**: `NotificationBell.tsx` in Sidebar — Badge + Popup-Liste + mark-all-read + Navigation zu Task
- **Auto-Poll**: alle 30 Sekunden `GET /agent-notifications/unread-count`

---

## [0.3.0] — 2026-04

### Hinzugefügt
- **AdminAgents.tsx**: Agenten-Liste + Edit-Modal (Name, System-Prompt, MCP-Verbindungen) + Aktivierungs-Toggle + Prompt-Templates
- **AdminUsers.tsx**: User-Liste + LLM-Settings-Panel
- **GitLabClient**: `getPullRequestInfo()` via `GET /projects/:id/merge_requests/:iid`
- **GitLabClient**: `getPipelineStatus()` via `GET /projects/:id/pipelines?ref=branch`

### Behoben
- `fs:writeFile` IPC: `isAllowedPath()` prüft gegen `app.getPath('userData')` + alle Projekt-Pfade (Sicherheitslücke U-4)
- Notes-State von `localStorage` auf `electron-store` migriert (ADR-002-Konformität, inkl. localStorage-Migration beim Start)
- Axios-Interceptor: Exponentielles Backoff 1s/2s/4s bei Network-Error vor Login (KI-1)
- DocFileTree: Upload- und Erstellen-Buttons für TEAM-Scope nur für TEAM_ADMIN/ADMIN sichtbar (KI-8)

---

## [0.2.0] — 2026-04

### Hinzugefügt
- **Agent Result Blocks**: `AgentResultBlock.tsx` — Haupt-Wrapper für 4 Ergebnis-Typen, eingebettet in TaskDetail + TicketDetail
- **`CodeDiffResult.tsx`**: Klappbare Dateiliste + "Code pushen"-Button + `PushCodeDialog` (Branch-Name-Eingabe)
- **`DocChangesResult.tsx`**: Dateiliste + "Lokal anwenden" (IPC `writeFile`) + "Zu Branch pushen"
- **`DevOpsResult.tsx`**: PR-Status-Badge, Pipeline-Badge, PR/Pipeline-Links
- **`GitFileDiff.tsx`**: Klappbarer Datei-Diff-Viewer (ADDED/MODIFIED/DELETED, syntaxfarbig)
- **DevOps-Scheduler**: PR-Status-Polling alle 5 Minuten, automatisches FINISH bei Merge
- **Agent-Chat**: Direktnachrichten mit Agenten, @Doc/@Task-Mention, SSE-Streaming in `Messages.tsx`
- **Agent-Notifications**: Proaktive Benachrichtigungen, mark-read, unread-count Badge
- **Flyway V8**: `agent_chat_messages`-Tabelle
- **IPC-Handler**: `openExternal`, `readFile`, `writeFile` (mit Pfad-Guard)

---

## [0.1.0] — 2026-04

### Hinzugefügt
- **Kanban-Board**: 8 Spalten (REQUIREMENT_ENGINEER → DEVOPS + FINISH), Drag & Drop via @dnd-kit, kein "Task hinzufügen" im aktiven Sprint
- **Auth-System**: Register, Login, Logout, JWT (BCrypt 12, In-Memory-Blocklist), `electron-store` für Token (nie localStorage)
- **8 KI-Agenten**: Requirements Engineer, Analyst, Researcher, Architect, Coder, Tester, Security Reviewer, DevOps — je mit individuellem System-Prompt
- **Coder-Agent**: CODE_DIFF generieren → Branch erstellen → Code pushen → Pull Request öffnen
- **RAG-Kontext**: pgvector-Embeddings (text-embedding-3-small via OpenRouter), Cosinus-Ähnlichkeit, Team-Scope, top-5 Similar
- **SSE-Streaming**: Agenten-Antworten werden live gestreamt (TaskDetail + TicketDetail)
- **Sprint-Management**: Erstellen mit Overlap-Validierung, Aktivieren (SprintScheduler), Abschließen, Auto-Carry-Over offener Tasks
- **Backlog**: Task-Liste, Prioritäten, Sprint-Zuweisung, Story-Points
- **Dokumentationsbibliothek (DocLib)**: 4 Scopes (COMPANY/TEAM/GROUP/PERSONAL), Obsidian-ähnlicher Editor, Wiki-Links, Datei-Upload (PDF/TXT/MD/DOC/DOCX, ≤20 MB)
- **Team-Chat**: Messages-Seite mit Unread-Count-Tracking
- **VCS-Verbindungen**: GitHub + GitLab (Tokens AES-256-verschlüsselt in DB)
- **MCP-Verbindungen**: GitHub, GitLab, JIRA, Custom
- **Admin-Panel**: Team-Verwaltung, User-Rollen, Einladungssystem per E-Mail
- **Abwesenheitskalender**: Woche/Monat/Jahr-Ansicht, farbcodiert
- **Flyway V1–V7**: Vollständiges Schema + Demo-Seed-Daten (13 User, 3 Teams, 9 Sprints)
- **Docker Compose**: PostgreSQL 16 + pgvector
```

- [ ] **Schritt 2: Prüfen** — Sicherstellen, dass alle Versionen vorhanden sind (0.1.0–0.7.0 + Unveröffentlicht) und das Format `## [Version] — YYYY-MM` korrekt ist.

- [ ] **Schritt 3: Committen**

```bash
git add CHANGELOG.md
git commit -m "docs: add CHANGELOG.md (Keep a Changelog, v0.1.0–v0.7.0)"
```

---

## Task 3: `.claude/docs/overview.md` aktualisieren

**Files:**
- Modify: `.claude/docs/overview.md`

- [ ] **Schritt 1: Status-Tabelle und Features aktualisieren**

In `overview.md` die Tabelle "Current Status" suchen (Zeile ~149) und das Datum sowie die Zeilen aktualisieren:

```markdown
## Current Status (2026-05-22)

| Component   | Status           | Details                                          |
|-------------|------------------|--------------------------------------------------|
| Frontend    | Vollständig      | Alle Pages inkl. VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog, PipelineProgress, NotificationBell |
| Backend     | Vollständig      | DDD-Struktur, alle Controller/Service/Repository; Flyway V1–V8; FeatureSummaryService, listBranches |
| Database    | Vollständig      | Flyway V1–V8, pgvector, Seed-Daten (13 User, 3 Teams, 9 Sprints) |
| Docker      | Vollständig      | `docker-compose.yml` — Backend + Postgres + Docling (--profile docling) + ClamAV (--profile clamav) |
| CI/CD       | Vollständig      | GitHub Actions — Backend Build+Test + Docker Build + Frontend Type-Check |
| Tests       | Nicht gestartet  | Test-Strategie definiert (Testcontainers) |
```

In der Liste der Core Features (Abschnitt "Core Features") nach "8. VCS & MCP Connections" folgenden Eintrag ergänzen:

```markdown
### 9. PO-Friendly VCS Integration
- VcsTokenWizard: 4-stufiger geführter Setup-Assistent für GitHub/GitLab PAT mit Scope-Erklärungen
- FeatureSummaryBlock: Plain-English-Zusammenfassung des Entwicklungsfortschritts im Review-Stadium
- CreatePRDialog: Vorausgefülltes PR-Erstellungs-Modal mit Branch-Dropdown
- `GET /vcs/{id}/branches`: Branches einer VCS-Verbindung abrufen
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/docs/overview.md
git commit -m "docs: update overview.md status to 2026-05-22, add v0.7.0 features"
```

---

## Task 4: `.claude/docs/tasks.md` aktualisieren

**Files:**
- Modify: `.claude/docs/tasks.md`

- [ ] **Schritt 1: PO-Friendly VCS-Sektion ergänzen**

Nach dem Block `## Sprint 2 — Kern-Workflow-Innovation` (oder am Ende der Sprint-2-Sektion) folgenden neuen Block einfügen:

```markdown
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
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/docs/tasks.md
git commit -m "docs: update tasks.md with Sprint 2.1 PO-Friendly VCS items"
```

---

## Task 5: `.claude/docs/next-steps.md` aktualisieren

**Files:**
- Modify: `.claude/docs/next-steps.md`

- [ ] **Schritt 1: Datum und erledigte P2-Punkte aktualisieren**

Erste Zeile ändern von:
```
Stand: 2026-04-29. Backend vollständig implementiert (V1–V8 Migrationen, alle Controller/Service/Repository). Frontend vollständig implementiert.
```
zu:
```
Stand: 2026-05-22. Backend vollständig implementiert (V1–V8 Migrationen, alle Controller/Service/Repository). Frontend vollständig implementiert inkl. VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog.
```

In der Tabelle "Was ist fertig" folgende Zeilen ergänzen (nach der bestehenden letzten Zeile `Flyway Migrations V1–V8`):

```markdown
| VCS: listBranches (GET /vcs/{id}/branches) | ✅ Fertig (2026-05-22) |
| VCS: VcsTokenWizard (4-Step PAT Setup) | ✅ Fertig (2026-05-22) |
| FeatureSummaryService (LLM Plain-English Summary) | ✅ Fertig (2026-05-22) |
| FeatureSummaryBlock (UI für Review-Stage) | ✅ Fertig (2026-05-22) |
| CreatePRDialog (PR-Modal mit Branch-Dropdown) | ✅ Fertig (2026-05-22) |
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/docs/next-steps.md
git commit -m "docs: update next-steps.md date and mark v0.7.0 features done"
```

---

## Task 6: `.claude/docs/roadmap.md` aktualisieren

**Files:**
- Modify: `.claude/docs/roadmap.md`

- [ ] **Schritt 1: Datum aktualisieren**

Erste Zeilen ändern von:
```
Stand: 2026-04-29  
Erstellt nach vollständiger Projektsichtung: Frontend ✅, Backend ✅, Docs ✅
```
zu:
```
Stand: 2026-05-22  
Aktualisiert nach vollständiger Projektsichtung: Frontend ✅, Backend ✅, Docs ✅
```

Im Executive Summary die erste Aufzählung ergänzen (nach Punkt 4):
```markdown
5. **PO-Friendly VCS** — VcsTokenWizard + FeatureSummaryService + CreatePRDialog ✅ abgeschlossen (0.7.0)
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/docs/roadmap.md
git commit -m "docs: update roadmap.md date and add v0.7.0 completion note"
```

---

## Task 7: `.claude/docs/frontend.md` aktualisieren

**Files:**
- Modify: `.claude/docs/frontend.md`

- [ ] **Schritt 1: Neue Komponenten in die korrekte Sektion einfügen**

Verifizierte Pfade (aus `frontend/src/renderer/src/`):
- `integration/VcsTokenWizard.tsx`
- `work/FeatureSummaryBlock.tsx`
- `work/CreatePRDialog.tsx`

Im Abschnitt `integration/` (nach `Connectivity.tsx`, `vcs.ts`, `mcp.ts`) einfügen:

```markdown
│   └── VcsTokenWizard.tsx  4-stufiger PAT-Setup-Assistent (GitHub/GitLab)
```

Im `work/`-Block nach `PushCodeDialog.tsx` einfügen:

```markdown
│   ├── FeatureSummaryBlock.tsx  Plain-English Feature-Summary im Review-Stage (TaskDetail/TicketDetail)
│   ├── CreatePRDialog.tsx  PR-Erstellungs-Modal mit Branch-Dropdown
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/docs/frontend.md
git commit -m "docs: update frontend.md with VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog"
```

---

## Task 8: `.claude/docs/api.md` aktualisieren

**Files:**
- Modify: `.claude/docs/api.md`

- [ ] **Schritt 1: Neue Endpunkte in den VCS-Abschnitt einfügen**

Im VCS-Abschnitt der `api.md` (nach dem bestehenden letzten VCS-Endpunkt) folgendes einfügen:

```markdown
### `GET /vcs/{connectionId}/branches` (authenticated)
Listet alle Branches der angegebenen VCS-Verbindung auf.
**Response:** `String[]`
```json
["main", "develop", "feature/my-branch"]
```

### `GET /tasks/{taskId}/feature-summary` (authenticated)
Gibt eine LLM-generierte Plain-English-Zusammenfassung des Entwicklungsfortschritts zurück.
**Response:** `FeatureSummaryDto`
```json
{
  "taskId": "uuid",
  "summary": "The authentication module has been designed and implemented...",
  "generatedAt": "2026-05-22T10:00:00Z"
}
```
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/docs/api.md
git commit -m "docs: update api.md with listBranches and feature-summary endpoints"
```

---

## Task 9: `CLAUDE.md` (Root) aktualisieren

**Files:**
- Modify: `CLAUDE.md`

- [ ] **Schritt 1: Status-Tabelle aktualisieren**

In der `## Status`-Tabelle die Zeilen aktualisieren:

```markdown
## Status

| Component | State                                                                                        |
|-----------|----------------------------------------------------------------------------------------------|
| Frontend  | Implementiert — alle Pages; AgentResultBlock (TEXT/CODE_DIFF/DOC_CHANGES/PR_STATUS/FEATURE_SUMMARY); VcsTokenWizard; FeatureSummaryBlock; CreatePRDialog; PipelineProgress; NotificationBell; DocLib |
| Backend   | Implementiert — DDD-Struktur, alle Controller/Service/Repository; SprintScheduler; TaskAgentResult + DevOpsScheduler + PushCodeService + FeatureSummaryService; listBranches |
| Database  | Flyway V1–V8 (V8: agent_chat_messages)                                                        |
```

- [ ] **Schritt 2: Committen**

```bash
git add CLAUDE.md
git commit -m "docs: update CLAUDE.md status table for v0.7.0"
```

---

## Task 10: `.claude/CLAUDE.md` aktualisieren

**Files:**
- Modify: `.claude/CLAUDE.md`

- [ ] **Schritt 1: Status Summary Tabelle aktualisieren**

In der `## Status Summary (as of ...)`-Tabelle Datum und Zeilen aktualisieren:

```markdown
## Status Summary (as of 2026-05-22)

| Component   | State                                                                                      |
|-------------|--------------------------------------------------------------------------------------------|
| Frontend    | **Phase 6 + Sprint 2.1 complete** — VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog, PipelineProgress, NotificationBell, Team-Switcher, PDF-Preview, alle prior phases |
| Backend     | **Phase 6 + Sprint 2.1 complete** — FeatureSummaryService, listBranches, alpine Dockerfile, ClamAvService, JWT blocklist with expiry cleanup, rate limiting on all agent endpoints, JSON logging for prod, ClamAV/Docling optional via docker profiles |
| Database    | Flyway V1–V8 (V1: vollständiges Schema inkl. agent_memory/audit_events/time_entries; V2: Demo-Seed optional; V8: agent_chat_messages) |
| Docker      | `docker-compose.yml` — backend + postgres + Docling (--profile docling) + ClamAV (--profile clamav); `.env.example` |
| CI/CD       | **GitHub Actions** — `.github/workflows/ci.yml` — Backend build+test + Docker build + Frontend type-check |
| MCP         | Connections stored + used as tools via McpToolExecutor                                     |
| Pipeline    | **Autonomous pipeline built** — `PipelineService` + SSE stream + `PipelineProgress.tsx`    |
| Burndown    | **Sprint Burndown Chart** + **Column Distribution Chart** in `SprintDetail.tsx`             |
| Bell        | **Notification Bell** — `NotificationBell.tsx` in Sidebar, polls every 30s                 |
| VCS UX      | **VcsTokenWizard** (4-step PAT setup) + **FeatureSummaryBlock** + **CreatePRDialog**        |
```

- [ ] **Schritt 2: Committen**

```bash
git add .claude/CLAUDE.md
git commit -m "docs: update .claude/CLAUDE.md status summary for v0.7.0"
```

---

## Abschluss-Checkliste

- [ ] `README.md` existiert im Root-Verzeichnis und enthält alle 10 Sections
- [ ] `CHANGELOG.md` existiert im Root-Verzeichnis und enthält Versionen 0.1.0–0.7.0 + Unveröffentlicht
- [ ] `CHANGELOG.md` folgt dem Keep a Changelog Format (Gruppen: Hinzugefügt/Behoben/Geändert/Entfernt)
- [ ] `.claude/docs/overview.md` enthält aktualisierte Status-Tabelle mit Datum 2026-05-22
- [ ] `.claude/docs/tasks.md` enthält Sprint 2.1-Sektion mit allen 8 erledigten Items
- [ ] `.claude/docs/next-steps.md` enthält aktualisiertes Datum und neue erledigte Items
- [ ] `.claude/docs/roadmap.md` enthält aktualisiertes Datum
- [ ] `.claude/docs/frontend.md` enthält VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog
- [ ] `.claude/docs/api.md` enthält `/vcs/{id}/branches` und `/tasks/{id}/feature-summary`
- [ ] `CLAUDE.md` (Root) enthält aktualisierte Status-Tabelle
- [ ] `.claude/CLAUDE.md` enthält aktualisierte Status Summary mit Sprint 2.1
- [ ] Alle Commits vorhanden (10 Commits für 10 Tasks)
