import { useSortable } from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { MessageSquare, GripVertical } from 'lucide-react'
import { Task, PRIORITY_DOT } from '../shared/types'

interface Props {
  task: Task
  onClick: () => void
}

export default function TicketCard({ task, onClick }: Props) {
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: task.id
  })

  const style = {
    transform: CSS.Transform.toString(transform),
    transition,
    opacity: isDragging ? 0.4 : 1
  }

  return (
    <div
      ref={setNodeRef}
      style={style}
      className="bg-bg-elevated rounded-lg border border-border p-3 group select-none"
    >
      <div className="flex items-start gap-2">
        <button
          {...attributes}
          {...listeners}
          className="drag-handle mt-0.5 text-fg-dim hover:text-fg-muted transition-colors shrink-0 opacity-0 group-hover:opacity-100"
        >
          <GripVertical size={14} />
        </button>

        <div className="flex-1 min-w-0 cursor-pointer" onClick={onClick}>
          <div className="flex items-center gap-1.5 mb-1.5">
            <span className={`w-2 h-2 rounded-full shrink-0 ${PRIORITY_DOT[task.priority]}`} />
            <span className="text-[10px] text-fg-muted uppercase tracking-wide font-medium">
              {task.priority.charAt(0) + task.priority.slice(1).toLowerCase()}
            </span>
          </div>

          <p className="text-sm text-fg leading-snug font-medium line-clamp-2">
            {task.title}
          </p>

          {task.description && (
            <p className="text-xs text-fg-muted mt-1 line-clamp-2 leading-relaxed">
              {task.description}
            </p>
          )}

          <div className="flex items-center gap-2 mt-2">
            {task.comments.length > 0 && (
              <span className="flex items-center gap-1 text-xs text-fg-muted">
                <MessageSquare size={11} />
                {task.comments.length}
              </span>
            )}
            <div className="ml-auto flex items-center gap-1.5">
              {task.velocity && (
                <span className="w-5 h-5 rounded-full bg-bg-hover border border-border flex items-center justify-center text-[10px] font-bold text-fg-soft">
                  {task.velocity}
                </span>
              )}
              {task.assigneeUsername && (
                <div className="w-5 h-5 rounded-full bg-accent flex items-center justify-center text-[10px] text-white font-medium">
                  {task.assigneeUsername.slice(0, 2).toUpperCase()}
                </div>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  )
}
