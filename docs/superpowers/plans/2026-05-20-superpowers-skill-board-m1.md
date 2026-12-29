# Superpowers Skill Board — M1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Land the foundational schema + provider-abstraction layer needed by the Skill Board. After this milestone, the existing ACTOR Kanban still works exactly as it does today; the data model is ready for M2 to start building the new board UI and orchestrators on top.

**Architecture:** Three additions to the existing backend: (1) team-level repo + LLM + RAG config (encrypted JSON columns on `teams`), (2) `LlmProviderRegistry` + `RagProviderRegistry` that pick impls per team, (3) new empty tables (`ticket_worktree`, `ticket_conversation_message`, `ticket_artifact`) and additive columns on `tasks` for the future board. Frontend gets new "Repo / LLM / RAG" sections in the existing Team Settings page. The reference design lives at `docs/superpowers/specs/2026-05-20-superpowers-skill-board-design.md`.

**Tech Stack:** Java 21 · Spring Boot 4.0.5 · Spring Data JPA · Flyway 11 · PostgreSQL 16 + pgvector · existing `EncryptionService` (AES) · existing `LlmClient` (Anthropic, OpenAI) · React 18 + TypeScript + Zustand · Electron 32 IPC for native folder picker.

**Terminology mapping (spec → code):** "Project" in the design spec = **`Team`** entity in the codebase. Repo binding, LLM provider, RAG provider, and MCP role tags all attach to `Team`. The existing user-level fields (`users.openrouter_api_key`, `users.llm_model`, `users.llm_base_url`) are NOT touched in M1; they continue to drive ACTOR's current chat features. The Skill Board (M2+) reads from `teams`.

**Flyway version:** Database is at V2; this migration is **V3** (the spec's "V9" was a placeholder before we knew the current state).

---

## File Structure

### Backend — files to CREATE

| Path | Purpose |
|------|---------|
| `backend/src/main/resources/db/migration/V3__skill_board_foundation.sql` | Adds team config columns, MCP role enum, new ticket_* tables, additive nullable columns on tasks |
| `backend/src/main/java/com/actor/llm/LlmProviderType.java` | Enum: `ANTHROPIC`, `OPENAI_COMPATIBLE`, `OLLAMA` |
| `backend/src/main/java/com/actor/llm/LlmProviderConfig.java` | Record: `type`, `baseUrl`, `apiKey`, `model`, `maxTokens` |
| `backend/src/main/java/com/actor/llm/LlmProviderRegistry.java` | Resolves `LlmClient` impl + config per team |
| `backend/src/main/java/com/actor/llm/OllamaLlmClient.java` | OpenAI-compatible client preset to `http://localhost:11434/v1` |
| `backend/src/main/java/com/actor/integration/rag/RagProvider.java` | Interface: `List<RagChunk> search(String q, int k, UUID teamId)` |
| `backend/src/main/java/com/actor/integration/rag/RagChunk.java` | Record: `text`, `source`, `score` |
| `backend/src/main/java/com/actor/integration/rag/RagProviderConfig.java` | Record: `type` (`PGVECTOR`/`HTTP`/`MCP`), `baseUrl`, `apiKey`, `collection`, `topK` |
| `backend/src/main/java/com/actor/integration/rag/RagProviderType.java` | Enum |
| `backend/src/main/java/com/actor/integration/rag/PgVectorRagProvider.java` | Wraps existing `RagContextBuilder` |
| `backend/src/main/java/com/actor/integration/rag/HttpRagProvider.java` | OkHttp client for external RAG endpoints |
| `backend/src/main/java/com/actor/integration/rag/RagProviderRegistry.java` | Resolves `RagProvider` per team |
| `backend/src/main/java/com/actor/integration/mcp/McpRole.java` | Enum: `GIT_HOST`, `RAG`, `GENERAL` |
| `backend/src/main/java/com/actor/team/config/TeamRepoConfig.java` | Embeddable: `repoPath`, `mainBranch` |
| `backend/src/main/java/com/actor/team/config/TeamConfigController.java` | REST: GET/PUT repo/llm/rag config, POST test-connection |
| `backend/src/main/java/com/actor/team/config/TeamConfigService.java` | Business logic incl. encryption + test-connection |
| `backend/src/main/java/com/actor/team/config/TeamConfigDto.java` | DTO with masked `apiKey` |
| `backend/src/main/java/com/actor/team/config/UpdateTeamRepoRequest.java` | Validated request |
| `backend/src/main/java/com/actor/team/config/UpdateLlmConfigRequest.java` | Validated request |
| `backend/src/main/java/com/actor/team/config/UpdateRagConfigRequest.java` | Validated request |
| `backend/src/main/java/com/actor/team/config/TestConnectionResultDto.java` | `{ok, message}` |
| `backend/src/main/java/com/actor/work/task/TicketStage.java` | Enum: `IDEA, PLAN, BUILD, REVIEW, FINISH, ARCHIVED` |
| `backend/src/main/java/com/actor/work/task/CurrentSkill.java` | Enum: 7 skill values |
| `backend/src/main/java/com/actor/work/task/TicketStatus.java` | Enum: `WAITING_USER, RUNNING, STAGE_COMPLETE, ERROR, PAUSED` |
| `backend/src/main/java/com/actor/work/skill/TicketWorktree.java` | Entity + repo |
| `backend/src/main/java/com/actor/work/skill/TicketWorktreeRepository.java` | |
| `backend/src/main/java/com/actor/work/skill/TicketConversationMessage.java` | Entity + repo + Kind enum |
| `backend/src/main/java/com/actor/work/skill/TicketConversationMessageRepository.java` | |
| `backend/src/main/java/com/actor/work/skill/TicketArtifact.java` | Entity + repo + Kind enum |
| `backend/src/main/java/com/actor/work/skill/TicketArtifactRepository.java` | |

### Backend — files to MODIFY

| Path | Change |
|------|--------|
| `backend/src/main/java/com/actor/team/Team.java` | Add: `repoPath`, `mainBranch`, `llmProviderConfig` (jsonb encrypted), `ragProviderConfig` (jsonb encrypted) |
| `backend/src/main/java/com/actor/integration/mcp/McpConnection.java` | Add: `role` enum column (default `GENERAL`) |
| `backend/src/main/java/com/actor/integration/mcp/McpConnectionDto.java` | Add `role` field |
| `backend/src/main/java/com/actor/integration/mcp/CreateMcpConnectionRequest.java` | Accept optional `role` |
| `backend/src/main/java/com/actor/work/task/Task.java` | Add nullable: `stage`, `currentSkill`, `status`, `worktreeId` |
| `backend/src/main/java/com/actor/llm/LlmClient.java` | Add: `String name()` default returning class simple name; ID method |

### Frontend — files to CREATE

| Path | Purpose |
|------|---------|
| `frontend/src/main/preload/dialog.ts` | Expose `selectFolder()` IPC |
| `frontend/src/renderer/src/team/settings/RepoSettings.tsx` | Folder picker + main branch input |
| `frontend/src/renderer/src/team/settings/LlmProviderSettings.tsx` | Type select + base URL + key + model + Test Connection |
| `frontend/src/renderer/src/team/settings/RagProviderSettings.tsx` | Type select + base URL + key + collection + top K + Test |
| `frontend/src/renderer/src/team/settings/McpRoleSelect.tsx` | Role dropdown (used in MCP connection form) |
| `frontend/src/renderer/src/shared/api/teamConfig.ts` | API client (GET/PUT/test) |
| `frontend/src/renderer/src/shared/types/teamConfig.ts` | TS types matching DTOs |

### Frontend — files to MODIFY

| Path | Change |
|------|--------|
| `frontend/src/renderer/src/team/Settings.tsx` | Add three new sections (Repo, LLM, RAG); thread state |
| `frontend/src/main/index.ts` | Register `dialog:selectFolder` IPC handler |
| `frontend/src/preload/index.ts` | Re-export folder picker |
| `frontend/src/renderer/src/integration/Connectivity.tsx` | Expose `role` selector when creating/editing MCP connections |

---

## Phase A — Database migration (V3)

### Task A1: Write V3 migration SQL

**Files:**
- Create: `backend/src/main/resources/db/migration/V3__skill_board_foundation.sql`

- [ ] **Step 1: Create the migration file with full SQL**

```sql
-- ============================================================
-- V3 — Skill Board Foundation
-- Adds team-level repo/LLM/RAG config, MCP role tag,
-- new ticket_* tables, additive nullable columns on tasks.
-- Existing Kanban continues to work; new columns are unused
-- until M2.
-- ============================================================

-- 1. Team-level config columns -------------------------------
ALTER TABLE teams
    ADD COLUMN repo_path             VARCHAR(1024),
    ADD COLUMN main_branch           VARCHAR(255) DEFAULT 'main',
    ADD COLUMN llm_provider_config   TEXT,           -- AES-encrypted JSON
    ADD COLUMN rag_provider_config   TEXT;           -- AES-encrypted JSON (nullable → pgvector default)

-- 2. MCP connection role tag --------------------------------
ALTER TABLE mcp_connections
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'GENERAL'
        CHECK (role IN ('GIT_HOST', 'RAG', 'GENERAL'));

CREATE INDEX idx_mcp_role_team ON mcp_connections (team_id, role);

-- 3. Tasks: additive nullable columns ----------------------
ALTER TABLE tasks
    ADD COLUMN stage           VARCHAR(20)
        CHECK (stage IN ('IDEA','PLAN','BUILD','REVIEW','FINISH','ARCHIVED')),
    ADD COLUMN current_skill   VARCHAR(50),
    ADD COLUMN status          VARCHAR(20)
        CHECK (status IN ('WAITING_USER','RUNNING','STAGE_COMPLETE','ERROR','PAUSED')),
    ADD COLUMN worktree_id     UUID;

-- 4. New tables --------------------------------------------
CREATE TABLE ticket_worktrees (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id        UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    branch_name    VARCHAR(255) NOT NULL,
    worktree_path  VARCHAR(1024) NOT NULL,
    base_commit    VARCHAR(64),
    status         VARCHAR(20) NOT NULL DEFAULT 'CREATED'
        CHECK (status IN ('CREATED','ACTIVE','MERGED','DISCARDED')),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_worktree FOREIGN KEY (worktree_id)
        REFERENCES ticket_worktrees(id) ON DELETE SET NULL;

CREATE TABLE ticket_conversation_messages (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id      UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    stage        VARCHAR(20) NOT NULL,
    sequence_no  INTEGER NOT NULL,
    sender       VARCHAR(10) NOT NULL CHECK (sender IN ('USER','AI','SYSTEM')),
    kind         VARCHAR(30) NOT NULL,
    payload      JSONB NOT NULL,
    token_usage  JSONB,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (task_id, stage, sequence_no)
);

CREATE INDEX idx_ticket_msg_task_stage ON ticket_conversation_messages (task_id, stage, sequence_no);

CREATE TABLE ticket_artifacts (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id               UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    stage                 VARCHAR(20) NOT NULL,
    kind                  VARCHAR(30) NOT NULL
        CHECK (kind IN ('DESIGN_DOC','PLAN','CODE_DIFF','REVIEW_REPORT','FINISH_DECISION')),
    file_path             VARCHAR(1024),
    content_md            TEXT,
    content_json          JSONB,
    approved_by_user_at   TIMESTAMPTZ,
    version               INTEGER NOT NULL DEFAULT 1,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_ticket_artifact_task_kind ON ticket_artifacts (task_id, kind);
```

- [ ] **Step 2: Verify Flyway picks up the new migration**

Run: `cd backend && mvn flyway:info`
Expected: V3 listed as `Pending`.

- [ ] **Step 3: Run migration against a test database**

Run: `cd backend && mvn flyway:migrate -Dflyway.url=jdbc:postgresql://localhost:5432/actor_test -Dflyway.user=actor -Dflyway.password=actor`
Expected: `Successfully applied 1 migration to schema "public", now at version v3`.

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/resources/db/migration/V3__skill_board_foundation.sql
git commit -m "V3 — skill board foundation schema"
```

---

### Task A2: Extend Team entity with config columns

**Files:**
- Modify: `backend/src/main/java/com/actor/team/Team.java`
- Test: `backend/src/test/java/com/actor/team/TeamEntityTest.java`

- [ ] **Step 1: Write the failing test**

Create `backend/src/test/java/com/actor/team/TeamEntityTest.java`:

```java
package com.actor.team;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TeamEntityTest {

    @Test
    void team_supports_repo_binding_fields() {
        Team team = new Team();
        team.setRepoPath("/home/user/repo");
        team.setMainBranch("develop");
        team.setLlmProviderConfig("encrypted-llm-json");
        team.setRagProviderConfig("encrypted-rag-json");

        assertEquals("/home/user/repo", team.getRepoPath());
        assertEquals("develop", team.getMainBranch());
        assertEquals("encrypted-llm-json", team.getLlmProviderConfig());
        assertEquals("encrypted-rag-json", team.getRagProviderConfig());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && mvn test -Dtest=TeamEntityTest`
Expected: compilation error — `setRepoPath` not defined.

- [ ] **Step 3: Add fields to Team entity**

In `backend/src/main/java/com/actor/team/Team.java`, after the `logoUrl` field and before `createdAt`:

```java
    @Column(name = "repo_path")
    private String repoPath;

    @Column(name = "main_branch")
    private String mainBranch = "main";

    @Column(name = "llm_provider_config", columnDefinition = "text")
    private String llmProviderConfig;        // AES-encrypted JSON

    @Column(name = "rag_provider_config", columnDefinition = "text")
    private String ragProviderConfig;        // AES-encrypted JSON; null = pgvector default
```

And add getters/setters following the existing pattern:

```java
    public String getRepoPath() { return repoPath; }
    public void setRepoPath(String repoPath) { this.repoPath = repoPath; }

    public String getMainBranch() { return mainBranch; }
    public void setMainBranch(String mainBranch) { this.mainBranch = mainBranch; }

    public String getLlmProviderConfig() { return llmProviderConfig; }
    public void setLlmProviderConfig(String llmProviderConfig) { this.llmProviderConfig = llmProviderConfig; }

    public String getRagProviderConfig() { return ragProviderConfig; }
    public void setRagProviderConfig(String ragProviderConfig) { this.ragProviderConfig = ragProviderConfig; }
```

- [ ] **Step 4: Run test to verify it passes**

Run: `cd backend && mvn test -Dtest=TeamEntityTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/team/Team.java backend/src/test/java/com/actor/team/TeamEntityTest.java
git commit -m "Team — add repo/llm/rag config fields"
```

---

### Task A3: Add `role` column to McpConnection entity

**Files:**
- Create: `backend/src/main/java/com/actor/integration/mcp/McpRole.java`
- Modify: `backend/src/main/java/com/actor/integration/mcp/McpConnection.java`
- Test: `backend/src/test/java/com/actor/integration/mcp/McpRoleTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.actor.integration.mcp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class McpRoleTest {
    @Test
    void mcp_connection_defaults_to_general_role() {
        McpConnection conn = new McpConnection();
        assertEquals(McpRole.GENERAL, conn.getRole());
    }

    @Test
    void mcp_connection_can_be_tagged_git_host() {
        McpConnection conn = new McpConnection();
        conn.setRole(McpRole.GIT_HOST);
        assertEquals(McpRole.GIT_HOST, conn.getRole());
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `cd backend && mvn test -Dtest=McpRoleTest`
Expected: FAIL — `McpRole` class not found.

- [ ] **Step 3: Create the enum**

`backend/src/main/java/com/actor/integration/mcp/McpRole.java`:

```java
package com.actor.integration.mcp;

public enum McpRole {
    GIT_HOST,
    RAG,
    GENERAL
}
```

- [ ] **Step 4: Add `role` field to McpConnection**

In `backend/src/main/java/com/actor/integration/mcp/McpConnection.java`, add field and getter/setter:

```java
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private McpRole role = McpRole.GENERAL;

    public McpRole getRole() { return role; }
    public void setRole(McpRole role) { this.role = role; }
```

- [ ] **Step 5: Run test to verify it passes**

Run: `cd backend && mvn test -Dtest=McpRoleTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/actor/integration/mcp/McpRole.java backend/src/main/java/com/actor/integration/mcp/McpConnection.java backend/src/test/java/com/actor/integration/mcp/McpRoleTest.java
git commit -m "McpConnection — add role tag (GIT_HOST | RAG | GENERAL)"
```

---

### Task A4: Add additive ticket fields to Task entity

**Files:**
- Create: `backend/src/main/java/com/actor/work/task/TicketStage.java`, `CurrentSkill.java`, `TicketStatus.java`
- Modify: `backend/src/main/java/com/actor/work/task/Task.java`
- Test: `backend/src/test/java/com/actor/work/task/TaskTicketFieldsTest.java`

- [ ] **Step 1: Write the failing test**

```java
package com.actor.work.task;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TaskTicketFieldsTest {
    @Test
    void task_supports_new_ticket_fields_as_nullable() {
        Task task = new Task();
        assertNull(task.getStage());
        assertNull(task.getCurrentSkill());
        assertNull(task.getStatus());
        assertNull(task.getWorktreeId());

        task.setStage(TicketStage.IDEA);
        task.setCurrentSkill(CurrentSkill.BRAINSTORMING);
        task.setStatus(TicketStatus.WAITING_USER);
        UUID wid = UUID.randomUUID();
        task.setWorktreeId(wid);

        assertEquals(TicketStage.IDEA, task.getStage());
        assertEquals(CurrentSkill.BRAINSTORMING, task.getCurrentSkill());
        assertEquals(TicketStatus.WAITING_USER, task.getStatus());
        assertEquals(wid, task.getWorktreeId());
    }
}
```

- [ ] **Step 2: Run test — should fail with class-not-found**

Run: `cd backend && mvn test -Dtest=TaskTicketFieldsTest`

- [ ] **Step 3: Create the three enums**

`backend/src/main/java/com/actor/work/task/TicketStage.java`:

```java
package com.actor.work.task;

public enum TicketStage {
    IDEA, PLAN, BUILD, REVIEW, FINISH, ARCHIVED
}
```

`backend/src/main/java/com/actor/work/task/CurrentSkill.java`:

```java
package com.actor.work.task;

public enum CurrentSkill {
    BRAINSTORMING,
    USING_GIT_WORKTREES,
    WRITING_PLANS,
    SUBAGENT_DRIVEN_DEVELOPMENT,
    TEST_DRIVEN_DEVELOPMENT,
    REQUESTING_CODE_REVIEW,
    FINISHING_A_DEVELOPMENT_BRANCH
}
```

`backend/src/main/java/com/actor/work/task/TicketStatus.java`:

```java
package com.actor.work.task;

public enum TicketStatus {
    WAITING_USER, RUNNING, STAGE_COMPLETE, ERROR, PAUSED
}
```

- [ ] **Step 4: Add fields to Task entity**

In `backend/src/main/java/com/actor/work/task/Task.java`, add:

```java
    @Enumerated(EnumType.STRING)
    @Column(name = "stage")
    private TicketStage stage;          // null until ticket moves into the new skill board

    @Enumerated(EnumType.STRING)
    @Column(name = "current_skill")
    private CurrentSkill currentSkill;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private TicketStatus status;

    @Column(name = "worktree_id")
    private UUID worktreeId;
```

Add getters/setters:

```java
    public TicketStage getStage() { return stage; }
    public void setStage(TicketStage stage) { this.stage = stage; }

    public CurrentSkill getCurrentSkill() { return currentSkill; }
    public void setCurrentSkill(CurrentSkill currentSkill) { this.currentSkill = currentSkill; }

    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus status) { this.status = status; }

    public UUID getWorktreeId() { return worktreeId; }
    public void setWorktreeId(UUID worktreeId) { this.worktreeId = worktreeId; }
```

- [ ] **Step 5: Run test to verify it passes**

Run: `cd backend && mvn test -Dtest=TaskTicketFieldsTest`
Expected: PASS.

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/actor/work/task/TicketStage.java backend/src/main/java/com/actor/work/task/CurrentSkill.java backend/src/main/java/com/actor/work/task/TicketStatus.java backend/src/main/java/com/actor/work/task/Task.java backend/src/test/java/com/actor/work/task/TaskTicketFieldsTest.java
git commit -m "Task — add nullable stage/currentSkill/status/worktreeId for skill board"
```

---

### Task A5: New ticket_worktree entity + repository

**Files:**
- Create: `backend/src/main/java/com/actor/work/skill/TicketWorktree.java`
- Create: `backend/src/main/java/com/actor/work/skill/WorktreeStatus.java`
- Create: `backend/src/main/java/com/actor/work/skill/TicketWorktreeRepository.java`
- Test: `backend/src/test/java/com/actor/work/skill/TicketWorktreeRepositoryIT.java`

- [ ] **Step 1: Write the failing integration test**

```java
package com.actor.work.skill;

import com.actor.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TicketWorktreeRepositoryIT extends AbstractIntegrationTest {
    @Autowired TicketWorktreeRepository repo;

    @Test
    void can_persist_and_load_worktree() {
        TicketWorktree wt = new TicketWorktree();
        wt.setTaskId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        wt.setBranchName("feat/T-1-test");
        wt.setWorktreePath("/tmp/actor-worktrees/T-1");
        wt.setStatus(WorktreeStatus.CREATED);

        TicketWorktree saved = repo.save(wt);
        assertNotNull(saved.getId());
        assertEquals("feat/T-1-test", repo.findById(saved.getId()).orElseThrow().getBranchName());
    }
}
```

Note: this test will fail without a `tasks` row matching the task_id FK. Add a fixture task in `AbstractIntegrationTest` if not already, OR use `@DirtiesContext` with `referentialIntegrity off` for this test. If the existing `AbstractIntegrationTest` already seeds a task, use that ID. Otherwise add a brief `@BeforeEach` that creates a task via `TaskRepository`.

- [ ] **Step 2: Run test — expect failure**

Run: `cd backend && mvn test -Dtest=TicketWorktreeRepositoryIT`
Expected: FAIL — `TicketWorktree` class not found.

- [ ] **Step 3: Create the entity**

`backend/src/main/java/com/actor/work/skill/WorktreeStatus.java`:

```java
package com.actor.work.skill;

public enum WorktreeStatus { CREATED, ACTIVE, MERGED, DISCARDED }
```

`backend/src/main/java/com/actor/work/skill/TicketWorktree.java`:

```java
package com.actor.work.skill;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ticket_worktrees")
public class TicketWorktree {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Column(name = "branch_name", nullable = false)
    private String branchName;

    @Column(name = "worktree_path", nullable = false)
    private String worktreePath;

    @Column(name = "base_commit")
    private String baseCommit;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private WorktreeStatus status = WorktreeStatus.CREATED;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    // getters/setters
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getTaskId() { return taskId; }
    public void setTaskId(UUID taskId) { this.taskId = taskId; }
    public String getBranchName() { return branchName; }
    public void setBranchName(String branchName) { this.branchName = branchName; }
    public String getWorktreePath() { return worktreePath; }
    public void setWorktreePath(String worktreePath) { this.worktreePath = worktreePath; }
    public String getBaseCommit() { return baseCommit; }
    public void setBaseCommit(String baseCommit) { this.baseCommit = baseCommit; }
    public WorktreeStatus getStatus() { return status; }
    public void setStatus(WorktreeStatus status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
```

`backend/src/main/java/com/actor/work/skill/TicketWorktreeRepository.java`:

```java
package com.actor.work.skill;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface TicketWorktreeRepository extends JpaRepository<TicketWorktree, UUID> {
    Optional<TicketWorktree> findByTaskId(UUID taskId);
}
```

- [ ] **Step 4: Run test to verify pass**

Run: `cd backend && mvn test -Dtest=TicketWorktreeRepositoryIT`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/work/skill/ backend/src/test/java/com/actor/work/skill/
git commit -m "TicketWorktree entity + repository"
```

---

### Task A6: New ticket_conversation_message entity + repository

**Files:**
- Create: `backend/src/main/java/com/actor/work/skill/TicketConversationMessage.java`
- Create: `backend/src/main/java/com/actor/work/skill/MessageSender.java`, `MessageKind.java`
- Create: `backend/src/main/java/com/actor/work/skill/TicketConversationMessageRepository.java`
- Test: `backend/src/test/java/com/actor/work/skill/TicketConversationMessageRepositoryIT.java`

- [ ] **Step 1: Write the failing test**

```java
package com.actor.work.skill;

import com.actor.AbstractIntegrationTest;
import com.actor.work.task.TicketStage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TicketConversationMessageRepositoryIT extends AbstractIntegrationTest {
    @Autowired TicketConversationMessageRepository repo;

    @Test
    void persists_and_orders_by_sequence_no() {
        UUID taskId = UUID.fromString("00000000-0000-0000-0000-000000000001");

        TicketConversationMessage m1 = newMsg(taskId, 1, MessageSender.USER, MessageKind.TEXT, "{\"text\":\"hi\"}");
        TicketConversationMessage m2 = newMsg(taskId, 2, MessageSender.AI,   MessageKind.TEXT, "{\"text\":\"hello\"}");
        repo.saveAll(List.of(m1, m2));

        List<TicketConversationMessage> ordered =
            repo.findByTaskIdAndStageOrderBySequenceNoAsc(taskId, TicketStage.IDEA);
        assertEquals(2, ordered.size());
        assertEquals(1, ordered.get(0).getSequenceNo());
    }

    private TicketConversationMessage newMsg(UUID taskId, int seq, MessageSender s, MessageKind k, String payload) {
        TicketConversationMessage m = new TicketConversationMessage();
        m.setTaskId(taskId);
        m.setStage(TicketStage.IDEA);
        m.setSequenceNo(seq);
        m.setSender(s);
        m.setKind(k);
        m.setPayload(payload);
        return m;
    }
}
```

- [ ] **Step 2: Run test, expect failure**

Run: `cd backend && mvn test -Dtest=TicketConversationMessageRepositoryIT`

- [ ] **Step 3: Create enums + entity + repo**

`backend/src/main/java/com/actor/work/skill/MessageSender.java`:

```java
package com.actor.work.skill;

public enum MessageSender { USER, AI, SYSTEM }
```

`backend/src/main/java/com/actor/work/skill/MessageKind.java`:

```java
package com.actor.work.skill;

public enum MessageKind {
    TEXT,
    QUESTION_CHOICE,
    ARTIFACT_REF,
    TOOL_CALL,
    TOOL_RESULT,
    BUILD_PROGRESS,
    STAGE_TRANSITION,
    ERROR
}
```

`backend/src/main/java/com/actor/work/skill/TicketConversationMessage.java`:

```java
package com.actor.work.skill;

import com.actor.work.task.TicketStage;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ticket_conversation_messages",
       uniqueConstraints = @UniqueConstraint(columnNames = {"task_id", "stage", "sequence_no"}))
public class TicketConversationMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStage stage;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageSender sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MessageKind kind;

    @Column(columnDefinition = "jsonb", nullable = false)
    private String payload;

    @Column(name = "token_usage", columnDefinition = "jsonb")
    private String tokenUsage;

    @CreationTimestamp
    private Instant createdAt;

    // getters/setters (omitted here for brevity — implement standard pattern)
    public UUID getId() { return id; }
    public UUID getTaskId() { return taskId; }
    public void setTaskId(UUID taskId) { this.taskId = taskId; }
    public TicketStage getStage() { return stage; }
    public void setStage(TicketStage stage) { this.stage = stage; }
    public int getSequenceNo() { return sequenceNo; }
    public void setSequenceNo(int sequenceNo) { this.sequenceNo = sequenceNo; }
    public MessageSender getSender() { return sender; }
    public void setSender(MessageSender sender) { this.sender = sender; }
    public MessageKind getKind() { return kind; }
    public void setKind(MessageKind kind) { this.kind = kind; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public String getTokenUsage() { return tokenUsage; }
    public void setTokenUsage(String tokenUsage) { this.tokenUsage = tokenUsage; }
    public Instant getCreatedAt() { return createdAt; }
}
```

> **Note:** The `columnDefinition = "jsonb"` annotation requires Hibernate's JSONB support. ACTOR's existing JPA setup already handles JSONB if `RagContextBuilder` does — verify with grep `jsonb` in existing entities. If not, use plain `text` and parse at the service layer for M1.

`backend/src/main/java/com/actor/work/skill/TicketConversationMessageRepository.java`:

```java
package com.actor.work.skill;

import com.actor.work.task.TicketStage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TicketConversationMessageRepository extends JpaRepository<TicketConversationMessage, UUID> {
    List<TicketConversationMessage> findByTaskIdAndStageOrderBySequenceNoAsc(UUID taskId, TicketStage stage);
}
```

- [ ] **Step 4: Run test, verify pass**

Run: `cd backend && mvn test -Dtest=TicketConversationMessageRepositoryIT`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/work/skill/MessageSender.java backend/src/main/java/com/actor/work/skill/MessageKind.java backend/src/main/java/com/actor/work/skill/TicketConversationMessage.java backend/src/main/java/com/actor/work/skill/TicketConversationMessageRepository.java backend/src/test/java/com/actor/work/skill/TicketConversationMessageRepositoryIT.java
git commit -m "TicketConversationMessage entity + repository"
```

---

### Task A7: New ticket_artifact entity + repository

**Files:**
- Create: `backend/src/main/java/com/actor/work/skill/TicketArtifact.java`
- Create: `backend/src/main/java/com/actor/work/skill/ArtifactKind.java`
- Create: `backend/src/main/java/com/actor/work/skill/TicketArtifactRepository.java`
- Test: `backend/src/test/java/com/actor/work/skill/TicketArtifactRepositoryIT.java`

- [ ] **Step 1: Failing test**

```java
package com.actor.work.skill;

import com.actor.AbstractIntegrationTest;
import com.actor.work.task.TicketStage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class TicketArtifactRepositoryIT extends AbstractIntegrationTest {
    @Autowired TicketArtifactRepository repo;

    @Test
    void persists_design_doc_artifact() {
        UUID taskId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        TicketArtifact a = new TicketArtifact();
        a.setTaskId(taskId);
        a.setStage(TicketStage.IDEA);
        a.setKind(ArtifactKind.DESIGN_DOC);
        a.setFilePath("docs/superpowers/specs/test.md");
        a.setContentMd("# Test design");

        TicketArtifact saved = repo.save(a);
        assertNotNull(saved.getId());
        assertEquals(1, saved.getVersion());
        assertEquals("# Test design", repo.findById(saved.getId()).orElseThrow().getContentMd());
    }
}
```

- [ ] **Step 2: Run, expect fail**

Run: `cd backend && mvn test -Dtest=TicketArtifactRepositoryIT`

- [ ] **Step 3: Create**

`backend/src/main/java/com/actor/work/skill/ArtifactKind.java`:

```java
package com.actor.work.skill;

public enum ArtifactKind {
    DESIGN_DOC,
    PLAN,
    CODE_DIFF,
    REVIEW_REPORT,
    FINISH_DECISION
}
```

`backend/src/main/java/com/actor/work/skill/TicketArtifact.java`:

```java
package com.actor.work.skill;

import com.actor.work.task.TicketStage;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ticket_artifacts")
public class TicketArtifact {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "task_id", nullable = false)
    private UUID taskId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TicketStage stage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ArtifactKind kind;

    @Column(name = "file_path")
    private String filePath;

    @Column(name = "content_md", columnDefinition = "text")
    private String contentMd;

    @Column(name = "content_json", columnDefinition = "jsonb")
    private String contentJson;

    @Column(name = "approved_by_user_at")
    private Instant approvedByUserAt;

    @Column(nullable = false)
    private int version = 1;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    // getters/setters (standard pattern)
    public UUID getId() { return id; }
    public UUID getTaskId() { return taskId; }
    public void setTaskId(UUID taskId) { this.taskId = taskId; }
    public TicketStage getStage() { return stage; }
    public void setStage(TicketStage stage) { this.stage = stage; }
    public ArtifactKind getKind() { return kind; }
    public void setKind(ArtifactKind kind) { this.kind = kind; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public String getContentMd() { return contentMd; }
    public void setContentMd(String contentMd) { this.contentMd = contentMd; }
    public String getContentJson() { return contentJson; }
    public void setContentJson(String contentJson) { this.contentJson = contentJson; }
    public Instant getApprovedByUserAt() { return approvedByUserAt; }
    public void setApprovedByUserAt(Instant approvedByUserAt) { this.approvedByUserAt = approvedByUserAt; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
```

`backend/src/main/java/com/actor/work/skill/TicketArtifactRepository.java`:

```java
package com.actor.work.skill;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TicketArtifactRepository extends JpaRepository<TicketArtifact, UUID> {
    List<TicketArtifact> findByTaskIdOrderByCreatedAtAsc(UUID taskId);
    List<TicketArtifact> findByTaskIdAndKind(UUID taskId, ArtifactKind kind);
}
```

- [ ] **Step 4: Run, verify pass**

Run: `cd backend && mvn test -Dtest=TicketArtifactRepositoryIT`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/work/skill/ArtifactKind.java backend/src/main/java/com/actor/work/skill/TicketArtifact.java backend/src/main/java/com/actor/work/skill/TicketArtifactRepository.java backend/src/test/java/com/actor/work/skill/TicketArtifactRepositoryIT.java
git commit -m "TicketArtifact entity + repository"
```

---

## Phase B — LLM provider abstraction

The existing `LlmClient` interface (`backend/.../llm/LlmClient.java`) already has `chat`, `chatStream`, and `chatWithTools` — we don't need a new interface. What we add: (1) a typed `LlmProviderConfig` record, (2) a `LlmProviderType` enum, (3) an `OllamaLlmClient` impl, and (4) a `LlmProviderRegistry` that picks the right impl + config per team.

### Task B1: `LlmProviderType` enum and `LlmProviderConfig` record

**Files:**
- Create: `backend/src/main/java/com/actor/llm/LlmProviderType.java`
- Create: `backend/src/main/java/com/actor/llm/LlmProviderConfig.java`
- Test: `backend/src/test/java/com/actor/llm/LlmProviderConfigTest.java`

- [ ] **Step 1: Failing test**

```java
package com.actor.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LlmProviderConfigTest {
    @Test
    void serializes_and_deserializes_round_trip() throws Exception {
        ObjectMapper m = new ObjectMapper();
        LlmProviderConfig cfg = new LlmProviderConfig(
            LlmProviderType.OPENAI_COMPATIBLE,
            "https://openrouter.ai/api/v1",
            "sk-xxx",
            "anthropic/claude-3.5-sonnet",
            4096
        );
        String json = m.writeValueAsString(cfg);
        LlmProviderConfig back = m.readValue(json, LlmProviderConfig.class);
        assertEquals(cfg, back);
    }
}
```

- [ ] **Step 2: Run, expect fail**

Run: `cd backend && mvn test -Dtest=LlmProviderConfigTest`

- [ ] **Step 3: Create files**

`backend/src/main/java/com/actor/llm/LlmProviderType.java`:

```java
package com.actor.llm;

public enum LlmProviderType {
    ANTHROPIC,
    OPENAI_COMPATIBLE,   // OpenRouter, LiteLLM, vLLM, Together, Groq, etc.
    OLLAMA
}
```

`backend/src/main/java/com/actor/llm/LlmProviderConfig.java`:

```java
package com.actor.llm;

public record LlmProviderConfig(
    LlmProviderType type,
    String baseUrl,        // null = use provider default
    String apiKey,         // sensitive; always encrypted at rest
    String model,
    Integer maxTokens
) {}
```

- [ ] **Step 4: Run, verify pass**

Run: `cd backend && mvn test -Dtest=LlmProviderConfigTest`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/llm/LlmProviderType.java backend/src/main/java/com/actor/llm/LlmProviderConfig.java backend/src/test/java/com/actor/llm/LlmProviderConfigTest.java
git commit -m "LlmProviderConfig + LlmProviderType"
```

---

### Task B2: `OllamaLlmClient` impl

Ollama exposes an OpenAI-compatible API at `http://localhost:11434/v1`. We subclass the existing `OpenAiLlmClient` and override the default base URL.

**Files:**
- Create: `backend/src/main/java/com/actor/llm/OllamaLlmClient.java`
- Test: `backend/src/test/java/com/actor/llm/OllamaLlmClientTest.java`

- [ ] **Step 1: Failing test**

```java
package com.actor.llm;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OllamaLlmClientTest {
    @Test
    void default_base_url_is_local_ollama() {
        OllamaLlmClient client = new OllamaLlmClient();
        assertEquals("http://localhost:11434/v1", client.defaultBaseUrl());
    }
}
```

- [ ] **Step 2: Run, fail**

Run: `cd backend && mvn test -Dtest=OllamaLlmClientTest`

- [ ] **Step 3: First, inspect `OpenAiLlmClient` to confirm whether `defaultBaseUrl()` exists or whether base URL is passed as a constructor argument**

Run: `grep -n "baseUrl\|base_url\|http" backend/src/main/java/com/actor/llm/OpenAiLlmClient.java | head -20`

If `OpenAiLlmClient` accepts the base URL via constructor (likely), then `OllamaLlmClient` does the same with a default. Adjust this task accordingly.

- [ ] **Step 4: Implement** (assuming `OpenAiLlmClient` has constructor `OpenAiLlmClient(String baseUrl)`)

`backend/src/main/java/com/actor/llm/OllamaLlmClient.java`:

```java
package com.actor.llm;

import org.springframework.stereotype.Component;

@Component
public class OllamaLlmClient extends OpenAiLlmClient {
    public static final String DEFAULT_BASE_URL = "http://localhost:11434/v1";

    public OllamaLlmClient() {
        super(DEFAULT_BASE_URL);
    }

    public String defaultBaseUrl() { return DEFAULT_BASE_URL; }
}
```

> If `OpenAiLlmClient` does not take a base URL via constructor, write a thin wrapper that delegates and overrides only the endpoint, rather than subclass.

- [ ] **Step 5: Run, verify pass**

Run: `cd backend && mvn test -Dtest=OllamaLlmClientTest`

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/actor/llm/OllamaLlmClient.java backend/src/test/java/com/actor/llm/OllamaLlmClientTest.java
git commit -m "OllamaLlmClient — OpenAI-compatible client for local Ollama"
```

---

### Task B3: `LlmProviderRegistry`

**Files:**
- Create: `backend/src/main/java/com/actor/llm/LlmProviderRegistry.java`
- Test: `backend/src/test/java/com/actor/llm/LlmProviderRegistryTest.java`

The registry resolves `(team) -> (LlmClient, LlmProviderConfig)` by decrypting `teams.llm_provider_config` and picking the impl by type.

- [ ] **Step 1: Failing test**

```java
package com.actor.llm;

import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LlmProviderRegistryTest {
    EncryptionService enc;
    TeamRepository teamRepo;
    AnthropicLlmClient anthropic;
    OpenAiLlmClient openai;
    OllamaLlmClient ollama;
    LlmProviderRegistry registry;
    ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        enc = Mockito.mock(EncryptionService.class);
        teamRepo = Mockito.mock(TeamRepository.class);
        anthropic = Mockito.mock(AnthropicLlmClient.class);
        openai = Mockito.mock(OpenAiLlmClient.class);
        ollama = Mockito.mock(OllamaLlmClient.class);
        registry = new LlmProviderRegistry(enc, teamRepo, anthropic, openai, ollama, mapper);
    }

    @Test
    void resolves_openai_compatible_for_team() throws Exception {
        UUID teamId = UUID.randomUUID();
        Team team = new Team();
        LlmProviderConfig cfg = new LlmProviderConfig(
            LlmProviderType.OPENAI_COMPATIBLE,
            "https://openrouter.ai/api/v1",
            "sk-xxx", "anthropic/claude-3.5-sonnet", 4096);
        team.setLlmProviderConfig("encrypted-blob");

        Mockito.when(teamRepo.findById(teamId)).thenReturn(Optional.of(team));
        Mockito.when(enc.decrypt("encrypted-blob")).thenReturn(mapper.writeValueAsString(cfg));

        ResolvedLlm resolved = registry.resolveForTeam(teamId);
        assertSame(openai, resolved.client());
        assertEquals(cfg, resolved.config());
    }

    @Test
    void throws_when_team_has_no_config() {
        UUID teamId = UUID.randomUUID();
        Team team = new Team(); // no llmProviderConfig set
        Mockito.when(teamRepo.findById(teamId)).thenReturn(Optional.of(team));
        assertThrows(IllegalStateException.class, () -> registry.resolveForTeam(teamId));
    }
}
```

- [ ] **Step 2: Run, fail**

Run: `cd backend && mvn test -Dtest=LlmProviderRegistryTest`

- [ ] **Step 3: Implement**

`backend/src/main/java/com/actor/llm/ResolvedLlm.java`:

```java
package com.actor.llm;

public record ResolvedLlm(LlmClient client, LlmProviderConfig config) {}
```

`backend/src/main/java/com/actor/llm/LlmProviderRegistry.java`:

```java
package com.actor.llm;

import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class LlmProviderRegistry {

    private final EncryptionService enc;
    private final TeamRepository teamRepo;
    private final AnthropicLlmClient anthropic;
    private final OpenAiLlmClient openai;
    private final OllamaLlmClient ollama;
    private final ObjectMapper mapper;

    public LlmProviderRegistry(EncryptionService enc, TeamRepository teamRepo,
                               AnthropicLlmClient anthropic, OpenAiLlmClient openai,
                               OllamaLlmClient ollama, ObjectMapper mapper) {
        this.enc = enc;
        this.teamRepo = teamRepo;
        this.anthropic = anthropic;
        this.openai = openai;
        this.ollama = ollama;
        this.mapper = mapper;
    }

    public ResolvedLlm resolveForTeam(UUID teamId) {
        Team team = teamRepo.findById(teamId)
            .orElseThrow(() -> new IllegalArgumentException("Team not found: " + teamId));
        if (team.getLlmProviderConfig() == null) {
            throw new IllegalStateException("Team " + teamId + " has no LLM provider configured.");
        }
        LlmProviderConfig cfg = decode(team.getLlmProviderConfig());
        LlmClient client = switch (cfg.type()) {
            case ANTHROPIC         -> anthropic;
            case OPENAI_COMPATIBLE -> openai;
            case OLLAMA            -> ollama;
        };
        return new ResolvedLlm(client, cfg);
    }

    private LlmProviderConfig decode(String encryptedJson) {
        try {
            return mapper.readValue(enc.decrypt(encryptedJson), LlmProviderConfig.class);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decode LLM provider config", e);
        }
    }
}
```

- [ ] **Step 4: Run, verify**

Run: `cd backend && mvn test -Dtest=LlmProviderRegistryTest`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/llm/ResolvedLlm.java backend/src/main/java/com/actor/llm/LlmProviderRegistry.java backend/src/test/java/com/actor/llm/LlmProviderRegistryTest.java
git commit -m "LlmProviderRegistry — resolve client + config per team"
```

---

## Phase C — RAG provider abstraction

### Task C1: `RagProvider` interface + `RagChunk` + config types

**Files:**
- Create: `backend/src/main/java/com/actor/integration/rag/RagProvider.java`
- Create: `backend/src/main/java/com/actor/integration/rag/RagChunk.java`
- Create: `backend/src/main/java/com/actor/integration/rag/RagProviderType.java`
- Create: `backend/src/main/java/com/actor/integration/rag/RagProviderConfig.java`
- Test: `backend/src/test/java/com/actor/integration/rag/RagProviderConfigTest.java`

- [ ] **Step 1: Failing test**

```java
package com.actor.integration.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RagProviderConfigTest {
    @Test
    void pgvector_default_is_minimal_config() throws Exception {
        ObjectMapper m = new ObjectMapper();
        RagProviderConfig cfg = new RagProviderConfig(RagProviderType.PGVECTOR, null, null, null, 5);
        String json = m.writeValueAsString(cfg);
        assertEquals(cfg, m.readValue(json, RagProviderConfig.class));
    }

    @Test
    void http_provider_carries_base_url_and_key() {
        RagProviderConfig cfg = new RagProviderConfig(
            RagProviderType.HTTP, "https://rag.example.com", "key", "my-collection", 10);
        assertEquals("my-collection", cfg.collection());
        assertEquals(10, cfg.topK());
    }
}
```

- [ ] **Step 2: Run, fail**

Run: `cd backend && mvn test -Dtest=RagProviderConfigTest`

- [ ] **Step 3: Create**

```java
// RagChunk.java
package com.actor.integration.rag;
public record RagChunk(String text, String source, double score) {}
```

```java
// RagProviderType.java
package com.actor.integration.rag;
public enum RagProviderType { PGVECTOR, HTTP, MCP }
```

```java
// RagProviderConfig.java
package com.actor.integration.rag;
public record RagProviderConfig(
    RagProviderType type,
    String baseUrl,
    String apiKey,
    String collection,
    int topK
) {}
```

```java
// RagProvider.java
package com.actor.integration.rag;

import java.util.List;
import java.util.UUID;

public interface RagProvider {
    String name();
    List<RagChunk> search(String query, int topK, UUID teamId);
}
```

- [ ] **Step 4: Pass test**

Run: `cd backend && mvn test -Dtest=RagProviderConfigTest`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/integration/rag/RagChunk.java backend/src/main/java/com/actor/integration/rag/RagProviderType.java backend/src/main/java/com/actor/integration/rag/RagProviderConfig.java backend/src/main/java/com/actor/integration/rag/RagProvider.java backend/src/test/java/com/actor/integration/rag/RagProviderConfigTest.java
git commit -m "RagProvider interface + config types"
```

---

### Task C2: `PgVectorRagProvider` (wraps existing `RagContextBuilder`)

**Files:**
- Create: `backend/src/main/java/com/actor/integration/rag/PgVectorRagProvider.java`
- Test: `backend/src/test/java/com/actor/integration/rag/PgVectorRagProviderTest.java`

- [ ] **Step 1: First inspect `RagContextBuilder`** to understand its current method signature

Run: `grep -n "public " backend/src/main/java/com/actor/integration/rag/RagContextBuilder.java`

Confirm the method that takes a query + team and returns ranked chunks. Adapt the wrapper accordingly. For this plan we assume it has `List<EmbeddingDocument> search(String query, UUID teamId, int topK)` — adjust step 3 if the actual signature differs.

- [ ] **Step 2: Write failing test**

```java
package com.actor.integration.rag;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class PgVectorRagProviderTest {
    @Test
    void delegates_to_RagContextBuilder_and_maps_to_chunks() {
        RagContextBuilder ctxBuilder = Mockito.mock(RagContextBuilder.class);
        UUID teamId = UUID.randomUUID();

        EmbeddingDocument doc = Mockito.mock(EmbeddingDocument.class);
        Mockito.when(doc.getContent()).thenReturn("hello");
        Mockito.when(doc.getSource()).thenReturn("docs/x.md");

        Mockito.when(ctxBuilder.search("q", teamId, 5)).thenReturn(List.of(doc));

        PgVectorRagProvider provider = new PgVectorRagProvider(ctxBuilder);
        List<RagChunk> chunks = provider.search("q", 5, teamId);

        assertEquals(1, chunks.size());
        assertEquals("hello", chunks.get(0).text());
        assertEquals("docs/x.md", chunks.get(0).source());
    }
}
```

- [ ] **Step 3: Run, expect fail**

Run: `cd backend && mvn test -Dtest=PgVectorRagProviderTest`

- [ ] **Step 4: Implement**

```java
package com.actor.integration.rag;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class PgVectorRagProvider implements RagProvider {

    private final RagContextBuilder ctxBuilder;

    public PgVectorRagProvider(RagContextBuilder ctxBuilder) {
        this.ctxBuilder = ctxBuilder;
    }

    @Override
    public String name() { return "pgvector"; }

    @Override
    public List<RagChunk> search(String query, int topK, UUID teamId) {
        return ctxBuilder.search(query, teamId, topK).stream()
            .map(doc -> new RagChunk(doc.getContent(), doc.getSource(), 0.0))
            .toList();
    }
}
```

- [ ] **Step 5: Run, pass**

Run: `cd backend && mvn test -Dtest=PgVectorRagProviderTest`

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/com/actor/integration/rag/PgVectorRagProvider.java backend/src/test/java/com/actor/integration/rag/PgVectorRagProviderTest.java
git commit -m "PgVectorRagProvider — wraps existing RagContextBuilder"
```

---

### Task C3: `HttpRagProvider`

Calls a user-supplied HTTP endpoint: `POST {baseUrl}/search` with `{query, top_k, collection}`, expects JSON `{chunks: [{text, source, score}]}`.

**Files:**
- Create: `backend/src/main/java/com/actor/integration/rag/HttpRagProvider.java`
- Test: `backend/src/test/java/com/actor/integration/rag/HttpRagProviderTest.java`

- [ ] **Step 1: Failing test using MockWebServer**

```java
package com.actor.integration.rag;

import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HttpRagProviderTest {
    MockWebServer server;
    HttpRagProvider provider;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        provider = new HttpRagProvider(new OkHttpClient(), new com.fasterxml.jackson.databind.ObjectMapper());
    }

    @AfterEach
    void tearDown() throws Exception { server.shutdown(); }

    @Test
    void posts_query_and_parses_chunks() throws Exception {
        server.enqueue(new MockResponse()
            .setHeader("Content-Type", "application/json")
            .setBody("{\"chunks\":[{\"text\":\"hi\",\"source\":\"x.md\",\"score\":0.9}]}"));

        RagProviderConfig cfg = new RagProviderConfig(
            RagProviderType.HTTP,
            server.url("/").toString().replaceAll("/$",""),
            "secret",
            "my-coll",
            3);

        List<RagChunk> chunks = provider.search("q", 3, UUID.randomUUID(), cfg);
        assertEquals(1, chunks.size());
        assertEquals("hi", chunks.get(0).text());
    }
}
```

- [ ] **Step 2: Run, fail**

Run: `cd backend && mvn test -Dtest=HttpRagProviderTest`

- [ ] **Step 3: Implement**

```java
package com.actor.integration.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Calls a user-supplied HTTP endpoint compatible with the simple
 * { query, top_k, collection } → { chunks: [...] } shape.
 * NOTE: cannot implement RagProvider.search(String,int,UUID) directly because
 *       config is per-team and resolved via RagProviderRegistry. The registry
 *       calls search(...,cfg) variant.
 */
@Component
public class HttpRagProvider {

    private static final MediaType JSON = MediaType.parse("application/json");

    private final OkHttpClient http;
    private final ObjectMapper mapper;

    public HttpRagProvider(OkHttpClient http, ObjectMapper mapper) {
        this.http = http;
        this.mapper = mapper;
    }

    public String name() { return "http"; }

    public List<RagChunk> search(String query, int topK, UUID teamId, RagProviderConfig cfg) {
        try {
            String body = mapper.writeValueAsString(java.util.Map.of(
                "query", query,
                "top_k", topK,
                "collection", cfg.collection()
            ));
            Request.Builder req = new Request.Builder()
                .url(cfg.baseUrl() + "/search")
                .post(RequestBody.create(body, JSON));
            if (cfg.apiKey() != null) req.header("Authorization", "Bearer " + cfg.apiKey());

            try (Response resp = http.newCall(req.build()).execute()) {
                if (!resp.isSuccessful()) throw new IOException("HTTP RAG " + resp.code());
                var payload = mapper.readTree(resp.body().byteStream());
                var arr = payload.path("chunks");
                java.util.List<RagChunk> out = new java.util.ArrayList<>();
                for (var node : arr) {
                    out.add(new RagChunk(
                        node.path("text").asText(),
                        node.path("source").asText(),
                        node.path("score").asDouble()
                    ));
                }
                return out;
            }
        } catch (IOException e) {
            throw new RuntimeException("HTTP RAG search failed", e);
        }
    }
}
```

- [ ] **Step 4: Run, pass**

Run: `cd backend && mvn test -Dtest=HttpRagProviderTest`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/integration/rag/HttpRagProvider.java backend/src/test/java/com/actor/integration/rag/HttpRagProviderTest.java
git commit -m "HttpRagProvider — external RAG endpoint"
```

---

### Task C4: `RagProviderRegistry`

**Files:**
- Create: `backend/src/main/java/com/actor/integration/rag/RagProviderRegistry.java`
- Test: `backend/src/test/java/com/actor/integration/rag/RagProviderRegistryTest.java`

- [ ] **Step 1: Failing test**

```java
package com.actor.integration.rag;

import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RagProviderRegistryTest {

    @Test
    void uses_pgvector_when_team_has_no_rag_config() {
        EncryptionService enc = Mockito.mock(EncryptionService.class);
        TeamRepository repo = Mockito.mock(TeamRepository.class);
        PgVectorRagProvider pg = Mockito.mock(PgVectorRagProvider.class);
        HttpRagProvider http = Mockito.mock(HttpRagProvider.class);

        UUID teamId = UUID.randomUUID();
        Team team = new Team(); // null rag_provider_config
        Mockito.when(repo.findById(teamId)).thenReturn(Optional.of(team));
        Mockito.when(pg.search("q", 5, teamId)).thenReturn(List.of(new RagChunk("a","b",0.1)));

        RagProviderRegistry reg = new RagProviderRegistry(enc, repo, pg, http, new ObjectMapper());
        List<RagChunk> chunks = reg.search("q", 5, teamId);
        assertEquals(1, chunks.size());
    }

    @Test
    void dispatches_to_http_when_configured() throws Exception {
        EncryptionService enc = Mockito.mock(EncryptionService.class);
        TeamRepository repo = Mockito.mock(TeamRepository.class);
        PgVectorRagProvider pg = Mockito.mock(PgVectorRagProvider.class);
        HttpRagProvider http = Mockito.mock(HttpRagProvider.class);
        ObjectMapper mapper = new ObjectMapper();

        UUID teamId = UUID.randomUUID();
        RagProviderConfig cfg = new RagProviderConfig(RagProviderType.HTTP, "https://x", "k", "c", 7);
        Team team = new Team();
        team.setRagProviderConfig("encrypted");

        Mockito.when(repo.findById(teamId)).thenReturn(Optional.of(team));
        Mockito.when(enc.decrypt("encrypted")).thenReturn(mapper.writeValueAsString(cfg));
        Mockito.when(http.search("q", 7, teamId, cfg)).thenReturn(List.of(new RagChunk("h","s",0.5)));

        RagProviderRegistry reg = new RagProviderRegistry(enc, repo, pg, http, mapper);
        List<RagChunk> out = reg.search("q", 7, teamId);
        assertEquals("h", out.get(0).text());
    }
}
```

- [ ] **Step 2: Run, fail**

Run: `cd backend && mvn test -Dtest=RagProviderRegistryTest`

- [ ] **Step 3: Implement**

```java
package com.actor.integration.rag;

import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
public class RagProviderRegistry {

    private final EncryptionService enc;
    private final TeamRepository teamRepo;
    private final PgVectorRagProvider pgvector;
    private final HttpRagProvider http;
    private final ObjectMapper mapper;

    public RagProviderRegistry(EncryptionService enc, TeamRepository teamRepo,
                                PgVectorRagProvider pgvector, HttpRagProvider http, ObjectMapper mapper) {
        this.enc = enc;
        this.teamRepo = teamRepo;
        this.pgvector = pgvector;
        this.http = http;
        this.mapper = mapper;
    }

    public List<RagChunk> search(String query, int topK, UUID teamId) {
        Team team = teamRepo.findById(teamId)
            .orElseThrow(() -> new IllegalArgumentException("Team not found: " + teamId));

        if (team.getRagProviderConfig() == null) {
            return pgvector.search(query, topK, teamId);
        }

        RagProviderConfig cfg = decode(team.getRagProviderConfig());
        return switch (cfg.type()) {
            case PGVECTOR -> pgvector.search(query, topK, teamId);
            case HTTP     -> http.search(query, topK, teamId, cfg);
            case MCP      -> throw new UnsupportedOperationException("MCP-backed RAG arrives in a later milestone");
        };
    }

    private RagProviderConfig decode(String encrypted) {
        try {
            return mapper.readValue(enc.decrypt(encrypted), RagProviderConfig.class);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decode RAG provider config", e);
        }
    }
}
```

- [ ] **Step 4: Pass**

Run: `cd backend && mvn test -Dtest=RagProviderRegistryTest`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/integration/rag/RagProviderRegistry.java backend/src/test/java/com/actor/integration/rag/RagProviderRegistryTest.java
git commit -m "RagProviderRegistry — pgvector default + HTTP override"
```

---

## Phase D — Team config REST API

### Task D1: DTOs and validated requests

**Files:**
- Create: `backend/src/main/java/com/actor/team/config/TeamConfigDto.java`
- Create: `backend/src/main/java/com/actor/team/config/UpdateTeamRepoRequest.java`
- Create: `backend/src/main/java/com/actor/team/config/UpdateLlmConfigRequest.java`
- Create: `backend/src/main/java/com/actor/team/config/UpdateRagConfigRequest.java`
- Create: `backend/src/main/java/com/actor/team/config/TestConnectionResultDto.java`

- [ ] **Step 1: Create DTOs**

```java
// TeamConfigDto.java
package com.actor.team.config;

import com.actor.llm.LlmProviderType;
import com.actor.integration.rag.RagProviderType;

public record TeamConfigDto(
    String repoPath,
    String mainBranch,
    LlmSummary llm,
    RagSummary rag
) {
    public record LlmSummary(LlmProviderType type, String baseUrl, String model, String apiKeyMasked, Integer maxTokens) {}
    public record RagSummary(RagProviderType type, String baseUrl, String collection, String apiKeyMasked, Integer topK) {}
}
```

```java
// UpdateTeamRepoRequest.java
package com.actor.team.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateTeamRepoRequest(
    @NotBlank @Size(max=1024) String repoPath,
    @Size(max=255) String mainBranch
) {}
```

```java
// UpdateLlmConfigRequest.java
package com.actor.team.config;

import com.actor.llm.LlmProviderType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateLlmConfigRequest(
    @NotNull LlmProviderType type,
    @Size(max=500) String baseUrl,
    @Size(max=500) String apiKey,
    @NotNull @Size(max=200) String model,
    Integer maxTokens
) {}
```

```java
// UpdateRagConfigRequest.java
package com.actor.team.config;

import com.actor.integration.rag.RagProviderType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateRagConfigRequest(
    @NotNull RagProviderType type,
    @Size(max=500) String baseUrl,
    @Size(max=500) String apiKey,
    @Size(max=255) String collection,
    Integer topK
) {}
```

```java
// TestConnectionResultDto.java
package com.actor.team.config;

public record TestConnectionResultDto(boolean ok, String message) {}
```

- [ ] **Step 2: Commit**

```bash
git add backend/src/main/java/com/actor/team/config/*.java
git commit -m "Team config DTOs"
```

---

### Task D2: `TeamConfigService` (encryption, persistence)

**Files:**
- Create: `backend/src/main/java/com/actor/team/config/TeamConfigService.java`
- Test: `backend/src/test/java/com/actor/team/config/TeamConfigServiceTest.java`

- [ ] **Step 1: Failing test**

```java
package com.actor.team.config;

import com.actor.llm.LlmProviderType;
import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TeamConfigServiceTest {

    @Test
    void update_llm_config_persists_encrypted_blob_and_returns_masked_dto() {
        EncryptionService enc = Mockito.mock(EncryptionService.class);
        TeamRepository repo = Mockito.mock(TeamRepository.class);
        ObjectMapper m = new ObjectMapper();

        UUID teamId = UUID.randomUUID();
        Team team = new Team();
        Mockito.when(repo.findById(teamId)).thenReturn(Optional.of(team));
        Mockito.when(enc.encrypt(Mockito.anyString())).thenReturn("ENC:xxx");

        TeamConfigService svc = new TeamConfigService(enc, repo, m);

        UpdateLlmConfigRequest req = new UpdateLlmConfigRequest(
            LlmProviderType.OPENAI_COMPATIBLE,
            "https://openrouter.ai/api/v1",
            "sk-1234567890abcdef",
            "anthropic/claude-3.5-sonnet",
            4096
        );

        TeamConfigDto dto = svc.updateLlmConfig(teamId, req);

        assertEquals("ENC:xxx", team.getLlmProviderConfig());
        assertNotNull(dto.llm());
        // API key masked: only last 4 visible
        assertTrue(dto.llm().apiKeyMasked().endsWith("cdef"));
        assertFalse(dto.llm().apiKeyMasked().contains("sk-1234"));
    }
}
```

- [ ] **Step 2: Run, fail**

Run: `cd backend && mvn test -Dtest=TeamConfigServiceTest`

- [ ] **Step 3: Implement**

```java
package com.actor.team.config;

import com.actor.llm.LlmProviderConfig;
import com.actor.integration.rag.RagProviderConfig;
import com.actor.shared.exception.ResourceNotFoundException;
import com.actor.shared.service.EncryptionService;
import com.actor.team.Team;
import com.actor.team.TeamRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TeamConfigService {

    private final EncryptionService enc;
    private final TeamRepository teamRepo;
    private final ObjectMapper mapper;

    public TeamConfigService(EncryptionService enc, TeamRepository teamRepo, ObjectMapper mapper) {
        this.enc = enc;
        this.teamRepo = teamRepo;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public TeamConfigDto getConfig(UUID teamId) {
        Team team = require(teamId);
        return toDto(team);
    }

    @Transactional
    public TeamConfigDto updateRepo(UUID teamId, UpdateTeamRepoRequest req) {
        Team team = require(teamId);
        team.setRepoPath(req.repoPath());
        if (req.mainBranch() != null && !req.mainBranch().isBlank()) team.setMainBranch(req.mainBranch());
        return toDto(team);
    }

    @Transactional
    public TeamConfigDto updateLlmConfig(UUID teamId, UpdateLlmConfigRequest req) {
        Team team = require(teamId);
        LlmProviderConfig cfg = new LlmProviderConfig(req.type(), req.baseUrl(), req.apiKey(), req.model(), req.maxTokens());
        try {
            team.setLlmProviderConfig(enc.encrypt(mapper.writeValueAsString(cfg)));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt LLM config", e);
        }
        return toDto(team);
    }

    @Transactional
    public TeamConfigDto updateRagConfig(UUID teamId, UpdateRagConfigRequest req) {
        Team team = require(teamId);
        RagProviderConfig cfg = new RagProviderConfig(req.type(), req.baseUrl(), req.apiKey(), req.collection(),
            req.topK() == null ? 5 : req.topK());
        try {
            team.setRagProviderConfig(enc.encrypt(mapper.writeValueAsString(cfg)));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to encrypt RAG config", e);
        }
        return toDto(team);
    }

    // --- helpers ---

    private Team require(UUID teamId) {
        return teamRepo.findById(teamId)
            .orElseThrow(() -> new ResourceNotFoundException("Team not found: " + teamId));
    }

    private TeamConfigDto toDto(Team team) {
        TeamConfigDto.LlmSummary llm = team.getLlmProviderConfig() == null
            ? null
            : decodeLlm(team.getLlmProviderConfig());
        TeamConfigDto.RagSummary rag = team.getRagProviderConfig() == null
            ? null
            : decodeRag(team.getRagProviderConfig());
        return new TeamConfigDto(team.getRepoPath(), team.getMainBranch(), llm, rag);
    }

    private TeamConfigDto.LlmSummary decodeLlm(String enc) {
        try {
            LlmProviderConfig cfg = mapper.readValue(this.enc.decrypt(enc), LlmProviderConfig.class);
            return new TeamConfigDto.LlmSummary(cfg.type(), cfg.baseUrl(), cfg.model(), mask(cfg.apiKey()), cfg.maxTokens());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decode LLM config", e);
        }
    }

    private TeamConfigDto.RagSummary decodeRag(String enc) {
        try {
            RagProviderConfig cfg = mapper.readValue(this.enc.decrypt(enc), RagProviderConfig.class);
            return new TeamConfigDto.RagSummary(cfg.type(), cfg.baseUrl(), cfg.collection(), mask(cfg.apiKey()), cfg.topK());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot decode RAG config", e);
        }
    }

    static String mask(String key) {
        if (key == null || key.length() < 4) return "****";
        return "****" + key.substring(key.length() - 4);
    }
}
```

- [ ] **Step 4: Run, pass**

Run: `cd backend && mvn test -Dtest=TeamConfigServiceTest`

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/team/config/TeamConfigService.java backend/src/test/java/com/actor/team/config/TeamConfigServiceTest.java
git commit -m "TeamConfigService — repo/LLM/RAG with encryption"
```

---

### Task D3: `TeamConfigController` (REST endpoints + test-connection)

**Files:**
- Create: `backend/src/main/java/com/actor/team/config/TeamConfigController.java`
- Test: `backend/src/test/java/com/actor/team/config/TeamConfigControllerTest.java`

- [ ] **Step 1: Failing controller test (MockMvc)**

```java
package com.actor.team.config;

import com.actor.llm.LlmProviderType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class TeamConfigControllerTest {

    @Autowired ObjectMapper mapper;
    @MockBean TeamConfigService svc;
    @Autowired TeamConfigController controller;

    MockMvc mvc;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    void put_llm_config_returns_masked_dto() throws Exception {
        UUID teamId = UUID.randomUUID();
        TeamConfigDto dto = new TeamConfigDto(
            null, "main",
            new TeamConfigDto.LlmSummary(LlmProviderType.OPENAI_COMPATIBLE, "https://x", "claude", "****cdef", 4096),
            null
        );
        Mockito.when(svc.updateLlmConfig(Mockito.eq(teamId), Mockito.any())).thenReturn(dto);

        UpdateLlmConfigRequest req = new UpdateLlmConfigRequest(
            LlmProviderType.OPENAI_COMPATIBLE, "https://x", "sk-cdef", "claude", 4096);

        mvc.perform(put("/api/v1/teams/{id}/config/llm", teamId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.llm.apiKeyMasked").value("****cdef"));
    }
}
```

- [ ] **Step 2: Run, expect fail (404 or compile error)**

Run: `cd backend && mvn test -Dtest=TeamConfigControllerTest`

- [ ] **Step 3: Implement**

```java
package com.actor.team.config;

import com.actor.shared.security.TeamSecurity;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/teams/{teamId}/config")
public class TeamConfigController {

    private final TeamConfigService svc;
    private final TestConnectionService testSvc;

    public TeamConfigController(TeamConfigService svc, TestConnectionService testSvc) {
        this.svc = svc;
        this.testSvc = testSvc;
    }

    @GetMapping
    @PreAuthorize("@teamSecurity.isMember(#teamId)")
    public ResponseEntity<TeamConfigDto> get(@PathVariable UUID teamId) {
        return ResponseEntity.ok(svc.getConfig(teamId));
    }

    @PutMapping("/repo")
    @PreAuthorize("@teamSecurity.isAdmin(#teamId)")
    public ResponseEntity<TeamConfigDto> updateRepo(@PathVariable UUID teamId, @Valid @RequestBody UpdateTeamRepoRequest req) {
        return ResponseEntity.ok(svc.updateRepo(teamId, req));
    }

    @PutMapping("/llm")
    @PreAuthorize("@teamSecurity.isAdmin(#teamId)")
    public ResponseEntity<TeamConfigDto> updateLlm(@PathVariable UUID teamId, @Valid @RequestBody UpdateLlmConfigRequest req) {
        return ResponseEntity.ok(svc.updateLlmConfig(teamId, req));
    }

    @PutMapping("/rag")
    @PreAuthorize("@teamSecurity.isAdmin(#teamId)")
    public ResponseEntity<TeamConfigDto> updateRag(@PathVariable UUID teamId, @Valid @RequestBody UpdateRagConfigRequest req) {
        return ResponseEntity.ok(svc.updateRagConfig(teamId, req));
    }

    @PostMapping("/llm/test")
    @PreAuthorize("@teamSecurity.isAdmin(#teamId)")
    public ResponseEntity<TestConnectionResultDto> testLlm(@PathVariable UUID teamId) {
        return ResponseEntity.ok(testSvc.testLlm(teamId));
    }

    @PostMapping("/rag/test")
    @PreAuthorize("@teamSecurity.isAdmin(#teamId)")
    public ResponseEntity<TestConnectionResultDto> testRag(@PathVariable UUID teamId) {
        return ResponseEntity.ok(testSvc.testRag(teamId));
    }
}
```

> The controller uses `@teamSecurity.isAdmin(#teamId)` — verify the existing `TeamSecurity` bean exposes `isAdmin`. If only `isMember` exists today, add `isAdmin` as a new method in `backend/src/main/java/com/actor/shared/security/TeamSecurity.java` that returns true when the user's `team_role == 'ADMIN'`. This is a small follow-up task; consider doing it before this task.

- [ ] **Step 4: Implement `TestConnectionService` stub**

```java
// backend/src/main/java/com/actor/team/config/TestConnectionService.java
package com.actor.team.config;

import com.actor.llm.LlmProviderRegistry;
import com.actor.llm.ResolvedLlm;
import com.actor.integration.rag.RagProviderRegistry;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TestConnectionService {

    private final LlmProviderRegistry llmRegistry;
    private final RagProviderRegistry ragRegistry;

    public TestConnectionService(LlmProviderRegistry llmRegistry, RagProviderRegistry ragRegistry) {
        this.llmRegistry = llmRegistry;
        this.ragRegistry = ragRegistry;
    }

    public TestConnectionResultDto testLlm(UUID teamId) {
        try {
            ResolvedLlm r = llmRegistry.resolveForTeam(teamId);
            String reply = r.client().chat(r.config().apiKey(), r.config().model(),
                "Reply with the single word OK.", "ping");
            boolean ok = reply != null && reply.toUpperCase().contains("OK");
            return new TestConnectionResultDto(ok, ok ? "Connected" : "Unexpected reply: " + reply);
        } catch (Exception e) {
            return new TestConnectionResultDto(false, e.getMessage());
        }
    }

    public TestConnectionResultDto testRag(UUID teamId) {
        try {
            var chunks = ragRegistry.search("test query", 1, teamId);
            return new TestConnectionResultDto(true, "Got " + chunks.size() + " chunk(s)");
        } catch (Exception e) {
            return new TestConnectionResultDto(false, e.getMessage());
        }
    }
}
```

- [ ] **Step 5: Run controller test**

Run: `cd backend && mvn test -Dtest=TeamConfigControllerTest`

- [ ] **Step 6: Manual smoke (only after auth set up locally)**

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@example.com","password":"admin"}' | jq -r .token)

curl -s -X PUT http://localhost:8080/api/v1/teams/$TEAM_ID/config/llm \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"type":"OPENAI_COMPATIBLE","baseUrl":"https://openrouter.ai/api/v1","apiKey":"sk-xxxx","model":"anthropic/claude-3.5-sonnet","maxTokens":4096}' | jq .
```

Expected: 200, body with `llm.apiKeyMasked` ending in last 4 chars.

- [ ] **Step 7: Commit**

```bash
git add backend/src/main/java/com/actor/team/config/TeamConfigController.java backend/src/main/java/com/actor/team/config/TestConnectionService.java backend/src/test/java/com/actor/team/config/TeamConfigControllerTest.java
git commit -m "TeamConfigController + TestConnectionService"
```

---

## Phase E — Frontend: settings UI

> Before starting, verify the frontend's existing `team/Settings.tsx` shape — it's where the new sections plug in. Run:
> `grep -n "Settings\|tab" frontend/src/renderer/src/team/Settings.tsx | head -20`

### Task E1: Folder-picker IPC (main process)

**Files:**
- Modify: `frontend/src/main/index.ts`
- Modify: `frontend/src/preload/index.ts`
- Create: `frontend/src/preload/dialog.ts`
- Test: manual — Electron IPC isn't easily unit-tested; smoke in step 4

- [ ] **Step 1: Add IPC handler in main**

In `frontend/src/main/index.ts`, near other `ipcMain.handle` registrations:

```ts
import { dialog, ipcMain } from 'electron'

ipcMain.handle('dialog:selectFolder', async () => {
  const result = await dialog.showOpenDialog({
    properties: ['openDirectory', 'createDirectory'],
    title: 'Select repository folder'
  })
  if (result.canceled || result.filePaths.length === 0) return null
  return result.filePaths[0]
})
```

- [ ] **Step 2: Expose in preload**

`frontend/src/preload/dialog.ts`:

```ts
import { ipcRenderer } from 'electron'
export const dialog = {
  selectFolder: () => ipcRenderer.invoke('dialog:selectFolder') as Promise<string | null>
}
```

In `frontend/src/preload/index.ts`, ensure the contextBridge exposes it:

```ts
import { dialog } from './dialog'
// ...
contextBridge.exposeInMainWorld('api', {
  // existing keys ...
  dialog
})
```

(Adjust to match the project's actual preload structure — if `window.api` already exists with sub-objects, merge `dialog` into it without overwriting.)

- [ ] **Step 3: Add type to renderer**

`frontend/src/renderer/src/shared/types/electronApi.d.ts` (create if missing):

```ts
declare global {
  interface Window {
    api: {
      dialog: { selectFolder: () => Promise<string | null> }
      // ... other namespaces here as needed
    }
  }
}
export {}
```

- [ ] **Step 4: Smoke test**

Start dev: `cd frontend && npm run dev`. In React DevTools console:
```js
await window.api.dialog.selectFolder()
```
Expected: native folder picker opens, returns the chosen path.

- [ ] **Step 5: Commit**

```bash
git add frontend/src/main/index.ts frontend/src/preload/index.ts frontend/src/preload/dialog.ts frontend/src/renderer/src/shared/types/electronApi.d.ts
git commit -m "IPC: folder picker for repo binding"
```

---

### Task E2: API client + types

**Files:**
- Create: `frontend/src/renderer/src/shared/types/teamConfig.ts`
- Create: `frontend/src/renderer/src/shared/api/teamConfig.ts`

- [ ] **Step 1: TS types**

```ts
// frontend/src/renderer/src/shared/types/teamConfig.ts
export type LlmProviderType = 'ANTHROPIC' | 'OPENAI_COMPATIBLE' | 'OLLAMA'
export type RagProviderType = 'PGVECTOR' | 'HTTP' | 'MCP'

export interface LlmSummary {
  type: LlmProviderType
  baseUrl?: string
  model: string
  apiKeyMasked: string
  maxTokens?: number
}

export interface RagSummary {
  type: RagProviderType
  baseUrl?: string
  collection?: string
  apiKeyMasked?: string
  topK: number
}

export interface TeamConfig {
  repoPath?: string
  mainBranch?: string
  llm?: LlmSummary
  rag?: RagSummary
}

export interface UpdateRepoRequest {
  repoPath: string
  mainBranch?: string
}

export interface UpdateLlmRequest {
  type: LlmProviderType
  baseUrl?: string
  apiKey?: string      // unset = leave unchanged (server-side rule, document in service)
  model: string
  maxTokens?: number
}

export interface UpdateRagRequest {
  type: RagProviderType
  baseUrl?: string
  apiKey?: string
  collection?: string
  topK?: number
}

export interface TestConnectionResult { ok: boolean; message: string }
```

- [ ] **Step 2: API client (uses existing fetch wrapper that adds JWT)**

```ts
// frontend/src/renderer/src/shared/api/teamConfig.ts
import { apiFetch } from './http'   // adapt to the existing http wrapper name in the codebase
import {
  TeamConfig, UpdateRepoRequest, UpdateLlmRequest, UpdateRagRequest, TestConnectionResult
} from '../types/teamConfig'

export async function getTeamConfig(teamId: string): Promise<TeamConfig> {
  return apiFetch(`/api/v1/teams/${teamId}/config`)
}
export async function updateRepo(teamId: string, body: UpdateRepoRequest) {
  return apiFetch(`/api/v1/teams/${teamId}/config/repo`, { method: 'PUT', body })
}
export async function updateLlm(teamId: string, body: UpdateLlmRequest) {
  return apiFetch(`/api/v1/teams/${teamId}/config/llm`, { method: 'PUT', body })
}
export async function updateRag(teamId: string, body: UpdateRagRequest) {
  return apiFetch(`/api/v1/teams/${teamId}/config/rag`, { method: 'PUT', body })
}
export async function testLlm(teamId: string): Promise<TestConnectionResult> {
  return apiFetch(`/api/v1/teams/${teamId}/config/llm/test`, { method: 'POST' })
}
export async function testRag(teamId: string): Promise<TestConnectionResult> {
  return apiFetch(`/api/v1/teams/${teamId}/config/rag/test`, { method: 'POST' })
}
```

> Verify the path: `frontend/src/renderer/src/shared/api/http.ts` — find the existing wrapper that injects JWT. Use the SAME function name and signature so we don't fork conventions.

- [ ] **Step 3: Commit**

```bash
git add frontend/src/renderer/src/shared/types/teamConfig.ts frontend/src/renderer/src/shared/api/teamConfig.ts
git commit -m "Frontend: team config types + API client"
```

---

### Task E3: `RepoSettings` component

**Files:**
- Create: `frontend/src/renderer/src/team/settings/RepoSettings.tsx`

- [ ] **Step 1: Implement**

```tsx
import { useState } from 'react'
import { updateRepo } from '../../shared/api/teamConfig'

interface Props {
  teamId: string
  current: { repoPath?: string; mainBranch?: string }
  onSaved: () => void
}

export function RepoSettings({ teamId, current, onSaved }: Props) {
  const [repoPath, setRepoPath] = useState(current.repoPath ?? '')
  const [mainBranch, setMainBranch] = useState(current.mainBranch ?? 'main')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function pickFolder() {
    const chosen = await window.api.dialog.selectFolder()
    if (chosen) setRepoPath(chosen)
  }

  async function save() {
    if (!repoPath.trim()) { setError('Pick a folder first'); return }
    setSaving(true); setError(null)
    try { await updateRepo(teamId, { repoPath, mainBranch }); onSaved() }
    catch (e: any) { setError(e.message ?? 'Save failed') }
    finally { setSaving(false) }
  }

  return (
    <section aria-labelledby="repo-h" className="settings-section">
      <h3 id="repo-h">Repository</h3>
      <p className="muted">Local git repository this team's tickets will modify.</p>

      <label className="field">
        <span>Repo folder</span>
        <div className="row">
          <input
            type="text"
            value={repoPath}
            onChange={e => setRepoPath(e.target.value)}
            placeholder="/path/to/repo"
            aria-label="Repository path"
          />
          <button type="button" onClick={pickFolder}>Pick folder…</button>
        </div>
      </label>

      <label className="field">
        <span>Main branch</span>
        <input
          type="text"
          value={mainBranch}
          onChange={e => setMainBranch(e.target.value)}
          placeholder="main"
        />
      </label>

      {error && <p role="alert" className="error">{error}</p>}
      <button onClick={save} disabled={saving}>{saving ? 'Saving…' : 'Save'}</button>
    </section>
  )
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/renderer/src/team/settings/RepoSettings.tsx
git commit -m "RepoSettings component"
```

---

### Task E4: `LlmProviderSettings` component

**Files:**
- Create: `frontend/src/renderer/src/team/settings/LlmProviderSettings.tsx`

- [ ] **Step 1: Implement**

```tsx
import { useState } from 'react'
import { updateLlm, testLlm } from '../../shared/api/teamConfig'
import type { LlmProviderType, LlmSummary } from '../../shared/types/teamConfig'

interface Props {
  teamId: string
  current?: LlmSummary
  onSaved: () => void
}

const TYPE_HELP: Record<LlmProviderType, string> = {
  ANTHROPIC: 'Direct Anthropic API.',
  OPENAI_COMPATIBLE: 'OpenRouter, LiteLLM, vLLM, Together, Groq — any OpenAI-compatible endpoint.',
  OLLAMA: 'Local Ollama (default base URL http://localhost:11434/v1).'
}

const DEFAULT_BASE: Record<LlmProviderType, string> = {
  ANTHROPIC: 'https://api.anthropic.com',
  OPENAI_COMPATIBLE: '',
  OLLAMA: 'http://localhost:11434/v1'
}

export function LlmProviderSettings({ teamId, current, onSaved }: Props) {
  const [type, setType] = useState<LlmProviderType>(current?.type ?? 'OPENAI_COMPATIBLE')
  const [baseUrl, setBaseUrl] = useState(current?.baseUrl ?? DEFAULT_BASE['OPENAI_COMPATIBLE'])
  const [apiKey, setApiKey] = useState('')
  const [model, setModel] = useState(current?.model ?? '')
  const [maxTokens, setMaxTokens] = useState<number | undefined>(current?.maxTokens ?? 4096)
  const [saving, setSaving] = useState(false)
  const [testResult, setTestResult] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  function changeType(t: LlmProviderType) {
    setType(t)
    if (!baseUrl) setBaseUrl(DEFAULT_BASE[t])
  }

  async function save() {
    setSaving(true); setError(null)
    try {
      await updateLlm(teamId, { type, baseUrl, apiKey: apiKey || undefined, model, maxTokens })
      onSaved()
    } catch (e: any) {
      setError(e.message ?? 'Save failed')
    } finally { setSaving(false) }
  }

  async function test() {
    setTestResult('Testing…')
    try {
      const r = await testLlm(teamId)
      setTestResult(r.ok ? `✓ ${r.message}` : `✗ ${r.message}`)
    } catch (e: any) { setTestResult(`✗ ${e.message}`) }
  }

  return (
    <section aria-labelledby="llm-h" className="settings-section">
      <h3 id="llm-h">LLM Provider</h3>

      <label className="field">
        <span>Type</span>
        <select value={type} onChange={e => changeType(e.target.value as LlmProviderType)}>
          <option value="ANTHROPIC">Anthropic</option>
          <option value="OPENAI_COMPATIBLE">OpenAI-compatible (OpenRouter / LiteLLM / vLLM / Together / Groq)</option>
          <option value="OLLAMA">Ollama (local)</option>
        </select>
        <small className="muted">{TYPE_HELP[type]}</small>
      </label>

      <label className="field">
        <span>Base URL</span>
        <input type="url" value={baseUrl} onChange={e => setBaseUrl(e.target.value)} placeholder={DEFAULT_BASE[type]} />
      </label>

      <label className="field">
        <span>API key</span>
        <input
          type="password"
          value={apiKey}
          onChange={e => setApiKey(e.target.value)}
          placeholder={current?.apiKeyMasked ? `Saved: ${current.apiKeyMasked} (leave blank to keep)` : 'sk-…'}
          autoComplete="off"
        />
      </label>

      <label className="field">
        <span>Model</span>
        <input type="text" value={model} onChange={e => setModel(e.target.value)} placeholder="e.g. anthropic/claude-3.5-sonnet" />
      </label>

      <label className="field">
        <span>Max tokens</span>
        <input type="number" min={256} max={200000} value={maxTokens ?? 4096}
               onChange={e => setMaxTokens(parseInt(e.target.value, 10))} />
      </label>

      {error && <p role="alert" className="error">{error}</p>}

      <div className="row">
        <button onClick={save} disabled={saving}>{saving ? 'Saving…' : 'Save'}</button>
        <button type="button" onClick={test}>Test connection</button>
        {testResult && <span aria-live="polite">{testResult}</span>}
      </div>
    </section>
  )
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/renderer/src/team/settings/LlmProviderSettings.tsx
git commit -m "LlmProviderSettings component"
```

---

### Task E5: `RagProviderSettings` component

**Files:**
- Create: `frontend/src/renderer/src/team/settings/RagProviderSettings.tsx`

- [ ] **Step 1: Implement** (mirrors LlmProviderSettings)

```tsx
import { useState } from 'react'
import { updateRag, testRag } from '../../shared/api/teamConfig'
import type { RagProviderType, RagSummary } from '../../shared/types/teamConfig'

interface Props {
  teamId: string
  current?: RagSummary
  onSaved: () => void
}

const TYPE_HELP: Record<RagProviderType, string> = {
  PGVECTOR: 'Built-in pgvector store (default; no config needed).',
  HTTP: 'External RAG endpoint. POST {baseUrl}/search → { chunks: [...] }.',
  MCP: 'MCP-backed RAG. Configure under MCP Connections with role=RAG. (Available in a later milestone.)'
}

export function RagProviderSettings({ teamId, current, onSaved }: Props) {
  const [type, setType] = useState<RagProviderType>(current?.type ?? 'PGVECTOR')
  const [baseUrl, setBaseUrl] = useState(current?.baseUrl ?? '')
  const [apiKey, setApiKey] = useState('')
  const [collection, setCollection] = useState(current?.collection ?? '')
  const [topK, setTopK] = useState<number>(current?.topK ?? 5)
  const [saving, setSaving] = useState(false)
  const [testResult, setTestResult] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  async function save() {
    setSaving(true); setError(null)
    try {
      await updateRag(teamId, { type, baseUrl: baseUrl || undefined, apiKey: apiKey || undefined,
                                 collection: collection || undefined, topK })
      onSaved()
    } catch (e: any) { setError(e.message ?? 'Save failed') }
    finally { setSaving(false) }
  }

  async function test() {
    setTestResult('Testing…')
    try {
      const r = await testRag(teamId)
      setTestResult(r.ok ? `✓ ${r.message}` : `✗ ${r.message}`)
    } catch (e: any) { setTestResult(`✗ ${e.message}`) }
  }

  return (
    <section aria-labelledby="rag-h" className="settings-section">
      <h3 id="rag-h">RAG Provider</h3>

      <label className="field">
        <span>Type</span>
        <select value={type} onChange={e => setType(e.target.value as RagProviderType)}>
          <option value="PGVECTOR">Built-in (pgvector)</option>
          <option value="HTTP">HTTP endpoint</option>
          <option value="MCP" disabled>MCP (later)</option>
        </select>
        <small className="muted">{TYPE_HELP[type]}</small>
      </label>

      {type !== 'PGVECTOR' && (
        <>
          <label className="field">
            <span>Base URL</span>
            <input type="url" value={baseUrl} onChange={e => setBaseUrl(e.target.value)} placeholder="https://…" />
          </label>
          <label className="field">
            <span>API key</span>
            <input type="password" value={apiKey} onChange={e => setApiKey(e.target.value)}
                   placeholder={current?.apiKeyMasked ? `Saved: ${current.apiKeyMasked}` : ''} autoComplete="off" />
          </label>
          <label className="field">
            <span>Collection</span>
            <input type="text" value={collection} onChange={e => setCollection(e.target.value)} placeholder="my-collection" />
          </label>
        </>
      )}

      <label className="field">
        <span>Top K</span>
        <input type="number" min={1} max={50} value={topK} onChange={e => setTopK(parseInt(e.target.value, 10))} />
      </label>

      {error && <p role="alert" className="error">{error}</p>}
      <div className="row">
        <button onClick={save} disabled={saving}>{saving ? 'Saving…' : 'Save'}</button>
        <button type="button" onClick={test}>Test connection</button>
        {testResult && <span aria-live="polite">{testResult}</span>}
      </div>
    </section>
  )
}
```

- [ ] **Step 2: Commit**

```bash
git add frontend/src/renderer/src/team/settings/RagProviderSettings.tsx
git commit -m "RagProviderSettings component"
```

---

### Task E6: Wire new sections into `team/Settings.tsx`

**Files:**
- Modify: `frontend/src/renderer/src/team/Settings.tsx`

- [ ] **Step 1: Inspect existing structure**

Run: `head -60 frontend/src/renderer/src/team/Settings.tsx`

Identify where existing settings sections render. The new three sections should appear together in a clearly labeled "Skill Board" group (or split across the existing tabs — pick the layout that matches the current pattern).

- [ ] **Step 2: Add data fetching + state**

Near the top of `Settings.tsx`:

```tsx
import { useEffect, useState } from 'react'
import { getTeamConfig } from '../shared/api/teamConfig'
import type { TeamConfig } from '../shared/types/teamConfig'
import { RepoSettings } from './settings/RepoSettings'
import { LlmProviderSettings } from './settings/LlmProviderSettings'
import { RagProviderSettings } from './settings/RagProviderSettings'

// Inside the existing component (use the current teamId source — props, store, route):
const [config, setConfig] = useState<TeamConfig | null>(null)

useEffect(() => {
  let alive = true
  getTeamConfig(teamId).then(c => { if (alive) setConfig(c) })
  return () => { alive = false }
}, [teamId])

function reload() { getTeamConfig(teamId).then(setConfig) }
```

- [ ] **Step 3: Render the three sections**

Where the new settings group belongs in the layout:

```tsx
{config && (
  <div className="settings-group">
    <h2>Skill Board</h2>
    <RepoSettings teamId={teamId} current={{ repoPath: config.repoPath, mainBranch: config.mainBranch }} onSaved={reload} />
    <LlmProviderSettings teamId={teamId} current={config.llm} onSaved={reload} />
    <RagProviderSettings teamId={teamId} current={config.rag} onSaved={reload} />
  </div>
)}
```

- [ ] **Step 4: Manual smoke**

```
cd frontend && npm run dev
```

In the app: navigate to Team → Settings → "Skill Board" group. Confirm:
- Pick Folder button opens native dialog and stores the path
- LLM form saves; "Test connection" returns either ✓ or ✗
- RAG form saves; "Test connection" returns either ✓ or ✗

- [ ] **Step 5: Commit**

```bash
git add frontend/src/renderer/src/team/Settings.tsx
git commit -m "Settings: wire RepoSettings / LlmProviderSettings / RagProviderSettings"
```

---

### Task E7: MCP role selector in MCP form

**Files:**
- Modify: `frontend/src/renderer/src/integration/Connectivity.tsx`
- Modify: `backend/src/main/java/com/actor/integration/mcp/CreateMcpConnectionRequest.java` (accept optional `role`)
- Modify: `backend/src/main/java/com/actor/integration/mcp/McpConnectionDto.java` (expose `role`)
- Modify: `backend/src/main/java/com/actor/integration/mcp/McpConnectionService.java` (persist `role`)

- [ ] **Step 1: Add `role` to backend DTO**

In `backend/src/main/java/com/actor/integration/mcp/McpConnectionDto.java`:

```java
public record McpConnectionDto(
    UUID id, UUID teamId, McpProvider provider, String name, String serverUrl,
    boolean active, Instant lastTestedAt, Boolean lastTestOk,
    McpRole role
) {}
```

In `backend/src/main/java/com/actor/integration/mcp/CreateMcpConnectionRequest.java`, add optional `role`:

```java
// existing fields...
private McpRole role;          // optional; defaults to GENERAL when null
public McpRole getRole() { return role; }
public void setRole(McpRole role) { this.role = role; }
```

- [ ] **Step 2: Update `McpConnectionService` to read/write `role`**

Find the create/update methods in `McpConnectionService.java` and set `connection.setRole(req.getRole() == null ? McpRole.GENERAL : req.getRole())`. Update the `toDto` mapper to include `role`.

- [ ] **Step 3: Add role select in frontend MCP form**

In `frontend/src/renderer/src/integration/Connectivity.tsx`, locate the MCP create/edit form. Add:

```tsx
<label className="field">
  <span>Role</span>
  <select value={role} onChange={e => setRole(e.target.value as 'GENERAL' | 'GIT_HOST' | 'RAG')}>
    <option value="GENERAL">General (default)</option>
    <option value="GIT_HOST">Git host (GitHub / GitLab / Bitbucket MCP)</option>
    <option value="RAG">RAG store (vector search MCP)</option>
  </select>
  <small className="muted">Used by the Skill Board to pick the right MCP for git push / RAG search.</small>
</label>
```

Add `role` to the request body sent on submit.

- [ ] **Step 4: Smoke test**

Add or edit an MCP connection in the app; confirm the role round-trips to the backend and re-loads on the next view.

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/actor/integration/mcp/McpConnectionDto.java backend/src/main/java/com/actor/integration/mcp/CreateMcpConnectionRequest.java backend/src/main/java/com/actor/integration/mcp/McpConnectionService.java frontend/src/renderer/src/integration/Connectivity.tsx
git commit -m "MCP: role tag selector (git_host | rag | general)"
```

---

## Phase F — Verification & wrap-up

### Task F1: Run full backend test suite

- [ ] **Step 1: Run all backend tests**

```bash
cd backend && mvn clean test
```

Expected: 0 failures. All new tests pass. Existing tests still pass.

- [ ] **Step 2: Run frontend type-check + build**

```bash
cd frontend && npm run typecheck && npm run build
```

Expected: clean build, no TypeScript errors.

- [ ] **Step 3: Run Flyway info against a fresh dev DB**

```bash
cd backend && mvn flyway:clean flyway:migrate -P dev
```

Expected: V1 → V2 → V3 all applied; schema validates against entity mappings (`ddl-auto: validate`).

- [ ] **Step 4: If any test or build fails**, return to the relevant Task above and fix before moving on. Do not commit a "fix" without an associated test demonstrating the failure.

### Task F2: Update CLAUDE.md status table

**Files:**
- Modify: `.claude/CLAUDE.md`

- [ ] **Step 1: Update the status summary**

Add a new row under "Status Summary":

```
| Skill Board M1 | **Done** — team-level repo/LLM/RAG config + provider registries + new tables (worktree, conversation_message, artifact). Existing Kanban unchanged. |
```

- [ ] **Step 2: Commit**

```bash
git add .claude/CLAUDE.md
git commit -m "docs: mark Skill Board M1 done"
```

### Task F3: Sign off

- [ ] Confirm: existing Kanban board still loads, ticket drag-drop still works, agent results still render.
- [ ] Confirm: a brand-new team can be created, repo bound, LLM provider configured, "Test connection" returns ✓.
- [ ] Confirm: the new tables (`ticket_worktrees`, `ticket_conversation_messages`, `ticket_artifacts`) exist in the DB but are empty — M2 will start using them.

M1 is shippable. Ready for M2 (SkillRegistry + ToolRegistry + Brainstorm/Plan orchestrators + new board UI).

---

## Self-review notes (post-write)

- **Spec coverage:** M1 implements the foundational data + provider abstractions called out in spec section 10 ("M1 ~1 wk: Flyway V9 migration · LlmProvider / RagProvider interfaces · OpenAI-compat impl · ProjectSettings LLM/RAG UI · test-connection. Old board still works.") The "OpenAI-compat impl" leverages the already-existing `OpenAiLlmClient`, so no new client implementation is needed — only the registry wiring and a small Ollama wrapper.
- **Out of M1 (intentionally deferred):** MCP-backed RAG (`RagProviderType.MCP`) — kept in the enum but the registry currently throws `UnsupportedOperationException`. Implemented in a later milestone.
- **Terminology note:** Spec uses "Project"; code uses "Team". This plan binds everything to `Team`. Where the spec says "project" the implementer should read "team".
- **Flyway version:** Spec said V9; reality is V3 (DB at V2). Plan uses V3.
- **`team_role` admin check:** Verify `TeamSecurity#isAdmin` exists; add if missing as a small task before D3.

---

## Execution

Plan complete and saved to `docs/superpowers/plans/2026-05-20-superpowers-skill-board-m1.md`.
