import { useEffect, useState } from 'react'
import { Users, Loader, Save, AlertCircle, Check, Eye, EyeOff, ChevronRight } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { AdminUser } from '../shared/types'

export default function AdminUsers() {
  const adminUsers = useAppStore((s) => s.adminUsers)
  const loadAdminUsers = useAppStore((s) => s.loadAdminUsers)
  const setUserLlmSettings = useAppStore((s) => s.setUserLlmSettings)

  const [loading, setLoading] = useState(false)
  const [selectedUser, setSelectedUser] = useState<AdminUser | null>(null)
  const [apiKey, setApiKey] = useState('')
  const [model, setModel] = useState('')
  const [baseUrl, setBaseUrl] = useState('')
  const [showKey, setShowKey] = useState(false)
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    setLoading(true)
    loadAdminUsers().finally(() => setLoading(false))
  }, [])

  function selectUser(u: AdminUser) {
    setSelectedUser(u)
    setApiKey('')
    setModel(u.llmModel ?? '')
    setBaseUrl(u.llmBaseUrl ?? '')
    setShowKey(false)
    setSaved(false)
    setError(null)
  }

  async function handleSave() {
    if (!selectedUser) return
    setSaving(true)
    setError(null)
    try {
      await setUserLlmSettings(selectedUser.id, baseUrl, apiKey, model)
      setSaved(true)
      await loadAdminUsers()
      // refresh selected user from updated list
      const updated = useAppStore.getState().adminUsers.find((u) => u.id === selectedUser.id)
      if (updated) setSelectedUser(updated)
      setTimeout(() => setSaved(false), 2000)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'Fehler beim Speichern.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="p-6 max-w-4xl">
      <div className="mb-6">
        <h1 className="text-lg font-bold text-fg flex items-center gap-2">
          <Users size={18} className="text-accent" />
          Benutzer
        </h1>
        <p className="text-sm text-fg-muted mt-0.5">{adminUsers.length} Benutzer im System</p>
      </div>

      <div className="flex gap-4">
        {/* User list */}
        <div className="w-72 shrink-0">
          {loading ? (
            <div className="flex justify-center pt-8"><Loader size={18} className="animate-spin text-fg-muted" /></div>
          ) : (
            <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
              {adminUsers.length === 0 && (
                <p className="text-center text-fg-muted text-sm py-8">Noch keine Benutzer.</p>
              )}
              {adminUsers.map((u) => (
                <button
                  key={u.id}
                  onClick={() => selectUser(u)}
                  className={`w-full flex items-center gap-3 px-4 py-3 border-b border-border last:border-b-0 hover:bg-bg-hover transition-colors text-left ${selectedUser?.id === u.id ? 'bg-bg-hover' : ''}`}
                >
                  <div className="w-8 h-8 rounded-full bg-accent/20 flex items-center justify-center text-accent text-xs font-semibold shrink-0">
                    {u.username.slice(0, 2).toUpperCase()}
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="text-sm font-medium text-fg truncate">{u.username}</p>
                    <p className="text-xs text-fg-muted truncate">{u.email}</p>
                  </div>
                  <div className="flex flex-col items-end gap-1 shrink-0">
                    <span className={`text-[10px] px-1.5 py-0.5 rounded-full ${u.hasLlmKey ? 'bg-status-green/20 text-status-green' : 'bg-bg-hover/40 text-fg-muted'}`}>
                      {u.hasLlmKey ? 'LLM ✓' : 'kein LLM'}
                    </span>
                    <ChevronRight size={12} className="text-fg-dim" />
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>

        {/* User detail / LLM settings */}
        {selectedUser ? (
          <div className="flex-1 bg-bg-surface border border-border rounded-xl p-5 space-y-5">
            {/* User info */}
            <div className="flex items-center gap-3 pb-4 border-b border-border">
              <div className="w-10 h-10 rounded-full bg-accent/20 flex items-center justify-center text-accent font-semibold">
                {selectedUser.username.slice(0, 2).toUpperCase()}
              </div>
              <div>
                <p className="text-sm font-semibold text-fg">{selectedUser.username}</p>
                <p className="text-xs text-fg-muted">{selectedUser.email}</p>
                {selectedUser.teamNames.length > 0 && (
                  <p className="text-xs text-fg-dim mt-0.5">{selectedUser.teamNames.join(', ')}</p>
                )}
              </div>
            </div>

            {/* LLM Settings */}
            <div className="space-y-1">
              <p className="text-sm font-semibold text-fg">LLM-Einstellungen</p>
              <p className="text-xs text-fg-muted">
                API-Key wird verschlüsselt gespeichert. Der Benutzer sieht nur die letzten 4 Zeichen.
              </p>
            </div>

            <div className="space-y-3">
              <div>
                <label className="text-xs text-fg-muted mb-1 block">API-Base-URL</label>
                <input
                  value={baseUrl}
                  onChange={(e) => setBaseUrl(e.target.value)}
                  placeholder="https://openrouter.ai/api/v1"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>

              <div>
                <label className="text-xs text-fg-muted mb-1 block">
                  API-Key {selectedUser.hasLlmKey && <span className="text-status-green">(bereits gesetzt)</span>}
                </label>
                <div className="relative">
                  <input
                    type={showKey ? 'text' : 'password'}
                    value={apiKey}
                    onChange={(e) => setApiKey(e.target.value)}
                    placeholder={selectedUser.hasLlmKey ? 'Neuen Key eingeben zum Überschreiben' : 'sk-...'}
                    className="w-full bg-bg-elevated border border-border rounded-lg pl-3 pr-10 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                  />
                  <button
                    type="button"
                    onClick={() => setShowKey(!showKey)}
                    className="absolute right-3 top-1/2 -translate-y-1/2 text-fg-muted hover:text-fg-soft"
                  >
                    {showKey ? <EyeOff size={14} /> : <Eye size={14} />}
                  </button>
                </div>
              </div>

              <div>
                <label className="text-xs text-fg-muted mb-1 block">Modell</label>
                <input
                  value={model}
                  onChange={(e) => setModel(e.target.value)}
                  placeholder="anthropic/claude-sonnet-4-6"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>
            </div>

            {error && (
              <p className="text-xs text-red-700 flex items-center gap-1.5">
                <AlertCircle size={12} /> {error}
              </p>
            )}

            <div className="flex justify-end">
              <button
                onClick={handleSave}
                disabled={saving}
                className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
              >
                {saving ? <Loader size={13} className="animate-spin" /> : saved ? <Check size={13} /> : <Save size={13} />}
                {saving ? 'Speichere...' : saved ? 'Gespeichert' : 'Einstellungen speichern'}
              </button>
            </div>
          </div>
        ) : (
          <div className="flex-1 flex items-center justify-center text-fg-dim text-sm">
            Benutzer auswählen, um LLM-Einstellungen zu verwalten
          </div>
        )}
      </div>
    </div>
  )
}
