# Agent & LLM Flows

## Flow 0: Agent-Chat (Direct User ↔ Agent Chat)

Conversational chat between a user and the agent, independent of the current task column.
Used when the task assignee has questions, reports errors, or wants to discuss documents/tasks.

```
GET  /api/v1/teams/{teamId}/agent-chat          → AgentChatEntryDto[] (history)
POST /api/v1/teams/{teamId}/agent-chat/stream   → SSE stream
Body: { "content": "...", "documentIds": ["uuid"], "taskId": "uuid" }
```

### SSE Events (same format as Flow 1b)
```
data: {"type":"token","content":"..."}
data: {"type":"done","entry":{...AgentChatEntryDto}}
data: {"type":"error","message":"..."}
```

### History = Chat Messages + Agent Notifications merged
`GET /agent-chat` merges two sources, sorted by `createdAt`:
- `agent_chat_messages` (user messages + agent replies from this endpoint)
- `agent_notifications` for this user+team (proactive agent messages, e.g. pipeline failures)

### System Prompt
General assistant prompt (no task-column-specific agent used).
Context added: RAG (3 results), referenced task description (if `taskId`), referenced documents (if `documentIds`).

### @-Mention in Frontend (Messages.tsx → AgentChatPanel)
- Typing `@` opens a dropdown with matching Documents + Tasks (max 6)
- Selecting a doc adds its ID to `documentIds[]`, a task adds its ID to `taskId`
- Chips shown below the input, removable with ×

### Backend Classes
- `AgentChatMessage` (entity, table `agent_chat_messages`)
- `AgentChatMessageRepository`
- `AgentChatEntryDto` (record: id, content, fromAgent, source, agentRole, taskId, taskTitle, read, createdAt)
- `AgentChatService` (getHistory + sendMessageStream @Async)
- `AgentChatController` (GET /agent-chat, POST /agent-chat/stream)

---

## Flow 1: Task → Agent Message → Comment (sync, legacy)

Synchronous fallback endpoint. Kept for compatibility and non-streaming callers.

```
POST /api/v1/tasks/{taskId}/agent-message
Body: {
  "userMessage": "Bitte analysiere die Anforderungen.",  // optional
  "documentIds": ["uuid1", "uuid2"]                      // optional — explicit doc references
}
Response: TaskCommentDto
```

Sequence: load task → **FINISH-Guard** → RAG → LLM call (blocking) → save comment → return DTO.

**FINISH-Guard:** Wenn `task.column == FINISH` → `IllegalStateException("Keine KI-Aktion für abgeschlossene Tasks")` → 400 Bad Request. Kein LLM-Aufruf erfolgt.

---

## Flow 1b: Task → Agent Stream → SSE (primary UI flow)

The production path used by **both** `TicketDetail.tsx` (modal) and `TaskDetail.tsx` (full page). Streams tokens to the browser in real time.

```
POST /api/v1/tasks/{taskId}/agent-stream
Content-Type: application/json
Body: { "userMessage": "...", "documentIds": ["uuid1"] }   // both optional
Response: text/event-stream (SseEmitter, timeout 120 s)
```

### SSE Event Format

```
data: {"type":"token","content":"Hallo"}

data: {"type":"token","content":" Welt"}

data: {"type":"done","comment":{...TaskCommentDto},"agentResult":{...TaskAgentResultDto}}

data: {"type":"error","message":"Agent oder Task nicht gefunden"}
```

### Backend Sequence

```
TaskController.agentStream()
  └── SseEmitter emitter = new SseEmitter(120_000L)
  └── agentMessageService.processMessageStream(..., emitter)   ← @Async (separate thread)
  └── return emitter                                           ← HTTP response headers sent immediately

processMessageStream() [async thread]:
  ├── 1. TransactionTemplate (short TX)
  │      buildStreamCtx(): load Task
  │        → FINISH-Guard: column==FINISH → sendSseError + return
  │      auto-assign agent, RAG, build prompts
  │      Returns StreamCtx record (all primitives — no JPA entities held)
  │
  ├── 2. llmClient.chatStream(apiKey, model, systemPrompt, userPrompt, onToken)
  │      onToken callback:
  │        fullResponse.append(token)
  │        emitter.send({"type":"token","content": token})
  │
  ├── 3. TransactionTemplate (second short TX)
  │      Save TaskComment (content = fullResponse)
  │      indexAsync(commentId, content, teamId)   ← RAG indexing
  │      Return TaskCommentDto
  │
  └── 4. emitter.send({"type":"done","comment": commentDto})
         emitter.complete()
```

### LlmClient Streaming Interface

```java
// Default impl falls back to chat() → single token (non-streaming clients still work)
void chatStream(String apiKey, String model, String systemPrompt, String userMessage,
                Consumer<String> onToken);
```

**OpenAiLlmClient** (`@Primary`): adds `"stream": true` to the OpenRouter request body, reads SSE lines via OkHttp `BufferedSource`, parses `choices[0].delta.content`. Uses a separate `OkHttpClient` with 120 s read timeout.

**AnthropicLlmClient**: direct HTTP to `api.anthropic.com/v1/messages` with `"stream": true`, parses `content_block_delta / text_delta` events.

### Frontend Streaming (TicketDetail + TaskDetail)

Beide Task-Ansichten nutzen identischen Streaming-Code:

```
User clicks "Agent ausführen"
  → streamingText = ''  (streaming bubble appears in comments)
  → fetch POST /tasks/{taskId}/agent-stream  (with JWT, no EventSource — needs POST + auth header)
  → ReadableStream reader loop:
      token event  → setStreamingText(fullText)       (bubble updates live)
      done  event  → appendTaskComment(task.id, comment)  (real comment added to store)
                   → setLatestAgentResult(agentResult) (AgentResultBlock updates live)
                   → setStreamingText(null)            (bubble disappears)
      error event  → setStreamError(msg), streamingText = null
```

**Streaming bubble UI** (shown while `streamingText !== null`):
- Agent avatar + „schreibt…" indicator with spinning loader
- Live text with blinking cursor (`animate-pulse` block)
- „Denkt nach…" placeholder when `streamingText === ''` (vor erstem Token)

**FINISH-Guard im Frontend:**
- TicketDetail: Agent-Sektion wird durch eine grüne „Task abgeschlossen"-Box ersetzt
- TaskDetail: KI-Aktionen-Block wird durch eine grüne „Task abgeschlossen"-Box ersetzt
- Backend-Guard wirft trotzdem einen Fehler, falls direkt die API aufgerufen wird

### Prompt Template

```
[System Prompt]
{agent.systemPrompt}

[Context]
Relevanter Kontext:
[Quelle: Dokument "Architecture Overview"] <full document content>   ← explicit @mention
[Quelle: Task #42] <content of similar task>                         ← RAG result
[Quelle: Comment #108] <content of similar comment>                  ← RAG result

[User Message]
{task.title}

{task.description}

{userMessage (if provided, may contain @DocTitle references)}
```

### Frontend @-Mention (TicketDetail)

The agent message input supports `@` document references:
- Typing `@` opens a dropdown filtered by document title (max 6 results)
- Selecting inserts `@DocTitle` into the message and adds the doc ID to `mentionedDocIds`
- Selected documents shown as removable chip tags below the input
- `documentIds[]` forwarded as part of the stream request body

### Error Handling

- Task not found → SSE `error` event, emitter completed
- No agent for column → SSE `error` event
- LLM stream interrupted mid-response → partial response saved as comment, `done` event sent
- Emitter timeout (120 s) → `emitter.complete()`
- RAG failure → proceed without context (graceful degradation)

---

## Flow 2: Coder Agent — Two-Step Code Push

The Coder agent uses a two-step approach: first generate + store CODE_DIFF (PENDING), then user
explicitly pushes to VCS. This gives the user control over branch naming and timing.

See `agent-result-blocks.md` Epics 3–7 for full Coder, KB, DevOps agent flows.

```
Step 1 — Generate (via Flow 1b agent-stream):
  POST /api/v1/tasks/{taskId}/agent-stream  → SSE done event includes CodeDiffMetadata (status=PENDING)
  CoderAgentService: LLM → parse code blocks → save CODE_DIFF PENDING (no push yet)

Step 2 — Push:
POST /api/v1/tasks/{taskId}/agent-result/push-code
Body: { "branchName": "feature/my-feature" }  // optional
Response: PushCodeResultDto { branchName, branchUrl, provider, agentResult }
```

### Sequence

```
1. TaskController / AgentMessageController
   └── CoderAgentService.executeCoderAction(taskId, request, currentUser)
       │
       ├── 1. Load Task + Coder Agent (role = CODER)
       │
       ├── 2. Load VCS Connection
       │      If request.vcsConnectionId specified → use that
       │      Else → use first active VCS connection for team
       │      If none → 400 "No VCS connection configured"
       │
       ├── 3. Retrieve RAG Context (codebase docs, similar tasks)
       │
       ├── 4. Build Coder Prompt
       │      System:  coder.systemPrompt
       │      Context: RAG results
       │      User:    task.title + task.description
       │               + "Erstelle vollständigen, lauffähigen Code."
       │               + "Antworte ausschließlich mit Code-Blöcken."
       │               + "Verwende ```filename:src/path/File.java Format."
       │
       ├── 5. LLM Call → generated code as string
       │
       ├── 6. Parse Code Blocks from Response
       │      Extract filename + content pairs from markdown code blocks
       │      Pattern: ```filename:src/path/File.java
       │               ...code...
       │               ```
       │
       ├── 7. Create Branch via VCS Client
       │      branchName = request.branchName ?? "actor/task-{taskId}"
       │      VcsClientFactory.getClient(connection) → GitHubClient | GitLabClient
       │      client.createBranch(repoUrl, branchName, defaultBranch)
       │
       ├── 8. Push Code Files
       │      client.pushFiles(repoUrl, branchName, files)
       │      Each file = { path: "src/path/File.java", content: "..." }
       │
       ├── 9. Create Pull Request (optional)
       │      client.createPullRequest(repoUrl, branchName, task.title, task.description)
       │      Returns PR URL or null if creation fails
       │
       ├── 10. Save Result as TaskComment
       │       authorType = AGENT, agent = coderAgent
       │       content = "Branch `{branchName}` erstellt.\nPR: {prUrl}"
       │
       └── 11. Return CoderActionResultDTO
               { branchName, prUrl?, message, comment }
```

### VCS Client Interface

```java
public interface VcsClient {
    void createBranch(String repoUrl, String branchName, String fromBranch);
    void pushFiles(String repoUrl, String branchName, List<FileContent> files);
    String createPullRequest(String repoUrl, String branch, String title, String body);
    boolean testConnection(String repoUrl);
}
```

### VCS Providers

| Provider   | API                  | Auth                   |
|------------|----------------------|------------------------|
| GitHub     | REST API v3          | Personal Access Token  |
| GitLab     | REST API v4          | Personal Access Token  |
| Bitbucket  | REST API             | App Password           |

`VcsClientFactory.getClient(connection)` returns the appropriate implementation based on `connection.provider`.

---

## Flow 3: Fallback — Claude Code CLI (Dev Only)

When backend is not available, the Electron main process can call Claude Code CLI directly.

```
window.electron.runAgent(agentRole, ticketContext)
  → IPC: agent:run
  → spawn('claude', ['--print', prompt], { timeout: 120000 })
  → stdout collected as response
```

**Limitations:**
- No RAG context
- No persistence (no TaskComment saved)
- No VCS integration
- No team/teamId validation

**Security:** Uses `spawn()` with array args — no shell injection risk.

---

## LLM Configuration

| Setting         | Default              | Override                |
|-----------------|----------------------|-------------------------|
| Default model   | claude-sonnet-4-6    | agent.model per agent   |
| Max tokens      | 4096                 | Configurable            |
| Timeout         | 60s (backend)        | 120s (CLI fallback)     |
| Embedding model | text-embedding-3-small | Via OpenRouter API    |

### Application Config

```yaml
actor:
  llm:
    anthropic-api-key: ${ANTHROPIC_API_KEY}
    openai-api-key: ${OPENAI_API_KEY}
    openai-base-url: ${OPENAI_BASE_URL:https://openrouter.ai/api}
    default-model: claude-sonnet-4-6
    embedding-model: text-embedding-3-small
    max-tokens: 4096
```
