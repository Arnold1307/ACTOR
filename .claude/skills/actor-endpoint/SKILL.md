---
name: actor-endpoint
description: Implement or change an ACTOR REST endpoint across Spring controller, DTO, authorization, frontend API/store, TypeScript types, and API documentation.
---

# ACTOR REST Endpoint

Use for a new or changed endpoint or request/response field. Read `backend/GEMINI.md`, `frontend/GEMINI.md`, `.agents/rules/backend.md`, and `.claude/docs/api.md`. Follow `.claude/skills/actor-backend/SKILL.md` for backend conventions.

An endpoint contract spans the backend request/response DTO, frontend TypeScript type, domain API module, Zustand action/slice when used by the UI, and `.claude/docs/api.md`.

## Workflow
1. Find a neighboring endpoint in the same domain and follow its package layout and naming. Check the real API base path and current DTO before editing documentation.
2. Backend: add or update a validated request DTO and response DTO. Keep the controller thin and map entities at the service/mapper boundary.
3. Authorization: use the `TeamSecurity` method and exact SpEL signature shown by a neighboring controller. Team-scoped resource lookups must verify that the loaded resource belongs to the requested team; do not trust an ID alone.
4. Service: keep business logic in the domain service, use transactions for multi-step mutations, and use the existing exception handling conventions.
5. Frontend: update `frontend/src/renderer/src/shared/types/index.ts` and the domain API module under `frontend/src/renderer/src/<domain>/`. Route UI calls through a `useAppStore` action/slice; components must not call Axios directly. Follow the interceptor for auth rather than attaching tokens manually.
6. Update `.claude/docs/api.md` so request and response examples match the implemented behavior. Add or update focused backend and frontend tests for changed behavior.
7. If the change affects persisted columns, constraints, or enum data, follow `.claude/skills/actor-migration/SKILL.md`.

## Verification
- Backend: `mvn -f backend/pom.xml test`
- Frontend: `npm --prefix frontend test`
- For backend integration tests that require PostgreSQL/Testcontainers, use the Docker-enabled path in `.claude/skills/actor-verify/SKILL.md`.

Before reporting completion, compare the Java DTO, TypeScript type, API module, store usage, and API documentation. State which checks actually ran and their results.
