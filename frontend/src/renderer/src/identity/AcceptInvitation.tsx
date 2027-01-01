import { useEffect, useState } from 'react'
import { Loader, KeyRound, AlertCircle } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { authApi } from './auth'
import { InvitationDto, TEAM_ROLE_LABEL } from '../shared/types'

export default function AcceptInvitation({ token, onAccepted }: { token: string; onAccepted: () => void }) {
  const acceptInvitation = useAppStore((s) => s.acceptInvitation)
  const [invitation, setInvitation] = useState<InvitationDto | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    authApi.getInvitation(token)
      .then(setInvitation)
      .catch(() => setLoadError('Einladungslink ist ungültig oder abgelaufen.'))
  }, [token])

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (password.length < 8) { setError('Passwort muss mindestens 8 Zeichen haben.'); return }
    if (!invitation?.accountExists && password !== confirm) { setError('Passwörter stimmen nicht überein.'); return }
    setError(null)
    setSubmitting(true)
    try {
      await acceptInvitation(token, password)
      onAccepted()
    } catch (err: any) {
      setError(err?.response?.status === 401 ? 'Das Passwort passt nicht zu deinem bestehenden Konto.' : err?.response?.data?.message ?? 'Fehler beim Aktivieren des Kontos.')
    } finally {
      setSubmitting(false)
    }
  }

  if (loadError) {
    return (
      <div className="flex items-center justify-center h-full bg-bg-base">
        <div className="bg-bg-surface border border-red-900/40 rounded-xl p-8 w-full max-w-sm text-center space-y-3">
          <AlertCircle size={32} className="text-red-700 mx-auto" />
          <p className="text-fg font-medium">{loadError}</p>
          <p className="text-sm text-fg-muted">Bitte wende dich an denjenigen, der dich eingeladen hat.</p>
        </div>
      </div>
    )
  }

  if (!invitation) {
    return (
      <div className="flex items-center justify-center h-full bg-bg-base">
        <Loader size={20} className="animate-spin text-fg-muted" />
      </div>
    )
  }

  if (invitation.expired) {
    return (
      <div className="flex items-center justify-center h-full bg-bg-base">
        <div className="bg-bg-surface border border-border rounded-xl p-8 w-full max-w-sm text-center space-y-3">
          <AlertCircle size={32} className="text-amber-700 mx-auto" />
          <p className="text-fg font-medium">Einladung abgelaufen</p>
          <p className="text-sm text-fg-muted">Dieser Link ist nicht mehr gültig. Bitte eine neue Einladung anfordern.</p>
        </div>
      </div>
    )
  }

  return (
    <div className="flex items-center justify-center h-full bg-bg-base">
      <div className="bg-bg-surface border border-border rounded-xl p-8 w-full max-w-sm space-y-6">
        {/* Header */}
        <div className="text-center">
          <div className="w-12 h-12 rounded-xl bg-accent flex items-center justify-center text-white font-bold text-xl mx-auto mb-4">A</div>
          <h1 className="text-lg font-bold text-fg">Einladung annehmen</h1>
          <p className="text-sm text-fg-muted mt-1">
            <span className="text-fg font-medium">{invitation.inviterName}</span> hat dich als{' '}
            <span className="text-accent font-medium">{TEAM_ROLE_LABEL[invitation.teamRole]}</span> zu{' '}
            <span className="text-fg font-medium">„{invitation.teamName}"</span> eingeladen.
          </p>
          <p className="text-xs text-fg-dim mt-2">{invitation.email}</p>
          {invitation.accountExists && (
            <p className="text-xs text-fg-muted mt-2">Für diese Adresse gibt es schon ein Konto. Melde dich mit dessen Passwort an, um beizutreten.</p>
          )}
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="text-xs text-fg-muted mb-1 block">{invitation.accountExists ? 'Passwort deines Kontos' : 'Passwort wählen'}</label>
            <div className="relative">
              <KeyRound size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
              <input
                type="password"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Mindestens 8 Zeichen"
                required
                className="w-full bg-bg-elevated border border-border rounded-lg pl-9 pr-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
              />
            </div>
          </div>
          {!invitation.accountExists && <div>
            <label className="text-xs text-fg-muted mb-1 block">Passwort bestätigen</label>
            <div className="relative">
              <KeyRound size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
              <input
                type="password"
                value={confirm}
                onChange={(e) => setConfirm(e.target.value)}
                placeholder="Passwort wiederholen"
                required
                className="w-full bg-bg-elevated border border-border rounded-lg pl-9 pr-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
              />
            </div>
          </div>}

          {error && (
            <p className="text-xs text-red-700 flex items-center gap-1.5">
              <AlertCircle size={12} /> {error}
            </p>
          )}

          <button
            type="submit"
            disabled={submitting || !password || (!invitation.accountExists && !confirm)}
            className="w-full flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2.5 rounded-lg transition-colors"
          >
            {submitting ? <Loader size={14} className="animate-spin" /> : null}
            {invitation.accountExists
              ? (submitting ? 'Anmeldung läuft...' : 'Anmelden & beitreten')
              : (submitting ? 'Konto wird erstellt...' : 'Konto erstellen & beitreten')}
          </button>
        </form>
      </div>
    </div>
  )
}
