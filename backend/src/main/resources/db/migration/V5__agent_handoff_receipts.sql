CREATE TABLE agent_handoff_receipts (
    idempotency_key VARCHAR(200) PRIMARY KEY,
    id              UUID         NOT NULL UNIQUE,
    task_id         UUID         NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    comment_id      UUID         NOT NULL REFERENCES task_comments(id) ON DELETE CASCADE,
    result_id       UUID         NOT NULL REFERENCES task_agent_results(id) ON DELETE CASCADE,
    commit_sha      VARCHAR(64),
    findings_count  INTEGER      NOT NULL,
    acknowledged_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
