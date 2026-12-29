import { contextBridge, ipcRenderer } from 'electron'

contextBridge.exposeInMainWorld('electron', {
  // Startup
  checkDependencies: () => ipcRenderer.invoke('startup:check'),

  // User store
  getUser: () => ipcRenderer.invoke('store:get-user'),
  setUser: (user: unknown) => ipcRenderer.invoke('store:set-user', user),
  clearUser: () => ipcRenderer.invoke('store:clear-user'),

  // Settings
  getBackendUrl: () => ipcRenderer.invoke('store:get-backend-url'),
  setBackendUrl: (url: string) => ipcRenderer.invoke('store:set-backend-url', url),

  // Auth token (stored encrypted in main process)
  getAuthToken: () => ipcRenderer.invoke('store:get-auth-token'),
  setAuthToken: (token: string | null) => ipcRenderer.invoke('store:set-auth-token', token),

  // Window controls
  minimize: () => ipcRenderer.send('window:minimize'),
  maximize: () => ipcRenderer.send('window:maximize'),
  close: () => ipcRenderer.send('window:close'),

  // Agent runner
  runAgent: (agentRole: string, ticketContext: string) =>
    ipcRenderer.invoke('agent:run', { agentRole, ticketContext }),

  // Invitation deep-link
  getPendingInviteToken: () => ipcRenderer.invoke('store:get-pending-invite-token'),
  clearPendingInviteToken: () => ipcRenderer.invoke('store:clear-pending-invite-token'),
  onInvitation: (cb: (token: string) => void) =>
    ipcRenderer.on('invitation:pending', (_, token) => cb(token)),

  // Notes — persisted in electron-store (not localStorage, per ADR-002)
  getNotes: (): Promise<string> => ipcRenderer.invoke('store:get-notes'),
  setNotes: (notes: string): Promise<void> => ipcRenderer.invoke('store:set-notes', notes),
  clearNotes: (): Promise<void> => ipcRenderer.invoke('store:clear-notes'),

  // External URL (opens in default browser)
  openExternal: (url: string) => ipcRenderer.invoke('shell:open-external', url),

  // Local file system (KB Agent doc changes)
  readFile: (filePath: string): Promise<{ content: string | null }> =>
    ipcRenderer.invoke('fs:read-file', filePath),
  writeFile: (filePath: string, content: string): Promise<{ success: boolean }> =>
    ipcRenderer.invoke('fs:write-file', filePath, content),

  // Local project folder — per user + team
  openFolderDialog: (): Promise<string | null> => ipcRenderer.invoke('dialog:open-folder'),
  getLocalProjectPath: (userId: string, teamId: string): Promise<string | null> =>
    ipcRenderer.invoke('store:get-project-path', userId, teamId),
  setLocalProjectPath: (userId: string, teamId: string, path: string | null): Promise<void> =>
    ipcRenderer.invoke('store:set-project-path', userId, teamId, path),
})
