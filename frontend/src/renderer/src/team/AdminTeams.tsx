import { useEffect, useState } from 'react'
import { Plus, Loader, Building2, AlertCircle, Check, X } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { getApiClient } from '../shared/api/client'

function resolveUrl(path?: string | null): string | null {
  if (!path) return null
  if (path.startsWith('http')) return path
  return (getApiClient().defaults.baseURL ?? '').replace('/api/v1', '') + path
}

export default function AdminTeams() {
  const allTeams = useAppStore((s) => s.allTeams)
  const loadAllTeams = useAppStore((s) => s.loadAllTeams)
  const createTeamWithPO = useAppStore((s) => s.createTeamWithPO)

  const [loading, setLoading] = useState(false)
  const [showModal, setShowModal] = useState(false)
  const [teamName, setTeamName] = useState('')
  const [poEmail, setPoEmail] = useState('')
  const [poName, setPoName] = useState('')
  const [creating, setCreating] = useState(false)
  const [success, setSuccess] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    setLoading(true)
    loadAllTeams().finally(() => setLoading(false))
  }, [])

  async function handleCreate(e: React.FormEvent) {
    e.preventDefault()
    setError(null)
    setCreating(true)
    try {
      await createTeamWithPO(teamName.trim(), poEmail.trim(), poName.trim())
      setSuccess(`Team „${teamName}" erstellt — Einladung an ${poEmail} gesendet.`)
      setTeamName('')
      setPoEmail('')
      setPoName('')
      setShowModal(false)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'Fehler beim Erstellen des Teams.')
    } finally {
      setCreating(false)
    }
  }

  return (
    <div className="p-6 max-w-3xl">
      <div className="flex items-center justify-between mb-6">
        <div>
          <h1 className="text-lg font-bold text-fg flex items-center gap-2">
            <Building2 size={18} className="text-accent" />
            Teams
          </h1>
          <p className="text-sm text-fg-muted mt-0.5">{allTeams.length} Teams im System</p>
        </div>
        <button
          onClick={() => { setShowModal(true); setSuccess(null) }}
          className="flex items-center gap-2 bg-accent hover:bg-accent-hover text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
        >
          <Plus size={15} />
          Neues Team
        </button>
      </div>

      {success && (
        <div className="flex items-center gap-2 bg-status-green/10 border border-status-green/30 text-status-green text-sm px-4 py-3 rounded-xl mb-4">
          <Check size={14} /> {success}
        </div>
      )}

      {loading ? (
        <div className="flex justify-center pt-10">
          <Loader size={18} className="animate-spin text-fg-muted" />
        </div>
      ) : (
        <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
          {allTeams.length === 0 && (
            <p className="text-center text-fg-muted text-sm py-10">Noch keine Teams vorhanden.</p>
          )}
          {allTeams.map((team) => {
            const logoUrl = resolveUrl(team.logoUrl)
            return (
              <div key={team.id} className="flex items-center gap-4 px-5 py-4 border-b border-border last:border-b-0">
                <div className="w-10 h-10 rounded-lg bg-bg-elevated flex items-center justify-center text-fg-muted font-bold text-sm overflow-hidden shrink-0">
                  {logoUrl
                    ? <img src={logoUrl} alt="logo" className="w-full h-full object-cover" />
                    : team.name.slice(0, 1).toUpperCase()}
                </div>
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-semibold text-fg">{team.name}</p>
                  <p className="text-xs text-fg-muted">{team.id}</p>
                </div>
              </div>
            )
          })}
        </div>
      )}

      {/* Create Team Modal */}
      {showModal && (
        <div className="fixed inset-0 bg-black/60 flex items-center justify-center z-50">
          <div className="bg-bg-surface border border-border rounded-xl p-6 w-full max-w-md space-y-5 shadow-2xl">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-fg">Neues Team anlegen</h2>
              <button onClick={() => setShowModal(false)} className="text-fg-muted hover:text-fg-soft">
                <X size={16} />
              </button>
            </div>

            <form onSubmit={handleCreate} className="space-y-4">
              <div>
                <label className="text-xs text-fg-muted mb-1 block">Teamname</label>
                <input
                  value={teamName}
                  onChange={(e) => setTeamName(e.target.value)}
                  required
                  placeholder="z.B. Backend Team"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>
              <div>
                <label className="text-xs text-fg-muted mb-1 block">E-Mail des Product Owners</label>
                <input
                  type="email"
                  value={poEmail}
                  onChange={(e) => setPoEmail(e.target.value)}
                  required
                  placeholder="po@example.com"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>
              <div>
                <label className="text-xs text-fg-muted mb-1 block">Name des Product Owners</label>
                <input
                  value={poName}
                  onChange={(e) => setPoName(e.target.value)}
                  required
                  placeholder="Vorname Nachname"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>

              {error && (
                <p className="text-xs text-red-700 flex items-center gap-1.5">
                  <AlertCircle size={12} /> {error}
                </p>
              )}

              <div className="flex gap-3 pt-1">
                <button
                  type="button"
                  onClick={() => setShowModal(false)}
                  className="flex-1 py-2 text-sm text-fg-muted hover:text-fg border border-border rounded-lg transition-colors"
                >
                  Abbrechen
                </button>
                <button
                  type="submit"
                  disabled={creating}
                  className="flex-1 flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2 rounded-lg transition-colors"
                >
                  {creating ? <Loader size={13} className="animate-spin" /> : null}
                  {creating ? 'Erstellen...' : 'Team erstellen & einladen'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
