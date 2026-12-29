import { useParams, useNavigate } from 'react-router-dom'
import { ArrowLeft, Bot, Trash2, Loader, MessageSquare, User, Eye, Plus, X, FileText, Play, CheckCircle2, Sparkles } from 'lucide-react'
import { useState, useRef, useEffect } from 'react'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { useAppStore } from '../shared/store/useAppStore'
import {
  Task, TaskAgentResult, KANBAN_COLUMNS, SPRINT_COLUMNS, PRIORITY_BADGE, TaskPriority, TaskColumn, TeamDocument
} from '../shared/types'
import { streamAgentMessage, tasksApi } from './tasks'
import AgentResultBlock from './AgentResultBlock'
import PipelineProgress from './PipelineProgress'

const PRIORITY_OPTIONS: TaskPriority[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL']

function findTaskEverywhere(activeSprint: { tasks: Task[] } | null, allSprints: { tasks: Task[] }[], backlog: Task[], id: string): Task | undefined {
  const sprintTask = (activeSprint?.tasks ?? []).find((t) => t.id === id)
  if (sprintTask) return sprintTask
  for (const s of allSprints) {
    const t = s.tasks.find((t) => t.id === id)
    if (t) return t
  }
  return backlog.find((t) => t.id === id)
}

export default function TaskDetail() {
  const { taskId } = useParams<{ taskId: string }>()
  const navigate = useNavigate()

  const activeSprint   = useAppStore((s) => s.activeSprint)
  const allSprints     = useAppStore((s) => s.allSprints)
  const backlogTasks   = useAppStore((s) => s.backlogTasks)
  const teamMembers    = useAppStore((s) => s.teamMembers)
  const documents      = useAppStore((s) => s.documents)
  const user           = useAppStore((s) => s.user)
  const currentTeam = useAppStore((s) => s.currentTeam)
  const {
    updateTask, deleteTask, addComment,
    assignTask, unassignTask, addWatcher, removeWatcher,
    triggerCoderAction,
  } = useAppStore()

  const task = taskId ? findTaskEverywhere(activeSprint, allSprints, backlogTasks, taskId) : undefined

  const [commentInput, setCommentInput]   = useState('')
  const [agentInput, setAgentInput]       = useState('')
  const [showWatcherSelect, setShowWatcherSelect] = useState(false)
  const [streamingText, setStreamingText] = useState<string | null>(null)
  const [streamError, setStreamError]     = useState<string | null>(null)
  const [generatingTitle, setGeneratingTitle] = useState(false)
  const [mentionQuery, setMentionQuery]   = useState('')
  const [showMention, setShowMention]     = useState(false)
  const [mentionedDocIds, setMentionedDocIds] = useState<Set<string>>(new Set())
  const [latestAgentResult, setLatestAgentResult] = useState<TaskAgentResult | undefined>()
  const mentionRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    function handleClickOutside(e: MouseEvent) {
      if (mentionRef.current && !mentionRef.current.contains(e.target as Node)) {
        setShowMention(false)
      }
    }
    document.addEventListener('mousedown', handleClickOutside)
    return () => document.removeEventListener('mousedown', handleClickOutside)
  }, [])

  if (!task) {
    return (
      <div className="p-6 flex items-center justify-center h-full">
        <div className="text-center">
          <p className="text-fg-muted mb-4">Task nicht gefunden.</p>
          <button onClick={() => navigate(-1)} className="text-accent hover:underline text-sm">Zurück</button>
        </div>
      </div>
    )
  }

  const isBacklogTask = !!task.backlogId && !task.sprintId
  const isInActiveSprint = !!task.sprintId && task.sprintId !== activeSprint?.id
  const col = KANBAN_COLUMNS.find((c) => c.id === task.column)
  const isFinished = task.column === 'FINISH'
  const watcherIds = new Set((task.watchers ?? []).map((w) => w.userId))
  const addableWatchers = teamMembers.filter((m) => !watcherIds.has(m.id))

  const filteredDocs = documents
    .filter((d) => !mentionQuery || d.title.toLowerCase().includes(mentionQuery.toLowerCase()))
    .slice(0, 6)

  function handleAgentInputChange(value: string) {
    setAgentInput(value)
    const parts = value.split(/\s+/)
    const last = parts[parts.length - 1]
    if (last.startsWith('@')) {
      setMentionQuery(last.slice(1))
      setShowMention(true)
    } else {
      setShowMention(false)
      setMentionQuery('')
    }
  }

  function selectMention(doc: TeamDocument) {
    const parts = agentInput.split(/\s+/)
    parts[parts.length - 1] = `@${doc.title}`
    setAgentInput(parts.join(' ') + ' ')
    setMentionedDocIds((prev) => new Set([...prev, doc.id]))
    setShowMention(false)
    setMentionQuery('')
  }

  async function handleDeleteTask() {
    if (!task) return
    if (!window.confirm('Task wirklich löschen?')) return
    await deleteTask(task.id)
    navigate(-1)
  }

  async function handleSendComment(e: React.FormEvent) {
    e.preventDefault()
    if (!task) return
    if (!commentInput.trim()) return
    await addComment(task.id, commentInput)
    setCommentInput('')
  }

  async function handleRunAgent() {
    if (!task || streamingText !== null) return
    setStreamError(null)
    const msg = agentInput.trim()
    const docIds = mentionedDocIds.size > 0 ? Array.from(mentionedDocIds) : undefined
    setAgentInput('')
    setMentionedDocIds(new Set())

    if (task.column === 'CODER') {
      setStreamingText('')
      try {
        const projectPath = user && currentTeam
          ? (await window.electron.getLocalProjectPath(user.id, currentTeam.id)) ?? ''
          : ''
        await triggerCoderAction(task.id, projectPath, {
          message: msg || undefined,
          documentIds: docIds,
        })
        const agentResult = await tasksApi.getAgentResult(task.id, 'CODER')
        if (agentResult) setLatestAgentResult(agentResult)
      } catch (err: any) {
        setStreamError(err.message ?? 'Coder-Aktion fehlgeschlagen')
      } finally {
        setStreamingText(null)
      }
      return
    }

    setStreamingText('')
    await streamAgentMessage(
      task.id,
      { userMessage: msg || undefined, documentIds: docIds },
      (fullText) => setStreamingText(fullText),
      (agentResult) => {
        setLatestAgentResult(agentResult)
        setStreamingText(null)
      },
      (errMsg) => {
        setStreamError(errMsg)
        setStreamingText(null)
      }
    )
  }

  return (
    <div className="flex flex-col h-full overflow-hidden">
      {/* Header */}
      <div className="px-6 py-4 border-b border-border shrink-0 flex items-center gap-3">
        <button
          onClick={() => navigate(-1)}
          className="p-1.5 rounded-lg hover:bg-bg-hover transition-colors text-fg-muted hover:text-fg"
        >
          <ArrowLeft size={16} />
        </button>
        <div className="flex-1 min-w-0">
          <h1 className="text-base font-semibold text-fg truncate">{task.title}</h1>
          <div className="flex items-center gap-2 mt-0.5 flex-wrap">
            <span className={`px-1.5 py-0.5 rounded text-[10px] font-medium ${PRIORITY_BADGE[task.priority]}`}>
              {task.priority}
            </span>
            {col && (
              <span className="text-xs font-medium" style={{ color: col.color }}>
                {col.label}
              </span>
            )}
            {task.assigneeUsername && (
              <span className="text-xs text-fg-muted">· {task.assigneeUsername}</span>
            )}
            {isFinished && (
              <span className="flex items-center gap-1 text-xs text-emerald-700">
                <CheckCircle2 size={12} />
                Abgeschlossen
              </span>
            )}
          </div>
        </div>
        <button
          onClick={handleDeleteTask}
          className="p-1.5 rounded-lg hover:bg-red-100/30 text-fg-muted hover:text-red-700 transition-colors"
        >
          <Trash2 size={15} />
        </button>
      </div>

      <div className="flex-1 overflow-y-auto p-6 space-y-6">

        {/* Edit form */}
        <div className="bg-bg-surface rounded-xl border border-border p-4 space-y-4">
          <div>
            <div className="flex items-center justify-between mb-1">
              <label className="text-xs font-medium text-fg-muted">Titel</label>
              <button
                type="button"
                disabled={!task.description?.trim() || generatingTitle}
                onClick={async () => {
                  if (!task.description?.trim() || generatingTitle) return
                  setGeneratingTitle(true)
                  try {
                    const generated = await tasksApi.generateTitle(task.description)
                    await updateTask(task.id, { title: generated })
                  } finally {
                    setGeneratingTitle(false)
                  }
                }}
                className="flex items-center gap-1 text-[11px] text-accent hover:text-accent-hover disabled:opacity-40 disabled:cursor-not-allowed transition-colors"
              >
                {generatingTitle ? <Loader size={11} className="animate-spin" /> : <Sparkles size={11} />}
                KI generieren
              </button>
            </div>
            <input
              defaultValue={task.title}
              onBlur={(e) => e.target.value !== task.title && updateTask(task.id, { title: e.target.value })}
              maxLength={50}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">Beschreibung</label>
            <textarea
              defaultValue={task.description ?? ''}
              onBlur={(e) =>
                e.target.value !== (task.description ?? '') &&
                updateTask(task.id, { description: e.target.value })
              }
              rows={4}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent resize-none"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-medium text-fg-muted mb-1">Priorität</label>
              <select
                value={task.priority}
                onChange={(e) => updateTask(task.id, { priority: e.target.value as TaskPriority })}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent"
              >
                {PRIORITY_OPTIONS.map((p) => (
                  <option key={p} value={p}>{p.charAt(0) + p.slice(1).toLowerCase()}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="block text-xs font-medium text-fg-muted mb-1">Spalte</label>
              <select
                value={task.column}
                onChange={(e) => updateTask(task.id, { column: e.target.value as TaskColumn })}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent"
                style={{ color: col?.color }}
              >
                {(isBacklogTask || isInActiveSprint ? KANBAN_COLUMNS : SPRINT_COLUMNS).map((c) => (
                  <option key={c.id} value={c.id} style={{ color: c.color }}>{c.label}</option>
                ))}
              </select>
            </div>
          </div>

          {/* Velocity */}
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">Story Points</label>
            <div className="flex gap-1.5">
              {([1, 2, 4, 8] as const).map((v) => (
                <button
                  key={v}
                  type="button"
                  onClick={() => updateTask(task.id, { velocity: task.velocity === v ? undefined : v })}
                  className={`w-8 h-8 rounded text-xs font-medium border transition-colors ${
                    task.velocity === v
                      ? 'border-accent bg-accent/15 text-accent'
                      : 'border-border text-fg-muted hover:text-fg-soft hover:border-border-strong'
                  }`}
                >
                  {v}
                </button>
              ))}
              {task.velocity && (
                <span className="self-center text-xs text-fg-muted ml-1">{task.velocity} SP</span>
              )}
            </div>
          </div>
        </div>

        {/* Referenced document */}
        <div className="bg-bg-surface rounded-xl border border-border p-4">
          <label className="block text-xs font-medium text-fg-muted mb-2">Referenz-Dokument</label>
          {task.documentId && task.documentTitle ? (
            <div className="flex items-center gap-2">
              <button
                onClick={() => navigate('/documentation', { state: { documentId: task.documentId } })}
                className="flex items-center gap-2 text-sm text-accent hover:text-accent-hover transition-colors group flex-1 min-w-0"
              >
                <FileText size={14} className="shrink-0" />
                <span className="group-hover:underline truncate">{task.documentTitle}</span>
              </button>
              <button
                onClick={() => updateTask(task.id, { clearDocument: true })}
                className="text-fg-muted hover:text-red-700 transition-colors shrink-0"
                title="Dokument entfernen"
              >
                <X size={13} />
              </button>
            </div>
          ) : (
            <select
              value=""
              onChange={(e) => { if (e.target.value) updateTask(task.id, { documentId: e.target.value }) }}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-muted focus:outline-none focus:border-accent"
            >
              <option value="">– Kein Dokument –</option>
              {documents.map((d) => (
                <option key={d.id} value={d.id}>{d.title}</option>
              ))}
            </select>
          )}
        </div>

        {/* People: Bearbeiter + Beobachter */}
        <div className="bg-bg-surface rounded-xl border border-border p-4 space-y-4">
          <h3 className="text-sm font-semibold text-fg">Personen</h3>

          {/* Bearbeiter (Assignee) */}
          <div>
            <label className="flex items-center gap-1.5 text-xs font-medium text-fg-muted mb-2">
              <User size={12} />
              Bearbeiter
            </label>
            <select
              value={task.assigneeId ?? ''}
              onChange={(e) =>
                e.target.value ? assignTask(task.id, e.target.value) : unassignTask(task.id)
              }
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent"
            >
              <option value="">– Niemand –</option>
              {teamMembers.map((m) => (
                <option key={m.id} value={m.id}>{m.username}</option>
              ))}
            </select>
            {!task.assigneeId && user && (
              <button
                onClick={() => assignTask(task.id, user.id)}
                className="mt-1.5 text-xs text-accent hover:text-accent-hover transition-colors"
              >
                Mir zuweisen
              </button>
            )}
          </div>

          {/* Beobachter (Watchers) */}
          <div>
            <label className="flex items-center gap-1.5 text-xs font-medium text-fg-muted mb-2">
              <Eye size={12} />
              Beobachter
              <span className="text-fg-dim">({(task.watchers ?? []).length})</span>
            </label>

            <div className="flex flex-wrap gap-1.5 min-h-[28px]">
              {(task.watchers ?? []).map((w) => (
                <span
                  key={w.userId}
                  className="flex items-center gap-1 px-2 py-0.5 bg-bg-elevated border border-border rounded-full text-xs text-fg-soft"
                >
                  {w.username}
                  <button
                    onClick={() => removeWatcher(task.id, w.userId)}
                    className="text-fg-muted hover:text-red-700 transition-colors ml-0.5"
                  >
                    <X size={10} />
                  </button>
                </span>
              ))}

              {!showWatcherSelect && addableWatchers.length > 0 && (
                <button
                  onClick={() => setShowWatcherSelect(true)}
                  className="flex items-center gap-1 px-2 py-0.5 border border-dashed border-border rounded-full text-xs text-fg-muted hover:text-fg-soft hover:border-border-strong transition-colors"
                >
                  <Plus size={10} />
                  Hinzufügen
                </button>
              )}
            </div>

            {showWatcherSelect && (
              <div className="mt-2 flex gap-2">
                <select
                  autoFocus
                  defaultValue=""
                  onChange={(e) => {
                    if (e.target.value) {
                      addWatcher(task.id, e.target.value)
                      setShowWatcherSelect(false)
                    }
                  }}
                  className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-1.5 text-sm text-fg-soft focus:outline-none focus:border-accent"
                >
                  <option value="" disabled>Mitglied auswählen...</option>
                  {addableWatchers.map((m) => (
                    <option key={m.id} value={m.id}>{m.username}</option>
                  ))}
                </select>
                <button
                  onClick={() => setShowWatcherSelect(false)}
                  className="text-fg-muted hover:text-fg-soft px-2 transition-colors"
                >
                  <X size={14} />
                </button>
              </div>
            )}
          </div>
        </div>

        {/* Agent Result Block */}
        {task.column !== 'FINISH' && (
          <AgentResultBlock
            taskId={task.id}
            column={task.column}
            latestResult={latestAgentResult}
          />
        )}

        {/* KI-Aktionen */}
        {isFinished ? (
          <div className="bg-bg-surface rounded-xl border border-emerald-700/30 p-4">
            <div className="flex items-center gap-3">
              <div className="w-8 h-8 rounded-lg bg-emerald-100/20 flex items-center justify-center shrink-0">
                <CheckCircle2 size={15} className="text-emerald-700" />
              </div>
              <div>
                <p className="text-sm font-medium text-fg">Task abgeschlossen</p>
                <p className="text-xs text-fg-muted">Keine weiteren KI-Aktionen verfügbar</p>
              </div>
            </div>
          </div>
        ) : (
          <div className="bg-bg-surface rounded-xl border border-border overflow-hidden">
            <div
              className="flex items-center gap-3 p-4"
              style={{ backgroundColor: col ? `${col.color}10` : undefined }}
            >
              <div
                className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0"
                style={{ backgroundColor: col ? `${col.color}22` : undefined }}
              >
                <Bot size={15} style={{ color: col?.color }} />
              </div>
              <div className="flex-1 min-w-0">
                <p className="text-sm font-medium text-fg">
                  {col ? `${col.label} Agent` : 'Agent'}
                </p>
                <p className="text-xs text-fg-muted">LLM-Aufruf mit Task-Beschreibung + RAG-Kontext</p>
              </div>
            </div>

            <div className="p-4 space-y-3 bg-bg-elevated/30">
              <div className="relative" ref={mentionRef}>
                <input
                  value={agentInput}
                  onChange={(e) => handleAgentInputChange(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Escape') { setShowMention(false); return }
                    if (e.key === 'Enter' && !e.shiftKey && streamingText === null && !showMention) handleRunAgent()
                  }}
                  placeholder="Optionale Nachricht… @Dokument einfügen"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
                />
                {showMention && filteredDocs.length > 0 && (
                  <div className="absolute left-0 right-0 bottom-full mb-1 bg-bg-surface border border-border rounded-lg shadow-xl overflow-hidden z-10">
                    {filteredDocs.map((doc) => (
                      <button
                        key={doc.id}
                        onMouseDown={(e) => { e.preventDefault(); selectMention(doc) }}
                        className="w-full flex items-center gap-2 px-3 py-2 text-sm text-fg-soft hover:bg-bg-elevated text-left transition-colors"
                      >
                        <FileText size={13} className="text-fg-muted shrink-0" />
                        <span className="truncate">{doc.title}</span>
                      </button>
                    ))}
                  </div>
                )}
              </div>

              {mentionedDocIds.size > 0 && (
                <div className="flex flex-wrap gap-1">
                  {Array.from(mentionedDocIds).map((id) => {
                    const doc = documents.find((d) => d.id === id)
                    return doc ? (
                      <span key={id} className="flex items-center gap-1 text-[10px] bg-accent/10 text-accent border border-accent/20 rounded-full px-2 py-0.5">
                        <FileText size={9} />
                        {doc.title}
                        <button
                          onClick={() => setMentionedDocIds((prev) => { const s = new Set(prev); s.delete(id); return s })}
                          className="ml-0.5 hover:text-red-700"
                        >
                          <X size={9} />
                        </button>
                      </span>
                    ) : null
                  })}
                </div>
              )}

              <button
                onClick={handleRunAgent}
                disabled={streamingText !== null}
                className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 rounded-lg transition-colors disabled:opacity-50"
                style={{ backgroundColor: col ? `${col.color}22` : undefined, color: col?.color }}
              >
                {streamingText !== null ? <Loader size={13} className="animate-spin" /> : <Play size={13} />}
                {streamingText !== null ? 'Läuft...' : 'Agent ausführen'}
              </button>

              {streamError && (
                <p className="text-[11px] text-red-700">{streamError}</p>
              )}

              {streamingText !== null && (
                <div className="bg-bg-elevated rounded-lg p-3 border border-border/50 space-y-1">
                  <div className="flex items-center gap-1.5 text-[10px] text-accent">
                    <Loader size={9} className="animate-spin" />
                    {streamingText ? 'schreibt…' : 'Denkt nach…'}
                  </div>
                  {streamingText && (
                    <p className="text-xs text-fg-muted whitespace-pre-wrap leading-relaxed">
                      {streamingText}
                      <span className="inline-block w-[2px] h-[11px] bg-accent/70 ml-0.5 align-text-bottom animate-pulse" />
                    </p>
                  )}
                </div>
              )}
            </div>
          </div>
        )}

        {/* Autonomous Pipeline */}
        {!isFinished && (
          <PipelineProgress
            taskId={task.id}
            currentColumn={task.column}
            onComplete={() => {
              // Task column will have been updated by pipeline — reload from store
              // The user can navigate back and re-enter to see updated state
            }}
          />
        )}

        {/* Comments */}
        <div className="bg-bg-surface rounded-xl border border-border p-4 space-y-3">
          <h3 className="text-sm font-semibold text-fg flex items-center gap-2">
            <MessageSquare size={14} className="text-fg-muted" />
            Kommentare ({task.comments.length})
          </h3>

          <div className="space-y-2 max-h-72 overflow-y-auto">
            {task.comments.length === 0 && streamingText === null && (
              <p className="text-xs text-fg-muted italic">Noch keine Kommentare.</p>
            )}
            {[...task.comments]
              .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
              .map((c) => (
              <div key={c.id} className="flex gap-2.5">
                <div className={`w-6 h-6 rounded-full flex items-center justify-center shrink-0 text-[10px] font-bold
                  ${c.authorType === 'AGENT' ? 'bg-purple-100/50 text-purple-700' : 'bg-bg-elevated text-fg-muted'}`}>
                  {c.authorType === 'AGENT' ? <Bot size={11} /> : <User size={11} />}
                </div>
                <div className="flex-1 min-w-0">
                  <div className="flex items-center gap-2 mb-0.5">
                    <span className="text-xs font-medium text-fg-soft">
                      {c.authorType === 'AGENT' ? (c.agentName ?? 'Agent') : (c.authorUsername ?? 'User')}
                    </span>
                    <span className="text-[10px] text-fg-dim">
                      {new Date(c.createdAt).toLocaleString('de-DE')}
                    </span>
                  </div>
                  <div className="text-xs text-fg-muted prose prose-invert prose-sm max-w-none
                    [&_h1]:text-sm [&_h1]:font-bold [&_h1]:text-fg [&_h1]:mt-1 [&_h1]:mb-0.5 [&_h1]:border-b [&_h1]:border-border [&_h1]:pb-0.5
                    [&_h2]:text-xs [&_h2]:font-semibold [&_h2]:text-fg-soft [&_h2]:mt-1 [&_h2]:mb-0.5
                    [&_h3]:text-xs [&_h3]:font-medium [&_h3]:text-fg-soft [&_h3]:mt-1 [&_h3]:mb-0.5
                    [&_p]:my-0.5 [&_p]:leading-relaxed
                    [&_ul]:my-0.5 [&_ul]:pl-4 [&_ul]:list-disc
                    [&_ol]:my-0.5 [&_ol]:pl-4 [&_ol]:list-decimal
                    [&_li]:my-0
                    [&_code]:bg-bg-elevated [&_code]:text-accent [&_code]:px-1 [&_code]:rounded [&_code]:text-[10px]
                    [&_pre]:bg-bg-elevated [&_pre]:p-2 [&_pre]:rounded [&_pre]:overflow-x-auto [&_pre]:my-1
                    [&_pre_code]:bg-transparent [&_pre_code]:p-0
                    [&_blockquote]:border-l-2 [&_blockquote]:border-accent [&_blockquote]:pl-2 [&_blockquote]:text-fg-muted [&_blockquote]:my-1
                    [&_table]:border-collapse [&_table]:w-full [&_table]:my-1 [&_table]:text-[10px]
                    [&_th]:border [&_th]:border-border [&_th]:px-2 [&_th]:py-1 [&_th]:bg-bg-elevated [&_th]:text-fg-soft [&_th]:font-semibold [&_th]:text-left
                    [&_td]:border [&_td]:border-border [&_td]:px-2 [&_td]:py-1
                    [&_a]:text-accent [&_a]:underline
                    [&_strong]:text-fg [&_em]:text-fg-soft">
                    <ReactMarkdown remarkPlugins={[remarkGfm]}>{c.content}</ReactMarkdown>
                  </div>
                </div>
              </div>
            ))}


          </div>

          <form onSubmit={handleSendComment} className="flex gap-2">
            <input
              value={commentInput}
              onChange={(e) => setCommentInput(e.target.value)}
              placeholder="Kommentar schreiben..."
              className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
            />
            <button
              type="submit"
              disabled={!commentInput.trim()}
              className="bg-bg-elevated border border-border hover:border-accent disabled:opacity-40 text-fg-soft text-sm px-3 py-2 rounded-lg transition-colors"
            >
              Senden
            </button>
          </form>
        </div>

        <p className="text-xs text-fg-dim text-right">
          Erstellt: {new Date(task.createdAt).toLocaleString('de-DE')} · Aktualisiert: {new Date(task.updatedAt).toLocaleString('de-DE')}
        </p>
      </div>
    </div>
  )
}
