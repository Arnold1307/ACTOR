import { useState } from 'react'
import { Save, ShieldCheck, Loader } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import AvatarUpload from '../shared/components/AvatarUpload'
import { getApiClient } from '../shared/api/client'
import { TeamMember } from '../shared/types'
import { DocumentPermissions } from './teams'

function resolveUrl(path?: string | null) {
  if (!path) return null
  if (path.startsWith('http')) return path
  return (getApiClient().defaults.baseURL ?? '').replace('/api/v1', '') + path
}

/* ── Per-member permission row ── */
function PermissionRow({ member, onSave }: {
  member: TeamMember
  onSave: (userId: string, perms: DocumentPermissions) => Promise<void>
}) {
  const [team, setTeam]     = useState(member.canUploadTeam)
  const [saving, setSaving] = useState(false)
  const [saved, setSaved]   = useState(false)

  const dirty = team !== member.canUploadTeam

  async function handleSave() {
    setSaving(true)
    try {
      await onSave(member.id, { canUploadCompany: member.canUploadCompany, canUploadTeam: team, canUploadGroup: member.canUploadGroup })
      setSaved(true)
      setTimeout(() => setSaved(false), 2000)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="flex items-center gap-3 px-4 py-3 border-b border-border last:border-b-0">
      {/* Name */}
      <span className="w-36 truncate text-sm text-fg">{member.username}</span>
      <span className="flex-1 text-xs text-fg-muted truncate hidden sm:block">{member.email}</span>

      {/* Checkboxes */}
      <label className="flex items-center gap-1.5 text-xs text-fg-muted shrink-0 cursor-pointer"
             title="Team-Dokumente hochladen">
        <input
          type="checkbox"
          checked={team}
          onChange={(e) => setTeam(e.target.checked)}
          className="accent-accent w-3.5 h-3.5"
        />
        Team
      </label>

      {/* Save */}
      <button
        onClick={handleSave}
        disabled={!dirty || saving}
        className="flex items-center gap-1 px-2.5 py-1 text-xs font-medium rounded-lg transition-colors shrink-0
          bg-accent/20 text-accent hover:bg-accent/30 disabled:opacity-30 disabled:cursor-not-allowed"
      >
        {saving ? <Loader size={11} className="animate-spin" /> : <Save size={11} />}
        {saved ? 'Gespeichert' : 'Speichern'}
      </button>
    </div>
  )
}

/* ── Main Settings page ── */
export default function Settings() {
  const { user, currentUserTeamRole, teamMembers, uploadUserLogo, updateDocumentPermissions } = useAppStore()

  const isAdmin     = user?.role === 'ADMIN' || user?.role === 'TEAM_ADMIN'
  const isPowerRole = currentUserTeamRole === 'SCRUM_MASTER' || currentUserTeamRole === 'PRODUCT_OWNER'
  const canManagePermissions = isAdmin || isPowerRole

  // Members except self — sorted by username
  const manageableMembers: TeamMember[] = teamMembers
    .filter((m) => m.id !== user?.id)
    .sort((a, b) => a.username.localeCompare(b.username))

  return (
    <div className="p-6 max-w-2xl space-y-4">
      <h1 className="text-lg font-bold text-fg">Settings</h1>

      {/* Profile */}
      <section className="bg-bg-surface rounded-xl border border-border p-5">
        <h2 className="text-sm font-semibold text-fg mb-4">Mein Profil</h2>
        <div className="flex items-center gap-4">
          <AvatarUpload
            currentUrl={resolveUrl(user?.logoUrl)}
            fallback={user?.username.slice(0, 2).toUpperCase() ?? '??'}
            onUpload={uploadUserLogo}
            size="md"
          />
          <div>
            <p className="font-medium text-fg">{user?.username}</p>
            <p className="text-sm text-fg-muted">{user?.email}</p>
          </div>
        </div>
      </section>

      {/* Document permissions — visible to ADMIN, TEAM_ADMIN, SM, PO */}
      {canManagePermissions && teamMembers.length > 1 && (
        <section className="bg-bg-surface rounded-xl border border-border overflow-hidden">
          <div className="px-4 py-3 border-b border-border bg-bg-elevated/50 flex items-center gap-2">
            <ShieldCheck size={15} className="text-accent" />
            <h2 className="text-sm font-semibold text-fg">Dokument-Berechtigungen</h2>
          </div>
          <p className="px-4 pt-3 pb-1 text-xs text-fg-muted">
            Lege fest, welche Mitglieder Dokumente in welchen Bereichen hochladen dürfen.
          </p>

          {/* Column header */}
          <div className="flex items-center gap-3 px-4 py-2 border-b border-border">
            <span className="w-36 text-xs font-medium text-fg-muted uppercase tracking-wide">Mitglied</span>
            <span className="flex-1 text-xs font-medium text-fg-muted uppercase tracking-wide hidden sm:block">E-Mail</span>
            <span className="w-16 text-xs font-medium text-fg-muted uppercase tracking-wide text-center shrink-0">Team</span>
            <span className="w-20 shrink-0" />
          </div>

          {manageableMembers.map((m) => (
            <PermissionRow
              key={m.id}
              member={m}
              onSave={updateDocumentPermissions}
            />
          ))}
        </section>
      )}
    </div>
  )
}
