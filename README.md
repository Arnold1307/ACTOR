# ACTOR — Agentic Collaboration Tool for Organized Runtimes

**ACTOR** ist eine Electron-Desktop-Anwendung für Software-Teams, die ein **KI-gestütztes Kanban-Board** mit **autonomer Agenten-Pipeline** und **VCS-Integration** kombiniert. Jede Kanban-Spalte ist ein spezialisierter KI-Agent — der Entwickler bleibt in einem einzigen System statt zwischen Jira, ChatGPT und GitHub zu wechseln.

---

![Angemeldetes ACTOR-Dashboard mit lokal geseedetem Sprint und Backlog](docs/screenshots/ui.png)

*Startseite nach der Anmeldung: laufender Sprint je Agenten-Rolle, offene Aufgaben und Nachrichten. Alle Daten sind Demodaten.*

---

## 📋 Inhaltsverzeichnis

- [Was ist ACTOR?](#was-ist-actor)
- [Workflow: So funktioniert ACTOR](#workflow-so-funktioniert-actor)
- [Use Cases](#use-cases)
- [Features im Detail](#features-im-detail)
- [Die 8 Agenten-Rollen](#die-8-agenten-rollen)
- [Tech Stack](#tech-stack)
- [Architektur](#architektur)
- [Schnellstart](#schnellstart)
- [Entwicklung](#entwicklung)
- [Handoff und Spec-Import](#handoff-und-spec-import)
- [Dokumentation](#dokumentation)
- [Roadmap](#roadmap)
- [Mitwirken und Sicherheit](#mitwirken-und-sicherheit)

---

## Was ist ACTOR?

### Die Idee

Jede Kanban-Spalte ist ein KI-Agent. Wenn ein Entwickler eine Aufgabe in die Spalte „Architect" verschiebt, analysiert ein KI-Architekt die Aufgabe sofort und erstellt Architekturentscheidungen — ohne die Anwendung zu verlassen. Der Coder-Agent generiert vollständigen Code, erstellt Branches und öffnet Pull Requests automatisch.

### Das Problem, das ACTOR löst

Teams nutzen heute fragmentierte Workflows:
- **Jira** für Task-Management
- **ChatGPT / Claude** für Analyse und Code
- **GitHub / GitLab** für Versionierung und PRs

ACTOR vereint alles in einer Anwendung: **Task-Management + KI-Analyse + Code-Generierung + VCS-Integration**.

**Zielgruppe:** Kleine bis mittelgroße Software-Teams (5–30 Personen) mit agilen Workflows.

### Aktueller Status

✅ Frontend — zentrale Workflows implementiert. Electron-E2E liegt unter `frontend/e2e/electron.spec.ts` (27.11.2026: 3 von 3). Performance-Backlog siehe Roadmap
✅ Backend — DDD-Struktur, Controller/Services/Repositories, SprintScheduler und Integrationstests
✅ Datenbank — Flyway V1 und V3–V9 (`V8` stellt MCP auf `company-brain` um, `V9` ergänzt `sdlc_event_outbox`), pgvector, Demo-Seed
✅ Docker — docker-compose mit optionalen Profilen (Docling, ClamAV)  
✅ CI/CD — GitHub Actions (Backend-Integrationstests, Frontend-Typecheck, Vitest und Build; Node 24 LTS)

---

## Workflow: So funktioniert ACTOR

### Der Task-Lebenszyklus durch die Agent-Pipeline

```
REQUIREMENT_ENGINEER → ANALYST → ARCHITECT → CODER → TESTER → AI_KNOWLEDGE_BASE → DEVOPS → FINISH
```

**Das Kanban-Board IST die Agent-Pipeline.** Jede Spalte = ein Agent = ein Verarbeitungsschritt.

### Schritt-für-Schritt-Workflow

#### 1. Task erstellen (Backlog)
Tasks werden **ausschließlich im Backlog** erstellt. Der Ersteller wird automatisch als Beobachter eingetragen.

```
Backlog → "Task erstellen" → Beschreibung + Priorität + Velocity
```

#### 2. Task in Sprint planen
Tasks werden per Drag & Drop aus dem Backlog in einen **PLANNED** oder **ACTIVE** Sprint gezogen.

```
Backlog → Drag into Sprint → Sprint erscheint als Drop-Zone
```

#### 3. Sprint automatisch aktivieren
Der SprintScheduler aktiviert Sprints automatisch, sobald `startDate` erreicht ist — kein manuelles Aktivieren nötig.

```
Sprint (PLANNED) → 00:00 Uhr → Sprint (ACTIVE)
```

#### 4. Task durch die Agenten-Pipeline bewegen

**REQUIREMENT_ENGINEER**: User Stories und Akzeptanzkriterien generieren  
→ Task in ANALYST-Spalte ziehen

**ANALYST**: Machbarkeit, Risiken, Technologierecherche  
→ Task in ARCHITECT-Spalte ziehen

**ARCHITECT**: Architekturentscheidungen, ADRs, API-Contracts  
→ Task in CODER-Spalte ziehen (nur mit Architect-Ergebnis oder Design-Freigabe möglich)

**CODER**: Code generieren, Branch erstellen, Code pushen, PR öffnen  
→ Task in TESTER-Spalte ziehen

**TESTER**: Testpläne und Testfälle generieren  
→ Task in AI_KNOWLEDGE_BASE-Spalte ziehen

**AI_KNOWLEDGE_BASE**: Wissen als Dokumentation extrahieren  
→ Task in DEVOPS-Spalte ziehen

**DEVOPS**: CI/CD-Konfiguration, Deployment-Plan  
→ Task in FINISH-Spalte ziehen

#### 5. Task abschließen (FINISH)
Tasks in der FINISH-Spalte sind abgeschlossen:
- **Keine KI-Aktionen mehr möglich** (Backend-Guard verhindert LLM-Aufrufe)
- Task verschwindet aus „Meine Tasks" und „Meine Beobachtungen"
- Task bleibt im Board sichtbar für Metriken

#### 6. Sprint automatisch abschließen
Der SprintScheduler schließt Sprints automatisch am Enddatum:
- Unfertige Tasks → Nächster Sprint oder Backlog
- Automatische Retro-Dokument-Generierung

#### 7. Autonome Pipeline (Ein-Klick-Durchlauf)
Die autonome Pipeline führt **alle Agenten sequenziell** aus — jedes Ergebnis fließt als Kontext in den nächsten Prompt. Per „Run Pipeline" gestartet, mit Pause/Resume/Cancel-Funktion.

---

## Use Cases

### UC-1: User Registration & Login
- E-Mail + Passwort-Registrierung
- JWT-Authentifizierung (Token in electron-store)
- Automatische Team-Auswahl nach Login

### UC-2: Sprint Task Management
- Task-Erstellung nur im Backlog
- Drag & Drop zwischen Spalten (optimistic updates)
- Task-Zuweisung an Teammitglieder
- Watcher-System (automatisch + manuell)

### UC-3: Agent auf Task ausführen (Streaming)
- SSE-Streaming für Live-Token-Anzeige
- RAG-Kontext aus ähnlichen Dokumenten
- @-Mention für Dokument-Referenzen
- FINISH-Spalte: KI-Aktionen gesperrt

### UC-4: Coder Agent — Code Generation & Push
- **Step 1**: LLM generiert Code → CODE_DIFF (PENDING)
- **Step 2**: User pusht zu VCS → Branch + PR
- Unterstützt: GitHub, GitLab, Bitbucket

### UC-5: Manage VCS Connections
- Geführter Token-Wizard (VcsTokenWizard)
- Provider: GitHub, GitLab, Bitbucket
- Test-Connection-Endpoint

### UC-6: Manage MCP Connections
- Personal API Tokens (GitHub, GitLab, Jira, Custom)
- Token-Test mit Provider-spezifischer Logik
- AES-256-verschlüsselte Speicherung
- Bei Provider `COMPANY_BRAIN` kann `brain_context_for_files` bis zu zehn repo-relative Pfade an `POST /mcp` senden. Dafür im company-brain-Profil einen persönlichen MCP-Zugang erstellen und als Token der Verbindung hinterlegen. Die Suche läuft mit den GitLab-Rechten dieses Kontos; das Token ist auf `/mcp` beschränkt und gilt 30 Tage. Die übrigen vorhandenen `brain_*`-REST-Aufrufe verwenden weiterhin ihre bisherigen Endpunkte.

### UC-7: Backlog Management
- Task-Erstellung mit Priorität, Velocity, Dokument-Referenz
- Sprint-Erstellung mit Datumsbereich (Overlap-Validierung)
- Drag zu Sprint-Drop-Zones (COMPLETED gesperrt)

### UC-8: App Startup & Dependency Check
- Automatische Prüfung: `git --version`, `claude --version`
- SetupScreen bei fehlenden Abhängigkeiten
- Backend-URL-Konfiguration in Settings

### UC-9: DocLib — Knowledge Base
- 3 Sichtbarkeitsebenen: COMPANY / TEAM / PERSONAL
- Markdown-Editor + Datei-Upload (PDF, DOCX, TXT, MD)
- RAG-Indexierung für Agent-Kontext
- Retro-Dokumente (automatisch, schließbar)

### UC-10: Team Role Assignment
- Rollen: PRODUCT_OWNER, SCRUM_MASTER, DEVELOPER, BUSINESS_ANALYST
- Per-Team-Rollen, unabhängig von globaler User-Rolle
- TEAM_ADMIN kann Rollen vergeben

### UC-11: Sprint-Lifecycle (vollautomatisch)
- Sprint-Aktivierung bei `startDate <= today`
- Sprint-Abschluss bei `endDate <= today`
- Automatischer Task-Carry-Over
- Retro-Dokument-Generierung

### UC-13: Task beobachten (Watcher)
- Auto-Watcher beim Task-Erstellen
- Manuelles Watcher-Hinzufügen
- Dashboard-Filterung (ohne FINISH-Tasks)

### UC-14: Task-Detail Konsistenz
- TicketDetail (Popup) = TaskDetail (Vollseite)
- Gleiche Felder, gleiche Aktionen
- SSE-Streaming in beiden Ansichten

### UC-15: Sprint-Lifecycle-Automatisierung
- SprintScheduler (täglich 00:00)
- Automatische Aktivierung + Abschluss
- Kein manueller Eingriff nötig

### UC-16: Team-Abwesenheitskalender
- Kalenderansicht (Woche/Monat/Jahr)
- Farbcodierte Mitglieder
- Eigene Abwesenheiten verwalten

### UC-17: Sprint-Retrospektive (automatisch)
- Automatische Generierung bei Sprint-Abschluss
- Metriken, Action-Points, Team-Stimmung
- Von PO schließbar

### UC-A0: Erster Start — Admin-Setup
- 3-stufiger Wizard (Admin-Konto → LLM → Team)
- Nur einmalig (Admin-Check via DB)

### UC-A1–A6: Admin-Funktionen
- Team-Verwaltung + PO-Einladung
- Agenten-Definitionen bearbeiten
- LLM-Einstellungen pro Benutzer
- Admin-Unsichtbarkeit im Team-Kontext

---

## Features im Detail

### 🎯 Kanban-Board mit Agenten-Pipeline
8 spezialisierte KI-Agenten, eine pro Kanban-Spalte. Drag & Drop mit @dnd-kit, optimistische Updates, farbcodierte Agent-Header.

### 🤖 8 KI-Agenten
Jeder Agent hat eine spezifische Rolle, ein eigenes System-Prompt und kann konfiguriert werden:
| Agent | Aufgabe |
|-------|---------|
| Requirements Engineer | User Stories, Akzeptanzkriterien |
| Business Analyst | Machbarkeit, Risikoanalyse |
| Researcher | Technologierecherche |
| Solution Architect | Architektur, ADRs |
| Coder | Code + Branch + PR |
| Tester | Testfälle |
| AI Knowledge Base | Dokumentation |
| DevOps | CI/CD + Deployment |

### 🔄 Autonome Agenten-Pipeline
Ein Klick startet alle 7 Agenten sequenziell. Jedes Ergebnis fließt als Kontext in den nächsten Prompt (Kontext-Kaskade). Pause/Resume/Cancel via SSE.

### 💻 Coder-Agent
Generiert produktionsreifen Code aus Task-Beschreibung, erstellt Branch, pusht Dateien und öffnet PR — alles automatisch.

### 📚 RAG-gestützte Wissensbasis
pgvector-Embeddings aus Tasks, Kommentaren und Dokumenten reichern jeden Agenten-Prompt automatisch mit relevantem Team-Wissen an.

### 📝 Dokumentenbibliothek (DocLib)
Obsidian-ähnlicher Editor mit Wiki-Links, 4 Sichtbarkeitsebenen, PDF-Vorschau, automatischer RAG-Indexierung.

### 📊 Sprint-Management
Backlog, Sprint-Planung, Burndown-Chart, automatische Aktivierung und Carry-Over. Kein manuelles Sprint-Management nötig.

### 🔗 VCS-Integration
GitHub, GitLab, Bitbucket. Geführter PAT-Setup-Assistent, Feature-Summary auf Plain English, PR-Dialog.

### 🧪 Harness Hub
Unter **Harness Hub** lassen sich die dokumentierten Fähigkeiten von Prüfstand und Golden Path in einer Matrix vergleichen. Namen, Beschreibung, Kategorie, Fähigkeiten, Sprachen, Nachweise und Einschränkungen können als Pull Request im versionierten Katalog vorgeschlagen werden; Harness-ID, Runner und Quellpfad bleiben schreibgeschützt.

Mit passenden aktiven GitHub-Verbindungen zeigt ACTOR außerdem die letzten zehn Actions-Läufe und aufklappbare Job-/Step-Status an. ACTOR startet dabei keine Workflows und lädt keine Logs oder Artefakte herunter. Die angezeigten Läufe prüfen die Runner-Repositories selbst und sind kein fairer Leistungsvergleich auf einer gemeinsamen Ziel-Codebasis. Details zu Katalog und Berechtigungen: [Harness-Katalog in sdlc-plattform](https://github.com/Arnold1307/sdlc-plattform/tree/main/harnesses).

### 🔔 Benachrichtigungen
Notification-Bell in der Sidebar, pollt alle 30s. Agent-Benachrichtigungen bei Pipeline-Events, PR-Status, Fehlern.

### 👥 Team-Kollaboration
Team-Chat, Agent-Chat mit @-Mention, Direktnachrichten, Abwesenheitskalender, Team-Rollen.

### 🛡️ Sicherheit
contextIsolation, sandbox, AES-256 Token-Verschlüsselung, JWT-Blocklist, Rate-Limiting, ClamAV-Scanning.

---

## Die 8 Agenten-Rollen

| Spalte | Agent | Agent-Result-Typ | Beschreibung |
|--------|-------|------------------|-------------|
| REQUIREMENT_ENGINEER | Requirements Engineer | TEXT | User Stories, Akzeptanzkriterien, NFRs |
| ANALYST | Business Analyst | TEXT | Machbarkeit, Risikoregister, Technologierecherche, Aufwandsschätzung |
| ARCHITECT | Solution Architect | TEXT | C4-Architektur, ADRs, API-Contracts, Datenmodelle |
| CODER | Coder Agent | CODE_DIFF | Produktionsreifer Code, Branch-Erstellung, Push, PR |
| TESTER | Tester Agent | TEXT | Unit-/Integrations-/E2E-Tests, Security-Testcases |
| AI_KNOWLEDGE_BASE | AI Knowledge Base | DOC_CHANGES | Wissen als Markdown-Dokumentation extrahieren |
| DEVOPS | DevOps Engineer | PR_STATUS | CI/CD-Pipelines, IaC, Observability, Runbooks |
| FINISH | — | — | Abschluss-Spalte (kein Agent, kein LLM-Call) |

Zusätzlich gibt es **SPRINT_PLANNER** (Backlog-Priorisierung) und **CODE_REVIEWER** (PR-Review).

---

## Tech Stack

| Layer | Technologie | Version |
|-------|------------|---------|
| **Desktop** | Electron | 45 |
| **Frontend** | React + TypeScript + Vite + Tailwind CSS | 19 / 7 / 8 / 4 |
| **State** | Zustand | 5 |
| **HTTP** | axios | 1.9 |
| **Drag & Drop** | @dnd-kit | core 6 / sortable 10 |
| **Routing** | react-router-dom | v7 |
| **Backend** | Spring Boot + Java | 4.2 / 25 |
| **Security** | Spring Security + JWT (BCrypt 12) | — |
| **Persistence** | Spring Data JPA + PostgreSQL 16 + pgvector | — |
| **Migrations** | Flyway | V1, V3–V9 + dev-only seed (V2) |
| **LLM** | `company-mcp` KI-Gateway (OpenAI-kompatibel, WS-03 T12/T14) | `/llm` (ohne direkte Provider-Keys) |
| **Embeddings** | Über `company-mcp`-Gateway (Alias/Konfiguration im Gateway) | 1536-dim |
| **VCS** | GitHub REST v3, GitLab REST v4 | — |
| **Secrets** | AES-256/GCM (DB) + electron-store (Client) | — |
| **Container** | Docker Compose | — |
| **CI/CD** | GitHub Actions | — |

---

## Architektur

```
┌──────────────────────────────────────────────────────────────┐
│                    Electron Desktop App                       │
│                                                               │
│  Main Process                    Renderer Process            │
│  ├─ BrowserWindow                ├─ React 19 UI              │
│  ├─ electron-store (JWT, URL)    ├─ Zustand Store            │
│  ├─ Claude CLI (fallback)        ├─ axios API-Client         │
│  └─ IPC (contextBridge)          └─ Tailwind dark theme      │
│                    │ HTTP/JSON + JWT                          │
└────────────────────┼─────────────────────────────────────────┘
                     │
                     ▼
          ┌──────────────────────┐
          │   Spring Boot 4 API  │
          │   :8080 /api/v1      │
          │   JWT Auth           │
          │   DDD-Paketstruktur  │
          └──┬────────┬──────────┘
             │        │
     ┌───────┘        └──────────┐
     ▼                           ▼
┌──────────┐              ┌─────────────────┐
│PostgreSQL│              │  company-mcp    │
│16 +      │              │  KI-Gateway     │
│pgvector  │              │  (/llm/v1)      │
└──────────┘              └────────┬────────┘
                                   │
                      ┌────────────┘
                      ▼
           ┌──────────────────┐
           │ GitHub / GitLab  │
           │ REST APIs (VCS)  │
           └──────────────────┘
```

### Kommunikationspfade

| Von | Zu | Protokoll | Zweck |
|-----|----|-----------|-------|
| Renderer | Main Process | IPC | Token, CLI, Fenster |
| Renderer | Spring Boot | HTTP/JSON + JWT | Alle Daten |
| Spring Boot | company-mcp KI-Gateway | OpenAI-kompatibel HTTP | LLM + Embeddings (`ACTOR_AI_GATEWAY_*`) |
| Spring Boot | PostgreSQL | JDBC/JPA | Daten + Vektorsuche |
| Spring Boot | GitHub/GitLab | REST | VCS-Operationen |

---

## Schnellstart

### Voraussetzungen

- **Docker Desktop** — für PostgreSQL (`docker-compose.yml`, Ports an `127.0.0.1` gebunden)
- **Java 25+** und **Maven 3.9+** — für das Backend (entfällt beim Start mit `docker compose up -d`)
- **Node.js 24 LTS** (`.nvmrc`) und **npm 10+** — für das Frontend
- **company-mcp KI-Gateway** (optional für KI-Funktionen): `ACTOR_AI_GATEWAY_TOKEN`, `ACTOR_AI_GATEWAY_TENANT_ID`, `OPENAI_BASE_URL` (Basis `/llm`; direkte Provider-Schlüssel liegen seit WS-03 T14 nur noch in `company-mcp`)

### Setup (5 Minuten)

```bash
# 1. Repository klonen
git clone <repo-url>
cd ACTOR

# 2. Umgebungsvariablen setzen
cp .env.example .env
# .env befüllen: JWT_SECRET, ENCRYPTION_KEY, DB_PASSWORD (optional: ACTOR_AI_GATEWAY_*, OPENAI_BASE_URL)

# 3. Datenbank und Backend starten (Demo-Daten inklusive)
docker compose up -d --build

# 4. Alternativ das Backend ohne Container starten
docker compose up -d postgres
cd backend
set -a; . ../.env; set +a   # Werte aus .env laden (Git Bash unter Windows)
SPRING_PROFILES_ACTIVE=standalone mvn spring-boot:run

# 5. Frontend starten (neues Terminal, im Projektordner)
cd frontend
npm install
npm run dev
```

Die Anwendung öffnet sich automatisch als Electron-Fenster. Beim ersten Start wird der Setup-Assistent angezeigt.

---

## Entwicklung

### Backend

```bash
cd backend
set -a; . ../.env; set +a   # Werte aus .env laden (Git Bash unter Windows)
SPRING_PROFILES_ACTIVE=standalone mvn spring-boot:run
mvn test                     # Tests ohne Docker
mvn verify -Pdocker          # zusätzlich Testcontainers-Integrationstests
mvn package -DskipTests      # Produktions-JAR bauen
```

### Frontend

```bash
cd frontend
npm run dev          # Entwicklungsmodus (Electron + Vite HMR)
npm run build        # Produktions-Build
npx tsc --noEmit     # TypeScript prüfen
```

### Docker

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

Der Compose-Standard aktiviert das Spring-Profil `standalone` (inklusive `dev`):
ACTOR startet mit PostgreSQL ohne company-mcp- oder Ereignis-Service. KI-Agenten sind ohne
konfigurierten Provider nicht verfügbar. Für den gemeinsamen Betrieb mit
company-mcp `ACTOR_SPRING_PROFILES=integrated` setzen und
`ACTOR_AI_GATEWAY_BASE_URL`, `ACTOR_AI_GATEWAY_TOKEN`, `ACTOR_AI_GATEWAY_TENANT_ID` sowie die
`COMPANY_MCP_*`-Eventwerte konfigurieren.

### Projektstruktur

```
ACTOR/
├── frontend/              Electron + React + TypeScript
│   ├── src/main/          Electron Main Process (IPC, electron-store)
│   ├── src/preload/       contextBridge (sichere IPC-Brücke)
│   └── src/renderer/      React UI (Pages, Komponenten, Stores)
│       ├── identity/      Login, Personal, Profil
│       ├── team/          Settings, Onboarding
│       ├── work/          Dashboard, Sprint, Backlog, TaskDetail
│       ├── collaboration/ Messages, Documentation, Chat
│       ├── integration/   Connectivity, VCS, MCP
│       └── shared/        Store, API-Client, Types, Components
├── backend/               Spring Boot + Java 25 (DDD)
│   └── src/main/java/com/actor/
│       ├── identity/      Auth, User
│       ├── team/          Team, Invitation
│       ├── work/          Task, Sprint, Backlog, Agent, Pipeline
│       ├── collaboration/ Message, Document
│       ├── integration/   VCS, MCP
│       ├── llm/           Client, RAG, Prompt
│       ├── config/        Security, CORS, Rate-Limit
│       └── shared/        DTOs, Exceptions, Utils
├── docker-compose.yml
├── .env.example
├── .github/workflows/     CI/CD
├── docs/docs.md           Detaillierte Dokumentation
└── .claude/docs/          Technische Einzeldokumentation
```

---

## Handoff und Spec-Import

`POST /api/v1/work/agent-handoff`, `POST /api/v1/work/tasks/{taskId}/review-feedback`, `POST /api/v1/work/specs/import` und `POST /api/v1/teams/{teamId}/specs/import` verlangen die Umgebungsvariable `ACTOR_HANDOFF_TOKEN` und den Header `X-Actor-Handoff-Token`. Der Vergleich ist `MessageDigest.isEqual` auf UTF-8-Bytes.

Fehlt das konfigurierte Token, ist es leer oder nur Leerzeichen, antwortet jeder Aufruf mit 401 und der Fachservice wird nicht aufgerufen. Dasselbe gilt für einen fehlenden, leeren oder falschen Header. Die Routen bleiben in `SecurityConfig` `permitAll`.

Vor dem JDBC-Insert in `agent_handoff_receipts` flush't `ReviewFeedbackService` den `EntityManager`, damit die gerade gespeicherten Kommentar- und Result-Zeilen für die Fremdschlüssel sichtbar sind (analog zum Spec-Import und `task_documents`).

---

## Dokumentation

Für den Einstieg siehe [INTRODUCTION.md](INTRODUCTION.md) und die
[Architekturübersicht](docs/overview.svg).

Der lokale Dev-Seed stellt Testkonten und synthetische Team-, Sprint- und
Task-Daten bereit. Zugang und Startanleitung: [Lokale Demo](docs/local-demo.md).

| Thema | Datei |
|-------|-------|
| **Detaillierte Dokumentation (komplett)** | `docs/docs.md` |
| Änderungen je Version | `CHANGELOG.md` |
| Anwendungsfälle | `USE-CASE.md` |
| Ablauf Task, Sprint und Handoff | `WORKFLOW.md` |
| Projektübersicht & Vision | `.claude/docs/overview.md` |
| Use Cases (UC-1 bis UC-17) | `.claude/docs/usecases.md` |
| Systemarchitektur & Design | `.claude/docs/design.md` |
| REST API & DTOs | `.claude/docs/api.md` |
| Frontend-Architektur | `.claude/docs/frontend.md` |
| Agenten & LLM-Flows | `.claude/docs/agent-flows.md` |
| Domain-Modell | `.claude/docs/domain-model.md` |
| Datenbank & RAG | `.claude/docs/database-rag.md` |
| Sicherheitsmodell | `.claude/docs/security.md` |
| Admin-Setup & Onboarding | `.claude/docs/admin-onboarding.md` |
| Roadmap & Prioritäten | `.claude/docs/roadmap.md` |
| Agent-Result-Blöcke | `.claude/docs/agent-result-blocks.md` |
| Backlog & Sprint UX | `.claude/docs/backlog-sprint-ux.md` |
| DocLib v2 Architektur | `.claude/docs/doclib-v2-architecture.md` |
| Nächste Schritte | `.claude/docs/next-steps.md` |
| ADRs & Konventionen | `.claude/docs/others.md` |

---

## Roadmap

### Aktuelle Prioritäten

| Phase | Status | Inhalt |
|-------|--------|--------|
| **Stabilisierung** | 🔄 Doing | Offener manueller End-to-End-Smoke-Test, Frontend-API-Grenzen |
| **Team-Workflow** | 📅 Geplant | Kapazitätsplanung, Definition of Done, Abhängigkeiten und Sprint-Risiken |
| **Agent-Plattform** | 📅 Geplant | MCP-Tool-Freigaben, Auditierbarkeit, Abbruch/Fortsetzung und Kostenlimits |
| **Technische Qualität** | 📅 Geplant | Route-Splitting, OpenAPI-Typen, Electron-End-to-End-Tests, einheitlicher DM-Kanal |

### Kommende Innovationen

- **Kapazitätsplanung** — Abwesenheiten, Velocity und Sprint-Ziel in einen nachvollziehbaren Vorschlag verbinden
- **Task-Abhängigkeiten und Blocker** — Risiken sichtbar machen und in Sprint-Prognosen berücksichtigen
- **Sichere MCP-Tools** — Team-Allowlist, Freigabe für schreibende Aktionen, Audit und Kostenlimit
- **Zuverlässige Agent-Läufe** — Abbruch, Wiederaufnahme, begrenzte Retries und Ergebnis-Historie

---

## Lizenz

Alle Rechte vorbehalten, keine freie Lizenz: siehe [`LICENSE`](LICENSE). Sicherheitsmeldungen siehe [`SECURITY.md`](SECURITY.md).

---

*ACTOR — Built with ❤️ for software teams that ship.*

## Mitwirken und Sicherheit

- **Beiträge** laufen über Pull Requests; Änderungen nach `main` führt der Inhaber `Arnold1307` zusammen.
- **Keine Geheimnisse ins Repo.** `.env`-Dateien und private Schlüssel sind per `.gitignore` ausgeschlossen.

## Engineering-Leitfaden und Agenten

- [Engineering- und Spezifikationsleitfaden](docs/engineering-guide.md)
- [Agent-Anweisungen](AGENTS.md)
- [Skills](.agents/skills/) und [Agents](.agents/agents/)
