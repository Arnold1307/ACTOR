# REST API & DTO Contracts

Base path: `/api/v1`

## Auth

### `POST /auth/register`
**Request:**
```json
{ "email": "user@example.com", "password": "secret123", "username": "alice" }
```
**Response:** `AuthResponse`
```json
{ "token": "eyJ...", "user": { "id": "uuid", "email": "...", "username": "...", "role": "USER" } }
```

### `POST /auth/login`
**Request:**
```json
{ "email": "user@example.com", "password": "secret123" }
```
**Response:** `AuthResponse` (same as register)

### `POST /auth/logout`
**Request:** (authenticated)
**Response:** 200 OK — token added to blocklist

---

## Users

### `GET /users/me` (authenticated)
**Response:** `UserDto`
```json
{ "id": "uuid", "email": "...", "username": "...", "role": "USER|TEAM_ADMIN|ADMIN" }
```

### `PUT /users/me`
**Request:**
```json
{ "username": "new-name" }
```
**Response:** `UserDto`

### `GET /users/me/teams`
**Response:** `TeamDto[]`
```json
[{ "id": "uuid", "name": "Team Alpha" }]
```

---

## Teams

### `GET /teams`
All teams (Admin) or own teams (User).

### `POST /teams`
```json
{ "name": "Team Alpha" }
```

### `GET /teams/{teamId}`
### `PUT /teams/{teamId}` (Team-Admin)

### `GET /teams/{teamId}/members`
**Response:** `TeamMemberDto[]`
```json
[{ "id": "uuid", "email": "...", "username": "...", "role": "USER|TEAM_ADMIN|ADMIN" }]
```

### `POST /teams/{teamId}/members`
```json
{ "userId": "uuid" }
```

### `DELETE /teams/{teamId}/members/{userId}`

---

## Sprints

### `GET /teams/{teamId}/sprints`
### `POST /teams/{teamId}/sprints`
```json
{ "name": "Sprint 1", "goal": "...", "startDate": "2026-04-01", "endDate": "2026-04-14" }
```

### `GET /teams/{teamId}/sprints/active`
**Response:** `SprintDto`
```json
{
  "id": "uuid",
  "teamId": "uuid",
  "name": "Sprint 1",
  "goal": "...",
  "startDate": "2026-04-01",
  "endDate": "2026-04-14",
  "status": "ACTIVE",
  "tasks": [ ...TaskDto ]
}
```
**IMPORTANT:** `teamId` as string, NOT nested Team object.

### `GET /teams/{teamId}/sprints/{sprintId}`
### `PUT /teams/{teamId}/sprints/{sprintId}`
### `PATCH /teams/{teamId}/sprints/{sprintId}/status`
```json
{ "status": "ACTIVE" }
```
A `COMPLETED` sprint is final: changing its status or completing it again returns **409**.
Sets sprint active. Only one ACTIVE sprint allowed per team.

### `POST /teams/{teamId}/sprints/{sprintId}/tasks/{taskId}`
Move a backlog task into a sprint. Removes from backlog, assigns to sprint.
**Response:** `TaskDto` (updated task)

---

## Backlog

### `GET /teams/{teamId}/backlog`
### `POST /teams/{teamId}/backlog/tasks`
```json
{ "title": "...", "description": "...", "priority": "MEDIUM", "column": "REQUIREMENT_ENGINEER" }
```
Backend resolves backlog from teamId automatically.

---

## Tasks

### `POST /tasks` (Sprint tasks only)
```json
{ "title": "...", "description": "...", "priority": "MEDIUM", "column": "REQUIREMENT_ENGINEER", "sprintId": "uuid" }
```
A new task cannot start in `CODER` (**409**), because it has no design approval yet.

### `GET /tasks/{taskId}`
**Response:** `TaskDto`
```json
{
  "id": "uuid",
  "title": "...",
  "description": "...",
  "priority": "HIGH",
  "column": "CODER",
  "sprintId": "uuid",
  "backlogId": "uuid",
  "assigneeId": "uuid",
  "assigneeUsername": "alice",
  "selectedAgent": { ...AgentDto },
  "comments": [ ...TaskCommentDto ],
  "createdAt": "2026-04-24T10:00:00Z",
  "updatedAt": "2026-04-24T10:00:00Z"
}
```

### `PUT /tasks/{taskId}`
```json
{ "title": "...", "description": "...", "priority": "MEDIUM", "column": "CODER" }
```

### `DELETE /tasks/{taskId}`
### `PATCH /tasks/{taskId}/column`
```json
{ "column": "ARCHITECT" }
```
`column: "CODER"` needs a design approval (`POST /tasks/{taskId}/approve-design` or an ARCHITECT result); otherwise **409**. The same rule applies to `PUT /tasks/{taskId}`.

### `POST /tasks/{taskId}/approve-design`
No body needed. Records the design approval for the task. **Response:** `TaskDto`

### `PATCH /tasks/{taskId}/agent`
```json
{ "agentId": "uuid" }
```

### `PATCH /tasks/{taskId}/assign`
```json
{ "userId": "uuid" }
```

### `PATCH /tasks/{taskId}/unassign`
No body needed.

### `POST /tasks/{taskId}/comments`
```json
{ "content": "My comment" }
```
**Response:** `TaskCommentDto`
```json
{
  "id": "uuid",
  "taskId": "uuid",
  "content": "...",
  "authorType": "USER|AGENT",
  "authorUsername": "alice",
  "agentName": "Coder Agent",
  "agentRole": "CODER",
  "createdAt": "..."
}
```
**Rule:** Never return nested User/Agent objects — only scalar fields.

### `POST /tasks/{taskId}/agent-message`
```json
{ "userMessage": "Bitte analysiere die Anforderungen." }
```
`userMessage` is optional (can be null/empty).
**Response:** `TaskCommentDto` (authorType: AGENT)

### `POST /tasks/{taskId}/coder-action`
```json
{ "vcsConnectionId": "uuid", "branchName": "feature/..." }
```
Both fields optional.
**Response:** `CoderActionResultDto`
```json
{
  "branchName": "actor/task-uuid",
  "prUrl": "https://github.com/org/repo/pull/42",
  "message": "Branch erstellt und Code gepusht",
  "comment": { ...TaskCommentDto }
}
```

---

## Agents

### `GET /agents`
**Response:** `AgentDto[]`
```json
[{ "id": "uuid", "name": "Coder Agent", "role": "CODER", "description": "...", "model": "claude-sonnet-4-6", "isActive": true }]
```
**Note:** `systemPrompt` is NEVER returned to frontend.

### `GET /agents/{agentId}`
### `POST /agents` (Admin)
### `PUT /agents/{agentId}` (Admin)
### `DELETE /agents/{agentId}` (Admin — deactivates)

---

## VCS Connections

### `GET /teams/{teamId}/vcs`
**Response:** `VcsConnectionDto[]`
```json
[{ "id": "uuid", "teamId": "uuid", "provider": "GITHUB", "name": "Main Repo", "repoUrl": "https://github.com/org/repo", "defaultBranch": "main", "isActive": true }]
```
**Note:** `accessToken` is NEVER returned.

### `POST /teams/{teamId}/vcs`
```json
{ "provider": "GITHUB", "name": "Main Repo", "repoUrl": "...", "accessToken": "ghp_...", "defaultBranch": "main" }
```

### `PUT /teams/{teamId}/vcs/{connectionId}`
### `DELETE /teams/{teamId}/vcs/{connectionId}`
### `GET /teams/{teamId}/vcs/{connectionId}/test`
**Response:**
```json
{ "ok": true, "message": "Connection successful" }
```

---

## MCP Connections

### `GET /teams/{teamId}/mcp`
**Response:** `McpConnectionDto[]`
```json
[{ "id": "uuid", "teamId": "uuid", "provider": "GITHUB", "name": "My GitHub", "serverUrl": null, "isActive": true, "lastTestedAt": "2026-04-24T10:00:00Z", "lastTestOk": true }]
```
**Note:** `personalToken` is NEVER returned.

### `POST /teams/{teamId}/mcp`
```json
{ "provider": "GITHUB", "name": "My GitHub", "serverUrl": "...", "personalToken": "ghp_..." }
```
`serverUrl` only for CUSTOM provider.

### `DELETE /teams/{teamId}/mcp/{connectionId}`
### `GET /teams/{teamId}/mcp/{connectionId}/test`

---

## Messages (Team Chat)

### `GET /teams/{teamId}/messages`
Returns all messages ordered chronologically.
**Response:** `MessageDto[]`
```json
[{ "id": "uuid", "teamId": "uuid", "senderId": "uuid", "senderUsername": "alice", "content": "Hello!", "createdAt": "2026-04-25T10:00:00Z" }]
```

### `POST /teams/{teamId}/messages`
```json
{ "content": "Hello team!" }
```
**Response:** `MessageDto` (201 Created)

### `GET /teams/{teamId}/messages/unread-count`
**Response:** `{ "count": 3 }`

### `POST /teams/{teamId}/messages/mark-read`
Marks all messages in this team as read for the authenticated user.
**Response:** 200 OK

---

## Documents (Scoped Knowledge Base)

Scope values: `COMPANY | TEAM | GROUP | PERSONAL`
Permissions: TEAM scope → TEAM_ADMIN/ADMIN; others → any team member. PERSONAL docs only visible to creator.

### `GET /teams/{teamId}/documents`
Returns all docs visible to the authenticated user (PERSONAL filtered to own docs).
**Response:** `DocumentDto[]`
```json
[{
  "id": "uuid", "teamId": "uuid",
  "createdById": "uuid", "createdByUsername": "alice",
  "title": "Architecture Overview",
  "content": "...",
  "fileUrl": null,
  "sourceType": "TEXT",
  "scope": "TEAM",
  "groupName": null,
  "createdAt": "...", "updatedAt": "..."
}]
```

### `GET /teams/{teamId}/documents/count`
**Response:** `3` (plain long, total team count)

### `POST /teams/{teamId}/documents` (any member; TEAM scope requires TEAM_ADMIN)
```json
{ "title": "My Doc", "content": "Markdown...", "scope": "GROUP", "groupName": "Backend" }
```
`scope` defaults to `TEAM` if omitted. `groupName` is optional (GROUP scope only).
**Response:** `DocumentDto` (201 Created). Triggers RAG indexing.

### `POST /teams/{teamId}/documents/upload` (any member; TEAM scope requires TEAM_ADMIN)
Multipart/form-data. Allowed: PDF, TXT, MD, DOC, DOCX (max 20 MB).
**Form fields:** `title`, `scope` (default `TEAM`), `groupName` (optional), `file`
**Response:** `DocumentDto` (201 Created). Triggers RAG indexing.

### `PUT /teams/{teamId}/documents/{documentId}`
Edit permission: TEAM_ADMIN for TEAM docs; owner for PERSONAL; any member for others.
TEXT only — FILE docs cannot be updated.
**Response:** `DocumentDto`

### `DELETE /teams/{teamId}/documents/{documentId}`
Same permission rules as PUT.
**Response:** 204 No Content

---

## RAG

### `POST /rag/search`
```json
{ "query": "...", "teamId": "uuid", "limit": 5 }
```

### `POST /rag/reindex/{teamId}` (Admin)
