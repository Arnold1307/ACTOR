# ACTOR — Detaillierte Dokumentation

> **ACTOR (Agentic Collaboration Tool for Organized Runtimes)** — Eine Electron-Desktop-Anwendung für Software-Teams, die ein KI-gestütztes Kanban-Board mit VCS-Integration und autonomer Agenten-Pipeline kombiniert.

Für den Einstieg siehe [README](../README.md) und
[INTRODUCTION](../INTRODUCTION.md); [Architekturübersicht](overview.svg).
Lokales Testkonto, Seed-Daten und authentifizierte UI-Aufnahme:
[Lokale Demo](local-demo.md).

---

## Inhaltsverzeichnis

1. [Projektübersicht & Vision](#1-projektübersicht--vision)
2. [Systemarchitektur](#2-systemarchitektur)
3. [Tech Stack im Detail](#3-tech-stack-im-detail)
4. [Komponenten & Module](#4-komponenten--module)
5. [Frontend-Architektur](#5-frontend-architektur)
6. [Backend-Architektur](#6-backend-architektur)
7. [Datenbank & RAG](#7-datenbank--rag)
8. [Sicherheitsmodell](#8-sicherheitsmodell)
9. [Agenten & LLM-Flows](#9-agenten--llm-flows)
10. [Domain-Modell](#10-domain-modell)
11. [API-Referenz](#11-api-referenz)
12. [Admin-Setup & Onboarding](#12-admin-setup--onboarding)
13. [REST API Endpoints (Übersicht)](#13-rest-api-endpoints-übersicht)
14. [Entwicklung & Contribution](#14-entwicklung--contribution)

---

## 1. Projektübersicht & Vision

### Was ist ACTOR?

ACTOR ist eine Electron-Desktop-Anwendung, die ein **KI-gestütztes Kanban-Board** mit **autonomen KI-Agenten** und **VCS-Integration** kombiniert. Jede Kanban-Spalte ist ein spezialisierter KI-Agent: Wenn ein Entwickler eine Aufgabe in die Spalte „Architect" verschiebt, analysiert ein KI-Architekt die Aufgabe sofort und erstellt Architekturentscheidungen — ohne die Anwendung zu verlassen.

### Vision

ACTOR ersetzt den fragmentierten Workflow aus **Jira + ChatGPT + GitHub** durch ein einheitliches System für:

| Bereich | Beschreibung |
|---------|-------------|
| **Task-Management** | Kanban-Board, Sprint-Planung, Backlog-Verwaltung |
| **KI-Analyse** | 8 spezialisierte Agenten pro Entwicklungsphase |
| **Code-Generierung** | Coder-Agent erstellt Branches und PRs automatisch |
| **Team-Kollaboration** | Team-Chat, Agent-Chat, Dokumentenbibliothek |
| **VCS-Integration** | GitHub, GitLab, Bitbucket (Token-gesteuert) |
| **Wissensmanagement** | RAG-gestützte Agenten mit pgvector-Embeddings |

**Zielgruppe:** Kleine bis mittelgroße Software-Teams (5–30 Personen) mit agilen Workflows.

### Aktueller Status (2026-06-08)

| Komponente | Status | Details |
|------------|--------|---------|
| **Frontend** | ✅ Vollständig | Alle Pages, Komponenten, AgentResultBlock, VcsTokenWizard, FeatureSummaryBlock, NotificationBell, DocLib |
| **Backend** | ✅ Vollständig | DDD-Struktur, alle Controller/Service/Repository, SprintScheduler, PipelineService, PushCodeService |
| **Datenbank** | ✅ Vollständig | Flyway V1–V8, pgvector, Demo-Seed-Daten |
| **Docker** | ✅ Vollständig | docker-compose mit optionalen Profilen (Docling, ClamAV) |
| **CI/CD** | ✅ Vollständig | GitHub Actions: Build + Test + Docker + Type-Check |

---

## 2. Systemarchitektur

### Architektur auf einen Blick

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
          │   Spring Boot 4.2 API │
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

### Kommunikationspfade

| Von | Zu | Protokoll | Zweck |
|-----|----|-----------|-------|
| Renderer | Main Process | IPC (contextBridge) | Token-Zugriff, CLI-Calls, Fenstersteuerung |
| Renderer | Spring Boot | HTTP/JSON + JWT | Alle Datenoperationen |
| Main Process | Claude Code CLI | `spawn()` | Fallback-Agent-Ausführung |
| Spring Boot | Claude API | Anthropic SDK | LLM-Calls + Embeddings |
| Spring Boot | PostgreSQL | JDBC/JPA | Persistenz + pgvector-Suche |
| Spring Boot | GitHub/GitLab | REST API | VCS: Branches, Files, PRs |
| Spring Boot | OpenRouter | REST API | Embedding-Modell |

### Datenfluss Frontend → Backend

```
User Action
  → React Component
    → useAppStore action
      → api/*.ts function
        → axios client (auto-attaches JWT from IPC)
          → Spring Boot REST endpoint
            → Service layer (business logic)
              → Repository (JPA)
                → PostgreSQL
```

**Optimistic Updates** werden für `moveTask`, `updateTask`, `assignTask`, `unassignTask` verwendet:
- Store wird sofort aktualisiert (vor API-Call)
- Bei API-Fehler → Revert des Store-Zustands

---

## 3. Tech Stack im Detail

| Layer | Technologie | Version | Zweck |
|-------|-------------|---------|-------|
| **Desktop** | Electron | 41 | Desktop-App-Shell |
| **Frontend** | React | 18.3 | UI-Framework |
| | TypeScript | 5.8 | Typsicherheit |
| | Zustand | 5 | State-Management |
| | Tailwind CSS | 4 | Styling (Dark Theme) |
| | axios | 1.9 | HTTP-Client mit JWT-Interceptor |
| | @dnd-kit | 6/8 | Kanban Drag & Drop |
| | react-router-dom | v6 | Client-seitiges Routing |
| | lucide-react | 0.511 | Icons |
| | electron-store | 8.x | Persistente Settings (Main Process) |
| | electron-vite | 5.x | Build-Tool |
| **Backend** | Spring Boot | 3 | Java-Backend-Framework |
| | Java | 21 | Laufzeitumgebung |
| | Spring Security | - | JWT-Authentifizierung |
| | Spring Data JPA | - | Datenbankzugriff |
| | Flyway | - | Datenbank-Migrationen |
| **Datenbank** | PostgreSQL | 16 | Primäre Datenbank |
| | pgvector | - | Vektor-Ähnlichkeitssuche |
| **LLM** | Claude API (Anthropic SDK) | - | KI-Agenten |
| | OpenAI text-embedding-3-small | - | Embeddings (via OpenRouter) |
| **VCS** | GitHub REST API v3 | - | Version Control |
| | GitLab REST API v4 | - | Version Control |
| **Security** | BCrypt | 12 | Passwort-Hashing |
| | AES-256/GCM | - | Token-Verschlüsselung |

### Projektstruktur

```
ACTOR/
├── frontend/              Electron + React + TypeScript
│   ├── src/main/          Electron Main Process (IPC, electron-store)
│   ├── src/preload/       contextBridge (sichere IPC-Brücke)
│   └── src/renderer/      React UI (Pages, Komponenten, Stores)
├── backend/               Spring Boot + Java 25 (DDD-Paketstruktur)
│   ├── src/main/java/     Domains: identity, team, work, collaboration, integration, llm
│   └── src/main/resources/db/migration/  Flyway-Migrationen V1–V8
├── docker-compose.yml     Postgres + Backend + optionale Profile
├── .env.example           Pflichtfelder für Konfiguration
├── .github/workflows/     CI/CD (Build + Test + Docker)
└── .claude/docs/          Technische Dokumentation
```

---

## 4. Komponenten & Module

### 4.1 Frontend-Komponenten

#### Pages und ihre Routen

| Route | Komponente | Beschreibung |
|-------|-----------|-------------|
| `/` | `App.tsx` | Auth-Init + HashRouter |
| `/login` | `Login.tsx` | Login/Register-Tabs |
| `/dashboard` | `Dashboard.tsx` | Meine Tasks, Sprints, Doku-Count, ungelesene Nachrichten |
| `/sprint` | `Sprint.tsx` | Kanban-Board (aktiver Sprint) |
| `/sprints/:sprintId` | `SprintDetail.tsx` | Sprint-Task-Liste mit Drag-to-Reorder |
| `/backlog` | `Backlog.tsx` | Task-Liste + Sprint-Erstellung + Drag-to-Sprint-Zones |
| `/tasks/:taskId` | `TaskDetail.tsx` | Vollseiten-Task-Detail mit SSE-Streaming |
| `/messages` | `Messages.tsx` | Team-Chat + Agent-Chat |
| `/documentation` | `DocLib.tsx` | Dokumentenbibliothek |
| `/documentation/:id` | `DocDetail.tsx` | Dokument-Detailansicht |
| `/documentation-tree` | `Documentation.tsx` | Obsidian-ähnlicher Editor |
| `/personal` | `Personal.tsx` | Team-Mitglieder + Abwesenheitskalender |
| `/personal-details` | `PersonalDetails.tsx` | Eigenes Profil + Verfügbarkeit |
| `/connectivity` | `Connectivity.tsx` | VCS + MCP-Verbindungen |
| `/settings` | `Settings.tsx` | Backend-URL + Logout |
| `/admin-teams` | `AdminTeams.tsx` | Team-Verwaltung (Admin) |
| `/admin-agents` | `AdminAgents.tsx` | Agenten-Verwaltung (Admin) |
| `/admin-users` | `AdminUsers.tsx` | Benutzer-Verwaltung (Admin) |
| `/info` | `Info.tsx` | App-Info |

#### Kern-Komponenten

| Komponente | Beschreibung |
|-----------|-------------|
| **KanbanBoard.tsx** | Drag & Drop Kanban mit @dnd-kit — 8 Spalten |
| **TicketCard.tsx** | Sortierbare Task-Karte mit Velocity-Kreis + Assignee-Avatar |
| **TicketDetail.tsx** | Task-Modal: Edit, SSE-Streaming, @-Mention Docs, Watchers |
| **TaskDetail.tsx** | Vollseiten-Task-Detail (identisch zu TicketDetail) |
| **AgentResultBlock.tsx** | Lädt und rendert Agent-Ergebnisse für aktive Spalte |
| **TextAgentResult.tsx** | Markdown-Rendering für TEXT-Typ |
| **CodeDiffResult.tsx** | CODE_DIFF: Dateiliste + "Code pushen"-Button |
| **DocChangesResult.tsx** | DOC_CHANGES: Dateiliste + "Lokal anwenden" |
| **DevOpsResult.tsx** | PR_STATUS: PR-Status-Badge, Pipeline-Badge, Links |
| **GitFileDiff.tsx** | Klappbarer Datei-Diff-Viewer |
| **PushCodeDialog.tsx** | Modal: Branch-Name für Code-Push |
| **FeatureSummaryBlock.tsx** | Plain-English Feature-Summary |
| **CreatePRDialog.tsx** | PR-Erstellungs-Modal mit Branch-Dropdown |
| **PipelineProgress.tsx** | Live-Pipeline-Fortschritt |
| **NotificationBell.tsx** | Glocke mit ungelesenen Benachrichtigungen |
| **VcsTokenWizard.tsx** | 4-stufiger PAT-Setup-Assistent |
| **DocEditor.tsx** | Split/Edit/Preview Markdown-Editor |
| **DocFileTree.tsx** | Dateibaum (COMPANY/TEAM/PERSONAL) |

### 4.2 Backend-Module

Die Backend-Struktur folgt dem **Domain-Driven Design (DDD)**:

```
com.actor
├── identity/          Authentifizierung & Benutzerverwaltung
│   ├── auth/          JWT, Login/Register, Logout
│   └── user/          User-Profil, Absenzen
├── team/              Team-Verwaltung
│   ├── TeamController, TeamService, TeamRepository
│   └── invitation/    Einladungssystem
├── work/              Core-Bereich: Tasks, Sprints, Agenten
│   ├── task/          Task CRUD, Kommentare, Watcher
│   ├── sprint/        Sprint CRUD, SprintScheduler
│   ├── backlog/       Backlog-Verwaltung
│   └── agent/         Agenten, LLM-Calls, Agent-Ergebnisse, Pipeline
├── collaboration/     Kollaboration
│   ├── message/       Team-Chat
│   ├── directmessage/ Direktnachrichten
│   └── document/      Dokumentenbibliothek (DocLib)
├── integration/       Externe Integrationen
│   ├── vcs/           VCS-Verbindungen (GitHub, GitLab, Bitbucket)
│   └── mcp/           MCP-Verbindungen
├── llm/               LLM-Integration
│   ├── client/        AnthropicLlmClient, OpenAiLlmClient
│   ├── rag/           RAG-Service, Embedding-Indexierung
│   └── prompt/        Prompt-Templates
├── config/            Security, CORS, Rate-Limiting
└── shared/            DTOs, Exceptions, Utils
```

---

## 5. Frontend-Architektur

### State-Management (Zustand)

```typescript
useAppStore (Zustand)
├── Auth State:      user, teams, currentTeam
├── Sprint State:    activeSprint (mit eingebetteten Tasks)
├── Backlog State:   backlogTasks[]
├── Team State:      teamMembers[], agents[], currentUserTeamRole
├── Connection State: vcsConnections[], mcpConnections[]
├── Documents:       documents[], documentCount, currentDocument
├── Messages:        messages[], unreadMessageCount
├── Absences:        myAbsences[], teamAbsences[]
├── UI State:        initializing, loadingData, error, notes
└── Actions:         login, logout, selectTeam, loadTeamData,
                     createTask, moveTask, assignTask,
                     sendAgentMessage, triggerCoderAction,
                     addVcsConnection, addMcpConnection, ...
```

### App-Initialisierung

```
1. App.tsx mountet
2. window.electron.checkDependencies()
   ├── OK → continue
   └── FAIL → SetupScreen
3. window.electron.getBackendUrl()
4. initApiClient(backendUrl) → set axios baseURL
5. store.initialize()
   ├── window.electron.getAuthToken() → null? → Login
   └── token found → authApi.me() + teamsApi.getMyTeams()
       ├── Success → selectTeam(teams[0]) → loadTeamData
       └── 401 → clear token → Login
```

### IPC API (window.electron)

| Funktion | Beschreibung |
|----------|-------------|
| `checkDependencies()` | Prüft git + claude CLI |
| `getUser() / setUser(user) / clearUser()` | User-Profil in electron-store |
| `getBackendUrl() / setBackendUrl(url)` | Backend-URL in electron-store |
| `getAuthToken() / setAuthToken(token\|null)` | JWT-Token (verschlüsselt) |
| `minimize() / maximize() / close()` | Fenstersteuerung |
| `runAgent(role, context)` | Claude CLI Fallback (Dev only) |
| `openExternal(url)` | URL im Standard-Browser öffnen |
| `readFile(filePath) / writeFile(filePath, content)` | Lokale Datei-Operationen |

### Optimistic Update Pattern

```typescript
async moveTask(taskId, column) {
  const prev = findTask(get(), taskId)           // save current state
  set((s) => patchTask(s, taskId, (t) => ({ ...t, column })))  // optimistic
  try {
    await tasksApi.move(taskId, column)           // API call
  } catch {
    if (prev) set((s) => patchTask(s, taskId, () => prev))     // revert on error
  }
}
```

---

## 6. Backend-Architektur

### Schichten-Architektur (DDD)

```
Controller (REST) → Service (Business Logic) → Repository (JPA) → Datenbank
```

Jede Domäne folgt dieser Struktur:
- **Controller**: REST-Endpunkte, DTO-Validierung
- **Service**: Geschäftslogik, Transaktionen
- **Repository**: JPA-Repositories, native Queries
- **DTOs**: Request/Response-DTOs (JPA-Entities werden nie direkt serialisiert)

### SprintScheduler — Vollautomatischer Sprint-Lifecycle

Der `SprintScheduler` läuft täglich um 00:00 Uhr (`@Scheduled(cron = "0 0 0 * * *")`):

**Sprint-Aktivierung:**
1. Sucht alle PLANNED Sprints mit `startDate <= today`
2. Prüft, ob das Team bereits einen ACTIVE Sprint hat
3. Falls kein ACTIVE Sprint → setzt Status auf ACTIVE

**Sprint-Abschluss:**
1. Sucht alle ACTIVE Sprints mit `endDate <= today`
2. Unfertige Tasks (`column != FINISH`) werden verschoben:
   - → Nächster PLANNED Sprint des Teams
   - → Team-Backlog, falls kein nächster Sprint
3. Setzt Sprint-Status auf COMPLETED
4. Generiert automatisch ein Retro-Dokument

### PipelineService — Autonome Agent-Pipeline

Der `PipelineService` iteriert durch die Agent-Spalten einer Task und führt jeden Agenten sequenziell aus. Jedes Agenten-Ergebnis wird als Kontext in den nächsten Prompt injiziert (Kontext-Kaskade). Die Pipeline kann pausiert, fortgesetzt oder abgebrochen werden.

---

## 7. Datenbank & RAG

### PostgreSQL 16+ mit pgvector

Die Datenbank wird komplett über Flyway-Migrationen verwaltet (`ddl-auto: validate`).

#### Flyway Migrationen

| Migration | Inhalt |
|-----------|--------|
| V1__init_schema.sql | Vollständiges Schema: alle Tabellen, Indexes, Constraints |
| V2__seed_data.sql | Demo-Daten (10 Agenten, 13 User, 3 Teams, 9 Sprints, 40+ Tasks) |
| V3–V8 | Inkrementelle Änderungen (TaskAgentResult, FeatureSummary, AgentChat, etc.) |

#### Wichtige Tabellen

| Tabelle | Beschreibung |
|---------|-------------|
| `users` | Benutzer inkl. verschlüsselter LLM-Keys |
| `teams` | Teams |
| `user_team_membership` | N:M mit TeamRole (PRODUCT_OWNER, SCRUM_MASTER, etc.) |
| `sprints` | Sprints mit Status (PLANNED, ACTIVE, COMPLETED) |
| `tasks` | Aufgaben mit Spalte, Priorität, Velocity, Position |
| `task_comments` | Kommentare (User + Agent) |
| `task_agent_results` | Agent-Ergebnisse pro Task+Role (TEXT, CODE_DIFF, DOC_CHANGES, PR_STATUS) |
| `agents` | KI-Agenten-Definitionen (10 Stück) |
| `documents` | Dokumentenbibliothek (TEXT/FILE, 3 Scopes) |
| `embedding_documents` | pgvector-Embeddings (1536-dim) für RAG |
| `vcs_connections` | VCS-Verbindungen (Token AES-256 verschlüsselt) |
| `mcp_connections` | MCP-Verbindungen (Token AES-256 verschlüsselt) |
| `agent_chat_messages` | Agent-Chat-Verlauf |

### RAG (Retrieval-Augmented Generation)

**pgvector Setup:**
```sql
CREATE EXTENSION IF NOT EXISTS vector;
CREATE TABLE embedding_documents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  content TEXT NOT NULL,
  embedding vector(1536),
  source_type VARCHAR(20) NOT NULL,  -- TASK, COMMENT, DOCUMENT
  source_id UUID NOT NULL,
  team_id UUID NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

**Automatische Indexierung (via `@EventListener`):**
| Event | Aktion |
|-------|--------|
| Task erstellt/aktualisiert | Embedding von task.title + description → TASK |
| TaskComment (AGENT) | Embedding von comment.content → COMMENT |
| Dokument hochgeladen | Embedding von document.text → DOCUMENT |

**Embedding-Modell:** `text-embedding-3-small` via OpenRouter API (1536 Dimensionen)

**Vector Search:**
```sql
SELECT *, 1 - (embedding <=> :queryVector) AS similarity
FROM embedding_documents
WHERE team_id = :teamId
ORDER BY embedding <=> :queryVector
LIMIT :limit;
```

---

## 8. Sicherheitsmodell

### Authentifizierung & Autorisierung

| Mechanismus | Details |
|-------------|---------|
| **JWT** | HMAC-SHA256, 8h Gültigkeit, Claims: userId, email, role, teamIds |
| **Passwort** | BCrypt mit Strength 12 (2^12 Iterationen) |
| **Token-Storage** | electron-store (Main Process, verschlüsselt) — nie localStorage |
| **Logout** | Token in Blocklist (In-Memory mit Expiry-Cleanup alle 15min) |

### Electron-Härtung

```typescript
webPreferences: {
  contextIsolation: true,   // Getrennte JS-Kontexte
  nodeIntegration: false,   // Kein Node.js im Renderer
  sandbox: true             // OS-Level-Prozessisolierung
}
```

### Autorisierungs-Matrix

| Aktion | Erforderliche Rolle |
|--------|-------------------|
| Eigene Daten lesen/schreiben | Authenticated |
| Team-Daten lesen | Team-Mitglied |
| Team-Daten schreiben | Team-Mitglied |
| Agent-Prompts bearbeiten | ADMIN |
| VCS-Verbindungen verwalten | TEAM_ADMIN oder ADMIN |
| MCP-Verbindungen verwalten | Team-Mitglied |
| Benutzer verwalten | ADMIN |
| Team-Rollen vergeben | TEAM_ADMIN |

### Token-Verschlüsselung

Alle VCS- und MCP-Tokens werden mit AES-256/GCM (authenticated encryption) verschlüsselt:
```
Encryption Key: ENCRYPTION_KEY env var (32 Bytes = 256 Bit)
Storage: Encrypted Hex-String in DB
Decryption: Nur zur Laufzeit im Service-Layer (nie geloggt)
```

### Rate-Limiting

| Endpunkt | Limit |
|----------|-------|
| `POST /auth/login` | 5 req/min pro IP |
| `POST /auth/register` | 3 req/min pro IP |
| `POST /tasks/{id}/agent-message` | 10 req/min pro User |
| `POST /tasks/{id}/coder-action` | 5 req/min pro User |

---

## 9. Agenten & LLM-Flows

### Die 8 Agenten-Rollen

| Agent-Role | Kanban-Spalte | Aufgabe |
|------------|---------------|---------|
| REQUIREMENT_ENGINEER | REQUIREMENT_ENGINEER | User Stories, Akzeptanzkriterien, NFRs |
| ANALYST | ANALYST | Machbarkeit, Risiko, Technologierecherche |
| ARCHITECT | ARCHITECT | C4-Architektur, ADRs, API-Contracts, Datenmodelle |
| CODER | CODER | Produktionsreifer Code, Branch/Push, PRs |
| TESTER | TESTER | Unit-/Integrations-/E2E-Tests |
| AI_KNOWLEDGE_BASE | AI_KNOWLEDGE_BASE | Dokumentation als Markdown extrahieren |
| DEVOPS | DEVOPS | CI/CD-Pipelines, IaC, Observability |
| FINISH | FINISH | Kein Agent — Abschluss-Spalte (LLM-Guard) |

Zusätzlich gibt es zwei nicht-spaltengebundene Agenten:
- **SPRINT_PLANNER** — Empfiehlt Sprint-Backlog basierend auf Kapazität
- **CODE_REVIEWER** — Reviewt PR-Diffs

### Flow 1b: Task → Agent Stream → SSE (Primärer UI-Pfad)

Der Standard-Weg für Agent-Aufrufe in `TicketDetail` und `TaskDetail`:

```
POST /api/v1/tasks/{taskId}/agent-stream
SSE Events:
  data: {"type":"token","content":"<text chunk>"}
  data: {"type":"done","comment":{...TaskCommentDto},"agentResult":{...TaskAgentResultDto}}
  data: {"type":"error","message":"<reason>"}
```

**Backend-Sequenz:**
1. Task laden → FINISH-Guard → Agent auto-assign → RAG-Kontext
2. LLM-Streaming (SSE-Tokens via onToken-Callback)
3. Kommentar speichern → RAG-Indexierung
4. `done`-Event mit TaskCommentDto + TaskAgentResultDto

### Flow 2: Coder Agent — Two-Step Code Push

**Step 1 — Generate (via Flow 1b):**
LLM generiert Code → `CODE_DIFF` mit Status=PENDING gespeichert

**Step 2 — Push:**
```
POST /api/v1/tasks/{taskId}/agent-result/push-code
Body: { "branchName": "feature/my-feature" }
```
1. VCS-Verbindung laden
2. Branch erstellen (via GitHub/GitLab API)
3. Code-Dateien pushen
4. Optional: Pull Request erstellen

### Prompt-Template

```
[System Prompt]
{agent.systemPrompt}

[Context]
Relevanter Kontext:
[Quelle: Dokument "Architecture Overview"] <full content>
[Quelle: Task #42] <content of similar task>
[Quelle: Comment #108] <content of similar comment>

[User Message]
{task.title}

{task.description}

{userMessage (optional, kann @DocTitle-Referenzen enthalten)}
```

### LLM-Konfiguration

| Einstellung | Default | Überschreibung |
|-------------|---------|----------------|
| Default-Modell | claude-sonnet-4-6 | agent.model pro Agent |
| Max-Tokens | 4096 | Konfigurierbar |
| Timeout | 60s (Backend) | 120s (CLI-Fallback) |
| Embedding-Modell | text-embedding-3-small | Via OpenRouter API |

---

## 10. Domain-Modell

### Entity-Beziehungen

```
User ──────────────── Team          (N:M via user_team_membership + team_role)
User ──────────────── UserAbsence   (1:N, user-scoped)
Team ──────────────── Sprint        (1:N, one ACTIVE per Team)
Team ──────────────── Backlog       (1:1)
Team ──────────────── VcsConnection (1:N)
Team ──────────────── McpConnection (1:N)
Team ──────────────── Message       (1:N)
Team ──────────────── Document      (1:N)
Team ──────────────── AgentChatMessage (1:N, per user)
Sprint ───────────── Task           (1:N)
Backlog ───────────── Task          (1:N)
Task ────────────────── TaskComment      (1:N)
Task ────────────────── TaskAgentResult (1:N, UNIQUE(task_id, agent_role))
Task ────────────────── AgentNotification (1:N)
Task ────────────────── Agent        (N:1, selectedAgent)
Agent ──────────────── AgentRole    (1:1 Enum)
EmbeddingDocument ───── sourceId    (polymorphic: Task, Comment, Document)
```

### Enum-Definitionen

| Enum | Werte |
|------|-------|
| AgentRole | REQUIREMENT_ENGINEER, ANALYST, ARCHITECT, CODER, TESTER, AI_KNOWLEDGE_BASE, DEVOPS, FINISH |
| TaskColumn | REQUIREMENT_ENGINEER, ANALYST, ARCHITECT, CODER, TESTER, AI_KNOWLEDGE_BASE, DEVOPS, FINISH |
| TaskPriority | LOW, MEDIUM, HIGH, CRITICAL |
| SprintStatus | PLANNED, ACTIVE, COMPLETED |
| UserRole | USER, TEAM_ADMIN, ADMIN |
| TeamRole | MEMBER, PRODUCT_OWNER, SCRUM_MASTER, DEVELOPER, BUSINESS_ANALYST |
| VcsProvider | GITHUB, GITLAB, BITBUCKET |
| AgentResultType | TEXT, CODE_DIFF, DOC_CHANGES, PR_STATUS |
| DocumentScope | COMPANY, TEAM, PERSONAL (GROUP: legacy) |

---

## 11. API-Referenz

### Auth
| Methode | Pfad | Beschreibung |
|---------|------|-------------|
| POST | `/auth/register` | Benutzer registrieren |
| POST | `/auth/login` | Anmelden, JWT erhalten |
| POST | `/auth/logout` | Abmelden, Token blockieren |

### Users
| Methode | Pfad | Beschreibung |
|---------|------|-------------|
| GET | `/users/me` | Eigenes Profil |
| PUT | `/users/me` | Profil aktualisieren |
| GET | `/users/me/teams` | Eigene Teams |
| GET | `/users/me/absences` | Eigene Abwesenheiten |
| POST | `/users/me/absences` | Abwesenheit eintragen |
| DELETE | `/users/me/absences/{id}` | Abwesenheit löschen |

### Teams
| Methode | Pfad |
|---------|------|
| GET | `/teams` |
| POST | `/teams` |
| GET | `/teams/{teamId}` |
| PUT | `/teams/{teamId}` |
| GET | `/teams/{teamId}/members` |
| POST | `/teams/{teamId}/members` |
| PATCH | `/teams/{teamId}/members/{userId}/role` |
| DELETE | `/teams/{teamId}/members/{userId}` |
| GET | `/teams/{teamId}/absences` |

### Sprints
| Methode | Pfad |
|---------|------|
| GET | `/teams/{teamId}/sprints` |
| POST | `/teams/{teamId}/sprints` |
| GET | `/teams/{teamId}/sprints/active` |
| GET | `/teams/{teamId}/sprints/{sprintId}` |
| PUT | `/teams/{teamId}/sprints/{sprintId}` |
| PATCH | `/teams/{teamId}/sprints/{sprintId}/status` |
| POST | `/teams/{teamId}/sprints/{sprintId}/complete` |
| GET | `/teams/{teamId}/sprints/{sprintId}/planning` |
| POST | `/teams/{teamId}/sprints/plan` |
| POST | `/teams/{teamId}/sprints/{sprintId}/tasks/{taskId}` |
| DELETE | `/teams/{teamId}/sprints/{sprintId}/tasks/{taskId}` |
| PATCH | `/teams/{teamId}/sprints/{sprintId}/tasks/reorder` |

### Backlog
| Methode | Pfad |
|---------|------|
| GET | `/teams/{teamId}/backlog` |
| POST | `/teams/{teamId}/backlog/tasks` |

### Tasks
| Methode | Pfad |
|---------|------|
| POST | `/tasks` |
| GET | `/tasks/{taskId}` |
| PUT | `/tasks/{taskId}` |
| DELETE | `/tasks/{taskId}` |
| PATCH | `/tasks/{taskId}/column` |
| PATCH | `/tasks/{taskId}/agent` |
| PATCH | `/tasks/{taskId}/assign` |
| PATCH | `/tasks/{taskId}/unassign` |
| POST | `/tasks/{taskId}/comments` |
| POST | `/tasks/{taskId}/agent-message` |
| POST | `/tasks/{taskId}/agent-stream` |
| GET | `/tasks/{taskId}/agent-results` |
| GET | `/tasks/{taskId}/agent-result/{agentRole}` |
| POST | `/tasks/{taskId}/agent-result/push-code` |
| POST | `/tasks/{taskId}/agent-result/push-docs` |
| POST | `/tasks/{taskId}/devops/create-pr` |
| GET | `/tasks/{taskId}/devops/pr-status` |
| GET | `/tasks/{taskId}/feature-summary` |

### VCS
| Methode | Pfad |
|---------|------|
| GET | `/teams/{teamId}/vcs` |
| POST | `/teams/{teamId}/vcs` |
| PUT | `/teams/{teamId}/vcs/{id}` |
| DELETE | `/teams/{teamId}/vcs/{id}` |
| GET | `/teams/{teamId}/vcs/{id}/test` |
| GET | `/vcs/{connectionId}/branches` |

### MCP
| Methode | Pfad |
|---------|------|
| GET | `/teams/{teamId}/mcp` |
| POST | `/teams/{teamId}/mcp` |
| DELETE | `/teams/{teamId}/mcp/{id}` |
| GET | `/teams/{teamId}/mcp/{id}/test` |

### Dokumente
| Methode | Pfad |
|---------|------|
| GET | `/teams/{teamId}/documents` |
| GET | `/teams/{teamId}/documents/count` |
| GET | `/teams/{teamId}/documents/{id}` |
| POST | `/teams/{teamId}/documents` |
| POST | `/teams/{teamId}/documents/upload` |
| PUT | `/teams/{teamId}/documents/{id}` |
| DELETE | `/teams/{teamId}/documents/{id}` |
| POST | `/teams/{teamId}/documents/{id}/close` |

### Chat
| Methode | Pfad |
|---------|------|
| GET | `/teams/{teamId}/messages` |
| POST | `/teams/{teamId}/messages` |
| GET | `/teams/{teamId}/messages/unread-count` |
| POST | `/teams/{teamId}/messages/mark-read` |
| GET | `/teams/{teamId}/agent-chat` |
| POST | `/teams/{teamId}/agent-chat/stream` |

### Notifications
| Methode | Pfad |
|---------|------|
| GET | `/agent-notifications` |
| GET | `/agent-notifications/unread-count` |
| POST | `/agent-notifications/{id}/mark-read` |
| POST | `/agent-notifications/mark-all-read` |

### Admin
| Methode | Pfad |
|---------|------|
| GET | `/system/setup-status` |
| POST | `/system/setup` |
| GET | `/admin/teams` |
| POST | `/admin/teams` |
| GET | `/admin/users` |
| GET | `/admin/users/{userId}` |
| PUT | `/admin/users/{userId}/llm-settings` |
| GET | `/agents` |
| POST | `/agents` |
| PUT | `/agents/{id}` |
| DELETE | `/agents/{id}` |
| GET | `/invitations/{token}` |
| POST | `/invitations/{token}/accept` |

### RAG & Health
| Methode | Pfad |
|---------|------|
| POST | `/rag/search` |
| POST | `/rag/reindex/{teamId}` |
| GET | `/health/ping` |
| GET | `/health/status` |

---

## 12. Admin-Setup & Onboarding

### Erster Start (WelcomeScreen)

1. App prüft Abhängigkeiten (git, claude CLI)
2. `GET /system/setup-status` → `{ adminExists: false }`
3. **WelcomeScreen — 3-stufiger Wizard:**

**Schritt 1 — Admin-Konto:** Anzeigename + E-Mail + Passwort → `POST /system/setup`
**Schritt 2 — LLM-Einstellungen:** Anthropic API Key + Modell → `PUT /users/me/llm-settings` (überspringbar)
**Schritt 3 — Erstes Team:** Teamname → `POST /teams` (überspringbar)

### PO-Einladung (Admin → Team erstellen)

1. Admin erstellt Team mit PO-E-Mail → `POST /admin/teams`
2. Backend erstellt Team + Einladung (7 Tage gültig)
3. PO erhält E-Mail mit Deep-Link `actor://invite/<token>`
4. PO akzeptiert Einladung → `POST /invitations/<token>/accept`
5. PO wird als `PRODUCT_OWNER` hinzugefügt

### Admin-UI

| Seite | Route | Funktionen |
|-------|-------|-----------|
| Teams | `/admin-teams` | Teams anlegen, einsehen |
| Agenten | `/admin-agents` | Agenten-Definitionen bearbeiten, System-Prompts anpassen, Playbooks |
| Benutzer | `/admin-users` | Benutzerprofile, LLM-Keys setzen |
| Settings | `/settings` | Backend-URL konfigurieren |
| Info | `/info` | App-Info |

---

## 13. REST API Endpoints (Übersicht)

Basis-Pfad: `/api/v1`

Insgesamt gibt es **70+ REST-Endpoints**, verteilt auf folgende Controller:

| Controller | Endpoints | Basis-Pfad |
|-----------|-----------|-----------|
| AuthController | 3 | `/auth/*` |
| UserController | 5 | `/users/*` |
| TeamController | 10+ | `/teams/*` |
| SprintController | 12 | `/sprints/*` |
| BacklogController | 2 | `/backlog/*` |
| TaskController | 15+ | `/tasks/*` |
| AgentController | 4 | `/agents/*` |
| MessageController | 3 | `/messages/*` |
| DocumentController | 7 | `/documents/*` |
| VcsController | 5 | `/vcs/*` |
| McpController | 4 | `/mcp/*` |
| AdminController | 3 | `/admin/*` |
| SystemController | 2 | `/system/*` |
| HealthController | 2 | `/health/*` |
| RAGController | 2 | `/rag/*` |
| AgentChatController | 2 | `/agent-chat/*` |
| NotificationController | 2 | `/agent-notifications/*` |

---

## 14. Entwicklung & Contribution

### Voraussetzungen

- **Docker Desktop** — für PostgreSQL
- **Java 25+** — für das Backend
- **Node.js 20+** und **npm 10+** — für das Frontend
- **Claude API Key** — [console.anthropic.com](https://console.anthropic.com)
- **OpenRouter API Key** — für Embeddings

### Development Setup

```bash
# 1. Umgebungsvariablen
cp .env.example .env
# .env befüllen: JWT_SECRET, ENCRYPTION_KEY, ANTHROPIC_API_KEY, OPENROUTER_API_KEY, DB_PASSWORD

# 2. Datenbank starten
docker compose up -d postgres

# 3. Backend starten (Terminal 1)
cd backend
./mvnw spring-boot:run

# 4. Frontend starten (Terminal 2)
cd frontend
npm install
npm run dev
```

### Backend-Commands

```bash
cd backend
./mvnw spring-boot:run       # Entwicklungsmodus
./mvnw test                  # Tests
./mvnw package -DskipTests   # Produktions-JAR
```

### Frontend-Commands

```bash
cd frontend
npm run dev          # Entwicklungsmodus (Electron + Vite HMR)
npm run build        # Produktions-Build
npm run typecheck    # TypeScript prüfen
```

### Docker-Profile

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

### Entwicklungskonventionen

- **API-Calls nur via Store Actions** — nie direkt in Komponenten
- **Agent-LLM-Calls via Backend** (`POST /agent-message`) — nie `runAgent()` in Production
- **Optimistic Updates** für moveTask, updateTask, assignTask, unassignTask
- **Tailwind only** — keine inline styles (außer dynamische Agent-Farben)
- **Kein dangerouslySetInnerHTML**
- **Neue Features:** Domain-API-File → Store Action → Komponente (Dateien in passendem Domain-Ordner)

### Projekt-Struktur für Entwickler

```
frontend/src/renderer/src/
├── identity/          Login, Personal, Profil, Absenzen
├── team/              Settings, Onboarding
├── work/              Dashboard, Sprint, Backlog, TaskDetail, Kanban
├── collaboration/     Messages, Documentation, Chat
├── integration/       Connectivity, VCS, MCP, VcsTokenWizard
└── shared/            api/client, store, types, components

backend/src/main/java/com/actor/
├── identity/          auth, user
├── team/              team, invitation
├── work/              task, sprint, backlog, agent
├── collaboration/     message, directmessage, document
├── integration/       vcs, mcp
├── llm/               client, rag, prompt
├── config/            security, cors, rate-limit
└── shared/            dto, exception, util
```

---

> Diese Dokumentation wird automatisch aus den `.claude/docs/`-Dateien generiert.  
> Für die aktuellste Version siehe die Einzeldokumente im `.claude/docs/`-Verzeichnis.
