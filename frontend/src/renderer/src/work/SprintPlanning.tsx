import { useEffect, useMemo, useState } from 'react'
import { useParams, useNavigate } from 'react-router-dom'
import { ChevronLeft, CheckSquare, Square, Sparkles, Loader } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { sprintsApi } from './sprints'
import { validateSprintDates, toLocalIsoDate } from './sprintValidation'
import { SprintPlanningData, SprintPlanSuggestion, Task, PRIORITY_BADGE } from '../shared/types'

export default function SprintPlanning() {
  const { sprintId } = useParams<{ sprintId: string }>()
  const navigate = useNavigate()
  const currentTeam = useAppStore((s) => s.currentTeam)
  const planNextSprint = useAppStore((s) => s.planNextSprint)
  const suggestSprintPlan = useAppStore((s) => s.suggestSprintPlan)
  const allSprints = useAppStore((s) => s.allSprints)

  const [planningData, setPlanningData] = useState<SprintPlanningData | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set())
  const [sprintName, setSprintName] = useState('')
  const [goal, setGoal] = useState('')
  const [startDate, setStartDate] = useState('')
  const [endDate, setEndDate] = useState('')

  // KI Sprint Planner
  const [aiCapacity, setAiCapacity] = useState(20)
  const [aiLoading, setAiLoading] = useState(false)
  const [aiSuggestion, setAiSuggestion] = useState<SprintPlanSuggestion | null>(null)

  const dateErrors = useMemo(
    () => validateSprintDates(startDate, endDate, allSprints),
    [startDate, endDate, allSprints]
  )
  const datesValid = !dateErrors.startDate && !dateErrors.endDate && !dateErrors.overlap

  useEffect(() => {
    if (!currentTeam || !sprintId) return
    setLoading(true)
    sprintsApi.getPlanningData(currentTeam.id, sprintId)
      .then((data) => {
        setPlanningData(data)
        const suggested = new Set(data.suggestedTasks.map((t) => t.id))
        setSelectedIds(suggested)
        const n = data.completedSprintName.match(/(\d+)$/)
        setSprintName(n ? `Sprint ${parseInt(n[1]) + 1}` : 'Nächster Sprint')
        const today = new Date()
        const twoWeeks = new Date(today.getTime() + 14 * 24 * 60 * 60 * 1000)
        setStartDate(toLocalIsoDate(today))
        setEndDate(toLocalIsoDate(twoWeeks))
      })
      .catch((e) => setError(e.response?.data?.message ?? 'Fehler beim Laden'))
      .finally(() => setLoading(false))
  }, [currentTeam, sprintId])

  function toggleTask(id: string) {
    setSelectedIds((prev) => {
      const next = new Set(prev)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  async function handleSubmit() {
    if (!sprintName.trim() || !startDate || !endDate || !datesValid) return
    setSubmitting(true)
    setError(null)
    try {
      await planNextSprint({
        name: sprintName.trim(),
        goal: goal.trim() || undefined,
        startDate,
        endDate,
        taskIds: Array.from(selectedIds),
      })
      navigate('/sprint')
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'Fehler beim Planen')
    } finally {
      setSubmitting(false)
    }
  }

  async function handleAiSuggest() {
    if (!currentTeam || !goal.trim()) return
    setAiLoading(true)
    setAiSuggestion(null)
    try {
      const suggestion = await suggestSprintPlan(goal.trim(), aiCapacity)
      setAiSuggestion(suggestion)
      // Auto-select suggested tasks
      setSelectedIds(new Set(suggestion.selectedTaskIds))
    } catch (e: any) {
      setError(e.response?.data?.message ?? 'KI-Fehler')
    } finally {
      setAiLoading(false)
    }
  }

  if (loading) {
    return (
      <div className="flex items-center justify-center h-full text-fg-muted text-sm">
        Lade Sprint-Daten...
      </div>
    )
  }

  if (error && !planningData) {
    return (
      <div className="flex items-center justify-center h-full text-red-700 text-sm">
        {error}
      </div>
    )
  }

  return (
    <div className="p-6 max-w-3xl mx-auto">
      <button
        onClick={() => navigate('/sprint')}
        className="flex items-center gap-1 text-sm text-fg-muted hover:text-fg mb-6"
      >
        <ChevronLeft className="w-4 h-4" />
        Zurück zum Sprint
      </button>

      <h1 className="text-xl font-bold text-fg mb-1">Sprint Planung</h1>
      {planningData && (
        <p className="text-sm text-fg-muted mb-6">
          Nach Abschluss von <span className="text-fg">{planningData.completedSprintName}</span>
        </p>
      )}

      {error && (
        <div className="bg-red-100/20 border border-red-700/40 text-red-700 text-sm rounded-lg px-4 py-3 mb-4">
          {error}
        </div>
      )}

      {planningData && (
        <>
          <TaskSelectionSection
            title="Vorgeschlagene Tasks"
            subtitle="Unfertige Tasks aus dem letzten Sprint"
            tasks={planningData.suggestedTasks}
            selectedIds={selectedIds}
            onToggle={toggleTask}
          />

          <TaskSelectionSection
            title="Backlog Tasks"
            subtitle="Weitere Tasks aus dem Backlog"
            tasks={planningData.backlogTasks}
            selectedIds={selectedIds}
            onToggle={toggleTask}
          />
        </>
      )}

      <div className="bg-bg-surface border border-border rounded-xl p-5 mt-2">
        <h2 className="text-base font-semibold text-fg mb-4">Sprint-Details</h2>
        <div className="space-y-3">
          <div>
            <label className="block text-xs text-fg-muted mb-1">Sprint-Name *</label>
            <input
              type="text"
              value={sprintName}
              onChange={(e) => setSprintName(e.target.value)}
              placeholder="Sprint 4"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
            />
          </div>
          <div>
            <label className="block text-xs text-fg-muted mb-1">Ziel (optional)</label>
            <input
              type="text"
              value={goal}
              onChange={(e) => setGoal(e.target.value)}
              placeholder="Was soll in diesem Sprint erreicht werden?"
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
            />
            {/* KI Sprint Planner */}
            <div className="mt-2 flex items-center gap-2 flex-wrap">
              <span className="text-xs text-fg-muted">Kapazität:</span>
              <input
                type="number"
                value={aiCapacity}
                onChange={(e) => setAiCapacity(Number(e.target.value))}
                min={1} max={200}
                className="w-16 bg-bg-elevated border border-border rounded px-2 py-1 text-xs text-fg-soft focus:outline-none focus:border-accent"
              />
              <span className="text-xs text-fg-muted">SP</span>
              <button
                type="button"
                onClick={handleAiSuggest}
                disabled={!goal.trim() || aiLoading}
                className="flex items-center gap-1.5 text-xs px-3 py-1.5 bg-accent/15 hover:bg-accent/30 text-accent border border-accent/30 rounded-lg transition-colors disabled:opacity-40"
              >
                {aiLoading ? <Loader size={12} className="animate-spin" /> : <Sparkles size={12} />}
                KI-Vorschlag
              </button>
            </div>
            {aiSuggestion && (
              <div className="mt-2 bg-accent/5 border border-accent/20 rounded-lg p-3 space-y-1">
                <p className="text-xs font-medium text-accent">KI-Empfehlung ({aiSuggestion.totalEstimatedPoints} SP)</p>
                <p className="text-xs text-fg-soft">{aiSuggestion.recommendation}</p>
                {aiSuggestion.warnings.length > 0 && (
                  <ul className="text-xs text-amber-700 list-disc pl-4">
                    {aiSuggestion.warnings.map((w, i) => <li key={i}>{w}</li>)}
                  </ul>
                )}
                <p className="text-[10px] text-fg-muted">{aiSuggestion.selectedTaskIds.length} Tasks automatisch ausgewählt</p>
              </div>
            )}
          </div>
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label htmlFor="sprint-start-date" className="block text-xs text-fg-muted mb-1">
                Startdatum *
              </label>
              <input
                id="sprint-start-date"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                aria-invalid={dateErrors.startDate ? true : undefined}
                aria-describedby={dateErrors.startDate ? 'sprint-start-date-error' : undefined}
                className={`w-full bg-bg-elevated border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent ${
                  dateErrors.startDate ? 'border-red-500' : 'border-border'
                }`}
              />
              {dateErrors.startDate && (
                <p id="sprint-start-date-error" role="alert" className="text-red-700 text-xs mt-1">
                  {dateErrors.startDate}
                </p>
              )}
            </div>
            <div>
              <label htmlFor="sprint-end-date" className="block text-xs text-fg-muted mb-1">
                Enddatum *
              </label>
              <input
                id="sprint-end-date"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                aria-invalid={dateErrors.endDate ? true : undefined}
                aria-describedby={dateErrors.endDate ? 'sprint-end-date-error' : undefined}
                className={`w-full bg-bg-elevated border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent ${
                  dateErrors.endDate ? 'border-red-500' : 'border-border'
                }`}
              />
              {dateErrors.endDate && (
                <p id="sprint-end-date-error" role="alert" className="text-red-700 text-xs mt-1">
                  {dateErrors.endDate}
                </p>
              )}
            </div>
          </div>
          {dateErrors.overlap && (
            <p role="alert" className="text-red-700 text-xs mt-2">
              {dateErrors.overlap}
            </p>
          )}
        </div>
      </div>

      <div className="mt-4 flex items-center justify-between">
        <p className="text-sm text-fg-muted">
          {selectedIds.size} Task{selectedIds.size !== 1 ? 's' : ''} ausgewählt
        </p>
        <button
          onClick={handleSubmit}
          disabled={submitting || !sprintName.trim() || !startDate || !endDate || !datesValid}
          className="px-5 py-2 bg-accent hover:bg-accent/80 disabled:opacity-50 text-white text-sm font-medium rounded-lg transition-colors"
        >
          {submitting ? 'Wird geplant...' : 'Nächsten Sprint planen'}
        </button>
      </div>
    </div>
  )
}

function TaskSelectionSection({
  title,
  subtitle,
  tasks,
  selectedIds,
  onToggle,
}: {
  title: string
  subtitle: string
  tasks: Task[]
  selectedIds: Set<string>
  onToggle: (id: string) => void
}) {
  if (tasks.length === 0) return null

  return (
    <div className="mb-4">
      <h2 className="text-base font-semibold text-fg mb-0.5">{title}</h2>
      <p className="text-xs text-fg-muted mb-3">{subtitle}</p>
      <div className="space-y-2">
        {tasks.map((task) => {
          const selected = selectedIds.has(task.id)
          return (
            <button
              key={task.id}
              onClick={() => onToggle(task.id)}
              className={`w-full flex items-center gap-3 p-3 rounded-lg border text-left transition-colors ${
                selected
                  ? 'border-accent/50 bg-accent/5'
                  : 'border-border bg-bg-surface hover:border-border/80'
              }`}
            >
              {selected ? (
                <CheckSquare className="w-4 h-4 text-accent shrink-0" />
              ) : (
                <Square className="w-4 h-4 text-fg-dim shrink-0" />
              )}
              <div className="flex-1 min-w-0">
                <p className="text-sm text-fg truncate">{task.title}</p>
                {task.description && (
                  <p className="text-xs text-fg-muted truncate">{task.description}</p>
                )}
              </div>
              <span className={`text-[10px] px-1.5 py-0.5 rounded font-medium shrink-0 ${PRIORITY_BADGE[task.priority]}`}>
                {task.priority}
              </span>
              <span className="text-[10px] text-fg-muted shrink-0">{task.column.replace(/_/g, ' ')}</span>
            </button>
          )
        })}
      </div>
    </div>
  )
}
