import { DATA } from '../shared/dataPalette'
import { useState, useMemo } from 'react'
import { Loader, X, Calendar, Zap, CheckCircle2, ArrowRight, Download } from 'lucide-react'
import { useDroppable } from '@dnd-kit/core'
import { useNavigate } from 'react-router-dom'
import { Sprint, PRIORITY_BADGE, ViewMode } from '../shared/types'
import { backlogApi } from './backlogApi'
import {
  validateSprintDates,
  toLocalIsoDate,
  MIN_SPRINT_DURATION_DAYS,
} from './sprintValidation'
import { useAppStore } from '../shared/store/useAppStore'

/* ── Helper functions ── */

const SPRINT_COLORS = [
  DATA.violet, DATA.blue, DATA.green, DATA.amber,
  DATA.red, DATA.pink, DATA.cyan, DATA.orange,
]

function localDate(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d)
}

function getWeekStart(d: Date): Date {
  const day = d.getDay()
  const diff = day === 0 ? -6 : 1 - day
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + diff)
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

function buildColorMap(sprints: Sprint[]): Map<string, string> {
  const sorted = [...sprints].sort((a, b) => a.startDate.localeCompare(b.startDate))
  const map = new Map<string, string>()
  sorted.forEach((s, i) => map.set(s.id, SPRINT_COLORS[i % SPRINT_COLORS.length]))
  return map
}

function overlaps(sprint: Sprint, start: Date, end: Date): boolean {
  const s = localDate(sprint.startDate).getTime()
  const e = localDate(sprint.endDate).getTime()
  return s <= end.getTime() && e >= start.getTime()
}

const DAYS_DE = ['Mo', 'Di', 'Mi', 'Do', 'Fr', 'Sa', 'So']

function isSameDay(a: Date, b: Date): boolean {
  return a.getDate() === b.getDate() && a.getMonth() === b.getMonth() && a.getFullYear() === b.getFullYear()
}

/* ── Week View ── */
function WeekView({ sprints, colorMap, anchor }: { sprints: Sprint[]; colorMap: Map<string, string>; anchor: Date }) {
  const navigate = useNavigate()
  const weekStart = getWeekStart(anchor)
  const days = Array.from({ length: 7 }, (_, i) => {
    const d = new Date(weekStart)
    d.setDate(d.getDate() + i)
    return d
  })
  const rangeEnd = new Date(days[6])
  rangeEnd.setHours(23, 59, 59, 999)
  const totalMs = rangeEnd.getTime() - weekStart.getTime()
  const today = new Date()
  const visible = sprints.filter((s) => overlaps(s, weekStart, rangeEnd))

  return (
    <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-border">
        {days.map((d, i) => (
          <div
            key={i}
            className={`px-2 py-2 text-center border-r border-border last:border-r-0 ${isSameDay(d, today) ? 'bg-accent/10' : ''}`}
          >
            <div className="text-[10px] text-fg-muted font-medium">{DAYS_DE[i]}</div>
            <div className={`text-sm font-bold mt-0.5 ${isSameDay(d, today) ? 'text-accent' : 'text-fg-soft'}`}>
              {d.getDate()}
            </div>
            <div className="text-[10px] text-fg-dim">
              {d.toLocaleDateString('de-DE', { month: 'short' })}
            </div>
          </div>
        ))}
      </div>

      <div className="relative p-3 min-h-[80px]">
        {visible.length === 0 ? (
          <div className="flex items-center justify-center h-14 text-xs text-fg-dim">
            Keine Sprints in dieser Woche
          </div>
        ) : (
          <div className="space-y-1.5">
            {visible.map((sprint) => {
              const rawStart = localDate(sprint.startDate).getTime()
              const rawEnd = localDate(sprint.endDate).getTime()
              const clamped = Math.max(rawStart, weekStart.getTime())
              const clampedE = Math.min(rawEnd, rangeEnd.getTime())
              const left = ((clamped - weekStart.getTime()) / totalMs) * 100
              const width = Math.max(((clampedE - clamped) / totalMs) * 100, 2)
              const color = colorMap.get(sprint.id) ?? DATA.violet
              const startsBeforeRange = rawStart < weekStart.getTime()
              const endsAfterRange = rawEnd > rangeEnd.getTime()

              return (
                <div key={sprint.id} className="relative h-8">
                  <button
                    onClick={() => navigate(`/sprints/${sprint.id}`)}
                    title={`${sprint.name} · ${localDate(sprint.startDate).toLocaleDateString('de-DE')} – ${localDate(sprint.endDate).toLocaleDateString('de-DE')}`}
                    className={`absolute top-0 bottom-0 flex items-center px-2 text-[11px] font-semibold text-white truncate hover:opacity-80 transition-opacity ${
                      startsBeforeRange ? 'rounded-r-md' : endsAfterRange ? 'rounded-l-md' : 'rounded-md'
                    }`}
                    style={{ left: `${left}%`, width: `${width}%`, backgroundColor: color }}
                  >
                    {startsBeforeRange && '◀ '}{sprint.name}{endsAfterRange && ' ▶'}
                    {sprint.status === 'ACTIVE' && (
                      <span className="ml-1.5 shrink-0 text-[9px] px-1 py-0.5 rounded bg-white/20">AKTIV</span>
                    )}
                  </button>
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
function MonthView({ sprints, colorMap, anchor }: { sprints: Sprint[]; colorMap: Map<string, string>; anchor: Date }) {
  const navigate = useNavigate()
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
    for (let i = 0; i < 7; i++) {
      week.push(new Date(cur))
      cur.setDate(cur.getDate() + 1)
    }
    weeks.push(week)
    if (cur > monthEnd && weeks.length >= 4) break
  }

  return (
    <div className="bg-bg-surface border border-border rounded-xl overflow-hidden">
      <div className="grid grid-cols-7 border-b border-border">
        {DAYS_DE.map((d) => (
          <div key={d} className="px-2 py-1.5 text-center text-[10px] font-semibold text-fg-muted uppercase tracking-wide border-r border-border last:border-r-0">
            {d}
          </div>
        ))}
      </div>

      {weeks.map((week, wi) => {
        const wStart = week[0]
        const wEnd = new Date(week[6])
        wEnd.setHours(23, 59, 59, 999)
        const totalMs = wEnd.getTime() - wStart.getTime()
        const weekSprints = sprints.filter((s) => overlaps(s, wStart, wEnd))

        return (
          <div key={wi} className="border-b border-border last:border-b-0">
            <div className="grid grid-cols-7">
              {week.map((d, di) => {
                const inMonth = d.getMonth() === m
                return (
                  <div
                    key={di}
                    className={`h-10 px-1.5 py-1 border-r border-border last:border-r-0 ${
                      isSameDay(d, today) ? 'bg-accent/10' : inMonth ? '' : 'bg-bg-elevated/30'
                    }`}
                  >
                    <span className={`text-xs font-medium ${
                      isSameDay(d, today) ? 'text-accent font-bold' : inMonth ? 'text-fg-muted' : 'text-fg-dim'
                    }`}>
                      {d.getDate()}
                    </span>
                  </div>
                )
              })}
            </div>

            {weekSprints.length > 0 && (
              <div className="px-1 pb-1.5 space-y-0.5">
                {weekSprints.map((sprint) => {
                  const rawStart = localDate(sprint.startDate).getTime()
                  const rawEnd = localDate(sprint.endDate).getTime()
                  const clamped = Math.max(rawStart, wStart.getTime())
                  const clampedE = Math.min(rawEnd, wEnd.getTime())
                  const left = ((clamped - wStart.getTime()) / totalMs) * 100
                  const width = Math.max(((clampedE - clamped) / totalMs) * 100, 8)
                  const color = colorMap.get(sprint.id) ?? DATA.violet
                  const startsBeforeWeek = rawStart < wStart.getTime()
                  const endsAfterWeek = rawEnd > wEnd.getTime()

                  return (
                    <div key={sprint.id} className="relative h-5">
                      <button
                        onClick={() => navigate(`/sprints/${sprint.id}`)}
                        title={sprint.name}
                        className={`absolute top-0 bottom-0 flex items-center px-1.5 text-[10px] font-semibold text-white truncate hover:opacity-80 transition-opacity ${
                          startsBeforeWeek ? 'rounded-r' : endsAfterWeek ? 'rounded-l' : 'rounded'
                        }`}
                        style={{ left: `${left}%`, width: `${width}%`, backgroundColor: color }}
                      >
                        {!startsBeforeWeek && sprint.name}
                      </button>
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
function YearView({ sprints, colorMap, anchor }: { sprints: Sprint[]; colorMap: Map<string, string>; anchor: Date }) {
  const navigate = useNavigate()
  const y = anchor.getFullYear()
  const MONTHS_DE = ['Jan', 'Feb', 'Mär', 'Apr', 'Mai', 'Jun', 'Jul', 'Aug', 'Sep', 'Okt', 'Nov', 'Dez']
  const today = new Date()

  return (
    <div className="grid grid-cols-4 gap-2">
      {Array.from({ length: 12 }, (_, mi) => {
        const mStart = new Date(y, mi, 1)
        const mEnd = new Date(y, mi + 1, 0, 23, 59, 59, 999)
        const totalMs = mEnd.getTime() - mStart.getTime()
        const monthSprints = sprints.filter((s) => overlaps(s, mStart, mEnd))
        const isCurrentMonth = mi === today.getMonth() && y === today.getFullYear()

        return (
          <div
            key={mi}
            className={`bg-bg-surface border rounded-lg p-2.5 ${isCurrentMonth ? 'border-accent/40' : 'border-border'}`}
          >
            <div className={`text-xs font-semibold mb-2 ${isCurrentMonth ? 'text-accent' : 'text-fg-muted'}`}>
              {MONTHS_DE[mi]}
            </div>
            <div className="relative h-3 bg-bg-elevated rounded overflow-hidden mb-1.5">
              {monthSprints.map((sprint) => {
                const rawStart = localDate(sprint.startDate).getTime()
                const rawEnd = localDate(sprint.endDate).getTime()
                const clamped = Math.max(rawStart, mStart.getTime())
                const clampedE = Math.min(rawEnd, mEnd.getTime())
                const left = ((clamped - mStart.getTime()) / totalMs) * 100
                const width = Math.max(((clampedE - clamped) / totalMs) * 100, 5)
                const color = colorMap.get(sprint.id) ?? DATA.violet
                return (
                  <button
                    key={sprint.id}
                    onClick={() => navigate(`/sprints/${sprint.id}`)}
                    title={sprint.name}
                    className="absolute top-0 bottom-0 hover:opacity-70 transition-opacity"
                    style={{ left: `${left}%`, width: `${width}%`, backgroundColor: color }}
                  />
                )
              })}
            </div>
            {monthSprints.length > 0 ? (
              <div className="space-y-0.5">
                {monthSprints.map((sprint) => (
                  <button
                    key={sprint.id}
                    onClick={() => navigate(`/sprints/${sprint.id}`)}
                    className="flex items-center gap-1 w-full text-left hover:text-fg transition-colors"
                  >
                    <span
                      className="w-1.5 h-1.5 rounded-full flex-shrink-0"
                      style={{ backgroundColor: colorMap.get(sprint.id) ?? DATA.violet }}
                    />
                    <span className="text-[10px] text-fg-muted truncate">{sprint.name}</span>
                  </button>
                ))}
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

/* ── Droppable sprint card ── */
function SprintDropZone({ sprint }: { sprint: Sprint }) {
  const isCompleted = sprint.status === 'COMPLETED'
  const { setNodeRef, isOver } = useDroppable({ id: `sprint:${sprint.id}`, disabled: isCompleted })
  const navigate = useNavigate()
  const start = localDate(sprint.startDate)
  const end = localDate(sprint.endDate)
  const durationDays = Math.ceil((end.getTime() - start.getTime()) / (1000 * 60 * 60 * 24))
  const totalSP = sprint.tasks.reduce((sum, t) => sum + (t.velocity ?? 0), 0)

  return (
    <div
      ref={setNodeRef}
      onClick={() => navigate(`/sprints/${sprint.id}`)}
      className={`rounded-xl border-2 transition-colors p-3 cursor-pointer ${
        isCompleted
          ? 'border-border opacity-60 hover:border-border'
          : isOver
          ? 'border-accent bg-accent/10'
          : sprint.status === 'ACTIVE'
          ? 'border-emerald-600/60 hover:border-emerald-500/80'
          : 'border-dashed border-border hover:border-border-strong'
      }`}
    >
      <div className="flex items-center justify-between mb-2">
        <div className="flex items-center gap-2">
          <span className={`w-2 h-2 rounded-full flex-shrink-0 ${
            sprint.status === 'ACTIVE' ? 'bg-emerald-400' :
            sprint.status === 'COMPLETED' ? 'bg-fg-dim' : 'bg-amber-400'
          }`} />
          <span className="text-sm font-semibold text-fg">{sprint.name}</span>
          {sprint.status === 'ACTIVE' && (
            <span className="text-[10px] px-1.5 py-0.5 rounded bg-emerald-100/40 text-emerald-700 font-medium">AKTIV</span>
          )}
          {sprint.status === 'PLANNED' && (
            <span className="text-[10px] px-1.5 py-0.5 rounded bg-amber-100/40 text-amber-700 font-medium">GEPLANT</span>
          )}
          {sprint.status === 'COMPLETED' && (
            <span className="text-[10px] px-1.5 py-0.5 rounded bg-bg-hover/60 text-fg-muted font-medium">ABGESCHL.</span>
          )}
        </div>
        <div className="flex items-center gap-2 text-xs text-fg-muted">
          <span>{durationDays}d</span>
          <span>{sprint.tasks.length} Tasks</span>
          {totalSP > 0 && (
            <span className="flex items-center gap-0.5">
              <Zap size={9} />
              {totalSP} SP
            </span>
          )}
          <ArrowRight size={12} className="text-fg-dim" />
        </div>
      </div>
      <div className="min-h-[28px] flex items-center">
        {sprint.tasks.length === 0 ? (
          <p className="text-xs text-fg-dim italic">
            {isOver ? 'Task hier ablegen' : isCompleted ? 'Sprint abgeschlossen' : 'Task hierher ziehen...'}
          </p>
        ) : (
          <div className="flex flex-wrap gap-1">
            {sprint.tasks.slice(0, 5).map((t) => (
              <span key={t.id} className={`text-[10px] px-1.5 py-0.5 rounded ${PRIORITY_BADGE[t.priority]}`}>
                {t.title.slice(0, 18)}
              </span>
            ))}
            {sprint.tasks.length > 5 && (
              <span className="text-[10px] text-fg-muted">+{sprint.tasks.length - 5}</span>
            )}
          </div>
        )}
      </div>
      <p className="text-[10px] text-fg-dim mt-1">
        {start.toLocaleDateString('de-DE')} – {end.toLocaleDateString('de-DE')}
      </p>
    </div>
  )
}

/* ── JIRA import modal ── */
function JiraImportModal({
  teamId,
  jiraConnections,
  onClose,
  onImported,
}: {
  teamId: string
  jiraConnections: { id: string; name: string }[]
  onClose: () => void
  onImported: () => void
}) {
  const [connectionId, setConnectionId] = useState(jiraConnections[0]?.id ?? '')
  const [jql, setJql] = useState('')
  const [maxResults, setMaxResults] = useState(50)
  const [loading, setLoading] = useState(false)
  const [result, setResult] = useState<{ imported: number; skipped: number } | null>(null)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!connectionId) return
    setError(null)
    setLoading(true)
    try {
      const res = await backlogApi.importFromJira(teamId, {
        connectionId,
        jql: jql.trim() || undefined,
        maxResults,
      })
      setResult({ imported: res.imported, skipped: res.skipped })
      onImported()
    } catch (err: any) {
      setError(err?.response?.data?.message ?? err?.message ?? 'Import fehlgeschlagen')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60">
      <div className="bg-bg-surface border border-border rounded-2xl p-6 w-[480px] space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-fg">JIRA Import</h2>
          <button onClick={onClose} className="text-fg-muted hover:text-fg-soft"><X size={16} /></button>
        </div>
        {result ? (
          <div className="space-y-3">
            <div className="flex items-center gap-2 text-emerald-700">
              <CheckCircle2 size={18} />
              <span className="text-sm font-medium">{result.imported} Issues importiert{result.skipped > 0 ? `, ${result.skipped} übersprungen` : ''}</span>
            </div>
            <button onClick={onClose} className="w-full bg-accent hover:bg-accent-hover text-white text-sm font-medium py-2 rounded-lg transition-colors">
              Schließen
            </button>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="block text-xs font-medium text-fg-muted mb-1.5">JIRA-Verbindung</label>
              <select
                value={connectionId}
                onChange={(e) => setConnectionId(e.target.value)}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
              >
                {jiraConnections.map((c) => (
                  <option key={c.id} value={c.id}>{c.name}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-fg-muted mb-1.5">
                JQL-Query <span className="text-fg-dim">(optional)</span>
              </label>
              <input
                type="text"
                value={jql}
                onChange={(e) => setJql(e.target.value)}
                placeholder='z.B. project = MYAPP AND status != Done'
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
              />
            </div>
            <div>
              <label className="block text-xs font-medium text-fg-muted mb-1.5">
                Max. Issues: <span className="text-fg font-semibold">{maxResults}</span>
              </label>
              <input
                type="range" min={5} max={100} step={5}
                value={maxResults}
                onChange={(e) => setMaxResults(Number(e.target.value))}
                className="w-full"
              />
            </div>
            {error && (
              <p className="text-sm text-red-700 bg-red-100/30 border border-red-800/40 rounded-lg px-3 py-2">{error}</p>
            )}
            <div className="flex justify-end gap-2 pt-1">
              <button type="button" onClick={onClose} className="text-sm text-fg-muted hover:text-fg px-3 py-2">Abbrechen</button>
              <button
                type="submit"
                disabled={loading || !connectionId}
                className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
              >
                {loading ? <Loader size={14} className="animate-spin" /> : <Download size={14} />}
                Importieren
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  )
}

/* ── Sprint create modal ── */
function CreateSprintModal({
  onClose,
  onCreate,
  existingSprints,
}: {
  onClose: () => void
  onCreate: (name: string, startDate: string, endDate: string) => Promise<void>
  existingSprints: Sprint[]
}) {
  const today = toLocalIsoDate(new Date())
  const [name, setName] = useState('')
  const [startDate, setStartDate] = useState(today)
  const [durationDays, setDurationDays] = useState(14)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  function getEndDate() {
    const d = new Date(`${startDate}T00:00:00`)
    d.setDate(d.getDate() + durationDays)
    return toLocalIsoDate(d)
  }

  const endDate = getEndDate()
  const dateErrors = useMemo(
    () => validateSprintDates(startDate, endDate, existingSprints),
    [startDate, endDate, existingSprints]
  )
  const datesValid = !dateErrors.startDate && !dateErrors.endDate && !dateErrors.overlap

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!name.trim() || !datesValid) return
    setError(null)
    setSaving(true)
    try {
      await onCreate(name.trim(), startDate, getEndDate())
      onClose()
    } catch (err: any) {
      const msg = err?.response?.data?.message ?? err?.message ?? 'Unbekannter Fehler'
      setError(msg)
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60">
      <div className="bg-bg-surface border border-border rounded-2xl p-6 w-[440px] space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-fg">Sprint erstellen</h2>
          <button onClick={onClose} className="text-fg-muted hover:text-fg-soft">
            <X size={16} />
          </button>
        </div>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label htmlFor="new-sprint-name" className="block text-xs font-medium text-fg-muted mb-1">
              Name
            </label>
            <input
              id="new-sprint-name"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="z.B. Sprint 1"
              required
              autoFocus
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
            />
          </div>
          <div>
            <label htmlFor="new-sprint-start-date" className="block text-xs font-medium text-fg-muted mb-1">
              Startdatum
            </label>
            <input
              id="new-sprint-start-date"
              type="date"
              value={startDate}
              onChange={(e) => setStartDate(e.target.value)}
              aria-invalid={dateErrors.startDate ? true : undefined}
              aria-describedby={dateErrors.startDate ? 'new-sprint-start-date-error' : undefined}
              className={`w-full bg-bg-elevated border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent ${
                dateErrors.startDate ? 'border-red-500' : 'border-border'
              }`}
            />
            {dateErrors.startDate && (
              <p id="new-sprint-start-date-error" role="alert" className="text-xs text-red-700 mt-1">
                {dateErrors.startDate}
              </p>
            )}
          </div>
          <div>
            <label htmlFor="new-sprint-duration" className="block text-xs font-medium text-fg-muted mb-1">
              Dauer: <span className="text-fg font-semibold">{durationDays} Tage</span>
            </label>
            <input
              id="new-sprint-duration"
              type="range"
              min={MIN_SPRINT_DURATION_DAYS}
              max={90}
              value={durationDays}
              onChange={(e) => setDurationDays(Number(e.target.value))}
              className="w-full"
            />
            <div className="flex justify-between text-[10px] text-fg-dim mt-0.5">
              <span>{MIN_SPRINT_DURATION_DAYS}</span>
              <span className="flex items-center gap-1 text-fg-muted">
                <Calendar size={10} />
                Endet: {new Date(`${endDate}T00:00:00`).toLocaleDateString('de-DE')}
              </span>
              <span>90</span>
            </div>
          </div>
          {(dateErrors.endDate || dateErrors.overlap) && (
            <p role="alert" className="text-xs text-red-700">
              {dateErrors.endDate ?? dateErrors.overlap}
            </p>
          )}
          {error && (
            <p role="alert" className="text-sm text-red-700 bg-red-100/30 border border-red-800/40 rounded-lg px-3 py-2">
              {error}
            </p>
          )}
          <div className="flex justify-end gap-2 pt-1">
            <button type="button" onClick={onClose} className="text-sm text-fg-muted hover:text-fg px-3 py-2">
              Abbrechen
            </button>
            <button
              type="submit"
              disabled={saving || !name.trim() || !datesValid}
              className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              {saving ? <Loader size={14} className="animate-spin" /> : <CheckCircle2 size={14} />}
              Sprint erstellen
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}

/* ── Main exported component ── */

interface BacklogSprintZonesProps {
  allSprints: Sprint[]
  viewMode: ViewMode
  viewDate: Date
  showCreateSprint: boolean
  showJiraImport: boolean
  onShowCreateSprintChange: (show: boolean) => void
  onShowJiraImportChange: (show: boolean) => void
  onCreateSprint: (name: string, startDate: string, endDate: string) => Promise<void>
  onJiraImported: () => void
}

export default function BacklogSprintZones({
  allSprints,
  viewMode,
  viewDate,
  showCreateSprint,
  showJiraImport,
  onShowCreateSprintChange,
  onShowJiraImportChange,
  onCreateSprint,
  onJiraImported,
}: BacklogSprintZonesProps) {
  const { mcpConnections, currentTeam } = useAppStore()

  const jiraConnections = useMemo(
    () => mcpConnections.filter((c) => c.provider === 'JIRA' && c.active),
    [mcpConnections]
  )

  const colorMap = useMemo(() => buildColorMap(allSprints), [allSprints])



  const droppableSprints = useMemo(
    () => [...allSprints]
      .filter((s) => s.status !== 'COMPLETED')
      .sort((a, b) => a.startDate.localeCompare(b.startDate)),
    [allSprints]
  )

  return (
    <>
      {/* Calendar / Timeline */}
      <div>
        <h2 className="text-xs font-semibold text-fg-muted uppercase tracking-wide mb-2">Sprint-Timeline</h2>
        {viewMode === 'week' && <WeekView sprints={allSprints} colorMap={colorMap} anchor={viewDate} />}
        {viewMode === 'month' && <MonthView sprints={allSprints} colorMap={colorMap} anchor={viewDate} />}
        {viewMode === 'year' && <YearView sprints={allSprints} colorMap={colorMap} anchor={viewDate} />}
      </div>

      {/* Sprint drop zones — all non-completed sprints */}
      {droppableSprints.length > 0 ? (
        <div className="space-y-2">
          <div className="flex items-center gap-3">
            <h2 className="text-sm font-semibold text-fg-soft">Sprints</h2>
            <span className="text-xs text-fg-dim">Task hineinziehen zum Zuordnen · klicken zum Öffnen</span>
          </div>
          <div className="grid grid-cols-2 gap-3">
            {droppableSprints.map((sprint) => (
              <SprintDropZone key={sprint.id} sprint={sprint} />
            ))}
          </div>
        </div>
      ) : (
        <div className="rounded-xl border-2 border-dashed border-border p-6 text-center">
          <p className="text-sm text-fg-muted">Keine aktiven oder geplanten Sprints vorhanden.</p>
        </div>
      )}

      {/* Modals */}
      {showCreateSprint && (
        <CreateSprintModal
          onClose={() => onShowCreateSprintChange(false)}
          onCreate={onCreateSprint}
          existingSprints={allSprints}
        />
      )}

      {showJiraImport && currentTeam && (
        <JiraImportModal
          teamId={currentTeam.id}
          jiraConnections={jiraConnections.map((c) => ({ id: c.id, name: c.name }))}
          onClose={() => onShowJiraImportChange(false)}
          onImported={onJiraImported}
        />
      )}
    </>
  )
}

/* Export helpers for Backlog container */
export { getViewRange, shiftAnchor, buildColorMap, overlaps, localDate }
