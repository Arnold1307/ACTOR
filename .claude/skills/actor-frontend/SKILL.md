---
name: actor-frontend
description: Implement ACTOR Electron and React frontend changes using the existing DDD folders, Zustand store, and secure IPC bridge.
---

# ACTOR Frontend Changes

Use for frontend tasks under `frontend/`. Read `frontend/GEMINI.md` and `.agents/rules/frontend.md` first.

## Workflow
1. Put code in the appropriate renderer domain folder; use `shared/` only for genuinely cross-domain concerns.
2. Put HTTP calls in the domain API module and expose shared operations through `useAppStore` actions. Components must not call Axios directly.
3. Keep shared TypeScript DTOs and enum values aligned with backend DTOs. Update API documentation when a REST contract changes.
4. Preserve secure Electron defaults and the existing typed `contextBridge` API. Never move auth tokens to localStorage.
5. Update focused tests for changed behavior and follow existing mocking patterns.

## Verification
- Build: `npm --prefix frontend run build`
- Tests: `npm --prefix frontend test`

Report commands actually run and their outcomes; do not state that unrun checks passed.
