import '@testing-library/jest-dom'
import { vi, type Mock } from 'vitest'

// ── Mock window.electron (preload IPC bridge) ──────────────────
const electronMock: Record<string, Mock> = {
  // Startup
  checkDependencies: vi.fn(() => Promise.resolve({ ok: true })),

  // User store
  getUser: vi.fn(() => Promise.resolve(null)),
  setUser: vi.fn(() => Promise.resolve()),
  clearUser: vi.fn(() => Promise.resolve()),

  // Settings
  getBackendUrl: vi.fn(() => Promise.resolve('http://localhost:8080')),
  setBackendUrl: vi.fn(() => Promise.resolve()),

  // Auth token
  getAuthToken: vi.fn(() => Promise.resolve(null)),
  setAuthToken: vi.fn(() => Promise.resolve()),

  // Window controls
  minimize: vi.fn(),
  maximize: vi.fn(),
  close: vi.fn(),

  // Agent runner
  runAgent: vi.fn(() => Promise.resolve({ success: true })),

  // Invitation deep-link
  getPendingInviteToken: vi.fn(() => Promise.resolve(null)),
  clearPendingInviteToken: vi.fn(() => Promise.resolve()),
  onInvitation: vi.fn(),

  // Notes
  getNotes: vi.fn(() => Promise.resolve('')),
  setNotes: vi.fn(() => Promise.resolve()),
  clearNotes: vi.fn(() => Promise.resolve()),

  // External URL
  openExternal: vi.fn(() => Promise.resolve()),

  // Local file system
  readFile: vi.fn(() => Promise.resolve({ content: null })),
  writeFile: vi.fn(() => Promise.resolve({ success: true })),

  // Local project folder
  openFolderDialog: vi.fn(() => Promise.resolve(null)),
  getLocalProjectPath: vi.fn(() => Promise.resolve(null)),
  setLocalProjectPath: vi.fn(() => Promise.resolve()),
}

// Keep jsdom's non-enumerable window properties (such as `location`) intact;
// replacing `window` with an object spread breaks browser-aware dependencies.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
;(window as any).electron = electronMock

// Export for test access / per-test override
export { electronMock }
