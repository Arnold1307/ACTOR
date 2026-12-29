# System Design

## Architecture Overview

```
┌─────────────────────────────────────────────────────┐
│  Electron App (frontend)                            │
│  ┌──────────────┐  ┌───────────────────────────┐    │
│  │ Main Process  │  │ Renderer Process          │    │
│  │ - BrowserWin  │  │ - React UI                │    │
│  │ - electron-   │  │ - Zustand Store           │    │
│  │   store       │  │ - axios API Client        │    │
│  │ - Claude CLI  │  │ - Tailwind CSS            │    │
│  │ - IPC Bridge  │  │                           │    │
│  └──────┬───────┘  └──────────┬────────────────┘    │
│         │ contextBridge       │ HTTP/JSON            │
└─────────┼─────────────────────┼──────────────────────┘
          │                     │
          │ (fallback only)     │ (primary path)
          │                     ▼
          │            ┌─────────────────┐
          │            │ Spring Boot API  │
          │            │ - REST/JSON      │
          │            │ - JWT Auth       │
          │            │ - Business Logic │
          │            └──┬──────┬───────┘
          │               │      │
          │               │      │
          ▼               ▼      ▼
    ┌──────────┐  ┌──────────┐ ┌──────────────┐
    │ Claude   │  │PostgreSQL│ │GitHub/GitLab │
    │ Code CLI │  │+pgvector │ │REST APIs     │
    │(local)   │  │          │ │              │
    └──────────┘  └──────────┘ └──────────────┘
                      ▲
                      │
              ┌───────┴───────┐
              │ Claude API    │
              │ (Anthropic)   │
              └───────────────┘
```

## Communication Paths

| From              | To                | Protocol        | Purpose                         |
|-------------------|-------------------|-----------------|---------------------------------|
| Renderer          | Main Process      | IPC (contextBridge) | Token access, CLI calls, window controls |
| Renderer          | Spring Boot       | HTTP/JSON + JWT | All data operations             |
| Main Process      | Claude Code CLI   | `spawn()`       | Fallback agent execution        |
| Spring Boot       | Claude API        | Anthropic SDK   | LLM calls + embeddings          |
| Spring Boot       | PostgreSQL        | JDBC/JPA        | Persistence + pgvector search   |
| Spring Boot       | GitHub/GitLab     | REST API        | VCS: branches, files, PRs       |
| Spring Boot       | OpenRouter        | REST API        | Embedding model                 |

## Electron Security Model

```
┌─ Main Process ──────────────────────────────┐
│  Full Node.js access                        │
│  electron-store (encrypted)                 │
│  - authToken (JWT)                          │
│  - backendUrl                               │
│  - user profile                             │
│  spawn() for CLI calls only                 │
└──────────────┬──────────────────────────────┘
               │ contextBridge (whitelisted API only)
┌──────────────▼──────────────────────────────┐
│  Renderer Process                           │
│  contextIsolation: true                     │
│  nodeIntegration: false                     │
│  sandbox: true                              │
│  No Node.js access                          │
│  Communicates via window.electron.*         │
└─────────────────────────────────────────────┘
```

**Why this matters:**
- Renderer is the attack surface (loads remote content, renders user input)
- Compromised renderer cannot access filesystem, env vars, or tokens
- JWT stored in main-process electron-store — renderer reads only via IPC
- `spawn()` passes args as array, no shell parsing — prevents injection

## Data Flow: Frontend → Backend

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

**Optimistic updates** short-circuit this for perceived speed:
- Store updates immediately before API call
- On API error → revert store to previous state
- Applies to: `moveTask`, `updateTask`, `assignTask`, `unassignTask`

## Frontend State Architecture

```
useAppStore (Zustand)
├── Auth State      user, teams, currentTeam
├── Sprint State    activeSprint (with embedded tasks)
├── Backlog State   backlogTasks[]
├── Team State      teamMembers[], agents[]
├── Connection State vcsConnections[], mcpConnections[]
├── UI State        initializing, loadingData, agentProcessing, coderProcessing, error, notes
└── Actions         login, logout, selectTeam, loadTeamData,
                    createTask, moveTask, assignTask,
                    sendAgentMessage, triggerCoderAction,
                    addVcsConnection, addMcpConnection, ...
```

## Color System

| Token            | Hex        | Usage              |
|------------------|------------|--------------------|
| `bg-bg-base`     | `#0d0f1a`  | App background     |
| `bg-bg-surface`  | `#151929`  | Cards, panels      |
| `bg-bg-elevated` | `#1e2235`  | Inputs, hover      |
| `text-accent`    | `#6366f1`  | Primary actions    |
| `status-green`   | `#22c55e`  | OK, online         |
| `status-yellow`  | `#eab308`  | Warning, away      |
| `status-red`     | `#ef4444`  | Error, offline     |

Each Kanban column has its own agent color (defined in `KANBAN_COLUMNS` in types/index.ts).

## Deployment

```
docker-compose.yml
├── postgres (pgvector/pgvector:pg16) — port 5432
└── backend (Spring Boot JAR)         — port 8080, profile: "backend"
```

Frontend runs natively as Electron app (not containerized).
Backend is a multi-stage Docker build: Maven build → JRE runtime.
