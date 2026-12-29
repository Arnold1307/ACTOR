# Others — ADRs, Conventions, Environment Setup, Known Issues

---

## Architecture Decision Records (ADRs)

### ADR-001: Electron + Spring Boot (not Electron-only or web-only)

**Decision:** Separate Electron frontend from Spring Boot backend over HTTP.

**Alternatives considered:**
- Electron-only with SQLite (simpler, but no team collaboration, no LLM server-side)
- Full web app (no desktop-specific features, no Claude CLI integration)
- Electron with embedded JVM (bundle Spring Boot inside the app)

**Reason:** Spring Boot gives a proper API layer with security, database access, and LLM integration. Teams share a single backend instance. Electron provides the native desktop experience (electron-store, CLI access, custom titlebar).

---

### ADR-002: JWT in electron-store, not localStorage

**Decision:** Store JWT in Electron main process via `electron-store`, not browser `localStorage`.

**Reason:** `localStorage` is accessible from the renderer process which is the main attack surface (renders untrusted content). Compromised renderer = stolen token. `electron-store` lives in main process, accessible only via whitelisted IPC calls.

**Tradeoff:** Slightly more complex auth flow (IPC round-trip on every request setup), but strictly necessary for security.

---

### ADR-003: Zustand over Redux

**Decision:** Use Zustand 5 for state management.

**Reason:** Zustand is simpler, has less boilerplate, and the ACTOR store is a single flat store with async actions — no need for Redux's action/reducer/selector separation. Zustand's `set`/`get` pattern maps cleanly to optimistic update patterns.

---

### ADR-004: Optimistic Updates for Task Operations

**Decision:** Patch Zustand store immediately before API call, revert on error.

**Applies to:** `moveTask`, `updateTask`, `assignTask`, `unassignTask`

**Reason:** Kanban drag-drop feels broken if there's a 500ms delay before the card moves. Optimistic updates make the app feel instant. Failures are rare (network issues) and the revert is clear to the user via error state.

---

### ADR-005: RAG via pgvector (not external vector DB)

**Decision:** Use pgvector extension in the same PostgreSQL instance for embeddings.

**Alternatives considered:** Pinecone, Weaviate, Qdrant (all external services)

**Reason:** Eliminates a third external dependency. pgvector is production-grade for small-to-medium team scale (thousands of documents). Cosine similarity with IVFFlat index is fast enough. Keeps the entire data layer in one place.

---

### ADR-006: No Lombok

**Decision:** Remove Lombok from backend (explicitly called out in commit history: "remove lombook").

**Reason:** Lombok generates bytecode at compile time, conflicts with some IDEs and annotation processors. Java 21 records can replace many Lombok use cases. Explicit getters/setters are more readable in a DDD codebase.

**Consequence:** Write explicit constructors, getters, and builders where needed.

---

### ADR-007: DDD Package Layout (not Layer-by-Layer)

**Decision:** Package by domain (identity, team, work, collaboration, integration) not by layer (controllers, services, repositories).

**Reason:** Domain packaging makes each domain independently navigable. Adding a new feature (e.g., notifications) means creating one new package with all its layers, not modifying 4 separate layer folders. Aligns with the team collaboration nature of the app.

---

### ADR-008: `spawn()` for CLI, never `exec()`

**Decision:** All Claude CLI calls from Electron main process use `spawn()` with an argument array.

**Reason:** `exec()` with string interpolation is vulnerable to command injection if any user input ends up in the command string. `spawn()` with an array passes arguments directly to the OS without shell parsing.

---

### ADR-010: Keine Task-Erstellung im aktiven Sprint

**Decision:** Im aktiven Sprint (KanbanBoard) kann kein neuer Task erstellt werden. Tasks entstehen ausschließlich im Backlog.

**Reason:** Sprint-Scope-Creep verhindern. Neue Anforderungen sollen über den PO in den Backlog aufgenommen und im nächsten Sprint-Planning bewertet werden. Direkte Sprint-Erstellung umgeht diesen Prozess.

**Implementation:** Der „Task hinzufügen"-Button wurde aus `KanbanBoard.tsx` entfernt. `Backlog.tsx` bleibt die einzige Erstellungsfläche. Kein Backend-Guard nötig, da der Endpunkt `POST /teams/{id}/backlog/tasks` ohnehin nur Backlog-Tasks erzeugt.

---

### ADR-011: FINISH-Spalte als reiner Abschluss-Zustand (kein Agent)

**Decision:** Die neue `FINISH`-Spalte hat keinen zugehörigen `AgentRole`-Eintrag und kann keinen LLM-Aufruf auslösen.

**Reason:** FINISH signalisiert „fertig" — weitere KI-Aktionen würden keinen Mehrwert liefern und versehentliche Kosten verursachen. Die Spalte dient ausschließlich als Abschluss-Status für Transparenz im Board.

**Implementation:** `AgentMessageService.buildStreamCtx()` und `processMessage()` werfen eine `IllegalStateException` wenn `column == FINISH`. `DtoMapper.toAgentRole()` wirft eine `IllegalArgumentException` für `FINISH`. Frontend blendet den Agent-Bereich aus und zeigt eine grüne Abschluss-Box.

---

### ADR-013: Sprint Auto-Aktivierung via Scheduler (kein manueller Button)

**Decision:** Sprints aktivieren sich automatisch wenn ihr `startDate` erreicht wird — kein manueller „Aktivieren"-Button.

**Reason:** Verhindert, dass Sprints vergessen werden zu aktivieren. Konsistent mit dem Scrum-Prinzip: der Sprint beginnt automatisch zum geplanten Datum.

**Implementation:** `SprintScheduler` (`@Component`, `@Scheduled(cron = "0 0 * * * *")`) prüft stündlich alle `PLANNED`-Sprints mit `startDate <= today`. Wenn kein aktiver Sprint im Team existiert → Status = `ACTIVE`. `@EnableScheduling` auf `ActorApplication`.

---

### ADR-014: Keine überlappenden Sprints

**Decision:** Bei Sprint-Erstellung wird geprüft ob der Zeitraum mit einem bestehenden PLANNED oder ACTIVE Sprint überlappt.

**Reason:** Überlappende Sprints erzeugen Mehrdeutigkeiten bei Task-Zuordnung und Auto-Aktivierung.

**Implementation:** `SprintService.create()` prüft `findByTeamIdOrderByStartDateDesc()` auf Overlap (non-COMPLETED Sprints). Wirft `IllegalArgumentException("in diesem Zeitraum existiert schon ein Sprint")`. Frontend zeigt Fehlermeldung inline im `CreateSprintModal`.

---

### ADR-015: Auto-Verschiebung offener Tasks bei Sprint-Ablauf

**Decision:** Wenn ein ACTIVE Sprint sein `endDate` überschreitet und Tasks noch nicht in der FINISH-Spalte sind, werden diese automatisch in den nächsten PLANNED Sprint (oder den Backlog) verschoben.

**Reason:** Verhindert „verlorene" Tasks die in abgelaufenen Sprints stecken. Entspricht Scrum Carry-Over.

**Implementation:** `SprintScheduler.expireActiveSprints()` prüft stündlich alle ACTIVE Sprints mit `endDate < today`. Unfertige Tasks → nächster PLANNED Sprint (by `startDate ASC`) oder Backlog. Sprint → `COMPLETED`.

---

### ADR-012: Auto-Watcher beim Task-Erstellen

**Decision:** Der Ersteller einer Task wird immer automatisch als Beobachter eingetragen.

**Reason:** Jemand, der eine Task erstellt, hat ein natürliches Interesse an ihrem Fortschritt — insbesondere wenn er die Task für ein anderes Team (in dem er Mitglied ist) anlegt. Der Auto-Watcher stellt sicher, dass der Ersteller in „Meine Beobachtungen" auf dem Dashboard erscheint, ohne dass er sich selbst manuell eintragen muss.

**Implementation:** `BacklogService.createTask()` erhält `creatorId` über den `BacklogController` (aus `Authentication.getName()`). Nach dem ersten `save()` wird der User geladen und zur `watchers`-Collection hinzugefügt.

---

### ADR-016: Tailwind CSS v4 (Vite-native, CSS-first config)

**Decision:** Migrate from Tailwind CSS v3 (PostCSS plugin + tailwind.config.js) to Tailwind CSS v4 (`@tailwindcss/vite` plugin, CSS `@theme` block).

**Reason:** v4 uses Lightning CSS under the hood, is 3–8× faster, eliminates `tailwind.config.js`, and integrates natively as a Vite plugin — better fit for the electron-vite build chain.

**Changes made (2026-04-29):**
- `tailwindcss` 3.x → 4.x; `@tailwindcss/vite` added; `autoprefixer` and `postcss` plugins removed
- `postcss.config.js` emptied (v4 handles PostCSS via Vite)
- `tailwind.config.js` deleted
- `index.css`: `@tailwind base/components/utilities` → `@import "tailwindcss"` + `@theme { ... }` block with all custom colors
- `electron.vite.config.ts`: `tailwindcss()` added to renderer plugins

**Compatibility:** All existing Tailwind v3 utility classes (`bg-slate-700`, `text-white`, `flex`, etc.) work unchanged in v4. Custom theme tokens (`bg-accent`, `text-bg-base`, etc.) are preserved via `@theme` CSS variables.

---

### ADR-009: `fetch` + ReadableStream for SSE, not `EventSource`

**Decision:** Agent streaming in `TicketDetail.tsx` uses `fetch` with a `ReadableStream` reader, not the browser's native `EventSource` API.

**Reason:** `EventSource` only supports GET requests and cannot set custom headers (e.g. `Authorization: Bearer …`). The agent stream endpoint requires POST (body with `userMessage` + `documentIds`) and JWT auth. `fetch` supports both.

**Tradeoff:** Manual SSE line parsing (`data:` prefix, buffer split on `\n`) vs. the automatic event dispatching of `EventSource`. The parsing is simple enough (~20 lines) and avoids a separate token-based handshake.

**Backend:** Spring `SseEmitter` with 120 s timeout. Context is loaded in a short `TransactionTemplate` transaction; the LLM streaming runs outside any transaction to avoid holding DB connections for the full LLM call duration.

---

## Environment Setup

### Prerequisites

| Tool           | Version  | Install                                  |
|----------------|----------|------------------------------------------|
| Node.js        | 20+      | via nvm or nodejs.org                    |
| Java           | 21       | via SDKMAN or adoptium.net               |
| Maven          | 3.9+     | via SDKMAN or maven.apache.org           |
| Docker Desktop | latest   | docker.com/products/docker-desktop       |
| Git            | 2.x      | git-scm.com                              |
| Claude CLI     | latest   | `npm install -g @anthropic-ai/claude-code` |

### First-Time Setup

```bash
# 1. Clone and install frontend deps
cd frontend
npm install

# 2. Copy env file and fill in keys
cp .env.example .env
# Edit .env: ANTHROPIC_API_KEY, OPENAI_API_KEY, DB_PASSWORD, JWT_SECRET, ENCRYPTION_KEY

# 3. Start database
docker-compose up -d postgres

# 4. Start backend (once implemented)
cd backend
mvn spring-boot:run

# 5. Start frontend
cd frontend
npm run dev
```

### Environment Variables

#### Backend (`backend/src/main/resources/application.yml` or OS env)

| Variable           | Required | Description                              |
|--------------------|----------|------------------------------------------|
| `JWT_SECRET`       | Yes      | 256+ bit string for JWT signing          |
| `ENCRYPTION_KEY`   | Yes      | AES-256 key for token encryption         |
| `ANTHROPIC_API_KEY`| Yes      | Claude API key from console.anthropic.com|
| `OPENAI_API_KEY`   | Yes      | OpenRouter API key (for embeddings)      |
| `OPENAI_BASE_URL`  | No       | Default: `https://openrouter.ai/api`     |
| `DB_URL`           | No       | Default: `jdbc:postgresql://localhost:5432/actor` |
| `DB_USER`          | No       | Default: `actor`                         |
| `DB_PASSWORD`      | Yes      | PostgreSQL password                      |

#### Frontend (via Electron `electron-store`, configured in Settings page)

| Setting      | Default               | Description                     |
|--------------|-----------------------|---------------------------------|
| `backendUrl` | `http://localhost:8080` | Spring Boot backend URL       |
| `authToken`  | null                  | JWT (set on login, cleared on logout) |

---

## Code Conventions

### Backend

- **Package naming:** `com.actor.{domain}.{subdomain}` (e.g., `com.actor.work.task`)
- **Controller naming:** `{Entity}Controller` — only HTTP wiring, no business logic
- **Service naming:** `{Entity}Service` — all business logic, `@Transactional` where needed
- **DTO naming:** `{Entity}Dto` for responses, `{Action}{Entity}Request` for requests
- **No direct entity serialization:** Always `DtoMapper.toDto(entity)`
- **Auth guard:** `@PreAuthorize("@teamSecurity.isMember(#teamId)")` on all team-scoped endpoints
- **Validation:** `@Valid` on all `@RequestBody` params; `@NotBlank`, `@Size`, `@Email` on request fields
- **Logging:** `private static final Logger log = LoggerFactory.getLogger(ClassName.class);`
- **Never return tokens:** VCS `accessToken`, MCP `personalToken`, Agent `systemPrompt` are never in DTOs

### Frontend

- **API calls only via store:** No `axios` calls directly in components
- **New domain feature:** Create `domain/feature.ts` (API) → `useAppStore` action → `domain/Feature.tsx` component
- **Styling:** Tailwind only — no inline styles except dynamic agent colors
- **No `dangerouslySetInnerHTML`:** Never
- **Error display:** `store.error` for global errors, local `useState` for form errors
- **TypeScript:** All types in `shared/types/index.ts`, strictly aligned with backend DTOs

---

## Known Issues

| ID    | Severity | Description                                                                           | Status   | Fixed in  |
|-------|----------|---------------------------------------------------------------------------------------|----------|-----------|
| KI-1  | Medium   | Frontend sends requests before backend is ready — no retry logic                      | Closed   | Sprint 1  |
| KI-2  | Low      | `DocDetail.tsx` renders Markdown as plain text (no `react-markdown`)                  | Closed   | Sprint 1  |
| KI-3  | Low      | Notes feature uses `localStorage` instead of `electron-store`                         | Closed   | Sprint 1  |
| KI-4  | Medium   | No CORS restriction — backend should limit to Electron `app://.` origin only          | Closed   | Sprint 1  |
| KI-6  | Low      | Sprint creation date fields have no min/max client-side validation                    | Open     | —         |
| KI-7  | Medium   | `runAgent()` IPC has no timeout handling in renderer process                          | Closed   | Sprint 1  |
| KI-8  | Low      | `DocFileTree` shows upload/create buttons for TEAM scope to all members — backend enforces permissions, but no frontend guard (GROUP scope removed from UI) | Closed | Sprint 1  |
| KI-12 | Low      | Sprint-Retrospektive (UC-11) zählt aktuell nur Tasks mit finalem Column = DEVOPS als „Fertig" — sollte auch FINISH berücksichtigen | Closed | Sprint 1  |
| KI-13 | Low      | `BacklogController.createTask()` parst `creatorId` via `UUID.fromString(authentication.getName())` — funktioniert nur wenn Principal = UUID string (JwtAuthenticationFilter muss User-ID als Name setzen) | Closed | Sprint 1  |

## Fixed Issues

| ID    | Fixed in | Description                                                                                          |
|-------|----------|------------------------------------------------------------------------------------------------------|
| KI-5  | Sprint 1 | Backend not implemented — now fully implemented (all controllers, services, repositories)            |
| KI-9  | 2026-04-28 | Markdown upload silent failure: `extractContent` short-circuited on null content-type, skipping the `.md` filename fallback → content saved as null. Fixed by separating `isText` and `isMd` checks. |
| KI-10 | 2026-04-28 | No error feedback on document upload/creation: `handleUpload` and `handleSaveText` lacked `catch` blocks in `DocLib.tsx` and `Documentation.tsx` — errors were silently swallowed. Fixed with inline error display. |
| KI-11 | 2026-04-28 | SMTP health check failure on startup: `MailHealthIndicator` connected to SMTP even when no password was set. Fixed with `management.health.mail.enabled: false` in `application.yml`. |
| KI-14 | 2026-04-29 | `TaskDetail.tsx` nutzte synchronen `sendAgentMessage`-Aufruf statt SSE-Streaming. Umgestellt auf `streamAgentMessage` + `appendTaskComment` — konsistent mit TicketDetail. |
| KI-15 | 2026-04-29 | `TaskDetail.tsx` fehlten: Velocity-Picker, „Mir zuweisen"-Button, @-Mention für Dokumente, spaltenspezifischer Agent-Header, FINISH-Guard. Alle ergänzt. |
| KI-16 | 2026-04-29 | Coder-Aktion in `TaskDetail.tsx` war immer sichtbar statt nur in der CODER-Spalte. Korrigiert mit `{task.column === 'CODER' && ...}`. |
| KI-17 | 2026-04-29 | Sprint-Aktivierung war manuell → jetzt automatisch via `SprintScheduler` (stündlicher Cron). Kein „Aktivieren"-Button mehr nötig. |
| KI-18 | 2026-04-29 | Keine Overlap-Prüfung bei Sprint-Erstellung → `SprintService.create()` wirft jetzt `IllegalArgumentException` bei Zeitraum-Konflikt; Frontend zeigt Fehler inline. |
| KI-19 | 2026-04-29 | Tasks konnten in COMPLETED Sprints gezogen werden → Backend-Guard + Frontend-Guard (disabled droppable, drag handler check). |
| KI-20 | 2026-04-29 | Abgelaufene ACTIVE Sprints blieben aktiv → `SprintScheduler.expireActiveSprints()` verschiebt unfertige Tasks und setzt Sprint auf COMPLETED. |
| KI-21 | 2026-04-29 | Spring Boot 3.5.0 entfernte OkHttp aus dem Dependency Management → explizite Version `4.12.0` für `okhttp`, `okhttp-sse`, `mockwebserver` in pom.xml ergänzt. |
| KI-22 | 2026-04-29 | Tailwind v4 Migration: `tailwind.config.js` (v3 JS config) durch CSS-`@theme`-Block in `index.css` ersetzt; `@tailwindcss/vite` Plugin in `electron.vite.config.ts` ergänzt. |
| KI-23 | 2026-04-29 | Tasks aus Backlog konnten nicht in zukünftige Sprints gezogen werden: Drop-Zones waren auf den sichtbaren Kalenderausschnitt begrenzt. Gefixt: `droppableSprints` enthält jetzt alle PLANNED/ACTIVE Sprints unabhängig vom Kalender-Zeitraum. |
| KI-24 | 2026-04-29 | Neue Abwesenheiten auf `PersonalDetails.tsx` erschienen nicht im Team-Abwesenheitskalender auf `Personal.tsx`: `createAbsence` im Store aktualisierte nur `myAbsences`, nicht `teamAbsences`. Gefixt durch doppeltes Update im selben `set()`-Aufruf. `deleteAbsence` hatte dasselbe Problem — gleichzeitig gefixt. |
| KI-25 | 2026-04-29 | `SprintScheduler` schloss Sprints einen Tag zu spät: `endDateBefore` statt `endDateLessThanEqual`. Repository-Methode korrigiert, cron von stündlich auf täglich 00:00 geändert. |
| KI-26 | 2026-04-29 | Dokumente im PERSONAL-Scope waren für alle editierbar (zu breiter Check `scope === 'PERSONAL'`). TEAM-Scope-Docs nur für Admins bearbeitbar — PRODUCT_OWNER hatte kein Schreibrecht. Beides gefixt in `Documentation.tsx`, `DocDetail.tsx` und `DocumentService.requireEditPermission`. |
| KI-27 | 2026-04-29 | Task-Reihenfolge in `SprintDetail.tsx` wurde nach Drag-and-Drop nicht persistiert. Gefixt: `position`-Spalte in `tasks` (V6-Migration), `PATCH .../tasks/reorder`-Endpoint, `reorderSprintTasks`-Store-Action mit optimistischem Update. |

---

## Glossary

| Term          | Meaning                                                                          |
|---------------|----------------------------------------------------------------------------------|
| Agent         | An AI role bound to a Kanban column; processes tasks with a specific system prompt|
| AgentRole     | Enum für Agent-Rollen: REQUIREMENT_ENGINEER, ANALYST, ARCHITECT, CODER, TESTER, AI_KNOWLEDGE_BASE, DEVOPS, FINISH (FINISH ohne Agent) |
| Coder Agent   | Special agent that generates code AND pushes it to VCS as a branch/PR           |
| RAG           | Retrieval-Augmented Generation — injecting similar documents into LLM prompts   |
| Backlog       | Task container for work not yet assigned to a sprint (1:1 with Team)             |
| IPC           | Inter-Process Communication — how Electron renderer talks to main process        |
| contextBridge | Electron API that exposes whitelisted functions to the renderer                  |
| electron-store| Encrypted persistent key-value store in Electron main process                   |
| pgvector      | PostgreSQL extension for storing and querying vector embeddings                  |
| FINISH        | Letzter TaskColumn-Wert — signalisiert Abschluss; kein Agent, wird im Dashboard ausgeblendet |
| Watcher       | User der eine Task beobachtet — wird bei Erstellung auto-eingetragen; sichtbar in „Meine Beobachtungen" |
| MCP           | Model Context Protocol — personal API token connections for agent tool use       |
| VCS           | Version Control System — GitHub, GitLab, Bitbucket                              |
| Optimistic UI | Update the UI immediately, revert if the server call fails                       |
| DDD           | Domain-Driven Design — package-by-domain instead of package-by-layer            |
| DTO           | Data Transfer Object — the shape of data returned by the API (not the entity)   |

---

## Useful Commands

## Agent documentation sync

`.claude/docs/` is the canonical documentation source because the backend loads it as its knowledge base. `.agents/docs/` is a read-only mirror used by agent instructions and tooling. After editing documentation, run `powershell -ExecutionPolicy Bypass -File scripts/sync-agent-docs.ps1` from the repository root. The script copies Markdown files from the canonical directory into the mirror.

```bash
# Frontend
npm run dev              # Start Electron in dev mode
npm run build            # Build Electron app
npm run typecheck        # Run TypeScript checks

# Backend (once implemented)
mvn spring-boot:run      # Start backend
mvn test                 # Run all tests
mvn verify               # Build + test + integration tests

# Docker
docker-compose up -d postgres   # Start only DB
docker-compose up -d            # Start DB + backend
docker-compose logs -f backend  # Follow backend logs
docker-compose down -v          # Stop + remove volumes (clean slate)

# Database
psql -h localhost -U actor -d actor   # Connect to DB directly
```
