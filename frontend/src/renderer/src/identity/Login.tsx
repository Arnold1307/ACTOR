import { useState, FormEvent } from 'react'
import { Loader } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'

interface Props {
  onSuccess: (hasTeams: boolean) => void
}

type Mode = 'login' | 'register'

export default function Login({ onSuccess }: Props) {
  const { login, register } = useAppStore()
  const [mode, setMode] = useState<Mode>('login')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [username, setUsername] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    setLoading(true)
    setError(null)
    try {
      if (mode === 'login') {
        await login(email, password)
      } else {
        await register(email, password, username)
      }
      const hasTeams = useAppStore.getState().teams.length > 0
      onSuccess(hasTeams)
    } catch (err: any) {
      setError(err.response?.data?.message ?? 'Anmeldung fehlgeschlagen. Bitte prüfe deine Eingaben.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="flex flex-col h-full bg-bg-base">
      <div className="h-10 bg-bg-surface border-b border-border titlebar-drag" />

      <div className="flex-1 flex items-center justify-center p-8">
        <div className="max-w-sm w-full">
          {/* Logo */}
          <div className="text-center mb-10">
            <div className="inline-flex items-center justify-center w-16 h-16 rounded-2xl bg-accent mb-4">
              <span className="text-white font-bold text-2xl">A</span>
            </div>
            <h1 className="text-2xl font-bold text-fg">Willkommen bei ACTOR</h1>
            <p className="text-fg-muted text-sm mt-1">Agentic Collaboration Tool for Organized Runtimes</p>
          </div>

          {/* Mode toggle */}
          <div className="flex bg-bg-elevated rounded-lg p-1 mb-6">
            {(['login', 'register'] as Mode[]).map((m) => (
              <button
                key={m}
                type="button"
                onClick={() => { setMode(m); setError(null) }}
                className={`flex-1 py-1.5 text-sm font-medium rounded-md transition-colors ${
                  mode === m ? 'bg-accent text-white' : 'text-fg-muted hover:text-fg'
                }`}
              >
                {m === 'login' ? 'Anmelden' : 'Registrieren'}
              </button>
            ))}
          </div>

          <form onSubmit={handleSubmit} className="space-y-4">
            {mode === 'register' && (
              <div>
                <label className="block text-sm font-medium text-fg-soft mb-1.5">
                  Benutzername <span className="text-status-red">*</span>
                </label>
                <input
                  type="text"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder="dein_username"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2.5 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
                  required
                  autoFocus
                />
              </div>
            )}

            <div>
              <label className="block text-sm font-medium text-fg-soft mb-1.5">
                E-Mail <span className="text-status-red">*</span>
              </label>
              <input
                type="email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="deine@email.de"
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2.5 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
                required
                autoFocus={mode === 'login'}
              />
            </div>

            <div>
              <label className="block text-sm font-medium text-fg-soft mb-1.5">
                Passwort <span className="text-status-red">*</span>
              </label>
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2.5 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
                required
                minLength={8}
              />
            </div>

            {error && (
              <p className="text-sm text-status-red bg-red-100/20 border border-red-900/40 rounded-lg px-3 py-2">
                {error}
              </p>
            )}

            <button
              type="submit"
              disabled={
                !email.trim() ||
                !password.trim() ||
                (mode === 'register' && !username.trim()) ||
                loading
              }
              className="w-full bg-accent hover:bg-accent-hover disabled:opacity-50 disabled:cursor-not-allowed text-white font-medium py-2.5 rounded-lg transition-colors mt-2 flex items-center justify-center gap-2"
            >
              {loading && <Loader size={15} className="animate-spin" />}
              {loading ? 'Bitte warten...' : mode === 'login' ? 'Anmelden' : 'Konto erstellen'}
            </button>
          </form>
        </div>
      </div>
    </div>
  )
}
