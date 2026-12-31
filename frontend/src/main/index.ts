import { app, BrowserWindow, dialog, ipcMain, net, protocol, shell } from 'electron'
import { dirname, join } from 'path'
import { pathToFileURL } from 'url'
import { promises as fs } from 'fs'
import { electronApp, optimizer, is } from '@electron-toolkit/utils'
import { runStartupChecks } from './startup'
import { getUser, setUser, clearUser, getBackendUrl, setBackendUrl, getAuthToken, setAuthToken, getPendingInviteToken, setPendingInviteToken, getLocalProjectPath, setLocalProjectPath, getAllProjectPaths, getNotes, setNotes, clearNotes } from './store'
import { isInside, isSamePage, resolveProjectPath, safeExternalUrl } from './guards'
import { spawn } from 'child_process'

let mainWindow: BrowserWindow | null = null

// Die gebaute App lädt unter app://. statt file://: Nur diesen Ursprung lässt die CORS-Regel des Backends zu.
const RENDERER_ROOT = join(__dirname, '../renderer')
protocol.registerSchemesAsPrivileged([{ scheme: 'app', privileges: { standard: true, secure: true, supportFetchAPI: true } }])

function serveRenderer(): void {
  protocol.handle('app', (request) => {
    const file = join(RENDERER_ROOT, decodeURIComponent(new URL(request.url).pathname))
    if (!isInside(RENDERER_ROOT, file)) return new Response(null, { status: 404 })
    return net.fetch(pathToFileURL(file).toString())
  })
}

async function openExternal(url: unknown): Promise<void> {
  const safeUrl = safeExternalUrl(url)
  if (safeUrl) await shell.openExternal(safeUrl)
  else console.warn('Externer Link abgelehnt: nur http, https und mailto sind erlaubt')
}

function parseInviteToken(url: string): string | null {
  // actor://invite/TOKEN  or  actor://invite?token=TOKEN
  const match = url.match(/actor:\/\/invite\/([^/?#]+)/)
  return match ? match[1] : null
}

function handleDeepLink(url: string): void {
  const token = parseInviteToken(url)
  if (!token) return
  setPendingInviteToken(token)
  mainWindow?.webContents.send('invitation:pending', token)
}

// Windows/Linux: handle second-instance deep link before window is ready
const gotSingleLock = app.requestSingleInstanceLock()
if (!gotSingleLock) {
  app.quit()
} else {
  app.on('second-instance', (_, argv) => {
    const url = argv.find((a) => a.startsWith('actor://'))
    if (url) handleDeepLink(url)
    if (mainWindow) { mainWindow.show(); mainWindow.focus() }
  })
}

function createWindow(): void {
  mainWindow = new BrowserWindow({
    width: 1440,
    height: 900,
    minWidth: 1024,
    minHeight: 700,
    show: false,
    frame: false,
    titleBarStyle: 'hidden',
    backgroundColor: '#0d0f1a',
    webPreferences: {
      preload: join(__dirname, '../preload/index.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  })

  mainWindow.on('ready-to-show', () => {
    mainWindow?.show()
  })

  mainWindow.webContents.setWindowOpenHandler((details) => {
    void openExternal(details.url)
    return { action: 'deny' }
  })

  // Eine fremde Seite im App-Fenster hätte über das Preload Zugriff auf window.electron
  mainWindow.webContents.on('will-navigate', (details) => {
    if (isSamePage(details.url, mainWindow?.webContents.getURL() ?? '')) return
    details.preventDefault()
    void openExternal(details.url)
  })

  if (is.dev && process.env['ELECTRON_RENDERER_URL']) {
    mainWindow.loadURL(process.env['ELECTRON_RENDERER_URL'])
  } else {
    mainWindow.loadURL('app://./index.html')
  }
}

function registerIpcHandlers(): void {
  // Startup checks
  ipcMain.handle('startup:check', () => runStartupChecks())

  // User store
  ipcMain.handle('store:get-user', () => getUser())
  ipcMain.handle('store:set-user', (_, user) => setUser(user))
  ipcMain.handle('store:clear-user', () => clearUser())

  // Settings
  ipcMain.handle('store:get-backend-url', () => getBackendUrl())
  ipcMain.handle('store:set-backend-url', (_, url: string) => setBackendUrl(url))

  // Auth token — stored in electron-store (encrypted, main-process only)
  ipcMain.handle('store:get-auth-token', () => getAuthToken())
  ipcMain.handle('store:set-auth-token', (_, token: string | null) => setAuthToken(token))

  // Invitation deep-link token
  ipcMain.handle('store:get-pending-invite-token', () => getPendingInviteToken())
  ipcMain.handle('store:clear-pending-invite-token', () => setPendingInviteToken(null))

  // Local project path — per user + team
  ipcMain.handle('store:get-project-path', (_, userId: string, teamId: string) =>
    getLocalProjectPath(userId, teamId))
  // Der Projektordner gibt Dateizugriff frei. Darum zählt nur, was der Nutzer selbst im Dialog gewählt hat.
  const chosenFolders = new Set<string>()
  ipcMain.handle('store:set-project-path', (_, userId: string, teamId: string, path: string | null) => {
    if (path !== null && !chosenFolders.has(path)) throw new Error('Ordner wurde nicht im Dialog gewählt')
    setLocalProjectPath(userId, teamId, path)
  })
  ipcMain.handle('dialog:open-folder', async () => {
    const { canceled, filePaths } = await dialog.showOpenDialog({ properties: ['openDirectory'] })
    if (canceled) return null
    chosenFolders.add(filePaths[0])
    return filePaths[0]
  })

  // Window controls
  ipcMain.on('window:minimize', () => mainWindow?.minimize())
  ipcMain.on('window:maximize', () => {
    if (mainWindow?.isMaximized()) {
      mainWindow.unmaximize()
    } else {
      mainWindow?.maximize()
    }
  })
  ipcMain.on('window:close', () => mainWindow?.close())

  // External URL — opens in default browser
  ipcMain.handle('shell:open-external', (_, url: string) => openExternal(url))

  // Notes — persisted in electron-store (not localStorage, per ADR-002)
  ipcMain.handle('store:get-notes', () => getNotes())
  ipcMain.handle('store:set-notes', (_, notes: string) => setNotes(notes))
  ipcMain.handle('store:clear-notes', () => clearNotes())

  // Local file system — for KB agent doc changes
  // Security: only paths within configured project directories are allowed, never the app data (auth token)
  const allowedPath = (filePath: string): Promise<string | null> =>
    resolveProjectPath(filePath, getAllProjectPaths(), app.getPath('userData'))

  ipcMain.handle('fs:read-file', async (_, filePath: string) => {
    const path = await allowedPath(filePath)
    if (!path) return { content: null }
    try {
      const content = await fs.readFile(path, 'utf-8')
      return { content }
    } catch {
      return { content: null }
    }
  })
  ipcMain.handle('fs:write-file', async (_, filePath: string, content: string) => {
    const path = await allowedPath(filePath)
    if (!path) return { success: false, error: 'Path not allowed' }
    try {
      await fs.mkdir(dirname(path), { recursive: true })
      await fs.writeFile(path, content, 'utf-8')
      return { success: true }
    } catch {
      return { success: false }
    }
  })

  // Agent runner — runs Claude Code CLI as child process (spawn avoids shell injection)
  ipcMain.handle('agent:run', (_, { agentRole, ticketContext }: { agentRole: string; ticketContext: string }) => {
    return new Promise((resolve, reject) => {
      const prompt = `You are acting as the ${agentRole} agent. Context:\n${ticketContext}`
      const child = spawn('claude', ['--print', prompt], { timeout: 120000 })

      let output = ''
      let errorOutput = ''

      child.stdout?.on('data', (data) => { output += data })
      child.stderr?.on('data', (data) => { errorOutput += data })

      child.on('close', (code) => {
        if (code === 0) {
          resolve({ success: true, output })
        } else {
          reject(new Error(errorOutput || `Agent process exited with code ${code}`))
        }
      })
    })
  })
}

app.whenReady().then(() => {
  electronApp.setAppUserModelId('com.actor.app')
  app.setAsDefaultProtocolClient('actor')

  // Windows: check startup args for deep link
  const startUrl = process.argv.find((a) => a.startsWith('actor://'))
  if (startUrl) handleDeepLink(startUrl)

  // macOS
  app.on('open-url', (event, url) => {
    event.preventDefault()
    handleDeepLink(url)
  })

  app.on('browser-window-created', (_, window) => {
    optimizer.watchWindowShortcuts(window)
  })

  serveRenderer()
  registerIpcHandlers()
  createWindow()

  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow()
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit()
})
