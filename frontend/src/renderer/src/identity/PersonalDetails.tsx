import { DATA } from '../shared/dataPalette'
import { useState, useEffect, FormEvent } from 'react'
import {
  ChevronLeft, ChevronRight, Plus, Trash2, Loader, X, AlertCircle, Edit2, Check,
  Cpu, Eye, EyeOff, Save, LogOut, Settings as SettingsIcon, CalendarDays, Wifi
} from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import AvatarUpload from '../shared/components/AvatarUpload'
import { getApiClient } from '../shared/api/client'
import { UserAbsence } from '../shared/types'
import Connectivity from '../integration/Connectivity'

type Tab = 'einstellungen' | 'connectivity' | 'verfuegbarkeit'
type ViewMode = 'week' | 'month' | 'year'

const DAYS_DE = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So']
const MONTHS_DE = ['Januar', 'Februar', 'März', 'April', 'Mai', 'Juni', 'Juli', 'August', 'September', 'Oktober', 'November', 'Dezember']
const MONTHS_SHORT = ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez']
const ABSENCE_COLOR = 'var(--color-status-red)'

function resolveUrl(path?: string | null) {
  if (!path) return null
  if (path.startsWith('http')) return path
  return (getApiClient().defaults.baseURL ?? '').replace('/api/v1', '') + path
}

function initials(username: string) { return username.slice(0, 2).toUpperCase() }

function localDate(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d)
}

function toIso(d: Date): string { return d.toISOString().split('T')[0] }

function getWeekStart(d: Date): Date {
  const day = d.getDay()
  const diff = day === 0 ? -6 : 1 - day
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + diff)
}

function isSameDay(a: Date, b: Date): boolean {
  return a.getDate() === b.getDate() && a.getMonth() === b.getMonth() && a.getFullYear() === b.getFullYear()
}

function shiftAnchor(mode: ViewMode, anchor: Date, dir: -1 | 1): Date {
  if (mode === 'week') { const d = new Date(anchor); d.setDate(d.getDate() + dir * 7); return d }
  if (mode === 'month') return new Date(anchor.getFullYear(), anchor.getMonth() + dir, 1)
  return new Date(anchor.getFullYear() + dir, 0, 1)
}

function getNavLabel(mode: ViewMode, anchor: Date): string {
  if (mode === 'week') {
    const start = getWeekStart(anchor)
    const end = new Date(start); end.setDate(end.getDate() + 6)
    return `${start.toLocaleDateString('de-DE', { day: '2-digit', month: 'short' })} – ${end.toLocaleDateString('de-DE', { day: '2-digit', month: 'short', year: 'numeric' })}`
  }
  if (mode === 'month') return `${MONTHS_DE[anchor.getMonth()]} ${anchor.getFullYear()}`
  return String(anchor.getFullYear())
}

function absenceOverlaps(a: UserAbsence, start: Date, end: Date): boolean {
  const s = localDate(a.startDate).getTime(); const e = localDate(a.endDate).getTime()
  return s <= end.getTime() && e >= start.getTime()
}

function dayIsAbsent(day: Date, absences: UserAbsence[]): boolean {
  const t = day.getTime()
  return absences.some((a) => localDate(a.startDate).getTime() <= t && localDate(a.endDate).getTime() >= t)
}

/* ── Own absence calendar ── */

function OwnWeekView({ absences, anchor }: { absences: UserAbsence[]; anchor: Date }) {
  const weekStart = getWeekStart(anchor)
  const days = Array.from({ length: 7 }, (_, i) => { const d = new Date(weekStart); d.setDate(d.getDate() + i); return d })
  const rangeEnd = new Date(days[6]); rangeEnd.setHours(23, 59, 59, 999)
  const totalMs = rangeEnd.getTime() - weekStart.getTime()
  const today = new Date()
  const visible = absences.filter((a) => absenceOverlaps(a, weekStart, rangeEnd))
  return (
    <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-border">
        {days.map((d, i) => {
          const absent = dayIsAbsent(d, absences)
          return (
            <div key={i} className={`px-2 py-2 text-center border-r border-border last:border-r-0 ${absent ? 'bg-red-100/20' : isSameDay(d, today) ? 'bg-accent/10' : ''}`}>
              <div className="text-[10px] text-fg-muted font-medium">{DAYS_DE[i]}</div>
              <div className={`text-sm font-bold mt-0.5 ${absent ? 'text-red-700' : isSameDay(d, today) ? 'text-accent' : 'text-fg-soft'}`}>{d.getDate()}</div>
              <div className="text-[10px] text-fg-dim">{d.toLocaleDateString('de-DE', { month: 'short' })}</div>
            </div>
          )
        })}
      </div>
      <div className="relative p-3 min-h-[80px]">
        {visible.length === 0
          ? <div className="flex items-center justify-center h-14 text-xs text-fg-dim">Keine Abwesenheiten in dieser Woche</div>
          : <div className="space-y-1.5">{visible.map((a) => {
              const rs = localDate(a.startDate).getTime(); const re = localDate(a.endDate).getTime()
              const cl = Math.max(rs, weekStart.getTime()); const ce = Math.min(re, rangeEnd.getTime())
              const left = ((cl - weekStart.getTime()) / totalMs) * 100
              const width = Math.max(((ce - cl) / totalMs) * 100, 2)
              const before = rs < weekStart.getTime(); const after = re > rangeEnd.getTime()
              return (
                <div key={a.id} className="relative h-8">
                  <div title={a.reason ?? `${a.startDate} – ${a.endDate}`}
                    className={`absolute top-0 bottom-0 flex items-center px-2 text-[11px] font-semibold text-white truncate ${before ? 'rounded-r-md' : after ? 'rounded-l-md' : 'rounded-md'}`}
                    style={{ left: `${left}%`, width: `${width}%`, backgroundColor: ABSENCE_COLOR }}>
                    {before && '◀ '}{a.reason ?? 'Abwesenheit'}{after && ' ▶'}
                  </div>
                </div>
              )
            })}</div>}
      </div>
    </div>
  )
}

function OwnMonthView({ absences, anchor }: { absences: UserAbsence[]; anchor: Date }) {
  const y = anchor.getFullYear(); const m = anchor.getMonth()
  const monthStart = new Date(y, m, 1); const monthEnd = new Date(y, m + 1, 0)
  const today = new Date()
  const firstDay = getWeekStart(monthStart)
  const weeks: Date[][] = []; const cur = new Date(firstDay)
  while (cur <= monthEnd || weeks.length < 4) {
    const week: Date[] = []
    for (let i = 0; i < 7; i++) { week.push(new Date(cur)); cur.setDate(cur.getDate() + 1) }
    weeks.push(week)
    if (cur > monthEnd && weeks.length >= 4) break
  }
  return (
    <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-border">
        {DAYS_DE.map((d) => <div key={d} className="px-2 py-1.5 text-center text-[10px] font-semibold text-fg-muted uppercase tracking-wide border-r border-border last:border-r-0">{d}</div>)}
      </div>
      {weeks.map((week, wi) => {
        const wStart = week[0]; const wEnd = new Date(week[6]); wEnd.setHours(23, 59, 59, 999)
        const totalMs = wEnd.getTime() - wStart.getTime()
        const weekAbsences = absences.filter((a) => absenceOverlaps(a, wStart, wEnd))
        return (
          <div key={wi} className="border-b border-border last:border-b-0">
            <div className="grid grid-cols-7">
              {week.map((d, di) => {
                const inMonth = d.getMonth() === m; const absent = dayIsAbsent(d, absences)
                return (
                  <div key={di} className={`h-10 px-1.5 py-1 border-r border-border last:border-r-0 ${absent && inMonth ? 'bg-red-100/20' : isSameDay(d, today) ? 'bg-accent/10' : inMonth ? '' : 'bg-bg-elevated/30'}`}>
                    <span className={`text-xs font-medium ${absent && inMonth ? 'text-red-700' : isSameDay(d, today) ? 'text-accent font-bold' : inMonth ? 'text-fg-muted' : 'text-fg-dim'}`}>{d.getDate()}</span>
                  </div>
                )
              })}
            </div>
            {weekAbsences.length > 0 && (
              <div className="px-1 pb-1.5 space-y-0.5">
                {weekAbsences.map((a) => {
                  const rs = localDate(a.startDate).getTime(); const re = localDate(a.endDate).getTime()
                  const cl = Math.max(rs, wStart.getTime()); const ce = Math.min(re, wEnd.getTime())
                  const left = ((cl - wStart.getTime()) / totalMs) * 100
                  const width = Math.max(((ce - cl) / totalMs) * 100, 8)
                  const before = rs < wStart.getTime(); const after = re > wEnd.getTime()
                  return (
                    <div key={a.id} className="relative h-5">
                      <div title={a.reason ?? `${a.startDate} – ${a.endDate}`}
                        className={`absolute top-0 bottom-0 flex items-center px-1.5 text-[10px] font-semibold text-white truncate ${before ? 'rounded-r' : after ? 'rounded-l' : 'rounded'}`}
                        style={{ left: `${left}%`, width: `${width}%`, backgroundColor: ABSENCE_COLOR }}>
                        {!before && (a.reason ?? 'Abwesenheit')}
                      </div>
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

function OwnYearView({ absences, anchor }: { absences: UserAbsence[]; anchor: Date }) {
  const y = anchor.getFullYear(); const today = new Date()
  return (
    <div className="grid grid-cols-4 gap-2">
      {Array.from({ length: 12 }, (_, mi) => {
        const mStart = new Date(y, mi, 1); const mEnd = new Date(y, mi + 1, 0, 23, 59, 59, 999)
        const totalMs = mEnd.getTime() - mStart.getTime()
        const monthAbsences = absences.filter((a) => absenceOverlaps(a, mStart, mEnd))
        const isCur = mi === today.getMonth() && y === today.getFullYear()
        return (
          <div key={mi} className={`bg-bg-surface border rounded-lg p-2.5 ${isCur ? 'border-accent/40' : 'border-border'}`}>
            <div className={`text-xs font-semibold mb-2 ${isCur ? 'text-accent' : 'text-fg-muted'}`}>{MONTHS_SHORT[mi]}</div>
            <div className="relative h-3 bg-bg-elevated rounded overflow-hidden mb-1.5">
              {monthAbsences.map((a) => {
                const rs = localDate(a.startDate).getTime(); const re = localDate(a.endDate).getTime()
                const cl = Math.max(rs, mStart.getTime()); const ce = Math.min(re, mEnd.getTime())
                const left = ((cl - mStart.getTime()) / totalMs) * 100
                const width = Math.max(((ce - cl) / totalMs) * 100, 5)
                return <div key={a.id} title={a.reason ?? 'Abwesenheit'} className="absolute top-0 bottom-0" style={{ left: `${left}%`, width: `${width}%`, backgroundColor: ABSENCE_COLOR }} />
              })}
            </div>
            {monthAbsences.length > 0
              ? <div className="space-y-0.5">{monthAbsences.map((a) => (
                  <div key={a.id} className="flex items-center gap-1">
                    <span className="w-1.5 h-1.5 rounded-full flex-shrink-0" style={{ backgroundColor: ABSENCE_COLOR }} />
                    <span className="text-[10px] text-fg-muted truncate">{a.reason ?? 'Abwesenheit'}</span>
                  </div>
                ))}</div>
              : <p className="text-[10px] text-fg-dim">–</p>}
          </div>
        )
      })}
    </div>
  )
}

/* ── Create absence modal ── */

function CreateAbsenceModal({ onClose, onCreate }: {
  onClose: () => void
  onCreate: (startDate: string, endDate: string, reason: string) => Promise<void>
}) {
  const today = toIso(new Date())
  const [startDate, setStartDate] = useState(today)
  const [endDate, setEndDate] = useState(today)
  const [reason, setReason] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(e: FormEvent) {
    e.preventDefault()
    if (endDate < startDate) { setError('Enddatum darf nicht vor dem Startdatum liegen.'); return }
    setSaving(true); setError(null)
    try { await onCreate(startDate, endDate, reason.trim()); onClose() }
    catch (err: any) { setError(err?.response?.data?.message ?? 'Fehler beim Speichern.') }
    finally { setSaving(false) }
  }

  return (
    <div className="fixed inset-0 bg-black/60 flex items-center justify-center z-50">
      <div className="bg-bg-surface border border-border rounded-xl p-6 w-full max-w-md space-y-5 shadow-2xl">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-fg">Abwesenheit eintragen</h2>
          <button onClick={onClose} className="text-fg-muted hover:text-fg-soft"><X size={16} /></button>
        </div>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="text-xs text-fg-muted mb-1 block">Von</label>
              <input type="date" value={startDate} onChange={(e) => { setStartDate(e.target.value); setError(null) }} required className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent" />
            </div>
            <div>
              <label className="text-xs text-fg-muted mb-1 block">Bis</label>
              <input type="date" value={endDate} onChange={(e) => { setEndDate(e.target.value); setError(null) }} required className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent" />
            </div>
          </div>
          <div>
            <label className="text-xs text-fg-muted mb-1 block">Grund (optional)</label>
            <input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="z.B. Urlaub, Krank, Feiertag" maxLength={255} className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent" />
          </div>
          {error && <p className="text-xs text-red-700 flex items-center gap-1.5"><AlertCircle size={12} /> {error}</p>}
          <div className="flex gap-3 pt-1">
            <button type="button" onClick={onClose} className="flex-1 py-2 text-sm text-fg-muted hover:text-fg border border-border rounded-lg transition-colors">Abbrechen</button>
            <button type="submit" disabled={saving} className="flex-1 flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium py-2 rounded-lg transition-colors">
              {saving ? <Loader size={13} className="animate-spin" /> : <Plus size={13} />}
              {saving ? 'Speichern...' : 'Eintragen'}
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

/* ── Einstellungen tab ── */

function EinstellungenTab() {
  const user = useAppStore((s) => s.user)
  const uploadUserLogo = useAppStore((s) => s.uploadUserLogo)
  const updateLlmSettings = useAppStore((s) => s.updateLlmSettings)
  const updateProfile = useAppStore((s) => s.updateProfile)
  const logout = useAppStore((s) => s.logout)

  const [editingName, setEditingName] = useState(false)
  const [nameValue, setNameValue] = useState(user?.username ?? '')
  const [nameSaving, setNameSaving] = useState(false)
  const [nameError, setNameError] = useState<string | null>(null)

  const [llmApiKey, setLlmApiKey] = useState('')
  const [llmModel, setLlmModel] = useState(user?.llmModel ?? '')
  const [llmBaseUrl, setLlmBaseUrl] = useState(user?.llmBaseUrl ?? '')
  const [showKey, setShowKey] = useState(false)
  const [llmSaving, setLlmSaving] = useState(false)
  const [llmSaved, setLlmSaved] = useState(false)

  useEffect(() => { setNameValue(user?.username ?? '') }, [user?.username])

  async function handleSaveName() {
    if (!nameValue.trim() || nameValue.trim() === user?.username) { setEditingName(false); return }
    setNameSaving(true); setNameError(null)
    try {
      await updateProfile(nameValue.trim())
      setEditingName(false)
    } catch (err: any) {
      setNameError(err?.response?.data?.message ?? 'Fehler beim Speichern.')
    } finally { setNameSaving(false) }
  }

  async function handleSaveLlm() {
    setLlmSaving(true)
    try {
      await updateLlmSettings(llmApiKey, llmModel, llmBaseUrl)
      setLlmApiKey('')
      setLlmSaved(true)
      setTimeout(() => setLlmSaved(false), 2500)
    } finally { setLlmSaving(false) }
  }

  async function handleLogout() { await logout(); window.location.reload() }

  return (
    <div className="p-6 max-w-2xl space-y-4">
      {user && (
        <section className="bg-bg-surface rounded-xl border border-accent/30 p-5">
          <h2 className="text-sm font-semibold text-fg mb-4">Mein Profil</h2>
          <div className="flex items-center gap-5">
            <AvatarUpload currentUrl={resolveUrl(user.logoUrl)} fallback={initials(user.username)} onUpload={uploadUserLogo} size="lg" />
            <div className="flex-1 min-w-0">
              {editingName ? (
                <div className="flex items-center gap-2">
                  <input autoFocus value={nameValue} onChange={(e) => setNameValue(e.target.value)}
                    onKeyDown={(e) => { if (e.key === 'Enter') handleSaveName(); if (e.key === 'Escape') setEditingName(false) }}
                    className="bg-bg-elevated border border-accent rounded px-2 py-1 text-sm text-fg focus:outline-none w-48" />
                  <button onClick={handleSaveName} disabled={nameSaving} className="text-accent hover:text-accent-hover disabled:opacity-50">
                    {nameSaving ? <Loader size={14} className="animate-spin" /> : <Check size={14} />}
                  </button>
                  <button onClick={() => { setEditingName(false); setNameValue(user.username) }} className="text-fg-muted hover:text-fg-soft"><X size={14} /></button>
                </div>
              ) : (
                <div className="flex items-center gap-2 group">
                  <p className="text-base font-semibold text-fg">{user.username}</p>
                  <button onClick={() => setEditingName(true)} className="text-fg-dim hover:text-fg-muted opacity-0 group-hover:opacity-100 transition-opacity"><Edit2 size={13} /></button>
                </div>
              )}
              {nameError && <p className="text-xs text-red-700 mt-1">{nameError}</p>}
              <p className="text-sm text-fg-muted">{user.email}</p>
              <p className="text-xs text-fg-dim mt-1">Klicke auf das Bild um deinen Avatar zu ändern</p>
            </div>
          </div>
        </section>
      )}

      <section className="bg-bg-surface rounded-xl border border-border p-5">
        <h2 className="text-sm font-semibold text-fg mb-1 flex items-center gap-2">
          <Cpu size={15} className="text-fg-muted" />
          LLM-Einstellungen
          {user?.hasLlmKey && (
            <span className="text-[10px] bg-status-green/20 text-status-green px-1.5 py-0.5 rounded font-medium ml-1">API Key hinterlegt</span>
          )}
        </h2>
        <p className="text-xs text-fg-muted mb-4">Individuelle LLM-Konfiguration — wird für alle KI-Agenten dieses Accounts verwendet.</p>
        <div className="space-y-3">
          <div>
            <label className="text-xs text-fg-muted mb-1 block">API-URL</label>
            <input type="url" value={llmBaseUrl} onChange={(e) => setLlmBaseUrl(e.target.value)}
              placeholder="z.B. https://openrouter.ai/api/v1  oder  https://api.openai.com/v1"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors" />
            <p className="text-[11px] text-fg-muted mt-1">Base-URL des LLM-Anbieters (OpenAI-kompatibel). Leer lassen für System-Standard.</p>
          </div>
          <div>
            <label className="text-xs text-fg-muted mb-1 block">API Key</label>
            <div className="relative">
              <input type={showKey ? 'text' : 'password'} value={llmApiKey} onChange={(e) => setLlmApiKey(e.target.value)}
                placeholder={user?.hasLlmKey ? '••••••••  (leer lassen = unverändert)' : 'sk-...'}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent pr-10 transition-colors" />
              <button type="button" onClick={() => setShowKey((v) => !v)} className="absolute right-2.5 top-1/2 -translate-y-1/2 text-fg-muted hover:text-fg-soft">
                {showKey ? <EyeOff size={14} /> : <Eye size={14} />}
              </button>
            </div>
          </div>
          <div>
            <label className="text-xs text-fg-muted mb-1 block">Modell</label>
            <input type="text" value={llmModel} onChange={(e) => setLlmModel(e.target.value)}
              placeholder="z.B. gpt-4o, claude-sonnet-4-6, qwen/qwen3-30b-a3b"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors" />
          </div>
          <div className="flex items-center gap-3 pt-1">
            <button onClick={handleSaveLlm} disabled={llmSaving}
              className="flex items-center gap-2 px-4 py-2 bg-accent hover:bg-accent-hover text-white text-sm font-medium rounded-lg transition-colors disabled:opacity-50">
              <Save size={14} />
              {llmSaving ? 'Speichern...' : 'Speichern'}
            </button>
            {llmSaved && <span className="flex items-center gap-1 text-xs text-status-green"><Check size={12} /> Gespeichert</span>}
          </div>
        </div>
      </section>

      <section className="bg-bg-surface rounded-xl border border-red-900/40 p-5">
        <h2 className="text-sm font-semibold text-red-700 mb-3">Abmelden</h2>
        <p className="text-sm text-fg-muted mb-4">JWT-Token wird gelöscht. Beim nächsten Start erscheint wieder die Login-Seite.</p>
        <button onClick={handleLogout}
          className="flex items-center gap-2 px-4 py-2 bg-red-600/20 hover:bg-red-600/30 text-red-700 text-sm font-medium rounded-lg transition-colors border border-red-900/40">
          <LogOut size={14} />
          Abmelden
        </button>
      </section>
    </div>
  )
}

/* ── Verfügbarkeit tab (nur eigene Abwesenheiten) ── */

function VerfuegbarkeitTab() {
  const myAbsences = useAppStore((s) => s.myAbsences)
  const loadMyAbsences = useAppStore((s) => s.loadMyAbsences)
  const createAbsence = useAppStore((s) => s.createAbsence)
  const deleteAbsence = useAppStore((s) => s.deleteAbsence)

  const [viewMode, setViewMode] = useState<ViewMode>('month')
  const [viewDate, setViewDate] = useState(() => new Date())
  const [showCreate, setShowCreate] = useState(false)
  const [deletingId, setDeletingId] = useState<string | null>(null)

  useEffect(() => { loadMyAbsences() }, [])

  async function handleCreate(startDate: string, endDate: string, reason: string) {
    await createAbsence({ startDate, endDate, reason: reason || undefined })
  }

  async function handleDelete(id: string) {
    setDeletingId(id)
    try { await deleteAbsence(id) } finally { setDeletingId(null) }
  }

  return (
    <div className="p-6 space-y-6">
      <div className="flex items-center justify-between flex-wrap gap-2">
        <div>
          <h1 className="text-lg font-bold text-fg">Meine Abwesenheiten</h1>
          <p className="text-sm text-fg-muted mt-0.5">Deine Abwesenheiten im Überblick</p>
        </div>
        <div className="flex items-center gap-2">
          <div className="flex bg-bg-elevated border border-border rounded-lg overflow-hidden">
            {(['week', 'month', 'year'] as ViewMode[]).map((m) => (
              <button key={m} onClick={() => setViewMode(m)} className={`px-3 py-1.5 text-xs font-medium transition-colors ${viewMode === m ? 'bg-accent text-white' : 'text-fg-muted hover:text-fg'}`}>
                {m === 'week' ? 'Woche' : m === 'month' ? 'Monat' : 'Jahr'}
              </button>
            ))}
          </div>
          <div className="flex items-center gap-1 bg-bg-elevated border border-border rounded-lg px-2 py-1">
            <button onClick={() => setViewDate(shiftAnchor(viewMode, viewDate, -1))} className="text-fg-muted hover:text-fg p-0.5"><ChevronLeft size={14} /></button>
            <span className="text-xs text-fg-soft font-medium px-2 min-w-[140px] text-center">{getNavLabel(viewMode, viewDate)}</span>
            <button onClick={() => setViewDate(shiftAnchor(viewMode, viewDate, 1))} className="text-fg-muted hover:text-fg p-0.5"><ChevronRight size={14} /></button>
          </div>
          <button onClick={() => setShowCreate(true)} className="flex items-center gap-2 bg-red-600 hover:bg-red-500 text-white text-sm font-medium px-3 py-1.5 rounded-lg transition-colors">
            <Plus size={14} />
            Abwesenheit
          </button>
        </div>
      </div>

      {viewMode === 'week' && <OwnWeekView absences={myAbsences} anchor={viewDate} />}
      {viewMode === 'month' && <OwnMonthView absences={myAbsences} anchor={viewDate} />}
      {viewMode === 'year' && <OwnYearView absences={myAbsences} anchor={viewDate} />}

      <div>
        <h2 className="text-sm font-semibold text-fg-soft mb-3">
          Eingetragene Abwesenheiten
          {myAbsences.length > 0 && <span className="ml-2 text-xs text-fg-muted font-normal">{myAbsences.length} Einträge</span>}
        </h2>
        {myAbsences.length === 0 && <p className="text-sm text-fg-dim text-center py-8">Keine Abwesenheiten eingetragen.</p>}
        <div className="space-y-2">
          {myAbsences.map((absence) => {
            const start = localDate(absence.startDate); const end = localDate(absence.endDate)
            const days = Math.ceil((end.getTime() - start.getTime()) / (1000 * 60 * 60 * 24)) + 1
            const isPast = end < new Date(new Date().setHours(0, 0, 0, 0))
            return (
              <div key={absence.id} className={`flex items-center gap-4 bg-bg-surface border rounded-xl px-4 py-3 ${isPast ? 'border-border opacity-60' : 'border-red-800/40'}`}>
                <div className="w-2 h-2 rounded-full flex-shrink-0" style={{ backgroundColor: isPast ? DATA.slate : ABSENCE_COLOR }} />
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-medium text-fg">{absence.reason ?? 'Abwesenheit'}</p>
                  <p className="text-xs text-fg-muted">
                    {start.toLocaleDateString('de-DE')} – {end.toLocaleDateString('de-DE')}
                    <span className="ml-2 text-fg-dim">{days} {days === 1 ? 'Tag' : 'Tage'}</span>
                  </p>
                </div>
                {isPast && <span className="text-[10px] text-fg-dim font-medium px-1.5 py-0.5 rounded bg-bg-elevated">vergangen</span>}
                <button onClick={() => handleDelete(absence.id)} disabled={deletingId === absence.id} className="text-fg-dim hover:text-red-700 transition-colors disabled:opacity-40 shrink-0">
                  {deletingId === absence.id ? <Loader size={14} className="animate-spin" /> : <Trash2 size={14} />}
                </button>
              </div>
            )
          })}
        </div>
      </div>

      {showCreate && <CreateAbsenceModal onClose={() => setShowCreate(false)} onCreate={handleCreate} />}
    </div>
  )
}

/* ── Main export ── */

export default function PersonalDetails() {
  const [tab, setTab] = useState<Tab>('einstellungen')

  const tabs = [
    { id: 'einstellungen' as Tab, label: 'Einstellungen', icon: <SettingsIcon size={14} /> },
    { id: 'connectivity' as Tab, label: 'Connectivity', icon: <Wifi size={14} /> },
    { id: 'verfuegbarkeit' as Tab, label: 'Verfügbarkeit', icon: <CalendarDays size={14} /> },
  ]

  return (
    <div className="flex flex-col h-full overflow-hidden">
      <div className="flex items-center gap-1 px-6 pt-5 pb-0 border-b border-border shrink-0">
        {tabs.map((t) => (
          <button key={t.id} onClick={() => setTab(t.id)}
            className={`flex items-center gap-1.5 px-3 py-2 text-sm font-medium rounded-t-lg border-b-2 transition-colors -mb-px ${
              tab === t.id ? 'border-accent text-accent' : 'border-transparent text-fg-muted hover:text-fg-soft'
            }`}>
            {t.icon}
            {t.label}
          </button>
        ))}
      </div>
      <div className="flex-1 overflow-y-auto">
        {tab === 'einstellungen' && <EinstellungenTab />}
        {tab === 'connectivity' && <Connectivity />}
        {tab === 'verfuegbarkeit' && <VerfuegbarkeitTab />}
      </div>
    </div>
  )
}
