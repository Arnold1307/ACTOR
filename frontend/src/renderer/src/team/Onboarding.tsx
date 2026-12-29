import { useState, type FormEvent } from 'react'
import { Loader, Users } from 'lucide-react'
import { isAxiosError } from 'axios'
import { useAppStore } from '../shared/store/useAppStore'

interface Props {
  onTeamCreated: () => void
}

export default function Onboarding({ onTeamCreated }: Props) {
  const user = useAppStore((s) => s.user)
  const createTeam = useAppStore((s) => s.createTeam)
  const selectTeam = useAppStore((s) => s.selectTeam)
  const [teamName, setTeamName] = useState(user ? `Team ${user.username}` : '')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    const name = teamName.trim()
    if (!name || loading) return

    setLoading(true)
    setError(null)
    try {
      const team = await createTeam(name)
      await selectTeam(team.id)
      onTeamCreated()
    } catch (err: unknown) {
      const message = isAxiosError<{ message?: string }>(err)
        ? err.response?.data?.message
        : undefined
      setError(message ?? 'Team konnte nicht erstellt werden. Bitte versuche es erneut.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="flex flex-col h-full bg-bg-base">
      <div className="h-10 bg-bg-surface border-b border-border titlebar-drag" />
      <div className="flex-1 flex items-center justify-center p-8">
        <div className="max-w-sm w-full">
          <div className="text-center mb-10">
            <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-accent/20 border border-accent/30 mb-4">
              <Users size={28} className="text-accent" />
            </div>
            <h1 className="text-xl font-bold text-fg">Erstelle dein erstes Team</h1>
            <p className="text-fg-muted text-sm mt-1">
              Willkommen, {user?.username}. Dein Team ist der gemeinsame Arbeitsbereich für Aufgaben und Zusammenarbeit.
            </p>
          </div>

          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label htmlFor="team-name" className="block text-sm font-medium text-fg-soft mb-1.5">
                Name des Teams <span className="text-status-red">*</span>
              </label>
              <input
                id="team-name"
                type="text"
                value={teamName}
                onChange={(e) => setTeamName(e.target.value)}
                placeholder="z.B. ACTOR Core Team"
                aria-describedby="team-name-help"
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2.5 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
                required
                autoFocus
              />
              <p id="team-name-help" className="text-xs text-fg-muted mt-1.5">
                Wähle einen Namen, an dem dein Team seinen gemeinsamen Arbeitsbereich erkennt.
              </p>
            </div>

            {error && (
              <p role="alert" className="text-sm text-status-red bg-red-100/20 border border-red-900/40 rounded-lg px-3 py-2">
                {error}
              </p>
            )}

            <button
              type="submit"
              disabled={!teamName.trim() || loading}
              aria-busy={loading}
              className="w-full bg-accent hover:bg-accent-hover disabled:opacity-50 disabled:cursor-not-allowed text-white font-medium py-2.5 rounded-lg transition-colors flex items-center justify-center gap-2"
            >
              {loading && <Loader size={15} className="animate-spin" />}
              {loading ? 'Erstelle Team...' : 'Team erstellen & loslegen'}
            </button>
          </form>
        </div>
      </div>
    </div>
  )
}
