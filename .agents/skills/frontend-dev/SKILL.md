---
name: frontend-dev
description: Use this skill when building, testing, linting, or running the ACTOR Electron + React frontend application.
---

# Frontend Development Skill

Provides instructions and scripts to build, test, and run the ACTOR desktop application frontend (Electron 41, React 18, TypeScript 5, Vite, Vitest).

## Available Commands & Scripts

### 1. Compile & Typecheck
Run the build script to compile TypeScript and bundle assets with Electron-Vite:
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/frontend-dev/scripts/compile.ps1
```
Or directly:
```bash
cd frontend && npm run build
```

### 2. Run Test Suite
Run Vitest unit and component tests:
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/frontend-dev/scripts/test.ps1
```
Or directly:
```bash
cd frontend && npm test
```

### 3. Launch Development Server
Start Vite dev server and launch the Electron desktop window:
```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/frontend-dev/scripts/dev.ps1
```
Or directly:
```bash
cd frontend && npm run dev
```

## Diagnostics & Troubleshooting
- Ensure dependencies are up to date: `cd frontend && npm install`.
- Check for styling issues: tokens must match `@theme` declarations in `src/renderer/src/assets/index.css`.
- Ensure IPC handlers are aligned between `src/main/index.ts` and `src/preload/index.ts`.
