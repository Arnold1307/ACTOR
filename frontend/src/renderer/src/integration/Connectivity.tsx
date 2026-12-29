import React, { useState, useEffect } from 'react'
import { Server, Save, FolderOpen, FolderCheck } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import SystemStatusPanel from './SystemStatusPanel'
import VcsConnections from './VcsConnections'
import McpConnections from './McpConnections'

export default function Connectivity() {
  const { user, currentTeam } = useAppStore()
  const [backendUrl, setBackendUrl] = useState('http://localhost:8080')
  const [urlSaved, setUrlSaved] = useState(false)
  const [localProjectPath, setLocalProjectPath] = useState<string | null>(null)
  const [pathSaved, setPathSaved] = useState(false)

  useEffect(() => {
    window.electron.getBackendUrl().then(setBackendUrl)
  }, [])

  useEffect(() => {
    if (user && currentTeam) {
      window.electron.getLocalProjectPath(user.id, currentTeam.id).then(setLocalProjectPath)
    } else {
      setLocalProjectPath(null)
    }
  }, [user?.id, currentTeam?.id])

  async function handleSaveBackendUrl() {
    await window.electron.setBackendUrl(backendUrl)
    setUrlSaved(true)
    setTimeout(() => setUrlSaved(false), 2000)
  }

  async function handleSelectFolder() {
    if (!user || !currentTeam) return
    const selected = await window.electron.openFolderDialog()
    if (selected) {
      setLocalProjectPath(selected)
      await window.electron.setLocalProjectPath(user.id, currentTeam.id, selected)
      setPathSaved(true)
      setTimeout(() => setPathSaved(false), 2000)
    }
  }

  return (
    <div className="p-6 space-y-8 max-w-3xl">
      <div>
        <h1 className="text-lg font-bold text-fg">Connectivity</h1>
        <p className="text-sm text-fg-muted mt-0.5">Backend- und VCS-Verbindungen</p>
      </div>

      {/* System Status Dashboard */}
      <SystemStatusPanel />

      {/* Backend-Verbindung */}
      <section className="bg-bg-surface rounded-xl border border-border p-5">
        <h2 className="text-sm font-semibold text-fg mb-1 flex items-center gap-2">
          <Server size={15} className="text-fg-muted" />
          Backend-URL
        </h2>
        <p className="text-xs text-fg-muted mb-4">
          URL des Spring Boot Backends. Änderung wirkt nach Neustart.
        </p>
        <div className="flex gap-3">
          <input
            type="url"
            value={backendUrl}
            onChange={(e) => setBackendUrl(e.target.value)}
            className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent transition-colors"
            placeholder="http://localhost:8080"
          />
          <button
            onClick={handleSaveBackendUrl}
            className="flex items-center gap-2 px-4 py-2 bg-accent hover:bg-accent-hover text-white text-sm font-medium rounded-lg transition-colors"
          >
            <Save size={14} />
            {urlSaved ? 'Gespeichert!' : 'Speichern'}
          </button>
        </div>
      </section>

      {/* Lokales Projekt */}
      <section className="bg-bg-surface rounded-xl border border-border p-5">
        <h2 className="text-sm font-semibold text-fg mb-1 flex items-center gap-2">
          <FolderOpen size={15} className="text-fg-muted" />
          Lokales Projekt
        </h2>
        <p className="text-xs text-fg-muted mb-4">
          Projektordner auf diesem Rechner. Wird vom Coder-Agenten für lokale Dateioperationen verwendet.
        </p>
        <div className="flex gap-3 items-center">
          <div className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm truncate">
            {localProjectPath ? (
              <span className="text-fg">{localProjectPath}</span>
            ) : (
              <span className="text-fg-muted">Kein Ordner ausgewählt</span>
            )}
          </div>
          <button
            onClick={handleSelectFolder}
            className="flex items-center gap-2 px-4 py-2 bg-bg-elevated hover:bg-bg-hover border border-border text-fg-soft text-sm font-medium rounded-lg transition-colors whitespace-nowrap"
          >
            {pathSaved ? (
              <>
                <FolderCheck size={14} className="text-status-green" />
                <span className="text-status-green">Gespeichert!</span>
              </>
            ) : (
              <>
                <FolderOpen size={14} />
                Ordner wählen
              </>
            )}
          </button>
        </div>
      </section>

      {/* VCS Connections */}
      <VcsConnections />

      {/* MCP Connections */}
      <McpConnections />
    </div>
  )
}
