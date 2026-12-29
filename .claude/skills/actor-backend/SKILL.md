---
name: actor-backend
description: Implement or change ACTOR backend behavior in Spring Boot 4 and Java 25 while preserving DDD, security, and API conventions.
---

# ACTOR Backend Changes

Use for backend tasks under `backend/`. Read `backend/GEMINI.md` and `.agents/rules/backend.md` first; consult `.claude/docs/api.md`, `domain-model.md`, or `security.md` for the affected area.

## Workflow
1. Locate the existing domain implementation and a neighboring test. Keep new code in the existing domain package.
2. Keep controllers focused on HTTP concerns. Validate request DTOs, return DTOs, and keep business logic in services.
3. Check authorization at the endpoint and confirm that resource IDs belong to the requested team. Follow the exact expression and method signature used by nearby endpoints and `TeamSecurity`.
4. Use transactions for multi-step mutations. Use repositories and existing exception types instead of duplicating persistence or error handling.
5. If the schema changes, follow `.claude/skills/actor-migration/SKILL.md`.
6. Update relevant tests and `.claude/docs/api.md` when observable contracts change.

## Verification
- Compile: `mvn -f backend/pom.xml compile -DskipTests`
- Unit suite: `mvn -f backend/pom.xml test`
- For database/security integration coverage, consult `.claude/skills/actor-verify/SKILL.md` and the configured Docker test profile.

Report commands actually run and their outcomes; do not state that unrun checks passed.
