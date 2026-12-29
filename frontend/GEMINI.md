# Frontend — GEMINI.md

Electron + React + TypeScript Application for ACTOR.

Detailed architecture: [.agents/docs/frontend.md](../.agents/docs/frontend.md)

---

## Tech Stack

- **Runtime**: Electron 45
- **UI Framework**: React 19.3, TypeScript 7.0.2
- **State Management**: Zustand 5 (`useAppStore`)
- **Styling**: Tailwind CSS 4 (`@tailwindcss/vite`)
- **Build Tool**: Electron-Vite 6, Vite 8 (`electron.vite.config.ts`)
- **Routing & DnD**: `react-router-dom` v7, `@dnd-kit` (core, sortable, utilities)
- **HTTP Client**: Axios 1.9 (interceptors inject JWT from `electron-store`)
- **Persistence**: `electron-store` 12 (via IPC)
- **Testing**: Vitest 5 + Testing Library; Node.js 24 LTS for local and CI checks

> **Tailwind v4 Note**: There is no `tailwind.config.js`. Theme tokens and colors are declared in `index.css` via `@theme { ... }`. The Vite plugin `tailwindcss()` is registered in `electron.vite.config.ts`.

---

## Directory Structure (Domain-Driven Design)

```text
frontend/src/
├── main/               → index.ts (BrowserWindow, IPC handlers), startup.ts, store.ts
├── preload/            → index.ts (contextBridge exposure: window.electron)
└── renderer/src/
    ├── identity/       → Login.tsx, Personal.tsx, auth.ts
    ├── team/           → Settings.tsx, Onboarding.tsx, TeamPage.tsx, teams.ts
    ├── work/           → Dashboard.tsx, Sprint.tsx, Backlog.tsx, TaskDetail.tsx,
    │                     KanbanBoard.tsx, TicketCard.tsx, TicketDetail.tsx,
    │                     AgentResultBlock.tsx, CodeDiffResult.tsx, tasks.ts, sprints.ts
    ├── collaboration/  → Messages.tsx, Documentation.tsx, messages.ts, documents.ts
    ├── integration/    → Connectivity.tsx, vcs.ts, mcp.ts
    └── shared/
        ├── api/        → client.ts (Axios instance with IPC auth interceptor)
        ├── components/ → Layout, Titlebar, Sidebar, MonitoringWidget, AvatarUpload
        ├── store/      → useAppStore.ts (Global Zustand store)
        ├── types/      → index.ts (Domain DTOs, aligned with backend)
        └── SetupScreen.tsx
```

---

## Core Rules & Invariants

1. **State & API**:
   - UI components must **never** call Axios or domain APIs directly.
   - All network operations must go through `useAppStore` actions.
2. **Optimistic Updates**:
   - Kanban board column moves and reordering must use `findTask()` and `patchTask()` for immediate UI feedback.
3. **Electron Security**:
   - `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`.
   - Never inject arbitrary HTML without sanitization.
   - Do **never** store sensitive tokens (JWT) in `localStorage`. Always use IPC calls to `electron-store` (`window.electron.getAuthToken()` / `window.electron.setAuthToken()`).
4. **Agent Integration**:
   - `window.electron.runAgent` is fallback/local execution.
   - Primary agent interactions run via backend endpoints (`POST /api/v1/work/agent-message` / pipeline SSE).
5. **Adding Features**:
   - Create the domain API module under `renderer/src/<domain>/<feature>.ts`.
   - Add corresponding action(s) to `useAppStore.ts`.
   - Mount UI components in the appropriate domain folder.

---

## Common Commands

```bash
# Start Vite development server & Electron window
npm run dev

# Run Vitest test suite
npm test

# Build application for distribution
npm run build
```
