import { DATA } from '../shared/dataPalette'
import { useState, useMemo, useEffect } from 'react'
import { UserPlus, X, Loader, Check, AlertCircle, ChevronLeft, ChevronRight, Cpu, Eye, EyeOff, Save } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import AvatarUpload from '../shared/components/AvatarUpload'
import { getApiClient } from '../shared/api/client'
import { TeamRole, TEAM_ROLE_BADGE, TEAM_ROLE_LABEL, TeamAbsenceEntry } from '../shared/types'

function initials(username: string) {
  return username.slice(0, 2).toUpperCase()
}

function resolveUrl(path?: string | null) {
  if (!path) return null
  if (path.startsWith('http')) return path
  return (getApiClient().defaults.baseURL ?? '').replace('/api/v1', '') + path
}

const ALL_TEAM_ROLES: TeamRole[] = [
  'MEMBER', 'DEVELOPER', 'BUSINESS_ANALYST', 'PRODUCT_OWNER', 'SCRUM_MASTER'
]

const MEMBER_COLORS = [
  DATA.violet, DATA.blue, DATA.green, DATA.amber,
  DATA.red, DATA.pink, DATA.cyan, DATA.orange,
]

type ViewMode = 'week' | 'month' | 'year'

const DAYS_DE = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So']
const MONTHS_DE = ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez']

function localDate(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d)
}

function getWeekStart(d: Date): Date {
  const day = d.getDay()
  const diff = day === 0 ? -6 : 1 - day
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + diff)
}

function isSameDay(a: Date, b: Date): boolean {
  return a.getDate() === b.getDate() && a.getMonth() === b.getMonth() && a.getFullYear() === b.getFullYear()
}

function overlapsRange(startIso: string, endIso: string, rangeStart: Date, rangeEnd: Date): boolean {
  const s = localDate(startIso).getTime()
  const e = localDate(endIso).getTime()
  return s <= rangeEnd.getTime() && e >= rangeStart.getTime()
}

function getViewRange(mode: ViewMode, anchor: Date): [Date, Date] {
  if (mode === 'week') {
    const start = getWeekStart(anchor)
    const end = new Date(start)
    end.setDate(end.getDate() + 6)
    end.setHours(23, 59, 59, 999)
    return [start, end]
  }
  if (mode === 'month') {
    const start = new Date(anchor.getFullYear(), anchor.getMonth(), 1)
    const end = new Date(anchor.getFullYear(), anchor.getMonth() + 1, 0, 23, 59, 59, 999)
    return [start, end]
  }
  const start = new Date(anchor.getFullYear(), 0, 1)
  const end = new Date(anchor.getFullYear(), 11, 31, 23, 59, 59, 999)
  return [start, end]
}

function shiftAnchor(mode: ViewMode, anchor: Date, dir: -1 | 1): Date {
  if (mode === 'week') {
    const d = new Date(anchor)
    d.setDate(d.getDate() + dir * 7)
    return d
  }
  if (mode === 'month') {
    return new Date(anchor.getFullYear(), anchor.getMonth() + dir, 1)
  }
  return new Date(anchor.getFullYear() + dir, 0, 1)
}

function getNavLabel(mode: ViewMode, anchor: Date): string {
  if (mode === 'week') {
    const start = getWeekStart(anchor)
    const end = new Date(start)
    end.setDate(end.getDate() + 6)
    const s = start.toLocaleDateString('de-DE', { day: '2-digit', month: 'short' })
    const e = end.toLocaleDateString('de-DE', { day: '2-digit', month: 'short', year: 'numeric' })
    return `${s} – ${e}`
  }
  if (mode === 'month') {
    return anchor.toLocaleDateString('de-DE', { month: 'long', year: 'numeric' })
  }
  return String(anchor.getFullYear())
}

/* ── Absence bar helper ── */
function AbsenceBar({
  label, color, left, width, rounded, tooltip,
}: {
  label: string; color: string; left: number; width: number
  rounded: 'full' | 'left' | 'right'; tooltip?: string
}) {
  const cls = rounded === 'full' ? 'rounded-md' : rounded === 'left' ? 'rounded-l-md' : 'rounded-r-md'
  return (
    <div
      className={`absolute top-0 bottom-0 flex items-center px-2 text-[10px] font-semibold text-white truncate opacity-90 hover:opacity-100 transition-opacity cursor-default ${cls}`}
      style={{ left: `${left}%`, width: `${width}%`, backgroundColor: color }}
      title={tooltip}
    >
      {label}
    </div>
  )
}

/* ── Week View ── */
function WeekView({
  absences, colorMap, anchor,
}: { absences: TeamAbsenceEntry[]; colorMap: Map<string, string>; anchor: Date }) {
  const weekStart = getWeekStart(anchor)
  const days = Array.from({ length: 7 }, (_, i) => {
    const d = new Date(weekStart); d.setDate(d.getDate() + i); return d
  })
  const rangeEnd = new Date(days[6]); rangeEnd.setHours(23, 59, 59, 999)
  const totalMs = rangeEnd.getTime() - weekStart.getTime()
  const today = new Date()
  const visible = absences.filter((a) => overlapsRange(a.startDate, a.endDate, weekStart, rangeEnd))

  return (
    <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-border">
        {days.map((d, i) => (
          <div key={i} className={`px-2 py-2 text-center border-r border-border last:border-r-0 ${isSameDay(d, today) ? 'bg-accent/10' : ''}`}>
            <div className="text-[10px] text-fg-muted font-medium">{DAYS_DE[i]}</div>
            <div className={`text-sm font-bold mt-0.5 ${isSameDay(d, today) ? 'text-accent' : 'text-fg-soft'}`}>{d.getDate()}</div>
            <div className="text-[10px] text-fg-dim">{d.toLocaleDateString('de-DE', { month: 'short' })}</div>
          </div>
        ))}
      </div>
      <div className="relative p-3 min-h-[80px]">
        {visible.length === 0 ? (
          <div className="flex items-center justify-center h-14 text-xs text-fg-dim">Keine Abwesenheiten in dieser Woche</div>
        ) : (
          <div className="space-y-1.5">
            {visible.map((a) => {
              const rawStart = localDate(a.startDate).getTime()
              const rawEnd = localDate(a.endDate).getTime()
              const clamped = Math.max(rawStart, weekStart.getTime())
              const clampedE = Math.min(rawEnd, rangeEnd.getTime())
              const left = ((clamped - weekStart.getTime()) / totalMs) * 100
              const width = Math.max(((clampedE - clamped) / totalMs) * 100, 2)
              const color = colorMap.get(a.userId) ?? DATA.violet
              const rounded = rawStart < weekStart.getTime() ? 'right' : rawEnd > rangeEnd.getTime() ? 'left' : 'full'
              const tooltip = `${a.username}${a.reason ? ` · ${a.reason}` : ''} (${localDate(a.startDate).toLocaleDateString('de-DE')} – ${localDate(a.endDate).toLocaleDateString('de-DE')})`
              return (
                <div key={a.id} className="relative h-7">
                  <AbsenceBar label={a.username} color={color} left={left} width={width} rounded={rounded} tooltip={tooltip} />
                </div>
              )
            })}
          </div>
        )}
      </div>
    </div>
  )
}

/* ── Month View ── */
function MonthView({
  absences, colorMap, anchor,
}: { absences: TeamAbsenceEntry[]; colorMap: Map<string, string>; anchor: Date }) {
  const y = anchor.getFullYear()
  const m = anchor.getMonth()
  const monthStart = new Date(y, m, 1)
  const monthEnd = new Date(y, m + 1, 0)
  const today = new Date()

  const firstDay = getWeekStart(monthStart)
  const weeks: Date[][] = []
  const cur = new Date(firstDay)
  while (cur <= monthEnd || weeks.length < 4) {
    const week: Date[] = []
    for (let i = 0; i < 7; i++) { week.push(new Date(cur)); cur.setDate(cur.getDate() + 1) }
    weeks.push(week)
    if (cur > monthEnd && weeks.length >= 4) break
  }

  return (
    <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-border">
        {DAYS_DE.map((d) => (
          <div key={d} className="px-2 py-1.5 text-center text-[10px] font-semibold text-fg-muted uppercase tracking-wide border-r border-border last:border-r-0">{d}</div>
        ))}
      </div>
      {weeks.map((week, wi) => {
        const wStart = week[0]
        const wEnd = new Date(week[6]); wEnd.setHours(23, 59, 59, 999)
        const totalMs = wEnd.getTime() - wStart.getTime()
        const weekAbsences = absences.filter((a) => overlapsRange(a.startDate, a.endDate, wStart, wEnd))
        return (
          <div key={wi} className="border-b border-border last:border-b-0">
            <div className="grid grid-cols-7">
              {week.map((d, di) => {
                const inMonth = d.getMonth() === m
                return (
                  <div key={di} className={`h-10 px-1.5 py-1 border-r border-border last:border-r-0 ${isSameDay(d, today) ? 'bg-accent/10' : inMonth ? '' : 'bg-bg-elevated/30'}`}>
                    <span className={`text-xs font-medium ${isSameDay(d, today) ? 'text-accent font-bold' : inMonth ? 'text-fg-muted' : 'text-fg-dim'}`}>{d.getDate()}</span>
                  </div>
                )
              })}
            </div>
            {weekAbsences.length > 0 && (
              <div className="px-1 pb-1.5 space-y-0.5">
                {weekAbsences.map((a) => {
                  const rawStart = localDate(a.startDate).getTime()
                  const rawEnd = localDate(a.endDate).getTime()
                  const clamped = Math.max(rawStart, wStart.getTime())
                  const clampedE = Math.min(rawEnd, wEnd.getTime())
                  const left = ((clamped - wStart.getTime()) / totalMs) * 100
                  const width = Math.max(((clampedE - clamped) / totalMs) * 100, 8)
                  const color = colorMap.get(a.userId) ?? DATA.violet
                  const rounded = rawStart < wStart.getTime() ? 'right' : rawEnd > wEnd.getTime() ? 'left' : 'full'
                  const tooltip = `${a.username}${a.reason ? ` · ${a.reason}` : ''}`
                  return (
                    <div key={a.id} className="relative h-5">
                      <AbsenceBar label={a.username} color={color} left={left} width={width} rounded={rounded} tooltip={tooltip} />
                    </div>
                  )
                })}
              </div>
            )}
          </div>
        )
      })}
    </div>
  )
}

/* ── Year View ── */
function YearView({
  absences, colorMap, anchor,
}: { absences: TeamAbsenceEntry[]; colorMap: Map<string, string>; anchor: Date }) {
  const y = anchor.getFullYear()
  const today = new Date()
  return (
    <div className="grid grid-cols-4 gap-2">
      {Array.from({ length: 12 }, (_, mi) => {
        const mStart = new Date(y, mi, 1)
        const mEnd = new Date(y, mi + 1, 0, 23, 59, 59, 999)
        const totalMs = mEnd.getTime() - mStart.getTime()
        const monthAbsences = absences.filter((a) => overlapsRange(a.startDate, a.endDate, mStart, mEnd))
        const isCurrentMonth = mi === today.getMonth() && y === today.getFullYear()
        const uniqueUsers = [...new Set(monthAbsences.map((a) => a.userId))]
        return (
          <div key={mi} className={`bg-bg-surface border rounded-lg p-2.5 ${isCurrentMonth ? 'border-accent/40' : 'border-border'}`}>
            <div className={`text-xs font-semibold mb-2 ${isCurrentMonth ? 'text-accent' : 'text-fg-muted'}`}>{MONTHS_DE[mi]}</div>
            <div className="relative h-3 bg-bg-elevated rounded overflow-hidden mb-1.5">
              {monthAbsences.map((a) => {
                const rawStart = localDate(a.startDate).getTime()
                const rawEnd = localDate(a.endDate).getTime()
                const clamped = Math.max(rawStart, mStart.getTime())
                const clampedE = Math.min(rawEnd, mEnd.getTime())
                const left = ((clamped - mStart.getTime()) / totalMs) * 100
                const width = Math.max(((clampedE - clamped) / totalMs) * 100, 5)
                const color = colorMap.get(a.userId) ?? DATA.violet
                return (
                  <div
                    key={a.id}
                    title={`${a.username}${a.reason ? ` · ${a.reason}` : ''}`}
                    className="absolute top-0 bottom-0 hover:opacity-70 transition-opacity"
                    style={{ left: `${left}%`, width: `${width}%`, backgroundColor: color }}
                  />
                )
              })}
            </div>
            {uniqueUsers.length > 0 ? (
              <div className="space-y-0.5">
                {uniqueUsers.map((uid) => {
                  const entry = monthAbsences.find((a) => a.userId === uid)!
                  return (
                    <div key={uid} className="flex items-center gap-1">
                      <span className="w-1.5 h-1.5 rounded-full flex-shrink-0" style={{ backgroundColor: colorMap.get(uid) ?? DATA.violet }} />
                      <span className="text-[10px] text-fg-muted truncate">{entry.username}</span>
                    </div>
                  )
                })}
              </div>
            ) : (
              <p className="text-[10px] text-fg-dim">–</p>
            )}
          </div>
        )
      })}
    </div>
  )
}

export default function Personal() {
  const members = useAppStore((s) => s.teamMembers)
  const user = useAppStore((s) => s.user)
  const currentTeam = useAppStore((s) => s.currentTeam)
  const currentUserTeamRole = useAppStore((s) => s.currentUserTeamRole)
  const loadingData = useAppStore((s) => s.loadingData)
  const uploadUserLogo = useAppStore((s) => s.uploadUserLogo)
  const uploadTeamLogo = useAppStore((s) => s.uploadTeamLogo)
  const updateMemberRole = useAppStore((s) => s.updateMemberRole)
  const inviteTeamMember = useAppStore((s) => s.inviteTeamMember)
  const teamAbsences = useAppStore((s) => s.teamAbsences)
  const loadTeamAbsences = useAppStore((s) => s.loadTeamAbsences)
  const updateLlmSettings = useAppStore((s) => s.updateLlmSettings)

  const [llmApiKey, setLlmApiKey] = useState('')
  const [llmModel, setLlmModel] = useState(user?.llmModel ?? '')
  const [llmBaseUrl, setLlmBaseUrl] = useState(user?.llmBaseUrl ?? '')
  const [showKey, setShowKey] = useState(false)
  const [llmSaving, setLlmSaving] = useState(false)
  const [llmSaved, setLlmSaved] = useState(false)

  async function handleSaveLlm() {
    setLlmSaving(true)
    try {
      await updateLlmSettings(llmApiKey, llmModel, llmBaseUrl)
      setLlmApiKey('')
      setLlmSaved(true)
      setTimeout(() => setLlmSaved(false), 2500)
    } finally {
      setLlmSaving(false)
    }
  }

  const isAdmin = user?.role === 'TEAM_ADMIN' || user?.role === 'ADMIN'
  const isPO = currentUserTeamRole === 'PRODUCT_OWNER'
  const canInvite = isAdmin || isPO

  const [showInvite, setShowInvite] = useState(false)
  const [inviteEmail, setInviteEmail] = useState('')
  const [inviteName, setInviteName] = useState('')
  const [inviteRole, setInviteRole] = useState<TeamRole>('MEMBER')
  const [inviting, setInviting] = useState(false)
  const [inviteSuccess, setInviteSuccess] = useState<string | null>(null)
  const [inviteError, setInviteError] = useState<string | null>(null)

  const [viewMode, setViewMode] = useState<ViewMode>('month')
  const [viewDate, setViewDate] = useState(() => new Date())

  useEffect(() => {
    loadTeamAbsences()
  }, [currentTeam?.id])

  // Stable color per userId
  const colorMap = useMemo(() => {
    const sorted = [...members].sort((a, b) => a.username.localeCompare(b.username))
    const map = new Map<string, string>()
    sorted.forEach((m, i) => map.set(m.id, MEMBER_COLORS[i % MEMBER_COLORS.length]))
    return map
  }, [members])

  const [rangeStart, rangeEnd] = useMemo(() => getViewRange(viewMode, viewDate), [viewMode, viewDate])

  const visibleAbsences = useMemo(
    () => teamAbsences.filter((a) => overlapsRange(a.startDate, a.endDate, rangeStart, rangeEnd)),
    [teamAbsences, rangeStart, rangeEnd]
  )

  async function handleInvite(e: React.FormEvent) {
    e.preventDefault()
    setInviteError(null)
    setInviting(true)
    try {
      await inviteTeamMember(inviteEmail.trim(), inviteName.trim(), inviteRole)
      setInviteSuccess(`Einladung an ${inviteEmail} wurde gesendet.`)
      setInviteEmail('')
      setInviteName('')
      setInviteRole('MEMBER')
      setShowInvite(false)
    } catch (err: any) {
      setInviteError(err?.response?.data?.message ?? 'Fehler beim Senden der Einladung.')
    } finally {
      setInviting(false)
    }
  }

  return (
    <div className="p-6 space-y-6">
      {/* My Profile */}
      {user && (
        <div className="bg-bg-surface rounded-xl border border-accent/30 p-5 flex items-center gap-5">
          <AvatarUpload
            currentUrl={resolveUrl(user.logoUrl)}
            fallback={initials(user.username)}
            onUpload={uploadUserLogo}
            size="lg"
          />
          <div>
            <p className="text-base font-semibold text-fg">{user.username}</p>
            <p className="text-sm text-fg-muted">{user.email}</p>
            <p className="text-xs text-fg-dim mt-1">Klicke auf das Bild um deinen Avatar zu ändern</p>
          </div>
        </div>
      )}

      {/* LLM-Einstellungen */}
      <div className="bg-bg-surface rounded-xl border border-border p-5">
        <h2 className="text-sm font-semibold text-fg mb-1 flex items-center gap-2">
          <Cpu size={15} className="text-fg-muted" />
          LLM-Einstellungen
          {user?.hasLlmKey && (
            <span className="text-[10px] bg-status-green/20 text-status-green px-1.5 py-0.5 rounded font-medium ml-1">
              API Key hinterlegt
            </span>
          )}
        </h2>
        <p className="text-xs text-fg-muted mb-4">
          Individuelle LLM-Konfiguration — wird für alle KI-Agenten dieses Accounts verwendet.
        </p>
        <div className="space-y-3">
          <div>
            <label className="text-xs text-fg-muted mb-1 block">API-URL</label>
            <input
              type="url"
              value={llmBaseUrl}
              onChange={(e) => setLlmBaseUrl(e.target.value)}
              placeholder="z.B. https://openrouter.ai/api/v1  oder  https://api.openai.com/v1"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
            />
            <p className="text-[11px] text-fg-muted mt-1">
              Base-URL des LLM-Anbieters (OpenAI-kompatibel). Leer lassen für System-Standard.
            </p>
          </div>
          <div>
            <label className="text-xs text-fg-muted mb-1 block">API Key</label>
            <div className="relative">
              <input
                type={showKey ? 'text' : 'password'}
                value={llmApiKey}
                onChange={(e) => setLlmApiKey(e.target.value)}
                placeholder={user?.hasLlmKey ? '••••••••  (leer lassen = unverändert)' : 'sk-...'}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent pr-10 transition-colors"
              />
              <button
                type="button"
                onClick={() => setShowKey((v) => !v)}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 text-fg-muted hover:text-fg-soft"
              >
                {showKey ? <EyeOff size={14} /> : <Eye size={14} />}
              </button>
            </div>
          </div>
          <div>
            <label className="text-xs text-fg-muted mb-1 block">Modell</label>
            <input
              type="text"
              value={llmModel}
              onChange={(e) => setLlmModel(e.target.value)}
              placeholder="z.B. gpt-4o, claude-sonnet-4-6, qwen/qwen3-30b-a3b"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
            />
          </div>
          <div className="flex items-center gap-3 pt-1">
            <button
              onClick={handleSaveLlm}
              disabled={llmSaving}
              className="flex items-center gap-2 px-4 py-2 bg-accent hover:bg-accent-hover text-white text-sm font-medium rounded-lg transition-colors disabled:opacity-50"
            >
              <Save size={14} />
              {llmSaving ? 'Speichern...' : 'Speichern'}
            </button>
            {llmSaved && (
              <span className="flex items-center gap-1 text-xs text-status-green">
                <Check size={12} /> Gespeichert
              </span>
            )}
          </div>
        </div>
      </div>

      {/* Team */}
      {currentTeam && (
        <div className="bg-bg-surface rounded-xl border border-border p-5 flex items-center gap-5">
          {isPO ? (
            <AvatarUpload
              currentUrl={resolveUrl(currentTeam.logoUrl)}
              fallback={currentTeam.name.slice(0, 1).toUpperCase()}
              onUpload={uploadTeamLogo}
              size="lg"
            />
          ) : (
            <div className="w-24 h-24 rounded-full bg-accent flex items-center justify-center text-white font-semibold text-2xl overflow-hidden shrink-0">
              {resolveUrl(currentTeam.logoUrl)
                ? <img src={resolveUrl(currentTeam.logoUrl)!} alt="team" className="w-full h-full object-cover" />
                : currentTeam.name.slice(0, 1).toUpperCase()
              }
            </div>
          )}
          <div>
            <p className="text-base font-semibold text-fg">{currentTeam.name}</p>
            <p className="text-sm text-fg-muted">Dein Team</p>
            {isPO && (
              <p className="text-xs text-fg-dim mt-1">Klicke auf das Logo um es zu ändern (max. 5 MB)</p>
            )}
          </div>
        </div>
      )}

      {/* Absence Calendar */}
      <div>
        <div className="flex items-center justify-between mb-3 flex-wrap gap-2">
          <div>
            <h2 className="text-sm font-semibold text-fg-soft">Team-Abwesenheiten</h2>
            <p className="text-xs text-fg-muted mt-0.5">
              {teamAbsences.length === 0 ? 'Keine Abwesenheiten eingetragen' : `${teamAbsences.length} Einträge gesamt`}
            </p>
          </div>
          <div className="flex items-center gap-2">
            {/* Date navigation */}
            <div className="flex items-center bg-bg-elevated border border-border rounded-lg overflow-hidden">
              <button
                onClick={() => setViewDate(shiftAnchor(viewMode, viewDate, -1))}
                className="w-8 h-9 flex items-center justify-center text-fg-muted hover:text-fg hover:bg-bg-hover transition-colors border-r border-border"
              >
                <ChevronLeft size={14} />
              </button>
              <span className="px-3 text-sm font-medium text-fg-soft min-w-[170px] text-center">
                {getNavLabel(viewMode, viewDate)}
              </span>
              <button
                onClick={() => setViewDate(shiftAnchor(viewMode, viewDate, 1))}
                className="w-8 h-9 flex items-center justify-center text-fg-muted hover:text-fg hover:bg-bg-hover transition-colors border-l border-border"
              >
                <ChevronRight size={14} />
              </button>
            </div>
            {/* View mode toggle */}
            <div className="flex bg-bg-elevated border border-border rounded-lg overflow-hidden">
              {(['week', 'month', 'year'] as ViewMode[]).map((m) => (
                <button
                  key={m}
                  onClick={() => setViewMode(m)}
                  className={`px-3 py-2 text-xs font-semibold transition-colors ${viewMode === m ? 'bg-accent text-white' : 'text-fg-muted hover:text-fg'}`}
                >
                  {m === 'week' ? 'W' : m === 'month' ? 'M' : 'J'}
                </button>
              ))}
            </div>
          </div>
        </div>

        {/* Legend */}
        {members.length > 0 && (
          <div className="flex flex-wrap gap-3 mb-3">
            {members.map((m) => (
              <div key={m.id} className="flex items-center gap-1.5">
                <span className="w-2.5 h-2.5 rounded-full flex-shrink-0" style={{ backgroundColor: colorMap.get(m.id) ?? DATA.violet }} />
                <span className="text-[11px] text-fg-muted">{m.username}</span>
              </div>
            ))}
          </div>
        )}

        {viewMode === 'week' && <WeekView absences={visibleAbsences} colorMap={colorMap} anchor={viewDate} />}
        {viewMode === 'month' && <MonthView absences={visibleAbsences} colorMap={colorMap} anchor={viewDate} />}
        {viewMode === 'year' && <YearView absences={teamAbsences} colorMap={colorMap} anchor={viewDate} />}
      </div>

      {/* Team Members Header */}
      <div>
        <div className="flex items-center justify-between mb-4">
          <div>
            <h1 className="text-lg font-bold text-fg">Team-Mitglieder</h1>
            <p className="text-sm text-fg-muted mt-0.5">{members.length} Mitglieder im Team</p>
          </div>
          {canInvite && (
            <button
              onClick={() => { setShowInvite(true); setInviteSuccess(null); setInviteError(null) }}
              className="flex items-center gap-2 bg-accent hover:bg-accent-hover text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              <UserPlus size={14} />
              Mitglied einladen
            </button>
          )}
        </div>

        {inviteSuccess && (
          <div className="flex items-center gap-2 bg-status-green/10 border border-status-green/30 text-status-green text-sm px-4 py-3 rounded-xl mb-4">
            <Check size={14} /> {inviteSuccess}
          </div>
        )}

        {loadingData && members.length === 0 && (
          <p className="text-sm text-fg-muted text-center py-10">Lade Teammitglieder...</p>
        )}

        {!loadingData && members.length === 0 && (
          <p className="text-sm text-fg-muted text-center py-10">Keine Teammitglieder gefunden.</p>
        )}

        <div className="grid grid-cols-2 gap-4">
          {members.map((member) => {
            const isMe = member.id === user?.id
            return (
              <div
                key={member.id}
                className="bg-bg-surface rounded-xl border border-border p-4 flex items-center gap-4"
              >
                <div className="relative shrink-0">
                  <div
                    className="w-11 h-11 rounded-full flex items-center justify-center text-sm font-semibold text-white border-2"
                    style={{ backgroundColor: colorMap.get(member.id) ?? DATA.violet, borderColor: colorMap.get(member.id) ?? DATA.violet }}
                  >
                    {initials(member.username)}
                  </div>
                  {isMe && (
                    <span className="absolute -bottom-0.5 -right-0.5 w-3.5 h-3.5 rounded-full bg-status-green border-2 border-bg-surface" />
                  )}
                </div>
                <div className="flex-1 min-w-0">
                  <div className="flex items-center gap-2 flex-wrap">
                    <p className="text-sm font-semibold text-fg truncate">{member.username}</p>
                    {isMe && (
                      <span className="text-[10px] bg-accent/20 text-accent px-1.5 py-0.5 rounded font-medium shrink-0">Du</span>
                    )}
                    <span className={`text-[10px] px-1.5 py-0.5 rounded font-medium shrink-0 ${TEAM_ROLE_BADGE[member.teamRole]}`}>
                      {TEAM_ROLE_LABEL[member.teamRole]}
                    </span>
                  </div>
                  <p className="text-xs text-fg-muted truncate">{member.email}</p>
                  {(isAdmin || isPO) && !isMe ? (
                    <select
                      value={member.teamRole}
                      onChange={(e) => { e.stopPropagation(); updateMemberRole(member.id, e.target.value as TeamRole) }}
                      onClick={(e) => e.stopPropagation()}
                      className="mt-1.5 w-full text-[11px] bg-bg-elevated border border-border rounded px-1.5 py-0.5 text-fg-soft focus:outline-none focus:border-accent"
                    >
                      {ALL_TEAM_ROLES.map((r) => (
                        <option key={r} value={r}>{TEAM_ROLE_LABEL[r]}</option>
                      ))}
                    </select>
                  ) : null}
                </div>
              </div>
            )
          })}
        </div>
      </div>

      {/* Invite Modal */}
      {showInvite && (
        <div className="fixed inset-0 bg-black/60 flex items-center justify-center z-50">
          <div className="bg-bg-surface border border-border rounded-xl p-6 w-full max-w-md space-y-5 shadow-2xl">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-fg">Mitglied einladen</h2>
              <button onClick={() => setShowInvite(false)} className="text-fg-muted hover:text-fg-soft">
                <X size={16} />
              </button>
            </div>
            <form onSubmit={handleInvite} className="space-y-4">
              <div>
                <label className="text-xs text-fg-muted mb-1 block">E-Mail-Adresse</label>
                <input
                  type="email"
                  value={inviteEmail}
                  onChange={(e) => setInviteEmail(e.target.value)}
                  required
                  placeholder="user@example.com"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>
              <div>
                <label className="text-xs text-fg-muted mb-1 block">Name</label>
                <input
                  value={inviteName}
                  onChange={(e) => setInviteName(e.target.value)}
                  required
                  placeholder="Vorname Nachname"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                />
              </div>
              <div>
                <label className="text-xs text-fg-muted mb-1 block">Rolle im Team</label>
                <select
                  value={inviteRole}
                  onChange={(e) => setInviteRole(e.target.value as TeamRole)}
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent"
                >
                  {ALL_TEAM_ROLES.map((r) => (
                    <option key={r} value={r}>{TEAM_ROLE_LABEL[r]}</option>
                  ))}
                </select>
              </div>
              {inviteError && (
                <p className="text-xs text-red-700 flex items-center gap-1.5">
                  <AlertCircle size={12} /> {inviteError}
                </p>
              )}
              <div className="flex gap-3 pt-1">
                <button type="button" onClick={() => setShowInvite(false)} className="flex-1 py-2 text-sm text-fg-muted hover:text-fg border border-border rounded-lg transition-colors">
                  Abbrechen
                </button>
                <button
                  type="submit"
                  disabled={inviting}
                  className="flex-1 flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2 rounded-lg transition-colors"
                >
                  {inviting ? <Loader size={13} className="animate-spin" /> : <UserPlus size={13} />}
                  {inviting ? 'Sende...' : 'Einladung senden'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  )
}
