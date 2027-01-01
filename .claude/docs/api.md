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

### `GET /users/me/absences` (authenticated)
**Response:** `UserAbsenceDto[]` — sorted by startDate ascending
```json
[{ "id": "uuid", "startDate": "2026-05-01", "endDate": "2026-05-05", "reason": "Urlaub" }]
```

### `POST /users/me/absences` (authenticated)
**Request:**
```json
{ "startDate": "2026-05-01", "endDate": "2026-05-05", "reason": "Urlaub" }
```
- `startDate` and `endDate`: required (`@NotNull LocalDate`)
- `reason`: optional, max 255 chars
**Response:** `UserAbsenceDto`

### `DELETE /users/me/absences/{absenceId}` (authenticated)
Deletes own absence. Returns 403 if the absence belongs to another user.
**Response:** 204 No Content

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
**Date validation:** Returns 400 with one of these messages —
`"Startdatum darf nicht in der Vergangenheit liegen"` (start before today),
`"Enddatum muss nach dem Startdatum liegen"` (end <= start),
`"Sprint muss mindestens 3 Tage dauern"` (fewer than 3 days between start and end),
`"in diesem Zeitraum existiert schon ein Sprint"` (range touches or overlaps an existing
PLANNED/ACTIVE sprint; COMPLETED sprints are ignored).
The same rules run client-side before the request in `frontend/src/renderer/src/work/sprintValidation.ts`.
`PUT /teams/{teamId}/sprints/{sprintId}` (see below) validates with deliberately looser edit
rules, because a running or finished sprint must stay correctable: only
`"Enddatum muss nach dem Startdatum liegen"` and `"in diesem Zeitraum existiert schon ein Sprint"`
are checked there, and the sprint being edited is excluded from the overlap scan — every
extension would otherwise overlap itself. Past-start and minimum-duration are not enforced on edit.
No screen in the frontend calls this endpoint (as of 2026-10-22).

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
Manually sets sprint status. Only one ACTIVE sprint allowed per team.
**Note:** Sprint activation is now automatic — `SprintScheduler` activates PLANNED sprints hourly when `startDate <= today`. Use this endpoint only for manual overrides. Use `POST .../complete` (not this endpoint) to complete a sprint, as it generates the retro doc.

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
`suggestedTasks` = tasks from the completed sprint that did NOT reach FINISH (i.e., `column != FINISH` — unfinished work, candidates for carry-over).

### `POST /teams/{teamId}/sprints/plan` (SCRUM_MASTER or TEAM_ADMIN)
Create the next sprint with SM-selected tasks in one operation.
**Validation:** same date rules as `POST /teams/{teamId}/sprints` (see Sprints section) —
this endpoint accepted overlapping sprints before 2026-10-22.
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
**COMPLETED guard:** Returns 400 with message `"Tasks können nicht in einen abgeschlossenen Sprint verschoben werden"` if the target sprint has `status = COMPLETED`.
**Response:** `TaskDto` (updated task)

### `DELETE /teams/{teamId}/sprints/{sprintId}/tasks/{taskId}`
Move a sprint task back to the team backlog. Sets `task.sprint = null`, assigns to team backlog.
**Response:** `TaskDto` (updated task, now in backlog)

### `PATCH /teams/{teamId}/sprints/{sprintId}/tasks/reorder`
Persist the drag-drop order of tasks within a sprint. Sets `task.position = index` for each ID in the list.
**Auth:** team member
**Request:**
```json
{ "taskIds": ["uuid1", "uuid2", "uuid3"] }
```
**Response:** 204 No Content

---

## Backlog

### `GET /teams/{teamId}/backlog`
### `POST /teams/{teamId}/backlog/tasks`
```json
{ "description": "...", "title": "...", "priority": "MEDIUM", "column": "REQUIREMENT_ENGINEER", "documentId": "uuid", "velocity": 4 }
```
- `description` — **required**. Used as the user prompt for LLM agents.
- `title` — optional. If omitted, auto-generated from the first 60 chars of `description`.
- `priority` — optional, defaults to `MEDIUM`.
- `column` — optional, defaults to `REQUIREMENT_ENGINEER`. `CODER` is rejected with **409** (no design approval yet).
- `documentId` — optional UUID. Links the task to an existing team document.
- `velocity` — optional. Planned story-point effort: `1 | 2 | 4 | 8`.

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
  "documentId": "uuid",
  "documentTitle": "Architecture Overview",
  "velocity": 4,
  "selectedAgent": { ...AgentDto },
  "comments": [ ...TaskCommentDto ],
  "watchers": [ ...TaskWatcherDto ],
  "createdAt": "2026-04-24T10:00:00Z",
  "updatedAt": "2026-04-24T10:00:00Z"
}
```

### `PUT /tasks/{taskId}`
All fields optional (patch semantics):
```json
{
  "title": "...",
  "description": "...",
  "priority": "MEDIUM",
  "column": "CODER",
  "velocity": 4,
  "documentId": "uuid",
  "clearDocument": false
}
```
- `documentId` — link the task to a document by UUID
- `clearDocument: true` — remove the current document reference (takes precedence over `documentId`)
`velocity` — optional, `1 | 2 | 4 | 8`. Pass `null` to clear.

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
Synchronous (blocking) agent call. Used by the full-page `TaskDetail` view as fallback.
```json
{
  "userMessage": "Bitte analysiere die Anforderungen.",
  "documentIds": ["uuid1", "uuid2"]
}
```
- `userMessage`: optional free-text instruction
- `documentIds`: optional document UUIDs — injected as additional RAG context

**Response:** `TaskCommentDto` (authorType: AGENT)

### `POST /tasks/{taskId}/agent-stream`
**Primary agent endpoint.** Streams the LLM response as Server-Sent Events. Used by `TicketDetail.tsx`.

**Request:** same body as `agent-message`
**Response:** `text/event-stream`, timeout 120 s

SSE event types:
```
data: {"type":"token","content":"<text chunk>"}                                    ← one per LLM token
data: {"type":"done","comment":{...TaskCommentDto},"agentResult":{...TaskAgentResultDto}}  ← saved comment + agent result block
data: {"type":"error","message":"<reason>"}                                        ← on failure
```
**Note:** Use `fetch` (not `EventSource`) — needs POST + `Authorization` header.
**Note:** `agentResult` in the done event is `null` for CODER (CoderAgentService saves CODE_DIFF via a separate code path, not the stream path). All other agents (RE, Analyst, Architect, Tester) save TEXT results and include them in the done event.

---

## Agent Results

Per-agent result blocks — one row per task+role (upserted on re-run). Stored in `task_agent_results`.

### `GET /tasks/{taskId}/agent-results`
**Response:** `TaskAgentResultDto[]` — all results for this task across all roles.

### `GET /tasks/{taskId}/agent-result/{agentRole}`
**Response:** `TaskAgentResultDto` or 404 if no result yet.

**`TaskAgentResultDto`:**
```json
{
  "id": "uuid",
  "taskId": "uuid",
  "agentRole": "CODER",
  "resultType": "CODE_DIFF",
  "textContent": null,
  "metadata": {
    "status": "PENDING",
    "vcsProvider": "GITHUB",
    "repoUrl": "https://github.com/org/repo",
    "vcsConnectionId": "uuid",
    "branchName": null,
    "branchUrl": null,
    "prUrl": null,
    "pushedAt": null,
    "files": [
      { "path": "src/Main.java", "content": "...", "changeType": "ADDED" }
    ]
  },
  "createdAt": "2026-04-29T10:00:00Z",
  "updatedAt": "2026-04-29T10:00:00Z"
}
```

`resultType` values and corresponding `metadata` shapes:

| resultType | metadata shape | Used by |
|---|---|---|
| `TEXT` | `null` | RE, Analyst, Architect, Tester |
| `CODE_DIFF` | `CodeDiffMetadata` | Coder |
| `DOC_CHANGES` | `DocChangesMetadata` | AI Knowledge Base |
| `PR_STATUS` | `PrStatusMetadata` | DevOps |

**`CodeDiffMetadata`:** `{ status: PENDING|PUSHED, vcsProvider, repoUrl, vcsConnectionId?, branchName, branchUrl, prUrl, pushedAt, files: [{path, content, changeType}] }`

**`DocChangesMetadata`:** `{ status: PENDING|APPLIED_LOCAL|PUSHED, coderBranchName, pushedAt, docFiles: [{path, newContent, changeType}] }`

**`PrStatusMetadata`:** `{ prUrl, prNumber, branchName, vcsProvider, prStatus: OPEN|MERGED|CLOSED|ERROR, pipelineStatus: PENDING|RUNNING|SUCCESS|FAILED|null, pipelineUrl, mergedAt, lastCheckedAt }`

### `POST /tasks/{taskId}/agent-result/push-code`
Two-step Coder flow — Step 2: push the previously generated CODE_DIFF to VCS.
```json
{ "branchName": "feature/my-feature" }
```
`branchName` optional — defaults to `actor/task-{taskId}`.
**Response:** `PushCodeResultDto`
```json
{
  "branchName": "feature/my-feature",
  "branchUrl": "https://github.com/org/repo/tree/feature/my-feature",
  "provider": "GITHUB",
  "agentResult": { ...TaskAgentResultDto with status=PUSHED }
}
```

### `POST /tasks/{taskId}/agent-result/push-docs`
Push KB agent doc changes to VCS branch.
```json
{ "branchName": "feature/my-feature" }
```
`branchName` optional — fallback: Coder's branch name from CODE_DIFF result.
**Response:** `TaskAgentResultDto` (DOC_CHANGES with status=PUSHED)

### `POST /tasks/{taskId}/devops/create-pr`
Create a Pull Request from the Coder branch. Requires CODE_DIFF status=PUSHED.
No body. Auth: authenticated team member.
**Response:** `TaskAgentResultDto` (PR_STATUS, prStatus=OPEN)

### `GET /tasks/{taskId}/devops/pr-status`
**Response:** `TaskAgentResultDto` (PR_STATUS) or 404 if no PR created yet.

### `GET /tasks/{taskId}/feature-summary` (authenticated)
Gibt eine LLM-generierte Plain-English-Zusammenfassung des Entwicklungsfortschritts zurück.

**Response:** `FeatureSummaryDto`
```json
{
  "taskId": "uuid",
  "summary": "The authentication module has been designed and implemented...",
  "generatedAt": "2026-05-22T10:00:00Z"
}
```

---

## Agent Notifications

Proactive notifications from agents to the task assignee (e.g. pipeline failure, PR closed).

### `GET /agent-notifications`
Returns all notifications for the authenticated user, ordered by createdAt descending.
**Response:** `AgentNotificationDto[]`
```json
[{
  "id": "uuid",
  "taskId": "uuid",
  "taskTitle": "Implement Login Flow",
  "agentRole": "DEVOPS",
  "message": "Pipeline für PR #42 fehlgeschlagen",
  "read": false,
  "createdAt": "2026-04-29T10:00:00Z"
}]
```

### `GET /agent-notifications/unread-count`
**Response:** `3` (plain long)

### `POST /agent-notifications/{id}/mark-read`
**Response:** 200 OK

### `POST /agent-notifications/mark-all-read`
**Response:** 200 OK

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

### `GET /vcs/{connectionId}/branches` (authenticated)
Listet alle Branches der angegebenen VCS-Verbindung auf.
**Response:** `String[]`
```json
["main", "develop", "feature/my-branch"]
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

## Agent Chat

Direct conversational chat between a user and the agent, scoped to a team. The agent responds with RAG context. Also shows proactive `AgentNotification` messages in the same timeline.

### `GET /teams/{teamId}/agent-chat`
Returns the full chat history for the authenticated user — a merged, chronologically sorted list of user/agent chat messages and proactive agent notifications.
**Response:** `AgentChatEntryDto[]`
```json
[{
  "id": "uuid",
  "content": "Pipeline für PR #42 fehlgeschlagen",
  "fromAgent": true,
  "source": "NOTIFICATION",
  "agentRole": "DEVOPS",
  "taskId": "uuid",
  "taskTitle": "Implement Login Flow",
  "read": false,
  "createdAt": "2026-04-29T10:00:00Z"
}, {
  "id": "uuid",
  "content": "Was ist der Status des PRs?",
  "fromAgent": false,
  "source": "CHAT",
  "agentRole": null,
  "taskId": null,
  "taskTitle": null,
  "read": true,
  "createdAt": "2026-04-29T10:01:00Z"
}]
```

### `POST /teams/{teamId}/agent-chat/stream`
Send a message to the agent and receive a streaming response.
**Request:**
```json
{
  "content": "Erkläre mir den Fehler in @Architecture Overview",
  "documentIds": ["uuid1"],
  "taskId": "uuid"
}
```
- `documentIds`: optional — document IDs from `@doc` mentions
- `taskId`: optional — task ID from `@task` mention (adds task context to prompt)

**Response:** `text/event-stream`
```
data: {"type":"token","content":"<text chunk>"}
data: {"type":"done","entry":{...AgentChatEntryDto}}
data: {"type":"error","message":"<reason>"}
```

---

## Documents (DocLib — Knowledge Base)

Documents are organized into three scopes (COMPANY, TEAM, PERSONAL). The GROUP scope exists in the backend/DB for legacy data but is no longer offered in the UI.

### `GET /teams/{teamId}/documents`
Returns all documents visible to the authenticated user:
- COMPANY, TEAM documents → all team members see them
- PERSONAL documents → only the creator sees them

Content is truncated to 200 chars for preview.
**Response:** `DocumentDto[]`
```json
[{
  "id": "uuid", "teamId": "uuid",
  "createdById": "uuid", "createdByUsername": "alice",
  "title": "Architecture Overview",
  "content": "First 200 chars...",
  "fileUrl": null,
  "sourceType": "TEXT",
  "scope": "TEAM",
  "groupName": null,
  "createdAt": "...", "updatedAt": "..."
}]
```

### `GET /teams/{teamId}/documents/count`
**Response:** `3` (plain long, all documents in team)

### `GET /teams/{teamId}/documents/{documentId}`
Returns full document. PERSONAL documents are only accessible to their creator.
**Response:** `DocumentDto` (full content)

### `POST /teams/{teamId}/documents`
Create text document (Markdown). Auth: any team member (service validates TEAM scope requires TEAM_ADMIN).
```json
{
  "title": "My Doc",
  "content": "# Heading\n\nMarkdown content...",
  "scope": "TEAM"
}
```
- `scope`: `COMPANY | TEAM | PERSONAL` (default: `TEAM`)

**Response:** `DocumentDto` (201 Created)
After creation: triggers RAG indexing (`EmbeddingSourceType.DOCUMENT`).

### `POST /teams/{teamId}/documents/upload`
Upload file (multipart/form-data). Allowed: PDF, TXT, MD, MARKDOWN, DOC, DOCX (max 20 MB).
Auth: any team member (service validates scope permissions — PERSONAL requires no extra permission, TEAM requires TEAM_ADMIN or `can_upload_team`, COMPANY requires `can_upload_company`).
**Form fields:** `title` (string, required), `scope` (string, default `TEAM`), `folderPath` (string, optional), `file` (binary, required)
**Response:** `DocumentDto` (201 Created)

Content extraction after upload:
- Docling enabled (`DOCLING_ENABLED=true`): converts to Markdown via Docling service
- Fallback: reads bytes as UTF-8 if content-type contains `"text"` **or** filename ends with `.md`/`.markdown` (null content-type is handled gracefully — filename check runs independently)
- If no text can be extracted: document saved with null content, RAG indexed by title only

After upload: triggers async RAG indexing of extracted text (or title-only if no content).

### `PUT /teams/{teamId}/documents/{documentId}`
Update title and/or content of a TEXT document. FILE documents cannot be updated (use delete + re-upload).
Auth: TEAM_ADMIN/ADMIN for COMPANY and TEAM docs; owner for PERSONAL docs. Non-admins cannot edit COMPANY docs even if they created them (frontend enforces this via `canEdit` prop on `DocEditor`).
```json
{ "title": "Updated Title", "content": "# Updated\n\nNew content..." }
```
**Response:** `DocumentDto`
After update: re-indexes the embedding in RAG.

### `DELETE /teams/{teamId}/documents/{documentId}`
Deletes document and its embedding from `embedding_documents`.
Auth: same rules as update.
**Response:** 204 No Content

---

## RAG

### `POST /rag/search`
```json
{ "query": "...", "teamId": "uuid", "limit": 5 }
```

### `POST /rag/reindex/{teamId}` (Admin)
