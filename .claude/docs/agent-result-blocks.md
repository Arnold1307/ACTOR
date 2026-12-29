# Agent Result Blocks

Stand: 2026-04-29  
Status: **IMPLEMENTIERT** — Backend vollständig, Frontend vollständig

## Ziel

Agenten-Ergebnisse werden nicht mehr als Kommentare dargestellt, sondern in einem dedizierten
**Agent-Block** pro Task. Jeder Agent-Typ hat eine eigene Darstellung. Der Block wechselt, wenn
die Task-Spalte (= aktiver Agent) wechselt.

---

## Übersicht der Agent-Blöcke

| Agent                  | Block-Typ       | Besonderheit                                              |
|------------------------|-----------------|-----------------------------------------------------------|
| REQUIREMENT_ENGINEER   | TEXT            | Markdown-Rendering                                        |
| ANALYST                | TEXT            | Markdown-Rendering                                        |
| ARCHITECT              | TEXT            | Markdown-Rendering                                        |
| CODER                  | CODE_DIFF       | Git-Diff-Ansicht (per Datei klappbar) + Push-Button       |
| TESTER                 | TEXT            | Liest Coder-Ergebnis als Kontext                          |
| AI_KNOWLEDGE_BASE      | DOC_CHANGES     | Zeigt Dateiänderungen lokal + Push-Button                 |
| DEVOPS                 | PR_STATUS       | PR-URL, Pipeline-Status, Auto-FINISH bei Merge            |

---

## Architektur-Entscheidungen

### 1. Neue `task_agent_results`-Tabelle (statt TaskComment für Agenten)

Jede Task kann pro Agent-Rolle genau ein Ergebnis haben (Upsert bei Neuausführung).
TaskComments bleiben bestehen für **User-Kommentare** und werden aus dem Agenten-Block-
Bereich entfernt (aber noch sichtbar im Kommentar-Bereich der Task-Detail-Seite).

### 2. Streaming: `done`-Event enthält `agentResult`

```
data: {"type":"done","comment":{...TaskCommentDto},"agentResult":{...TaskAgentResultDto}}
```

`comment` bleibt für Backward-Compat (Logs, RAG-Indexierung).
`agentResult` ist das neue Primär-Objekt für die UI.

### 3. Coder: Zwei-Schritt-Flow

1. LLM generiert Code → wird als CODE_DIFF gespeichert (Status: `PENDING`)
2. User klickt "Code pushen" → Branch wird erstellt → Status: `PUSHED`, `branchUrl` gesetzt

### 4. KB-Agent: Lokale Dateien via IPC

KB-Agent generiert Markdown-Inhalte für `.claude/docs/`-Dateien. Frontend schreibt sie
lokal über `window.electron.writeFile(path, content)` (neuer IPC-Kanal). Danach optional
Push auf den Branch des Coder-Agenten.

### 5. DevOps-Agent: Auto-FINISH

`DevOpsScheduler` (alle 5 Min) fragt offene PR_STATUS-Ergebnisse ab, pollt VCS-API, und setzt
Task auf FINISH wenn PR gemergt + Pipeline erfolgreich.

### 6. Proaktiver Agent-Chat

Agents senden DMs an den Task-Assignee über `direct_messages` mit `is_agent_message = true`
und `agent_role` als varchar. Sender-FK ist `NULL` für Agent-Nachrichten.

---

## Epic 1 — Datenbank (in V1__init_schema.sql enthalten)

### `task_agent_results` Tabelle

```sql
CREATE TYPE agent_result_type AS ENUM ('TEXT', 'CODE_DIFF', 'DOC_CHANGES', 'PR_STATUS');

CREATE TABLE task_agent_results (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id      UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    agent_role   VARCHAR(50) NOT NULL,    -- matches AgentRole enum
    result_type  agent_result_type NOT NULL DEFAULT 'TEXT',
    text_content TEXT,                   -- für TEXT-Typ
    metadata     JSONB,                  -- strukturierte Daten je nach result_type
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    UNIQUE (task_id, agent_role)
);

CREATE INDEX idx_task_agent_results_task ON task_agent_results(task_id);
```

**JSONB-Strukturen per `result_type`:**

```
CODE_DIFF:
{
  "branchName": "feature/task-uuid",
  "repoUrl": "https://github.com/org/repo",
  "vcsProvider": "GITHUB",
  "status": "PENDING" | "PUSHED",
  "pushedAt": "ISO timestamp | null",
  "branchUrl": "string | null",
  "prUrl": "string | null",
  "files": [
    {
      "path": "src/main/java/Foo.java",
      "content": "...complete file content...",
      "changeType": "ADDED" | "MODIFIED" | "DELETED"
    }
  ]
}

DOC_CHANGES:
{
  "coderBranchName": "string | null",
  "status": "PENDING" | "APPLIED_LOCAL" | "PUSHED",
  "pushedAt": "ISO timestamp | null",
  "docFiles": [
    {
      "path": ".claude/docs/usecases.md",
      "newContent": "...complete new content...",
      "changeType": "ADDED" | "MODIFIED"
    }
  ]
}

PR_STATUS:
{
  "prUrl": "string",
  "prNumber": 42,
  "branchName": "feature/task-uuid",
  "vcsProvider": "GITHUB",
  "prStatus": "OPEN" | "MERGED" | "CLOSED",
  "pipelineStatus": "PENDING" | "RUNNING" | "SUCCESS" | "FAILED" | null,
  "pipelineUrl": "string | null",
  "mergedAt": "ISO timestamp | null",
  "lastCheckedAt": "ISO timestamp"
}
```

### V8: `direct_messages` — Agent-Nachrichten

```sql
ALTER TABLE direct_messages
    ADD COLUMN is_agent_message BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN agent_role       VARCHAR(50);

-- Constraint: sender_id kann null sein wenn is_agent_message = true
ALTER TABLE direct_messages
    ALTER COLUMN sender_id DROP NOT NULL;
```

---

## Epic 2 — Backend: TaskAgentResult-Infrastruktur

### 2.1 Entity

```java
// package: com.actor.work.agentresult

@Entity
@Table(name = "task_agent_results",
       uniqueConstraints = @UniqueConstraint(columnNames = {"task_id", "agent_role"}))
public class TaskAgentResult {
    @Id @GeneratedValue UUID id;
    @ManyToOne(fetch = LAZY) Task task;
    @Enumerated(STRING) AgentRole agentRole;
    @Enumerated(STRING) AgentResultType resultType;  // TEXT, CODE_DIFF, DOC_CHANGES, PR_STATUS
    @Column(columnDefinition = "TEXT") String textContent;
    @JdbcTypeCode(SqlTypes.JSON) Object metadata;    // deserialized per resultType
    Instant createdAt, updatedAt;
}
```

### 2.2 Repository

```java
public interface TaskAgentResultRepository extends JpaRepository<TaskAgentResult, UUID> {
    Optional<TaskAgentResult> findByTaskIdAndAgentRole(UUID taskId, AgentRole role);
    List<TaskAgentResult> findAllByTaskId(UUID taskId);
    
    // für DevOpsScheduler:
    @Query("SELECT r FROM TaskAgentResult r WHERE r.resultType = 'PR_STATUS' " +
           "AND CAST(r.metadata ->> 'prStatus' AS TEXT) = 'OPEN'")
    List<TaskAgentResult> findOpenPrStatusResults();
}
```

### 2.3 DTOs

```java
// TaskAgentResultDto — gemeinsame Hülle
record TaskAgentResultDto(
    UUID id,
    UUID taskId,
    AgentRole agentRole,
    AgentResultType resultType,
    String textContent,
    Object metadata,          // frontend bekommt rohen JSONB-Inhalt
    Instant createdAt,
    Instant updatedAt
) {}

// Code-push Request
record PushCodeRequest(String branchName) {}

// Code-push Response
record PushCodeResultDto(
    String branchName,
    String branchUrl,
    String provider,
    TaskAgentResultDto agentResult
) {}

// Doc-push Request
record PushDocsRequest(String branchName) {}  // optional — fallback: Coder-Branch

// Proaktive Chat-Nachricht vom Agenten
record AgentNotificationRequest(
    AgentRole agentRole,
    String message
) {}
```

### 2.4 Modifizierter Stream-Flow

In `AgentMessageService.processMessageStream()`, Schritt 3 (zweite TX):

```java
// Zusätzlich zu TaskComment: AgentResult speichern/aktualisieren
taskAgentResultRepository.findByTaskIdAndAgentRole(taskId, agentRole)
    .ifPresentOrElse(
        result -> { result.setTextContent(fullResponse); result.setUpdatedAt(now()); },
        () -> taskAgentResultRepository.save(new TaskAgentResult(task, agentRole, TEXT, fullResponse))
    );
TaskAgentResultDto agentResultDto = mapper.toAgentResultDto(result);

// done-Event enthält jetzt auch agentResult:
emitter.send(Map.of("type", "done", "comment", commentDto, "agentResult", agentResultDto));
```

### 2.5 Neue Endpunkte (TaskController / neuer AgentResultController)

```
GET  /tasks/{taskId}/agent-results              → TaskAgentResultDto[]  (alle Ergebnisse für Task)
GET  /tasks/{taskId}/agent-result/{agentRole}   → TaskAgentResultDto    (einzelnes Ergebnis)

POST /tasks/{taskId}/agent-result/push-code     → PushCodeResultDto
     Body: { "branchName": "feature/task-42" }  (optional — default: "actor/task-{id}")

POST /tasks/{taskId}/agent-result/push-docs     → TaskAgentResultDto
     Body: { "branchName": "..." }               (optional — liest aus Coder-Result)

GET  /tasks/{taskId}/devops/pr-status           → TaskAgentResultDto (PR_STATUS)
```

---

## Epic 3 — Coder Agent: Code-Diff & Push

### 3.1 `CoderAgentService` — Änderungen

**Bisher:** generiert Code → pusht direkt → speichert Comment.

**Neu:** generiert Code → speichert als CODE_DIFF (Status `PENDING`) → User pusht manuell.

```java
// nach LLM-Call + Parse der Code-Blöcke (Schritte 1–6 aus agent-flows.md):
List<CodeFile> files = parseCodeBlocks(llmResponse);
VcsConnection vcs = resolveVcsConnection(request, task);

CodeDiffMetadata metadata = CodeDiffMetadata.builder()
    .status("PENDING")
    .vcsProvider(vcs.getProvider().name())
    .repoUrl(vcs.getRepoUrl())
    .branchName(null)   // noch nicht gepusht
    .pushedAt(null)
    .files(files.stream().map(f -> new CodeFileEntry(f.path(), f.content(), "MODIFIED")).toList())
    .build();

taskAgentResultRepository.upsert(task, CODER, CODE_DIFF, null, metadata);

// kein VCS-Push mehr hier! Der erfolgt erst bei POST push-code
return CoderInitResultDto.of(files.size() + " Dateien generiert", agentResultDto);
```

### 3.2 `PushCodeService`

```java
@Service
public class PushCodeService {

    public PushCodeResultDto pushCode(UUID taskId, PushCodeRequest req, User user) {
        TaskAgentResult result = getCoderResult(taskId);   // typ CODE_DIFF
        CodeDiffMetadata meta = parseMeta(result);
        
        VcsConnection vcs = resolveVcs(result.getMetadata());
        VcsClient client = vcsClientFactory.getClient(vcs);
        
        String branch = req.branchName() != null
            ? req.branchName()
            : "actor/task-" + taskId;
        
        client.createBranch(vcs.getRepoUrl(), branch, vcs.getDefaultBranch());
        client.pushFiles(vcs.getRepoUrl(), branch,
            meta.files().stream()
                .map(f -> new FileContent(f.path(), f.content()))
                .toList()
        );
        
        String branchUrl = buildBranchUrl(vcs.getProvider(), vcs.getRepoUrl(), branch);
        
        meta.setBranchName(branch);
        meta.setStatus("PUSHED");
        meta.setPushedAt(Instant.now().toString());
        meta.setBranchUrl(branchUrl);
        result.setMetadata(meta);
        taskAgentResultRepository.save(result);
        
        return new PushCodeResultDto(branch, branchUrl, vcs.getProvider().name(), toDto(result));
    }
    
    private String buildBranchUrl(VcsProvider provider, String repoUrl, String branch) {
        return switch (provider) {
            case GITHUB    -> repoUrl + "/tree/" + branch;
            case GITLAB    -> repoUrl + "/-/tree/" + branch;
            case BITBUCKET -> repoUrl + "/src/" + branch;
        };
    }
}
```

---

## Epic 4 — Tester Agent: Liest Coder-Ergebnis

In `AgentMessageService.buildStreamCtx()`, Ergänzung für TESTER-Spalte:

```java
if (task.getColumn() == TaskColumn.TESTER) {
    taskAgentResultRepository.findByTaskIdAndAgentRole(task.getId(), AgentRole.CODER)
        .ifPresent(coderResult -> {
            CodeDiffMetadata meta = parseMeta(coderResult);
            StringBuilder codeContext = new StringBuilder("\n\n--- Generierter Code (Coder Agent) ---\n");
            meta.files().forEach(f ->
                codeContext.append("Datei: ").append(f.path()).append("\n```\n")
                           .append(f.content()).append("\n```\n")
            );
            ragContext.append(codeContext);
        });
}
```

---

## Epic 5 — AI Knowledge Base Agent: Dokumentänderungen

### 5.1 Prompt-Design

```
[System Prompt: KB Agent]
Du bist der AI Knowledge Base Agent. Deine Aufgabe ist es, die Projektdokumentation
im .claude/docs/-Ordner zu aktualisieren.

Analysiere alle Agenten-Ergebnisse der aktuellen Task:
- Requirements: {requirementsResult}
- Analyst: {analystResult}
- Architect: {architectResult}
- Coder: {coderFiles}
- Tester: {testerResult}

Antworte AUSSCHLIESSLICH im folgenden JSON-Format:
{
  "docFiles": [
    {
      "path": ".claude/docs/usecases.md",
      "changeType": "MODIFIED",
      "newContent": "...kompletter neuer Inhalt..."
    }
  ]
}
Aktualisiere nur Dateien, bei denen sich wirklich etwas geändert hat.
```

### 5.2 `KnowledgeBaseAgentService`

```java
@Service
public class KnowledgeBaseAgentService {

    public TaskAgentResultDto executeKbAgent(UUID taskId) {
        Task task = loadTask(taskId);
        
        // Alle vorherigen Ergebnisse sammeln
        Map<AgentRole, TaskAgentResult> results = taskAgentResultRepository
            .findAllByTaskId(taskId).stream()
            .collect(toMap(r -> r.getAgentRole(), r -> r));
        
        String prompt = buildKbPrompt(task, results);
        String llmResponse = llmClient.chat(apiKey, model, kbAgent.getSystemPrompt(), prompt);
        
        // Parse JSON-Antwort
        DocChangesMetadata metadata = parseDocChanges(llmResponse);
        
        // Coder-Branch übernehmen, falls vorhanden
        Optional.ofNullable(results.get(AgentRole.CODER))
            .map(r -> (CodeDiffMetadata) parseMeta(r))
            .map(CodeDiffMetadata::getBranchName)
            .ifPresent(metadata::setCoderBranchName);
        
        metadata.setStatus("PENDING");
        return upsertResult(task, AI_KNOWLEDGE_BASE, DOC_CHANGES, null, metadata);
    }
}
```

### 5.3 Lokales Schreiben (Frontend IPC)

Neuer IPC-Kanal in `main/index.ts`:

```typescript
ipcMain.handle('fs:writeFile', async (_event, { path, content }) => {
    // Security: nur innerhalb des Projekt-Verzeichnisses erlaubt
    const resolved = path.resolve(path)
    const allowed = path.resolve(app.getAppPath())
    if (!resolved.startsWith(allowed)) throw new Error('Path not allowed')
    await fs.promises.writeFile(resolved, content, 'utf-8')
    return { success: true }
})

ipcMain.handle('fs:readFile', async (_event, filePath) => {
    // für Diff-Anzeige: aktuellen Inhalt lesen
    try {
        return { content: await fs.promises.readFile(filePath, 'utf-8') }
    } catch {
        return { content: null }  // Datei existiert noch nicht (ADDED)
    }
})
```

`preload/index.ts`:
```typescript
writeFile: (path: string, content: string) => ipcRenderer.invoke('fs:writeFile', { path, content }),
readFile: (path: string) => ipcRenderer.invoke('fs:readFile', path),
```

### 5.4 `PushDocsService`

```java
public TaskAgentResultDto pushDocs(UUID taskId, PushDocsRequest req, User user) {
    TaskAgentResult kbResult = getKbResult(taskId);
    DocChangesMetadata meta = parseMeta(kbResult);
    
    String branch = req.branchName() != null ? req.branchName()
                  : meta.getCoderBranchName() != null ? meta.getCoderBranchName()
                  : "actor/docs-" + taskId;
    
    VcsConnection vcs = resolveVcsForTeam(task.getTeamId());
    VcsClient client = vcsClientFactory.getClient(vcs);
    
    // Branch existiert bereits? Dann nur pushen, sonst erstellen.
    try { client.createBranch(vcs.getRepoUrl(), branch, vcs.getDefaultBranch()); }
    catch (BranchAlreadyExistsException ignored) {}
    
    client.pushFiles(vcs.getRepoUrl(), branch,
        meta.docFiles().stream()
            .filter(f -> f.changeType() != DocFileEntry.ChangeType.DELETED)
            .map(f -> new FileContent(f.path(), f.newContent()))
            .toList()
    );
    
    meta.setStatus("PUSHED");
    meta.setPushedAt(Instant.now().toString());
    kbResult.setMetadata(meta);
    taskAgentResultRepository.save(kbResult);
    
    return toDto(kbResult);
}
```

---

## Epic 6 — DevOps Agent: PR-Erstellung & Auto-FINISH

### 6.1 `DevOpsAgentService`

```java
@Service
public class DevOpsAgentService {

    public TaskAgentResultDto executeDevOps(UUID taskId, User user) {
        Task task = loadTask(taskId);
        
        // Coder-Branch als Quelle für PR
        CodeDiffMetadata coderMeta = getCoderMeta(taskId);
        if (coderMeta == null || !"PUSHED".equals(coderMeta.getStatus())) {
            throw new IllegalStateException("Code muss zuerst gepusht werden.");
        }
        
        // LLM generiert PR-Beschreibung
        String prBody = llmClient.chat(apiKey, model, devopsAgent.getSystemPrompt(),
            buildDevOpsPrompt(task, getAllResults(taskId)));
        
        VcsConnection vcs = resolveVcsForTeam(task.getTeamId());
        VcsClient client = vcsClientFactory.getClient(vcs);
        
        String prUrl = client.createPullRequest(
            vcs.getRepoUrl(),
            coderMeta.getBranchName(),
            "[ACTOR] " + task.getTitle(),
            prBody
        );
        
        int prNumber = parsePrNumber(prUrl);
        
        PrStatusMetadata prMeta = PrStatusMetadata.builder()
            .prUrl(prUrl).prNumber(prNumber)
            .branchName(coderMeta.getBranchName())
            .vcsProvider(coderMeta.getVcsProvider())
            .prStatus("OPEN")
            .pipelineStatus(null)
            .lastCheckedAt(Instant.now().toString())
            .build();
        
        return upsertResult(task, DEVOPS, PR_STATUS, null, prMeta);
    }
}
```

### 6.2 `DevOpsScheduler`

```java
@Component
public class DevOpsScheduler {

    @Scheduled(fixedDelay = 5 * 60 * 1000)  // alle 5 Minuten
    @Transactional
    public void pollOpenPullRequests() {
        taskAgentResultRepository.findOpenPrStatusResults().forEach(result -> {
            PrStatusMetadata meta = parseMeta(result);
            VcsConnection vcs = resolveVcs(meta.getVcsProvider(), result.getTask().getTeamId());
            VcsClient client = vcsClientFactory.getClient(vcs);
            
            PrInfo info = client.getPullRequestInfo(vcs.getRepoUrl(), meta.getPrNumber());
            
            meta.setPrStatus(info.status());              // "OPEN" | "MERGED" | "CLOSED"
            meta.setPipelineStatus(info.pipelineStatus());
            meta.setMergedAt(info.mergedAt() != null ? info.mergedAt().toString() : null);
            meta.setLastCheckedAt(Instant.now().toString());
            result.setMetadata(meta);
            taskAgentResultRepository.save(result);
            
            // Auto-FINISH wenn PR gemergt + Pipeline erfolgreich
            if ("MERGED".equals(info.status()) 
                && ("SUCCESS".equals(info.pipelineStatus()) || info.pipelineStatus() == null)) {
                Task task = result.getTask();
                if (task.getColumn() != TaskColumn.FINISH) {
                    taskService.moveTaskToColumn(task, TaskColumn.FINISH);
                    log.info("Task {} auto-moved to FINISH after PR merge", task.getId());
                }
            }
        });
    }
}
```

### 6.3 VcsClient-Erweiterung

```java
public interface VcsClient {
    // ... bestehende Methoden ...
    PrInfo getPullRequestInfo(String repoUrl, int prNumber);
    // PrInfo: { status, pipelineStatus, pipelineUrl, mergedAt }
}
```

---

## Epic 7 — Proaktiver Agent-Chat

### 7.1 `AgentProactiveChatService`

```java
@Service
public class AgentProactiveChatService {

    public void notifyAssignee(Task task, AgentRole agentRole, String message) {
        User assignee = task.getAssignee();
        if (assignee == null) return;  // kein Assignee → kein Chat
        
        DirectMessage dm = new DirectMessage();
        dm.setTeam(task.getTeam());
        dm.setSender(null);                // Agent-Nachricht: kein User-Sender
        dm.setReceiver(assignee);
        dm.setContent("[" + agentRole.name() + "] " + message);
        dm.setIsAgentMessage(true);
        dm.setAgentRole(agentRole.name());
        directMessageRepository.save(dm);
        
        // Zukünftig: WebSocket-Push für Echtzeit-Benachrichtigung
    }
}
```

**Auslöser (wo `notifyAssignee` aufgerufen wird):**
- `DevOpsScheduler`: Pipeline FAILED → "Pipeline für PR #{nr} fehlgeschlagen: {url}"
- `DevOpsScheduler`: PR CLOSED (ohne Merge) → "PR #{nr} wurde geschlossen ohne Merge"
- `AgentMessageService`: SSE-Fehler (LLM-Fehler) → "Agent-Ausführung fehlgeschlagen: {reason}"
- `PushCodeService`: Push-Fehler → "Code-Push fehlgeschlagen: {reason}"

### 7.2 DirectMessage-DTO-Erweiterung

```java
record DirectMessageDto(
    // ... bestehende Felder ...
    boolean isAgentMessage,
    String agentRole   // nullable — nur gesetzt wenn isAgentMessage=true
) {}
```

### 7.3 Frontend — DM mit Agent-Avatar

In `Messages.tsx` / DM-Ansicht: Wenn `msg.isAgentMessage === true`, wird statt des User-Avatars
das Agent-Icon der entsprechenden Rolle angezeigt (gleiche Farbcodierung wie Kanban-Spalten).

---

## Epic 8 — Frontend: Agent-Result-Blöcke

### 8.1 Store-Erweiterungen (`useAppStore.ts`)

```typescript
// State
agentResults: Record<string, TaskAgentResultDto[]>  // key: taskId

// Actions
loadAgentResults(taskId: string): Promise<void>
setAgentResult(taskId: string, result: TaskAgentResultDto): void  // nach Stream-done

// Hilfsfunktion
getAgentResult(taskId: string, role: AgentRole): TaskAgentResultDto | undefined
```

### 8.2 Neue Typen (`shared/types/index.ts`)

```typescript
type AgentResultType = 'TEXT' | 'CODE_DIFF' | 'DOC_CHANGES' | 'PR_STATUS'

interface TaskAgentResultDto {
  id: string
  taskId: string
  agentRole: AgentRole
  resultType: AgentResultType
  textContent?: string
  metadata?: CodeDiffMetadata | DocChangesMetadata | PrStatusMetadata
  createdAt: string
  updatedAt: string
}

interface CodeDiffMetadata {
  branchName: string | null
  repoUrl: string
  vcsProvider: string
  status: 'PENDING' | 'PUSHED'
  pushedAt: string | null
  branchUrl: string | null
  prUrl: string | null
  files: Array<{
    path: string
    content: string
    changeType: 'ADDED' | 'MODIFIED' | 'DELETED'
  }>
}

interface DocChangesMetadata {
  coderBranchName: string | null
  status: 'PENDING' | 'APPLIED_LOCAL' | 'PUSHED'
  pushedAt: string | null
  docFiles: Array<{
    path: string
    newContent: string
    changeType: 'ADDED' | 'MODIFIED'
  }>
}

interface PrStatusMetadata {
  prUrl: string
  prNumber: number
  branchName: string
  vcsProvider: string
  prStatus: 'OPEN' | 'MERGED' | 'CLOSED'
  pipelineStatus: 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED' | null
  pipelineUrl: string | null
  mergedAt: string | null
  lastCheckedAt: string
}

interface PushCodeResultDto {
  branchName: string
  branchUrl: string
  provider: string
  agentResult: TaskAgentResultDto
}
```

### 8.3 Komponenten-Hierarchie

```
TaskDetail.tsx / TicketDetail.tsx
  └── AgentResultBlock          (task, agentRole, result?)
        ├── TextAgentResult     (wenn resultType=TEXT)
        ├── CodeDiffResult      (wenn resultType=CODE_DIFF)
        │     ├── GitFileDiff   (pro Datei, klappbar)
        │     └── PushCodeDialog (Modal)
        ├── DocChangesResult    (wenn resultType=DOC_CHANGES)
        │     └── GitFileDiff   (pro Datei, klappbar)
        └── DevOpsResult        (wenn resultType=PR_STATUS)
```

### 8.4 `AgentResultBlock.tsx`

```tsx
interface Props {
  task: Task
  agentRole: TaskColumn  // aktive Spalte = aktiver Agent
  result?: TaskAgentResultDto
  streaming?: boolean
  streamingText?: string
}

export function AgentResultBlock({ task, agentRole, result, streaming, streamingText }: Props) {
  if (agentRole === 'FINISH') return null

  const header = (
    <div className="flex items-center gap-2 mb-3">
      <AgentRoleIcon role={agentRole} />
      <span className="font-medium text-sm">{AGENT_ROLE_LABEL[agentRole]}</span>
      {result && <span className="text-xs text-slate-500">
        Zuletzt aktualisiert: {formatDate(result.updatedAt)}
      </span>}
    </div>
  )

  if (streaming) return (
    <div className="bg-slate-800/50 rounded-lg p-4">
      {header}
      <StreamingBubble text={streamingText} />
    </div>
  )

  if (!result) return (
    <div className="bg-slate-800/50 rounded-lg p-4 text-slate-500 text-sm">
      {header}
      Noch kein Ergebnis — Agent ausführen, um zu starten.
    </div>
  )

  return (
    <div className="bg-slate-800/50 rounded-lg p-4">
      {header}
      {result.resultType === 'TEXT'        && <TextAgentResult result={result} />}
      {result.resultType === 'CODE_DIFF'   && <CodeDiffResult task={task} result={result} />}
      {result.resultType === 'DOC_CHANGES' && <DocChangesResult task={task} result={result} />}
      {result.resultType === 'PR_STATUS'   && <DevOpsResult task={task} result={result} />}
    </div>
  )
}
```

### 8.5 `TextAgentResult.tsx`

```tsx
export function TextAgentResult({ result }: { result: TaskAgentResultDto }) {
  return (
    <div className="prose prose-invert prose-sm max-w-none">
      <ReactMarkdown remarkPlugins={[remarkGfm]}>
        {result.textContent ?? ''}
      </ReactMarkdown>
    </div>
  )
}
```

### 8.6 `GitFileDiff.tsx` (Kernkomponente für CODE_DIFF und DOC_CHANGES)

```tsx
interface FileDiffProps {
  path: string
  content: string           // neuer/kompletter Inhalt
  oldContent?: string | null // für DOC_CHANGES: aktueller lokaler Inhalt
  changeType: 'ADDED' | 'MODIFIED' | 'DELETED'
  defaultExpanded?: boolean
}

export function GitFileDiff({ path, content, changeType, defaultExpanded = false }: FileDiffProps) {
  const [expanded, setExpanded] = useState(defaultExpanded)

  const badgeColor = {
    ADDED: 'bg-green-900/40 text-green-400',
    MODIFIED: 'bg-blue-900/40 text-blue-400',
    DELETED: 'bg-red-900/40 text-red-400',
  }[changeType]

  return (
    <div className="border border-slate-700 rounded-md mb-2">
      {/* Header — klickbar */}
      <button
        className="w-full flex items-center gap-2 px-3 py-2 text-left hover:bg-slate-700/30"
        onClick={() => setExpanded(e => !e)}
      >
        <ChevronRight size={14} className={cn('transition-transform', expanded && 'rotate-90')} />
        <code className="text-xs text-slate-300 flex-1">{path}</code>
        <span className={cn('text-xs px-1.5 py-0.5 rounded', badgeColor)}>
          {changeType === 'ADDED' ? '+' : changeType === 'MODIFIED' ? '~' : '-'}
        </span>
      </button>

      {/* Inhalt — aufklappbar */}
      {expanded && (
        <div className="border-t border-slate-700 p-3 overflow-x-auto">
          <pre className="text-xs text-slate-300 whitespace-pre-wrap font-mono">
            {content}
          </pre>
        </div>
      )}
    </div>
  )
}
```

### 8.7 `CodeDiffResult.tsx`

```tsx
export function CodeDiffResult({ task, result }: { task: Task; result: TaskAgentResultDto }) {
  const meta = result.metadata as CodeDiffMetadata
  const [pushOpen, setPushOpen] = useState(false)
  const [pushing, setPushing] = useState(false)
  const [pushResult, setPushResult] = useState<PushCodeResultDto | null>(null)

  const handlePush = async (branchName: string) => {
    setPushing(true)
    try {
      const res = await tasksApi.pushCode(task.id, { branchName })
      setPushResult(res)
      store.setAgentResult(task.id, res.agentResult)
    } finally {
      setPushing(false)
      setPushOpen(false)
    }
  }

  const isPushed = meta.status === 'PUSHED'

  return (
    <div className="space-y-3">
      {/* Status-Banner */}
      {isPushed ? (
        <div className="flex items-center gap-2 text-green-400 text-sm">
          <GitBranch size={14} />
          Branch <code className="font-mono">{meta.branchName}</code> gepusht
          <a href="#" onClick={() => window.electron.openExternal(meta.branchUrl!)}
             className="underline">In {meta.vcsProvider} öffnen ↗</a>
        </div>
      ) : (
        <div className="flex items-center gap-2">
          <span className="text-slate-400 text-sm">{meta.files.length} Datei(en) generiert</span>
          <button
            onClick={() => setPushOpen(true)}
            className="ml-auto flex items-center gap-1 px-3 py-1.5 bg-accent text-white rounded text-sm"
          >
            <Upload size={13} /> Code pushen
          </button>
        </div>
      )}

      {/* Datei-Liste */}
      <div>
        {meta.files.map(f => (
          <GitFileDiff
            key={f.path}
            path={f.path}
            content={f.content}
            changeType={f.changeType}
          />
        ))}
      </div>

      {/* Push-Dialog */}
      {pushOpen && (
        <PushCodeDialog
          defaultBranchName={`actor/task-${task.id.slice(0, 8)}`}
          onConfirm={handlePush}
          onClose={() => setPushOpen(false)}
          loading={pushing}
        />
      )}
    </div>
  )
}
```

### 8.8 `PushCodeDialog.tsx`

```tsx
export function PushCodeDialog({ defaultBranchName, onConfirm, onClose, loading }) {
  const [branch, setBranch] = useState(defaultBranchName)

  return (
    <div className="fixed inset-0 bg-black/60 flex items-center justify-center z-50">
      <div className="bg-slate-800 rounded-lg p-6 w-96 space-y-4">
        <h3 className="font-semibold">Code auf Branch pushen</h3>
        <div>
          <label className="text-sm text-slate-400">Branch-Name</label>
          <input
            value={branch}
            onChange={e => setBranch(e.target.value)}
            className="w-full mt-1 px-3 py-2 bg-slate-700 rounded text-sm font-mono"
            placeholder="feature/my-feature"
          />
        </div>
        <div className="flex gap-2 justify-end">
          <button onClick={onClose} className="px-4 py-2 text-sm text-slate-400">Abbrechen</button>
          <button
            onClick={() => onConfirm(branch)}
            disabled={!branch || loading}
            className="px-4 py-2 bg-accent text-white rounded text-sm flex items-center gap-2"
          >
            {loading ? <Loader2 size={14} className="animate-spin" /> : <Upload size={14} />}
            Pushen
          </button>
        </div>
      </div>
    </div>
  )
}
```

### 8.9 `DocChangesResult.tsx`

```tsx
export function DocChangesResult({ task, result }: { task: Task; result: TaskAgentResultDto }) {
  const meta = result.metadata as DocChangesMetadata
  const [applying, setApplying] = useState(false)
  const [pushing, setPushing] = useState(false)

  const handleApplyLocal = async () => {
    setApplying(true)
    try {
      for (const file of meta.docFiles) {
        await window.electron.writeFile(file.path, file.newContent)
      }
      // Status lokal aktualisieren via Store-Action
      await store.applyKbDocsLocally(task.id)
    } finally {
      setApplying(false)
    }
  }

  const handlePush = async () => {
    setPushing(true)
    try {
      await tasksApi.pushDocs(task.id, { branchName: meta.coderBranchName ?? undefined })
    } finally {
      setPushing(false)
    }
  }

  return (
    <div className="space-y-3">
      <div className="flex items-center gap-2">
        <span className="text-slate-400 text-sm">{meta.docFiles.length} Dokument(e) geändert</span>
        <div className="ml-auto flex gap-2">
          {meta.status === 'PENDING' && (
            <button onClick={handleApplyLocal} disabled={applying}
                    className="flex items-center gap-1 px-3 py-1.5 bg-slate-700 rounded text-sm">
              <FolderOpen size={13} /> Lokal anwenden
            </button>
          )}
          <button onClick={handlePush} disabled={pushing || meta.status === 'PUSHED'}
                  className="flex items-center gap-1 px-3 py-1.5 bg-accent text-white rounded text-sm">
            <Upload size={13} />
            {meta.status === 'PUSHED' ? 'Gepusht ✓' : 'Änderungen pushen'}
          </button>
        </div>
      </div>

      {meta.coderBranchName && (
        <p className="text-xs text-slate-500">
          Wird auf Branch <code>{meta.coderBranchName}</code> gepusht
        </p>
      )}

      {meta.docFiles.map(f => (
        <GitFileDiff
          key={f.path}
          path={f.path}
          content={f.newContent}
          changeType={f.changeType}
        />
      ))}
    </div>
  )
}
```

### 8.10 `DevOpsResult.tsx`

```tsx
const PR_STATUS_BADGE = {
  OPEN:   'bg-blue-900/40 text-blue-400',
  MERGED: 'bg-purple-900/40 text-purple-400',
  CLOSED: 'bg-slate-700/40 text-slate-400',
}

const PIPELINE_BADGE = {
  PENDING: 'bg-yellow-900/40 text-yellow-400',
  RUNNING: 'bg-blue-900/40 text-blue-400',
  SUCCESS: 'bg-green-900/40 text-green-400',
  FAILED:  'bg-red-900/40 text-red-400',
}

export function DevOpsResult({ task, result }: { task: Task; result: TaskAgentResultDto }) {
  const meta = result.metadata as PrStatusMetadata

  return (
    <div className="space-y-3">
      {/* PR-Info */}
      <div className="flex items-center gap-3">
        <span className={cn('text-xs px-2 py-1 rounded', PR_STATUS_BADGE[meta.prStatus])}>
          PR #{meta.prNumber} · {meta.prStatus}
        </span>
        {meta.pipelineStatus && (
          <span className={cn('text-xs px-2 py-1 rounded', PIPELINE_BADGE[meta.pipelineStatus])}>
            Pipeline: {meta.pipelineStatus}
          </span>
        )}
        <a href="#" onClick={() => window.electron.openExternal(meta.prUrl)}
           className="ml-auto text-sm text-accent underline">
          PR in {meta.vcsProvider} öffnen ↗
        </a>
      </div>

      {/* Merge-Info */}
      {meta.mergedAt && (
        <p className="text-sm text-green-400 flex items-center gap-2">
          <CheckCircle2 size={14} /> Gemergt am {formatDate(meta.mergedAt)}
          {task.column !== 'FINISH' && ' — Task wird automatisch auf FINISH gesetzt'}
        </p>
      )}

      {/* Branch-Info */}
      <p className="text-xs text-slate-500">
        Branch: <code>{meta.branchName}</code> ·
        Zuletzt geprüft: {formatDate(meta.lastCheckedAt)}
      </p>
    </div>
  )
}
```

### 8.11 Integration in `TaskDetail.tsx` / `TicketDetail.tsx`

Beide Komponenten erhalten folgende Struktur (nach dem Titel/Beschreibung-Block, **vor** dem
Kommentar-Bereich):

```tsx
// 1. Agent-Ergebnis beim Öffnen laden
useEffect(() => {
  store.loadAgentResults(task.id)
}, [task.id])

// 2. Block rendern (ersetzt den bisherigen "Agent ausführen"-Bereich)
const currentResult = store.getAgentResult(task.id, task.column as AgentRole)

<AgentResultBlock
  task={task}
  agentRole={task.column}
  result={currentResult}
  streaming={!!streamingText}
  streamingText={streamingText}
/>

// 3. "Agent ausführen"-Button bleibt, aber getrennt
<AgentActionPanel task={task} onStream={handleStream} />

// 4. Kommentare — jetzt nur USER-Kommentare (AGENT-Kommentare ausblenden)
<CommentList
  comments={task.comments.filter(c => c.authorType === 'USER')}
  onAddComment={handleAddComment}
/>
```

---

## Epic 9 — API-Erweiterungen (`tasks.ts`)

```typescript
// Neue Funktionen in work/tasks.ts:

export const agentResultsApi = {
  getAll: (taskId: string) =>
    client.get<TaskAgentResultDto[]>(`/tasks/${taskId}/agent-results`).then(r => r.data),

  get: (taskId: string, role: AgentRole) =>
    client.get<TaskAgentResultDto>(`/tasks/${taskId}/agent-result/${role}`).then(r => r.data),

  pushCode: (taskId: string, req: { branchName?: string }) =>
    client.post<PushCodeResultDto>(`/tasks/${taskId}/agent-result/push-code`, req).then(r => r.data),

  pushDocs: (taskId: string, req: { branchName?: string }) =>
    client.post<TaskAgentResultDto>(`/tasks/${taskId}/agent-result/push-docs`, req).then(r => r.data),

  getPrStatus: (taskId: string) =>
    client.get<TaskAgentResultDto>(`/tasks/${taskId}/devops/pr-status`).then(r => r.data),
}
```

---

## Implementierungsreihenfolge (empfohlen)

| Phase | Inhalt                                                   | Aufwand |
|-------|----------------------------------------------------------|---------|
| 1     | V7 Migration + Entity + Repository + GET-Endpoints       | 1 Tag   |
| 2     | Stream → AgentResult (done-Event erweitern)              | 0.5 Tag |
| 3     | Frontend: Store + AgentResultBlock + TextAgentResult     | 1 Tag   |
| 4     | Coder: CODE_DIFF + PushCodeService + CodeDiffResult      | 1.5 Tag |
| 5     | Tester: Coder-Kontext injizieren                         | 0.5 Tag |
| 6     | KB Agent: DocChangesResult + IPC writeFile               | 1.5 Tag |
| 7     | DevOps: PR-Erstellung + DevOpsScheduler + DevOpsResult   | 2 Tag   |
| 8     | V8 Migration + ProaktiverChat + DM-Erweiterung           | 1 Tag   |
| **∑** |                                                          | **9 T** |

---

## Offene Fragen / Abhängigkeiten

| # | Frage | Entscheidung notwendig von |
|---|-------|---------------------------|
| 1 | Sollen alte Agent-Kommentare migriert werden (zu agentResult)? | Product Owner |
| 2 | DevOps-Scheduler: Polling-Intervall anpassbar pro Team? | Product Owner |
| 3 | KB-Agent: lokale Dateipfade — absolut oder relativ zum App-Verzeichnis? | Developer |
| 4 | `openExternal()` IPC: Sicherheits-Allowlist für VCS-URLs? | Security |
| 5 | Agent-DMs — sollen diese auch im Team-Chat sichtbar sein? | Product Owner |
