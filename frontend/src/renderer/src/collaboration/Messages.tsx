import { useEffect, useRef, useState, useMemo } from 'react'
import {
  Send, Loader, Users, Bot, X, AlertCircle,
  FileText, Hash
} from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { AgentChatEntry, Task } from '../shared/types'
import { streamAgentChat } from './agentChatApi'

function groupDate(iso: string) {
  const d = new Date(iso)
  const today = new Date()
  if (d.toDateString() === today.toDateString()) return 'Heute'
  const yesterday = new Date(today)
  yesterday.setDate(yesterday.getDate() - 1)
  if (d.toDateString() === yesterday.toDateString()) return 'Gestern'
  return d.toLocaleDateString('de-DE')
}

/* ── Team chat panel ── */
function TeamChat() {
  const { user, messages, loadMessages, sendMessage, markMessagesRead } = useAppStore()
  const [input, setInput] = useState('')
  const [sending, setSending] = useState(false)
  const [loading, setLoading] = useState(false)
  const bottomRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    setLoading(true)
    loadMessages().finally(() => setLoading(false))
    markMessagesRead()
  }, [])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [messages])

  async function handleSend(e: React.FormEvent) {
    e.preventDefault()
    if (!input.trim() || sending) return
    setSending(true)
    try {
      await sendMessage(input.trim())
      setInput('')
    } finally {
      setSending(false)
    }
  }

  const grouped: { date: string; msgs: typeof messages }[] = []
  for (const msg of messages) {
    const label = groupDate(msg.createdAt)
    const last = grouped[grouped.length - 1]
    if (last?.date === label) last.msgs.push(msg)
    else grouped.push({ date: label, msgs: [msg] })
  }

  return (
    <div className="flex flex-col h-full overflow-hidden">
      <div className="px-4 py-3 border-b border-border shrink-0 flex items-center gap-2">
        <Users size={15} className="text-fg-muted" />
        <span className="text-sm font-semibold text-fg">Team-Chat</span>
      </div>

      <div className="flex-1 overflow-y-auto px-4 py-3 space-y-3">
        {loading && (
          <div className="flex justify-center pt-8">
            <Loader size={16} className="animate-spin text-fg-muted" />
          </div>
        )}
        {!loading && messages.length === 0 && (
          <div className="flex flex-col items-center justify-center h-full gap-2">
            <p className="text-fg-muted text-sm">Noch keine Nachrichten.</p>
          </div>
        )}
        {grouped.map(({ date, msgs }) => (
          <div key={date} className="space-y-2">
            <div className="flex items-center gap-3">
              <div className="flex-1 h-px bg-border" />
              <span className="text-xs text-fg-dim shrink-0">{date}</span>
              <div className="flex-1 h-px bg-border" />
            </div>
            {msgs.map((msg) => {
              const isOwn = msg.senderId === user?.id
              return (
                <div key={msg.id} className={`flex gap-2 ${isOwn ? 'flex-row-reverse' : ''}`}>
                  <div className="w-6 h-6 rounded-full bg-bg-elevated flex items-center justify-center text-[10px] font-semibold text-fg-muted shrink-0">
                    {(msg.senderUsername ?? '?').slice(0, 2).toUpperCase()}
                  </div>
                  <div className={`max-w-[75%] flex flex-col gap-0.5 ${isOwn ? 'items-end' : 'items-start'}`}>
                    {!isOwn && (
                      <span className="text-[10px] text-fg-muted px-1">{msg.senderUsername ?? 'Unbekannt'}</span>
                    )}
                    <div className={`px-3 py-1.5 rounded-xl text-sm ${
                      isOwn
                        ? 'bg-accent text-white rounded-tr-sm'
                        : 'bg-bg-surface border border-border text-fg-soft rounded-tl-sm'
                    }`}>
                      {msg.content}
                    </div>
                    <span className="text-[10px] text-fg-dim px-1">
                      {new Date(msg.createdAt).toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit' })}
                    </span>
                  </div>
                </div>
              )
            })}
          </div>
        ))}
        <div ref={bottomRef} />
      </div>

      <form onSubmit={handleSend} className="px-4 py-3 border-t border-border shrink-0">
        <div className="flex gap-2">
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Nachricht ans Team..."
            className="flex-1 bg-bg-elevated border border-border rounded-xl px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
          />
          <button
            type="submit"
            disabled={!input.trim() || sending}
            className="w-9 h-9 flex items-center justify-center bg-accent hover:bg-accent-hover disabled:opacity-50 text-white rounded-xl transition-colors shrink-0"
          >
            {sending ? <Loader size={14} className="animate-spin" /> : <Send size={14} />}
          </button>
        </div>
      </form>
    </div>
  )
}

/* ── Mention chip ── */
function MentionChip({ label, type, onRemove }: { label: string; type: 'doc' | 'task'; onRemove: () => void }) {
  return (
    <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-bg-elevated border border-border text-xs text-fg-soft">
      {type === 'doc' ? <FileText size={10} className="text-blue-700" /> : <Hash size={10} className="text-amber-700" />}
      {label}
      <button onClick={onRemove} className="text-fg-muted hover:text-fg-soft ml-0.5">
        <X size={10} />
      </button>
    </span>
  )
}

/* ── Agent chat message bubble ── */
function AgentBubble({ entry }: { entry: AgentChatEntry }) {
  const isAgent = entry.fromAgent
  return (
    <div className={`flex gap-2 ${isAgent ? '' : 'flex-row-reverse'}`}>
      {isAgent && (
        <div className="w-6 h-6 rounded-full bg-accent/20 border border-accent/40 flex items-center justify-center shrink-0">
          <Bot size={11} className="text-accent" />
        </div>
      )}
      <div className={`max-w-[80%] flex flex-col gap-0.5 ${isAgent ? 'items-start' : 'items-end'}`}>
        {isAgent && entry.source === 'NOTIFICATION' && entry.taskTitle && (
          <span className="text-[10px] text-fg-muted px-1 flex items-center gap-1">
            <Hash size={9} />
            {entry.taskTitle}
            {entry.agentRole && (
              <span className="ml-1 px-1 py-0 rounded bg-bg-elevated text-[9px] text-fg-muted">
                {entry.agentRole.replace(/_/g, ' ')}
              </span>
            )}
          </span>
        )}
        <div className={`px-3 py-1.5 rounded-xl text-xs leading-relaxed ${
          isAgent
            ? 'bg-bg-surface border border-border text-fg-soft rounded-tl-sm'
            : 'bg-accent text-white rounded-tr-sm'
        }`}>
          {entry.content}
        </div>
        <span className="text-[10px] text-fg-dim px-1">
          {new Date(entry.createdAt).toLocaleTimeString('de-DE', { hour: '2-digit', minute: '2-digit' })}
        </span>
      </div>
    </div>
  )
}

/* ── Streaming bubble ── */
function StreamingBubble({ text }: { text: string }) {
  return (
    <div className="flex gap-2">
      <div className="w-6 h-6 rounded-full bg-accent/20 border border-accent/40 flex items-center justify-center shrink-0">
        <Bot size={11} className="text-accent animate-pulse" />
      </div>
      <div className="max-w-[80%] flex flex-col gap-0.5 items-start">
        <div className="px-3 py-1.5 rounded-xl text-xs rounded-tl-sm bg-bg-surface border border-border text-fg-soft">
          {text || <span className="text-fg-muted italic">Denkt nach…</span>}
          {text && <span className="inline-block w-1 h-3 ml-0.5 bg-accent animate-pulse" />}
        </div>
      </div>
    </div>
  )
}

type MentionTarget =
  | { type: 'doc'; id: string; label: string }
  | { type: 'task'; id: string; label: string }

/* ── Agent chat panel ── */
function AgentChatPanel() {
  const { currentTeam, documents, activeSprint, backlogTasks, agentChatEntries, loadAgentChat, appendAgentChatEntry } =
    useAppStore()

  const [input, setInput] = useState('')
  const [loading, setLoading] = useState(false)
  const [streaming, setStreaming] = useState(false)
  const [streamingText, setStreamingText] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  // @-mention dropdown
  const [mentionQuery, setMentionQuery] = useState<string | null>(null)
  const [mentionedDocs, setMentionedDocs] = useState<{ id: string; title: string }[]>([])
  const [mentionedTasks, setMentionedTasks] = useState<{ id: string; title: string }[]>([])

  const bottomRef = useRef<HTMLDivElement>(null)
  const inputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    setLoading(true)
    loadAgentChat().finally(() => setLoading(false))
  }, [currentTeam?.id])

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
  }, [agentChatEntries, streamingText])

  const allTasks = useMemo<Task[]>(() => {
    const sprint = activeSprint?.tasks ?? []
    return [...sprint, ...backlogTasks]
  }, [activeSprint, backlogTasks])

  const mentionSuggestions = useMemo<MentionTarget[]>(() => {
    if (!mentionQuery) return []
    const q = mentionQuery.toLowerCase()
    const docResults: MentionTarget[] = documents
      .filter((d) => d.title.toLowerCase().includes(q) && !mentionedDocs.some((m) => m.id === d.id))
      .slice(0, 4)
      .map((d) => ({ type: 'doc', id: d.id, label: d.title }))
    const taskResults: MentionTarget[] = allTasks
      .filter((t) => t.title.toLowerCase().includes(q) && !mentionedTasks.some((m) => m.id === t.id))
      .slice(0, 4)
      .map((t) => ({ type: 'task', id: t.id, label: t.title }))
    return [...docResults, ...taskResults].slice(0, 6)
  }, [mentionQuery, documents, allTasks, mentionedDocs, mentionedTasks])

  function handleInputChange(e: React.ChangeEvent<HTMLInputElement>) {
    const val = e.target.value
    setInput(val)
    const atIdx = val.lastIndexOf('@')
    if (atIdx !== -1) {
      const query = val.slice(atIdx + 1)
      if (!query.includes(' ')) {
        setMentionQuery(query)
        return
      }
    }
    setMentionQuery(null)
  }

  function selectMention(target: MentionTarget) {
    const atIdx = input.lastIndexOf('@')
    const newInput = input.slice(0, atIdx) + `@${target.label} `
    setInput(newInput)
    setMentionQuery(null)
    if (target.type === 'doc') {
      setMentionedDocs((prev) => [...prev, { id: target.id, title: target.label }])
    } else {
      setMentionedTasks((prev) => [...prev, { id: target.id, title: target.label }])
    }
    inputRef.current?.focus()
  }

  async function handleSend(e: React.FormEvent) {
    e.preventDefault()
    if (!input.trim() || streaming || !currentTeam) return
    setError(null)
    setStreaming(true)
    setStreamingText('')
    const userEntry: AgentChatEntry = {
      id: crypto.randomUUID(),
      content: input.trim(),
      fromAgent: false,
      source: 'CHAT',
      read: true,
      createdAt: new Date().toISOString(),
    }
    appendAgentChatEntry(userEntry)
    const sentContent = input.trim()
    const sentDocIds = mentionedDocs.map((d) => d.id)
    const sentTaskId = mentionedTasks[0]?.id ?? null
    setInput('')
    setMentionedDocs([])
    setMentionedTasks([])
    try {
      await streamAgentChat(
        currentTeam.id,
        sentContent,
        sentDocIds,
        sentTaskId,
        (fullText) => setStreamingText(fullText),
        (entry) => {
          appendAgentChatEntry(entry)
          setStreamingText(null)
        },
        (msg) => {
          setError(msg)
          setStreamingText(null)
        }
      )
    } finally {
      setStreaming(false)
      setStreamingText(null)
    }
  }

  const grouped: { date: string; entries: AgentChatEntry[] }[] = []
  for (const entry of agentChatEntries) {
    const label = groupDate(entry.createdAt)
    const last = grouped[grouped.length - 1]
    if (last?.date === label) last.entries.push(entry)
    else grouped.push({ date: label, entries: [entry] })
  }

  return (
    <div className="flex flex-col h-full overflow-hidden border-l border-border">
      <div className="px-4 py-3 border-b border-border shrink-0 flex items-center gap-2">
        <div className="w-5 h-5 rounded-full bg-accent/20 border border-accent/40 flex items-center justify-center">
          <Bot size={11} className="text-accent" />
        </div>
        <span className="text-sm font-semibold text-fg">Agent-Chat</span>
        <span className="text-xs text-fg-muted ml-auto">Fragen, Fehler, @Dokument, @Task</span>
      </div>

      <div className="flex-1 overflow-y-auto px-4 py-3 space-y-3">
        {loading && (
          <div className="flex justify-center pt-8">
            <Loader size={16} className="animate-spin text-fg-muted" />
          </div>
        )}
        {!loading && agentChatEntries.length === 0 && (
          <div className="flex flex-col items-center justify-center h-full gap-2 text-center">
            <Bot size={24} className="text-fg-dim" />
            <p className="text-fg-muted text-xs max-w-[200px]">
              Schreibe dem Agenten direkt — stelle Fragen, melde Fehler, verweise auf @Dokumente oder @Tasks.
            </p>
          </div>
        )}
        {grouped.map(({ date, entries }) => (
          <div key={date} className="space-y-2">
            <div className="flex items-center gap-3">
              <div className="flex-1 h-px bg-border" />
              <span className="text-[10px] text-fg-dim shrink-0">{date}</span>
              <div className="flex-1 h-px bg-border" />
            </div>
            {entries.map((entry) => (
              <AgentBubble key={entry.id} entry={entry} />
            ))}
          </div>
        ))}
        {streamingText !== null && <StreamingBubble text={streamingText} />}
        {error && (
          <div className="flex items-center gap-2 px-3 py-2 rounded-lg bg-red-100/20 border border-red-800/40">
            <AlertCircle size={13} className="text-red-700 shrink-0" />
            <span className="text-xs text-red-700">{error}</span>
          </div>
        )}
        <div ref={bottomRef} />
      </div>

      <div className="px-4 pt-2 pb-3 border-t border-border shrink-0 space-y-2">
        {/* Mention chips */}
        {(mentionedDocs.length > 0 || mentionedTasks.length > 0) && (
          <div className="flex flex-wrap gap-1">
            {mentionedDocs.map((d) => (
              <MentionChip
                key={d.id}
                label={d.title}
                type="doc"
                onRemove={() => setMentionedDocs((prev) => prev.filter((x) => x.id !== d.id))}
              />
            ))}
            {mentionedTasks.map((t) => (
              <MentionChip
                key={t.id}
                label={t.title}
                type="task"
                onRemove={() => setMentionedTasks((prev) => prev.filter((x) => x.id !== t.id))}
              />
            ))}
          </div>
        )}

        {/* Mention dropdown */}
        {mentionSuggestions.length > 0 && (
          <div className="border border-border rounded-xl bg-bg-surface shadow-lg overflow-hidden">
            {mentionSuggestions.map((s) => (
              <button
                key={`${s.type}-${s.id}`}
                onMouseDown={(e) => { e.preventDefault(); selectMention(s) }}
                className="w-full flex items-center gap-2 px-3 py-1.5 hover:bg-bg-elevated text-left text-xs text-fg-soft transition-colors"
              >
                {s.type === 'doc'
                  ? <FileText size={11} className="text-blue-700 shrink-0" />
                  : <Hash size={11} className="text-amber-700 shrink-0" />
                }
                <span className="truncate">{s.label}</span>
                <span className="ml-auto text-[10px] text-fg-dim shrink-0">
                  {s.type === 'doc' ? 'Dokument' : 'Task'}
                </span>
              </button>
            ))}
          </div>
        )}

        <form onSubmit={handleSend} className="flex gap-2">
          <input
            ref={inputRef}
            value={input}
            onChange={handleInputChange}
            disabled={streaming}
            placeholder="Schreibe dem Agenten… (@Dok, @Task)"
            className="flex-1 bg-bg-elevated border border-border rounded-xl px-3 py-2 text-xs text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent disabled:opacity-50"
          />
          <button
            type="submit"
            disabled={!input.trim() || streaming}
            className="w-8 h-8 flex items-center justify-center bg-accent hover:bg-accent-hover disabled:opacity-50 text-white rounded-xl transition-colors shrink-0"
          >
            {streaming ? <Loader size={12} className="animate-spin" /> : <Send size={12} />}
          </button>
        </form>
      </div>
    </div>
  )
}

/* ── Main Messages page ── */
export default function Messages() {
  return (
    <div className="flex flex-col h-full overflow-hidden">
      <div className="px-6 py-4 border-b border-border shrink-0">
        <h1 className="text-lg font-bold text-fg">Nachrichten</h1>
        <p className="text-sm text-fg-muted mt-0.5">Team-Chat &amp; Agent-Chat</p>
      </div>

      <div className="flex flex-1 overflow-hidden">
        {/* Team chat — 60% */}
        <div className="flex-1 overflow-hidden">
          <TeamChat />
        </div>

        {/* Agent chat — 40% */}
        <div className="w-[360px] shrink-0 overflow-hidden">
          <AgentChatPanel />
        </div>
      </div>
    </div>
  )
}
