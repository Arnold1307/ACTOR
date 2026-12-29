# Frontend Architecture

## Technology Stack

| Tech                 | Version | Purpose                        |
|----------------------|---------|--------------------------------|
| Electron             | 32      | Desktop app shell              |
| React                | 18      | UI framework                   |
| TypeScript           | 5       | Type safety                    |
| Zustand              | 5       | State management               |
| Tailwind CSS         | 3       | Styling (dark theme)           |
| axios                | 1.x     | HTTP client                    |
| @dnd-kit/core + sortable | —  | Kanban drag & drop             |
| react-router-dom     | v6      | Client-side routing            |
| lucide-react         | —       | Icons                          |
| electron-store       | 8.x     | Persistent settings (main proc)|
| electron-vite        | 2.x     | Build tool                     |

---

## Project Structure

```
frontend/src/
├── main/
│   ├── index.ts          BrowserWindow, IPC handlers, Claude CLI spawn
│   ├── startup.ts        Dependency checker (git, claude CLI)
│   └── store.ts          electron-store: backendUrl, authToken, user profile
├── preload/
│   └── index.ts          contextBridge → window.electron API
└── renderer/src/
    ├── App.tsx            Auth init + HashRouter
    ├── identity/
    │   ├── Login.tsx      Email + password, login/register tabs
    │   ├── Personal.tsx   Team members
    │   └── auth.ts        login, register, logout, me
    ├── team/
    │   ├── Settings.tsx   Backend URL, logout
    │   ├── Onboarding.tsx First-time team creation
    │   └── teams.ts       getMyTeams, getMembers
    ├── work/
    │   ├── Dashboard.tsx  My tasks (clickable), sprints (name/duration/count), doku count, unread messages
    │   ├── Sprint.tsx     Kanban board (active sprint) + "Sprint abschließen" button (SM/TEAM_ADMIN)
    │   ├── SprintPlanning.tsx  SM-only: select tasks for next sprint, set sprint name/dates (route: /sprint-planning/:sprintId)
    │   ├── Backlog.tsx    Task list + Sprint create + drag-to-sprint zones
    │   ├── TaskDetail.tsx Full-page task detail: edit, comments, agent actions (route: /tasks/:taskId)
    │   ├── KanbanBoard.tsx Drag-drop columns with @dnd-kit
    │   ├── TicketCard.tsx  Sortable task card
    │   ├── TicketDetail.tsx Task modal: edit, agent, coder, assignee
    │   ├── tasks.ts       CRUD, move, assign, unassign, agent-message, coder-action
    │   ├── sprints.ts     getActive, getAll, create, setActive, moveTaskToSprint, completeSprint, getPlanningData, planNextSprint
    │   ├── backlog.ts     getTasks, createTask
    │   └── agents.ts      getAll
    ├── collaboration/
    │   ├── Messages.tsx   Team chat: message list + send input + date groups
    │   ├── DocLib.tsx     Document library: search bar, card grid, "New Doc" + "Upload" buttons (admin)
    │   ├── DocDetail.tsx  Document detail/viewer: Markdown render (TEXT) or download (FILE), edit + delete (admin)
    │   ├── messages.ts    getAll, send, getUnreadCount, markAllRead
    │   └── documents.ts   getAll, getCount, getDocument, createText, uploadFile, updateDocument, delete
    ├── integration/
    │   ├── Connectivity.tsx VCS + MCP connection management
    │   ├── vcs.ts         getConnections, createConnection, deleteConnection, testConnection
    │   └── mcp.ts         getConnections, createConnection, deleteConnection, testConnection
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
| documents            | Document[]            | Loaded team documents (preview, content truncated) |
| documentCount        | number                | Count (loaded on init, no full list) |
| currentDocument      | Document \| null      | Full document loaded on DocDetail    |
| notes                | string                | Personal notes (localStorage)        |
| initializing         | boolean               | App loading                          |
| loadingData          | boolean               | Team data loading                    |
| agentProcessing      | boolean               | LLM call running                     |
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

- Header: "Dokumentenbibliothek" + stats (total, text, file counts)
- Search input: client-side filter by title (no API call)
- "Text schreiben" button + "Datei hochladen" button — only visible for TEAM_ADMIN/ADMIN
- Document grid: cards showing icon (FileText=TEXT, File=FILE), title, author, date, type badge, content preview
- Empty state with CTA when no documents exist
- On card click → `navigate('/documentation/' + doc.id)`
- On load: calls `store.loadDocuments()`

### DocDetail.tsx

- Breadcrumb: "Dokumentation" → document title
- For **TEXT** docs: renders content as Markdown (use `react-markdown` or plain `<pre>` with whitespace-pre-wrap)
- For **FILE** docs: shows download link; if PDF, optionally renders `<iframe>` for preview
- Admin actions (TEAM_ADMIN/ADMIN only):
  - "Bearbeiten" button → inline edit mode (title + textarea)
  - "Löschen" button with `window.confirm` → calls `store.deleteDocument(id)` → navigates back
  - Save button in edit mode → calls `store.updateDocument(id, title, content)`
- Metadata: Typ (TEXT/FILE), Erstellt von, Erstellt am, Aktualisiert am
- On mount: calls `store.loadDocument(documentId)` — loads full content via `GET /teams/{teamId}/documents/{documentId}`

### documents.ts additions

```typescript
getDocument(teamId: string, documentId: string): Promise<Document>
updateDocument(teamId: string, documentId: string, title: string, content: string): Promise<Document>
```

### Store actions additions

```typescript
loadDocument(documentId: string): Promise<void>    // sets currentDocument
updateDocument(id: string, title: string, content: string): Promise<void>  // updates currentDocument + patches documents[]
```

### Sidebar change

`Dokumentation` nav item visible to **all** members (remove `isAdmin` guard) — all members can read.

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

interface SprintCompletionResult {
  sprint: Sprint
  retroDocument: TeamDocument
}

interface SprintPlanningData {
  completedSprintId: string
  completedSprintName: string
  backlogTasks: Task[]
  suggestedTasks: Task[]  // unfinished tasks from completed sprint
}

interface PlanNextSprintRequest {
  name: string
  goal?: string
  startDate: string
  endDate: string
  taskIds: string[]
}
```

### Routing

| Route | Component | Access |
|---|---|---|
| `/sprint-planning/:sprintId` | `SprintPlanning.tsx` | SCRUM_MASTER, TEAM_ADMIN |

### teams.ts additions

```typescript
updateMemberRole(teamId: string, userId: string, teamRole: TeamRole): Promise<TeamMember>
```

### sprints.ts additions

```typescript
completeSprint(teamId: string, sprintId: string): Promise<SprintCompletionResult>
getPlanningData(teamId: string, sprintId: string): Promise<SprintPlanningData>
planNextSprint(teamId: string, data: PlanNextSprintRequest): Promise<Sprint>
```

### Store additions

```typescript
currentUserTeamRole: TeamRole | null    // derived from teamMembers on team load
updateMemberRole(userId: string, teamRole: TeamRole): Promise<void>
completeSprint(sprintId: string): Promise<SprintCompletionResult>
planNextSprint(data: PlanNextSprintRequest): Promise<Sprint>
```
`currentUserTeamRole` is computed after `loadTeamData`: find `user.id` in `teamMembers` → read `teamRole`.

### Sprint.tsx changes

- Header: Show "Sprint abschließen" button when `isScrumMasterOrAdmin` and sprint is ACTIVE
- On click: `store.completeSprint(activeSprint.id)` → on success: navigate to `/sprint-planning/${activeSprint.id}`

### SprintPlanning.tsx

- Loads planning data via `GET /teams/{teamId}/sprints/{sprintId}/planning`
- Two sections:
  - **Vorgeschlagene Tasks** (suggestedTasks — unfinished from last sprint): checkboxes to select
  - **Backlog Tasks**: checkboxes to select additional tasks
- Form at bottom: sprint name (default "Sprint N+1"), goal, startDate, endDate
- "Nächsten Sprint planen" button → `store.planNextSprint({name, goal, startDate, endDate, taskIds})`
- On success: navigate to `/sprint`

### Personal.tsx changes (team member role management)

- Team member list shows `teamRole` badge for each member
- `TEAM_ADMIN` sees a role dropdown per member
- On change: `store.updateMemberRole(userId, newTeamRole)`
- Badge colors: SM=purple, PO=amber, Dev=blue, BA=cyan, Member=slate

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
4. **Optimistic updates** via `findTask()` + `patchTask()` helpers
5. **Error handling:** `store.error` for global, local `error` state for forms
6. **Tailwind only** — no inline styles except dynamic agent colors
7. **No dangerouslySetInnerHTML** — never
8. **Role checks:** use `currentUserTeamRole` from store for SM/PO UI guards — never re-derive in components
