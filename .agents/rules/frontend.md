---
trigger:
  path: "frontend/**"
---

# Frontend Development Rules (Electron + React)

These rules apply whenever viewing or editing files in the `frontend/` directory.

---

## 1. Electron Security Model
- Maintain complete isolation: `contextIsolation: true`, `nodeIntegration: false`, `sandbox: true`.
- Never expose dangerous Node.js APIs in the preload script. Use explicit, narrow IPC channels in `src/preload/index.ts`.
- Sensitive tokens (JWT) must be stored via `electron-store` accessed through IPC (`window.electron.getAuthToken` / `setAuthToken`), never `localStorage`.

---

## 2. React & Zustand State Management
- All API calls and remote mutations must be encapsulated within Zustand actions in `frontend/src/renderer/src/shared/store/useAppStore.ts`.
- UI components should only dispatch store actions and subscribe to store selectors.
- For Kanban task reordering and column changes, perform optimistic local updates using `findTask` and `patchTask`.

---

## 3. Styling & Tailwind CSS 4
- The project uses Tailwind CSS 4 (`@tailwindcss/vite`).
- Theme tokens, custom colors, and extensions are declared via `@theme` in `src/renderer/src/assets/index.css`.
- Do not create a `tailwind.config.js` file.

---

## 4. Verification Commands
- `npm run dev`: Launch the Vite dev server and Electron app.
- `npm test`: Run Vitest unit tests.
- `npm run build`: Type-check and build the bundle via `electron-vite build`.
