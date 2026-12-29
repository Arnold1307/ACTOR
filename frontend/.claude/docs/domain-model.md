# Domain Model

## Entity Relationships

```
User ──────────────── Team          (N:M via user_team_membership + team_role)
Team ──────────────── Sprint        (1:N, one ACTIVE Sprint per Team)
Team ──────────────── Backlog       (1:1)
Team ──────────────── VcsConnection (1:N)
Team ──────────────── McpConnection (1:N)
Team ──────────────── Message       (1:N)
Team ──────────────── Document      (1:N)
Sprint ─────────────── Task         (1:N)
Backlog ─────────────── Task        (1:N, tasks without sprint)
Task ────────────────── TaskComment (1:N)
Task ────────────────── Agent       (N:1, selectedAgent)
Agent ──────────────── AgentRole    (1:1 Enum)
Message ────────────── MessageRead  (1:N, per user read receipts)
EmbeddingDocument ───── sourceId    (polymorphic: Task, Comment, Document)
```

---

## Entities

### User

| Field         | Type      | Description                   |
|---------------|-----------|-------------------------------|
| id            | UUID      | Primary Key                   |
| email         | String    | Unique, login identifier      |
| passwordHash  | String    | BCrypt strength 12            |
| username      | String    | Display name                  |
| role          | Enum      | USER, TEAM_ADMIN, ADMIN       |
| createdAt     | Instant   |                               |
| teams         | Set<Team> | ManyToMany                    |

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

**Constraint:** Only one ACTIVE sprint per team (DB unique index + service validation).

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
| title         | String         |                                                |
| description   | String         | Task description = userPrompt for LLM          |
| priority      | TaskPriority   | LOW, MEDIUM, HIGH, CRITICAL                    |
| column        | TaskColumn     | Current Kanban column / agent role             |
| sprint        | Sprint         | ManyToOne (null if in backlog)                 |
| backlog       | Backlog        | ManyToOne (null if in sprint)                  |
| assignee      | User           | ManyToOne (optional)                           |
| selectedAgent | Agent          | ManyToOne — which agent is currently active    |
| comments      | List<TaskComment> | OneToMany                                  |
| createdAt     | Instant        |                                                |
| updatedAt     | Instant        |                                                |

`TaskColumn` enum = `AgentRole`: REQUIREMENT_ENGINEER, ANALYST, RESEARCHER, ARCHITECT, CODER, TESTER, SECURITY_REVIEWER, DEVOPS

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

Seeded in `V2__seed_agents.sql`. Managed via Admin API.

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
| AgentRole/TaskColumn| REQUIREMENT_ENGINEER, ANALYST, RESEARCHER, ARCHITECT, CODER, TESTER, SECURITY_REVIEWER, DEVOPS |
| TaskPriority        | LOW, MEDIUM, HIGH, CRITICAL                                  |
| SprintStatus        | PLANNED, ACTIVE, COMPLETED                                   |
| CommentAuthorType   | USER, AGENT                                                  |
| UserRole            | USER, TEAM_ADMIN, ADMIN (global system role)                 |
| TeamRole            | MEMBER, PRODUCT_OWNER, SCRUM_MASTER, DEVELOPER, BUSINESS_ANALYST (per-team role) |
| VcsProvider         | GITHUB, GITLAB, BITBUCKET                                    |
| McpProvider         | GITHUB, GITLAB, JIRA, CUSTOM                                 |
| EmbeddingSourceType | TASK, COMMENT, DOCUMENT                                      |
| DocumentSourceType  | TEXT, FILE                                                   |
| DocumentScope       | COMPANY, TEAM, GROUP, PERSONAL                               |

### TeamRole — Per-Team Scrum Roles

Each user has exactly one `TeamRole` per team (stored in `user_team_membership.team_role`). This is independent of the global `UserRole`.

| TeamRole          | Description                                                   |
|-------------------|---------------------------------------------------------------|
| MEMBER            | Default — regular team member, no special permissions         |
| PRODUCT_OWNER     | Manages backlog prioritization                                |
| SCRUM_MASTER      | Completes sprints, runs sprint planning, selects next tasks   |
| DEVELOPER         | Implements tasks (Coder column focus)                         |
| BUSINESS_ANALYST  | Handles requirements and analysis columns                     |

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

## Document (TeamDocument in frontend types)

| Field      | Type               | Description                               |
|------------|--------------------|-------------------------------------------|
| id         | string (UUID)      |                                           |
| teamId     | string             |                                           |
| createdById| string?            |                                           |
| createdByUsername | string?     |                                           |
| title      | string             | max 255                                   |
| content    | string?            | For TEXT type documents                   |
| fileUrl    | string?            | For FILE type uploads                     |
| sourceType | DocumentSourceType | 'TEXT' \| 'FILE'                          |
| scope      | DocumentScope      | 'COMPANY' \| 'TEAM' \| 'GROUP' \| 'PERSONAL' |
| groupName  | string?            | Optional tag for GROUP scope              |
| createdAt  | string (ISO)       |                                           |
| updatedAt  | string (ISO)       |                                           |

**Scope permissions:** TEAM → TEAM_ADMIN/ADMIN only; others → any member; PERSONAL → creator only.
FILE documents cannot be updated — use delete + re-upload.
All documents are indexed in RAG (`EmbeddingSourceType.DOCUMENT`) for agent context enrichment.

All enum values are UPPERCASE in both backend and frontend types.

---

## Agent Definitions

Seeded in `V2__seed_agents.sql`:

| AgentRole             | Name                  | Purpose                                         |
|-----------------------|-----------------------|-------------------------------------------------|
| REQUIREMENT_ENGINEER  | Requirements Engineer | Analyze requirements, write user stories        |
| ANALYST               | Business Analyst      | Technical analysis, feasibility checks          |
| RESEARCHER            | Researcher            | Research technologies, compare options           |
| ARCHITECT             | Solution Architect    | Design architecture, write ADRs                 |
| CODER                 | Coder                 | Generate code, create branches, push PRs        |
| TESTER                | Tester                | Generate test cases, test plans                 |
| SECURITY_REVIEWER     | Security Reviewer     | Security analysis, OWASP checks                 |
| DEVOPS                | DevOps Engineer       | CI/CD, deployment, infrastructure               |

`selectedAgent` auto-sets to the agent matching the current column when a task moves, but can be manually overridden via `PATCH /tasks/{id}/agent`.
