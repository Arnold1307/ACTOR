import { useState, useRef, useEffect } from 'react'
import { X, Bot, User as UserIcon, Play, Loader, FileText, Eye, CheckCircle2, Sparkles, Clock, GitPullRequest, Square, Pin, ArrowUpRight } from 'lucide-react'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { useNavigate } from 'react-router-dom'
import { Task, TaskAgentResult, TaskPriority, TaskColumn, SPRINT_COLUMNS, PRIORITY_TEXT, TeamDocument, TaskTimeEntry } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import { streamAgentMessage, tasksApi } from './tasks'
import { timeTrackingApi, formatDuration } from './timetracking'
import { memoryApi } from './memory'
import AgentResultBlock from './AgentResultBlock'
import PipelineProgress from './PipelineProgress'

interface Props {
  task: Task
  onClose: () => void
}

const PRIORITY_OPTIONS: TaskPriority[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL']

export default function TicketDetail({ task, onClose }: Props) {
  const navigate = useNavigate()
  const { updateTask, moveTask, addComment, assignTask, unassignTask, addWatcher, removeWatcher, teamMembers, user, documents, activeSprint, currentTeam, triggerCoderAction } = useAppStore()
  const [comment, setComment] = useState('')
  const [userMessage, setUserMessage] = useState('')
  const [showWatcherSelect, setShowWatcherSelect] = useState(false)
  const [latestAgentResult, setLatestAgentResult] = useState<TaskAgentResult | undefined>()
  const [mentionQuery, setMentionQuery] = useState('')
  const [showMention, setShowMention] = useState(false)
  const [mentionedDocIds, setMentionedDocIds] = useState<Set<string>>(new Set())
  const [streamingText, setStreamingText] = useState<string | null>(null)
  const [streamError, setStreamError] = useState<string | null>(null)
  const [generatingTitle, setGeneratingTitle] = useState(false)
  // Timer state
  const [activeEntry, setActiveEntry] = useState<TaskTimeEntry | null>(null)
  const [elapsed, setElapsed] = useState(0)
  const [timerLoading, setTimerLoading] = useState(false)
  // Memory state
  const [showMerkenPanel, setShowMerkenPanel] = useState(false)
  const [merkenSummary, setMerkenSummary] = useState('')
  const [merkenSaving, setMerkenSaving] = useState(false)
  const [merkenDone, setMerkenDone] = useState(false)
  // Code Review state
  const [showReviewPanel, setShowReviewPanel] = useState(false)
  const [reviewPrUrl, setReviewPrUrl] = useState('')
  const [reviewLoading, setReviewLoading] = useState(false)
  const bodyRef = useRef<HTMLDivElement>(null)
  const mentionRef = useRef<HTMLDivElement>(null)

  const columnDef = SPRINT_COLUMNS.find((c) => c.id === task.column) ?? SPRINT_COLUMNS[0]

  // Load active timer on mount
  useEffect(() => {
    timeTrackingApi.getActive(task.id).then((entry) => {
      if (entry) {
        setActiveEntry(entry)
        setElapsed(entry.durationSeconds)
      }
    })
  }, [task.id])

  // Tick elapsed time while timer is running
  useEffect(() => {
    if (!activeEntry) return
    const interval = setInterval(() => setElapsed((s) => s + 1), 1000)
    return () => clearInterval(interval)
  }, [activeEntry])

  async function handleStartTimer() {
    setTimerLoading(true)
    try {
      const entry = await timeTrackingApi.start(task.id)
      setActiveEntry(entry)
      setElapsed(0)
    } finally {
      setTimerLoading(false)
    }
  }

  async function handleStopTimer() {
    if (!activeEntry) return
    setTimerLoading(true)
    try {
      await timeTrackingApi.stop(task.id, activeEntry.id)
      setActiveEntry(null)
    } finally {
      setTimerLoading(false)
    }
  }

  async function handleSaveMerken() {
    if (!merkenSummary.trim() || !currentTeam) return
    setMerkenSaving(true)
    try {
      const agentRole = task.column !== 'FINISH' ? task.column : 'FINISH'
      await memoryApi.save(currentTeam.id, agentRole as any, merkenSummary.trim(), task.id)
      setMerkenDone(true)
      setTimeout(() => { setShowMerkenPanel(false); setMerkenSummary(''); setMerkenDone(false) }, 1500)
    } finally {
      setMerkenSaving(false)
    }
  }

  async function handleRunReview() {
    if (!reviewPrUrl.trim()) return
    setReviewLoading(true)
    try {
      const result = await tasksApi.reviewPr(task.id, reviewPrUrl.trim())
      setLatestAgentResult(result)
      setShowReviewPanel(false)
    } catch (err: any) {
      setStreamError(err.message ?? 'Code Review fehlgeschlagen')
    } finally {
      setReviewLoading(false)
    }
  }

  const filteredDocs = documents
    .filter((d) => !mentionQuery || d.title.toLowerCase().includes(mentionQuery.toLowerCase()))
    .slice(0, 6)

  useEffect(() => {
    function handleClickOutside(e: MouseEvent) {
      if (mentionRef.current && !mentionRef.current.contains(e.target as Node)) {
        setShowMention(false)
      }
    }
    document.addEventListener('mousedown', handleClickOutside)
    return () => document.removeEventListener('mousedown', handleClickOutside)
  }, [])

  function handleMessageChange(value: string) {
    setUserMessage(value)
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
    const parts = userMessage.split(/\s+/)
    parts[parts.length - 1] = `@${doc.title}`
    setUserMessage(parts.join(' ') + ' ')
    setMentionedDocIds((prev) => new Set([...prev, doc.id]))
    setShowMention(false)
    setMentionQuery('')
  }

  async function handleAddComment() {
    if (!comment.trim()) return
    await addComment(task.id, comment.trim())
    setComment('')
  }

  async function handleRunAgent() {
    if (streamingText !== null) return
    setStreamError(null)
    const msg = userMessage.trim()
    const docIds = mentionedDocIds.size > 0 ? Array.from(mentionedDocIds) : undefined
    setUserMessage('')
    setMentionedDocIds(new Set())
    setTimeout(() => {
      if (bodyRef.current) bodyRef.current.scrollTop = bodyRef.current.scrollHeight
    }, 30)

    if (task.column === 'CODER') {
      setStreamingText('')
      try {
        const projectPath = user && currentTeam
          ? (await window.electron.getLocalProjectPath(user.id, currentTeam.id)) ?? ''
          : ''
        await triggerCoderAction(task.id, projectPath, { message: msg || undefined, documentIds: docIds })
        const agentResult = await tasksApi.getAgentResult(task.id, 'CODER')
        if (agentResult) setLatestAgentResult(agentResult)
      } catch (err: any) {
        const errMsg = err.message ?? 'Coder-Aktion fehlgeschlagen'
        console.error('[CoderAgent] Aktion fehlgeschlagen:', err)
        setStreamError(errMsg)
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
        setTimeout(() => {
          if (bodyRef.current) bodyRef.current.scrollTop = bodyRef.current.scrollHeight
        }, 50)
      },
      (errMsg) => {
        setStreamError(errMsg)
        setStreamingText(null)
      }
    )
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm">
      <div className="bg-bg-surface rounded-2xl border border-border w-full max-w-2xl max-h-[88vh] flex flex-col shadow-2xl">
        {/* Header */}
        <div className="flex items-start gap-3 p-5 border-b border-border">
          <div className="flex-1 min-w-0">
            <div className="flex items-center gap-2">
              <input
                className="flex-1 bg-transparent text-lg font-semibold text-fg focus:outline-none min-w-0"
                value={task.title}
                onChange={(e) => updateTask(task.id, { title: e.target.value })}
                maxLength={50}
              />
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
                title="Titel mit KI generieren"
                className="shrink-0 p-1 text-fg-muted hover:text-accent disabled:opacity-30 disabled:cursor-not-allowed transition-colors"
              >
                {generatingTitle ? <Loader size={14} className="animate-spin" /> : <Sparkles size={14} />}
              </button>
            </div>
            <div className="flex items-center gap-3 mt-2 flex-wrap">
              <select
                value={task.priority}
                onChange={(e) => updateTask(task.id, { priority: e.target.value as TaskPriority })}
                className={`bg-bg-elevated border border-border rounded px-2 py-1 text-xs font-medium focus:outline-none ${PRIORITY_TEXT[task.priority]}`}
              >
                {PRIORITY_OPTIONS.map((p) => (
                  <option key={p} value={p}>{p.charAt(0) + p.slice(1).toLowerCase()}</option>
                ))}
              </select>

              <select
                value={task.column}
                onChange={(e) => moveTask(task.id, e.target.value as TaskColumn)}
                className="bg-bg-elevated border border-border rounded px-2 py-1 text-xs focus:outline-none"
                style={{ color: columnDef.color }}
              >
                {SPRINT_COLUMNS.map((col) => (
                  <option key={col.id} value={col.id}>{col.label}</option>
                ))}
              </select>

              {task.selectedAgent && (
                <span className="text-[10px] text-fg-muted bg-bg-elevated px-2 py-0.5 rounded">
                  Agent: {task.selectedAgent.name}
                </span>
              )}

              <select
                value={task.assigneeId ?? ''}
                onChange={(e) => {
                  if (e.target.value) assignTask(task.id, e.target.value)
                  else unassignTask(task.id)
                }}
                className="bg-bg-elevated border border-border rounded px-2 py-1 text-xs text-fg-soft focus:outline-none"
              >
                <option value="">Nicht zugewiesen</option>
                {teamMembers.map((m) => (
                  <option key={m.id} value={m.id}>{m.username}</option>
                ))}
              </select>

              {!task.assigneeId && user && (
                <button
                  onClick={() => assignTask(task.id, user.id)}
                  className="text-xs text-accent hover:text-accent-hover transition-colors"
                >
                  Mir zuweisen
                </button>
              )}

              <div className="flex items-center gap-1">
                <span className="text-[10px] text-fg-muted">SP:</span>
                {task.sprintId && activeSprint?.id === task.sprintId ? (
                  <span className="w-6 h-6 flex items-center justify-center rounded text-[10px] font-medium border border-accent bg-accent/15 text-accent">
                    {task.velocity ?? 1}
                  </span>
                ) : (
                  ([1, 2, 4, 8] as const).map((v) => (
                    <button
                      key={v}
                      type="button"
                      onClick={() => updateTask(task.id, { velocity: task.velocity === v ? undefined : v })}
                      className={`w-6 h-6 rounded text-[10px] font-medium border transition-colors ${
                        task.velocity === v
                          ? 'border-accent bg-accent/15 text-accent'
                          : 'border-border text-fg-muted hover:text-fg-soft hover:border-border-strong'
                      }`}
                    >
                      {v}
                    </button>
                  ))
                )}
              </div>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            {/* Zeit-Tracking Timer */}
            <div className="flex items-center gap-1.5 bg-bg-elevated border border-border rounded-lg px-2 py-1">
              <Clock size={12} className={activeEntry ? 'text-emerald-700' : 'text-fg-muted'} />
              <span className={`text-xs font-mono tabular-nums ${activeEntry ? 'text-emerald-700' : 'text-fg-muted'}`}>
                {formatDuration(elapsed)}
              </span>
              <button
                type="button"
                disabled={timerLoading}
                onClick={activeEntry ? handleStopTimer : handleStartTimer}
                className={`p-0.5 rounded transition-colors ${activeEntry ? 'text-red-700 hover:text-red-700' : 'text-fg-muted hover:text-emerald-700'}`}
                title={activeEntry ? 'Timer stoppen' : 'Timer starten'}
              >
                {timerLoading ? <Loader size={11} className="animate-spin" /> : activeEntry ? <Square size={11} /> : <Play size={11} />}
              </button>
            </div>
            <button
              onClick={() => { onClose(); navigate(`/tasks/${task.id}`) }}
              title="In Detailseite öffnen"
              className="text-fg-muted hover:text-accent transition-colors"
            >
              <ArrowUpRight size={18} />
            </button>
            <button onClick={onClose} className="text-fg-muted hover:text-fg transition-colors">
              <X size={18} />
            </button>
          </div>
        </div>

        {/* Body */}
        <div ref={bodyRef} className="flex-1 overflow-y-auto p-5 space-y-5">
          {/* Watchers */}
          <div>
            <label className="text-xs font-medium text-fg-muted uppercase tracking-wide mb-2 flex items-center gap-1.5">
              <Eye size={11} />
              Beobachter ({task.watchers?.length ?? 0})
            </label>
            <div className="flex flex-wrap items-center gap-1.5">
              {(task.watchers ?? []).map((w) => (
                <div key={w.userId} className="flex items-center gap-1 bg-bg-elevated border border-border rounded-full px-2 py-0.5 text-xs text-fg-soft">
                  <UserIcon size={10} />
                  <span>{w.username}</span>
                  <button
                    onClick={() => removeWatcher(task.id, w.userId)}
                    className="text-fg-muted hover:text-red-700 transition-colors ml-0.5"
                  >
                    <X size={10} />
                  </button>
                </div>
              ))}
              {!showWatcherSelect ? (
                <button
                  onClick={() => setShowWatcherSelect(true)}
                  className="text-xs text-fg-muted hover:text-accent transition-colors border border-dashed border-border hover:border-accent rounded-full px-2 py-0.5"
                >
                  + Hinzufügen
                </button>
              ) : (
                <select
                  autoFocus
                  defaultValue=""
                  onChange={(e) => {
                    if (e.target.value) {
                      addWatcher(task.id, e.target.value)
                      setShowWatcherSelect(false)
                    }
                  }}
                  onBlur={() => setShowWatcherSelect(false)}
                  className="bg-bg-elevated border border-accent rounded px-2 py-0.5 text-xs text-fg-soft focus:outline-none"
                >
                  <option value="" disabled>Wählen...</option>
                  {teamMembers
                    .filter((m) => !(task.watchers ?? []).some((w) => w.userId === m.id))
                    .map((m) => (
                      <option key={m.id} value={m.id}>{m.username}</option>
                    ))}
                </select>
              )}
            </div>
          </div>

          {/* Description */}
          <div>
            <label className="text-xs font-medium text-fg-muted uppercase tracking-wide mb-1.5 block">
              Beschreibung
            </label>
            <textarea
              value={task.description}
              onChange={(e) => updateTask(task.id, { description: e.target.value })}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2.5 text-sm text-fg-soft focus:outline-none focus:border-accent transition-colors resize-none"
              rows={4}
              placeholder="Beschreibung des Tasks..."
            />
          </div>

          {/* Referenced document */}
          {task.documentId && task.documentTitle && (
            <div>
              <label className="text-xs font-medium text-fg-muted uppercase tracking-wide mb-1.5 block">
                Referenz-Dokument
              </label>
              <button
                onClick={() => { onClose(); navigate('/documentation', { state: { documentId: task.documentId } }) }}
                className="flex items-center gap-2 text-sm text-accent hover:text-accent-hover transition-colors group"
              >
                <FileText size={14} className="shrink-0" />
                <span className="group-hover:underline">{task.documentTitle}</span>
              </button>
            </div>
          )}

          {/* Task abgeschlossen */}
          {task.column === 'FINISH' && (
            <div className="rounded-lg border border-emerald-700/30 overflow-hidden">
              <div className="flex items-center gap-3 p-3 bg-emerald-100/10">
                <div className="w-8 h-8 rounded-lg bg-emerald-100/20 flex items-center justify-center shrink-0">
                  <CheckCircle2 size={15} className="text-emerald-700" />
                </div>
                <div className="flex-1">
                  <p className="text-sm font-medium text-fg">Task abgeschlossen</p>
                  <p className="text-xs text-fg-muted">Keine weiteren KI-Aktionen verfügbar</p>
                </div>
              </div>
            </div>
          )}

          {/* Run Agent — nicht für FINISH */}
          {task.column !== 'FINISH' && (
          <div className="rounded-lg border border-border overflow-hidden">
            <div
              className="flex items-center gap-3 p-3"
              style={{ backgroundColor: `${columnDef.color}10` }}
            >
              <div
                className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0"
                style={{ backgroundColor: `${columnDef.color}22` }}
              >
                <Bot size={15} style={{ color: columnDef.color }} />
              </div>
              <div className="flex-1 min-w-0">
                <p className="text-sm font-medium text-fg">{columnDef.label} Agent</p>
                <p className="text-xs text-fg-muted">LLM-Aufruf mit Task-Beschreibung + RAG-Kontext</p>
              </div>
            </div>

            <div className="p-3 space-y-2 bg-bg-elevated/50">
              <div className="relative" ref={mentionRef}>
                <input
                  value={userMessage}
                  onChange={(e) => handleMessageChange(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Escape') { setShowMention(false); return }
                    if (e.key === 'Enter' && !e.shiftKey && streamingText === null && !showMention) handleRunAgent()
                  }}
                  placeholder="Optionale Nachricht… @Dokument einfügen"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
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
                        <button onClick={() => setMentionedDocIds((prev) => { const s = new Set(prev); s.delete(id); return s })} className="ml-0.5 hover:text-red-700">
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
                style={{ backgroundColor: `${columnDef.color}22`, color: columnDef.color }}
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
                    <p className="text-sm text-fg-muted whitespace-pre-wrap leading-relaxed">
                      {streamingText}
                      <span className="inline-block w-[2px] h-[13px] bg-accent/70 ml-0.5 align-text-bottom animate-pulse" />
                    </p>
                  )}
                </div>
              )}
            </div>
          </div>
          )}

          {/* Agent Result Block */}
          {task.column !== 'FINISH' && (
            <AgentResultBlock
              taskId={task.id}
              column={task.column}
              latestResult={latestAgentResult}
            />
          )}

          {/* Merken + Code Review Aktionen */}
          {task.column !== 'FINISH' && (
            <div className="flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => { setShowMerkenPanel((v) => !v); setMerkenSummary('') }}
                className="flex items-center gap-1.5 text-xs text-fg-muted hover:text-amber-700 border border-border hover:border-amber-500/40 rounded-lg px-2.5 py-1.5 transition-colors"
              >
                <Pin size={12} />
                Merken
              </button>
              <button
                type="button"
                onClick={() => setShowReviewPanel((v) => !v)}
                className="flex items-center gap-1.5 text-xs text-fg-muted hover:text-violet-700 border border-border hover:border-violet-500/40 rounded-lg px-2.5 py-1.5 transition-colors"
              >
                <GitPullRequest size={12} />
                Code Review
              </button>
            </div>
          )}

          {showMerkenPanel && (
            <div className="rounded-lg border border-amber-500/20 bg-amber-100/5 p-3 space-y-2">
              <p className="text-xs font-medium text-amber-700 flex items-center gap-1.5">
                <Pin size={11} /> Erkenntnis im Team-Gedächtnis speichern
              </p>
              <textarea
                value={merkenSummary}
                onChange={(e) => setMerkenSummary(e.target.value)}
                placeholder="Was soll der Agent künftig wissen? (max. 200 Zeichen)"
                maxLength={200}
                rows={2}
                className="w-full bg-bg-elevated border border-border rounded px-2.5 py-1.5 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-amber-500/50 resize-none"
              />
              <div className="flex gap-2">
                <button
                  onClick={handleSaveMerken}
                  disabled={!merkenSummary.trim() || merkenSaving || merkenDone}
                  className="text-xs px-3 py-1 bg-amber-600/30 hover:bg-amber-600/50 text-amber-700 rounded transition-colors disabled:opacity-40"
                >
                  {merkenDone ? '✓ Gespeichert' : merkenSaving ? 'Speichere…' : 'Speichern'}
                </button>
                <button onClick={() => setShowMerkenPanel(false)} className="text-xs text-fg-muted hover:text-fg-soft px-2 py-1">
                  Abbrechen
                </button>
              </div>
            </div>
          )}

          {showReviewPanel && (
            <div className="rounded-lg border border-violet-500/20 bg-violet-100/5 p-3 space-y-2">
              <p className="text-xs font-medium text-violet-700 flex items-center gap-1.5">
                <GitPullRequest size={11} /> KI Code Review
              </p>
              <input
                value={reviewPrUrl}
                onChange={(e) => setReviewPrUrl(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && handleRunReview()}
                placeholder="https://github.com/owner/repo/pull/123"
                className="w-full bg-bg-elevated border border-border rounded px-2.5 py-1.5 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-violet-500/50"
              />
              <div className="flex gap-2">
                <button
                  onClick={handleRunReview}
                  disabled={!reviewPrUrl.trim() || reviewLoading}
                  className="text-xs px-3 py-1 bg-violet-600/30 hover:bg-violet-600/50 text-violet-700 rounded transition-colors disabled:opacity-40"
                >
                  {reviewLoading ? <><Loader size={11} className="inline animate-spin mr-1" />Analysiere…</> : 'Review starten'}
                </button>
                <button onClick={() => setShowReviewPanel(false)} className="text-xs text-fg-muted hover:text-fg-soft px-2 py-1">
                  Abbrechen
                </button>
              </div>
            </div>
          )}

          {/* Autonomous Pipeline */}
          {task.column !== 'FINISH' && (
            <PipelineProgress taskId={task.id} currentColumn={task.column} />
          )}

          {/* Comments */}
          <div>
            <label className="text-xs font-medium text-fg-muted uppercase tracking-wide mb-3 block">
              Kommentare ({task.comments.length})
            </label>
            <div className="space-y-3">
              {task.comments.map((c) => (
                <div key={c.id} className="flex gap-3">
                  <div className={`w-7 h-7 rounded-full flex items-center justify-center shrink-0 text-xs font-medium ${
                    c.authorType === 'AGENT' ? 'bg-accent/20 text-accent' : 'bg-bg-hover text-fg-soft'
                  }`}>
                    {c.authorType === 'AGENT' ? <Bot size={13} /> : <UserIcon size={13} />}
                  </div>
                  <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2 mb-1">
                      <span className="text-xs font-medium text-fg-soft">
                        {c.authorType === 'AGENT' ? (c.agentName ?? 'Agent') : (c.authorUsername ?? 'User')}
                      </span>
                      <span className="text-[10px] text-fg-muted">
                        {new Date(c.createdAt).toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit' })}
                      </span>
                    </div>
                    <div className="text-sm text-fg-muted prose prose-invert prose-sm max-w-none
                      [&_h1]:text-sm [&_h1]:font-bold [&_h1]:text-fg [&_h1]:mt-1 [&_h1]:mb-0.5 [&_h1]:border-b [&_h1]:border-border [&_h1]:pb-0.5
                      [&_h2]:text-xs [&_h2]:font-semibold [&_h2]:text-fg-soft [&_h2]:mt-1 [&_h2]:mb-0.5
                      [&_h3]:text-xs [&_h3]:font-medium [&_h3]:text-fg-soft [&_h3]:mt-1 [&_h3]:mb-0.5
                      [&_p]:my-0.5 [&_p]:leading-relaxed
                      [&_ul]:my-0.5 [&_ul]:pl-4 [&_ul]:list-disc
                      [&_ol]:my-0.5 [&_ol]:pl-4 [&_ol]:list-decimal
                      [&_li]:my-0
                      [&_code]:bg-bg-elevated [&_code]:text-accent [&_code]:px-1 [&_code]:rounded [&_code]:text-xs
                      [&_pre]:bg-bg-elevated [&_pre]:p-2 [&_pre]:rounded [&_pre]:overflow-x-auto [&_pre]:my-1
                      [&_pre_code]:bg-transparent [&_pre_code]:p-0
                      [&_blockquote]:border-l-2 [&_blockquote]:border-accent [&_blockquote]:pl-2 [&_blockquote]:text-fg-muted [&_blockquote]:my-1
                      [&_table]:border-collapse [&_table]:w-full [&_table]:my-1
                      [&_th]:border [&_th]:border-border [&_th]:px-2 [&_th]:py-1 [&_th]:bg-bg-elevated [&_th]:text-fg-soft [&_th]:font-semibold [&_th]:text-left
                      [&_td]:border [&_td]:border-border [&_td]:px-2 [&_td]:py-1
                      [&_a]:text-accent [&_a]:underline
                      [&_strong]:text-fg [&_em]:text-fg-soft">
                      <ReactMarkdown remarkPlugins={[remarkGfm]}>{c.content}</ReactMarkdown>
                    </div>
                  </div>
                </div>
              ))}

              {task.comments.length === 0 && streamingText === null && (
                <p className="text-xs text-fg-dim italic">Noch keine Kommentare.</p>
              )}
            </div>
          </div>
        </div>

        {/* Comment Input */}
        <div className="p-4 border-t border-border flex gap-3">
          <input
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && !e.shiftKey && handleAddComment()}
            placeholder="Kommentar hinzufügen..."
            className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
          />
          <button
            onClick={handleAddComment}
            disabled={!comment.trim()}
            className="px-4 py-2 bg-accent hover:bg-accent-hover disabled:opacity-40 text-white text-sm font-medium rounded-lg transition-colors"
          >
            Senden
          </button>
        </div>
      </div>
    </div>
  )
}
