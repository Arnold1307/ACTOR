# Use Cases & Workflows

## Primary Actors

| Actor        | Description                                               |
|--------------|-----------------------------------------------------------|
| Team Member  | Developer in a team — creates/edits tasks, runs agents    |
| Team Admin   | Manages team membership, VCS connections                  |
| Admin        | Manages agent definitions, system-wide settings           |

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
**Goal:** Create, move, assign tasks in active sprint Kanban board

### Create Task
1. User clicks "New Task" on Sprint page
2. Fills title, description, priority, column (defaults to REQUIREMENT_ENGINEER)
3. `POST /tasks` with `sprintId` → backend creates Task in active sprint
4. Frontend appends task to `activeSprint.tasks` in store

### Move Task (Drag & Drop)
1. User drags ticket from one column to another
2. **Optimistic update:** Store patches task's `column` immediately
3. `PATCH /tasks/{id}/column` sent to backend
4. On failure → revert to previous column, show error

### Assign Task
1. User selects team member from assignee dropdown in TicketDetail modal
2. **Optimistic update:** Store patches `assigneeId` + `assigneeUsername`
3. `PATCH /tasks/{id}/assign` with `{ userId }` sent
4. On failure → revert, show error

---

## UC-3: Run Agent on Task

**Actor:** Team Member
**Goal:** Get AI analysis/generation for a task

1. User opens TicketDetail modal, optionally types message to agent
2. Clicks "Agent ausfuehren"
3. Frontend: `POST /tasks/{id}/agent-message { userMessage? }`
4. Backend flow (see `agent-flows.md` for full detail):
   - Load task + selected agent
   - Build RAG context from similar documents
   - Assemble prompt (system + context + task + user message)
   - Call Claude API
   - Save response as TaskComment (authorType=AGENT)
5. Frontend appends new comment to task, displays in UI

**Key rule:** Agent calls always go through backend, never directly via `window.electron.runAgent()` (that's dev-only fallback).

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
**Goal:** Manage tasks not yet assigned to a sprint

1. User navigates to Backlog page
2. Creates tasks via `POST /teams/{id}/backlog/tasks` (no sprintId needed)
3. Backend resolves backlog automatically from teamId
4. Tasks displayed with priority filter
5. When sprint is planned, backlog tasks can be moved to sprint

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

This is the core value proposition — tasks flow through 8 agent columns:

```
REQUIREMENT_ENGINEER → ANALYST → RESEARCHER → ARCHITECT → CODER → TESTER → SECURITY_REVIEWER → DEVOPS
```

Each column maps to an agent role. When a task is dragged to a column:
1. Task's `column` field updates
2. `selectedAgent` auto-sets to the agent matching that role
3. User can run the agent → LLM generates analysis/output
4. Agent response saved as comment, displayed in task
5. User reviews output, decides to move task forward or iterate

**The Kanban board IS the agent pipeline.** Column = Agent = Processing step.
