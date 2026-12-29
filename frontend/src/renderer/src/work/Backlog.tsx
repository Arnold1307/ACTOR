import { useState, useMemo, useEffect } from 'react'
import { Plus, Zap, Download } from 'lucide-react'
import {
  DndContext,
  pointerWithin, closestCenter, type CollisionDetection,
  type DragEndEvent, type DragStartEvent, type DragOverEvent
} from '@dnd-kit/core'
import { arrayMove } from '@dnd-kit/sortable'
import { useAppStore } from '../shared/store/useAppStore'
import { Task, TaskPriority, ViewMode } from '../shared/types'
import BacklogFilters from './BacklogFilters'
import BacklogSprintZones from './BacklogSprintZones'
import BacklogTaskList from './BacklogTaskList'
import CreateTaskModal from './CreateTaskModal'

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

/* ── Sprint zones only activate when the pointer is physically inside them.
   Backlog sorting falls back to closestCenter among non-sprint droppables. ── */
const backlogCollision: CollisionDetection = (args) => {
  const sprintContainers = args.droppableContainers.filter((c) =>
    String(c.id).startsWith('sprint:')
  )
  const sprintHits = pointerWithin({ ...args, droppableContainers: sprintContainers })
  if (sprintHits.length > 0) return sprintHits

  const backlogContainers = args.droppableContainers.filter(
    (c) => !String(c.id).startsWith('sprint:')
  )
  return closestCenter({ ...args, droppableContainers: backlogContainers })
}

/* ── Main Backlog page ── */
export default function Backlog() {
  const {
    backlogTasks, allSprints, createSprint,
    moveTaskToSprint, mcpConnections, currentTeam, loadTeamData,
  } = useAppStore()
  const [filterPriority, setFilterPriority] = useState<TaskPriority | 'all'>('all')
  const [viewMode, setViewMode] = useState<ViewMode>('month')
  const [viewDate, setViewDate] = useState(() => new Date())
  const [showCreateSprint, setShowCreateSprint] = useState(false)
  const [showCreateTask, setShowCreateTask] = useState(false)
  const [showJiraImport, setShowJiraImport] = useState(false)
  const [draggingTask, setDraggingTask] = useState<Task | null>(null)

  const jiraConnections = useMemo(
    () => mcpConnections.filter((c) => c.provider === 'JIRA' && c.active),
    [mcpConnections]
  )

  // Local order for sortable list — synced with backlogTasks (new items appended, removed items dropped)
  const [localOrder, setLocalOrder] = useState<string[]>(() => backlogTasks.map((t) => t.id))

  useEffect(() => {
    setLocalOrder((prev) => {
      const currentIds = new Set(backlogTasks.map((t) => t.id))
      const filtered = prev.filter((id) => currentIds.has(id))
      const added = backlogTasks.filter((t) => !prev.includes(t.id)).map((t) => t.id)
      return [...filtered, ...added]
    })
  }, [backlogTasks])

  const orderedTasks = useMemo(() => {
    const map = new Map(backlogTasks.map((t) => [t.id, t]))
    const base = filterPriority === 'all'
      ? localOrder.map((id) => map.get(id)).filter((t): t is Task => t !== undefined)
      : backlogTasks.filter((t) => t.priority === filterPriority)
    return base
  }, [backlogTasks, localOrder, filterPriority])

  function prev() { setViewDate(shiftAnchor(viewMode, viewDate, -1)) }
  function next() { setViewDate(shiftAnchor(viewMode, viewDate, 1)) }

  async function handleCreateSprint(name: string, startDate: string, endDate: string) {
    await createSprint({ name, startDate, endDate })
  }

  function handleDragStart(e: DragStartEvent) {
    const task = backlogTasks.find((t) => t.id === e.active.id)
    setDraggingTask(task ?? null)
  }

  function handleDragOver(_e: DragOverEvent) {
    // no-op — needed to prevent default dnd-kit behavior conflicts
  }

  async function handleDragEnd(e: DragEndEvent) {
    setDraggingTask(null)
    const { active, over } = e
    if (!over) return
    const overId = String(over.id)

    if (overId.startsWith('sprint:')) {
      const sprintId = overId.replace('sprint:', '')
      const targetSprint = allSprints.find((s) => s.id === sprintId)
      if (targetSprint?.status === 'COMPLETED') return
      await moveTaskToSprint(String(active.id), sprintId)
      return
    }

    // Reorder within backlog
    const activeId = String(active.id)
    const overId2 = String(over.id)
    if (activeId !== overId2) {
      setLocalOrder((prev) => {
        const oldIdx = prev.indexOf(activeId)
        const newIdx = prev.indexOf(overId2)
        if (oldIdx === -1 || newIdx === -1) return prev
        return arrayMove(prev, oldIdx, newIdx)
      })
    }
  }

  return (
    <DndContext
      collisionDetection={backlogCollision}
      onDragStart={handleDragStart}
      onDragOver={handleDragOver}
      onDragEnd={handleDragEnd}
    >
      <div className="p-6 space-y-5">
        {/* Header */}
        <div className="flex items-center justify-between gap-3 flex-wrap">
          <div>
            <h1 className="text-lg font-bold text-fg">Backlog</h1>
            <p className="text-sm text-fg-muted mt-0.5">{backlogTasks.length} Tasks gesamt</p>
          </div>
          <div className="flex items-center gap-2 flex-wrap">
            <BacklogFilters
              filterPriority={filterPriority}
              onFilterPriorityChange={setFilterPriority}
              viewMode={viewMode}
              onViewModeChange={setViewMode}
              viewDate={viewDate}
              onPrev={prev}
              onNext={next}
            />

            {/* Action buttons */}
            {jiraConnections.length > 0 && (
              <button
                onClick={() => setShowJiraImport(true)}
                className="flex items-center gap-2 bg-bg-elevated hover:bg-bg-hover border border-border text-fg-soft text-sm font-medium px-4 py-2 rounded-lg transition-colors"
              >
                <Download size={15} />
                JIRA Import
              </button>
            )}
            <button
              onClick={() => setShowCreateSprint(true)}
              className="flex items-center gap-2 bg-bg-elevated hover:bg-bg-hover border border-border text-fg-soft text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              <Zap size={15} />
              Sprint erstellen
            </button>
            <button
              onClick={() => setShowCreateTask(true)}
              className="flex items-center gap-2 bg-accent hover:bg-accent-hover text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              <Plus size={15} />
              Task erstellen
            </button>
          </div>
        </div>

        {/* Sprint timeline + drop zones */}
        <BacklogSprintZones
          allSprints={allSprints}
          viewMode={viewMode}
          viewDate={viewDate}
          showCreateSprint={showCreateSprint}
          showJiraImport={showJiraImport}
          onShowCreateSprintChange={setShowCreateSprint}
          onShowJiraImportChange={setShowJiraImport}
          onCreateSprint={handleCreateSprint}
          onJiraImported={() => { if (currentTeam) loadTeamData(currentTeam.id) }}
        />

        {/* Backlog task list + drag overlay */}
        <BacklogTaskList
          orderedTasks={orderedTasks}
          filterPriority={filterPriority}
          draggingTask={draggingTask}
        />
      </div>

      {showCreateTask && (
        <CreateTaskModal onClose={() => setShowCreateTask(false)} />
      )}
    </DndContext>
  )
}
