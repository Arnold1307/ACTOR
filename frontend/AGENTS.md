# Frontend — AGENTS.md

Frontend Agent conventions for Electron + React + TypeScript.
See [frontend/GEMINI.md](GEMINI.md) for full architecture details.

Key points:
- API calls must go through `useAppStore` actions.
- No `localStorage` for JWT tokens; use IPC `electron-store`.
- Follow Domain-Driven Design in `frontend/src/renderer/src/`.
- Run `npm test` and `npm run build` to verify changes.
