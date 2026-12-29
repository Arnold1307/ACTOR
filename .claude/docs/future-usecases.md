# Future Use Cases & Planned Features

This document captures use cases and features that are architecturally desirable but not yet planned for implementation. Use this as a product backlog for long-term direction.

---

## FUC-1: Real-Time Collaboration (WebSocket)

**Goal:** Multiple team members see board changes instantly without page refresh.

**Current behavior:** Board state updates only on page reload or manual action. Two users editing simultaneously may overwrite each other.

**Planned approach:**
- Spring WebSocket (STOMP) for push notifications
- Events: task moved, task created, task updated, comment added, user joined
- Frontend subscribes to team-specific topic (`/topic/team/{teamId}`)
- Zustand store receives WebSocket events and patches state

**Impact:** High — eliminates need for manual refresh, prevents conflicting edits.

---

## FUC-2: Streaming LLM Responses

**Goal:** Show agent output word-by-word as it generates, like ChatGPT.

**Current behavior:** Agent button shows spinner until the full LLM response is ready (can be 30–60 seconds).

**Planned approach:**
- Anthropic SDK streaming mode (`stream: true`)
- Backend SSE (Server-Sent Events) endpoint: `GET /tasks/{id}/agent-stream`
- Frontend: EventSource API, append tokens to comment in real time
- Comment saved only after stream completes

**Impact:** Medium — dramatically improves perceived performance for long responses.

---

## FUC-3: Multi-Step Agent Chains (Autonomous Pipeline)

**Goal:** User triggers one action and the task automatically progresses through all 8 agent columns, accumulating analysis at each step.

**Current behavior:** User manually moves task and manually triggers each agent.

**Planned approach:**
- New endpoint: `POST /tasks/{id}/run-pipeline`
- Backend: async pipeline execution, task moves column by column
- Each agent's output feeds into the next agent's context
- Frontend: progress indicator, live column highlighting
- User can pause/resume/cancel

**Impact:** Very high — this is ACTOR's core differentiator if fully automated.

---

## FUC-4: GitHub / GitLab OAuth Login

**Goal:** Sign in with GitHub or GitLab account instead of email/password.

**Current behavior:** Email + password registration only.

**Planned approach:**
- Spring Security OAuth2 Client
- Frontend Electron OAuth flow (open external browser → capture redirect)
- Map OAuth user to internal User entity, issue JWT
- Link OAuth identity to existing account

**Impact:** Medium — lowers onboarding friction significantly.

---

## FUC-5: AI-Powered Sprint Planning

**Goal:** Agent analyzes backlog and suggests optimal sprint composition based on capacity, priority, and dependencies.

**Planned approach:**
- New agent role: `SPRINT_PLANNER`
- Endpoint: `POST /teams/{id}/sprints/plan-suggestion`
- Agent receives backlog summary + team capacity + sprint goal
- Returns ranked task list with effort estimates and dependency graph
- User accepts/rejects suggestion

**Impact:** High — directly replaces a common time-consuming meeting.

---

## FUC-6: Code Review Agent

**Goal:** Agent reviews open PRs from connected VCS and posts inline comments.

**Planned approach:**
- New agent role: `CODE_REVIEWER`
- Endpoint: `POST /tasks/{id}/review-pr { prUrl }`
- Fetch PR diff via VCS API
- Agent analyzes diff for: correctness, style, security, performance
- Post review comments back to GitHub/GitLab PR via API
- Save review summary as TaskComment

**Impact:** High — closes the loop between code generation and review.

---

## FUC-7: Agent Memory / Long-Term Context

**Goal:** Agents remember past decisions made for the same project, not just similar task content.

**Current behavior:** RAG retrieves semantically similar documents but has no explicit "memory" of past agent decisions per project area.

**Planned approach:**
- Dedicated `AgentMemory` table (team-scoped, role-scoped)
- Store key decisions, patterns, architectural choices
- Inject memory as persistent context block in every agent prompt
- Admin UI to view/edit/delete agent memories
- "Learn from this" button on agent comments

**Impact:** High — makes agents progressively smarter per team over time.

---

## FUC-8: Notification System

**Goal:** Push notifications for: agent completed, PR created, task assigned, message received.

**Planned approach:**
- Electron native notifications (`new Notification(...)`) via main process
- IPC bridge from renderer to main for notification triggers
- Backend WebSocket events consumed by Electron main process
- Notification settings per user (which events, do-not-disturb hours)

**Impact:** Medium — improves team responsiveness.

---

## FUC-9: Time Tracking & Velocity Metrics

**Goal:** Track time spent per task/column, calculate sprint velocity.

**Planned approach:**
- `TaskTimeEntry` table (task_id, user_id, start_at, end_at)
- Timer widget in TicketDetail modal (start/stop/lap)
- Sprint velocity chart on Dashboard (story points / time per column)
- Agent column time heatmap (where do tasks get stuck?)

**Impact:** Medium — enables data-driven process improvement.

---

## FUC-10: Team Templates & Playbooks

**Goal:** Pre-configure agent prompts and task templates for common project types (web app, microservice, data pipeline).

**Planned approach:**
- `Playbook` entity (team-scoped or global)
- Playbook = set of default agent system prompts + kanban config + starter tasks
- "Start from playbook" when creating a team or sprint
- Community playbook marketplace (future)

**Impact:** Low-medium — reduces setup time for new teams.

---

## FUC-11: Jira / Linear Import

**Goal:** Import existing tickets from Jira or Linear into ACTOR backlog.

**Planned approach:**
- Use existing MCP Connection (Jira/Custom tokens)
- Endpoint: `POST /teams/{id}/backlog/import { source: "JIRA", projectKey: "PROJ" }`
- Map Jira issue → Task (title, description, priority)
- User selects which issues to import

**Impact:** Medium — critical for teams adopting ACTOR alongside existing tools.

---

## FUC-12: Mobile Companion App

**Goal:** Read-only mobile view of sprint board and notifications.

**Planned approach:**
- React Native app using the same Spring Boot backend
- JWT auth via mobile OAuth or QR code pairing with desktop
- View-only Kanban, receive push notifications
- Approve agent actions from mobile

**Impact:** Low — nice to have, but ACTOR is inherently a desktop tool.

---

## FUC-13: Multi-Model Agent Support

**Goal:** Choose different LLM models per agent role (GPT-4o for Coder, Claude for Architect, Gemini for Research).

**Current behavior:** All agents use Claude via Anthropic API (model override per agent is already supported).

**Planned approach:**
- `LlmProvider` enum: ANTHROPIC, OPENAI, GOOGLE, OLLAMA
- Abstract `LlmClient` already supports this pattern
- `OpenAiLlmClient` implementation (partially planned)
- Per-agent model + provider selection in Admin UI
- Local model support via Ollama for air-gapped environments

**Impact:** Medium — reduces vendor lock-in, enables cost optimization.

---

## FUC-14: Audit Log

**Goal:** Track all significant actions (who moved which task, who ran which agent, who deleted a document) for compliance.

**Planned approach:**
- `AuditEvent` table (team_id, user_id, action, entity_type, entity_id, timestamp, details JSON)
- Spring AOP `@AfterReturning` on key service methods
- Admin view: filterable audit log with date range and user filter
- Retention policy (configurable, default 90 days)

**Impact:** Medium — required for enterprise/regulated environments.
