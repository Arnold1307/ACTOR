# Superpowers Skill Board — Design Spec

| Field        | Value                                       |
|--------------|---------------------------------------------|
| Date         | 2026-05-20                                  |
| Author       | papplic.de@gmail.com                        |
| Status       | Draft — pending implementation              |
| Replaces     | Existing ACTOR agent-role Kanban            |
| Target user  | Tech-adjacent (PM, Designer) — non-developer but can read diffs and tolerate mild jargon |
| Project      | ACTOR (Electron + React frontend, Spring Boot backend, PostgreSQL + pgvector) |

## 1. Goal

Replace ACTOR's existing 8-column agent-role Kanban with a 5-stage Kanban whose columns are the [Superpowers](https://github.com/obra/superpowers) skills. A ticket represents one feature for one real software project. The user types an idea, the AI walks it through brainstorming → planning → building → review → finish, and ends with real code committed to the user's git repo (optionally pushed as a Pull Request via a configurable git-host MCP server).

## 2. Decisions made during brainstorming

| # | Question | Decision |
|---|----------|----------|
| 1 | Where does it live? | **Replaces** the existing ACTOR Kanban (hard cutover, no parallel boards). |
| 2 | What is a ticket? | **One feature for real software**. End state: working code on a feature branch in the user's git repo. |
| 3 | Who is the user? | **Tech-adjacent (PM/Designer)** — knows what a repo / branch / PR is but doesn't write code. Mild jargon OK. |
| 4 | Where does the AI work? | **One git repo per ACTOR project**. Project↔repo binding is set in project settings; every ticket on that project's board modifies that repo. |
| 5 | How many visible columns? | **5 visible stages** with plumbing skills hidden (using-git-worktrees, subagent-driven-development run inside transitions). |
| 6 | Board visual style | **Numbered stages, minimal** — `1 · Idea / 2 · Plan / 3 · Build / 4 · Review / 5 · Done`. Skill name as tooltip / subtitle in the ticket popup. |
| 7 | Ticket popup style | **Chat-style conversation** with structured AI messages (text, A/B/C choice, artifact preview, build progress). |
| 8 | Execution architecture | **C1 — Full provider abstraction**. All stages run through a pluggable `LlmProvider`. Backend owns all file/git execution. No Claude Code CLI subprocess. |
| 9 | LLM provider | **Pluggable with custom base URL**. Anthropic, OpenAI-compatible (OpenRouter, LiteLLM, vLLM, Together, Groq, …), Ollama. Per-project config. |
| 10 | Remote git operations | **Via a git-host MCP** (GitHub MCP, GitLab MCP, Bitbucket MCP, …) — chosen per project. Local git ops via JGit. |
| 11 | RAG | **Pluggable `RagProvider`** — pgvector default, HTTP, or MCP-backed. Implicit injection + explicit `rag_search` tool. |

## 3. Architecture

```
┌─ Frontend · Electron + React ────────────────────────────────────┐
│  SkillBoardPage · SkillTicketDetailModal · SkillConversation     │
│  ArtifactView · ProjectSettings (LLM/RAG/MCP)                    │
└────────────────────────────────────┬─────────────────────────────┘
                                     │ REST + SSE (existing patterns)
┌────────────────────────────────────▼─────────────────────────────┐
│  Backend · Spring Boot                                           │
│  ┌─ SkillOrchestrator (one impl per stage) ─────────────────┐    │
│  │  Brainstorm · Plan · Build · Review · Finish · Worktree  │    │
│  └──────────────┬───────────────────────────────────────────┘    │
│  SkillRegistry · ToolRegistry · WorktreeManager · ArtifactStore  │
└──────┬──────────────────────┬──────────────────────┬─────────────┘
       │                      │                      │
┌──────▼──────────┐ ┌─────────▼─────────┐ ┌──────────▼───────────┐
│  LlmProvider    │ │  ToolRegistry     │ │  RagProvider         │
│  (pluggable)    │ │  builtins ∪ MCP   │ │  (pluggable)         │
│  Anthropic /    │ │  ┌─ builtins ──┐  │ │  pgvector default /  │
│  OpenAI-compat /│ │  │ ask_user_   │  │ │  HTTP /              │
│  Ollama / …     │ │  │ choice,     │  │ │  MCP-backed          │
│  base_url cfg   │ │  │ write_file, │  │ └──────────────────────┘
└─────────────────┘ │  │ run_cmd,    │  │
                    │  │ git_*, …    │  │
                    │  └─────────────┘  │
                    │  ┌─ MCP tools ─┐  │
                    │  │ GitHub MCP, │  │
                    │  │ GitLab MCP, │  │
                    │  │ Sentry MCP… │  │
                    │  └─────────────┘  │
                    └───────────────────┘
```

Per LLM turn: `tools = builtIns(stage) ∪ McpToolExecutor.discover(project)`. Standard function-calling protocol. Each provider impl translates to its native API.

## 4. Data model (Flyway V9)

### Tables changed

**`projects` (extended)**

| Column                  | Type    | Notes                                                              |
|-------------------------|---------|--------------------------------------------------------------------|
| `repo_path`             | varchar | Absolute path to user's local git repo                             |
| `main_branch`           | varchar | Default `main`                                                     |
| `llm_provider_config`   | jsonb   | **Encrypted** `{ type, base_url, api_key, model, max_tokens }`     |
| `rag_provider_config`   | jsonb   | **Encrypted, nullable** (null = built-in pgvector)                 |

**`tasks` (restructured)**

| Column           | Type | Notes                                                                                                                                |
|------------------|------|--------------------------------------------------------------------------------------------------------------------------------------|
| `column_name`    | —    | **DROPPED**                                                                                                                          |
| `stage`          | enum | `IDEA, PLAN, BUILD, REVIEW, FINISH, ARCHIVED`. UI labels: `Idea / Plan / Build / Review / Done`; `ARCHIVED` hidden from active board. |
| `current_skill`  | enum | `BRAINSTORMING, USING_GIT_WORKTREES, WRITING_PLANS, SUBAGENT_DRIVEN_DEVELOPMENT, TEST_DRIVEN_DEVELOPMENT, REQUESTING_CODE_REVIEW, FINISHING_A_DEVELOPMENT_BRANCH` |
| `status`         | enum | `WAITING_USER, RUNNING, STAGE_COMPLETE, ERROR, PAUSED`                                                                               |
| `worktree_id`    | uuid | FK → `ticket_worktree`, nullable until worktree created                                                                              |

**`mcp_connections` (extended)**

| Column | Type | Notes                                  |
|--------|------|----------------------------------------|
| `role` | enum | `git_host \| rag \| general` (default `general`) |

### New tables

**`ticket_worktree`**

| Column | Type | Notes |
|--------|------|-------|
| `id` | uuid (PK) | |
| `ticket_id` | uuid (FK) | |
| `branch_name` | varchar | e.g. `feat/T-042-dark-mode` |
| `worktree_path` | varchar | Absolute path, e.g. `<repo>/.actor-worktrees/T-042/` |
| `status` | enum | `CREATED, ACTIVE, MERGED, DISCARDED` |
| `base_commit` | varchar | `main` HEAD at create time |
| `created_at, updated_at` | ts | |

**`ticket_conversation_message`**

| Column | Type | Notes |
|--------|------|-------|
| `id` | uuid (PK) | |
| `ticket_id` | uuid (FK) | |
| `stage` | enum | Scopes the message |
| `sequence_no` | int | Per (ticket, stage) |
| `sender` | enum | `USER, AI, SYSTEM` |
| `kind` | enum | `TEXT, QUESTION_CHOICE, ARTIFACT_REF, TOOL_CALL, TOOL_RESULT, BUILD_PROGRESS, STAGE_TRANSITION, ERROR` |
| `payload` | jsonb | Shape varies by kind |
| `token_usage` | jsonb (nullable) | Cost tracking |
| `created_at` | ts | |

**`ticket_artifact`**

| Column | Type | Notes |
|--------|------|-------|
| `id` | uuid (PK) | |
| `ticket_id` | uuid (FK) | |
| `stage` | enum | |
| `kind` | enum | `DESIGN_DOC, PLAN, CODE_DIFF, REVIEW_REPORT, FINISH_DECISION` |
| `file_path` | varchar (nullable) | Path in worktree where written, when applicable |
| `content_md` | text (nullable) | Markdown payload |
| `content_json` | jsonb (nullable) | Structured payload (e.g. review issues) |
| `approved_by_user_at` | ts (nullable) | |
| `version` | int default 1 | Increments if stage is re-run |
| `created_at, updated_at` | ts | |

### Migration mapping (one-time, V9)

| Old `column_name` | New `stage` |
|-------------------|-------------|
| REQUIREMENT_ENGINEER, ANALYST | IDEA |
| ARCHITECT | PLAN |
| CODER, TESTER | BUILD |
| DEVOPS, AI_KNOWLEDGE_BASE | REVIEW |
| FINISH | FINISH |

Existing `task_agent_results` rows imported into `ticket_artifact` by `AgentResultType` → `kind` best-effort. Old table archived. Projects with `repo_path = NULL` prompt the user to bind a repo on first board view.

## 5. Stage-by-stage flow

### Stage 1 — Idea (skill: `brainstorming`) · interactive

- **Entry**: user creates new ticket from "+" in column 1.
- **UI**: chat popup. Input box. AI responses appear as text bubbles; questions render as A/B/C buttons.
- **LLM**: system prompt = `brainstorming.md`. Tools: `ask_user_choice`, `write_artifact`, `complete_stage`, `rag_search`.
- **Artifact**: `DESIGN_DOC` written to `docs/superpowers/specs/<date>-<slug>.md` (in-memory until worktree exists; persisted on advance).
- **Advance**: user clicks "Looks right — advance" after AI calls `complete_stage`. Triggers hidden `using-git-worktrees` plumbing:
  - Backend creates branch `feat/T-<id>-<slug>` from `projects.main_branch`.
  - Backend creates worktree at `<repo>/.actor-worktrees/T-<id>/`.
  - Backend copies `DESIGN_DOC` into the worktree at `docs/superpowers/specs/...`.
  - Backend runs project setup script (`<repo>/scripts/setup.sh` if present, else skip).
  - Backend verifies clean test baseline (project-configured test command).
  - On success: `stage = PLAN`, `status = WAITING_USER`.
  - On failure: stay in `IDEA`, system message with cause (e.g. uncommitted changes, branch exists), "Continue anyway" override.

### Stage 2 — Plan (skill: `writing-plans`) · interactive

- **Entry**: worktree ready.
- **UI**: design.md visible (collapsible) above chat. User can refine or click "Generate plan".
- **LLM**: system prompt = `writing-plans.md` + design.md. Tools: `ask_user_choice`, `write_artifact`, `complete_stage`, `read_file`, `list_files`, `grep`, `rag_search`.
- **Artifact**: `PLAN` at `docs/superpowers/plans/<date>-<slug>-plan.md`. Bite-sized tasks (2–5 min each), with exact file paths and verification steps.
- **Advance**: user clicks "Start building".

### Stage 3 — Build (skills: `test-driven-development` + `subagent-driven-development`) · automated

- **Entry**: plan approved.
- **UI**: read-only progress view. Plan tasks as a checklist. Current task highlighted with RED / GREEN / REFACTOR badge. Test output collapsible. Per-commit diff click-through. Controls: Pause / Resume / Cancel.
- **LLM**: orchestrator iterates plan tasks. Per task, the LLM is given TDD instructions and these tools: `read_file`, `write_file`, `run_cmd`, `run_tests`, `git_commit`, `rag_search`. Loop: write failing test → run → see fail → write code → run → see pass → commit. Independent tasks may run as parallel subagents.
- **Artifact**: series of commits on the worktree branch + `CODE_DIFF` artifact (overall diff vs main).
- **Advance**: all tasks complete, all tests green → `stage = REVIEW`.
- **Concurrency**: per-project semaphore (max 1 active Build at a time per project to avoid worktree conflicts).
- **Resilience**: background `@Async` thread; closing popup does not cancel; SSE reconnects via DB replay.

### Stage 4 — Review (skill: `requesting-code-review`) · interactive (auto-generate, user gates)

- **Entry**: build complete, all tests green.
- **UI**: review report rendered grouped by severity (Critical / Major / Minor / Nice-to-have). Each issue: file:line, description, suggested fix. Actions: Approve / Send back to Build (with notes).
- **LLM**: system prompt = `requesting-code-review.md` + plan.md + diff. Tools: `read_file`, `write_artifact`, `complete_stage`, `rag_search`. Output is structured JSON.
- **Artifact**: `REVIEW_REPORT` (`content_json`).
- **Back-flow**: "Send back to Build" appends notes + unaddressed issues as system message in BUILD; ticket reverts to `stage = BUILD, status = WAITING_USER`. Commits accumulate on same branch. Capped at 5 round-trips per ticket; then `status = ERROR`.

### Stage 5 — Done (skill: `finishing-a-development-branch`) · user picks

- **Entry**: review approved.
- **UI**: preflight checklist (tests ✓, clean tree ✓, N commits ahead). Four option cards:
  - **Merge to main (local)** — backend JGit merge into main worktree.
  - **Open Pull Request** — calls git-host MCP `create_pull_request` with title from design.md + body summary of diff.
  - **Keep branch** — no action; archive ticket.
  - **Discard** — delete worktree + branch; archive ticket.
- **Artifact**: `FINISH_DECISION` (which option, PR URL if any). Ticket → `stage = ARCHIVED`.

### Cross-cutting

- Tickets move left → right only. Sole exception: Review → Build via explicit user "Send back".
- Each stage's conversation is scoped: message list filtered by `(ticket_id, stage)`. New stage = fresh chat; handoff context = prior artifacts.
- Closing the popup never cancels work. Stages run server-side; popup reconnects on re-open via SSE replay.
- On any LLM provider failure: stay in current stage, `status = ERROR`, retry button.

## 6. Frontend — components

### Pages

- `SkillBoardPage.tsx` — replaces `KanbanBoard.tsx`. 5 numbered columns.
- `SkillTicketDetailModal.tsx` — replaces `TicketDetail.tsx`. Chat popup.
- `NewTicketModal.tsx` — simple title + initial idea form, spawned from "+" in column 1.
- `ProjectSettingsPage.tsx` — extended with LLM, RAG, MCP, repo binding sections.

### Component tree

```
SkillBoardPage
├─ ProjectHeader            name · repo binding · settings link
├─ StagePipeline
│   ├─ StageColumn × 5
│   │   ├─ StageHeader      number · label · count
│   │   └─ TicketCard × N   title · status pill · mini progress bar 1-5
│   └─ NewTicketButton      column 1 only
└─ NotificationBell

SkillTicketDetailModal
├─ TicketHeader
│   ├─ TitleEditor          inline editable
│   ├─ StageDotsProgress    5 dots, current filled, past = check
│   └─ AdvanceButton        enabled iff status=STAGE_COMPLETE
├─ TicketSidebar (left)
│   ├─ CurrentSkillCard     skill name + plain-English desc + docs link
│   ├─ ArtifactsList        click → open ArtifactView
│   ├─ StagesList           click past stages → read-only view
│   └─ StatusIndicator      running / waiting / error / paused
└─ ConversationPane
    ├─ MessageList                 filtered by (ticket_id, stage)
    │   ├─ UserMessage
    │   ├─ AiTextBubble
    │   ├─ AiQuestionChoice         A/B/C buttons inline
    │   ├─ AiArtifactRef            preview card → opens ArtifactView
    │   ├─ AiToolCall               folded; expand for details
    │   ├─ AiBuildProgress          stage 3: task list + phase badge
    │   └─ SystemMessage            stage transition · error · advance
    └─ InputBar              mode varies by ticket.status:
         · TextInput         default — type to reply
         · ApproveBar        when AI called complete_stage
         · FinishOptionCards stage 5: Merge / PR / Keep / Discard
         · ErrorRetry        status=ERROR

ArtifactView (right-side drawer)
├─ DesignDocView             react-markdown + remark-gfm
├─ PlanView                  markdown w/ task checkboxes
├─ CodeDiffView              file tree + unified diff per file (react-diff-view)
├─ ReviewReportView          severity-grouped collapsibles
└─ FinishDecisionView        read-only record + PR link
```

### Project settings — new sections

- **RepoSettings** — `repo_path` (folder picker via IPC `dialog.showOpenDialog`), `main_branch`.
- **LlmProviderSettings** — provider type · base_url · api_key (masked) · model · max_tokens · TestConnection.
- **RagProviderSettings** — type (pgvector / http / mcp) · base_url · api_key · collection · top_k · TestConnection.
- **McpConnectionsList** — existing UI extended with `role` tag selector (`git_host` | `rag` | `general`).

### State & IPC

- Zustand store extensions: `conversations[ticketId-stage] → Message[]`, `artifacts[ticketId] → Artifact[]`, `currentTicket`.
- SSE subscription opens on popup open, closes on popup close. Server work continues regardless.
- JWT via existing IPC bridge → electron-store. Never in localStorage.
- File picker for `repo_path` uses main-process IPC (sandboxed renderer can't access fs).

### REST + SSE API (base `/api/v1`)

```
POST   /tickets                         create ticket (stage=IDEA)
GET    /tickets?projectId=…             board snapshot
GET    /tickets/{id}                    ticket + current artifacts
POST   /tickets/{id}/messages           user reply → kicks orchestrator
GET    /tickets/{id}/stream             SSE — live conversation events
POST   /tickets/{id}/advance            explicit advance (after STAGE_COMPLETE)
POST   /tickets/{id}/control            pause | resume | cancel | send-back-to-build
GET    /tickets/{id}/artifacts/{aid}    artifact content

PUT    /projects/{id}/llm-config        set/update LLM provider config
POST   /projects/{id}/llm-config/test   round-trip test
PUT    /projects/{id}/rag-config        set/update RAG provider config
GET    /projects/{id}/mcp-connections   list with role tags
POST   /projects/{id}/mcp-connections   add MCP with role
```

### SSE event types

```
{ type: "user_message",        message }
{ type: "ai_text_delta",       text }
{ type: "ai_message_complete", message }
{ type: "tool_call_started",   name, args }
{ type: "tool_call_completed", name, result }
{ type: "question_choice",     question, options[] }
{ type: "artifact_created",    artifact }
{ type: "build_progress",      task, phase: RED|GREEN|REFACTOR, log }
{ type: "stage_complete" }
{ type: "stage_transition",    from, to }
{ type: "error",               code, message, retriable }
```

## 7. Backend — orchestrator pattern

### Core interfaces

```java
interface SkillOrchestrator {
    SkillStage stage();
    String skillName();
    void onUserMessage(Ticket ticket, String text, SseEmitter emitter);
    StageTransition onAdvance(Ticket ticket);
    void onControl(Ticket ticket, ControlAction action);   // pause / resume / cancel / send-back
}

interface LlmProvider {
    String name();
    Stream<LlmEvent> streamChat(List<Message> history, String systemPrompt,
                                List<Tool> tools, ProviderConfig config);
}

interface RagProvider {
    List<RagChunk> search(String query, int topK, ProjectContext ctx);
}

interface Tool {
    String name();
    JsonSchema parametersSchema();
    Object execute(JsonNode args, ToolContext ctx);
}
```

### Registries (Spring singletons)

- **SkillRegistry** — loads `resources/skills/*.md` at `@PostConstruct`. `load(name)` returns the body.
- **ToolRegistry** — `toolsFor(ticket, stage)` returns `builtIns(stage) ∪ McpToolExecutor.discover(project)`. Stage controls which built-ins are exposed (e.g. `git_push` only in stage 5).
- **LlmProviderRegistry** — picks impl by `project.llm_provider_config.type`.
- **RagProviderRegistry** — picks impl by `project.rag_provider_config.type` (`pgvector` default).
- **OrchestratorRegistry** — picks impl by `ticket.stage`.

### Turn loop (handleUserMessage)

```
conversations.append(USER, TEXT, userText)
emitter.send(userMessage)
ticket.status = RUNNING

skillBody = skillRegistry.load(stage.skillName)
history   = conversations.history(ticket.id, ticket.stage)
ragCtx    = ragProvider.search(userText, topK=5, projectCtx)
system    = PromptBuilder.compose(skillBody, ragCtx, projectMeta, priorArtifacts)
tools     = toolRegistry.toolsFor(ticket, stage)

for event in llmProvider.streamChat(history, system, tools, projectConfig):
    switch event:
        TextDelta(t)            → emitter.send(textDelta)
        ToolCallStarted(n,args) → emitter.send(toolCallStarted)
        ToolCallResult(n,args):
            res = executeTool(n, args, toolCtx)        # may dispatch to MCP
            emitter.send(toolCallCompleted(res))

            if n == "ask_user_choice":
                conversations.append(AI, QUESTION_CHOICE, {q, options})
                ticket.status = WAITING_USER
                return                                  # exit; await next user msg

            if n == "write_artifact":
                artifactStore.save(ticket, kind, content)
                emitter.send(artifactCreated)

            if n == "complete_stage":
                ticket.status = STAGE_COMPLETE
                emitter.send(stageComplete)
                return

            # otherwise: feed tool_result back; LLM continues
        Stop                    → ticket.status = WAITING_USER ; return
        Error(e)                → backoff & retry (3x) ; else status=ERROR
```

### Background execution & SSE reconnect

Build runs in a dedicated `@Async` thread pool, decoupled from any HTTP connection. Per-ticket event bus (in-memory `Sinks.Many<Event>`) holds the live stream. SSE emitter subscribes on popup open, unsubscribes on close — server work continues regardless. On popup re-open: replay the last N events from `ticket_conversation_message` to rebuild context, then re-subscribe to the live sink.

### Concurrency & isolation

- Per-project semaphore: max 1 BUILD at a time.
- Per-ticket optimistic lock on stage transition.
- LLM rate limit: token-bucket per project (configurable in `llm_provider_config`).
- Worktree path isolation: each ticket's worktree is its own directory; tools reject paths outside.

### Error handling

| Failure | Handling |
|---------|----------|
| LLM 5xx / rate-limit | Exponential backoff 3×; then `status=ERROR` + retry button |
| Tool execution error | Returned to LLM as `tool_result { error: … }`; LLM decides next step |
| Worktree create fails | Stay in IDEA, system message with cause |
| Build test failure | Per TDD skill loop; 3 consecutive task failures → `status=ERROR` + pause |
| Review→Build loop | Capped at 5 round-trips; then `status=ERROR` |
| MCP down | Tool marked unavailable in registry; LLM informed; orchestrator never crashes |

## 8. Security

Kept from existing CLAUDE.md rules:

- `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`.
- JWT stored in electron-store via IPC; never localStorage.
- DTOs only (no JPA entity serialization).
- `spawn()` only; never `exec()` with string interpolation.
- SLF4J only.

New surface:

- **Credential storage** — `projects.llm_provider_config`, `projects.rag_provider_config`, `mcp_connections.config` all encrypted at rest (AES-GCM, key from `ACTOR_DB_ENCRYPTION_KEY` env). Decrypted only in registry lookup. Masked in API responses (last 4 chars).
- **Worktree path containment** — `run_cmd` and `write_file` reject any path that doesn't resolve under `<repo>/.actor-worktrees/T-<id>/`. Implementation: `Path.toRealPath()` + `startsWith` check.
- **Optional shell sandbox** — `WORKTREE_DOCKER_IMAGE` env var, when set, runs `run_cmd` inside a container. Off for MVP; recommended for production deployments.
- **RBAC** — `ADMIN`: bind repo, set LLM/RAG/MCP, manage members. `PO + MEMBER`: create / advance tickets, configure MCPs. `VIEWER`: read-only.
- **Rate limits** — keep existing per-user limits on agent endpoints; extend to SSE connect rate (max N open streams per user).
- **Secret scrubber** — log middleware redacts `api_key`/`token`/`password` patterns.
- **Audit log** — every LLM call, every tool call, every git op recorded in existing `audit_events` table with `ticket_id`, `user_id`, `stage`, `action`, `metadata`.

## 9. Testing strategy

- **Unit (backend)** — each `SkillOrchestrator` impl with mocked `LlmProvider` driving scripted tool-call sequences. Assert: messages persisted, artifacts saved, status transitions, SSE events emitted. WorktreeManager against tmp git repo. ToolRegistry merge correctness. Encryption round-trip for `llm_provider_config`.
- **Provider contract tests** — cassette-style fixtures per provider. Same scripted input → equivalent tool-call output across Anthropic and OpenAI-compatible impls.
- **Integration (Spring + Postgres testcontainers)** — full ticket lifecycle IDEA → FINISH driven by mocked LLM. Concurrency: 2 builds queued. SSE reconnect after emitter drop.
- **Frontend (Vitest + RTL)** — per message variant. `SkillBoardPage` snapshot. Mocked SSE via `EventSourcePolyfill` mock.
- **E2E (Playwright + Electron)** — create project → bind fixture repo → ticket "Add dark mode toggle" → walk all 5 stages → PR opens via mocked git-host MCP.
- **Manual acceptance** — real Anthropic + real OpenRouter (e.g., to a Llama or GPT-4 model) against a small fixture repo. Confirms provider portability and skill prompts work across providers.

## 10. Rollout — milestones

| # | Duration | Scope |
|---|----------|-------|
| **M1** | ~1 week | Flyway V9 migration · `LlmProvider` / `RagProvider` interfaces · OpenAI-compat impl · `ProjectSettings` LLM/RAG UI · `test-connection` endpoint. Old board continues working. |
| **M2** | ~1.5 weeks | `SkillRegistry` · `ToolRegistry` (built-ins + MCP merge) · `BrainstormOrchestrator` · `PlanOrchestrator` · `SkillBoardPage` · new ticket popup. Stages 1+2 functional. |
| **M3** | ~2 weeks | `WorktreeManager` · `BuildOrchestrator` (TDD + subagent) · `build_progress` SSE events · pause/resume/cancel · per-project semaphore. |
| **M4** | ~1 week | `ReviewOrchestrator` · `FinishOrchestrator` · git-host MCP integration · send-back-to-Build flow. |
| **M5** | ~1 week | Audit log · secret scrubber · rate limits · E2E suite · optional Docker `run_cmd` sandbox · user docs. |

Total: ~6–7 weeks for one focused engineer. Each milestone is shippable (board never broken between M1 and M5).

## 11. Out of scope (for this spec)

- Multi-repo per project (one project = one repo, by decision #4).
- Mobile UI.
- Real-time collaboration on a single ticket (multi-cursor on chat). Last-write-wins is acceptable for MVP.
- Auto-merging without user action (always user-gated at Finish).
- Cost dashboards (token usage is captured per-message; UI for it is a later iteration).
- Skill authoring UI (skills are markdown files loaded at boot; editing them is dev-time).

## 12. Open questions / risks

| # | Topic | Note |
|---|-------|------|
| Q1 | Skill prompt portability across providers | Anthropic-style XML-tagged prompts may need rewrite for OpenAI-compat. Contract test catches; may need provider-specific prompt templating. |
| Q2 | Long-context support for Plan/Build | Plan files can grow large for complex features. Decide context budgeting: do we summarize prior turns, or always send full history? Recommend: full history within budget; otherwise summarize completed tasks. |
| Q3 | `run_cmd` security in shared deployments | Off-by-default Docker sandbox may not be strong enough for multi-tenant. If ACTOR is ever hosted: require Docker mode and per-tenant Docker socket isolation. |
| Q4 | MCP server installation UX | Adding GitHub MCP is technical. May need a "one-click MCP install" later. Not blocking. |
| Q5 | What if user wants to skip a stage? | E.g. trivial fix doesn't need formal Plan. Future: "Fast lane" mode that collapses stages 1–2. Not in this MVP. |
