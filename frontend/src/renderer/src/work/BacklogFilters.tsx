import { ChevronDown, ChevronLeft, ChevronRight } from 'lucide-react'
import { TaskPriority, ViewMode } from '../shared/types'

const PRIORITY_OPTIONS: TaskPriority[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']

function getWeekStart(d: Date): Date {
  const day = d.getDay()
  const diff = day === 0 ? -6 : 1 - day
  return new Date(d.getFullYear(), d.getMonth(), d.getDate() + diff)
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

interface BacklogFiltersProps {
  filterPriority: TaskPriority | 'all'
  onFilterPriorityChange: (value: TaskPriority | 'all') => void
  viewMode: ViewMode
  onViewModeChange: (mode: ViewMode) => void
  viewDate: Date
  onPrev: () => void
  onNext: () => void
}

export default function BacklogFilters({
  filterPriority,
  onFilterPriorityChange,
  viewMode,
  onViewModeChange,
  viewDate,
  onPrev,
  onNext,
}: BacklogFiltersProps) {
  return (
    <>
      {/* Priority filter */}
      <div className="relative">
        <select
          value={filterPriority}
          onChange={(e) => onFilterPriorityChange(e.target.value as TaskPriority | 'all')}
          className="appearance-none bg-bg-elevated border border-border rounded-lg pl-3 pr-8 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent"
        >
          <option value="all">Alle Prioritäten</option>
          {PRIORITY_OPTIONS.map((p) => (
            <option key={p} value={p}>{p.charAt(0) + p.slice(1).toLowerCase()}</option>
          ))}
        </select>
        <ChevronDown size={14} className="absolute right-2 top-1/2 -translate-y-1/2 text-fg-muted pointer-events-none" />
      </div>

      {/* Date navigation */}
      <div className="flex items-center bg-bg-elevated border border-border rounded-lg overflow-hidden">
        <button
          onClick={onPrev}
          className="w-8 h-9 flex items-center justify-center text-fg-muted hover:text-fg hover:bg-bg-hover transition-colors border-r border-border"
        >
          <ChevronLeft size={14} />
        </button>
        <span className="px-3 text-sm font-medium text-fg-soft min-w-[170px] text-center">
          {getNavLabel(viewMode, viewDate)}
        </span>
        <button
          onClick={onNext}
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
            onClick={() => onViewModeChange(m)}
            className={`px-3 py-2 text-xs font-semibold transition-colors ${
              viewMode === m ? 'bg-accent text-white' : 'text-fg-muted hover:text-fg'
            }`}
          >
            {m === 'week' ? 'W' : m === 'month' ? 'M' : 'J'}
          </button>
        ))}
      </div>
    </>
  )
}
