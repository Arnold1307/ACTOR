import { useAppStore } from '../shared/store/useAppStore'
import KanbanBoard from './KanbanBoard'

export default function Sprint() {
  const activeSprint = useAppStore((s) => s.activeSprint)
  const loadingData = useAppStore((s) => s.loadingData)

  const tasks = activeSprint?.tasks ?? []
  const endDate = activeSprint ? new Date(activeSprint.endDate) : null
  const daysLeft = endDate
    ? Math.max(0, Math.ceil((endDate.getTime() - Date.now()) / (1000 * 60 * 60 * 24)))
    : null
  const totalSP = tasks.reduce((sum, t) => sum + (t.velocity ?? 0), 0)

  return (
    <div className="flex flex-col h-full overflow-hidden">
      <div className="px-6 py-4 border-b border-border shrink-0">
        <div>
          <h1 className="text-lg font-bold text-fg">
            {activeSprint?.name ?? (loadingData ? 'Laden...' : 'Kein aktiver Sprint')}
          </h1>
          {daysLeft !== null && (
            <p className="text-sm text-fg-muted mt-0.5">
              Noch <span className="text-accent font-medium">{daysLeft} Tage</span> verbleibend
              &nbsp;&middot;&nbsp;
              <span className="text-fg-muted">{tasks.length} Tasks</span>
              {totalSP > 0 && (
                <>&nbsp;&middot;&nbsp;<span className="text-fg-muted">{totalSP} Story Points</span></>
              )}
            </p>
          )}
          {activeSprint?.goal && (
            <p className="text-xs text-fg-muted mt-0.5 italic">Ziel: {activeSprint.goal}</p>
          )}
        </div>
      </div>

      <div className="flex-1 overflow-x-auto p-6">
        <KanbanBoard />
      </div>
    </div>
  )
}
