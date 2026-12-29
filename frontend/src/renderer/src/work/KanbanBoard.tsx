import { useState } from 'react'
import {
  DndContext, DragEndEvent, DragOverEvent, DragOverlay, DragStartEvent,
  PointerSensor, useSensor, useSensors, closestCorners
} from '@dnd-kit/core'
import { SortableContext, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { useDroppable } from '@dnd-kit/core'
import { Task, TaskColumn, KANBAN_COLUMNS, SPRINT_COLUMNS } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import TicketCard from './TicketCard'
import TicketDetail from './TicketDetail'

function KanbanColumnContainer({
  column,
  tasks,
  onTaskClick,
}: {
  column: typeof KANBAN_COLUMNS[number]
  tasks: Task[]
  onTaskClick: (task: Task) => void
}) {
  const { setNodeRef, isOver } = useDroppable({ id: column.id })

  return (
    <div className="flex flex-col w-60 shrink-0" style={{ minHeight: 0 }}>
      <div
        className="flex items-center gap-2 px-3 py-2 rounded-t-xl mb-1"
        style={{ backgroundColor: `${column.color}18`, borderBottom: `2px solid ${column.color}` }}
      >
        <span className="w-2 h-2 rounded-full shrink-0" style={{ backgroundColor: column.color }} />
        <span className="text-xs font-semibold text-fg flex-1 truncate">{column.label}</span>
        <span
          className="text-[10px] font-bold px-1.5 py-0.5 rounded-full"
          style={{ backgroundColor: `${column.color}30`, color: column.color }}
        >
          {tasks.length}
        </span>
      </div>

      <div
        ref={setNodeRef}
        className={`flex-1 rounded-b-xl p-2 space-y-2 min-h-[120px] transition-colors ${
          isOver ? 'bg-bg-elevated' : 'bg-bg-surface/40'
        }`}
      >
        <SortableContext items={tasks.map((t) => t.id)} strategy={verticalListSortingStrategy}>
          {tasks.map((task) => (
            <TicketCard key={task.id} task={task} onClick={() => onTaskClick(task)} />
          ))}
        </SortableContext>
      </div>
    </div>
  )
}

export default function KanbanBoard() {
  const { activeSprint, moveTask } = useAppStore()
  const tasks = activeSprint?.tasks ?? []
  const [selectedTask, setSelectedTask] = useState<Task | null>(null)
  const [activeTask, setActiveTask]     = useState<Task | null>(null)

  const sensors = useSensors(
    useSensor(PointerSensor, { activationConstraint: { distance: 5 } })
  )

  function handleDragStart({ active }: DragStartEvent) {
    const task = tasks.find((t) => t.id === active.id)
    if (task) setActiveTask(task)
  }

  function handleDragOver({ active, over }: DragOverEvent) {
    if (!over) return
    const overId = over.id as string
    const dragging = tasks.find((t) => t.id === active.id)
    if (!dragging) return
    const isColumn = SPRINT_COLUMNS.some((c) => c.id === overId)
    if (isColumn) {
      if (dragging.column !== overId) moveTask(active.id as string, overId as TaskColumn)
      return
    }
    const overTask = tasks.find((t) => t.id === overId)
    if (overTask && dragging.column !== overTask.column) {
      moveTask(active.id as string, overTask.column)
    }
  }

  function handleDragEnd({ active, over }: DragEndEvent) {
    setActiveTask(null)
    if (!over) return
    const overId = over.id as string
    const isColumn = SPRINT_COLUMNS.some((c) => c.id === overId)
    const overTask = tasks.find((t) => t.id === overId)
    if (isColumn) moveTask(active.id as string, overId as TaskColumn)
    else if (overTask) moveTask(active.id as string, overTask.column)
  }

  return (
    <>
      <DndContext
        sensors={sensors}
        collisionDetection={closestCorners}
        onDragStart={handleDragStart}
        onDragOver={handleDragOver}
        onDragEnd={handleDragEnd}
      >
        <div className="flex gap-3 overflow-x-auto pb-4 pt-1 px-1">
          {SPRINT_COLUMNS.map((col) => (
            <KanbanColumnContainer
              key={col.id}
              column={col}
              tasks={tasks.filter((t) => t.column === col.id)}
              onTaskClick={setSelectedTask}
            />
          ))}
        </div>

        <DragOverlay>
          {activeTask && (
            <div className="rotate-2 opacity-90">
              <TicketCard task={activeTask} onClick={() => {}} />
            </div>
          )}
        </DragOverlay>
      </DndContext>

      {selectedTask && (
        <TicketDetail
          task={tasks.find((t) => t.id === selectedTask.id) ?? selectedTask}
          onClose={() => setSelectedTask(null)}
        />
      )}

    </>
  )
}
