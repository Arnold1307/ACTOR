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
[{
  "id": "uuid", "email": "...", "username": "...",
  "role": "USER|TEAM_ADMIN|ADMIN",
  "teamRole": "MEMBER|PRODUCT_OWNER|SCRUM_MASTER|DEVELOPER|BUSINESS_ANALYST"
}]
```

### `POST /teams/{teamId}/members`
```json
{ "userId": "uuid" }
```
New member is assigned `teamRole: MEMBER` by default.

### `PATCH /teams/{teamId}/members/{userId}/role` (TEAM_ADMIN only)
Assign a per-team Scrum role to a member.
```json
{ "teamRole": "SCRUM_MASTER" }
```
**Response:** `TeamMemberDto`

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
**Note:** Use `POST .../complete` instead of this for completing a sprint (generates retro doc).

### `POST /teams/{teamId}/sprints/{sprintId}/complete` (SCRUM_MASTER or TEAM_ADMIN)
Complete a sprint. Sets status to COMPLETED and auto-generates a Markdown retrospective document in the team's DocLib.
**Response:** `SprintCompletionResultDto`
```json
{
  "sprint": { ...SprintDto, "status": "COMPLETED" },
  "retroDocument": {
    "id": "uuid", "title": "Sprint Retrospektive: Sprint 3",
    "sourceType": "TEXT", ...
  }
}
```
**Retro document content** (Markdown):
- Sprint name, dates, goal
- Metrics table (total tasks, by column reached)
- Task list grouped by final column
- Team member list with teamRoles

### `GET /teams/{teamId}/sprints/{sprintId}/planning` (SCRUM_MASTER or TEAM_ADMIN)
Returns data for the sprint planning view after a sprint is completed.
**Response:** `SprintPlanningDto`
```json
{
  "completedSprintId": "uuid",
  "completedSprintName": "Sprint 3",
  "backlogTasks": [ ...TaskDto ],
  "suggestedTasks": [ ...TaskDto ]
}
```
`suggestedTasks` = tasks from the completed sprint that did NOT reach DEVOPS (unfinished, candidates for carry-over).

### `POST /teams/{teamId}/sprints/plan` (SCRUM_MASTER or TEAM_ADMIN)
Create the next sprint with SM-selected tasks in one operation.
```json
{
  "name": "Sprint 4",
  "goal": "Finish auth + start dashboard",
  "startDate": "2026-05-01",
  "endDate": "2026-05-14",
  "taskIds": ["uuid1", "uuid2", "uuid3"]
}
```
Backend creates the sprint, then moves each `taskId` from backlog into the new sprint.
**Response:** `SprintDto` (new sprint with tasks)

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

## Documents (DocLib — Team Knowledge Base)

All team members can read documents. Only TEAM_ADMIN or ADMIN can create, update, or delete.

### `GET /teams/{teamId}/documents`
Returns list without full content (content truncated to 200 chars for preview).
**Response:** `DocumentDto[]`
```json
[{
  "id": "uuid", "teamId": "uuid",
  "createdById": "uuid", "createdByUsername": "alice",
  "title": "Architecture Overview",
  "content": "First 200 chars...",
  "fileUrl": null,
  "sourceType": "TEXT",
  "createdAt": "...", "updatedAt": "..."
}]
```

### `GET /teams/{teamId}/documents/count`
**Response:** `3` (plain long)

### `GET /teams/{teamId}/documents/{documentId}`
Returns full document including complete content.
**Access:** All team members
**Response:** `DocumentDto` (full content)

### `POST /teams/{teamId}/documents` (TEAM_ADMIN or ADMIN)
Create text document (Markdown).
```json
{ "title": "My Doc", "content": "# Heading\n\nMarkdown content..." }
```
**Response:** `DocumentDto` (201 Created)
After creation: triggers RAG indexing (`EmbeddingSourceType.DOCUMENT`).

### `POST /teams/{teamId}/documents/upload` (TEAM_ADMIN or ADMIN)
Upload file (multipart/form-data). Allowed: PDF, TXT, MD, DOC, DOCX (max 20 MB).
**Form fields:** `title` (string), `file` (binary)
**Response:** `DocumentDto` (201 Created)
After upload: triggers RAG indexing of extracted text.

### `PUT /teams/{teamId}/documents/{documentId}` (TEAM_ADMIN or ADMIN)
Update title and/or content of a TEXT document. FILE documents cannot be updated (use delete + re-upload).
```json
{ "title": "Updated Title", "content": "# Updated\n\nNew content..." }
```
**Response:** `DocumentDto`
After update: re-indexes the embedding in RAG.

### `DELETE /teams/{teamId}/documents/{documentId}` (TEAM_ADMIN or ADMIN)
Deletes document and its embedding from `embedding_documents`.
**Response:** 204 No Content

---

## RAG

### `POST /rag/search`
```json
{ "query": "...", "teamId": "uuid", "limit": 5 }
```

### `POST /rag/reindex/{teamId}` (Admin)
