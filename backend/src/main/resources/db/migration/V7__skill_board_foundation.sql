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

-- 5. FK supporting indexes ----------------------------------
CREATE INDEX idx_tasks_worktree ON tasks (worktree_id) WHERE worktree_id IS NOT NULL;
CREATE INDEX idx_ticket_worktrees_task ON ticket_worktrees (task_id);
