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

#### V1__init_schema.sql

```sql
-- Users
CREATE TABLE users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  email VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  username VARCHAR(100) NOT NULL,
  role VARCHAR(20) NOT NULL DEFAULT 'USER',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Teams
CREATE TABLE teams (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(100) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Team membership (N:M)
CREATE TABLE user_team_membership (
  user_id UUID NOT NULL REFERENCES users(id),
  team_id UUID NOT NULL REFERENCES teams(id),
  PRIMARY KEY (user_id, team_id)
);

-- Sprints
CREATE TABLE sprints (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  team_id UUID NOT NULL REFERENCES teams(id),
  name VARCHAR(100) NOT NULL,
  goal TEXT,
  start_date DATE NOT NULL,
  end_date DATE NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Only one active sprint per team
CREATE UNIQUE INDEX uq_team_active_sprint ON sprints (team_id) WHERE status = 'ACTIVE';

-- Backlogs (1:1 with team)
CREATE TABLE backlogs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  team_id UUID NOT NULL UNIQUE REFERENCES teams(id)
);

-- Tasks
CREATE TABLE tasks (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  title VARCHAR(255) NOT NULL,
  description TEXT,
  priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
  column_name VARCHAR(30) NOT NULL DEFAULT 'REQUIREMENT_ENGINEER',
  sprint_id UUID REFERENCES sprints(id),
  backlog_id UUID REFERENCES backlogs(id),
  assignee_id UUID REFERENCES users(id),
  selected_agent_id UUID REFERENCES agents(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Task comments
CREATE TABLE task_comments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  task_id UUID NOT NULL REFERENCES tasks(id) ON DELETE CASCADE,
  content TEXT NOT NULL,
  author_type VARCHAR(10) NOT NULL,
  author_id UUID REFERENCES users(id),
  agent_id UUID REFERENCES agents(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

#### V2__seed_agents.sql

```sql
-- Agents
CREATE TABLE agents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  name VARCHAR(100) NOT NULL,
  role VARCHAR(30) NOT NULL UNIQUE,
  system_prompt TEXT NOT NULL,
  description TEXT,
  model VARCHAR(50),
  is_active BOOLEAN NOT NULL DEFAULT true
);

-- Seed default agents
INSERT INTO agents (name, role, system_prompt, description, model) VALUES
('Requirements Engineer', 'REQUIREMENT_ENGINEER',
 'You are a Requirements Engineer. Analyze the given task and produce clear, structured requirements and user stories...',
 'Analyzes requirements and creates user stories', NULL),
('Business Analyst', 'ANALYST',
 'You are a Business Analyst. Perform technical analysis on the given task...',
 'Technical analysis and feasibility checks', NULL),
('Researcher', 'RESEARCHER',
 'You are a Researcher. Investigate technologies and approaches relevant to the given task...',
 'Researches technologies and compares options', NULL),
('Solution Architect', 'ARCHITECT',
 'You are a Solution Architect. Design the architecture for the given task...',
 'Designs architecture and writes ADRs', NULL),
('Coder', 'CODER',
 'You are an expert software developer. Generate complete, production-ready code...',
 'Generates code, creates branches, pushes PRs', NULL),
('Tester', 'TESTER',
 'You are a QA Engineer. Generate comprehensive test cases...',
 'Generates test cases and test plans', NULL),
('Security Reviewer', 'SECURITY_REVIEWER',
 'You are a Security Reviewer. Perform a security analysis on the given task...',
 'Security analysis and OWASP checks', NULL),
('DevOps Engineer', 'DEVOPS',
 'You are a DevOps Engineer. Design CI/CD pipelines and infrastructure...',
 'CI/CD, deployment, infrastructure', NULL);
```

#### V3__add_vcs_connections.sql

```sql
CREATE TABLE vcs_connections (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  team_id UUID NOT NULL REFERENCES teams(id),
  provider VARCHAR(20) NOT NULL,
  name VARCHAR(100) NOT NULL,
  repo_url VARCHAR(500) NOT NULL,
  access_token TEXT NOT NULL,  -- AES-256 encrypted
  default_branch VARCHAR(100) NOT NULL DEFAULT 'main',
  is_active BOOLEAN NOT NULL DEFAULT true
);
```

#### V4__add_mcp_connections.sql

```sql
CREATE TABLE mcp_connections (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  team_id UUID NOT NULL REFERENCES teams(id),
  provider VARCHAR(20) NOT NULL,
  name VARCHAR(100) NOT NULL,
  server_url VARCHAR(500),
  personal_token TEXT NOT NULL,  -- AES-256 encrypted
  is_active BOOLEAN NOT NULL DEFAULT true,
  last_tested_at TIMESTAMPTZ,
  last_test_ok BOOLEAN
);
```

#### V10__add_messages.sql

```sql
CREATE TABLE messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  team_id UUID NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
  sender_id UUID REFERENCES users(id) ON DELETE SET NULL,
  content TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE message_reads (
  message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  PRIMARY KEY (message_id, user_id)
);
```

#### V11__add_documents.sql

```sql
CREATE TABLE documents (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  team_id UUID NOT NULL REFERENCES teams(id) ON DELETE CASCADE,
  created_by UUID REFERENCES users(id) ON DELETE SET NULL,
  title VARCHAR(255) NOT NULL,
  content TEXT,
  file_url VARCHAR(500),
  source_type VARCHAR(10) NOT NULL DEFAULT 'TEXT',  -- TEXT or FILE
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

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
