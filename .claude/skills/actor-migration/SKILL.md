---
name: actor-migration
description: Add or review PostgreSQL schema changes for ACTOR using ordered Flyway migrations and entity/schema compatibility checks.
---

# ACTOR Flyway Migration

Use whenever a backend change alters persisted data or database constraints. Read `backend/GEMINI.md`, `.agents/rules/backend.md`, `.claude/docs/database-rag.md`, and the current migration files.

## Workflow
1. Inspect all migrations in `backend/src/main/resources/db/migration/` and choose the next unused version. The current baseline must be checked in the repository; do not assume a version from old documentation.
2. Add a new `V<version>__<description>.sql` migration. Never edit a migration that may already have run in any environment.
3. Use PostgreSQL-compatible SQL and preserve existing data. Consider nullability, defaults, indexes, foreign keys, rollback/forward deployment order, and large-table impact.
4. Keep JPA entities, repositories, DTOs, validation, and TypeScript types consistent with the resulting schema. Hibernate uses validation; it must not be used to generate production schema changes.
5. Update `.claude/docs/domain-model.md` or `.claude/docs/database-rag.md` when the documented model changes.
6. Add or update tests for the changed persistence behavior. For integration tests, follow the existing `AbstractIntegrationTest` and Docker profile patterns.

## Verification
- Compile backend: `mvn -f backend/pom.xml compile -DskipTests`
- Run backend tests: `mvn -f backend/pom.xml test`
- For migration/integration coverage, use the Docker-enabled verification path documented in `.claude/skills/actor-verify/SKILL.md`.

Do not claim migration execution was verified unless it was actually applied against a disposable/test database and the result was checked.
