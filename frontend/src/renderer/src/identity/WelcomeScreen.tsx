import { useState, FormEvent } from 'react'
import { Loader, AlertCircle, KeyRound, Mail, User as UserIcon, Check, Bot, Users, ArrowRight, ChevronRight } from 'lucide-react'
import { User } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import { authApi } from './auth'
import { teamsApi } from '../team/teams'

interface Props {
  onSetupDone: (token: string, user: User) => void
}

const STEPS = ['Konto', 'LLM', 'Team'] as const
type Step = 0 | 1 | 2

const DEFAULT_MODELS = [
  'claude-opus-4-7',
  'claude-sonnet-4-6',
  'claude-haiku-4-5-20251001',
]

export default function WelcomeScreen({ onSetupDone }: Props) {
  const setupAdmin = useAppStore((s) => s.setupAdmin)
  const [step, setStep] = useState<Step>(0)
  const [authToken, setAuthToken] = useState('')
  const [adminUser, setAdminUser] = useState<User | null>(null)

  // Step 0
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')

  // Step 1
  const [apiKey, setApiKey] = useState('')
  const [model, setModel] = useState('claude-sonnet-4-6')
  const [customModel, setCustomModel] = useState('')

  // Step 2
  const [teamName, setTeamName] = useState('')

  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleStep0(e: FormEvent) {
    e.preventDefault()
    if (username.trim().length < 2) { setError('Name muss mindestens 2 Zeichen haben.'); return }
    if (password.length < 8) { setError('Passwort muss mindestens 8 Zeichen haben.'); return }
    if (password !== confirm) { setError('Passwörter stimmen nicht überein.'); return }
    setError(null)
    setLoading(true)
    try {
      const res = await setupAdmin(email, password, username.trim())
      setAuthToken(res.token)
      setAdminUser(res.user)
      setStep(1)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'Setup fehlgeschlagen.')
    } finally {
      setLoading(false)
    }
  }

  async function handleStep1(e: FormEvent) {
    e.preventDefault()
    if (!apiKey.trim()) { setError('Bitte einen API Key eingeben.'); return }
    setError(null)
    setLoading(true)
    try {
      const effectiveModel = model === '__custom' ? customModel.trim() : model
      await authApi.updateLlmSettings(apiKey.trim(), effectiveModel, '')
      setStep(2)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'LLM-Einstellungen konnten nicht gespeichert werden.')
    } finally {
      setLoading(false)
    }
  }

  async function handleStep2(e: FormEvent) {
    e.preventDefault()
    if (!teamName.trim()) { onSetupDone(authToken, adminUser!); return }
    setError(null)
    setLoading(true)
    try {
      await teamsApi.createTeam(teamName.trim())
      onSetupDone(authToken, adminUser!)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'Team konnte nicht erstellt werden.')
    } finally {
      setLoading(false)
    }
  }

  function skipStep2() {
    onSetupDone(authToken, adminUser!)
  }

  return (
    <div className="flex flex-col h-full bg-bg-base">
      <div className="h-10 bg-bg-surface border-b border-border titlebar-drag" />

      <div className="flex-1 flex items-center justify-center p-8 overflow-y-auto">
        <div className="max-w-lg w-full space-y-6">
          {/* Logo + title */}
          <div className="text-center">
            <div className="inline-flex items-center justify-center w-14 h-14 rounded-2xl bg-accent mb-4">
              <span className="text-white font-bold text-2xl">A</span>
            </div>
            <h1 className="text-2xl font-bold text-fg">Willkommen bei ACTOR</h1>
            <p className="text-fg-muted text-sm mt-1">Agentic Collaboration Tool for Organized Runtimes</p>
          </div>

          {/* Step indicator */}
          <div className="flex items-center justify-center gap-1">
            {STEPS.map((label, i) => (
              <div key={i} className="flex items-center gap-1">
                <div className={`flex items-center justify-center w-7 h-7 rounded-full text-xs font-semibold transition-colors ${
                  i < step ? 'bg-accent text-white' :
                  i === step ? 'bg-accent/20 border-2 border-accent text-accent' :
                  'bg-bg-elevated border border-border text-fg-muted'
                }`}>
                  {i < step ? <Check size={13} /> : i + 1}
                </div>
                <span className={`text-xs font-medium hidden sm:block ${
                  i === step ? 'text-fg' : i < step ? 'text-accent' : 'text-fg-dim'
                }`}>{label}</span>
                {i < STEPS.length - 1 && (
                  <ChevronRight size={14} className="text-fg-dim mx-1" />
                )}
              </div>
            ))}
          </div>

          {/* Step 0: Admin account */}
          {step === 0 && (
            <div className="bg-bg-surface border border-border rounded-xl p-6 space-y-5">
              <div className="flex items-center gap-2 mb-1">
                <KeyRound size={16} className="text-accent" />
                <p className="text-sm font-semibold text-fg">Admin-Konto erstellen</p>
              </div>
              <p className="text-xs text-fg-muted">
                Du bist der Systemadministrator. Du verwaltest Teams, Agenten und Benutzer — bist aber selbst in keinem Team sichtbar.
              </p>
              <form onSubmit={handleStep0} className="space-y-4">
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">Anzeigename</label>
                  <div className="relative">
                    <UserIcon size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
                    <input
                      type="text" value={username} onChange={(e) => setUsername(e.target.value)}
                      required autoFocus placeholder="z.B. Max Mustermann"
                      className="w-full bg-bg-elevated border border-border rounded-lg pl-9 pr-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                    />
                  </div>
                </div>
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">E-Mail-Adresse</label>
                  <div className="relative">
                    <Mail size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
                    <input
                      type="email" value={email} onChange={(e) => setEmail(e.target.value)}
                      required placeholder="admin@example.com"
                      className="w-full bg-bg-elevated border border-border rounded-lg pl-9 pr-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                    />
                  </div>
                </div>
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">Passwort (min. 8 Zeichen)</label>
                  <div className="relative">
                    <KeyRound size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
                    <input
                      type="password" value={password} onChange={(e) => setPassword(e.target.value)}
                      required placeholder="Sicheres Passwort"
                      className="w-full bg-bg-elevated border border-border rounded-lg pl-9 pr-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                    />
                  </div>
                </div>
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">Passwort bestätigen</label>
                  <div className="relative">
                    <KeyRound size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
                    <input
                      type="password" value={confirm} onChange={(e) => setConfirm(e.target.value)}
                      required placeholder="Passwort wiederholen"
                      className="w-full bg-bg-elevated border border-border rounded-lg pl-9 pr-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                    />
                  </div>
                </div>
                {error && <p className="text-xs text-red-700 flex items-center gap-1.5"><AlertCircle size={12} />{error}</p>}
                <button
                  type="submit" disabled={loading || !username.trim() || !email || !password || !confirm}
                  className="w-full flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2.5 rounded-lg transition-colors"
                >
                  {loading ? <Loader size={14} className="animate-spin" /> : <ArrowRight size={14} />}
                  {loading ? 'Erstelle Konto...' : 'Weiter'}
                </button>
              </form>
            </div>
          )}

          {/* Step 1: LLM settings */}
          {step === 1 && (
            <div className="bg-bg-surface border border-border rounded-xl p-6 space-y-5">
              <div className="flex items-center gap-2 mb-1">
                <Bot size={16} className="text-accent" />
                <p className="text-sm font-semibold text-fg">LLM-Einstellungen</p>
              </div>
              <p className="text-xs text-fg-muted">
                ACTOR nutzt Anthropic Claude für alle KI-Agenten. Gib deinen API Key ein — er wird AES-256-verschlüsselt gespeichert.
              </p>
              <form onSubmit={handleStep1} className="space-y-4">
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">Anthropic API Key</label>
                  <input
                    type="password" value={apiKey} onChange={(e) => setApiKey(e.target.value)}
                    required autoFocus placeholder="sk-ant-..."
                    className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent font-mono"
                  />
                  <p className="text-[11px] text-fg-dim mt-1">Erhältlich unter console.anthropic.com</p>
                </div>
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">Standard-Modell</label>
                  <select
                    value={model} onChange={(e) => setModel(e.target.value)}
                    className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
                  >
                    {DEFAULT_MODELS.map((m) => (
                      <option key={m} value={m}>{m}</option>
                    ))}
                    <option value="__custom">Anderes Modell...</option>
                  </select>
                </div>
                {model === '__custom' && (
                  <div>
                    <label className="text-xs text-fg-muted mb-1 block">Modell-ID</label>
                    <input
                      type="text" value={customModel} onChange={(e) => setCustomModel(e.target.value)}
                      placeholder="z.B. claude-opus-4-7"
                      className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent font-mono"
                    />
                  </div>
                )}
                {error && <p className="text-xs text-red-700 flex items-center gap-1.5"><AlertCircle size={12} />{error}</p>}
                <div className="flex gap-2">
                  <button
                    type="button" onClick={() => { setError(null); setStep(2) }}
                    className="flex-1 text-sm text-fg-muted hover:text-fg py-2.5 rounded-lg border border-border hover:border-border-strong transition-colors"
                  >
                    Überspringen
                  </button>
                  <button
                    type="submit" disabled={loading || !apiKey.trim()}
                    className="flex-1 flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2.5 rounded-lg transition-colors"
                  >
                    {loading ? <Loader size={14} className="animate-spin" /> : <ArrowRight size={14} />}
                    {loading ? 'Speichern...' : 'Weiter'}
                  </button>
                </div>
              </form>
            </div>
          )}

          {/* Step 2: First team */}
          {step === 2 && (
            <div className="bg-bg-surface border border-border rounded-xl p-6 space-y-5">
              <div className="flex items-center gap-2 mb-1">
                <Users size={16} className="text-accent" />
                <p className="text-sm font-semibold text-fg">Erstes Team erstellen</p>
              </div>
              <p className="text-xs text-fg-muted">
                Erstelle dein erstes Team. Du kannst diesen Schritt überspringen und Teams später unter Admin → Teams anlegen.
              </p>
              <form onSubmit={handleStep2} className="space-y-4">
                <div>
                  <label className="text-xs text-fg-muted mb-1 block">Teamname</label>
                  <input
                    type="text" value={teamName} onChange={(e) => setTeamName(e.target.value)}
                    autoFocus placeholder="z.B. Backend-Team"
                    className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                  />
                </div>
                {error && <p className="text-xs text-red-700 flex items-center gap-1.5"><AlertCircle size={12} />{error}</p>}
                <div className="flex gap-2">
                  <button
                    type="button" onClick={skipStep2}
                    className="flex-1 text-sm text-fg-muted hover:text-fg py-2.5 rounded-lg border border-border hover:border-border-strong transition-colors"
                  >
                    Überspringen
                  </button>
                  <button
                    type="submit" disabled={loading || !teamName.trim()}
                    className="flex-1 flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2.5 rounded-lg transition-colors"
                  >
                    {loading ? <Loader size={14} className="animate-spin" /> : <Check size={14} />}
                    {loading ? 'Erstelle Team...' : 'Team erstellen & loslegen'}
                  </button>
                </div>
              </form>
            </div>
          )}
        </div>
      </div>
    </div>
  )
}
