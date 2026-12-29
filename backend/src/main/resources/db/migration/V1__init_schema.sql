-- ============================================================
-- V1 — Initial schema (clean baseline)
-- All tables, indexes, and constraints in one script.
-- Drop & recreate the database before running.
-- ============================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- ── Users ──────────────────────────────────────────────────────────────────
CREATE TABLE users (
    id                 UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    email              VARCHAR(255) NOT NULL UNIQUE,
    password_hash      VARCHAR(255) NOT NULL,
    username           VARCHAR(100) NOT NULL,
    role               VARCHAR(20)  NOT NULL DEFAULT 'USER',
    logo_url           VARCHAR(500),
    openrouter_api_key TEXT,
    llm_model          VARCHAR(100),
    llm_base_url       VARCHAR(500),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ── User absences ─────────────────────────────────────────────────────────
CREATE TABLE user_absences (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    reason     VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_user_absences_user ON user_absences (user_id);

-- ── Teams ──────────────────────────────────────────────────────────────────
CREATE TABLE teams (
    id         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(100) NOT NULL,
    logo_url   VARCHAR(500),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ── Team membership (N:M) with per-team Scrum role and document permissions
CREATE TABLE user_team_membership (
    user_id            UUID        NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    team_id            UUID        NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    team_role          VARCHAR(30) NOT NULL DEFAULT 'MEMBER',
    can_upload_company BOOLEAN     NOT NULL DEFAULT false,
    can_upload_team    BOOLEAN     NOT NULL DEFAULT false,
    can_upload_group   BOOLEAN     NOT NULL DEFAULT true,
    PRIMARY KEY (user_id, team_id)
);

-- ── Team invitations ──────────────────────────────────────────────────────
CREATE TABLE team_invitations (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id       UUID         NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    invited_by_id UUID         REFERENCES users(id) ON DELETE SET NULL,
    email         VARCHAR(255) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    team_role     VARCHAR(30)  NOT NULL DEFAULT 'MEMBER',
    token         UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    expires_at    TIMESTAMPTZ  NOT NULL,
    accepted_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_invitations_token ON team_invitations (token);
CREATE INDEX idx_invitations_team  ON team_invitations (team_id);
CREATE INDEX idx_invitations_email ON team_invitations (email);

-- ── Agents ─────────────────────────────────────────────────────────────────
CREATE TABLE agents (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    name          VARCHAR(100) NOT NULL,
    role          VARCHAR(50)  NOT NULL UNIQUE,
    system_prompt TEXT         NOT NULL,
    description   TEXT,
    model         VARCHAR(50),
    is_active     BOOLEAN      NOT NULL DEFAULT true
);

-- ── Sprints ────────────────────────────────────────────────────────────────
CREATE TABLE sprints (
    id         UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id    UUID         NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    name       VARCHAR(100) NOT NULL,
    goal       TEXT,
    start_date DATE         NOT NULL,
    end_date   DATE         NOT NULL,
    status     VARCHAR(20)  NOT NULL DEFAULT 'PLANNED',
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Enforces at most one ACTIVE sprint per team
CREATE UNIQUE INDEX uq_team_active_sprint ON sprints (team_id) WHERE status = 'ACTIVE';

-- ── Backlogs (1:1 with Team) ───────────────────────────────────────────────
CREATE TABLE backlogs (
    id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id UUID NOT NULL UNIQUE REFERENCES teams(id) ON DELETE CASCADE
);

-- ── Documents (Knowledge Base / DocLib) ───────────────────────────────────
CREATE TABLE documents (
    id           UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id      UUID         NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    created_by   UUID         REFERENCES users(id)  ON DELETE SET NULL,
    title        VARCHAR(255) NOT NULL,
    content      TEXT,
    file_url     VARCHAR(500),
    source_type  VARCHAR(10)  NOT NULL DEFAULT 'TEXT',
    scope        VARCHAR(10)  NOT NULL DEFAULT 'TEAM',
    group_name   VARCHAR(100),
    folder_path  VARCHAR(500),
    retro        BOOLEAN      NOT NULL DEFAULT FALSE,
    retro_closed BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_documents_team        ON documents (team_id, created_at DESC);
CREATE INDEX idx_documents_scope       ON documents (team_id, scope);
CREATE INDEX idx_documents_folder_path ON documents (folder_path) WHERE folder_path IS NOT NULL;

-- ── Document cross-references (wiki-style [[Title]] links) ───────────────
CREATE TABLE document_links (
    source_doc_id UUID         NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    target_doc_id UUID         NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    link_text     VARCHAR(255),
    PRIMARY KEY (source_doc_id, target_doc_id)
);

CREATE INDEX idx_doc_links_source ON document_links (source_doc_id);
CREATE INDEX idx_doc_links_target ON document_links (target_doc_id);

-- ── Tasks ──────────────────────────────────────────────────────────────────
-- column_name values: REQUIREMENT_ENGINEER | ANALYST | ARCHITECT | CODER |
--                     TESTER | AI_KNOWLEDGE_BASE | DEVOPS | FINISH
CREATE TABLE tasks (
    id                UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    title             VARCHAR(255) NOT NULL,
    description       TEXT,
    priority          VARCHAR(20)  NOT NULL DEFAULT 'MEDIUM',
    column_name       VARCHAR(30)  NOT NULL DEFAULT 'REQUIREMENT_ENGINEER',
    velocity          INTEGER,
    position          INTEGER,
    sprint_id         UUID         REFERENCES sprints(id)   ON DELETE SET NULL,
    backlog_id        UUID         REFERENCES backlogs(id)  ON DELETE SET NULL,
    assignee_id       UUID         REFERENCES users(id)     ON DELETE SET NULL,
    selected_agent_id UUID         REFERENCES agents(id)    ON DELETE SET NULL,
    document_id       UUID         REFERENCES documents(id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- ── Task watchers (N:M) ────────────────────────────────────────────────────
CREATE TABLE task_watchers (
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    PRIMARY KEY (task_id, user_id)
);

CREATE INDEX idx_task_watchers_task ON task_watchers (task_id);

-- ── Task ↔ Document pins (for agent context) ──────────────────────────────
CREATE TABLE task_documents (
    task_id     UUID NOT NULL REFERENCES tasks(id)     ON DELETE CASCADE,
    document_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    PRIMARY KEY (task_id, document_id)
);

CREATE INDEX idx_task_documents_task     ON task_documents (task_id);
CREATE INDEX idx_task_documents_document ON task_documents (document_id);

-- ── Task comments ──────────────────────────────────────────────────────────
CREATE TABLE task_comments (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id     UUID        NOT NULL REFERENCES tasks(id)  ON DELETE CASCADE,
    content     TEXT        NOT NULL,
    author_type VARCHAR(10) NOT NULL,
    author_id   UUID        REFERENCES users(id)   ON DELETE SET NULL,
    agent_id    UUID        REFERENCES agents(id)  ON DELETE SET NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- ── Task agent results (one row per task + agent role, upserted on re-run)
CREATE TABLE task_agent_results (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id      UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    agent_role   VARCHAR(50) NOT NULL,
    result_type  VARCHAR(20) NOT NULL DEFAULT 'TEXT',
    text_content TEXT,
    metadata     TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (task_id, agent_role)
);

CREATE INDEX idx_tar_task    ON task_agent_results (task_id);
CREATE INDEX idx_tar_open_pr ON task_agent_results (result_type)
    WHERE result_type = 'PR_STATUS';

-- ── Agent notifications ────────────────────────────────────────────────────
CREATE TABLE agent_notifications (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id        UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    team_id        UUID        NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    target_user_id UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    agent_role     VARCHAR(50) NOT NULL,
    message        TEXT        NOT NULL,
    is_read        BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_an_target ON agent_notifications (target_user_id, is_read);
CREATE INDEX idx_an_task   ON agent_notifications (task_id);

-- ── Agent chat messages ────────────────────────────────────────────────────
CREATE TABLE agent_chat_messages (
    id                 UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id            UUID        NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    user_id            UUID        NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    content            TEXT        NOT NULL,
    from_agent         BOOLEAN     NOT NULL DEFAULT FALSE,
    referenced_task_id UUID        REFERENCES tasks(id) ON DELETE SET NULL,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_agent_chat_team_user ON agent_chat_messages (team_id, user_id, created_at DESC);

-- ── Agent memory ───────────────────────────────────────────────────────────
CREATE TABLE agent_memory (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id        UUID        NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    agent_role     VARCHAR(50) NOT NULL,
    summary        TEXT        NOT NULL,
    source_task_id UUID        REFERENCES tasks(id) ON DELETE SET NULL,
    pinned         BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_agent_memory_team_role ON agent_memory (team_id, agent_role, created_at DESC);

-- ── Audit events ───────────────────────────────────────────────────────────
CREATE TABLE audit_events (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id     UUID         REFERENCES teams(id) ON DELETE SET NULL,
    user_id     UUID         REFERENCES users(id) ON DELETE SET NULL,
    action      VARCHAR(100) NOT NULL,
    entity_type VARCHAR(50),
    entity_id   UUID,
    details     JSONB,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_events_team_time ON audit_events (team_id, created_at DESC);
CREATE INDEX idx_audit_events_user      ON audit_events (user_id, created_at DESC);

-- ── Task time entries ──────────────────────────────────────────────────────
CREATE TABLE task_time_entries (
    id       UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    task_id  UUID        NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    user_id  UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    start_at TIMESTAMPTZ NOT NULL,
    end_at   TIMESTAMPTZ
);

CREATE INDEX idx_time_entries_task ON task_time_entries (task_id);
CREATE INDEX idx_time_entries_user ON task_time_entries (user_id);

-- ── VCS connections ────────────────────────────────────────────────────────
CREATE TABLE vcs_connections (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id        UUID         NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    user_id        UUID         REFERENCES users(id) ON DELETE CASCADE,
    provider       VARCHAR(20)  NOT NULL,
    name           VARCHAR(100) NOT NULL,
    repo_url       VARCHAR(500) NOT NULL,
    access_token   TEXT         NOT NULL,
    default_branch VARCHAR(100) NOT NULL DEFAULT 'main',
    is_active      BOOLEAN      NOT NULL DEFAULT true
);

-- ── MCP connections ────────────────────────────────────────────────────────
CREATE TABLE mcp_connections (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id        UUID         NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    user_id        UUID         REFERENCES users(id) ON DELETE CASCADE,
    provider       VARCHAR(20)  NOT NULL,
    name           VARCHAR(100) NOT NULL,
    server_url     VARCHAR(500),
    personal_token TEXT         NOT NULL,
    is_active      BOOLEAN      NOT NULL DEFAULT true,
    last_tested_at TIMESTAMPTZ,
    last_test_ok   BOOLEAN
);

-- ── Team chat messages ─────────────────────────────────────────────────────
CREATE TABLE messages (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id    UUID        NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    sender_id  UUID        REFERENCES users(id) ON DELETE SET NULL,
    content    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_messages_team ON messages (team_id, created_at DESC);

-- ── Message read receipts (per user) ──────────────────────────────────────
CREATE TABLE message_reads (
    message_id UUID        NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL REFERENCES users(id)    ON DELETE CASCADE,
    read_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (message_id, user_id)
);

-- ── Direct messages (private 1:1 chats) ───────────────────────────────────
CREATE TABLE direct_messages (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id     UUID        NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    sender_id   UUID        NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    receiver_id UUID        NOT NULL REFERENCES users(id)  ON DELETE CASCADE,
    content     TEXT        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_dm_team_sender   ON direct_messages (team_id, sender_id);
CREATE INDEX idx_dm_team_receiver ON direct_messages (team_id, receiver_id);

-- ── pgvector embedding documents (RAG) ────────────────────────────────────
CREATE TABLE embedding_documents (
    id            UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    content       TEXT        NOT NULL,
    embedding     vector(1536),
    source_type   VARCHAR(20) NOT NULL,
    source_id     UUID        NOT NULL,
    team_id       UUID        NOT NULL,
    chunk_index   INT         NOT NULL DEFAULT 0,
    section_title VARCHAR(500),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_embedding_team   ON embedding_documents (team_id);
CREATE INDEX idx_embedding_search ON embedding_documents
    USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
