import { DATA } from '../shared/dataPalette'
import { Link } from 'react-router-dom'
import {
  Kanban, List, FileText, MessageSquare, ArrowRight, UserCheck, Eye
} from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import MonitoringWidget from '../shared/components/MonitoringWidget'
import { TaskPriority, PRIORITY_BADGE, KANBAN_COLUMNS } from '../shared/types'

function DashboardCard({
  icon: Icon,
  title,
  color,
  badge,
  children,
  to
}: {
  icon: React.ElementType
  title: string
  color: string
  badge?: number
  children: React.ReactNode
  to: string
}) {
  return (
    <div
      className="relative bg-bg-surface rounded-xl border border-border p-4 flex flex-col gap-3 hover:border-border-strong transition-colors"
    >
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <div className="w-7 h-7 rounded-lg flex items-center justify-center" style={{ backgroundColor: `${color}22` }}>
            <Icon size={15} style={{ color }} />
          </div>
          <h3 className="text-sm font-semibold text-fg">
            <Link to={to} className="rounded after:absolute after:inset-0 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-accent">{title}</Link>
          </h3>
          {badge !== undefined && badge > 0 && (
            <span className="min-w-[18px] h-[18px] px-1 rounded-full bg-red-500 text-white text-[10px] font-bold flex items-center justify-center">
              {badge > 99 ? '99+' : badge}
            </span>
          )}
        </div>
        <ArrowRight size={14} className="text-fg-muted" aria-hidden="true" />
      </div>
      {children}
    </div>
  )
}

export default function Dashboard() {
  const {
    activeSprint, backlogTasks, user, notes, setNotes,
    unreadMessageCount, documentCount
  } = useAppStore()

  const sprintTasks = activeSprint?.tasks ?? []
  const allTasks = [...sprintTasks, ...backlogTasks]
  const myTasks = allTasks.filter((t) => t.assigneeId === user?.id && t.column !== 'FINISH')
  const myWatchedTasks = allTasks.filter((t) => t.watchers?.some((w) => w.userId === user?.id) && t.column !== 'FINISH')

  return (
    <div className="p-6 space-y-6">
      {/* Header */}
      <div>
        <h1 className="text-xl font-bold text-fg">
          Guten Tag, {user?.username?.split(' ')[0] ?? user?.email?.split('@')[0]}
        </h1>
        <p className="text-sm text-fg-muted mt-0.5">
          {activeSprint ? `Aktiver Sprint: ${activeSprint.name}` : 'Kein aktiver Sprint'}
        </p>
      </div>

      {/* Top grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        {/* Meine Tasks — jede Task klickbar */}
        <DashboardCard icon={UserCheck} title="Meine Tasks" color={DATA.indigo} to="/sprint">
          <div className="space-y-1.5">
            {myTasks.slice(0, 5).map((task) => (
              <Link
                key={task.id}
                to={`/tasks/${task.id}`}
                className="relative z-10 flex items-center gap-2 text-xs hover:bg-bg-elevated rounded px-1 py-0.5 transition-colors -mx-1 focus-visible:outline-2 focus-visible:outline-accent"
              >
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-medium shrink-0 ${PRIORITY_BADGE[task.priority]}`}>
                  {task.priority.charAt(0)}
                </span>
                <span className="text-fg-soft truncate flex-1">{task.title}</span>
              </Link>
            ))}
            {myTasks.length === 0 && (
              <p className="text-xs text-fg-muted">Keine zugewiesenen Tasks. Sprint öffnen, um Aufgaben anzusehen.</p>
            )}
          </div>
          {myTasks.length > 5 && (
            <p className="text-xs text-fg-muted text-right">+{myTasks.length - 5} weitere</p>
          )}
        </DashboardCard>

        {/* Aktiver Sprint — Spalten + Task-Anzahl */}
        <DashboardCard icon={Kanban} title="Sprint" color={DATA.violet} to="/sprint">
          {activeSprint ? (
            <>
              <p className="text-xs text-fg-muted -mt-1 truncate">{activeSprint.name}</p>
              <div className="space-y-1">
                {KANBAN_COLUMNS.map((col) => {
                  const count = sprintTasks.filter((t) => t.column === col.id).length
                  return (
                    <div key={col.id} className="flex items-center gap-2 text-xs">
                      <span className="w-1.5 h-1.5 rounded-full shrink-0" style={{ backgroundColor: col.color }} />
                      <span className="text-fg-muted flex-1 truncate">{col.label}</span>
                      <span className="font-semibold tabular-nums" style={{ color: count > 0 ? col.color : DATA.ink }}>
                        {count}
                      </span>
                    </div>
                  )
                })}
              </div>
            </>
          ) : (
            <p className="text-xs text-fg-muted italic">Kein aktiver Sprint.</p>
          )}
        </DashboardCard>

        {/* Backlog */}
        <DashboardCard icon={List} title="Backlog" color={DATA.blue} to="/backlog">
          <div className="flex items-center justify-between">
            <span className="text-3xl font-bold text-fg">{backlogTasks.length}</span>
            <span className="text-sm text-fg-muted">offene Tasks</span>
          </div>
          <div className="grid grid-cols-2 gap-1 text-xs">
            {(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as TaskPriority[]).map((p) => {
              const count = backlogTasks.filter((t) => t.priority === p).length
              return (
                <div key={p} className={`flex items-center gap-1.5 px-2 py-1 rounded ${PRIORITY_BADGE[p]}`}>
                  <span className="capitalize">{p.toLowerCase()}</span>
                  <span className="font-semibold ml-auto">{count}</span>
                </div>
              )
            })}
          </div>
        </DashboardCard>

        {/* Doku — Quellenanzahl */}
        <DashboardCard icon={FileText} title="Doku" color={DATA.green} to="/documentation">
          <div className="flex items-center justify-between">
            <span className="text-3xl font-bold text-fg">{documentCount}</span>
            <span className="text-sm text-fg-muted">{documentCount === 1 ? 'Quelle' : 'Quellen'}</span>
          </div>
          {documentCount === 0 ? (
            <p className="text-xs text-fg-muted italic">Noch keine Dokumentation.</p>
          ) : (
            <p className="text-xs text-fg-muted">Dokumentation öffnen →</p>
          )}
        </DashboardCard>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
        {/* Nachrichten — mit Ungelesen-Badge */}
        <DashboardCard
          icon={MessageSquare}
          title="Nachrichten"
          color={DATA.pink}
          badge={unreadMessageCount}
          to="/messages"
        >
          {unreadMessageCount > 0 ? (
            <p className="text-sm text-fg-soft font-medium">
              {unreadMessageCount} ungelesene {unreadMessageCount === 1 ? 'Nachricht' : 'Nachrichten'}
            </p>
          ) : (
            <p className="text-xs text-fg-muted italic">Keine neuen Nachrichten.</p>
          )}
          <p className="text-xs text-fg-dim">Zum Team-Chat →</p>
        </DashboardCard>

        {/* Meine Beobachtungen */}
        <DashboardCard icon={Eye} title="Meine Beobachtungen" color={DATA.amber} badge={myWatchedTasks.length} to="/sprint">
          <div className="space-y-1.5">
            {myWatchedTasks.slice(0, 4).map((task) => (
              <Link
                key={task.id}
                to={`/tasks/${task.id}`}
                className="relative z-10 flex items-center gap-2 text-xs hover:bg-bg-elevated rounded px-1 py-0.5 transition-colors -mx-1 focus-visible:outline-2 focus-visible:outline-accent"
              >
                <span className={`px-1.5 py-0.5 rounded text-[10px] font-medium shrink-0 ${PRIORITY_BADGE[task.priority]}`}>
                  {task.priority.charAt(0)}
                </span>
                <span className="text-fg-soft truncate flex-1">{task.title}</span>
              </Link>
            ))}
            {myWatchedTasks.length === 0 && (
              <p className="text-xs text-fg-muted italic">Keine beobachteten Tasks.</p>
            )}
          </div>
          {myWatchedTasks.length > 4 && (
            <p className="text-xs text-fg-muted text-right">+{myWatchedTasks.length - 4} weitere</p>
          )}
        </DashboardCard>

        {/* Notizen */}
        <div className="bg-bg-surface rounded-xl border border-border p-4">
          <label htmlFor="dashboard-notes" className="block text-sm font-semibold text-fg mb-3">Notizen</label>
          <textarea
            id="dashboard-notes"
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Persönliche Notizen..."
            className="w-full h-24 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent transition-colors resize-none"
          />
        </div>
      </div>

      {/* Monitoring */}
      <div>
        <MonitoringWidget />
      </div>
    </div>
  )
}
