CREATE TABLE factory_spec_import_receipts (
    team_id UUID NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
    source_sha256 VARCHAR(80) NOT NULL,
    task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
    document_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
    subtask_count INTEGER NOT NULL,
    acknowledged_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (team_id, source_sha256)
);
