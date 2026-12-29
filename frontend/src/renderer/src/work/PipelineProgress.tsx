import { useState, useRef, useCallback } from 'react'
import { Play, Square, ChevronDown, ChevronUp, Bot, CheckCircle2, Loader, AlertCircle, SkipForward } from 'lucide-react'
import { KANBAN_COLUMNS, TaskColumn, TaskAgentResult } from '../shared/types'
import { streamPipeline, PipelineEvent } from './tasks'
import { useAppStore } from '../shared/store/useAppStore'

type StageStatus = 'idle' | 'running' | 'done' | 'skipped' | 'error'

interface StageState {
  column: TaskColumn
  status: StageStatus
  tokens: string
  agentResult?: TaskAgentResult
  errorMsg?: string
  skipReason?: string
}

const PIPELINE_COLS = KANBAN_COLUMNS.filter((c) => c.id !== 'FINISH')

interface Props {
  taskId: string
  currentColumn: TaskColumn
  onComplete?: () => void
}

export default function PipelineProgress({ taskId, currentColumn, onComplete }: Props) {
  const cancelPipeline = useAppStore((s) => s.cancelPipeline)
  const [running, setRunning] = useState(false)
  const [stages, setStages] = useState<StageState[]>([])
  const [expandedCol, setExpandedCol] = useState<TaskColumn | null>(null)
  const [stopBefore, setStopBefore] = useState<TaskColumn | 'NONE'>('CODER')
  const [error, setError] = useState<string | null>(null)
  const abortRef = useRef<boolean>(false)

  const startIdx = PIPELINE_COLS.findIndex((c) => c.id === currentColumn)
  const effectiveStart = startIdx >= 0 ? startIdx : 0

  const stopOptions: Array<{ value: TaskColumn | 'NONE'; label: string }> = [
    { value: 'NONE', label: 'Bis FINISH' },
    ...PIPELINE_COLS.slice(effectiveStart + 1).map((c) => ({
      value: c.id as TaskColumn,
      label: `Vor ${c.label}`,
    })),
  ]

  const handleStart = useCallback(async () => {
    abortRef.current = false
    setRunning(true)
    setError(null)
    setExpandedCol(null)

    // Build initial stage list
    const stopColId = stopBefore === 'NONE' ? undefined : stopBefore
    const runCols = PIPELINE_COLS.slice(effectiveStart).filter((c) => {
      if (!stopColId) return true
      const stopIdx = PIPELINE_COLS.findIndex((x) => x.id === stopColId)
      const thisIdx = PIPELINE_COLS.findIndex((x) => x.id === c.id)
      return thisIdx < stopIdx
    })

    setStages(runCols.map((c) => ({ column: c.id, status: 'idle', tokens: '' })))

    await streamPipeline(
      taskId,
      {
        startColumn: currentColumn,
        stopBefore: stopColId,
      },
      (event: PipelineEvent) => {
        if (abortRef.current) return

        switch (event.type) {
          case 'stage-start':
            setStages((prev) =>
              prev.map((s) =>
                s.column === event.column ? { ...s, status: 'running', tokens: '' } : s
              )
            )
            setExpandedCol(event.column ?? null)
            break

          case 'token':
            setStages((prev) =>
              prev.map((s) =>
                s.column === event.column
                  ? { ...s, tokens: s.tokens + (event.content ?? '') }
                  : s
              )
            )
            break

          case 'stage-complete':
            setStages((prev) =>
              prev.map((s) =>
                s.column === event.column
                  ? { ...s, status: 'done', agentResult: event.agentResult }
                  : s
              )
            )
            break

          case 'stage-skipped':
            setStages((prev) =>
              prev.map((s) =>
                s.column === event.column
                  ? { ...s, status: 'skipped', skipReason: event.reason }
                  : s
              )
            )
            break

          case 'pipeline-complete':
            setRunning(false)
            onComplete?.()
            break

          case 'pipeline-cancelled':
            setStages((prev) =>
              prev.map((s) => (s.status === 'running' ? { ...s, status: 'idle' } : s))
            )
            setRunning(false)
            break

          case 'pipeline-error':
            if (event.column) {
              setStages((prev) =>
                prev.map((s) =>
                  s.column === event.column
                    ? { ...s, status: 'error', errorMsg: event.message }
                    : s
                )
              )
            } else {
              setError(event.message ?? 'Pipeline fehlgeschlagen')
            }
            setRunning(false)
            break
        }
      }
    )

    setRunning(false)
  }, [taskId, currentColumn, stopBefore, effectiveStart, onComplete])

  const handleStop = async () => {
    abortRef.current = true
    try {
      await cancelPipeline(taskId)
    } catch { /* ignore */ }
  }

  return (
    <div className="border border-border rounded-xl bg-bg-surface overflow-hidden">
      <div className="flex items-center gap-3 px-4 py-3 border-b border-border">
        <Bot size={15} className="text-accent shrink-0" />
        <span className="text-sm font-semibold text-fg flex-1">Autonome Pipeline</span>

        {!running && (
          <div className="flex items-center gap-2">
            <select
              value={stopBefore}
              onChange={(e) => setStopBefore(e.target.value as TaskColumn | 'NONE')}
              className="bg-bg-elevated border border-border rounded-lg text-xs text-fg-soft px-2 py-1 focus:outline-none focus:border-accent"
            >
              {stopOptions.map((o) => (
                <option key={o.value} value={o.value}>{o.label}</option>
              ))}
            </select>
            <button
              onClick={handleStart}
              className="flex items-center gap-1.5 bg-accent hover:bg-accent-hover text-white text-xs px-3 py-1.5 rounded-lg transition-colors"
            >
              <Play size={12} />
              Starten
            </button>
          </div>
        )}

        {running && (
          <button
            onClick={handleStop}
            className="flex items-center gap-1.5 bg-red-600/20 hover:bg-red-600/30 text-red-700 text-xs px-3 py-1.5 rounded-lg transition-colors border border-red-600/30"
          >
            <Square size={12} />
            Stopp
          </button>
        )}
      </div>

      {error && (
        <div className="px-4 py-2 flex items-center gap-2 text-red-700 text-xs bg-red-100/10">
          <AlertCircle size={13} />
          {error}
        </div>
      )}

      {stages.length > 0 && (
        <div className="divide-y divide-border">
          {stages.map((stage) => {
            const colDef = KANBAN_COLUMNS.find((c) => c.id === stage.column)
            const isExpanded = expandedCol === stage.column
            return (
              <div key={stage.column}>
                <button
                  onClick={() => setExpandedCol(isExpanded ? null : stage.column)}
                  className="w-full flex items-center gap-3 px-4 py-2.5 hover:bg-bg-hover transition-colors text-left"
                >
                  <StatusIcon status={stage.status} />
                  <span className="flex-1 text-sm text-fg-soft" style={{ color: colDef?.color }}>
                    {colDef?.label ?? stage.column}
                  </span>
                  {stage.status === 'running' && (
                    <span className="text-[10px] text-fg-muted">generiert…</span>
                  )}
                  {stage.tokens && (
                    isExpanded ? <ChevronUp size={13} className="text-fg-dim" /> : <ChevronDown size={13} className="text-fg-dim" />
                  )}
                </button>
                {isExpanded && stage.tokens && (
                  <div className="px-4 pb-3">
                    <div className="bg-bg-elevated rounded-lg p-3 text-xs text-fg-muted max-h-48 overflow-y-auto whitespace-pre-wrap font-mono">
                      {stage.tokens}
                    </div>
                  </div>
                )}
                {isExpanded && stage.skipReason && (
                  <div className="px-4 pb-3 text-xs text-fg-muted italic">{stage.skipReason}</div>
                )}
                {isExpanded && stage.errorMsg && (
                  <div className="px-4 pb-3 text-xs text-red-700">{stage.errorMsg}</div>
                )}
              </div>
            )
          })}
        </div>
      )}

      {stages.length === 0 && !running && (
        <p className="px-4 py-3 text-xs text-fg-dim">
          Startet alle Agenten automatisch ab der aktuellen Spalte.
        </p>
      )}
    </div>
  )
}

function StatusIcon({ status }: { status: StageStatus }) {
  switch (status) {
    case 'running':
      return <Loader size={14} className="animate-spin text-accent shrink-0" />
    case 'done':
      return <CheckCircle2 size={14} className="text-emerald-700 shrink-0" />
    case 'skipped':
      return <SkipForward size={14} className="text-fg-muted shrink-0" />
    case 'error':
      return <AlertCircle size={14} className="text-red-700 shrink-0" />
    default:
      return <div className="w-3.5 h-3.5 rounded-full border border-border shrink-0" />
  }
}
