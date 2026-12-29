# Agent & LLM Flows

## Flow 1: Task → Agent Message → Comment

The primary agent interaction. Any agent role can process a task.

```
POST /api/v1/tasks/{taskId}/agent-message
Body: { "userMessage": "Bitte analysiere die Anforderungen." }  // optional
```

### Sequence

```
1. AgentMessageController
   └── AgentMessageService.processMessage(taskId, userMessage, currentUser)
       │
       ├── 1. Load Task (with selectedAgent)
       │      If no selectedAgent → auto-select agent matching task.column
       │
       ├── 2. Load Agent System Prompt
       │      → agent.systemPrompt
       │
       ├── 3. Retrieve RAG Context
       │      RagService.retrieveContext(task.description, task.team.id, limit=5)
       │      ├── EmbeddingService.embed(query) → pgvector similarity search
       │      └── Top-K EmbeddingDocuments as context texts
       │
       ├── 4. Assemble Prompt (PromptBuilder)
       │      System:  agent.systemPrompt
       │      Context: "Relevanter Kontext:\n" + ragContext
       │      User:    task.title + "\n\n" + task.description
       │               + (userMessage if present)
       │
       ├── 5. LLM Call (LlmClient → Anthropic SDK)
       │      model: agent.model ?? config.defaultModel
       │      messages: [system, context, user]
       │      max_tokens: 4096
       │
       ├── 6. Save Response as TaskComment
       │      authorType = AGENT
       │      agent = selectedAgent
       │      content = LLM response text
       │
       └── 7. Index in RAG (async @EventListener)
              EmbeddingService.embed(comment.content) → store in embedding_documents
```

### Prompt Template

```
[System Prompt]
{agent.systemPrompt}

[Context]
Relevanter Kontext:
[Quelle: Task #42] <content of similar task>
[Quelle: Comment #108] <content of similar comment>

[User Message]
{task.title}

{task.description}

{userMessage (if provided)}
```

### Error Handling

- Task not found → 404
- No agent available for column → 400 "No agent assigned"
- LLM call timeout (>60s) → 504 "Agent timeout"
- LLM API error → 502 "LLM service unavailable"
- RAG failure → proceed without context (graceful degradation)

---

## Flow 2: Coder Agent — Generate Code + Push Branch

Only available when task is in CODER column. Generates code and pushes to VCS.

```
POST /api/v1/tasks/{taskId}/coder-action
Body: { "vcsConnectionId": "uuid", "branchName": "feature/task-42" }  // both optional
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
