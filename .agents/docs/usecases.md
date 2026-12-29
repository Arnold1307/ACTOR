# Use Cases & Workflows

## Primary Actors

| Actor            | Description                                                          |
|------------------|----------------------------------------------------------------------|
| Team Member      | Developer in a team — creates/edits tasks, runs agents               |
| Team Admin       | Manages team membership, VCS connections, assigns team roles         |
| Admin            | Manages agent definitions, system-wide settings                      |
| Scrum Master     | TeamRole=SCRUM_MASTER — überwacht Sprint-Fortschritt; Sprint-Lifecycle läuft automatisch |
| Product Owner    | TeamRole=PRODUCT_OWNER — manages backlog priorities                  |
| Developer        | TeamRole=DEVELOPER — implements tasks, focuses on Coder column       |
| Business Analyst | TeamRole=BUSINESS_ANALYST — handles requirements and analysis        |

---

## UC-1: User Registration & Login

**Actor:** Unauthenticated User
**Goal:** Create account and authenticate

1. User enters email + password + username on Login page
2. Frontend calls `POST /auth/register`
3. Backend: validate email uniqueness, BCrypt hash password (strength 12), create User entity
4. Return JWT with `userId`, `email`, `role`, `teamIds`
5. Frontend stores token in electron-store via IPC
6. If user has teams → auto-select first team → load team data

**Error paths:**
- Email taken → 409 Conflict
- Weak password → 400 Validation Error
- Teams load fails after login → clear token, show error

---

## UC-2: Sprint Task Management

**Actor:** Team Member
**Goal:** Tasks im aktiven Sprint verwalten — verschieben, zuweisen, abschließen

### Task erstellen
Tasks dürfen **nur im Backlog** erstellt werden — nicht direkt im aktiven Sprint.
Der Ersteller wird automatisch als **Beobachter** der Task hinzugefügt.

1. User navigiert zum Backlog
2. Erstellt Task via `POST /teams/{id}/backlog/tasks`
3. Backend: `creatorId` aus JWT → User wird als Watcher eingetragen
4. Task erscheint im Backlog; SM plant sie in den Sprint via Sprint Planning

**Constraint:** Der "Task hinzufügen"-Button existiert auf dem Kanban-Board nicht — nur im Backlog.

### Task verschieben (Drag & Drop)
1. User zieht Ticket von einer Spalte in eine andere
2. **Optimistic Update:** Store patcht `column` sofort
3. `PATCH /tasks/{id}/column` → Backend; wenn Column ein Agent-Mapping hat → `selectedAgent` auto-gesetzt
4. Fehler → revert, show error

### Task in FINISH verschieben
1. User zieht Task in die **FINISH**-Spalte (ganz rechts)
2. Task verschwindet aus Dashboard „Meine Tasks" und „Meine Beobachtungen"
3. Task bleibt im Sprint-Board sichtbar (Transparenz)
4. Keine weiteren KI-Aktionen möglich

### Task in COMPLETED Sprint verschieben (blockiert)
- Frontend: `SprintDropZone` mit `opacity-60` und `useDroppable({ disabled: true })` — kein Drop möglich
- `handleDragEnd`: prüft `targetSprint?.status === 'COMPLETED'` → Return ohne API-Call
- Backend: `SprintService.moveTaskToSprint()` wirft 400 falls Sprint `COMPLETED` ist
- Beide Guards zusammen verhindern zuverlässig jeden Write auf abgeschlossene Sprints

### Task zuweisen
1. User wählt Teammitglied aus dem Assignee-Dropdown (TicketDetail / TaskDetail)
2. **Optimistic Update:** Store patcht `assigneeId` + `assigneeUsername`
3. `PATCH /tasks/{id}/assign` mit `{ userId }`
4. Fehler → revert, show error

---

## UC-3: Agent auf Task ausführen (Streaming)

**Actor:** Team Member
**Goal:** KI-Analyse oder -Generierung für eine Task erhalten

**Gilt für:** TicketDetail (Popup) und TaskDetail (Vollseite) — beide nutzen SSE-Streaming.

1. User öffnet Task-Detail, optionale Nachricht eintippen (leer = automatisch)
2. Optional: `@DokumentTitel` eintippen → Dokument-Dropdown erscheint → Dokument auswählen (wird als `documentIds[]` mitgeschickt)
3. User klickt „Agent ausführen"
4. Frontend: `POST /tasks/{id}/agent-stream { userMessage?, documentIds? }`
5. **Streaming-Bubble** erscheint in der Kommentarliste — Token-für-Token aktualisiert
6. Backend (Details: `agent-flows.md`):
   - **FINISH-Guard:** Column = FINISH → SSE `error`-Event, kein LLM-Aufruf
   - Load Task + selectedAgent (auto aus Column, falls nicht gesetzt)
   - RAG-Kontext ermitteln + verknüpfte Dokumente einbetten
   - LLM-Streaming (SSE-Tokens)
   - Comment speichern → RAG indexieren
7. Frontend: `done`-Event → `appendTaskComment()` → Bubble verschwindet, echter Kommentar erscheint

**Column-spezifischer Agent:**
Beide Task-Views zeigen den Agent-Header in der Farbe und mit dem Label der aktuellen Spalte:
- ANALYST-Spalte → blauer Header „Analyst & Research Agent"
- CODER-Spalte → grüner Header „Coder & Security Agent"
- FINISH-Spalte → grüne Abschluss-Box, kein Agent-Input

**Schlüsselregel:** Agent-Calls immer über Backend, nie direkt via `window.electron.runAgent()` (nur Dev-Fallback).

---

## UC-4: Coder Agent — Generate Code & Push Branch

**Actor:** Team Member (only visible when task is in CODER column)
**Goal:** Auto-generate code from task description, push to VCS as PR

1. User selects VCS connection, clicks "Branch erstellen & Code pushen"
2. Frontend: `POST /tasks/{id}/coder-action { vcsConnectionId?, branchName? }`
3. Backend flow (see `agent-flows.md`):
   - Load task + CODER agent + VCS connection
   - Build prompt with code-generation instructions
   - Call Claude API → parse code blocks from response
   - Create branch via VCS API, push files, optionally create PR
   - Save result as TaskComment
4. Frontend shows branch name + PR link

**Prerequisites:** Team must have at least one VCS connection configured.

---

## UC-5: Manage VCS Connections

**Actor:** Team Admin
**Goal:** Connect team's GitHub/GitLab/Bitbucket repositories

1. Admin navigates to Connectivity page
2. Clicks "Add VCS Connection"
3. Fills: provider, name, repo URL, access token, default branch
4. `POST /teams/{id}/vcs` → backend encrypts token with AES-256, stores in DB
5. Connection appears in list (token never returned in response)
6. Admin can test connection: `GET /teams/{id}/vcs/{connId}/test`
   - Backend decrypts token, makes API call to VCS provider
   - Returns `{ ok: boolean, message?: string }`

---

## UC-6: Manage MCP Connections

**Actor:** Team Member
**Goal:** Add personal API tokens (GitHub, GitLab, Jira, Custom) for agent integrations

1. User navigates to Connectivity page, MCP section
2. Clicks "Add MCP Connection"
3. Fills: provider, name, optional serverUrl (CUSTOM only), personal token
4. `POST /teams/{id}/mcp` → backend encrypts token, stores in DB
5. Connection appears with test badge (`lastTestOk`, `lastTestedAt`)
6. Test logic by provider:
   - GITHUB: `GET https://api.github.com/user` with `Authorization: token {decrypted}`
   - GITLAB: `GET https://gitlab.com/api/v4/user` with `PRIVATE-TOKEN: {decrypted}`
   - JIRA/CUSTOM: HTTP ping to `serverUrl`

---

## UC-7: Backlog Management

**Actor:** Team Member
**Goal:** Tasks verwalten, die noch keinem Sprint zugeordnet sind

1. User navigiert zur Backlog-Seite
2. Erstellt Task via `POST /teams/{id}/backlog/tasks`
   - **Auto-Watcher:** Backend trägt den Ersteller automatisch als Beobachter ein — auch wenn er die Task für ein anderes Team anlegt
3. Backend löst Backlog automatisch aus teamId auf
4. Tasks werden mit Prioritäts-Filter angezeigt
5. Tasks werden per Drag & Drop in einen Sprint gezogen

**Sprint-Drop-Zones:**
- Alle Sprints mit Status `PLANNED` oder `ACTIVE` erscheinen als Drop-Zones — unabhängig vom aktuell angezeigten Kalender-Zeitraum
- `COMPLETED`-Sprints sind deaktiviert (`useDroppable({ disabled: true })`, `opacity-60`, Frontend- und Backend-Guard)
- Die Kalenderansicht (Woche / Monat / Jahr) dient nur der Timeline-Visualisierung und beeinflusst die Drop-Zones nicht

---

## UC-8: App Startup & Dependency Check

**Actor:** System (automatic)
**Goal:** Verify required tools before app loads

1. Electron main process runs `git --version` and `claude --version`
2. If both pass → load app normally
3. If any fail → show SetupScreen with install instructions
4. User can configure backend URL on Settings page (stored in electron-store)

---

## Workflow: Task Lifecycle Through Agent Pipeline

The core value proposition — Tasks durchlaufen 7 Agent-Spalten und enden in FINISH:

```
REQUIREMENT_ENGINEER → ANALYST → ARCHITECT → CODER → TESTER → AI_KNOWLEDGE_BASE → DEVOPS → FINISH
```

Jede Spalte entspricht einem Agent-Role. Wenn eine Task in eine Spalte gezogen wird:
1. Task's `column` aktualisiert
2. `selectedAgent` wird automatisch auf den Agent der neuen Spalte gesetzt
3. Beide Task-Ansichten (Popup + Vollseite) zeigen den Agent-Header farblich kodiert für die Spalte
4. User kann den Agent ausführen → LLM generiert Analyse/Output (SSE-Streaming)
5. Agent-Antwort wird als Kommentar gespeichert
6. User entscheidet, ob Task vorwärts bewegt wird oder iteriert wird

**FINISH-Spalte (Abschluss):**
- Keine KI-Aktionen mehr (Guard im Backend + Abschluss-Box im Frontend)
- Task verschwindet aus Dashboard „Meine Tasks" und „Meine Beobachtungen"
- Task bleibt im Kanban-Board sichtbar (für Transparenz und Sprint-Metriken)

**Das Kanban-Board IST die Agent-Pipeline.** Spalte = Agent = Verarbeitungsschritt.

---

## UC-9: DocLib — Knowledge Base

**Actor:** All Team Members
**Goal:** Upload, organize, and consume documentation across four scopes; enriches agent context via RAG

### Scope Model

| Scope    | Sichtbar für       | Erstellen / Bearbeiten / Löschen          |
|----------|--------------------|-------------------------------------------|
| COMPANY  | Alle Mitglieder    | Nur TEAM_ADMIN / ADMIN                    |
| TEAM     | Alle Mitglieder    | TEAM_ADMIN / ADMIN / **PRODUCT_OWNER**    |
| GROUP    | Alle Mitglieder    | Alle Mitglieder; `groupName` als Tag      |
| PERSONAL | Nur der Ersteller  | Nur der Ersteller (Eigentümer)            |

### Browse & View Documents

1. User opens Dashboard → clicks "Doku" card (shows total document count)
2. Navigates to `/documentation` → `DocLib.tsx` renders
3. Frontend calls `GET /teams/{teamId}/documents` — returns all docs visible to the user (PERSONAL filtered server-side)
4. User selects a scope tab (Unternehmen / Team / Gruppe / Persönlich) — client-side filter
5. User can further filter by typing in search bar (client-side, no API call)
6. User clicks a document card → navigates to `/documentation/{documentId}`
7. `DocDetail.tsx` calls `GET /teams/{teamId}/documents/{documentId}` → full content loaded
8. For TEXT: content rendered as Markdown; for FILE: download link / PDF preview

### Create Text Document

1. User selects scope tab, clicks "Text schreiben" (visible if permitted for scope)
2. Fills title + Markdown content; GROUP scope shows optional `groupName` input
3. `POST /teams/{teamId}/documents` with `{ title, content, scope, groupName }` → backend validates scope permission
4. Backend triggers RAG indexing → `embedding_documents` with `sourceType=DOCUMENT`
5. Document appears in the active scope tab immediately

### Upload File

1. User selects scope tab, clicks "Datei hochladen" (visible if permitted)
2. Enters title + optional groupName (GROUP scope) + picks file (PDF/TXT/MD/DOC/DOCX ≤ 20 MB)
3. `POST /teams/{teamId}/documents/upload` (multipart) with `scope` and `groupName` form fields
4. Backend stores file to `/uploads/`, indexes extracted text in RAG
5. File appears in list with download link

### Edit Text Document

1. User opens a TEXT document they have permission to edit
2. In `Documentation.tsx` (Obsidian-style): editor is immediately active inline (auto-save on keystroke)
3. In `DocDetail.tsx` (full-page): clicks "Bearbeiten" → inline edit mode: title + Markdown textarea
4. `PUT /teams/{teamId}/documents/{documentId}` → backend re-indexes embedding

**Edit-Berechtigung:** Admin/TEAM_ADMIN immer; PRODUCT_OWNER für TEAM-Scope; Eigentümer für PERSONAL; offene Retrospektiven für alle Mitglieder.

### Delete Document

1. User clicks "Löschen" (Trash-Icon in DocEditor oder DocDetail)
2. Confirm dialog → `DELETE /teams/{teamId}/documents/{documentId}`
3. Frontend navigates back / removes doc from local list
4. Retro-Dokumente sind nicht löschbar (kein Löschen-Button für `retro=true`)

**Lösch-Berechtigung:** Identisch mit Edit-Berechtigung, außer Retro-Dokumente (nie löschbar).

### RAG Benefit

All non-PERSONAL documents are indexed and retrieved by agents when processing tasks:
- A task about "authentication" → agent gets context from an "Auth Architecture" document
- A task about "CI/CD" → agent gets context from a "Pipeline Setup Guide" document
- PERSONAL documents are private — not used in RAG (indexed but not retrieved for other users)

### UC-17: Sprint-Retrospektive (automatisch)

Wenn der `SprintScheduler` einen Sprint auf `COMPLETED` setzt, wird automatisch ein Retro-Dokument im TEAM-Scope erstellt:

- **Titel:** `"Sprint Retrospektive: {SprintName}"`
- **Inhalt (Markdown):** Zeitraum, Ziel, Abgeschlossen-Datum, Kennzahlen-Tabelle (Tasks gesamt/abgeschlossen/in Bearbeitung/nicht begonnen, Story Points gesamt/abgeschlossen), Freie Abschnitte (Was lief gut?, Was lief schlecht?, Was können wir verbessern?), Start·Stop·Continue-Tabelle, Action-Points-Tabelle (3 Zeilen), Team-Stimmungs-Tabelle (eine Zeile pro Mitglied), Tasks nach finalem Bereich, Team-Tabelle
- **Flags:** `retro=true`, `retroClosed=false` — kein `createdBy` (System-Dokument)
- **Backend:** `SprintDocumentService.generateRetroDocument(sprint)` → `DocumentService.createRetroText(teamId, title, content)`

**Retro-Berechtigungen:**

| Zustand         | Wer darf bearbeiten | Wer darf schließen |
|-----------------|---------------------|--------------------|
| `retroClosed=false` | Alle Team-Mitglieder | PRODUCT_OWNER oder TEAM_ADMIN/ADMIN |
| `retroClosed=true`  | Niemand (read-only) | — |

**PO schließt Retro:**
1. PO/TEAM_ADMIN öffnet das Retro-Dokument in `DocDetail.tsx`
2. Klickt "Retro schließen" (amber, Lock-Icon)
3. Bestätigungsdialog → `POST /teams/{teamId}/documents/{documentId}/close`
4. Backend setzt `retroClosed=true`; Frontend aktualisiert Store + UI
5. Dokument zeigt "Geschlossen"-Badge + Readonly-Hinweis; Bearbeiten-Button verschwindet

**UI-Badges (DocDetail.tsx):** `Retrospektive` (amber, RotateCcw-Icon) + optional `Geschlossen` (slate, Lock-Icon) in der Metadaten-Zeile.

---

## UC-10: Team Role Assignment

**Actor:** Team Admin
**Goal:** Assign Scrum roles (PO, SM, Developer, BA) to team members

1. Team Admin opens Personal page → sees team member list with current `teamRole` badges
2. Admin clicks role dropdown next to a member
3. Selects new TeamRole: `PRODUCT_OWNER`, `SCRUM_MASTER`, `DEVELOPER`, `BUSINESS_ANALYST`, or `MEMBER`
4. `PATCH /teams/{teamId}/members/{userId}/role` with `{ teamRole }` → backend updates `user_team_membership.team_role`
5. Badge updates immediately in UI

**Role effects:**
- SCRUM_MASTER bekommt keine zusätzlichen UI-Buttons mehr — Sprint-Lifecycle läuft vollautomatisch
- PRODUCT_OWNER kann TEAM-Scope-Dokumente erstellen, bearbeiten und löschen; kann Sprint-Retrospektiven schließen
- DEVELOPER / BUSINESS_ANALYST get role badge in UI (functional differentiation in future features)
- MEMBER is the safe default — no additional permissions

**Constraints:**
- Only one user needs to be SM per team (not DB-enforced, by convention)
- TEAM_ADMIN always has all SM/PO permissions regardless of `teamRole`

---

## UC-11: Sprint-Lifecycle (vollautomatisch)

**Actor:** System (`SprintScheduler`, täglich um 00:00)
**Goal:** Sprints automatisch abschließen und Tasks in den nächsten Sprint überführen

Der gesamte Sprint-Lifecycle läuft ohne manuellen Eingriff. Es gibt **keinen „Sprint abschließen"-Button** mehr.

### Sprint-Abschluss (täglich 00:00)

1. `SprintScheduler` prüft täglich um 00:00 Uhr alle ACTIVE Sprints
2. Alle Sprints mit `endDate <= heute` werden abgeschlossen:
   - Tasks mit `column != FINISH` (unfertige Arbeit) werden automatisch verschoben:
     - → nächster PLANNED Sprint des Teams (nach `startDate ASC`)
     - → Team-Backlog, falls kein nächster Sprint vorhanden
   - Sprint-Status wird auf `COMPLETED` gesetzt

### Sprint-Aktivierung (täglich 00:00)

1. `SprintScheduler` prüft alle PLANNED Sprints mit `startDate <= heute`
2. Falls das Team noch keinen ACTIVE Sprint hat → Sprint wird auf `ACTIVE` gesetzt
3. **Einschränkung:** Nur ein ACTIVE Sprint pro Team gleichzeitig

### Neuen Sprint anlegen

Neue Sprints werden im **Backlog** erstellt (Kalenderansicht + "Sprint erstellen"-Button).
Tasks werden per Drag & Drop aus dem Backlog in den neuen Sprint gezogen.
Sobald `startDate` erreicht ist, aktiviert der Scheduler den Sprint automatisch.

**Implementierung:** `com.actor.work.sprint.SprintScheduler` — `@Scheduled(cron = "0 0 0 * * *")`

---

## UC-13: Task beobachten (Watcher)

**Actor:** Team Member
**Goal:** Über Änderungen an Tasks anderer Teams / anderer Bearbeiter informiert bleiben

### Auto-Watcher beim Erstellen
Wenn ein User eine Task erstellt, wird er **automatisch** als Beobachter eingetragen:
- Backend: `BacklogService.createTask()` fügt `creatorId` zur `task.watchers`-Menge hinzu
- Betrifft alle Teams, in denen der User Mitglied ist

### Manueller Watcher hinzufügen
1. User öffnet Task-Detail (Popup oder Vollseite)
2. Im Bereich „Beobachter" → „+ Hinzufügen" klicken
3. Mitglied aus Dropdown wählen → `POST /tasks/{id}/watchers { userId }`
4. Watcher-Badge erscheint sofort

### Watcher entfernen
1. User klickt × neben eigenem oder anderem Watcher-Badge
2. `DELETE /tasks/{id}/watchers/{userId}`

### Dashboard-Filterung
- **Meine Beobachtungen** auf dem Dashboard zeigt nur Tasks mit `column !== 'FINISH'`
- Abgeschlossene Tasks (FINISH) werden automatisch ausgeblendet — reduziert Rauschen

---

## UC-14: Task-Detail — Konsistenz zwischen Popup und Vollseite

**Actor:** Team Member
**Goal:** Identische Informationen und Aktionen in allen Task-Ansichten

Beide Ansichten (**TicketDetail** Popup + **TaskDetail** Vollseite) zeigen:

| Feld | Editierbar |
|------|-----------|
| Titel | ✅ |
| Priorität | ✅ |
| Spalte / Status | ✅ |
| Story Points (Velocity) | ✅ (Picker 1/2/4/8) |
| Bearbeiter (Assignee) | ✅ + „Mir zuweisen"-Button |
| Beobachter | ✅ hinzufügen / entfernen |
| Beschreibung | ✅ |
| Referenz-Dokument | Link (read) |
| Agent (spaltenspezifisch) | Ausführen + @-Mention |
| Streaming-Bubble | Live-Vorschau während LLM läuft |
| Kommentare | ✅ schreiben |
| Coder-Aktion | Nur wenn column=CODER |
| FINISH-Status | Abschluss-Box, kein Agent |

**Unterschied:** TicketDetail ist ein Overlay-Modal (max-w-2xl, 88 vh); TaskDetail ist eine eigene Route (`/tasks/:id`) mit vollem Layout — inhaltlich sind sie identisch.

---

## UC-15: Sprint-Lifecycle-Automatisierung (SprintScheduler)

**Actor:** System (automatisch, täglich um 00:00 Uhr)
**Goal:** Sprints automatisch aktivieren und abschließen, Tasks weitertragen — kein manueller Eingriff

### Sprint-Aktivierung (`cron = "0 0 0 * * *"`)

1. `SprintScheduler.activatePlannedSprints(today)` sucht alle PLANNED Sprints mit `startDate <= today`
2. Für jeden Kandidaten: prüft, ob das Team bereits einen ACTIVE Sprint hat
3. Falls kein ACTIVE Sprint vorhanden → setzt Status auf `ACTIVE`
4. **Einschränkung:** Nur ein ACTIVE Sprint pro Team (DB-Guard + Service-Guard)

### Sprint-Abschluss (täglich 00:00)

1. `SprintScheduler.expireActiveSprints(today)` sucht alle ACTIVE Sprints mit `endDate <= today`
   - Der Sprint wird **am Enddatum selbst** abgeschlossen (nicht erst am Folgetag)
2. Für jeden abgelaufenen Sprint:
   - Sammelt alle Tasks mit `column != FINISH` (unfertige Arbeit)
   - Sucht nächsten PLANNED Sprint des Teams (nach `startDate ASC`)
   - Falls vorhanden: verschiebt unfertige Tasks in den nächsten Sprint
   - Falls nicht vorhanden: verschiebt unfertige Tasks in den Team-Backlog
3. Setzt Sprint-Status auf `COMPLETED`
4. Generiert automatisch ein Retro-Dokument im TEAM-Scope (`SprintDocumentService.generateRetroDocument`) — bei Fehler nur geloggt, Sprint-Abschluss nicht blockiert

**Implementierung:** `com.actor.work.sprint.SprintScheduler` — `@Component`, `@EnableScheduling` in `ActorApplication`

**Repository-Methode:** `findByStatusAndEndDateLessThanEqual(ACTIVE, today)` — schließt Sprints ein, deren Enddatum heute oder in der Vergangenheit liegt.

**Kein Frontend-Eingriff nötig:** Der Scheduler läuft im Backend — die App zeigt beim nächsten Laden automatisch den neuen Sprint-Status.

---

## UC-16: Team-Abwesenheitskalender (Personal-Seite)

**Actor:** Team Member
**Goal:** Abwesenheiten aller Teammitglieder in einer Kalenderansicht sehen

### Kalenderansicht auf Personal-Seite (`/personal`)

1. User navigiert zur Personal-Seite
2. Frontend lädt beim Mounten alle Team-Abwesenheiten via `GET /api/v1/teams/{teamId}/absences`
3. Backend gibt alle `user_absences`-Einträge aller Team-Mitglieder zurück (inkl. `userId`, `username`)
4. Kalender zeigt Abwesenheitsbalken je Mitglied — farbcodiert (jedes Mitglied bekommt eine stabile Farbe)
5. View-Mode wählbar: **Woche / Monat / Jahr** (identisches Layout wie Backlog-Sprintkalender)
6. Navigation per Pfeil-Buttons (Vor/Zurück) + Datumsanzeige
7. Legende unter der Navigationsleiste: Farbpunkt + Username für jedes Mitglied

### Backend: `GET /api/v1/teams/{teamId}/absences`

- Zugriff: `@PreAuthorize("@teamSecurity.isMember(#teamId, authentication)")`
- SQL-Join über `user_absences` + `users` + `user_team_membership`
- Response: `TeamAbsenceDto[]` mit `{ id, userId, username, startDate, endDate, reason }`
- Endpoint in `TeamController`, Logik in `TeamService.getTeamAbsences()`

### Store

```typescript
teamAbsences: TeamAbsenceEntry[]              // alle Team-Abwesenheiten
loadTeamAbsences(): Promise<void>             // GET /teams/{teamId}/absences — called on mount
```

### Typ

```typescript
interface TeamAbsenceEntry {
  id: string
  userId: string
  username: string
  startDate: string   // ISO "YYYY-MM-DD"
  endDate: string
  reason?: string
}
```
