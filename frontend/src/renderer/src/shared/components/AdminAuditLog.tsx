import { useEffect, useState } from 'react'
import { Shield, Loader, ChevronLeft, ChevronRight, RefreshCw } from 'lucide-react'
import { AuditPage } from '../types'
import { useAppStore } from '../store/useAppStore'

const PAGE_SIZE = 50

const ACTION_COLORS: Record<string, string> = {
  TASK_CREATED: 'text-emerald-700',
  TASK_DELETED: 'text-red-700',
  TASK_MOVED: 'text-blue-700',
  SPRINT_CREATED: 'text-purple-700',
  SPRINT_COMPLETED: 'text-amber-700',
  AGENT_RUN: 'text-accent',
  CODE_REVIEW: 'text-violet-700',
  MEMORY_SAVED: 'text-amber-700',
}

export default function AdminAuditLog() {
  const loadAuditLog = useAppStore((s) => s.loadAuditLog)
  const [page, setPage] = useState<AuditPage | null>(null)
  const [loading, setLoading] = useState(false)
  const [currentPage, setCurrentPage] = useState(0)
  const [filterAction, setFilterAction] = useState('')
  const [filterFrom, setFilterFrom] = useState('')
  const [filterTo, setFilterTo] = useState('')

  async function load(p = 0) {
    setLoading(true)
    try {
      const params: Record<string, string | number> = { page: p, size: PAGE_SIZE }
      if (filterAction) params.action = filterAction
      if (filterFrom) params.from = new Date(filterFrom).toISOString()
      if (filterTo) params.to = new Date(filterTo + 'T23:59:59').toISOString()
      const auditPage = await loadAuditLog(params)
      setPage(auditPage)
      setCurrentPage(p)
    } catch {
      setPage(null)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { load(0) }, [])

  function formatDate(iso: string) {
    return new Date(iso).toLocaleString('de-DE', {
      day: '2-digit', month: '2-digit', year: '2-digit',
      hour: '2-digit', minute: '2-digit', second: '2-digit',
    })
  }

  const events = page?.content ?? []
  const totalPages = page?.totalPages ?? 0

  return (
    <div className="p-6 max-w-5xl">
      <div className="mb-6">
        <h1 className="text-lg font-bold text-fg flex items-center gap-2">
          <Shield size={18} className="text-accent" />
          Audit Log
        </h1>
        <p className="text-sm text-fg-muted mt-0.5">
          {page ? `${page.totalElements} Ereignisse` : 'Alle System-Ereignisse'}
        </p>
      </div>

      {/* Filter bar */}
      <div className="flex flex-wrap gap-3 mb-4 items-end">
        <div>
          <label className="text-xs text-fg-muted block mb-1">Aktion</label>
          <input
            value={filterAction}
            onChange={(e) => setFilterAction(e.target.value)}
            placeholder="z.B. TASK_MOVED"
            className="bg-bg-elevated border border-border rounded px-2.5 py-1.5 text-xs text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent w-36"
          />
        </div>
        <div>
          <label className="text-xs text-fg-muted block mb-1">Von</label>
          <input
            type="date"
            value={filterFrom}
            onChange={(e) => setFilterFrom(e.target.value)}
            className="bg-bg-elevated border border-border rounded px-2.5 py-1.5 text-xs text-fg-soft focus:outline-none focus:border-accent"
          />
        </div>
        <div>
          <label className="text-xs text-fg-muted block mb-1">Bis</label>
          <input
            type="date"
            value={filterTo}
            onChange={(e) => setFilterTo(e.target.value)}
            className="bg-bg-elevated border border-border rounded px-2.5 py-1.5 text-xs text-fg-soft focus:outline-none focus:border-accent"
          />
        </div>
        <button
          onClick={() => load(0)}
          disabled={loading}
          className="flex items-center gap-1.5 text-xs px-3 py-1.5 bg-accent hover:bg-accent-hover text-white rounded transition-colors disabled:opacity-50"
        >
          <RefreshCw size={12} className={loading ? 'animate-spin' : ''} />
          Filtern
        </button>
        {(filterAction || filterFrom || filterTo) && (
          <button
            onClick={() => { setFilterAction(''); setFilterFrom(''); setFilterTo(''); load(0) }}
            className="text-xs text-fg-muted hover:text-fg-soft px-2 py-1.5 border border-border rounded transition-colors"
          >
            Zurücksetzen
          </button>
        )}
      </div>

      <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
        {/* Table header */}
        <div className="grid grid-cols-[140px_1fr_100px_140px_120px] gap-2 px-4 py-2 border-b border-border bg-bg-elevated/50">
          <span className="text-[11px] font-medium text-fg-muted uppercase tracking-wide">Zeitpunkt</span>
          <span className="text-[11px] font-medium text-fg-muted uppercase tracking-wide">Aktion</span>
          <span className="text-[11px] font-medium text-fg-muted uppercase tracking-wide">Entität</span>
          <span className="text-[11px] font-medium text-fg-muted uppercase tracking-wide">Entitäts-ID</span>
          <span className="text-[11px] font-medium text-fg-muted uppercase tracking-wide">Benutzer</span>
        </div>

        {loading && (
          <div className="flex justify-center py-8">
            <Loader size={18} className="animate-spin text-fg-muted" />
          </div>
        )}

        {!loading && events.length === 0 && (
          <div className="py-8 text-center text-sm text-fg-muted">Keine Ereignisse gefunden.</div>
        )}

        {!loading && events.map((e) => (
          <div
            key={e.id}
            className="grid grid-cols-[140px_1fr_100px_140px_120px] gap-2 px-4 py-2.5 border-b border-border/50 last:border-b-0 hover:bg-bg-elevated/30 transition-colors"
          >
            <span className="text-[11px] text-fg-muted font-mono">{formatDate(e.createdAt)}</span>
            <span className={`text-xs font-medium ${ACTION_COLORS[e.action] ?? 'text-fg-soft'}`}>
              {e.action}
            </span>
            <span className="text-xs text-fg-muted truncate">{e.entityType ?? '—'}</span>
            <span className="text-[10px] text-fg-muted font-mono truncate">{e.entityId?.slice(0, 8) ?? '—'}</span>
            <span className="text-xs text-fg-muted truncate">{e.username ?? '—'}</span>
          </div>
        ))}
      </div>

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex items-center justify-between mt-4">
          <button
            onClick={() => load(currentPage - 1)}
            disabled={currentPage === 0 || loading}
            className="flex items-center gap-1 text-xs text-fg-muted hover:text-fg disabled:opacity-40 transition-colors"
          >
            <ChevronLeft size={14} /> Zurück
          </button>
          <span className="text-xs text-fg-muted">
            Seite {currentPage + 1} / {totalPages}
          </span>
          <button
            onClick={() => load(currentPage + 1)}
            disabled={currentPage >= totalPages - 1 || loading}
            className="flex items-center gap-1 text-xs text-fg-muted hover:text-fg disabled:opacity-40 transition-colors"
          >
            Weiter <ChevronRight size={14} />
          </button>
        </div>
      )}
    </div>
  )
}
