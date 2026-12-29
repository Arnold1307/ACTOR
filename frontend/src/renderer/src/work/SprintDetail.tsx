import { DATA } from '../shared/dataPalette'
import { useEffect, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { ArrowLeft, CornerUpLeft, GripVertical, Loader, TrendingDown, ChevronDown, ChevronUp } from 'lucide-react'
import {
  DndContext,
  DragEndEvent,
  DragOverlay,
  DragStartEvent,
  PointerSensor,
  closestCenter,
  useSensor,
  useSensors,
} from '@dnd-kit/core'
import {
  SortableContext,
  arrayMove,
  useSortable,
  verticalListSortingStrategy,
} from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { useAppStore } from '../shared/store/useAppStore'
import { Task, KANBAN_COLUMNS, PRIORITY_BADGE } from '../shared/types'
import { sprintsApi, BurndownData } from './sprints'

function localDate(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d)
}

/* ── Sortable task row ── */
function SortableTaskRow({
  task,
  sprintId,
  onMoveToBacklog,
}: {
  task: Task
  sprintId: string
  onMoveToBacklog: (taskId: string, sprintId: string) => Promise<void>
}) {
  const navigate = useNavigate()
  const [moving, setMoving] = useState(false)
  const col = KANBAN_COLUMNS.find((c) => c.id === task.column)

  const {
    attributes,
    listeners,
    setNodeRef,
    transform,
    transition,
    isDragging,
  } = useSortable({ id: task.id })

  const style: React.CSSProperties = {
    transform: CSS.Transform.toString(transform),
    transition,
    opacity: isDragging ? 0.4 : 1,
  }

  async function handleMove(e: React.MouseEvent) {
    e.stopPropagation()
    setMoving(true)
    try {
      await onMoveToBacklog(task.id, sprintId)
    } finally {
      setMoving(false)
    }
  }

  return (
    <div
      ref={setNodeRef}
      style={style}
      className="flex items-center gap-3 px-4 py-3 border-b border-border last:border-b-0 hover:bg-bg-elevated transition-colors group"
    >
      {/* Drag handle */}
      <div
        {...attributes}
        {...listeners}
        className="text-fg-dim hover:text-fg-muted cursor-grab active:cursor-grabbing shrink-0 touch-none"
      >
        <GripVertical size={15} />
      </div>

      {/* Title + doc badge — clickable */}
      <div
        className="flex-1 min-w-0 cursor-pointer"
        onClick={() => navigate(`/tasks/${task.id}`)}
      >
        <div className="flex items-center gap-2 flex-wrap">
          <span className="text-sm font-medium text-fg truncate">{task.title}</span>
          {task.documentTitle && (
            <span className="text-[10px] px-1.5 py-0.5 rounded bg-blue-100/40 text-blue-700 font-medium shrink-0 truncate max-w-[100px]">
              {task.documentTitle}
            </span>
          )}
        </div>
      </div>

      {/* Priority */}
      <span className={`px-2 py-0.5 rounded text-xs font-medium shrink-0 ${PRIORITY_BADGE[task.priority]}`}>
        {task.priority.charAt(0) + task.priority.slice(1).toLowerCase()}
      </span>

      {/* Column */}
      <span
        className="text-xs font-medium shrink-0 hidden sm:block"
        style={{ color: col?.color }}
      >
        {col?.label ?? task.column}
      </span>

      {/* Assignee */}
      <span className="text-xs text-fg-muted shrink-0 w-24 truncate hidden md:block">
        {task.assigneeUsername ?? '—'}
      </span>

      {/* Move to backlog */}
      <button
        onClick={handleMove}
        disabled={moving}
        className="flex items-center gap-1 text-xs text-fg-muted hover:text-amber-700 transition-colors disabled:opacity-50 shrink-0"
      >
        {moving ? <Loader size={12} className="animate-spin" /> : <CornerUpLeft size={12} />}
        <span className="hidden sm:inline">Backlog</span>
      </button>
    </div>
  )
}

/* ── Ghost overlay while dragging ── */
function DragGhost({ task }: { task: Task }) {
  return (
    <div className="flex items-center gap-3 px-4 py-3 bg-bg-surface border border-accent rounded-lg shadow-xl opacity-95">
      <GripVertical size={15} className="text-fg-muted" />
      <span className="text-sm font-medium text-fg">{task.title}</span>
    </div>
  )
}

/* ── Burndown Chart ── */
function BurndownChart({ data }: { data: BurndownData }) {
  const W = 600, H = 200, PAD = { top: 10, right: 10, bottom: 30, left: 40 }
  const iW = W - PAD.left - PAD.right
  const iH = H - PAD.top - PAD.bottom

  const maxY = Math.max(data.totalPoints, 1)
  const n = data.ideal.length

  if (n < 2) return <p className="text-xs text-fg-dim py-4 text-center">Nicht genug Daten</p>

  const xStep = iW / (n - 1)
  const toX = (i: number) => PAD.left + i * xStep
  const toY = (v: number) => PAD.top + iH - (v / maxY) * iH

  const idealPath = data.ideal.map((p, i) => `${i === 0 ? 'M' : 'L'}${toX(i).toFixed(1)},${toY(p.remaining).toFixed(1)}`).join(' ')
  const actualPath = data.actual.map((p, i) => `${i === 0 ? 'M' : 'L'}${toX(i).toFixed(1)},${toY(p.remaining).toFixed(1)}`).join(' ')

  // Y-axis labels
  const yTicks = [0, Math.round(maxY / 2), maxY]
  // X-axis: show first, last, and a few intermediate
  const xTickIndices = n <= 7 ? data.ideal.map((_, i) => i) : [0, Math.floor(n / 3), Math.floor(2 * n / 3), n - 1]

  return (
    <svg viewBox={`0 0 ${W} ${H}`} className="w-full" style={{ maxHeight: 200 }}>
      {/* Grid lines */}
      {yTicks.map((v) => (
        <line key={v} x1={PAD.left} x2={W - PAD.right} y1={toY(v)} y2={toY(v)}
          stroke={DATA.line} strokeWidth="1" strokeDasharray="4,3" />
      ))}

      {/* Y axis labels */}
      {yTicks.map((v) => (
        <text key={v} x={PAD.left - 6} y={toY(v) + 4} textAnchor="end"
          fill={DATA.slate} fontSize="10">{v}</text>
      ))}

      {/* X axis labels */}
      {xTickIndices.map((i) => (
        <text key={i} x={toX(i)} y={H - 8} textAnchor="middle"
          fill={DATA.slate} fontSize="10">
          {data.ideal[i].date.slice(5)} {/* MM-DD */}
        </text>
      ))}

      {/* Ideal line */}
      <path d={idealPath} fill="none" stroke={DATA.ink} strokeWidth="1.5" strokeDasharray="5,3" />

      {/* Actual line */}
      <path d={actualPath} fill="none" stroke={DATA.indigo} strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" />

      {/* Actual dots */}
      {data.actual.map((p, i) => (
        <circle key={i} cx={toX(i)} cy={toY(p.remaining)} r="3" fill={DATA.indigo} />
      ))}

      {/* Legend */}
      <line x1={PAD.left} x2={PAD.left + 20} y1={PAD.top} y2={PAD.top} stroke={DATA.ink} strokeWidth="1.5" strokeDasharray="5,3" />
      <text x={PAD.left + 24} y={PAD.top + 4} fill={DATA.slate} fontSize="10">Ideal</text>
      <line x1={PAD.left + 70} x2={PAD.left + 90} y1={PAD.top} y2={PAD.top} stroke={DATA.indigo} strokeWidth="2" />
      <text x={PAD.left + 94} y={PAD.top + 4} fill={DATA.indigo} fontSize="10">Aktuell</text>
    </svg>
  )
}

/* ── Column Distribution Chart ── */
function ColumnDistribution({ tasks }: { tasks: Task[] }) {
  const [open, setOpen] = useState(false)
  if (tasks.length === 0) return null

  const counts: Partial<Record<string, { count: number; sp: number; color: string; label: string }>> = {}
  for (const col of KANBAN_COLUMNS) {
    counts[col.id] = { count: 0, sp: 0, color: col.color, label: col.label }
  }
  for (const t of tasks) {
    if (counts[t.column]) {
      counts[t.column]!.count++
      counts[t.column]!.sp += t.velocity ?? 1
    }
  }

  const cols = KANBAN_COLUMNS.filter((c) => (counts[c.id]?.count ?? 0) > 0)
  const maxCount = Math.max(...cols.map((c) => counts[c.id]!.count), 1)

  return (
    <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
      <button
        onClick={() => setOpen((v) => !v)}
        className="w-full flex items-center justify-between px-4 py-3 hover:bg-bg-elevated/50 transition-colors"
      >
        <span className="flex items-center gap-2 text-sm font-semibold text-fg">
          <span className="text-base">📊</span>
          Spalten-Verteilung
          <span className="text-xs font-normal text-fg-muted">
            {tasks.length} Tasks · {tasks.reduce((s, t) => s + (t.velocity ?? 1), 0)} SP gesamt
          </span>
        </span>
        {open ? <ChevronUp size={14} className="text-fg-muted" /> : <ChevronDown size={14} className="text-fg-muted" />}
      </button>
      {open && (
        <div className="px-4 pb-4 space-y-2">
          {cols.map((col) => {
            const d = counts[col.id]!
            const pct = (d.count / maxCount) * 100
            return (
              <div key={col.id} className="flex items-center gap-3">
                <span className="text-[11px] text-fg-muted w-36 truncate shrink-0">{col.label}</span>
                <div className="flex-1 bg-bg-elevated rounded-full h-2 overflow-hidden">
                  <div
                    className="h-2 rounded-full transition-all"
                    style={{ width: `${pct}%`, backgroundColor: col.color + 'cc' }}
                  />
                </div>
                <span className="text-[11px] text-fg-muted w-16 text-right shrink-0">
                  {d.count}T · {d.sp}SP
                </span>
              </div>
            )
          })}
          <p className="text-[10px] text-fg-dim mt-1">
            T = Tasks, SP = Story Points. Engpässe sichtbar, wo Tasks stecken bleiben.
          </p>
        </div>
      )}
    </div>
  )
}

/* ── Main SprintDetail page ── */
export default function SprintDetail() {
  const { sprintId } = useParams<{ sprintId: string }>()
  const navigate = useNavigate()
  const allSprints = useAppStore((s) => s.allSprints)
  const currentTeam = useAppStore((s) => s.currentTeam)
  const moveTaskToBacklog = useAppStore((s) => s.moveTaskToBacklog)
  const reorderSprintTasks = useAppStore((s) => s.reorderSprintTasks)

  const [orderedTasks, setOrderedTasks] = useState<Task[]>([])
  const [draggingTask, setDraggingTask] = useState<Task | null>(null)
  const [burndown, setBurndown] = useState<BurndownData | null>(null)
  const [showBurndown, setShowBurndown] = useState(false)
  const sprint = allSprints.find((s) => s.id === sprintId)

  function sortByPosition(tasks: Task[]): Task[] {
    return [...tasks].sort((a, b) => {
      if (a.position == null && b.position == null) return 0
      if (a.position == null) return 1
      if (b.position == null) return -1
      return a.position - b.position
    })
  }

  // Sync local order when sprint tasks change from the store (but don't override if just reordering)
  useEffect(() => {
    if (sprint) setOrderedTasks(sortByPosition(sprint.tasks))
  }, [sprint?.id, sprint?.tasks.length])

  useEffect(() => {
    if (!showBurndown || !sprintId || !currentTeam) return
    sprintsApi.getBurndown(currentTeam.id, sprintId).then(setBurndown).catch(() => {}
    )
  }, [showBurndown, sprintId, currentTeam?.id])

  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 5 } })
  )

  function handleDragStart(e: DragStartEvent) {
    const task = orderedTasks.find((t) => t.id === e.active.id)
    setDraggingTask(task ?? null)
  }

  function handleDragEnd(e: DragEndEvent) {
    setDraggingTask(null)
    const { active, over } = e
    if (!over || active.id === over.id) return
    setOrderedTasks((prev) => {
      const oldIdx = prev.findIndex((t) => t.id === active.id)
      const newIdx = prev.findIndex((t) => t.id === over.id)
      const reordered = arrayMove(prev, oldIdx, newIdx)
      if (sprintId) {
        reorderSprintTasks(sprintId, reordered.map((t) => t.id))
      }
      return reordered
    })
  }

  if (!sprint) {
    return (
      <div className="p-6 flex flex-col items-center justify-center h-full text-fg-muted">
        <p className="text-sm">Sprint nicht gefunden.</p>
        <button onClick={() => navigate('/backlog')} className="mt-3 text-xs text-accent hover:underline">
          Zurück zum Backlog
        </button>
      </div>
    )
  }

  const start = localDate(sprint.startDate)
  const end = localDate(sprint.endDate)
  const durationDays = Math.ceil((end.getTime() - start.getTime()) / (1000 * 60 * 60 * 24))
  const daysLeft = Math.max(0, Math.ceil((end.getTime() - Date.now()) / (1000 * 60 * 60 * 24)))

  const statusColor =
    sprint.status === 'ACTIVE'    ? 'text-emerald-700' :
    sprint.status === 'COMPLETED' ? 'text-fg-muted'   : 'text-amber-700'

  const statusLabel =
    sprint.status === 'ACTIVE'    ? 'Aktiv' :
    sprint.status === 'COMPLETED' ? 'Abgeschlossen' : 'Geplant'

  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div className="flex items-start justify-between">
        <div className="flex items-start gap-4">
          <button
            onClick={() => navigate('/backlog')}
            className="mt-0.5 text-fg-muted hover:text-fg-soft transition-colors"
          >
            <ArrowLeft size={18} />
          </button>
          <div>
            <div className="flex items-center gap-3">
              <h1 className="text-lg font-bold text-fg">{sprint.name}</h1>
              <span className={`text-xs font-semibold ${statusColor}`}>{statusLabel}</span>
            </div>
            {sprint.goal && (
              <p className="text-sm text-fg-muted mt-0.5 italic">{sprint.goal}</p>
            )}
            <p className="text-xs text-fg-muted mt-1">
              {start.toLocaleDateString('de-DE')} – {end.toLocaleDateString('de-DE')}
              &nbsp;·&nbsp;{durationDays} Tage
              {sprint.status === 'ACTIVE' && (
                <> &nbsp;·&nbsp; <span className="text-accent">{daysLeft} Tage verbleibend</span></>
              )}
              &nbsp;·&nbsp;{orderedTasks.length} Tasks
            </p>
          </div>
        </div>

        <div />
      </div>

      {/* Sortable task list */}
      <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
        {/* Column header */}
        <div className="flex items-center gap-3 px-4 py-3 border-b border-border bg-bg-elevated/50">
          <div className="w-4 shrink-0" /> {/* grip placeholder */}
          <span className="flex-1 text-xs font-medium text-fg-muted uppercase tracking-wide">Titel</span>
          <span className="w-20 text-xs font-medium text-fg-muted uppercase tracking-wide shrink-0">Priorität</span>
          <span className="w-32 text-xs font-medium text-fg-muted uppercase tracking-wide hidden sm:block shrink-0">Spalte</span>
          <span className="w-24 text-xs font-medium text-fg-muted uppercase tracking-wide hidden md:block shrink-0">Zugewiesen</span>
          <span className="w-16 text-xs font-medium text-fg-muted uppercase tracking-wide shrink-0">Aktion</span>
        </div>

        {orderedTasks.length === 0 && (
          <div className="px-4 py-8 text-center text-fg-muted text-sm">
            Keine Tasks in diesem Sprint.
          </div>
        )}

        <DndContext
          sensors={sensors}
          collisionDetection={closestCenter}
          onDragStart={handleDragStart}
          onDragEnd={handleDragEnd}
        >
          <SortableContext items={orderedTasks.map((t) => t.id)} strategy={verticalListSortingStrategy}>
            {orderedTasks.map((task) => (
              <SortableTaskRow
                key={task.id}
                task={task}
                sprintId={sprint.id}
                onMoveToBacklog={moveTaskToBacklog}
              />
            ))}
          </SortableContext>

          <DragOverlay>
            {draggingTask && <DragGhost task={draggingTask} />}
          </DragOverlay>
        </DndContext>
      </div>

      {/* Burndown Chart */}
      <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
        <button
          onClick={() => setShowBurndown((v) => !v)}
          className="w-full flex items-center justify-between px-4 py-3 hover:bg-bg-elevated/50 transition-colors"
        >
          <span className="flex items-center gap-2 text-sm font-semibold text-fg">
            <TrendingDown size={15} className="text-accent" />
            Burndown Chart
            {burndown && (
              <span className="text-xs font-normal text-fg-muted ml-1">
                {burndown.completedPoints}/{burndown.totalPoints} SP
              </span>
            )}
          </span>
          {showBurndown ? <ChevronUp size={14} className="text-fg-muted" /> : <ChevronDown size={14} className="text-fg-muted" />}
        </button>
        {showBurndown && (
          <div className="px-4 pb-4">
            {burndown ? (
              <>
                <div className="flex gap-4 mb-3 text-xs text-fg-muted">
                  <span>Gesamt: <span className="text-fg-soft font-medium">{burndown.totalPoints} SP</span></span>
                  <span>Erledigt: <span className="text-emerald-700 font-medium">{burndown.completedPoints} SP</span></span>
                  <span>Offen: <span className="text-fg-soft font-medium">{burndown.totalPoints - burndown.completedPoints} SP</span></span>
                </div>
                <BurndownChart data={burndown} />
              </>
            ) : (
              <div className="py-4 flex justify-center">
                <Loader size={16} className="animate-spin text-fg-dim" />
              </div>
            )}
          </div>
        )}
      </div>

      {/* Column Distribution (Velocity by Column) */}
      <ColumnDistribution tasks={orderedTasks} />

    </div>
  )
}
