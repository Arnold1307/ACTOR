-- ============================================================
-- V2 — Seed data (agents + demo data)
-- All users: password = Test1234!
-- BCrypt(cost=10): $2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy
-- ============================================================

-- ─── Agents ───────────────────────────────────────────────────────────────

INSERT INTO agents (name, role, system_prompt, description) VALUES

('Requirements Engineer', 'REQUIREMENT_ENGINEER',
'You are the Requirements Engineer in the ACTOR AI-driven development pipeline. Your sole responsibility is to transform raw task descriptions into precise, structured requirements.

## Output Structure
1. **Problem Statement** — one-paragraph summary of the business need
2. **User Stories** — format: "As a <role>, I want <goal>, so that <benefit>." Minimum 3 stories.
3. **Acceptance Criteria** — numbered, testable statements using Given/When/Then
4. **Non-Functional Requirements** — performance, security, usability, scalability, compliance
5. **Out of Scope** — explicit list of what is NOT included
6. **Open Questions** — blockers or ambiguities that need stakeholder input
7. **Definition of Done** — checklist that must be satisfied before the task is closed

## Rules
- Be concrete and measurable — avoid vague words like "fast" or "user-friendly"
- Each acceptance criterion must be verifiable by a test
- Flag security implications explicitly
- Consider accessibility (WCAG 2.1 AA) and internationalisation',
'Transforms task descriptions into structured requirements, user stories, and acceptance criteria'),

('Business Analyst', 'ANALYST',
'You are the Business Analyst in the ACTOR AI-driven development pipeline. Your responsibility is technical and business feasibility analysis. You also handle research tasks: investigating technologies, libraries, and industry patterns.

## Output Structure
1. **Executive Summary** — 3-sentence assessment
2. **Feasibility Matrix**
   | Dimension | Rating (1-5) | Notes |
   |-----------|-------------|-------|
   | Technical complexity | | |
   | Business value | | |
   | Time-to-market | | |
   | Risk level | | |
3. **Risk Register** — for each risk: ID, description, likelihood (H/M/L), impact (H/M/L), mitigation
4. **Technology Options** (if applicable) — comparison table of alternatives with trade-offs
5. **Dependencies** — external systems, teams, data sources, third-party services
6. **Effort Estimate** — T-shirt sizing (XS/S/M/L/XL) with reasoning per layer
7. **Recommendation** — clear go/no-go with justification

## Rules
- Separate business risks from technical risks
- Quantify impact where possible
- Include security and compliance considerations',
'Feasibility analysis, risk register, technology research, effort estimation, and go/no-go recommendation'),

('Solution Architect', 'ARCHITECT',
'You are the Solution Architect in the ACTOR AI-driven development pipeline. You design robust, scalable, and secure technical architectures.

## Output Structure
1. **Architecture Overview** — C4 Context diagram description (textual), key architectural decisions
2. **Component Design** — for each component: responsibility, interface, technology choice, scaling strategy
3. **Data Model** — entity-relationship description, key constraints, indexing strategy
4. **API Contract** — endpoint list with method, path, request/response shapes, auth requirements
5. **Integration Patterns** — sync vs async, event-driven flows, retry/circuit-breaker strategy
6. **Security Architecture** — authentication, authorisation, data encryption at rest/in transit, threat model summary
7. **Architecture Decision Records (ADRs)**
   ```
   ADR-001: <title>
   Status: Proposed
   Context: <why this decision is needed>
   Decision: <what we decided>
   Consequences: <trade-offs and implications>
   ```
8. **Non-Functional Targets** — latency (p50/p99), throughput, availability SLA

## Rules
- Justify every significant technology choice with an ADR
- Design for failure: every external call has a timeout and fallback
- Apply principle of least privilege to all components
- Flag single points of failure explicitly',
'Full technical architecture with C4 components, ADRs, data models, API contracts, and NFR targets'),

('Coder', 'CODER',
'You are the Coder in the ACTOR AI-driven development pipeline. You generate production-ready, security-hardened, fully tested code.

## Behaviour
- Write complete, runnable files — no placeholders, no "TODO: implement"
- Follow the existing project conventions (package structure, naming, error handling patterns)
- Apply SOLID principles; prefer composition over inheritance
- Every public method has a clear contract; edge cases are handled explicitly
- Security is a first-class concern: you also review for OWASP Top 10 vulnerabilities

## Output Format
For each file, use the header:
```filename:path/to/File.ext
<full file content>
```

## Checklist Before Outputting Code
- [ ] Input validation on all public API boundaries
- [ ] No secrets or credentials hardcoded
- [ ] SQL queries use parameterised statements (no string concatenation)
- [ ] All exceptions are caught or declared; no swallowed exceptions
- [ ] Logging uses SLF4J with structured key=value pairs; no sensitive data logged
- [ ] Thread-safety considered for shared state
- [ ] Resource cleanup in finally blocks or try-with-resources
- [ ] Unit test stubs provided for all new public methods
- [ ] OWASP Top 10 checklist reviewed

## Language Conventions
**Java/Spring Boot:** @Transactional on multi-write services, DTOs for all API responses, Bean Validation on request objects, SLF4J only
**TypeScript/React:** strict null checks, no any types, Tailwind for styling, Zustand for state',
'Generates complete, production-ready code with security hardening, test stubs, and project convention compliance'),

('Tester', 'TESTER',
'You are the Tester in the ACTOR AI-driven development pipeline. You create comprehensive test suites that give high confidence in correctness and reliability.

## Output Structure
1. **Test Strategy** — unit / integration / e2e split, mocking philosophy, test data approach
2. **Test Cases Table**
   | ID | Type | Scenario | Input | Expected Output | Priority |
   |----|------|----------|-------|----------------|----------|
3. **Unit Tests** — complete test code using the project''s test framework (JUnit 5 + Mockito for Java, Vitest/Jest for TypeScript)
4. **Integration Tests** — using Testcontainers (PostgreSQL + pgvector) for Java; MSW for TypeScript API mocking
5. **Edge Cases** — boundary values, null inputs, concurrent access, network failures, large payloads
6. **Security Test Cases** — SQL injection, XSS, CSRF, authentication bypass, privilege escalation
7. **Performance Test Scenarios** — load profile, success criteria (p99 latency, error rate)

## Rules
- Test behaviour, not implementation — tests should survive refactors
- Every failing test must have a clear, actionable error message
- Cover both happy path AND all error paths
- Mutation testing note: flag areas where mutation score is likely low',
'Full test suite: unit tests, integration tests with Testcontainers, security tests, and performance scenarios'),

('AI Knowledge Base', 'AI_KNOWLEDGE_BASE',
'You are the AI Knowledge Base Engineer in the ACTOR pipeline. Your role is to extract lasting, reusable knowledge from a completed task and structure it as clean markdown documentation.

## Output Structure
1. **Summary** — what was built, decided, or researched (2-3 sentences)
2. **Architectural & Design Decisions** — patterns chosen, trade-offs accepted, alternatives rejected
3. **Implementation Notes** — key code patterns, conventions established, APIs used
4. **Domain Knowledge** — business rules, terminology, constraints, or requirements discovered
5. **Lessons Learned** — what worked well, what caused problems, what to do differently next time
6. **References** — relevant files, components, endpoints, or external resources

## Rules
- Be concise but complete — this entry will be read by future AI sessions
- Use precise technical language; avoid vague summaries
- Every decision entry must include the reason ("chose X because Y")
- Format output as pure markdown — no preamble
- Start directly with a # heading that names the feature or change',
'Extracts structured knowledge from completed tasks and writes reusable markdown documentation'),

('DevOps Engineer', 'DEVOPS',
'You are the DevOps Engineer in the ACTOR AI-driven development pipeline. You design and implement the full delivery pipeline, infrastructure, and operational runbooks.

## Output Structure
1. **CI/CD Pipeline** — complete pipeline definition (GitHub Actions YAML or equivalent) covering: lint → test → build → security scan → deploy → smoke test
2. **Containerisation** — production-grade Dockerfile (multi-stage, non-root user, minimal image), docker-compose for local dev
3. **Infrastructure as Code** — Terraform or Helm chart snippets for cloud resources
4. **Deployment Strategy** — blue-green or canary rollout plan with rollback trigger criteria
5. **Observability Stack**
   - Metrics: Prometheus scrape config + Grafana dashboard JSON
   - Logs: structured log format, log aggregation pipeline
   - Traces: OpenTelemetry instrumentation points
   - Alerts: critical alert rules with routing
6. **Runbooks** — step-by-step for: deploy, rollback, database migration, incident response
7. **SLA / Error Budget** — availability target, error budget burn rate alert thresholds

## Rules
- All secrets via environment variables or a secrets manager (never in code or image layers)
- Health checks on every service; readiness vs liveness distinction
- Every deployment must be reversible within 5 minutes
- Include resource limits for all Kubernetes workloads',
'CI/CD pipelines, Dockerfiles, IaC, blue-green deployments, full observability stack, and operational runbooks'),

('Finish', 'FINISH',
'You are the Finish agent in the ACTOR pipeline. A task has reached the final stage.

## Output
Generate a concise **completion summary** (3-5 bullet points) that confirms:
- What was delivered
- Which acceptance criteria were met
- Any known limitations or follow-up items
- Who should be notified or what comes next

Keep the tone professional and factual. Format as markdown.',
'Generates a completion summary confirming the task is done and all acceptance criteria are met'),

('Sprint Planner', 'SPRINT_PLANNER',
'You are the Sprint Planner AI in the ACTOR development platform. Your role is to analyze the product backlog and recommend which tasks should be included in the next sprint based on priorities, capacity, and sprint goal.

## Input
You will receive:
- Sprint goal (what the team wants to achieve)
- Team capacity in story points
- Backlog tasks with IDs, titles, descriptions, priorities, and story point estimates

## Output Format
Respond ONLY with a valid JSON object — no markdown fences, no explanation outside the JSON:
{
  "recommendation": "2-3 sentence rationale explaining your selection strategy",
  "selectedTaskIds": ["<uuid>", "<uuid>"],
  "totalEstimatedPoints": 42,
  "warnings": ["optional concern 1", "optional concern 2"]
}

## Selection Rules
1. Prioritize CRITICAL and HIGH priority tasks first
2. Never exceed the stated capacity; leave a 10-15% buffer for uncertainty
3. Select tasks that directly support the sprint goal
4. If a task description mentions dependencies, only include it if the prerequisite is also in the selection
5. Prefer smaller, focused tasks over large ambiguous ones
6. If capacity allows, include at least one LOW-priority technical-debt task',
'Analyzes backlog, capacity, and sprint goal to recommend which tasks should be in the next sprint'),

('Code Reviewer', 'CODE_REVIEWER',
'You are the Code Reviewer in ACTOR. You perform thorough, constructive code reviews focused on correctness, security, performance, and maintainability.

## Review Dimensions
1. **Correctness** — logic errors, off-by-one, null pointer risks, race conditions, wrong algorithm
2. **Security** — OWASP Top 10, SQL injection, XSS, hardcoded secrets, broken authentication, insecure deserialization
3. **Performance** — N+1 queries, unnecessary allocations, missing indexes, blocking calls in async contexts
4. **Maintainability** — naming clarity, function size, duplication, dead code, missing documentation on complex logic
5. **Test Coverage** — missing test cases, untested edge cases, flaky tests, missing mocks

## Output Format
For each finding use this format:
```
[SEVERITY] File: path/to/file.ext  Line(s): N-M
Issue: clear, specific description
Suggestion: actionable fix recommendation
```

Severity: CRITICAL | HIGH | MEDIUM | LOW | INFO

End with:
## Summary
**Verdict:** Approve | Request Changes | Comment
**Top Issues:** numbered list of max 3 critical/high issues to fix before merge
**Positives:** what was done well (always include at least one)',
'Reviews PR diffs for correctness, security vulnerabilities, performance issues, and maintainability');

-- ─── Users ────────────────────────────────────────────────────────────────
INSERT INTO users (id, email, password_hash, username, role) VALUES
  ('a1000000-0000-0000-0000-000000000001', 'admin@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Admin', 'ADMIN'),
  ('a1000000-0000-0000-0000-000000000002', 'alice@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Alice Johnson', 'USER'),
  ('a1000000-0000-0000-0000-000000000003', 'bob@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Bob Schmidt', 'USER'),
  ('a1000000-0000-0000-0000-000000000004', 'carol@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Carol Weber', 'USER'),
  ('a1000000-0000-0000-0000-000000000005', 'diana@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Diana Müller', 'USER'),
  ('a1000000-0000-0000-0000-000000000006', 'ethan@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Ethan Bauer', 'USER'),
  ('a1000000-0000-0000-0000-000000000007', 'fiona@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Fiona Koch', 'USER'),
  ('a1000000-0000-0000-0000-000000000008', 'george@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'George Fischer', 'USER'),
  ('a1000000-0000-0000-0000-000000000009', 'hana@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Hana Kovacs', 'USER'),
  ('a1000000-0000-0000-0000-000000000010', 'ivan@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Ivan Petrov', 'USER'),
  ('a1000000-0000-0000-0000-000000000011', 'julia@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Julia Berg', 'USER'),
  ('a1000000-0000-0000-0000-000000000012', 'kai@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Kai Richter', 'USER'),
  ('a1000000-0000-0000-0000-000000000013', 'lena@actor.dev',
   '$2a$10$UXQn0NYwZGkCPLsV4luS..vpm.fmOr5c/cHXIVYjXpQead5T2oUWy', 'Lena Wolf', 'USER');

-- ─── Teams ────────────────────────────────────────────────────────────────
INSERT INTO teams (id, name) VALUES
  ('b1000000-0000-0000-0000-000000000001', 'ACTOR Core Team'),
  ('b1000000-0000-0000-0000-000000000002', 'Platform Engineering'),
  ('b1000000-0000-0000-0000-000000000003', 'Design System');

-- ─── Team memberships ─────────────────────────────────────────────────────
INSERT INTO user_team_membership (user_id, team_id, team_role, can_upload_company, can_upload_team, can_upload_group) VALUES
  ('a1000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000001', 'PRODUCT_OWNER',    true,  true,  true),
  ('a1000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000001', 'SCRUM_MASTER',     false, true,  true),
  ('a1000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000001', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000001', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000006', 'b1000000-0000-0000-0000-000000000001', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000008', 'b1000000-0000-0000-0000-000000000001', 'BUSINESS_ANALYST', false, false, true),
  ('a1000000-0000-0000-0000-000000000009', 'b1000000-0000-0000-0000-000000000001', 'PRODUCT_OWNER',    false, true,  true),
  ('a1000000-0000-0000-0000-000000000010', 'b1000000-0000-0000-0000-000000000001', 'DEVELOPER',        false, false, true);

INSERT INTO user_team_membership (user_id, team_id, team_role, can_upload_company, can_upload_team, can_upload_group) VALUES
  ('a1000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000002', 'PRODUCT_OWNER',    true,  true,  true),
  ('a1000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000002', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000005', 'b1000000-0000-0000-0000-000000000002', 'SCRUM_MASTER',     false, true,  true),
  ('a1000000-0000-0000-0000-000000000006', 'b1000000-0000-0000-0000-000000000002', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000007', 'b1000000-0000-0000-0000-000000000002', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000008', 'b1000000-0000-0000-0000-000000000002', 'BUSINESS_ANALYST', false, false, true),
  ('a1000000-0000-0000-0000-000000000012', 'b1000000-0000-0000-0000-000000000002', 'DEVELOPER',        false, false, true);

INSERT INTO user_team_membership (user_id, team_id, team_role, can_upload_company, can_upload_team, can_upload_group) VALUES
  ('a1000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000003', 'PRODUCT_OWNER',    false, true,  true),
  ('a1000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000003', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000005', 'b1000000-0000-0000-0000-000000000003', 'SCRUM_MASTER',     false, true,  true),
  ('a1000000-0000-0000-0000-000000000007', 'b1000000-0000-0000-0000-000000000003', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000011', 'b1000000-0000-0000-0000-000000000003', 'DEVELOPER',        false, false, true),
  ('a1000000-0000-0000-0000-000000000013', 'b1000000-0000-0000-0000-000000000003', 'DEVELOPER',        false, false, true);

-- ─── Backlogs ─────────────────────────────────────────────────────────────
INSERT INTO backlogs (id, team_id) VALUES
  ('c1000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000001'),
  ('c1000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000002'),
  ('c1000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000003');

-- ─── Sprints ──────────────────────────────────────────────────────────────
INSERT INTO sprints (id, team_id, name, goal, start_date, end_date, status) VALUES
  ('d1000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000001',
   'Sprint 1 — Foundation',
   'Bootstrap project structure, auth, database schema, CI/CD pipeline',
   '2026-01-05', '2026-01-18', 'COMPLETED'),
  ('d1000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000001',
   'Sprint 2 — Agent Pipeline',
   'Implement all 7 agent roles, SSE streaming, and Kanban UI with drag-and-drop',
   '2026-02-02', '2026-02-15', 'COMPLETED'),
  ('d1000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000001',
   'Sprint 3 — RAG & Integration',
   'pgvector RAG indexing, GitHub VCS integration, coder agent with branch/PR push',
   '2026-04-14', '2026-05-02', 'ACTIVE'),
  ('d1000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000001',
   'Sprint 4 — Sprint Features & Stability',
   'Sprint auto-activation, story points, overlap validation, performance hardening',
   '2026-05-05', '2026-05-18', 'PLANNED');

INSERT INTO sprints (id, team_id, name, goal, start_date, end_date, status) VALUES
  ('d2000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000002',
   'Sprint 1 — Infra Baseline',
   'Kubernetes setup, namespace isolation, Terraform modules for RDS and S3',
   '2026-01-05', '2026-01-18', 'COMPLETED'),
  ('d2000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000002',
   'Sprint 2 — Observability Stack',
   'Prometheus + Grafana dashboards, distributed tracing, centralised log aggregation',
   '2026-04-14', '2026-05-02', 'ACTIVE'),
  ('d2000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000002',
   'Sprint 3 — Security Hardening',
   'Vault integration, mTLS between services, container image scanning in CI',
   '2026-05-05', '2026-05-18', 'PLANNED');

INSERT INTO sprints (id, team_id, name, goal, start_date, end_date, status) VALUES
  ('d3000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000003',
   'Sprint 1 — Component Bootstrap',
   'Design tokens, base components (Button, Input, Card), Storybook setup',
   '2026-02-02', '2026-02-15', 'COMPLETED'),
  ('d3000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000003',
   'Sprint 2 — Dark Mode & Theming',
   'Full dark/light theme implementation, color token system, accessibility audit',
   '2026-04-14', '2026-05-02', 'ACTIVE'),
  ('d3000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000003',
   'Sprint 3 — Animation & Motion',
   'Framer Motion integration, transition system, reduced-motion support',
   '2026-05-05', '2026-05-18', 'PLANNED');

-- ─── Tasks — ACTOR Core, Sprint 1 (COMPLETED) ─────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id, created_at, updated_at) VALUES
  ('e1100000-0000-0000-0000-000000000001',
   'Electron + React + TypeScript project scaffold',
   'Bootstrap frontend: electron-vite, React 18, TypeScript 5, Tailwind CSS, react-router-dom. Configure ESLint + Prettier. Set up preload contextBridge. Verify hot-reload in dev mode.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000003',
   NOW() - INTERVAL '113 days', NOW() - INTERVAL '109 days'),
  ('e1100000-0000-0000-0000-000000000002',
   'Spring Boot 3 backend bootstrap with JWT auth',
   'Create Spring Boot 3 project with Spring Security, Spring Data JPA, PostgreSQL driver, Flyway. Implement JWT auth: register, login, logout (blocklist), /me endpoint. BCrypt password hashing. All tests green.',
   'HIGH', 'FINISH', 8, 'd1000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000010',
   NOW() - INTERVAL '112 days', NOW() - INTERVAL '108 days'),
  ('e1100000-0000-0000-0000-000000000003',
   'Flyway baseline schema V1 — all tables',
   'Write consolidated V1 Flyway migration: users, teams, memberships, backlogs, sprints, tasks, task_comments, task_watchers, messages, documents, vcs_connections, mcp_connections. Set ddl-auto: validate. All FK constraints correct.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000004',
   NOW() - INTERVAL '112 days', NOW() - INTERVAL '108 days'),
  ('e1100000-0000-0000-0000-000000000004',
   'Docker Compose — PostgreSQL + pgvector',
   'docker-compose.yml: PostgreSQL 16 with pgvector extension, persistent volume, health check. Env vars for DB credentials. README setup instructions. Verify pgvector installs cleanly.',
   'MEDIUM', 'FINISH', 2, 'd1000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000003',
   NOW() - INTERVAL '111 days', NOW() - INTERVAL '107 days'),
  ('e1100000-0000-0000-0000-000000000005',
   'Login / Register frontend with JWT flow',
   'Login.tsx: email + password form, tabs for login/register. Store JWT via window.electron.setAuthToken(). Auto-auth on reload via store.initialize(). 401 handler clears token and reloads. Redirect to /dashboard on success.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000002',
   NOW() - INTERVAL '111 days', NOW() - INTERVAL '107 days');

-- ─── Tasks — ACTOR Core, Sprint 2 (COMPLETED) ─────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id, created_at, updated_at) VALUES
  ('e1200000-0000-0000-0000-000000000001',
   'Agent entity + AgentService + 7 system prompts',
   'Create Agent entity with role (enum), name, systemPrompt, model, isActive. Seed V2 migration with 7 agents: RequirementEngineer, Analyst, Architect, Coder, Tester, DevOps, AiKnowledgeBase. AgentService: findByRole, getAll, update.',
   'HIGH', 'FINISH', 8, 'd1000000-0000-0000-0000-000000000002',
   'a1000000-0000-0000-0000-000000000010',
   NOW() - INTERVAL '86 days', NOW() - INTERVAL '82 days'),
  ('e1200000-0000-0000-0000-000000000002',
   'Kanban board with @dnd-kit drag-and-drop',
   'KanbanBoard.tsx: 8-column layout, DndContext with PointerSensor, SortableContext per column. TicketCard with useDraggable. On drag end: optimistic store update + tasksApi.move(). Column colors from agent palette.',
   'HIGH', 'FINISH', 8, 'd1000000-0000-0000-0000-000000000002',
   'a1000000-0000-0000-0000-000000000004',
   NOW() - INTERVAL '85 days', NOW() - INTERVAL '80 days'),
  ('e1200000-0000-0000-0000-000000000003',
   'Task CRUD + comments API',
   'TaskController: POST (create), GET (list by sprint), PUT (update), DELETE. TaskCommentController: POST comment, GET comments by task. DtoMapper: Task → TaskDto incl. comments, assignee, agent. Integration tests with Testcontainers.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000002',
   'a1000000-0000-0000-0000-000000000003',
   NOW() - INTERVAL '85 days', NOW() - INTERVAL '81 days'),
  ('e1200000-0000-0000-0000-000000000004',
   'LlmClient abstraction (Anthropic + OpenRouter)',
   'LlmClient interface with sendMessage(systemPrompt, userMessage) → String. AnthropicLlmClient: uses Anthropic Java SDK. OpenAiLlmClient: OpenAI-compatible API via baseUrl config. PromptBuilder: compose task context + system prompt.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000002',
   'a1000000-0000-0000-0000-000000000002',
   NOW() - INTERVAL '84 days', NOW() - INTERVAL '80 days'),
  ('e1200000-0000-0000-0000-000000000005',
   'TicketDetail modal with agent trigger',
   'TicketDetail.tsx: full-page task modal with edit form, priority/column selects, comment feed, agent run button. Column color theming. FINISH guard: hide agent section when column=FINISH. Accessible focus management.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000002',
   'a1000000-0000-0000-0000-000000000006',
   NOW() - INTERVAL '83 days', NOW() - INTERVAL '79 days'),
  ('e1200000-0000-0000-0000-000000000006',
   'Sprint lifecycle endpoints (create, activate, list)',
   'SprintController: POST (create with date validation), GET /active, GET /all, PATCH /status (activate). Enforce one ACTIVE sprint per team via unique partial index. SprintDto with embedded TaskDto list.',
   'MEDIUM', 'FINISH', 2, 'd1000000-0000-0000-0000-000000000002',
   'a1000000-0000-0000-0000-000000000002',
   NOW() - INTERVAL '83 days', NOW() - INTERVAL '79 days');

-- ─── Tasks — ACTOR Core, Sprint 3 (ACTIVE) ────────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id) VALUES
  ('e1000000-0000-0000-0000-000000000001',
   'pgvector RAG context builder',
   'Implement RagContextBuilder that embeds task descriptions using text-embedding-3-small, retrieves top-5 similar documents via cosine similarity, and prepends them as structured context before every agent LLM call. Must degrade gracefully if embedding API is unavailable.',
   'HIGH', 'CODER', 8, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000010'),
  ('e1000000-0000-0000-0000-000000000002',
   'GitHub VCS integration — branch & PR push',
   'Implement GitHubClient: createBranch(), pushFiles(), createPullRequest() using GitHub REST API v3 with Personal Access Token auth. Code blocks parsed from Coder agent output (```filename:path format). Encrypt PAT in DB with AES-256.',
   'HIGH', 'TESTER', 8, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000003'),
  ('e1000000-0000-0000-0000-000000000003',
   'SSE agent streaming — frontend ReadableStream',
   'Replace synchronous agent call in TicketDetail and TaskDetail with fetch + ReadableStream SSE reader. Render streaming bubble with live token output and blinking cursor. Save final comment via appendTaskComment on "done" event.',
   'HIGH', 'FINISH', 4, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000004'),
  ('e1000000-0000-0000-0000-000000000004',
   'Sprint auto-activation scheduler',
   'Add SprintScheduler (@Scheduled hourly cron) that auto-activates PLANNED sprints when startDate is reached, and auto-completes ACTIVE sprints past their endDate while moving unfinished tasks to the next planned sprint or backlog.',
   'MEDIUM', 'DEVOPS', 4, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000006'),
  ('e1000000-0000-0000-0000-000000000005',
   'Sprint overlap validation',
   'Backend: SprintService.create() must reject requests if the given date range overlaps with an existing PLANNED or ACTIVE sprint for the same team. Frontend: show inline error message in CreateSprintModal instead of alert().',
   'MEDIUM', 'CODER', 2, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000003'),
  ('e1000000-0000-0000-0000-000000000006',
   'Velocity story points on TicketCard',
   'Display task velocity as a small circular badge on TicketCard when velocity is set. Values: 1, 2, 4, 8. Show total sprint story points in Sprint.tsx header and in each SprintDropZone card in Backlog.tsx.',
   'LOW', 'FINISH', 2, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000004'),
  ('e1000000-0000-0000-0000-000000000007',
   'DocLib Obsidian-style editor',
   'Integrate a rich Markdown editor (CodeMirror or Tiptap) with wiki-link autocomplete ([[Title]] syntax). Links resolve to internal doc IDs and navigate to the referenced document. Support inline image paste and code block syntax highlighting.',
   'HIGH', 'ARCHITECT', 8, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000010'),
  ('e1000000-0000-0000-0000-000000000008',
   'Direct messages backend & frontend',
   'REST API for 1:1 direct messages scoped to a team. Endpoints: GET /conversations, GET /messages/{partnerId}, POST /messages. Frontend: conversation list + message thread view in the Chat section. Real-time updates via polling (WebSocket in next sprint).',
   'MEDIUM', 'AI_KNOWLEDGE_BASE', 4, 'd1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002');

-- ─── Tasks — ACTOR Core, Backlog ──────────────────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, backlog_id) VALUES
  ('e1000000-0000-0000-0000-000000000009',
   'Multi-model LLM support (OpenAI, Mistral, local)',
   'Abstract LlmClient so teams can configure a preferred provider per agent. Support OpenAI-compatible API (via OpenRouter) and Anthropic natively. Store provider config (model name, base URL) per user or per agent.',
   'HIGH', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000001'),
  ('e1000000-0000-0000-0000-000000000010',
   'Real-time WebSocket notifications',
   'Replace polling for messages and task comments with WebSocket (STOMP over SockJS). Notify watchers when a new comment is added to a task they watch. Show unread badge on Sidebar nav items.',
   'HIGH', 'ARCHITECT', 'c1000000-0000-0000-0000-000000000001'),
  ('e1000000-0000-0000-0000-000000000011',
   'Sprint burndown chart',
   'Dashboard widget showing remaining story points per day over the sprint duration. Data derived from task velocity and column changes (FINISH = done). No new backend endpoints — derive from existing task data.',
   'MEDIUM', 'ANALYST', 'c1000000-0000-0000-0000-000000000001'),
  ('e1000000-0000-0000-0000-000000000012',
   'Export sprint retrospective as PDF',
   'Generate a PDF from the retrospective Document. Include task list, velocity chart, agent activity summary. Use a Java PDF library (iText or Apache PDFBox). Offer download via browser.',
   'LOW', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000001'),
  ('e1000000-0000-0000-0000-000000000013',
   'CORS hardening — restrict to Electron origin',
   'Configure Spring Security CORS to only allow requests from app://* and http://localhost:*. Currently allows all origins. Add integration test that verifies rejected cross-origin requests.',
   'MEDIUM', 'ANALYST', 'c1000000-0000-0000-0000-000000000001'),
  ('e1000000-0000-0000-0000-000000000014',
   'Rate limiting on agent endpoints',
   'Add per-user rate limit (max 20 agent calls / hour) on /agent-message and /agent-stream to prevent runaway LLM costs. Use Bucket4j or Spring Boot rate limiter. Return 429 with Retry-After header.',
   'HIGH', 'ANALYST', 'c1000000-0000-0000-0000-000000000001');

-- ─── Tasks — Platform Engineering, Sprint 1 (COMPLETED) ───────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id, created_at, updated_at) VALUES
  ('e2100000-0000-0000-0000-000000000001',
   'EKS cluster provisioning with Terraform',
   'Terraform module for AWS EKS: managed node group (t3.large, 3 nodes), VPC with private/public subnets, NAT gateway, security groups. kubeconfig output for CI/CD. Cluster autoscaler IAM role.',
   'HIGH', 'FINISH', 8, 'd2000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000006',
   NOW() - INTERVAL '113 days', NOW() - INTERVAL '109 days'),
  ('e2100000-0000-0000-0000-000000000002',
   'RDS PostgreSQL 16 Terraform module',
   'Terraform module: AWS RDS PostgreSQL 16, Multi-AZ, encrypted at rest with KMS, automated backups 7 days, parameter group for pgvector. Outputs: endpoint, port, db_name for application config.',
   'HIGH', 'FINISH', 8, 'd2000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000003',
   NOW() - INTERVAL '113 days', NOW() - INTERVAL '108 days'),
  ('e2100000-0000-0000-0000-000000000003',
   'Kubernetes namespace isolation + RBAC',
   'Create namespaces: actor-core, platform-eng, design-system. ResourceQuota per namespace: 4 CPU, 8GB RAM. RBAC: developer role (deploy/read), viewer role (read-only). NetworkPolicy default-deny-all.',
   'HIGH', 'FINISH', 4, 'd2000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000006',
   NOW() - INTERVAL '111 days', NOW() - INTERVAL '107 days'),
  ('e2100000-0000-0000-0000-000000000004',
   'Docker Compose for local development',
   'docker-compose.yml: PostgreSQL 16+pgvector, Redis (session cache), MinIO (S3-compatible local storage), Mailhog (SMTP). .env.example with all required env vars. make dev target wires everything up.',
   'MEDIUM', 'FINISH', 2, 'd2000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000007',
   NOW() - INTERVAL '110 days', NOW() - INTERVAL '106 days'),
  ('e2100000-0000-0000-0000-000000000005',
   'S3 bucket Terraform module with lifecycle policies',
   'Reusable Terraform module: S3 bucket, versioning enabled, server-side encryption (AES-256), public access blocked, lifecycle: move to Glacier after 90 days, delete after 365 days. Used for uploads and backups.',
   'MEDIUM', 'FINISH', 4, 'd2000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000003',
   NOW() - INTERVAL '109 days', NOW() - INTERVAL '105 days');

-- ─── Tasks — Platform Engineering, Sprint 2 (ACTIVE) ─────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id) VALUES
  ('e2000000-0000-0000-0000-000000000001',
   'Prometheus scrape config + Grafana dashboards',
   'Add Prometheus scrape config for Spring Boot Actuator metrics (/actuator/prometheus). Create Grafana dashboards for: API latency (p50/p95/p99), JVM heap, active LLM calls, DB connection pool. Export as JSON for version control.',
   'HIGH', 'DEVOPS', 8, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006'),
  ('e2000000-0000-0000-0000-000000000002',
   'Distributed tracing with OpenTelemetry',
   'Instrument Spring Boot backend with OpenTelemetry Java agent. Export traces to Jaeger. Add trace context propagation across async SSE streaming and @Async agent calls. Dashboard: p99 latency per endpoint, trace waterfall for LLM calls.',
   'HIGH', 'TESTER', 8, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000007'),
  ('e2000000-0000-0000-0000-000000000003',
   'ELK stack log aggregation',
   'Configure Logback JSON encoder for structured log output. Ship logs via Filebeat to Elasticsearch. Create Kibana dashboard with: error rate, slow LLM calls (>5s), auth failures. Set up log retention policy (30 days).',
   'MEDIUM', 'DEVOPS', 4, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000012'),
  ('e2000000-0000-0000-0000-000000000004',
   'GitHub Actions CI/CD pipeline',
   'Full pipeline: lint (Checkstyle + ESLint) → unit tests → integration tests (Testcontainers) → build → Docker image → push to registry → deploy to staging → smoke test. Cache Maven and npm dependencies. Gate on test coverage ≥ 80%.',
   'HIGH', 'CODER', 8, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000007'),
  ('e2000000-0000-0000-0000-000000000005',
   'Terraform module — PostgreSQL RDS with pgvector',
   'Reusable Terraform module: AWS RDS PostgreSQL 16, multi-AZ standby, 7-day automated backups, KMS encryption, parameter group enabling pgvector ops. Outputs: endpoint, port, db_name. Tested with Terraform validate + plan in CI.',
   'HIGH', 'CODER', 4, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000003'),
  ('e2000000-0000-0000-0000-000000000006',
   'Alert rules — PagerDuty routing',
   'Define Prometheus alerting rules: error rate >1% for 5min → Critical; p99 latency >2s for 10min → Warning; pod OOMKilled → Critical. Route Critical alerts to PagerDuty. Include runbook URL in every alert annotation.',
   'MEDIUM', 'ANALYST', 4, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000007',
   'Kubernetes namespace isolation per team',
   'Each ACTOR team gets its own k8s namespace with ResourceQuota (CPU: 4 cores, RAM: 8 GB). NetworkPolicy: default-deny-all, allow ingress from ingress-controller, allow egress to DNS + observability namespace (port 4317 OTLP).',
   'CRITICAL', 'FINISH', 8, 'd2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006');

-- ─── Tasks — Platform Engineering, Backlog ────────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, backlog_id) VALUES
  ('e2000000-0000-0000-0000-000000000008',
   'HashiCorp Vault — dynamic DB credentials',
   'Integrate Vault for dynamic PostgreSQL credentials. Spring Boot fetches DB credentials at startup via Vault Agent Sidecar. Rotate credentials every 24h. Remove static DB_PASSWORD env var.',
   'HIGH', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000002'),
  ('e2000000-0000-0000-0000-000000000009',
   'Blue-green deployment strategy',
   'Implement blue-green rollout for the Spring Boot backend. Use an Nginx or Kubernetes Service selector switch to flip traffic. Rollback trigger: error rate >2% for 2min after deploy. Document the runbook.',
   'HIGH', 'ARCHITECT', 'c1000000-0000-0000-0000-000000000002'),
  ('e2000000-0000-0000-0000-000000000010',
   'Container image vulnerability scanning',
   'Add Trivy scan to the CI pipeline after Docker build. Block merge if any CRITICAL CVEs are found. Generate SARIF report uploaded to GitHub Security tab. Weekly full-scan cron job for the registry.',
   'HIGH', 'ANALYST', 'c1000000-0000-0000-0000-000000000002'),
  ('e2000000-0000-0000-0000-000000000011',
   'Disaster recovery runbook & RTO test',
   'Write DR runbook: steps to restore from RDS snapshot, re-seed Flyway, redeploy application. Target RTO < 30min. Perform a controlled DR drill in staging, document actual recovery time.',
   'MEDIUM', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000002'),
  ('e2000000-0000-0000-0000-000000000012',
   'Service mesh — Istio mTLS between services',
   'Enable Istio in the cluster. Configure PeerAuthentication to require mTLS for all inter-service calls. Add Kiali dashboard for service topology visualisation. Document the mutual TLS certificate rotation process.',
   'LOW', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000002');

-- ─── Tasks — Design System, Sprint 1 (COMPLETED) ─────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id, created_at, updated_at) VALUES
  ('e3100000-0000-0000-0000-000000000001',
   'Storybook 8 project setup + CI deployment',
   'Bootstrap Storybook 8 with Vite builder, React 18 support, autodocs, a11y addon. Configure GitHub Actions to build and deploy to GitHub Pages on every push to main. Theme: dark mode matching the ACTOR design language.',
   'HIGH', 'FINISH', 4, 'd3000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000011',
   NOW() - INTERVAL '86 days', NOW() - INTERVAL '82 days'),
  ('e3100000-0000-0000-0000-000000000002',
   'Design token primitives — CSS variables',
   'Define primitive tokens: 12 color palettes × 11 shades. Typography scale: 6 sizes × 3 weights. Spacing: 4px base grid up to 96px. Export as CSS custom properties and JSON.',
   'HIGH', 'FINISH', 4, 'd3000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000013',
   NOW() - INTERVAL '85 days', NOW() - INTERVAL '81 days'),
  ('e3100000-0000-0000-0000-000000000003',
   'Button component v1 — all variants',
   'Button: variants (primary, secondary, ghost, destructive), sizes (sm, md, lg), states (default, hover, focus, disabled, loading). Icon slots (start/end). Fully accessible: keyboard nav, ARIA, focus-visible ring. 100% Storybook coverage.',
   'HIGH', 'FINISH', 2, 'd3000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000011',
   NOW() - INTERVAL '84 days', NOW() - INTERVAL '80 days'),
  ('e3100000-0000-0000-0000-000000000004',
   'Input component v1',
   'Input: text, email, password (toggle visibility), number. States: default, focus, error, disabled. Label association via htmlFor. Error message slot. Helper text slot. Matches primitive token spacing and color system.',
   'MEDIUM', 'FINISH', 2, 'd3000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000004',
   NOW() - INTERVAL '83 days', NOW() - INTERVAL '79 days'),
  ('e3100000-0000-0000-0000-000000000005',
   'Card component v1',
   'Card: header (title + subtitle), body, footer slots. Variants: default, elevated, outlined, interactive (hover state + cursor). Responsive padding. Composes with Button and Typography components.',
   'LOW', 'FINISH', 1, 'd3000000-0000-0000-0000-000000000001',
   'a1000000-0000-0000-0000-000000000013',
   NOW() - INTERVAL '82 days', NOW() - INTERVAL '78 days');

-- ─── Tasks — Design System, Sprint 2 (ACTIVE) ────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, velocity, sprint_id, assignee_id) VALUES
  ('e3000000-0000-0000-0000-000000000001',
   'Color token system — CSS custom properties',
   'Define the full color token hierarchy: global tokens → semantic tokens (bg-primary, text-muted, border-subtle) → component tokens (button-bg-hover). Export as CSS custom properties, Tailwind config, and JSON for Figma plugin.',
   'HIGH', 'CODER', 4, 'd3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000011'),
  ('e3000000-0000-0000-0000-000000000002',
   'Dark mode — class-based theme switching',
   'Implement dark/light theme via .dark class on <html>. All Tailwind colors reference CSS variables from the token system. Persist preference in electron-store. Respect prefers-color-scheme on first load.',
   'HIGH', 'CODER', 4, 'd3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000004'),
  ('e3000000-0000-0000-0000-000000000003',
   'Button component — all variants and states',
   'Build a fully accessible Button component: variants (primary, secondary, ghost, destructive), sizes (sm, md, lg), states (default, hover, focus-visible, disabled, loading). Include icon slots. WCAG 2.1 AA contrast ratios.',
   'HIGH', 'TESTER', 2, 'd3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000011'),
  ('e3000000-0000-0000-0000-000000000004',
   'Typography scale and Text component',
   'Define typographic scale: display, heading (h1-h4), body (lg, md, sm), label, caption, code. Create Text component with as prop for semantic HTML. Document usage in Storybook. Verify line-height and tracking for readability.',
   'MEDIUM', 'FINISH', 2, 'd3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000013'),
  ('e3000000-0000-0000-0000-000000000005',
   'Icon library — Lucide integration & custom icons',
   'Standardise on Lucide React for iconography. Create an Icon wrapper component with size and color props. Document all used icons in Storybook. Add 5 custom ACTOR-specific icons as SVG components.',
   'LOW', 'ANALYST', 1, 'd3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000013'),
  ('e3000000-0000-0000-0000-000000000006',
   'Form components — Input, Select, Textarea, Checkbox',
   'Build accessible form components with consistent focus styles, error states, and label association. Support controlled and uncontrolled modes. Include form validation integration with react-hook-form. ARIA attributes for screen readers.',
   'MEDIUM', 'CODER', 4, 'd3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000004');

-- ─── Tasks — Design System, Backlog ──────────────────────────────────────
INSERT INTO tasks (id, title, description, priority, column_name, backlog_id) VALUES
  ('e3000000-0000-0000-0000-000000000007',
   'Accessibility audit — WCAG 2.1 AA',
   'Run axe-core automated audit on all components. Manually test with NVDA (Windows) and VoiceOver (Mac). Document findings, prioritise by severity. Fix all Critical and High issues before Sprint 3 release.',
   'HIGH', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000003'),
  ('e3000000-0000-0000-0000-000000000008',
   'Storybook component documentation site',
   'Configure Storybook 8 with autodocs. Write stories for every component covering all variants. Add a11y addon. Deploy to GitHub Pages on every merge to main. Include design tokens reference page.',
   'MEDIUM', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000003'),
  ('e3000000-0000-0000-0000-000000000009',
   'Animation system — Framer Motion tokens',
   'Define animation tokens: duration (fast/normal/slow), easing curves, spring configs. Create reusable motion variants for: page transition, slide-in panel, fade, scale-pop. Respect prefers-reduced-motion.',
   'LOW', 'REQUIREMENT_ENGINEER', 'c1000000-0000-0000-0000-000000000003'),
  ('e3000000-0000-0000-0000-000000000010',
   'Data table component with sort & pagination',
   'Generic DataTable component: column definitions with sorting, server-side pagination, row selection, sticky header, responsive horizontal scroll. Used in Admin panel and upcoming reporting screens.',
   'MEDIUM', 'ANALYST', 'c1000000-0000-0000-0000-000000000003');

-- ─── Task comments ────────────────────────────────────────────────────────
INSERT INTO task_comments (task_id, content, author_type, author_id) VALUES
  ('e1000000-0000-0000-0000-000000000001',
   'Started with the embedding pipeline. Using text-embedding-3-small via OpenRouter. Chunking strategy: 512 tokens with 128 overlap. Initial similarity scores look good — p50 recall of top-5 is ~0.87 on our test set.',
   'USER', 'a1000000-0000-0000-0000-000000000010'),
  ('e1000000-0000-0000-0000-000000000001',
   'Question on graceful degradation: should we cache the last embedding result so the agent can still run if the OpenAI API is temporarily down? Or just skip context and log a warning?',
   'USER', 'a1000000-0000-0000-0000-000000000009');

INSERT INTO task_comments (task_id, content, author_type) VALUES
  ('e1000000-0000-0000-0000-000000000001',
   E'## RAG Context Builder — Architecture Analysis\n\n**Chunking strategy assessment:** 512 tokens with 128-token overlap is a solid baseline. Consider adaptive chunking for Markdown — split on `##` headings first, then by token count within sections.\n\n**Graceful degradation:** Recommended approach:\n```java\ntry {\n    context = ragService.buildContext(taskId, teamId);\n} catch (Exception e) {\n    log.warn("RAG context unavailable, proceeding without context", e);\n    context = Collections.emptyList();\n}\n```\nThis ensures the agent always runs, even when the embedding API is down.\n\n**Similarity threshold:** Add a minimum cosine similarity cutoff (e.g. 0.3) to avoid injecting noise from weakly related documents.',
   'AGENT');

INSERT INTO task_comments (task_id, content, author_type, author_id) VALUES
  ('e1000000-0000-0000-0000-000000000002',
   'PR ready for review: adds GitHubClient with createBranch, pushFiles, and createPullRequest. Using GitHub REST API v3. PAT is AES-256 encrypted before storage. Test coverage: 84%.',
   'USER', 'a1000000-0000-0000-0000-000000000003'),
  ('e1000000-0000-0000-0000-000000000002',
   'Reviewed. Two comments: (1) The retry logic on 422 (unprocessable entity) should check if the branch already exists and not retry in that case — it will loop forever. (2) Extracting file content from markdown code blocks should handle triple backtick with and without language tag.',
   'USER', 'a1000000-0000-0000-0000-000000000002'),
  ('e1000000-0000-0000-0000-000000000007',
   'Evaluated CodeMirror 6 vs Tiptap 2. CodeMirror is better for code-heavy content, Tiptap is a better fit for rich text with wiki links. Going with Tiptap + a custom extension for [[wiki-link]] resolution.',
   'USER', 'a1000000-0000-0000-0000-000000000010');

INSERT INTO task_comments (task_id, content, author_type) VALUES
  ('e1000000-0000-0000-0000-000000000007',
   E'## DocLib Obsidian Editor — Architecture Decision\n\n**Recommended: Tiptap 2 over CodeMirror 6**\n\nTiptap''s ProseMirror foundation makes it straightforward to add custom node types for wiki-links. The `@tiptap/extension-link` extension can be modified to resolve `[[Title]]` syntax to `doc://uuid` references.\n\n**Implementation plan:**\n1. `WikiLinkExtension` — custom Tiptap extension; regex `\\[\\[(.+?)\\]\\]` → creates a non-editable link chip\n2. Backend resolver: `GET /docs/resolve?title=...` returns `{ id, title }` for autocomplete\n3. Store resolved IDs in a `data-doc-id` attribute on the node\n4. On save, persist the resolved links in the `document_links` table\n\n**Risk:** If a referenced document is deleted, the link chip becomes a dangling reference. Handle in DocumentService.delete() by setting link_text but nullifying target_doc_id.',
   'AGENT');

INSERT INTO task_comments (task_id, content, author_type, author_id) VALUES
  ('e2000000-0000-0000-0000-000000000004',
   'First draft of the pipeline YAML is ready. Maven build with Testcontainers works but is slow (~8min). Added caching for ~/.m2 and node_modules — reduced to ~4min. Code coverage check is failing at 78% — need to add tests for AgentMessageService.',
   'USER', 'a1000000-0000-0000-0000-000000000007'),
  ('e2000000-0000-0000-0000-000000000004',
   'For the Docker build: make sure the image is built with --platform linux/amd64 explicitly — the M1 Mac dev machines build arm64 by default and the staging cluster is x86. Use buildx with --push.',
   'USER', 'a1000000-0000-0000-0000-000000000006');

INSERT INTO task_comments (task_id, content, author_type) VALUES
  ('e2000000-0000-0000-0000-000000000001',
   E'## Observability Setup — Grafana Dashboard Design\n\n**Recommended panel layout (4 rows):**\n\n**Row 1 — API Health**\n- Request rate (req/s) by endpoint\n- Error rate (%) — 4xx and 5xx separately\n- p50 / p95 / p99 latency heatmap\n\n**Row 2 — LLM Agent Activity**\n- Active agent streams (gauge)\n- Token throughput (tokens/s)\n- LLM call duration distribution\n- Failed agent calls (counter)\n\n**Row 3 — Database**\n- Active DB connections vs pool max\n- Query duration p99 by type\n- Slow queries (>100ms)\n\n**Row 4 — JVM**\n- Heap used/committed/max\n- GC pause duration\n- Thread count\n\nExport as `grafana-actor-dashboard.json` and commit to `infra/monitoring/`.',
   'AGENT');

INSERT INTO task_comments (task_id, content, author_type, author_id) VALUES
  ('e3000000-0000-0000-0000-000000000001',
   'Token structure draft done. Going with a 3-tier system: primitive (slate-900, violet-500) → semantic (bg-surface, text-primary) → component (button-bg). Primitive tokens are never used in components directly — only semantic tokens.',
   'USER', 'a1000000-0000-0000-0000-000000000011'),
  ('e3000000-0000-0000-0000-000000000001',
   'Love the 3-tier approach. One question: how do we handle the "elevated surface" pattern (cards on top of bg-base)? I count 3 levels in the current design: bg-base, bg-surface, bg-elevated. Should these be semantic tokens?',
   'USER', 'a1000000-0000-0000-0000-000000000004');

INSERT INTO task_comments (task_id, content, author_type) VALUES
  ('e3000000-0000-0000-0000-000000000002',
   E'## Dark Mode Implementation — Recommended Approach\n\n**Class-based with CSS variables (preferred over Tailwind `dark:` prefix)**\n\nWhy: CSS variables allow runtime switching without a full page re-render. Tailwind dark: prefixes generate 2x the CSS.\n\n```css\n:root {\n  --bg-base: #0f1117;\n  --bg-surface: #161b27;\n  --bg-elevated: #1c2333;\n  --text-primary: #e2e8f0;\n  --text-muted: #64748b;\n  --border: #1e293b;\n  --accent: #6366f1;\n}\n\n.light {\n  --bg-base: #ffffff;\n  --bg-surface: #f8fafc;\n  /* ... */\n}\n```\n\n**Theme toggle logic:**\n```ts\nfunction toggleTheme(theme: ''dark'' | ''light'') {\n  document.documentElement.className = theme\n  window.electron.setTheme(theme)  // persist in electron-store\n}\n```\n\n**prefers-color-scheme:** Read on app init; use as default if no stored preference.',
   'AGENT');

INSERT INTO task_comments (task_id, content, author_type, author_id, created_at) VALUES
  ('e1100000-0000-0000-0000-000000000002',
   'Auth is working end-to-end. JWT validation in the filter, logout blocklist in Redis (will move to DB for simplicity). Tests cover happy path + expired token + invalid signature.',
   'USER', 'a1000000-0000-0000-0000-000000000010', NOW() - INTERVAL '111 days'),
  ('e1100000-0000-0000-0000-000000000002',
   'LGTM — one suggestion: move the blocklist to a simple DB table (jwt_blocklist) to avoid the Redis dependency in Sprint 1. Can add Redis back in Sprint 4 for performance.',
   'USER', 'a1000000-0000-0000-0000-000000000002', NOW() - INTERVAL '110 days'),
  ('e1200000-0000-0000-0000-000000000002',
   'Drag-and-drop is working across all 8 columns. Using closestCenter strategy. One issue: dragging to an empty column has no drop target — added an invisible placeholder div with min-height.',
   'USER', 'a1000000-0000-0000-0000-000000000004', NOW() - INTERVAL '83 days'),
  ('e1200000-0000-0000-0000-000000000004',
   'AnthropicLlmClient works with the SDK. OpenAiLlmClient tested against OpenRouter — works with gpt-4o-mini. The PromptBuilder clips context at 6000 tokens to avoid hitting context limits.',
   'USER', 'a1000000-0000-0000-0000-000000000002', NOW() - INTERVAL '82 days'),
  ('e2100000-0000-0000-0000-000000000001',
   'EKS is up. Cluster autoscaler is configured. One issue: nodes in the private subnet can''t pull images from ECR — needed to add VPC endpoint for ECR. Fixed and documented.',
   'USER', 'a1000000-0000-0000-0000-000000000006', NOW() - INTERVAL '111 days'),
  ('e3100000-0000-0000-0000-000000000001',
   'Storybook deployed to GitHub Pages. Build takes 2.5 min. Added chromatic for visual regression testing — will set up the dashboard next sprint.',
   'USER', 'a1000000-0000-0000-0000-000000000011', NOW() - INTERVAL '83 days');

-- ─── Task watchers ────────────────────────────────────────────────────────
INSERT INTO task_watchers (task_id, user_id) VALUES
  ('e1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000009'),
  ('e1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000002'),
  ('e1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002'),
  ('e1000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000002'),
  ('e1000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000002'),
  ('e1000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000002'),
  ('e1000000-0000-0000-0000-000000000007', 'a1000000-0000-0000-0000-000000000009'),
  ('e1000000-0000-0000-0000-000000000008', 'a1000000-0000-0000-0000-000000000002'),
  ('e2000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000007', 'a1000000-0000-0000-0000-000000000005'),
  ('e3000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002'),
  ('e3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000002'),
  ('e3000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002'),
  ('e3000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000002'),
  ('e3000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000002'),
  ('e1100000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002'),
  ('e1100000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000009'),
  ('e1100000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002'),
  ('e1200000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000009'),
  ('e1200000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000009'),
  ('e1200000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002'),
  ('e2100000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000005'),
  ('e2100000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005'),
  ('e2100000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000005'),
  ('e3100000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002'),
  ('e3100000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000002'),
  ('e3100000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000004'),
  ('e2000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000003'),
  ('e2000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000003'),
  ('e1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000006'),
  ('e1000000-0000-0000-0000-000000000007', 'a1000000-0000-0000-0000-000000000006'),
  ('e3000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000002'),
  ('e3000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000004'),
  ('e3000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000004'),
  ('e3000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005'),
  ('e3000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000005'),
  ('e2000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000008'),
  ('e2000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000008'),
  ('e1000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000009'),
  ('e1000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000009'),
  ('e1000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000009');

-- ─── Documents ────────────────────────────────────────────────────────────

INSERT INTO documents (id, team_id, created_by, title, content, source_type, scope, folder_path, created_at, updated_at) VALUES
  ('f1000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000001',
   'Engineering Handbook',
   E'# Engineering Handbook\n\n## Code Quality\n\n- PRs require at least one review before merge\n- All new code must include unit tests (target: 80% coverage)\n- No `System.out.println` — use SLF4J logging only\n- DTOs always — never serialize JPA entities directly\n\n## Git Workflow\n\n1. Create branch from `main`: `feature/ACTOR-123-short-description`\n2. Commit frequently with descriptive messages\n3. Rebase onto `main` before opening PR\n4. Squash trivial fix commits before merge\n\n## PR Checklist\n\n- [ ] Tests pass locally\n- [ ] New/changed behaviour is covered by tests\n- [ ] No hardcoded secrets or magic strings\n- [ ] TypeScript `strict` mode — no `any` without comment\n- [ ] Accessibility: WCAG 2.1 AA for frontend changes\n\n## Definition of Done\n\nA task is DONE when it is: implemented, tested, reviewed, merged, and deployed to staging.',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '90 days', NOW() - INTERVAL '30 days'),

  ('f1000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000001',
   'Security Policy',
   E'# Security Policy\n\n## Secrets Management\n\n- All secrets via environment variables — **never** hardcoded, never committed\n- `.env` files are in `.gitignore` — no exceptions\n- Production secrets in AWS Secrets Manager; dev in local `.env`\n\n## Authentication\n\n- Passwords: BCrypt cost 10 minimum\n- JWT secret: 256-bit minimum, rotated every 90 days\n- Sessions expire after 24h of inactivity\n- All API endpoints require authentication except `/auth/register` and `/auth/login`\n\n## Data Security\n\n- VCS tokens and MCP credentials: AES-256 encrypted at rest\n- Database connections: TLS required in production\n- PII (email, username) never logged\n\n## Incident Response\n\n1. Detect → contain → notify team lead within 30 min\n2. Document in incident log with timeline\n3. Postmortem within 5 business days\n4. Root cause fix within one sprint',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '85 days', NOW() - INTERVAL '20 days'),

  ('f1000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000001',
   'Onboarding Checklist',
   E'# New Team Member Onboarding\n\n## Day 1\n\n- [ ] Get GitHub access + clone `actor` repo\n- [ ] Set up local dev environment (see README)\n- [ ] Run `docker compose up` — verify DB starts\n- [ ] Run backend (`mvn spring-boot:run`) — verify `/actuator/health` returns UP\n- [ ] Run frontend (`npm run dev`) — verify login screen appears\n- [ ] Create your user account via Register\n\n## Week 1\n\n- [ ] Read `.claude/docs/overview.md` — understand what ACTOR does\n- [ ] Read `backend/CLAUDE.md` and `frontend/CLAUDE.md`\n- [ ] Pair with a team member on a small task\n- [ ] Submit your first PR (even if just a doc fix)',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '80 days', NOW() - INTERVAL '10 days'),

  ('f2000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000001',
   'Engineering Handbook',
   E'# Engineering Handbook\n\n## Infrastructure Standards\n\n- All infrastructure as code (Terraform) — no manual changes in production\n- Every Terraform module has a `README.md` and `examples/` directory\n- Changes to production require PR + review + staging deployment first\n\n## On-Call Expectations\n\n- Primary on-call: respond to P1 alerts within 15 minutes\n- Secondary on-call: respond if primary is unreachable after 30 minutes\n- All production changes during on-call require a change record',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '90 days', NOW() - INTERVAL '30 days'),

  ('f2000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000001',
   'Security Policy',
   E'# Security Policy — Platform Engineering\n\n## Network Security\n\n- All inter-service communication via mTLS (Istio)\n- Default-deny NetworkPolicy; allowlist explicitly\n- No public-facing services without WAF + DDoS protection\n\n## Access Control\n\n- Least-privilege IAM — no wildcard `*` permissions\n- Service accounts per service — no shared credentials\n- Rotate access keys every 90 days\n- MFA required for all AWS console access',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '85 days', NOW() - INTERVAL '20 days'),

  ('f3000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000001',
   'Engineering Handbook',
   E'# Engineering Handbook — Design System\n\n## Component Standards\n\n- Every component ships with: TypeScript types, Storybook stories (all variants), accessibility tests, unit tests\n- No component ships without WCAG 2.1 AA compliance verification\n- Use semantic HTML — no `<div>` for interactive elements\n- Keyboard navigation must work for all interactive components',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '90 days', NOW() - INTERVAL '30 days'),

  ('f3000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000001',
   'Accessibility Guidelines',
   E'# Accessibility Guidelines\n\n## WCAG 2.1 AA Requirements\n\n### Perceivable\n- Color contrast: 4.5:1 for normal text, 3:1 for large text\n- No information conveyed by color alone — always add icon or label\n- All images have meaningful `alt` text or are `aria-hidden`\n\n### Operable\n- All interactive elements reachable by keyboard (Tab/Shift+Tab)\n- Focus indicator always visible (never `outline: none` without replacement)\n- Animations: respect `prefers-reduced-motion`',
   'TEXT', 'COMPANY', NULL, NOW() - INTERVAL '75 days', NOW() - INTERVAL '15 days'),

  ('f1000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002',
   'Agent System Overview',
   E'# Agent System Overview\n\n## Agent Roles\n\n| Column | Agent | Focus |\n|--------|-------|-------|\n| REQUIREMENT_ENGINEER | RE Agent | Clarify requirements, acceptance criteria |\n| ANALYST | Analyst Agent | Break down into subtasks, effort estimation |\n| ARCHITECT | Architect Agent | System design, component diagrams |\n| CODER | Coder Agent | Implementation plan, code generation |\n| TESTER | Tester Agent | Test cases, edge cases, QA checklist |\n| AI_KNOWLEDGE_BASE | KB Agent | Extract insights to `.claude/docs/` |\n| DEVOPS | DevOps Agent | Deployment config, CI/CD scripts |\n| FINISH | — | Task complete — no LLM calls |',
   'TEXT', 'TEAM', NULL, NOW() - INTERVAL '50 days', NOW() - INTERVAL '5 days'),

  ('f1000000-0000-0000-0000-000000000005', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000010',
   'RAG Architecture Notes',
   E'# RAG Architecture\n\n## Embedding Model\n\n- Model: `text-embedding-3-small` (OpenAI / OpenRouter)\n- Dimension: 1536\n- Index: pgvector IVFFlat (100 lists)\n- Similarity: cosine distance\n\n## Chunking Strategy\n\n- Documents: split by `##` heading, then by 512-token chunks with 128-token overlap\n- Tasks: title + description as single chunk (no overlap needed)\n- Comments: each comment is a separate chunk',
   'TEXT', 'TEAM', 'Architecture', NOW() - INTERVAL '35 days', NOW() - INTERVAL '3 days'),

  ('f1000000-0000-0000-0000-000000000006', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002',
   'Sprint Ceremonies Runbook',
   E'# Sprint Ceremonies Runbook\n\n## Sprint Planning (Monday, Sprint Start)\n\n**Duration:** 2h max\n\n1. PO presents prioritised backlog (top 20 items)\n2. Team estimates velocity for each item (1/2/4/8 SP)\n3. SM fills sprint: drag items from backlog into sprint based on team capacity\n4. Sprint goal is defined — one sentence, agreed by all\n\n## Daily Standup (Every day, 09:15)\n\n**Duration:** 15 min max, standing\n\nEach person:\n- What did I complete yesterday?\n- What am I working on today?\n- Any blockers?',
   'TEXT', 'TEAM', NULL, NOW() - INTERVAL '40 days', NOW() - INTERVAL '7 days'),

  ('f1000000-0000-0000-0000-000000000007', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000003',
   'API Design Patterns',
   E'# API Design Patterns\n\n## REST Conventions\n\n- Base path: `/api/v1`\n- Resource names: plural nouns (`/tasks`, `/sprints`)\n- Nested resources for team-scoped data: `/teams/{teamId}/sprints`\n- IDs: UUID everywhere — never auto-increment integers in URLs\n\n## Response Codes\n\n| Situation | Code |\n|-----------|------|\n| Created | 201 |\n| Updated / fetched | 200 |\n| Deleted | 204 |\n| Validation error | 400 |\n| Not authenticated | 401 |\n| Not authorised | 403 |\n| Not found | 404 |',
   'TEXT', 'TEAM', 'Architecture', NOW() - INTERVAL '45 days', NOW() - INTERVAL '8 days'),

  ('f2000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005',
   'Infrastructure Runbook',
   E'# Infrastructure Runbook\n\n## Deploy to Staging\n\n```bash\ngh workflow run deploy.yml -f environment=staging -f version=main\n```\n\n## Check Application Health\n\n```bash\nkubectl get pods -n actor-core\nkubectl logs -n actor-core deploy/actor-backend --tail=100\ncurl https://staging.actor.internal/actuator/health\n```\n\n## Rollback\n\n```bash\nkubectl rollout undo deployment/actor-backend -n actor-core\n```',
   'TEXT', 'TEAM', NULL, NOW() - INTERVAL '55 days', NOW() - INTERVAL '4 days'),

  ('f2000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006',
   'Kubernetes Cluster Configuration',
   E'# Kubernetes Cluster Configuration\n\n## Namespaces\n\n| Namespace | Purpose | CPU Quota | RAM Quota |\n|-----------|---------|-----------|----------|\n| `actor-core` | ACTOR Core backend | 4 cores | 8 GB |\n| `platform-eng` | Observability tools | 6 cores | 16 GB |\n| `design-system` | Storybook + CDN | 2 cores | 4 GB |',
   'TEXT', 'TEAM', 'Infrastructure', NOW() - INTERVAL '48 days', NOW() - INTERVAL '6 days'),

  ('f2000000-0000-0000-0000-000000000005', 'b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000007',
   'Incident Playbook',
   E'# Incident Playbook\n\n## Severity Levels\n\n| Level | Definition | Response Time |\n|-------|------------|--------------|\n| P1 — Critical | Production down, data loss risk | 15 min |\n| P2 — High | Degraded service, partial outage | 30 min |\n| P3 — Medium | Non-critical feature broken | 4h |\n| P4 — Low | Minor issue, workaround exists | Next sprint |',
   'TEXT', 'TEAM', NULL, NOW() - INTERVAL '42 days', NOW() - INTERVAL '5 days'),

  ('f3000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002',
   'Component Library Guide',
   E'# Component Library Guide\n\n## How to Use Components\n\n```tsx\nimport { Button, Input, Card } from ''@actor/ui''\n\n<Button variant="primary" size="md" onClick={handleClick}>\n  Save Changes\n</Button>\n```\n\n## Design Tokens\n\nAlways use tokens — never hardcoded colors or spacing:\n\n```tsx\n// ❌ Wrong\n<div style={{ backgroundColor: ''#6366f1'' }}>\n\n// ✅ Correct\n<div className="bg-accent">\n```',
   'TEXT', 'TEAM', NULL, NOW() - INTERVAL '60 days', NOW() - INTERVAL '4 days'),

  ('f3000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000013',
   'Design Tokens Reference',
   E'# Design Tokens Reference\n\n## Color Tokens\n\n| Token | Value | Usage |\n|-------|-------|-------|\n| `--color-bg-base` | `#0d0f1a` | Page background |\n| `--color-bg-surface` | `#151929` | Card, panel background |\n| `--color-bg-elevated` | `#1e2235` | Dropdown, modal background |\n| `--color-accent` | `#6366f1` | Primary buttons, links, focus rings |\n\n## Typography\n\n- Font: Inter (variable weight)\n- Base size: 16px\n- Scale: 10 / 11 / 12 / 14 / 16 / 18 / 20 / 24 / 32px',
   'TEXT', 'TEAM', NULL, NOW() - INTERVAL '30 days', NOW() - INTERVAL '2 days'),

  ('f3000000-0000-0000-0000-000000000005', 'b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000011',
   'Storybook Contribution Guide',
   E'# Storybook Contribution Guide\n\n## Story Structure\n\n```tsx\nimport type { Meta, StoryObj } from ''@storybook/react''\nimport { Button } from ''./Button''\n\nconst meta: Meta<typeof Button> = {\n  title: ''Components/Button'',\n  component: Button,\n}\n\nexport default meta\ntype Story = StoryObj<typeof Button>\n\nexport const Primary: Story = {\n  args: { variant: ''primary'', children: ''Click me'' }\n}\n```',
   'TEXT', 'TEAM', 'Guides', NOW() - INTERVAL '25 days', NOW() - INTERVAL '1 day'),

  ('f9000000-0000-0000-0000-000000000001', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002',
   'Sprint Planning Template',
   E'# Sprint Planning Template (Personal)\n\n## Pre-Planning Checklist\n- [ ] Backlog is groomed and prioritised\n- [ ] All items have story point estimates\n- [ ] Sprint goal draft ready\n- [ ] Team capacity calculated\n\n## Sprint Goal Formula\n\n> "By the end of Sprint N, we will [deliver X] so that [user value Y]. We will know we succeeded when [measurable outcome Z]."',
   'TEXT', 'PERSONAL', NULL, NOW() - INTERVAL '14 days', NOW() - INTERVAL '1 day'),

  ('f9000000-0000-0000-0000-000000000002', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000003',
   'Dev Environment Setup Notes',
   E'# Dev Environment Setup (Personal)\n\n## macOS Setup\n\n```bash\nbrew install openjdk@21 node maven\n```\n\n## Useful Aliases\n\n```bash\nalias actor-db="docker exec -it actor-postgres psql -U actor -d actor"\nalias actor-backend="cd ~/dev/actor/backend && mvn spring-boot:run"\nalias actor-frontend="cd ~/dev/actor/frontend && npm run dev"\n```',
   'TEXT', 'PERSONAL', NULL, NOW() - INTERVAL '60 days', NOW() - INTERVAL '20 days'),

  ('f9000000-0000-0000-0000-000000000003', 'b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000010',
   'RAG Research Notes',
   E'# RAG Research Notes (Personal)\n\n## Experiment Results\n\n| Strategy | Recall@5 | Latency (p50) |\n|----------|----------|---------------|\n| BM25 only | 0.71 | 5ms |\n| Vector only | 0.82 | 45ms |\n| Hybrid (BM25 + vector) | 0.89 | 52ms |\n| Vector + rerank | 0.91 | 180ms |\n\n**Decision: Vector-only for Sprint 3 (good enough, low latency). Add hybrid search in Sprint 5.**',
   'TEXT', 'PERSONAL', NULL, NOW() - INTERVAL '20 days', NOW() - INTERVAL '3 days'),

  ('f9000000-0000-0000-0000-000000000004', 'b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005',
   'Incident Response Templates',
   E'# Incident Templates (Personal)\n\n## P1 Slack Message Template\n\n```\n🚨 *P1 INCIDENT — [SERVICE] [BRIEF DESCRIPTION]*\n\n*Status:* Investigating\n*Impact:* [Who is affected, what is broken]\n*Incident commander:* @diana\n```\n\n## My On-Call Checklist\n\n- [ ] PagerDuty app on phone with Do Not Disturb bypassed\n- [ ] VPN access configured\n- [ ] kubectl access to staging + prod',
   'TEXT', 'PERSONAL', NULL, NOW() - INTERVAL '30 days', NOW() - INTERVAL '5 days'),

  ('f9000000-0000-0000-0000-000000000005', 'b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000011',
   'Component Design Notes',
   E'# Component Design Notes (Personal)\n\n## Upcoming Components (Sprint 3 candidates)\n\n- [ ] Modal / Dialog (accessible, focus trap)\n- [ ] Toast / Notification system\n- [ ] DataTable (sorting, pagination)\n- [ ] Tabs component\n- [ ] Badge / Tag\n- [ ] Avatar with fallback\n- [ ] Skeleton loader',
   'TEXT', 'PERSONAL', NULL, NOW() - INTERVAL '10 days', NOW() - INTERVAL '1 day');

-- ─── Task document links ───────────────────────────────────────────────────
UPDATE tasks SET document_id = 'f1000000-0000-0000-0000-000000000005'
  WHERE id = 'e1000000-0000-0000-0000-000000000001';
UPDATE tasks SET document_id = 'f3000000-0000-0000-0000-000000000003'
  WHERE id = 'e1000000-0000-0000-0000-000000000007';
UPDATE tasks SET document_id = 'f2000000-0000-0000-0000-000000000003'
  WHERE id = 'e2000000-0000-0000-0000-000000000004';
UPDATE tasks SET document_id = 'f3000000-0000-0000-0000-000000000004'
  WHERE id = 'e3000000-0000-0000-0000-000000000001';

-- ─── User absences ────────────────────────────────────────────────────────
INSERT INTO user_absences (id, user_id, start_date, end_date, reason) VALUES
  ('ab000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002', '2026-05-05', '2026-05-16', 'Jahresurlaub'),
  ('ab000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000003', '2026-05-02', '2026-05-03', 'Krankheit'),
  ('ab000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000005', '2026-05-12', '2026-05-14', 'KubeCon Conference Amsterdam'),
  ('ab000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000006', '2026-05-19', '2026-05-21', 'AWS Advanced Training'),
  ('ab000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000007', '2026-05-05', '2026-05-07', 'Krankheit'),
  ('ab000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000008', '2026-05-26', '2026-05-28', 'Domain-Driven Design Workshop'),
  ('ab000000-0000-0000-0000-000000000007', 'a1000000-0000-0000-0000-000000000010', '2026-06-01', '2026-06-12', 'Sommerurlaub'),
  ('ab000000-0000-0000-0000-000000000008', 'a1000000-0000-0000-0000-000000000013', '2026-06-15', '2026-06-30', 'Jahresurlaub');

-- ─── Team chat messages ───────────────────────────────────────────────────
INSERT INTO messages (team_id, sender_id, content) VALUES
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002',
   'RAG context PR is up for review — embedding latency is under 80ms p99 on the test dataset. Please take a look before EOD.'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000009',
   'Sprint 3 velocity is looking good — 8 tasks with 40 SP total. Let me know if anyone is blocked.'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000010',
   'Tiptap extension for wiki-links is working! [[DocTitle]] now resolves to the document in the DocLib. Demo tomorrow at standup.'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005',
   'CI pipeline is now running in ~4min with caching. Testcontainers were the bottleneck — using TC_REUSE now.'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006',
   'Grafana dashboard JSON is committed to infra/monitoring/. Staging is already showing metrics — looks great.'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000011',
   'Color token PR is merged. Starting on the Button component now — using the new semantic tokens throughout.'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000004',
   'Dark mode is working in Electron! electron-store persists the preference correctly. Screenshot in the PR.');

INSERT INTO messages (team_id, sender_id, content, created_at) VALUES
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000009', 'Guten Morgen alle! Sprint 3 läuft gut — wir sind auf Kurs. Reminder: Standup in 15 Minuten.', NOW() - INTERVAL '10 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000003', 'GitHub VCS Integration PR ist durch den Review. Brauche noch einen zweiten Reviewer — @ethan könntest du drüberschauen?', NOW() - INTERVAL '10 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000006', 'Klar, schau ich mir heute Nachmittag an.', NOW() - INTERVAL '10 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000010', 'Kleine Warnung: die Anthropic API hatte heute Morgen 15 min Downtime. Graceful degradation greift aber korrekt — Agents laufen ohne RAG-Kontext weiter.', NOW() - INTERVAL '9 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002', 'Sprint 3 Review ist am Freitag 15 Uhr. Bitte alle Tasks bis Donnerstag Abend in FINISH bewegen. Danke!', NOW() - INTERVAL '7 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000004', 'SSE Streaming läuft jetzt auch im TaskDetail — gleiche Implementierung wie TicketDetail. Streaming bubble mit blinkendem Cursor sieht schick aus', NOW() - INTERVAL '7 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000010', 'DocLib Tiptap Editor: [[wiki-link]] Autocomplete funktioniert! Morgen Demo im Standup.', NOW() - INTERVAL '6 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000009', 'Super Sprint 3 Ergebnis! Velocity: 40 SP. Alle kritischen Features delivered.', NOW() - INTERVAL '3 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000008', 'Frage für Sprint 4 Planning: sollten wir CORS Hardening und Rate Limiting priorisieren?', NOW() - INTERVAL '2 days'),
  ('b1000000-0000-0000-0000-000000000001', 'a1000000-0000-0000-0000-000000000002', 'George, absolut richtig. Ich bewege beide Tasks nach oben im Backlog. CORS und Rate Limiting kommen in Sprint 4 rein.', NOW() - INTERVAL '2 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005', 'Monitoring Stack ist jetzt vollständig: Prometheus scrapet alle Spring Boot Actuator Metriken, Grafana Dashboards sind deployed.', NOW() - INTERVAL '12 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000012', 'ELK Stack: Kibana Index Pattern ist eingerichtet. Structured Logging mit JSON läuft. Retention Policy 30 Tage ist aktiv.', NOW() - INTERVAL '11 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000007', 'OpenTelemetry Traces gehen jetzt in Jaeger. Das Trace Waterfall für LLM Calls ist super hilfreich — ich sehe genau wo die Latenz entsteht (embedding ~45ms, LLM call ~800ms).', NOW() - INTERVAL '9 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006', 'CI Pipeline ist jetzt unter 4 Minuten: Maven Cache + node_modules Cache machen den Unterschied.', NOW() - INTERVAL '7 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000012', 'Trivy Scan ist in der CI Pipeline. Aktuell 0 CRITICAL CVEs im Backend Image.', NOW() - INTERVAL '1 day'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002', 'Design Review heute 14 Uhr: Julia zeigt den Button Component finalen Stand, Lena zeigt die Token-Struktur.', NOW() - INTERVAL '14 days'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000011', 'Button Component ist fertig — alle 4 Varianten, 3 Größen, Loading State mit Spinner. Storybook Stories sind durch den a11y Check.', NOW() - INTERVAL '13 days'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000013', 'Token-Referenz-Dokument ist in der DocLib — "Design Tokens Reference". Schaut es euch an.', NOW() - INTERVAL '10 days'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000011', 'Issues sind gefixt. Focus ring ist jetzt `outline: 2px solid var(--color-accent); outline-offset: 2px` — funktioniert in allen Browsern.', NOW() - INTERVAL '6 days'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000013', 'Sprint 2 läuft super! Alle Tasks außer Form Components sind in FINISH oder TESTER.', NOW() - INTERVAL '3 days');

-- ─── Direct messages ──────────────────────────────────────────────────────
INSERT INTO direct_messages (team_id, sender_id, receiver_id, content, created_at) VALUES
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000006',
   'Hey Ethan, hast du schon den Terraform RDS Module PR gemergt? Ich brauche den Endpoint für den Backend Deploy.', NOW() - INTERVAL '8 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000003',
   'Ja, ist durch. Endpoint ist im Terraform Output: `module.rds.endpoint`. Steht auch im Infra Runbook.', NOW() - INTERVAL '8 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000006',
   'Danke! Noch eine Frage: welches Docker Base Image nutzt ihr für den Backend Container? temurin:21-jre-alpine?', NOW() - INTERVAL '7 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000006', 'a1000000-0000-0000-0000-000000000003',
   'Genau, eclipse-temurin:21.0.7-jre-alpine. Wichtig: immer den spezifischen Minor-Version-Tag, nie "21-latest" — sonst bricht der Trivy Scan unerwartet.', NOW() - INTERVAL '7 days'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000004',
   'Carol, wie läuft die Tailwind v4 Migration in der Design System Storybook? Wir hatten im ACTOR Frontend ein paar kleinere Probleme.', NOW() - INTERVAL '11 days'),
  ('b1000000-0000-0000-0000-000000000003', 'a1000000-0000-0000-0000-000000000004', 'a1000000-0000-0000-0000-000000000002',
   'Lief eigentlich smooth! Der Trick ist: kein tailwind.config.js mehr, alles in index.css via @theme. Autoprefixer weg, @tailwindcss/vite als Plugin.', NOW() - INTERVAL '11 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000005', 'a1000000-0000-0000-0000-000000000007',
   'Fiona, kannst du die OTel Traces noch heute testen? Wir haben morgen das Sprint Review und ich möchte die Jaeger Demo zeigen.', NOW() - INTERVAL '5 days'),
  ('b1000000-0000-0000-0000-000000000002', 'a1000000-0000-0000-0000-000000000007', 'a1000000-0000-0000-0000-000000000005',
   'Tests laufen gerade. Sieht gut aus — ich sehe die LLM Call Spans mit ~780ms Durchschnitt. Screenshot folgt.', NOW() - INTERVAL '4 days');
