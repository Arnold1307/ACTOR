import React, { useState } from 'react'
import { GitBranch, CheckCircle2, XCircle, Loader, Trash2, Plus } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { VcsConnection, VcsProvider, McpProvider } from '../shared/types'
import { vcsApi } from './vcs'
import VcsTokenWizard from './VcsTokenWizard'

function ProviderIcon({ provider }: { provider: VcsProvider }) {
  if (provider === 'GITHUB') return <GitBranch size={16} className="text-fg-soft" />
  return <GitBranch size={16} className="text-fg-soft" />
}

function providerLabel(provider: VcsProvider) {
  return { GITHUB: 'GitHub', GITLAB: 'GitLab', BITBUCKET: 'Bitbucket' }[provider]
}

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

function ConnectionCard({ connection, teamId, onDelete }: {
  connection: VcsConnection
  teamId: string
  onDelete: (id: string) => void
}) {
  const [testing, setTesting] = useState(false)
  const [testResult, setTestResult] = useState<boolean | null>(null)

  async function handleTest() {
    setTesting(true)
    setTestResult(null)
    try {
      const res = await vcsApi.testConnection(teamId, connection.id)
      setTestResult(res.ok)
    } catch {
      setTestResult(false)
    } finally {
      setTesting(false)
    }
  }

  return (
    <div className="bg-bg-surface rounded-xl border border-border p-4">
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 rounded-lg bg-bg-elevated flex items-center justify-center">
            <ProviderIcon provider={connection.provider} />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <p className="text-sm font-semibold text-fg">{connection.name}</p>
              <span className="text-[10px] bg-bg-elevated text-fg-muted px-1.5 py-0.5 rounded">
                {providerLabel(connection.provider)}
              </span>
              {!connection.active && (
                <span className="text-[10px] bg-red-100/30 text-status-red px-1.5 py-0.5 rounded">
                  Inaktiv
                </span>
              )}
            </div>
            <p className="text-xs text-fg-muted mt-0.5">{connection.repoUrl}</p>
            <p className="text-xs text-fg-dim">Branch: {connection.defaultBranch}</p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          {testResult !== null && (
            testResult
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

function AddConnectionModal({ onClose }: { teamId: string; onClose: () => void }) {
  const { addVcsConnection } = useAppStore()
  const [provider, setProvider] = useState<VcsProvider>('GITHUB')
  const [name, setName] = useState('')
  const [repoUrl, setRepoUrl] = useState('')
  const [accessToken, setAccessToken] = useState('')
  const [defaultBranch, setDefaultBranch] = useState('main')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSave() {
    if (!name.trim() || !repoUrl.trim() || !accessToken.trim()) return
    setSaving(true)
    setError(null)
    try {
      await addVcsConnection(provider, name.trim(), repoUrl.trim(), accessToken.trim(), defaultBranch.trim() || 'main')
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
          <h3 className="text-sm font-semibold text-fg">VCS-Verbindung hinzufügen</h3>
          <button onClick={onClose} className="text-fg-muted hover:text-fg text-xl leading-none">&times;</button>
        </div>

        <div className="p-5 space-y-4">
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1.5">Provider</label>
            <select
              value={provider}
              onChange={(e) => setProvider(e.target.value as VcsProvider)}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
            >
              <option value="GITHUB">GitHub</option>
              <option value="GITLAB">GitLab</option>
              <option value="BITBUCKET">Bitbucket</option>
            </select>
          </div>

          {[
            { label: 'Name', value: name, set: setName, placeholder: 'z. B. Main Repo' },
            { label: 'Repository URL', value: repoUrl, set: setRepoUrl, placeholder: 'https://github.com/org/repo' },
            { label: 'Access Token', value: accessToken, set: setAccessToken, placeholder: 'ghp_...' },
            { label: 'Standard-Branch', value: defaultBranch, set: setDefaultBranch, placeholder: 'main' },
          ].map(({ label, value, set, placeholder }) => (
            <div key={label}>
              <label className="block text-xs font-medium text-fg-muted mb-1.5">{label}</label>
              {label === 'Access Token' && (
                <TokenHint provider={provider} />
              )}
              <input
                type={label === 'Access Token' ? 'password' : 'text'}
                value={value}
                onChange={(e) => set(e.target.value)}
                placeholder={placeholder}
                className={`w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors ${label === 'Access Token' ? 'mt-1' : ''}`}
              />
            </div>
          ))}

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
            disabled={saving || !name.trim() || !repoUrl.trim() || !accessToken.trim()}
            className="flex-1 px-4 py-2 text-sm font-medium bg-accent hover:bg-accent-hover disabled:opacity-50 text-white rounded-lg transition-colors flex items-center justify-center gap-2"
          >
            {saving && <Loader size={13} className="animate-spin" />}
            Speichern
          </button>
        </div>
      </div>
    </div>
  )
}

export default function VcsConnections() {
  const { vcsConnections, currentTeam, removeVcsConnection, loadTeamData } = useAppStore()
  const [showVcsWizard, setShowVcsWizard] = useState(false)
  const [showAdd, setShowAdd] = useState(false)

  return (
    <>
      <section>
        <div className="flex items-center justify-between mb-3">
          <h2 className="text-sm font-semibold text-fg-soft uppercase tracking-wide">
            VCS-Verbindungen
          </h2>
          <button
            onClick={() => setShowVcsWizard(true)}
            className="flex items-center gap-2 px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors"
          >
            <Plus size={16} /> Connect Repository
          </button>
        </div>

        {vcsConnections.length > 0 ? (
          <div className="space-y-3">
            {vcsConnections.map((conn) => (
              <ConnectionCard
                key={conn.id}
                connection={conn}
                teamId={currentTeam?.id ?? ''}
                onDelete={removeVcsConnection}
              />
            ))}
          </div>
        ) : (
          <div className="bg-bg-surface rounded-xl border border-border p-8 text-center">
            <GitBranch size={32} className="text-fg-dim mx-auto mb-3" />
            <p className="text-sm text-fg-muted">Keine VCS-Verbindung konfiguriert.</p>
            <p className="text-xs text-fg-muted mt-1">
              Füge GitHub oder GitLab hinzu, damit der Coder-Agent Branches pushen kann.
            </p>
            <button
              onClick={() => setShowVcsWizard(true)}
              className="mt-4 text-sm text-accent hover:text-accent-hover transition-colors"
            >
              Jetzt verbinden →
            </button>
          </div>
        )}
      </section>

      {showAdd && currentTeam && (
        <AddConnectionModal teamId={currentTeam.id} onClose={() => setShowAdd(false)} />
      )}
      {showVcsWizard && (
        <VcsTokenWizard
          onClose={() => setShowVcsWizard(false)}
          onSaved={async () => {
            setShowVcsWizard(false)
            if (currentTeam) {
              await loadTeamData(currentTeam.id)
            }
          }}
        />
      )}
    </>
  )
}
