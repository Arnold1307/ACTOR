import { useEffect, useState } from 'react'
import { Loader, Bot } from 'lucide-react'
import { TaskAgentResult, TaskColumn, KANBAN_COLUMNS } from '../shared/types'
import { tasksApi } from './tasks'
import TextAgentResult from './TextAgentResult'
import CodeDiffResult from './CodeDiffResult'
import DocChangesResult from './DocChangesResult'
import DevOpsResult from './DevOpsResult'

interface Props {
  taskId: string
  column: TaskColumn
  // Pass externally-received result (from SSE done event) so the block updates without a reload
  latestResult?: TaskAgentResult
}

const TEXT_COLUMNS: TaskColumn[] = ['REQUIREMENT_ENGINEER', 'ANALYST', 'ARCHITECT', 'TESTER']

export default function AgentResultBlock({ taskId, column, latestResult }: Props) {
  const [result, setResult] = useState<TaskAgentResult | null>(null)
  const [loading, setLoading] = useState(true)

  const col = KANBAN_COLUMNS.find((c) => c.id === column)

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    tasksApi.getAgentResult(taskId, column).then((r) => {
      if (!cancelled) {
        setResult(r)
        setLoading(false)
      }
    })
    return () => { cancelled = true }
  }, [taskId, column])

  // Accept externally pushed result (from SSE done event)
  useEffect(() => {
    if (latestResult && latestResult.agentRole === column) {
      setResult(latestResult)
    }
  }, [latestResult, column])

  function handleResultUpdated(updated: TaskAgentResult) {
    setResult(updated)
  }

  if (loading) {
    return (
      <div className="flex items-center gap-2 text-xs text-fg-muted py-2">
        <Loader size={12} className="animate-spin" />
        Lade Agenten-Ergebnis…
      </div>
    )
  }

  const isEmpty = !result && column !== 'DEVOPS'

  return (
    <div
      className="rounded-xl border overflow-hidden"
      style={{ borderColor: col ? `${col.color}30` : undefined }}
    >
      {/* Block header */}
      <div
        className="flex items-center gap-2.5 px-4 py-2.5"
        style={{ backgroundColor: col ? `${col.color}0d` : undefined }}
      >
        <div
          className="w-6 h-6 rounded-md flex items-center justify-center shrink-0"
          style={{ backgroundColor: col ? `${col.color}22` : undefined }}
        >
          <Bot size={12} style={{ color: col?.color }} />
        </div>
        <span className="text-xs font-semibold" style={{ color: col?.color }}>
          {col?.label ?? column} — Ergebnis
        </span>
        {result && (
          <span className="ml-auto text-[10px] text-fg-dim">
            {new Date(result.updatedAt).toLocaleString('de-DE')}
          </span>
        )}
      </div>

      {/* Block body */}
      <div className="p-4 bg-bg-elevated/20">
        {isEmpty ? (
          <p className="text-xs text-fg-muted italic">
            Noch kein Ergebnis — Agent ausführen um ein Ergebnis zu erzeugen.
          </p>
        ) : column === 'DEVOPS' ? (
          <DevOpsResult
            taskId={taskId}
            result={result}
            onResultUpdated={handleResultUpdated}
          />
        ) : column === 'CODER' && result ? (
          result.resultType === 'CODE_DIFF' ? (
            <CodeDiffResult result={result} onResultUpdated={handleResultUpdated} />
          ) : (
            <TextAgentResult result={result} />
          )
        ) : column === 'AI_KNOWLEDGE_BASE' && result ? (
          result.resultType === 'DOC_CHANGES' ? (
            <DocChangesResult result={result} onResultUpdated={handleResultUpdated} />
          ) : (
            <TextAgentResult result={result} />
          )
        ) : result && TEXT_COLUMNS.includes(column) ? (
          <TextAgentResult result={result} />
        ) : null}
      </div>
    </div>
  )
}
