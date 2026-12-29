# Frontend Architecture

## Technology Stack

| Tech                 | Version | Purpose                        |
|----------------------|---------|--------------------------------|
| Electron             | 41      | Desktop app shell              |
| React                | 18.3    | UI framework                   |
| TypeScript           | 5.8     | Type safety                    |
| Zustand              | 5       | State management               |
| Tailwind CSS         | 4       | Styling (dark theme, Vite-native) |
| @tailwindcss/vite    | 4       | Tailwind v4 Vite plugin        |
| axios                | 1.9     | HTTP client                    |
| @dnd-kit/core + sortable | 6/8 | Kanban drag & drop            |
| react-router-dom     | v6      | Client-side routing            |
| lucide-react         | 0.511   | Icons                          |
| electron-store       | 8.x     | Persistent settings (main proc)|
| electron-vite        | 5.x     | Build tool                     |

---

## Project Structure

```
frontend/src/
├── main/
│   ├── index.ts          BrowserWindow, IPC handlers, Claude CLI spawn, dialog:open-folder
│   ├── startup.ts        Dependency checker (git, claude CLI)
│   └── store.ts          electron-store: backendUrl, authToken, user, projectPaths (per userId_teamId)
├── preload/
│   └── index.ts          contextBridge → window.electron API
└── renderer/src/
    ├── App.tsx            Auth init + HashRouter
    ├── identity/
    │   ├── Login.tsx           Email + password, login/register tabs
    │   ├── Personal.tsx        Team members + Team-Abwesenheitskalender (Woche/Monat/Jahr, farbcodiert)
    │   ├── PersonalDetails.tsx Mein Profil: Avatar, Name, eigener Abwesenheitskalender
    │   ├── absencesApi.ts      getMyAbsences, createAbsence, deleteAbsence, getTeamAbsences
    │   └── auth.ts             login, register, logout, me
    ├── team/
    │   ├── Settings.tsx   Backend URL, logout
    │   ├── Onboarding.tsx First-time team creation
    │   └── teams.ts       getMyTeams, getMembers
    ├── work/
    │   ├── Dashboard.tsx       My tasks (clickable, FINISH gefiltert), sprints, doku count, unread messages, beobachtete Tasks (FINISH gefiltert)
    │   ├── Sprint.tsx          Kanban board (active sprint) + total Story Points in header — kein Abschluss-Button (vollautomatisch)
    │   ├── SprintDetail.tsx    Sprint task list: sortable rows, drag-to-reorder (persisted), "→ Backlog" button per task — no "+Task", no "Abschließen", no "Aktivieren" (route: /sprints/:sprintId)
    │   ├── Backlog.tsx         Task list + Sprint create + drag-to-sprint zones für alle PLANNED/ACTIVE Sprints (COMPLETED disabled) — einziger Ort für neue Tasks
    │   ├── TaskDetail.tsx      Full-page task detail: edit, doc picker, SSE-streaming, @-mention, velocity, AgentResultBlock, FINISH-guard (route: /tasks/:taskId)
    │   ├── KanbanBoard.tsx     Drag-drop columns mit @dnd-kit — kein "Task hinzufügen"-Button
    │   ├── TicketCard.tsx      Sortable task card — velocity circle badge + assignee avatar in card footer
    │   ├── TicketDetail.tsx    Task modal: edit, SSE-streaming, @-mention docs, AgentResultBlock, FINISH-guard, watchers
    │   ├── AgentResultBlock.tsx  Main wrapper — lädt Ergebnis für aktive Spalte, rendert passende Sub-Komponente
    │   ├── TextAgentResult.tsx   Markdown-Rendering für TEXT-Typ (RE, Analyst, Architect, Tester)
    │   ├── CodeDiffResult.tsx    CODE_DIFF: klappbare Dateiliste + "Code pushen"-Button → PushCodeDialog
    │   ├── DocChangesResult.tsx  DOC_CHANGES: Dateiliste + "Lokal anwenden" (IPC writeFile) + "Zu Branch pushen"
    │   ├── DevOpsResult.tsx      PR_STATUS: PR-Status-Badge, Pipeline-Badge, PR/Pipeline-Links
    │   ├── GitFileDiff.tsx       Klappbarer Datei-Diff-Viewer (ADDED/MODIFIED/DELETED, Syntax-farbig)
    │   ├── PushCodeDialog.tsx    Modal: Branch-Name eingeben vor Code-Push
    │   ├── FeatureSummaryBlock.tsx  Plain-English Feature-Summary im Review-Stage (TaskDetail/TicketDetail)
    │   ├── CreatePRDialog.tsx  PR-Erstellungs-Modal mit Branch-Dropdown
    │   ├── tasks.ts             CRUD, move, assign/unassign, addComment, streamAgentMessage (SSE fetch), agentResults-API (getAgentResult, pushCode, pushDocs, createPr, getPrStatus), agentNotificationsApi
    │   ├── sprints.ts           getActive, getAll, create, setActive, moveTaskToSprint, moveTaskToBacklog
    │   ├── backlog.ts           getTasks, createTask
    │   └── agents.ts            getAll
    ├── collaboration/
    │   ├── Messages.tsx        Team-Chat (left) + Agent-Chat (right): streaming, @doc/@task-mentions, proactive notifications
    │   ├── Documentation.tsx   Obsidian-style editor: DocFileTree + DocEditor, canCreate/canEdit per scope+role
    │   ├── DocFileTree.tsx     File tree (COMPANY/TEAM/PERSONAL), canCreate(scope) prop
    │   ├── DocEditor.tsx       Split/edit/preview markdown editor, canEdit prop (auto-save, delete)
    │   ├── DocDetail.tsx       Full-page document view: Markdown/FILE, retro badges, close-retro button
    │   ├── messagesApi.ts      getAll, send, getUnreadCount, markAllRead
    │   ├── agentChatApi.ts     getHistory, streamAgentChat (fetch+SSE, @doc/@task refs)
    │   └── documents.ts        getAll, getCount, getDocument, resolveByName, createText(scope), uploadFile(scope), updateDocument, delete, closeRetroDocument
    ├── integration/
    │   ├── Connectivity.tsx VCS + MCP connection management
    │   ├── vcs.ts         getConnections, createConnection, deleteConnection, testConnection
    │   ├── mcp.ts         getConnections, createConnection, deleteConnection, testConnection
    │   └── VcsTokenWizard.tsx  4-stufiger PAT-Setup-Assistent (GitHub/GitLab)
    └── shared/
        ├── api/client.ts  axios instance, JWT interceptor, 401 handler
        ├── store/useAppStore.ts Zustand store with all async actions
        ├── types/index.ts All domain types + UI constants
        ├── components/
        │   ├── Layout.tsx         Shell with Sidebar + Outlet
        │   ├── Titlebar.tsx       Custom frameless window controls
        │   ├── Sidebar.tsx        Navigation links
        │   ├── MonitoringWidget.tsx
        │   └── AvatarUpload.tsx
        └── SetupScreen.tsx  Missing dependency instructions
```

---

## App Initialization Flow

```
1. App.tsx mounts
2. window.electron.checkDependencies()
   ├── OK → continue
   └── FAIL → show SetupScreen
3. window.electron.getBackendUrl()
4. initApiClient(backendUrl) → set axios baseURL
5. store.initialize()
   ├── window.electron.getAuthToken() → null? → show Login
   └── token found → authApi.me() + teamsApi.getMyTeams()
       ├── Success → selectTeam(teams[0]) → loadTeamData
       └── 401 → clear token → show Login
```

---

## Authentication Flow

### Login
```
User enters email + password
  → authApi.login({ email, password })
    ← { token, user }
  → window.electron.setAuthToken(token)   [electron-store, encrypted]
  → teamsApi.getMyTeams()
  → set store: { user, teams }
  → selectTeam(teams[0].id) → loadTeamData
```

### Auto-auth on reload
```
store.initialize()
  → window.electron.getAuthToken() → token
  → authApi.me() ← user data
  → teamsApi.getMyTeams() ← teams
```

### 401 handling (axios interceptor)
```
Any request returns 401
  → window.electron.setAuthToken(null)
  → window.location.reload()
  → initialize() finds no token → Login page
```

### Logout
```
store.logout()
  → authApi.logout() [best-effort, logs warning on failure]
  → window.electron.setAuthToken(null)
  → window.electron.clearUser()
  → Clear all store state
```

---

## IPC API (window.electron)

| Function                            | Description                           |
|-------------------------------------|---------------------------------------|
| `checkDependencies()`               | Check git + claude CLI versions       |
| `getUser()`                         | Read user profile from electron-store |
| `setUser(user)`                     | Save user profile                     |
| `clearUser()`                       | Delete user profile                   |
| `getBackendUrl()`                   | Read backend URL                      |
| `setBackendUrl(url)`                | Save backend URL                      |
| `getAuthToken()`                    | Read JWT token (encrypted)            |
| `setAuthToken(token \| null)`       | Save/clear JWT token                  |
| `minimize()`                        | Window control                        |
| `maximize()`                        | Window control                        |
| `close()`                           | Window control                        |
| `runAgent(role, context)`           | Claude CLI fallback (dev only)        |
| `openExternal(url)`                 | Opens URL in default browser          |
| `readFile(filePath)`                | Read local file → `{ content: string \| null }` |
| `writeFile(filePath, content)`      | Write local file → `{ success: boolean }` |

---

## Store State (useAppStore)

| State                | Type                  | Description                          |
|----------------------|-----------------------|--------------------------------------|
| user                 | User \| null          | Logged-in user                       |
| teams                | Team[]                | User's teams                         |
| currentTeam          | Team \| null          | Selected team                        |
| teamMembers          | TeamMember[]          | Members of currentTeam (incl. teamRole) |
| currentUserTeamRole  | TeamRole \| null      | Logged-in user's TeamRole in currentTeam |
| activeSprint         | Sprint \| null        | Active sprint with tasks             |
| allSprints           | Sprint[]              | All sprints for currentTeam          |
| backlogTasks         | Task[]                | Backlog tasks                        |
| agents               | Agent[]               | Available agents                     |
| vcsConnections       | VcsConnection[]       | Team's VCS connections               |
| mcpConnections       | McpConnection[]       | Team's MCP connections               |
| messages             | Message[]             | Loaded team messages                 |
| unreadMessageCount   | number                | Unread messages (loaded on init)     |
| agentChatEntries     | AgentChatEntry[]      | Merged chat+notification history for agent chat |
| documents            | Document[]            | Loaded team documents (preview, content truncated) |
| documentCount        | number                | Count (loaded on init, no full list) |
| currentDocument      | TeamDocument \| null  | Full document loaded on DocDetail    |
| myAbsences           | UserAbsence[]         | Eigene Abwesenheiten (user-scoped)          |
| teamAbsences         | TeamAbsenceEntry[]    | Abwesenheiten aller Team-Mitglieder         |
| notes                | string                | Personal notes (localStorage)        |
| initializing         | boolean               | App loading                          |
| loadingData          | boolean               | Team data loading                    |
| agentProcessing      | boolean               | LLM call running (sync path only)    |
| coderProcessing      | boolean               | Coder action running                 |
| error                | string \| null        | Last error                           |

### Optimistic Update Pattern

Used for: `moveTask`, `updateTask`, `assignTask`, `unassignTask`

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

`findTask()` searches both `activeSprint.tasks` and `backlogTasks`.
`patchTask()` returns new state with the task updated in the correct list.

`appendTaskComment(taskId, comment)` — synchronous store action (no API call). Patches the task's `comments[]` array. Used by `TicketDetail` after the SSE stream emits the `done` event with the saved `TaskCommentDto`.

---

## DocLib (Document Library)

### Routing

| Route                              | Component      | Access       |
|------------------------------------|----------------|--------------|
| `/documentation`                   | `DocLib.tsx`   | All members  |
| `/documentation/:documentId`       | `DocDetail.tsx`| All members  |

Dashboard "Doku" card → navigates to `/documentation`.
DocLib document card click → navigates to `/documentation/:documentId`.

### DocLib.tsx

- Header: "Dokumentenbibliothek" + total document count
- **Scope tab bar** with 3 tabs: Unternehmen (Building2), Team (Users), Persönlich (User)
  - Each tab shows the document count for that scope
  - Switching tabs filters the already-loaded `documents[]` list — no extra API call
- Scope description text below tabs (contextual hint per scope)
- "Text schreiben" + "Datei hochladen" buttons — visible based on scope permission:
  - COMPANY scope: only TEAM_ADMIN/ADMIN
  - TEAM scope: TEAM_ADMIN/ADMIN/**PRODUCT_OWNER**
  - PERSONAL: all members
- New text form: title + content textarea
  - On error: displays backend message inline via `saveError` state (`AlertCircle` icon)
- Upload form: title + file picker (`accept=".pdf,.txt,.md,.doc,.docx"`)
  - On error: displays backend message inline via `uploadError` state (`AlertCircle` icon)
- Search input: client-side filter by title within the active scope
- Document grid: cards with icon (FileText=TEXT, File=FILE), title, author, date, type badge, content preview
- Empty state with CTA per scope (only "Text schreiben" button, not file upload)
- On card click → `navigate('/documentation/' + doc.id)`
- On load: calls `store.loadDocuments()` (loads all visible docs in one request)

**Error handling:** Both `handleUpload` and `handleSaveText` have `try/catch/finally` — errors set a local error state that is displayed inline; `finally` always clears the loading spinner. `cancelForm()` resets both error states.

**Store actions (called through store, not directly):**

```typescript
createTextDocument(title, content, scope?: DocumentScope): Promise<void>
uploadDocument(title, file, scope?: DocumentScope): Promise<void>
```

### Documentation.tsx (Obsidian-style editor)

Two-panel layout: `DocFileTree` (left sidebar, 224 px) + `DocEditor` (main area).

- `DocFileTree`: renders all documents grouped by scope (COMPANY, TEAM, PERSONAL) → folder → file. GROUP scope is not shown. On hover per scope-section, shows `+` (new text) and upload buttons — controlled by `canCreate(scope: DocumentScope)` function prop:
  - PERSONAL → always visible (all members)
  - TEAM → visible for TEAM_ADMIN, ADMIN, **PRODUCT_OWNER**
  - COMPANY → visible for TEAM_ADMIN, ADMIN only
- `DocEditor`: full Markdown editor with live preview, wiki-link support, auto-save + delete button. `canEdit` prop determined by `docCanEdit(doc)` in `Documentation.tsx`:
  - Retro-Dokumente (`doc.retro=true`): editable when `!doc.retroClosed` (all members)
  - PERSONAL: only owner (`doc.createdById === user.id`)
  - TEAM: admin or **PRODUCT_OWNER** or owner
  - COMPANY: admin only
- Inline panel (top bar of main area): appears when creating text or uploading file
  - `panelScope` and `panelFolder` are set via `openPanel(mode, scope, folder?)`
  - Upload form: title + folder (optional) + file picker
  - On error: `uploadError` / `saveError` state displayed inline with `AlertCircle`
- `handleUpload` and `handleSaveText` have `try/catch/finally` — errors surface inline, never silently dropped
- Documents added to `localDocs` (component-local) on success; `loadDocuments()` called on mount to sync with store

### DocDetail.tsx

- Breadcrumb: "Dokumentation" → document title
- For **TEXT** docs: renders content as Markdown via `react-markdown` + `remark-gfm`
- For **FILE** docs: shows download link; if PDF, optionally renders `<iframe>` for preview
- **Permission logic (`canEdit` / `canDelete` / `isPoOrAdmin`):**
  - `isAdmin = user.role === 'ADMIN' || user.role === 'TEAM_ADMIN'`
  - `isPo = currentUserTeamRole === 'PRODUCT_OWNER'`
  - `isPoOrAdmin = isAdmin || isPo`
  - `isOwner = doc.createdById === user.id`
  - Retro: `canEdit = !retroClosed`; `canDelete = false` (Retro-Docs nie löschbar)
  - Non-retro: `canEdit = canDelete = isAdmin || (isPo && scope==='TEAM') || isOwner`
- **Retro-spezifische UI:**
  - Badge "Retrospektive" (amber, RotateCcw-Icon) immer wenn `doc.retro`
  - Badge "Geschlossen" (slate, Lock-Icon) wenn `doc.retroClosed`
  - Button "Retro schließen" (amber, Lock-Icon) — sichtbar für `isPoOrAdmin` wenn `retro && !retroClosed`
  - Readonly-Banner + Inhalt wenn `retroClosed`; kein Bearbeiten-Button mehr
  - `store.closeRetroDocument(documentId)` → `POST /teams/{teamId}/documents/{documentId}/close`
- Metadata: Typ (TEXT/FILE), Retrospektive-Badge, Geschlossen-Badge, Verlinkungen-Count, Erstellt von, Erstellt/Aktualisiert am
- On mount: calls `store.loadDocument(documentId)` — loads full content via `GET /teams/{teamId}/documents/{documentId}`

### Sidebar

- `Settings`-Eintrag ist **nur im Admin-Menü** sichtbar (`adminNavItems`)
- Im User-Menü (`userNavItems`) ist `Settings` entfernt — Backend-URL und Logout sind bereits in `Settings.tsx`, die für normale User nicht mehr erreichbar ist
- `Dokumentation` nav item visible to **all** members — all members can read and create (scope-dependent)

---

## Team Roles (Scrum Roles)

### Types

```typescript
type TeamRole = 'MEMBER' | 'PRODUCT_OWNER' | 'SCRUM_MASTER' | 'DEVELOPER' | 'BUSINESS_ANALYST'

interface TeamMember {
  id: string
  email: string
  username: string
  role: UserRole       // global system role
  teamRole: TeamRole   // per-team scrum role
}

interface TeamAbsenceEntry {
  id: string
  userId: string
  username: string
  startDate: string   // ISO "YYYY-MM-DD"
  endDate: string
  reason?: string
}
```

### teams.ts additions

```typescript
updateMemberRole(teamId: string, userId: string, teamRole: TeamRole): Promise<TeamMember>
```

### Store additions

```typescript
currentUserTeamRole: TeamRole | null    // derived from teamMembers on team load
teamAbsences: TeamAbsenceEntry[]        // alle Team-Abwesenheiten
updateMemberRole(userId: string, teamRole: TeamRole): Promise<void>
loadTeamAbsences(): Promise<void>       // GET /teams/{teamId}/absences
```
`currentUserTeamRole` is computed after `loadTeamData`: find `user.id` in `teamMembers` → read `teamRole`.

### Sprint.tsx (Route: `/sprint`)

- Header: Sprint-Name, Story Points, verbleibende Tage, Sprint-Ziel
- **Kein "Sprint abschließen"-Button** — Lifecycle vollautomatisch via `SprintScheduler`
- Header subtitle shows total Story Points: `tasks.reduce((sum, t) => sum + (t.velocity ?? 0), 0)` — displayed as "X Story Points" when > 0

### SprintDetail.tsx (Route: `/sprints/:sprintId`)

Full task list for a single sprint (accessed by clicking a sprint in the Backlog timeline).

- Header: Sprint name, status badge, date range, duration, days remaining (ACTIVE only), task count
- **Kein "Sprint abschließen"-Button** — vollautomatisch
- **No "+Task" button** — tasks are added to sprints via Backlog drag-drop only
- **No "Aktivieren" button** — sprint activation is fully automatic via `SprintScheduler`
- Sortable task list with drag handles (`@dnd-kit`) — **Reihenfolge wird persistiert**
  - `handleDragEnd` → `arrayMove` → `store.reorderSprintTasks(sprintId, taskIds)`
  - Store: optimistisches Update in `allSprints` + `activeSprint`, dann `PATCH .../tasks/reorder`
  - Initial sort: `sortByPosition(tasks)` — tasks mit `position == null` landen am Ende
- Each row: drag handle, title (clickable → `/tasks/:taskId`), doc badge, priority, column, assignee, "→ Backlog" button
- "→ Backlog" button calls `store.moveTaskToBacklog(taskId, sprintId)`

**Store action:**
```typescript
reorderSprintTasks(sprintId: string, taskIds: string[]): Promise<void>
// Optimistic: sorts tasks in allSprints + activeSprint by taskIds index
// Then: PATCH /teams/{teamId}/sprints/{sprintId}/tasks/reorder { taskIds }
```

### Backlog.tsx

- **CreateSprintModal:** `error` state + inline error display — catches 400 from overlap validation
- **SprintDropZone:** COMPLETED sprints are `useDroppable({ disabled: true })`, rendered with `opacity-60`
- **SprintDropZone:** Shows total Story Points: `<Zap size={9} />X SP`
- **handleDragEnd:** Frontend guard — checks `targetSprint?.status === 'COMPLETED'` before calling `moveTaskToSprint`
- **droppableSprints:** Zeigt **alle** PLANNED + ACTIVE Sprints als Drop-Zones — unabhängig vom aktuell angezeigten Kalender-Zeitraum (Kalender = nur Visualisierung)

### Personal.tsx (Route: `/personal`)

- Avatar-Card oben: User-Avatar + Name + E-Mail
- Team-Card: Team-Logo (editierbar für PO) + Team-Name
- **Team-Abwesenheitskalender:** Woche / Monat / Jahr — alle Abwesenheiten aller Mitglieder als farbige Balken (ein Farbton pro Mitglied, stabile Zuweisung nach Username-Sort); Legende mit Farbpunkt + Username; Navigation per Pfeil-Buttons
  - Daten via `store.loadTeamAbsences()` → `GET /teams/{teamId}/absences`
  - Wird bei Mount geladen (abhängig von `currentTeam?.id`)
- Teammitglieder-Grid: Avatar (in Mitglieds-Farbe), Name, E-Mail, `teamRole`-Badge
  - `TEAM_ADMIN` / PO sehen ein Role-Dropdown pro Mitglied → `store.updateMemberRole(userId, newTeamRole)`
  - Klick auf anderes Mitglied → öffnet Direct-Chat → navigiert zu `/messages`
- Einladungs-Modal (sichtbar für TEAM_ADMIN + PO): E-Mail, Name, Rolle → `store.inviteTeamMember`
- **Kein LLM-Konfigurations-Block** — LLM-Einstellungen gehören ausschließlich in den Admin-Bereich

### PersonalDetails.tsx (Route: `/personal-details`)

"Mein Profil" — persönliche Profilseite mit Abwesenheitskalender. Sidebar-Label: **Mein Profil**, Icon: `CalendarDays`.

**Profil-Card:**
- `AvatarUpload` — Avatar ändern via `store.uploadUserLogo`
- Name: inline editierbar (Hover → Stift-Icon → Input + Enter/Escape); speichert via `PUT /users/me`, schreibt `useAppStore.setState({ user })` direkt
- E-Mail (read-only)

**Verfügbarkeitskalender:**
- View-Mode-Switcher: Woche / Monat / Jahr (identische Logik wie `Backlog.tsx` Sprintkalender)
- Abwesenheiten werden **rot** (`#ef4444`) dargestellt — als Balken in Woche/Monat, als Mini-Balken in Jahr
- Abwesende Tage in Monats-/Wochenansicht bekommen roten Zellhintergrund
- Navigation: ChevronLeft / ChevronRight + Label (Wochendatum / Monatsname / Jahr)

**CreateAbsenceModal:**
- Von / Bis (je ein `<input type="date">`)
- Grund (optional, max 255 Zeichen)
- Client-side-Validierung: Enddatum ≥ Startdatum
- Fehler via `AlertCircle` inline; `try/catch/finally` pattern
- On submit → `store.createAbsence({ startDate, endDate, reason })`

**Abwesenheitsliste:**
- Alle Abwesenheiten aus `store.myAbsences` (nach startDate sortiert)
- Vergangene Abwesenheiten: grauer Punkt + "vergangen"-Badge + opacity-60
- Löschen via `store.deleteAbsence(id)` — Loader-Spinner per Eintrag
- Dauer in Tagen berechnet

**Store-State und -Actions:**
```typescript
// State
myAbsences: UserAbsence[]

// Actions
loadMyAbsences(): Promise<void>              // GET /users/me/absences — called on mount
createAbsence(data: CreateAbsenceRequest): Promise<UserAbsence>   // POST, sorted insert
deleteAbsence(absenceId: string): Promise<void>                   // DELETE, filter out
```

**API:** `identity/absencesApi.ts` — kein Team-Kontext nötig, user-scoped:
```typescript
absencesApi.getMyAbsences()               → UserAbsence[]
absencesApi.createAbsence(data)           → UserAbsence
absencesApi.deleteAbsence(absenceId)      → void
```

**Types (`shared/types/index.ts`):**
```typescript
interface UserAbsence {
  id: string
  startDate: string   // ISO date "YYYY-MM-DD"
  endDate: string
  reason?: string
}
```

### TEAM_ROLE_BADGE constant (types/index.ts)

```typescript
export const TEAM_ROLE_BADGE: Record<TeamRole, string> = {
  MEMBER:           'bg-slate-700/40 text-slate-400',
  DEVELOPER:        'bg-blue-900/40 text-blue-400',
  BUSINESS_ANALYST: 'bg-cyan-900/40 text-cyan-400',
  PRODUCT_OWNER:    'bg-amber-900/40 text-amber-400',
  SCRUM_MASTER:     'bg-purple-900/40 text-purple-400',
}

export const TEAM_ROLE_LABEL: Record<TeamRole, string> = {
  MEMBER:           'Mitglied',
  DEVELOPER:        'Developer',
  BUSINESS_ANALYST: 'Business Analyst',
  PRODUCT_OWNER:    'Product Owner',
  SCRUM_MASTER:     'Scrum Master',
}
```

---

## Development Rules

1. **API calls only via store actions** — never directly in components
2. **New feature pattern:** domain API file → store action → component (place files in matching domain folder)
3. **Agent LLM calls via backend** (`POST /agent-message`) — never via `runAgent()` in production
4. **Agent streaming:** Both `TicketDetail` and `TaskDetail` call `streamAgentMessage()` (fetch + ReadableStream — NOT EventSource, which doesn't support POST/auth headers). A live "streaming bubble" appears in the comments area. On `done` event: `appendTaskComment()` injects the saved comment; `setLatestAgentResult(agentResult)` passes the result to `AgentResultBlock` for live update; the bubble disappears. `sendAgentMessage` store action kept as legacy fallback only.
4a. **AgentResultBlock:** Shown above the agent-run controls in both task views. Loads the result for the current column via `GET /tasks/{taskId}/agent-result/{column}` on mount. Receives `latestResult` prop for live updates from the SSE done event (no reload needed). Renders: `TextAgentResult` for TEXT columns, `CodeDiffResult` for CODER, `DocChangesResult` for AI_KNOWLEDGE_BASE, `DevOpsResult` for DEVOPS.
5. **Agent @-mention:** Both `TicketDetail` and `TaskDetail` detect `@<word>` in the agent input, show a document dropdown (max 6), insert `@DocTitle` on select, track doc IDs in `mentionedDocIds`, forward as `documentIds[]` in stream request body.
5b. **FINISH column guard:** Tasks in column `FINISH` show a green "Task abgeschlossen" box instead of the agent section. Backend additionally throws on any LLM call for FINISH tasks. Dashboard filters out FINISH tasks from "Meine Tasks" and "Meine Beobachtungen".
5c. **No task creation in sprint:** KanbanBoard and SprintDetail have no "+Task" button. New tasks must be created in Backlog. Sprint-context task creation is UI-blocked (no backend-level guard needed since Backlog is the only entry point).
5g. **Sprint task reorder:** Drag-reorder in `SprintDetail.tsx` is persisted — `PATCH /teams/{teamId}/sprints/{sprintId}/tasks/reorder { taskIds: uuid[] }`. Backend sets `task.position = index` for each ID. Frontend sorts by `position` (nulls last) on load and applies optimistic updates to `allSprints` + `activeSprint`.
5d. **COMPLETED sprint drop guard:** Both frontend (`handleDragEnd` in `Backlog.tsx` + `useDroppable({ disabled })`) and backend (`SprintService.moveTaskToSprint`) reject task moves into COMPLETED sprints. The backend `SprintScheduler` runs **daily at 00:00** (`cron = "0 0 0 * * *"`) — activates PLANNED sprints when `startDate <= today`, completes ACTIVE sprints when `endDate <= today` (am Enddatum selbst). Unfinished tasks carry over automatically to next PLANNED sprint or backlog. No manual "Abschließen" or "Aktivieren" button in frontend.
5e. **Team switch:** `selectTeam(teamId)` in `useAppStore` first checks for no-op (same team → early return), then clears **all** team-scoped state (including lazy-loaded fields: `messages`, `documents`, `directConversations`, etc.) before calling `loadTeamData`. `Sidebar.tsx` additionally calls `navigate('/dashboard')` after `selectTeam` to force re-mount of lazy-loaded components.
5f. **Task document reference:** `TaskDetail.tsx` includes a document picker section. When no document is linked: shows a `<select>` with all team documents → selects call `updateTask({ documentId })`. When a document is linked: shows a link (navigates to `/documentation`) + `×` button that calls `updateTask({ clearDocument: true })`. Backend `UpdateTaskRequest` accepts `documentId: UUID` (set) or `clearDocument: boolean` (remove).
5. **Optimistic updates** via `findTask()` + `patchTask()` helpers
6. **Error handling:** `store.error` for global, local `error` state for forms
6. **Tailwind only** — no inline styles except dynamic agent colors
7. **No dangerouslySetInnerHTML** — never
8. **Role checks:** use `currentUserTeamRole` from store for SM/PO UI guards — never re-derive in components. PRODUCT_OWNER has write access to TEAM-scope documents and can close retro documents.
8b. **Retro docs:** `doc.retro=true` → editable by all members while open; `doc.retroClosed=true` → read-only for everyone. Retro docs are never deletable. "Retro schließen" visible only to `isPoOrAdmin`.
9. **Tailwind v4 config:** No `tailwind.config.js`. Custom theme tokens (colors, fonts) are defined in `index.css` via `@theme { --color-accent: ...; }`. The `@tailwindcss/vite` plugin is wired in `electron.vite.config.ts` (renderer plugins). To add new custom colors: add `--color-{name}: {hex}` to `@theme` in `index.css`.
