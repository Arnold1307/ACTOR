import React, { useState } from 'react'
import { GitBranch, Plug, CheckCircle2, XCircle, Loader, Trash2, Plus } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { McpConnection, McpProvider, VcsProvider } from '../shared/types'
import { mcpApi, CreateMcpConnectionRequest } from './mcp'

function TokenHint({ provider }: { provider: McpProvider | VcsProvider }) {
  const hints: Partial<Record<string, string>> = {
    GITHUB: 'Erstelle einen Token unter github.com → Settings → Developer settings → Personal access tokens. Benötigte Scopes: repo, read:org',
    GITLAB: 'Erstelle einen Token unter gitlab.com → User Settings → Access Tokens. Benötigte Scopes: api, read_repository',
    JIRA: 'Erstelle einen API-Token unter id.atlassian.com → Security → Create and manage API tokens',
  }
  const hint = hints[provider]
  if (!hint) return null
  return (
    <p className="text-[11px] text-fg-muted mt-1 leading-relaxed">{hint}</p>
  )
}

function McpConnectionCard({ connection, teamId, onDelete }: {
  connection: McpConnection
  teamId: string
  onDelete: (id: string) => void
}) {
  const [testing, setTesting] = useState(false)
  const [testResult, setTestResult] = useState<{ ok: boolean; message?: string } | null>(null)

  async function handleTest() {
    setTesting(true)
    setTestResult(null)
    try {
      const res = await mcpApi.testConnection(teamId, connection.id)
      setTestResult(res)
    } catch {
      setTestResult({ ok: false, message: 'Verbindung fehlgeschlagen' })
    } finally {
      setTesting(false)
    }
  }

  const providerLabel: Record<McpProvider, string> = {
    GITHUB: 'GitHub',
    GITLAB: 'GitLab',
    JIRA: 'Jira',
    OBSIDIAN: 'Obsidian',
    CUSTOM: 'Custom',
    COMPANY_MCP: 'company-mcp',
    COMPANY_BRAIN: 'company-brain',
  }

  return (
    <div className="bg-bg-surface rounded-xl border border-border p-4">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-lg bg-bg-elevated flex items-center justify-center">
            {connection.provider === 'GITHUB' ? (
              <GitBranch size={16} className="text-fg-soft" />
            ) : (
              <Plug size={16} className="text-fg-soft" />
            )}
          </div>
          <div>
            <div className="flex items-center gap-2">
              <p className="text-sm font-semibold text-fg">{connection.name}</p>
              <span className="text-[10px] bg-bg-elevated text-fg-muted px-1.5 py-0.5 rounded">
                {providerLabel[connection.provider]}
              </span>
              {connection.lastTestedAt && (
                <span className={`text-[10px] px-1.5 py-0.5 rounded ${
                  connection.lastTestOk
                    ? 'bg-green-100/30 text-status-green'
                    : 'bg-red-100/30 text-status-red'
                }`}>
                  {connection.lastTestOk ? 'OK' : 'Fehler'}
                </span>
              )}
            </div>
            {connection.serverUrl && (
              <p className="text-xs text-fg-muted mt-0.5">{connection.serverUrl}</p>
            )}
            {testResult?.message && (
              <p className={`text-xs mt-0.5 ${testResult.ok ? 'text-status-green' : 'text-status-red'}`}>
                {testResult.message}
              </p>
            )}
          </div>
        </div>

        <div className="flex items-center gap-2">
          {testResult !== null && (
            testResult.ok
              ? <CheckCircle2 size={16} className="text-status-green" />
              : <XCircle size={16} className="text-status-red" />
          )}
          <button
            onClick={handleTest}
            disabled={testing}
            className="text-xs px-2.5 py-1.5 bg-bg-elevated hover:bg-bg-hover text-fg-soft rounded-lg transition-colors flex items-center gap-1.5"
          >
            {testing ? <Loader size={12} className="animate-spin" /> : null}
            Testen
          </button>
          <button
            onClick={() => onDelete(connection.id)}
            className="p-1.5 text-fg-dim hover:text-status-red transition-colors rounded-lg hover:bg-red-100/20"
          >
            <Trash2 size={14} />
          </button>
        </div>
      </div>
    </div>
  )
}

function AddMcpConnectionModal({ onClose }: { teamId: string; onClose: () => void }) {
  const { addMcpConnection } = useAppStore()
  const [provider, setProvider] = useState<McpProvider>('GITHUB')
  const [name, setName] = useState('')
  const [serverUrl, setServerUrl] = useState('')
  const [personalToken, setPersonalToken] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSave() {
    if (!name.trim() || !personalToken.trim()) return
    setSaving(true)
    setError(null)
    try {
      const data: CreateMcpConnectionRequest = {
        provider,
        name: name.trim(),
        personalToken: personalToken.trim(),
        ...(serverUrl.trim() ? { serverUrl: serverUrl.trim() } : {}),
      }
      await addMcpConnection(data)
      onClose()
    } catch (err: any) {
      setError(err.response?.data?.message ?? 'Verbindung konnte nicht gespeichert werden')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm">
      <div className="bg-bg-surface rounded-2xl border border-border w-full max-w-md shadow-2xl">
        <div className="flex items-center justify-between p-5 border-b border-border">
          <h3 className="text-sm font-semibold text-fg">MCP-Verbindung hinzufügen</h3>
          <button onClick={onClose} className="text-fg-muted hover:text-fg text-xl leading-none">&times;</button>
        </div>

        <div className="p-5 space-y-4">
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1.5">Provider</label>
            <select
              value={provider}
              onChange={(e) => setProvider(e.target.value as McpProvider)}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
            >
              <option value="GITHUB">GitHub</option>
              <option value="GITLAB">GitLab</option>
              <option value="JIRA">Jira</option>
              <option value="OBSIDIAN">Obsidian</option>
              <option value="CUSTOM">Custom</option>
              <option value="COMPANY_MCP">company-mcp</option>
              <option value="COMPANY_BRAIN">company-brain</option>
            </select>
          </div>

          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1.5">Name</label>
            <input
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="z. B. Mein GitHub Account"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
            />
          </div>

          {(provider === 'CUSTOM' || provider === 'JIRA' || provider === 'OBSIDIAN' || provider === 'COMPANY_MCP' || provider === 'COMPANY_BRAIN') && (
            <div>
              <label className="block text-xs font-medium text-fg-muted mb-1.5">Server URL</label>
              <input
                type="text"
                value={serverUrl}
                onChange={(e) => setServerUrl(e.target.value)}
                placeholder={
                  provider === 'JIRA' ? 'https://your-domain.atlassian.net' :
                  provider === 'OBSIDIAN' ? 'http://localhost:27123' :
                  provider === 'COMPANY_MCP' || provider === 'COMPANY_BRAIN' ? 'http://localhost:8080' :
                  'https://mcp.example.com'
                }
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
              />
            </div>
          )}

          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1.5">
              Personal Access Token
            </label>
            <input
              type="password"
              value={personalToken}
              onChange={(e) => setPersonalToken(e.target.value)}
              placeholder={provider === 'GITHUB' ? 'ghp_...' : provider === 'GITLAB' ? 'glpat-...' : 'Token'}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
            />
            <TokenHint provider={provider} />
            <p className="text-[11px] text-fg-dim mt-1">
              Der Token wird AES-256-verschlüsselt in der Datenbank gespeichert.
            </p>
          </div>

          {error && (
            <p className="text-sm text-status-red bg-red-100/20 border border-red-900/40 rounded-lg px-3 py-2">
              {error}
            </p>
          )}
        </div>

        <div className="flex gap-3 p-5 border-t border-border">
          <button onClick={onClose} className="flex-1 px-4 py-2 text-sm text-fg-muted hover:text-fg transition-colors rounded-lg bg-bg-elevated">
            Abbrechen
          </button>
          <button
            onClick={handleSave}
            disabled={saving || !name.trim() || !personalToken.trim()}
            className="flex-1 px-4 py-2 text-sm font-medium bg-accent hover:bg-accent-hover disabled:opacity-50 text-white rounded-lg transition-colors flex items-center justify-center gap-2"
          >
            {saving && <Loader size={13} className="animate-spin" />}
            Verbinden
          </button>
        </div>
      </div>
    </div>
  )
}

export default function McpConnections() {
  const { mcpConnections, currentTeam, removeMcpConnection } = useAppStore()
  const [showAddMcp, setShowAddMcp] = useState(false)

  return (
    <>
      <section>
        <div className="flex items-center justify-between mb-3">
          <div>
            <h2 className="text-sm font-semibold text-fg-soft uppercase tracking-wide">
              MCP-Verbindungen
            </h2>
            <p className="text-xs text-fg-muted mt-0.5">GitHub, GitLab, Jira — persönliche Access Tokens</p>
          </div>
          <button
            onClick={() => setShowAddMcp(true)}
            className="flex items-center gap-1.5 text-xs text-accent hover:text-accent-hover transition-colors"
          >
            <Plus size={13} />
            Verbindung hinzufügen
          </button>
        </div>

        {mcpConnections.length > 0 ? (
          <div className="space-y-3">
            {mcpConnections.map((conn) => (
              <McpConnectionCard
                key={conn.id}
                connection={conn}
                teamId={currentTeam?.id ?? ''}
                onDelete={removeMcpConnection}
              />
            ))}
          </div>
        ) : (
          <div className="bg-bg-surface rounded-xl border border-border p-8 text-center">
            <Plug size={32} className="text-fg-dim mx-auto mb-3" />
            <p className="text-sm text-fg-muted">Keine MCP-Verbindung konfiguriert.</p>
            <p className="text-xs text-fg-muted mt-1">
              Verbinde GitHub oder GitLab mit einem persönlichen Access Token.
            </p>
            <button
              onClick={() => setShowAddMcp(true)}
              className="mt-4 text-sm text-accent hover:text-accent-hover transition-colors"
            >
              Jetzt verbinden →
            </button>
          </div>
        )}
      </section>

      {showAddMcp && currentTeam && (
        <AddMcpConnectionModal teamId={currentTeam.id} onClose={() => setShowAddMcp(false)} />
      )}
    </>
  )
}
