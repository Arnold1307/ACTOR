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
    │   ├── Sprint.tsx     Kanban board (active sprint)
    │   ├── Backlog.tsx    Task list + Sprint create + drag-to-sprint zones
    │   ├── TaskDetail.tsx Full-page task detail: edit, comments, agent actions (route: /tasks/:taskId)
    │   ├── KanbanBoard.tsx Drag-drop columns with @dnd-kit
    │   ├── TicketCard.tsx  Sortable task card
    │   ├── TicketDetail.tsx Task modal: edit, agent, coder, assignee
    │   ├── tasks.ts       CRUD, move, assign, unassign, agent-message, coder-action
    │   ├── sprints.ts     getActive, getAll, create, setActive, moveTaskToSprint
    │   ├── backlog.ts     getTasks, createTask
    │   └── agents.ts      getAll
    ├── collaboration/
    │   ├── Messages.tsx   Team chat: message list + send input + date groups
    │   ├── Documentation.tsx Document list + text editor + file upload (TEAM_ADMIN/ADMIN only)
    │   ├── messages.ts    getAll, send, getUnreadCount, markAllRead
    │   └── documents.ts   getAll, getCount, createText, uploadFile, delete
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
| teamMembers          | TeamMember[]          | Members of currentTeam               |
| activeSprint         | Sprint \| null        | Active sprint with tasks             |
| allSprints           | Sprint[]              | All sprints for currentTeam          |
| backlogTasks         | Task[]                | Backlog tasks                        |
| agents               | Agent[]               | Available agents                     |
| vcsConnections       | VcsConnection[]       | Team's VCS connections               |
| mcpConnections       | McpConnection[]       | Team's MCP connections               |
| messages             | Message[]             | Loaded team messages                 |
| unreadMessageCount   | number                | Unread messages (loaded on init)     |
| documents            | Document[]            | Loaded team documents                |
| documentCount        | number                | Count (loaded on init, no full list) |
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

## Development Rules

1. **API calls only via store actions** — never directly in components
2. **New feature pattern:** domain API file → store action → component (place files in matching domain folder)
3. **Agent LLM calls via backend** (`POST /agent-message`) — never via `runAgent()` in production
4. **Optimistic updates** via `findTask()` + `patchTask()` helpers
5. **Error handling:** `store.error` for global, local `error` state for forms
6. **Tailwind only** — no inline styles except dynamic agent colors
7. **No dangerouslySetInnerHTML** — never
