import { DragOverlay } from '@dnd-kit/core'
import { SortableContext, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { useNavigate } from 'react-router-dom'
import { Task, TaskPriority } from '../shared/types'
import TicketCard from './TicketCard'

interface BacklogTaskListProps {
  orderedTasks: Task[]
  filterPriority: TaskPriority | 'all'
  draggingTask: Task | null
}

export default function BacklogTaskList({
  orderedTasks,
  filterPriority,
  draggingTask,
}: BacklogTaskListProps) {
  const navigate = useNavigate()

  return (
    <>
      {/* Backlog task cards — sortable */}
      <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
        <div className="px-4 py-3 border-b border-border flex items-center justify-between">
          <h2 className="text-sm font-semibold text-fg-soft">Nicht zugeordnete Tasks</h2>
          <span className="text-xs text-fg-dim">{orderedTasks.length} Tasks · Ziehen zum Sortieren oder in einen Sprint</span>
        </div>
        <div className="p-3">
          {orderedTasks.length === 0 ? (
            <p className="text-center text-fg-muted text-sm py-8">
              {filterPriority === 'all' ? 'Backlog ist leer.' : 'Keine Tasks mit dieser Priorität.'}
            </p>
          ) : (
            <SortableContext items={orderedTasks.map((t) => t.id)} strategy={verticalListSortingStrategy}>
              <div className="space-y-2">
                {orderedTasks.map((task) => (
                  <TicketCard
                    key={task.id}
                    task={task}
                    onClick={() => navigate(`/tasks/${task.id}`)}
                  />
                ))}
              </div>
            </SortableContext>
          )}
        </div>
      </div>

      <DragOverlay>
        {draggingTask && (
          <div className="rotate-1 opacity-90 w-72">
            <TicketCard task={draggingTask} onClick={() => {}} />
          </div>
        )}
      </DragOverlay>
    </>
  )
}
