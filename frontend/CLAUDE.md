# Frontend — CLAUDE.md

Electron + React + TypeScript App. Siehe `.claude/docs/frontend.md` fuer Details.

## Tech

Electron 45, React 19.3, TypeScript 7, Vite 8 / electron-vite 6, Zustand 5, **Tailwind CSS 4** (`@tailwindcss/vite`), axios 1.9, @dnd-kit/sortable 10, react-router-dom v7, electron-store 12 (ESM)

**Tailwind v4 note:** No `tailwind.config.js`. Theme tokens defined in `index.css` via `@theme { ... }`. Plugin: `tailwindcss()` in `electron.vite.config.ts` renderer plugins.

## Structure (Domain-Driven Design)

```
frontend/src/
├── main/       index.ts (BrowserWindow, IPC), startup.ts, store.ts
├── preload/    index.ts (contextBridge)
└── renderer/src/
    ├── identity/       Login.tsx, Personal.tsx, auth.ts
    ├── team/           Settings.tsx, Onboarding.tsx, teams.ts
    ├── work/           Dashboard.tsx, Sprint.tsx, Backlog.tsx, TaskDetail.tsx,
    │                   KanbanBoard.tsx, TicketCard.tsx, TicketDetail.tsx,
    │                   tasks.ts, sprints.ts, backlog.ts, agents.ts
    ├── collaboration/  Messages.tsx, Documentation.tsx, messages.ts, documents.ts
    ├── integration/    Connectivity.tsx, vcs.ts, mcp.ts
    └── shared/
        ├── api/        client.ts (axios client)
        ├── components/ Layout, Titlebar, Sidebar, MonitoringWidget, AvatarUpload
        ├── store/      useAppStore.ts (Zustand)
        ├── types/      index.ts (domain types, backend-aligned)
        └── SetupScreen.tsx
```

## Auth

JWT in `electron-store` via `window.electron.getAuthToken/setAuthToken`. Axios interceptor reads token via IPC. 401 → clear token + reload.

## Key Rules

- API calls only via `useAppStore` actions — never directly in components
- Optimistic updates via `findTask()` + `patchTask()` helpers
- `runAgent()` is fallback only — production uses `POST /agent-message`
- New feature = new domain API file + store action + component in the matching domain folder

## IPC API (window.electron)

`checkDependencies`, `getUser/setUser/clearUser`, `getBackendUrl/setBackendUrl`, `getAuthToken/setAuthToken`, `minimize/maximize/close`, `runAgent`
