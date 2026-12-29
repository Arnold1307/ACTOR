# Database & RAG

## Database: PostgreSQL 16+ with pgvector

### Connection

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/actor}
    username: ${DB_USER:actor}
    password: ${DB_PASSWORD}
```

### Migrations (Flyway)

All schema changes via Flyway migrations only. `ddl-auto: validate` — Hibernate validates, never creates.

**Naming:** `V{version}__{description}.sql`

**Current migration files:**

| File | Content |
|---|---|
| `db/migration/V1__init_schema.sql` | Basisschema: alle Tabellen, Indexes, Constraints |
| `db/seed-dev/V2__seed_data.sql` | Demo-Daten: 10 Agenten, 13 User, 3 Teams, 9 Sprints, 40+ Tasks, Kommentare, Dokumente (nur Profil `dev`) |
| `db/migration/V3__task_subtasks_and_design.sql` | `tasks.parent_id` für Unteraufgaben, Design-Freigabe |
| `db/migration/V4__factory_spec_import_receipts.sql` | Quittungen für den factory-spec/v1-Import (idempotent pro Team und SHA-256) |
| `db/migration/V5__agent_handoff_receipts.sql` | Quittungen für `agent-handoff.json` (Review-Feedback-Receiver) |
| `db/migration/V6__received_event.sql` | Ledger empfangener Events (`sdlc-receipt/v1`) |
| `db/migration/V7__skill_board_foundation.sql` | Skill Board: Repo/LLM/RAG-Konfiguration pro Team, `ticket_*`-Tabellen |
| `db/migration/V8__mcp_provider_company_brain.sql` | Stellt Alt-Verbindungen des Code-Wikis auf company-brain um |

**Produktiv-Deployment:** Nur `db/migration` (V1, V3–V8) — `db/seed-dev` (V2) läuft nur im Profil `dev`. Nächste freie Version: V9.

**To reset the database from scratch:**
```bash
docker-compose down -v          # drop volumes
docker-compose up -d postgres   # fresh DB
mvn spring-boot:run             # Flyway runs V1, V3–V8 (+ V2 im Profil dev) automatically
```

#### V1__init_schema.sql — Tables overview

Basisschema. Spätere Änderungen kommen als eigene Migrationen (V3 ff.), V1 wird nicht mehr angefasst.

| Table | Key columns |
|---|---|
| `users` | id, email, password_hash, username, role, logo_url, openrouter_api_key, llm_model, llm_base_url |
| `user_absences` | id, user_id, start_date, end_date, reason |
| `teams` | id, name, logo_url |
| `user_team_membership` | user_id, team_id, team_role, can_upload_company, can_upload_team, can_upload_group |
| `team_invitations` | id, team_id, invited_by_id, email, name, team_role, token, expires_at |
| `agents` | id, name, role (UNIQUE, VARCHAR 50), system_prompt, description, model, is_active |
| `sprints` | id, team_id, name, goal, start_date, end_date, status (UNIQUE index: one ACTIVE per team) |
| `backlogs` | id, team_id (UNIQUE) |
| `documents` | id, team_id, created_by, title, content, file_url, source_type, scope, group_name, folder_path, **retro**, **retro_closed** |
| `document_links` | source_doc_id, target_doc_id, link_text (wiki-link cross-references) |
| `tasks` | id, title, description, priority, column_name, velocity, **position**, sprint_id, backlog_id, assignee_id, selected_agent_id, document_id |
| `task_watchers` | task_id, user_id |
| `task_documents` | task_id, document_id (agent context pins) |
| `task_comments` | id, task_id, content, author_type, author_id, agent_id |
| `task_agent_results` | id, task_id, agent_role, result_type, text_content, metadata (TEXT/JSON), UNIQUE(task_id, agent_role) |
| `agent_notifications` | id, task_id, team_id, target_user_id, agent_role, message, is_read |
| `agent_chat_messages` | id, team_id, user_id, content, from_agent, referenced_task_id |
| `agent_memory` | id, team_id, agent_role, summary, source_task_id, pinned |
| `audit_events` | id, team_id, user_id, action, entity_type, entity_id, details (JSONB) |
| `task_time_entries` | id, task_id, user_id, start_at, end_at |
| `vcs_connections` | id, team_id, **user_id**, provider, name, repo_url, access_token (encrypted), default_branch |
| `mcp_connections` | id, team_id, **user_id**, provider, name, server_url, personal_token (encrypted), last_tested_at |
| `messages` | id, team_id, sender_id, content |
| `message_reads` | message_id, user_id |
| `direct_messages` | id, team_id, sender_id, receiver_id, content |
| `embedding_documents` | id, content, embedding (vector 1536), source_type, source_id, team_id, chunk_index, section_title |

#### V2__seed_data.sql — Demo data summary

Enthält alle Agents + Demo-Benutzer. **Nur für Entwicklung/Demo-Zwecke.** Produktiv-Setup läuft ohne V2 — der Admin wird über den `WelcomeScreen` angelegt.

**Agents (10):**

| AgentRole | Purpose |
|---|---|
| REQUIREMENT_ENGINEER | User stories, acceptance criteria, NFRs |
| ANALYST | Feasibility, risk register, technology research, effort estimation |
| ARCHITECT | C4 architecture, ADRs, API contracts, data models |
| CODER | Production-ready code, security hardening, test stubs |
| TESTER | Unit/integration/e2e tests, security test cases |
| AI_KNOWLEDGE_BASE | Extracts lasting knowledge as markdown documentation |
| DEVOPS | CI/CD pipelines, IaC, observability, runbooks |
| FINISH | Completion summary (no LLM call — backend guard prevents it) |
| SPRINT_PLANNER | Recommends sprint backlog based on capacity + goal (returns JSON) |
| CODE_REVIEWER | Reviews PR diffs for correctness, security, performance |

**Demo-Benutzer (13):** password = `Test1234!`

| Email | Username | Global Role | Teams |
|---|---|---|---|
| admin@actor.dev | Admin | ADMIN | Core (PO), Platform (PO) |
| alice@actor.dev | Alice Johnson | USER | Core (SM), Design (PO) |
| bob@actor.dev | Bob Schmidt | USER | Core (DEV), Platform (DEV) |
| carol@actor.dev | Carol Weber | USER | Core (DEV), Design (DEV) |
| diana@actor.dev | Diana Müller | USER | Platform (SM), Design (SM) |
| ethan@actor.dev | Ethan Bauer | USER | Core (DEV), Platform (DEV) |
| fiona@actor.dev | Fiona Koch | USER | Platform (DEV), Design (DEV) |
| george@actor.dev | George Fischer | USER | Core (BA), Platform (BA) |
| hana@actor.dev | Hana Kovacs | USER | Core (PO) |
| ivan@actor.dev | Ivan Petrov | USER | Core (DEV) |
| julia@actor.dev | Julia Berg | USER | Design (DEV) |
| kai@actor.dev | Kai Richter | USER | Platform (DEV) |
| lena@actor.dev | Lena Wolf | USER | Design (DEV) |

| Entity | Count |
|---|---|
| Teams | 3 (ACTOR Core, Platform Engineering, Design System) |
| Sprints | 9 (3 pro Team: 1 COMPLETED + 1 ACTIVE + 1 PLANNED) |
| Tasks (Sprint + Backlog) | 40+ |
| Task comments | Mix USER + AGENT |
| Documents | COMPANY + TEAM + PERSONAL pro Team |
| User absences | 8 |

**Notes:**
- `team_role` ist unabhängig von `users.role` (USER/ADMIN)
- Sprint auto-activation läuft stündlich via `SprintScheduler`

#### task_agent_results — metadata JSON shapes

**task_agent_results — metadata JSON shapes:**

| result_type | metadata structure |
|---|---|
| `TEXT` | `null` — text stored in `text_content` |
| `CODE_DIFF` | `{ status, vcsProvider, repoUrl, vcsConnectionId, branchName, branchUrl, prUrl, pushedAt, files: [{path, content, changeType}] }` |
| `DOC_CHANGES` | `{ status, coderBranchName, pushedAt, docFiles: [{path, newContent, changeType}] }` |
| `PR_STATUS` | `{ prUrl, prNumber, branchName, vcsProvider, prStatus, pipelineStatus, pipelineUrl, mergedAt, lastCheckedAt }` |

**Upsert pattern:** `findByTaskIdAndAgentRole()` → update if exists, else insert. `updatedAt` always set to `now()` on write.

---

## RAG (Retrieval-Augmented Generation)

### pgvector Setup

```sql
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE embedding_documents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  content TEXT NOT NULL,
  embedding vector(1536),
  source_type VARCHAR(20) NOT NULL,  -- TASK, COMMENT, DOCUMENT
  source_id UUID NOT NULL,
  team_id UUID NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_embedding_team ON embedding_documents (team_id);
CREATE INDEX idx_embedding_search ON embedding_documents
  USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);
```

### Indexing

Automatic indexing via Spring `@EventListener`:

| Event                  | Action                                          |
|------------------------|-------------------------------------------------|
| Task created/updated   | Embed task.title + description → store as TASK   |
| TaskComment (AGENT)    | Embed comment.content → store as COMMENT         |
| Document uploaded      | Embed document.text → store as DOCUMENT          |

**Embedding model:** `text-embedding-3-small` via OpenRouter API
**Dimensions:** 1536

### Vector Search (Similarity Query)

```sql
-- EmbeddingDocumentRepository (native query)
SELECT *, 1 - (embedding <=> :queryVector) AS similarity
FROM embedding_documents
WHERE team_id = :teamId
ORDER BY embedding <=> :queryVector
LIMIT :limit;
```

- Uses cosine distance (`<=>` operator with `vector_cosine_ops`)
- Team-scoped: always filters by `team_id`
- Returns similarity score for debugging/threshold

### RAG Context in Prompt

- Top-5 similar documents retrieved per query
- Format: `[Quelle: {sourceType} #{sourceId}] <content>`
- Max 2000 tokens context — truncated if exceeded
- Graceful degradation: if RAG fails, proceed without context

### Reindexing

`POST /rag/reindex/{teamId}` (Admin only)
- Drops all embedding_documents for team
- Re-embeds all tasks + agent comments
- Useful after model changes or data migration

---

## Docker Configuration

```yaml
# docker-compose.yml
postgres:
  image: pgvector/pgvector:pg16    # PostgreSQL 16 + pgvector extension
  environment:
    POSTGRES_DB: actor
    POSTGRES_USER: actor
    POSTGRES_PASSWORD: ${DB_PASSWORD:-changeme}
  volumes:
    - postgres_data:/var/lib/postgresql/data
    - ./docker/init.sql:/docker-entrypoint-initdb.d/init.sql:ro
```

**Note:** The `init.sql` should contain `CREATE EXTENSION IF NOT EXISTS vector;` to ensure pgvector is available before Flyway runs.
