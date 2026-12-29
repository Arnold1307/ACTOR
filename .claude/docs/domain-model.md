# Domain Model

## Entity Relationships

```
User ──────────────── Team          (N:M via user_team_membership + team_role)
User ──────────────── UserAbsence   (1:N, user-scoped absence dates)
Team ──────────────── Sprint        (1:N, one ACTIVE Sprint per Team)
Team ──────────────── Backlog       (1:1)
Team ──────────────── VcsConnection (1:N)
Team ──────────────── McpConnection (1:N)
Team ──────────────── Message       (1:N)
Team ──────────────── Document      (1:N)
Team ──────────────── AgentChatMessage (1:N, per user — agent chat history)
Sprint ─────────────── Task         (1:N)
Backlog ─────────────── Task        (1:N, tasks without sprint)
Task ────────────────── TaskComment      (1:N)
Task ────────────────── TaskAgentResult (1:N, one per AgentRole — UNIQUE(task_id, agent_role))
Task ────────────────── AgentNotification (1:N, proactive agent messages to assignee)
Task ────────────────── Agent       (N:1, selectedAgent)
Task ────────────────── Document    (N:1, optional document reference)
Agent ──────────────── AgentRole    (1:1 Enum)
Message ────────────── MessageRead  (1:N, per user read receipts)
AgentChatMessage ────── User        (N:1 owner of the chat session)
AgentChatMessage ────── Team        (N:1)
AgentChatMessage ────── Task        (N:1 optional reference)
EmbeddingDocument ───── sourceId    (polymorphic: Task, Comment, Document)
```

---

## Entities

### User

| Field             | Type      | Description                          |
|-------------------|-----------|--------------------------------------|
| id                | UUID      | Primary Key                          |
| email             | String    | Unique, login identifier             |
| passwordHash      | String    | BCrypt strength 12                   |
| username          | String    | Display name (editable in Mein Profil) |
| role              | Enum      | USER, TEAM_ADMIN, ADMIN              |
| logoUrl           | String    | Avatar image path                    |
| openrouterApiKey  | String    | AES-256 encrypted, set by Admin      |
| llmModel          | String    | LLM model string, set by Admin       |
| llmBaseUrl        | String    | Base URL override, set by Admin      |
| createdAt         | Instant   |                                      |
| teams             | Set<Team> | ManyToMany                           |

### UserAbsence

Abwesenheitseinträge eines Users (Urlaub, Krankheit, etc.). User-scoped — kein Team-Bezug.

| Field      | Type      | Description                          |
|------------|-----------|--------------------------------------|
| id         | UUID      | Primary Key                          |
| userId     | UUID      | FK → users(id) ON DELETE CASCADE     |
| startDate  | LocalDate | Erster Abwesenheitstag (inclusive)   |
| endDate    | LocalDate | Letzter Abwesenheitstag (inclusive)  |
| reason     | String    | Optional, max 255 chars              |
| createdAt  | Instant   |                                      |

**Package:** `com.actor.identity.user`
**Repository:** `findByUserIdOrderByStartDateAsc(UUID userId)`
**Access:** Only the owning user — `DELETE` validates `absence.userId == auth.principal`

### Team

| Field           | Type                  | Description         |
|-----------------|-----------------------|---------------------|
| id              | UUID                  | Primary Key         |
| name            | String                | Team name           |
| createdAt       | Instant               |                     |
| members         | Set<User>             | ManyToMany          |
| sprints         | List<Sprint>          | OneToMany           |
| backlog         | Backlog               | OneToOne            |
| vcsConnections  | List<VcsConnection>   | OneToMany           |
| mcpConnections  | List<McpConnection>   | OneToMany           |

### Sprint

| Field      | Type          | Description                            |
|------------|---------------|----------------------------------------|
| id         | UUID          |                                        |
| team       | Team          | ManyToOne                              |
| name       | String        | e.g. "Sprint 1"                        |
| goal       | String        | Sprint goal (optional)                 |
| startDate  | LocalDate     |                                        |
| endDate    | LocalDate     |                                        |
| status     | SprintStatus  | PLANNED, ACTIVE, COMPLETED             |
| tasks      | List<Task>    | OneToMany                              |

**Constraint:** Only one ACTIVE sprint per team (DB unique index `uq_team_active_sprint` on `(team_id) WHERE status = 'ACTIVE'` + service validation).

**Lifecycle automation:** `SprintScheduler` runs hourly (`@Scheduled(cron = "0 0 * * * *")`):
- PLANNED → ACTIVE when `startDate <= today` (only if no ACTIVE sprint already exists for team)
- ACTIVE → COMPLETED when `endDate < today`; unfinished tasks (`column != FINISH`) moved to next PLANNED sprint or team backlog

### Backlog

| Field  | Type        | Description     |
|--------|-------------|-----------------|
| id     | UUID        |                 |
| team   | Team        | OneToOne        |
| tasks  | List<Task>  | OneToMany       |

### Task

| Field         | Type           | Description                                    |
|---------------|----------------|------------------------------------------------|
| id            | UUID           |                                                |
| title         | String         | Auto-generated from description if not provided |
| description   | String         | Required. Task description = userPrompt for LLM |
| priority      | TaskPriority   | LOW, MEDIUM, HIGH, CRITICAL (default: MEDIUM)  |
| column        | TaskColumn     | Current Kanban column / agent role             |
| sprint        | Sprint         | ManyToOne (null if in backlog)                 |
| backlog       | Backlog        | ManyToOne (null if in sprint)                  |
| assignee      | User           | ManyToOne (optional)                           |
| document      | Document       | ManyToOne (optional) — linked knowledge doc    |
| selectedAgent | Agent          | ManyToOne — which agent is currently active    |
| velocity      | Integer        | Optional. Planned story-point effort: 1, 2, 4, 8 |
| position      | Integer        | Optional. Sort order within sprint — set by `PATCH .../tasks/reorder`; null = end |
| comments      | List<TaskComment> | OneToMany                                  |
| createdAt     | Instant        |                                                |
| updatedAt     | Instant        |                                                |

`TaskColumn` = REQUIREMENT_ENGINEER, ANALYST, ARCHITECT, CODER, TESTER, AI_KNOWLEDGE_BASE, DEVOPS, **FINISH**

FINISH ist nur eine Kanban-Spalte — kein Agent, kein LLM-Aufruf. `selectedAgent` auto-select schlägt für FINISH fehl (kein AgentRole.FINISH-Agent seeded). `DtoMapper.toAgentRole(FINISH)` wirft `IllegalArgumentException`. Backend-Guard in `AgentMessageService` verhindert jeden LLM-Aufruf für FINISH-Tasks.

### TaskComment

| Field      | Type               | Description                               |
|------------|--------------------|-------------------------------------------|
| id         | UUID               |                                           |
| task       | Task               | ManyToOne                                 |
| content    | String (TEXT)      | Comment content / LLM response            |
| authorType | CommentAuthorType  | USER or AGENT                             |
| author     | User               | ManyToOne (null if authorType=AGENT)      |
| agent      | Agent              | ManyToOne (null if authorType=USER)       |
| createdAt  | Instant            |                                           |

### TaskAgentResult

One result block per task+agent-role combination. Upserted on each agent run.

**Package:** `com.actor.work.agent`
**Table:** `task_agent_results` — UNIQUE(task_id, agent_role)

| Field       | Type            | Description                                      |
|-------------|-----------------|--------------------------------------------------|
| id          | UUID            | Primary Key                                      |
| task        | Task            | ManyToOne FK → tasks(id) ON DELETE CASCADE       |
| agentRole   | AgentRole       | Which agent produced this result                 |
| resultType  | AgentResultType | TEXT, CODE_DIFF, DOC_CHANGES, PR_STATUS          |
| textContent | String (TEXT)   | For TEXT type — full markdown response           |
| metadata    | String (TEXT)   | JSON string — structured per resultType          |
| createdAt   | Instant         |                                                  |
| updatedAt   | Instant         |                                                  |

**metadata JSON per resultType:**
- `CODE_DIFF` → `{ status, vcsProvider, repoUrl, vcsConnectionId, branchName, branchUrl, prUrl, pushedAt, files: [{path, content, changeType}] }`
- `DOC_CHANGES` → `{ status, coderBranchName, pushedAt, docFiles: [{path, newContent, changeType}] }`
- `PR_STATUS` → `{ prUrl, prNumber, branchName, vcsProvider, prStatus, pipelineStatus, pipelineUrl, mergedAt, lastCheckedAt }`

### AgentNotification

Proactive notifications from agents to a task's assignee (pipeline failure, PR closed, etc.).

**Package:** `com.actor.work.agent`
**Table:** `agent_notifications`

| Field      | Type      | Description                                        |
|------------|-----------|----------------------------------------------------|
| id         | UUID      | Primary Key                                        |
| task       | Task      | ManyToOne — source task                            |
| targetUser | User      | ManyToOne — the task assignee at notification time |
| agentRole  | String    | AgentRole that triggered the notification          |
| message    | String    | Notification text                                  |
| read       | boolean   | Default false                                      |
| createdAt  | Instant   |                                                    |

### AgentChatMessage

Conversational chat messages between a user and the agent, scoped to a team.
Appears in the Agent-Chat panel (right side of Messages page) alongside `AgentNotification` entries.

**Package:** `com.actor.work.agent`
**Table:** `agent_chat_messages`

| Field            | Type    | Description                                              |
|------------------|---------|----------------------------------------------------------|
| id               | UUID    | Primary Key                                              |
| team             | Team    | ManyToOne — chat is team-scoped                          |
| user             | User    | ManyToOne — the user who owns this chat session          |
| content          | String  | Message text (user message or agent reply)               |
| fromAgent        | boolean | `true` = agent reply, `false` = user message             |
| referencedTaskId | UUID    | Optional FK → tasks(id) — set when user mentions a @Task |
| createdAt        | Instant |                                                          |

**Note:** The `GET /teams/{teamId}/agent-chat` endpoint merges `AgentChatMessage` rows (source=`CHAT`) with `AgentNotification` rows (source=`NOTIFICATION`) into a unified `AgentChatEntryDto[]` sorted by `createdAt`.

### Agent

| Field        | Type       | Description                                       |
|--------------|------------|---------------------------------------------------|
| id           | UUID       |                                                   |
| name         | String     | Display name, e.g. "Coder Agent"                  |
| role         | AgentRole  | Corresponding Kanban column                       |
| systemPrompt | String     | System prompt for LLM call                        |
| description  | String     | Short description for UI                          |
| model        | String     | e.g. "claude-sonnet-4-6" (overrides default)      |
| isActive     | boolean    |                                                   |

Seeded in `V2__seed_data.sql`. Managed via Admin API.

### VcsConnection

| Field         | Type        | Description                              |
|---------------|-------------|------------------------------------------|
| id            | UUID        |                                          |
| team          | Team        | ManyToOne                                |
| provider      | VcsProvider | GITHUB, GITLAB, BITBUCKET                |
| name          | String      | Display name, e.g. "Main Repo"           |
| repoUrl       | String      | Repository URL                           |
| accessToken   | String      | OAuth/PAT token (AES-256 encrypted)      |
| defaultBranch | String      | e.g. "main"                              |
| isActive      | boolean     |                                          |

### McpConnection

| Field          | Type        | Description                                    |
|----------------|-------------|------------------------------------------------|
| id             | UUID        |                                                |
| team           | Team        | ManyToOne                                      |
| provider       | McpProvider | GITHUB, GITLAB, JIRA, CUSTOM                   |
| name           | String      | Display name                                   |
| serverUrl      | String      | Optional — only for CUSTOM provider            |
| personalToken  | String      | AES-256 encrypted in DB                        |
| isActive       | boolean     |                                                |
| lastTestedAt   | Instant     | Nullable                                       |
| lastTestOk     | Boolean     | Nullable — result of last test                 |

### EmbeddingDocument

| Field      | Type         | Description                        |
|------------|--------------|------------------------------------|
| id         | UUID         |                                    |
| content    | String       | Indexed text content               |
| embedding  | vector(1536) | pgvector embedding                 |
| sourceType | Enum         | TASK, COMMENT, DOCUMENT            |
| sourceId   | UUID         | ID of source object                |
| teamId     | UUID         | For team-scoped RAG search         |
| createdAt  | Instant      |                                    |

---

## Enums

| Enum                | Values                                                       |
|---------------------|--------------------------------------------------------------|
| AgentResultType     | TEXT, CODE_DIFF, DOC_CHANGES, PR_STATUS                     |
| AgentRole           | REQUIREMENT_ENGINEER, ANALYST, ARCHITECT, CODER, TESTER, AI_KNOWLEDGE_BASE, DEVOPS, FINISH (FINISH: seeded but no LLM call — backend guard) |
| TaskColumn          | REQUIREMENT_ENGINEER, ANALYST, ARCHITECT, CODER, TESTER, AI_KNOWLEDGE_BASE, DEVOPS, FINISH |
| TaskPriority        | LOW, MEDIUM, HIGH, CRITICAL                                  |
| SprintStatus        | PLANNED, ACTIVE, COMPLETED                                   |
| CommentAuthorType   | USER, AGENT                                                  |
| UserRole            | USER, TEAM_ADMIN, ADMIN (global system role)                 |
| TeamRole            | MEMBER, PRODUCT_OWNER, SCRUM_MASTER, DEVELOPER, BUSINESS_ANALYST (per-team role) |
| VcsProvider         | GITHUB, GITLAB, BITBUCKET                                    |
| McpProvider         | GITHUB, GITLAB, JIRA, CUSTOM                                 |
| EmbeddingSourceType | TASK, COMMENT, DOCUMENT                                      |
| DocumentSourceType  | TEXT, FILE                                                   |
| DocumentScope       | COMPANY, TEAM, PERSONAL (GROUP: legacy, backend-only)        |

### TeamRole — Per-Team Scrum Roles

Each user has exactly one `TeamRole` per team (stored in `user_team_membership.team_role`). This is independent of the global `UserRole`.

| TeamRole          | Description                                                   |
|-------------------|---------------------------------------------------------------|
| MEMBER            | Default — regular team member, no special permissions         |
| PRODUCT_OWNER     | Manages backlog prioritization                                |
| SCRUM_MASTER      | Completes sprints, runs sprint planning, selects next tasks   |
| DEVELOPER         | Implements tasks (Coder column focus)                         |
| BUSINESS_ANALYST  | Handles requirements and analysis columns                     |

**Permissions by TeamRole:**
- Only `SCRUM_MASTER` (or `TEAM_ADMIN`) can: complete a sprint, create sprint via planning flow, trigger retro doc generation
- Only `PRODUCT_OWNER` (or `TEAM_ADMIN`) can: reorder backlog tasks by priority (future: drag-to-reprioritize)
- All roles can: view tasks, run agents, comment, assign tasks

**TeamMemberDto** (updated — now includes `teamRole`):
```json
{
  "id": "uuid",
  "email": "alice@example.com",
  "username": "alice",
  "role": "USER",
  "teamRole": "SCRUM_MASTER"
}
```

### SprintCompletionResultDto

Returned when a sprint is completed via `POST /sprints/{sprintId}/complete`:
```json
{
  "sprint": { ...SprintDto, "status": "COMPLETED" },
  "retroDocument": { ...DocumentDto }
}
```

### SprintPlanningDto

Returned by `GET /sprints/{sprintId}/planning`:
```json
{
  "completedSprintId": "uuid",
  "completedSprintName": "Sprint 3",
  "backlogTasks": [ ...TaskDto ],
  "suggestedTasks": [ ...TaskDto ]
}
```
`suggestedTasks` = tasks from the completed sprint that did **not** reach the DEVOPS column (unfinished work, candidates for carry-over).

---

## Message

| Field     | Type    | Description                              |
|-----------|---------|------------------------------------------|
| id        | UUID    |                                          |
| team      | Team    | ManyToOne                                |
| sender    | User    | ManyToOne (null if user deleted)         |
| content   | String  | Message text, max 2000 chars             |
| createdAt | Instant |                                          |

Read receipts tracked in `MessageRead` (composite PK: message_id + user_id).

## DirectMessage

Private messages between two team members, scoped to a team. Defined in `V1__init_schema.sql`.

| Field      | Type    | Description                              |
|------------|---------|------------------------------------------|
| id         | UUID    |                                          |
| team       | Team    | ManyToOne — scope to team context        |
| sender     | User    | ManyToOne                                |
| receiver   | User    | ManyToOne                                |
| content    | String  | Message text (TEXT column)               |
| createdAt  | Instant |                                          |

Indexes: `(team_id, sender_id)`, `(team_id, receiver_id)` for fast per-team conversation lookup.

**DTOs:**
- `DirectMessageDto` — flat fields: id, teamId, senderId, senderUsername, receiverId, receiverUsername, content, createdAt
- `DirectConversationDto` — partnerId, partnerUsername, lastMessage (DirectMessageDto)

## Document

| Field      | Type               | Description                               |
|------------|--------------------|-------------------------------------------|
| id         | UUID               |                                           |
| team       | Team               | ManyToOne                                 |
| createdBy  | User               | ManyToOne (null if user deleted)          |
| title      | String             | max 255                                   |
| content    | String (TEXT)      | For TEXT type documents                   |
| fileUrl    | String             | For FILE type uploads (/uploads/...)      |
| sourceType | DocumentSourceType | TEXT or FILE                              |
| scope      | DocumentScope      | COMPANY, TEAM, PERSONAL (GROUP exists in DB for legacy data, not offered in UI) |
| groupName  | String             | Legacy field for GROUP scope (max 100), unused in UI |
| createdAt  | Instant            |                                           |
| updatedAt  | Instant            |                                           |

**Scope visibility & permissions:**

| Scope    | Visibility          | Create / Edit / Delete              |
|----------|---------------------|-------------------------------------|
| COMPANY  | All team members    | Any team member                     |
| TEAM     | All team members    | TEAM_ADMIN or ADMIN only            |
| PERSONAL | Creator only        | Creator only                        |

GROUP scope is preserved in the DB enum for legacy data but is no longer offered in the UI.

File uploads: PDF, TXT, MD, DOC, DOCX (max 20 MB) via `POST /teams/{teamId}/documents/upload`.
FILE documents cannot be updated — use delete + re-upload.
All documents are indexed in RAG (`EmbeddingSourceType.DOCUMENT`) for agent context enrichment.
Sprint retrospective documents are always created with `scope = TEAM`.

All enum values are UPPERCASE in both backend and frontend types.

---

## Agent Definitions

Seeded in `V2__seed_data.sql` (10 agents — includes SPRINT_PLANNER and CODE_REVIEWER):

| AgentRole             | Name                  | Purpose                                                    |
|-----------------------|-----------------------|------------------------------------------------------------|
| REQUIREMENT_ENGINEER  | Requirements Engineer | User stories, acceptance criteria, NFRs                    |
| ANALYST               | Business Analyst      | Feasibility, risk register, technology research, estimation |
| ARCHITECT             | Solution Architect    | C4 architecture, ADRs, API contracts, data models          |
| CODER                 | Coder                 | Production-ready code, security hardening, test stubs      |
| TESTER                | Tester                | Unit/integration/e2e tests, security test cases            |
| AI_KNOWLEDGE_BASE     | AI Knowledge Base     | Extracts lasting knowledge as markdown documentation       |
| DEVOPS                | DevOps Engineer       | CI/CD pipelines, IaC, observability, runbooks              |
| FINISH                | Finish                | Completion summary — no LLM call (backend guard prevents it) |

`selectedAgent` auto-sets to the agent matching the current column when a task moves, but can be manually overridden via `PATCH /tasks/{id}/agent`. FINISH column has no real agent — `DtoMapper.toAgentRole(FINISH)` throws `IllegalArgumentException` and the backend guard in `AgentMessageService` blocks any LLM call.
