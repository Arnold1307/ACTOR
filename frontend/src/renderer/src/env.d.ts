/// <reference types="vite/client" />

import { StartupCheckResult, User } from './shared/types'

interface ElectronAPI {
  checkDependencies: () => Promise<StartupCheckResult>
  getUser: () => Promise<User | null>
  setUser: (user: User) => Promise<void>
  clearUser: () => Promise<void>
  getBackendUrl: () => Promise<string>
  setBackendUrl: (url: string) => Promise<void>
  getAuthToken: () => Promise<string | null>
  setAuthToken: (token: string | null) => Promise<void>
  minimize: () => void
  maximize: () => void
  close: () => void
  runAgent: (agentRole: string, ticketContext: string) => Promise<{ success: boolean; output: string }>
  getPendingInviteToken: () => Promise<string | null>
  clearPendingInviteToken: () => Promise<void>
  onInvitation: (cb: (token: string) => void) => void
  getNotes: () => Promise<string>
  setNotes: (notes: string) => Promise<void>
  clearNotes: () => Promise<void>
  openExternal: (url: string) => Promise<void>
  readFile: (filePath: string) => Promise<{ content: string | null }>
  writeFile: (filePath: string, content: string) => Promise<{ success: boolean }>
  openFolderDialog: () => Promise<string | null>
  getLocalProjectPath: (userId: string, teamId: string) => Promise<string | null>
  setLocalProjectPath: (userId: string, teamId: string, path: string | null) => Promise<void>
}

declare global {
  interface Window {
    electron: ElectronAPI
  }
}
