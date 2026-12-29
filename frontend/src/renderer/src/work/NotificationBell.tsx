import { useState, useEffect, useRef } from 'react'
import { Bell, Bot, CheckCheck, X } from 'lucide-react'
import { useNavigate } from 'react-router-dom'
import { AgentNotification, AGENT_ROLE_LABEL } from '../shared/types'
import { agentNotificationsApi } from './tasks'

function timeAgo(iso: string): string {
  const diff = Date.now() - new Date(iso).getTime()
  const mins = Math.floor(diff / 60000)
  if (mins < 1) return 'gerade eben'
  if (mins < 60) return `vor ${mins} Min.`
  const hrs = Math.floor(mins / 60)
  if (hrs < 24) return `vor ${hrs} Std.`
  return `vor ${Math.floor(hrs / 24)} Tagen`
}

export default function NotificationBell() {
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [notifications, setNotifications] = useState<AgentNotification[]>([])
  const [unread, setUnread] = useState(0)
  const panelRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    let mounted = true

    async function poll() {
      try {
        const count = await agentNotificationsApi.getUnreadCount()
        if (mounted) setUnread(count)
      } catch { /* ignore */ }
    }

    poll()
    const id = setInterval(poll, 30000)
    return () => { mounted = false; clearInterval(id) }
  }, [])

  useEffect(() => {
    if (!open) return
    agentNotificationsApi.getAll().then(setNotifications).catch(() => {})
  }, [open])

  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (panelRef.current && !panelRef.current.contains(e.target as Node)) {
        setOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClick)
    return () => document.removeEventListener('mousedown', handleClick)
  }, [])

  async function handleMarkAll() {
    await agentNotificationsApi.markAllRead()
    setNotifications((prev) => prev.map((n) => ({ ...n, read: true })))
    setUnread(0)
  }

  async function handleClick(n: AgentNotification) {
    if (!n.read) {
      await agentNotificationsApi.markRead(n.id)
      setNotifications((prev) => prev.map((x) => (x.id === n.id ? { ...x, read: true } : x)))
      setUnread((c) => Math.max(0, c - 1))
    }
    setOpen(false)
    navigate(`/task/${n.taskId}`)
  }

  return (
    <div className="relative" ref={panelRef}>
      <button
        onClick={() => setOpen((v) => !v)}
        className="relative p-1.5 rounded-lg text-fg-muted hover:text-fg hover:bg-bg-hover transition-colors"
        title="Agent-Benachrichtigungen"
      >
        <Bell size={16} />
        {unread > 0 && (
          <span className="absolute -top-0.5 -right-0.5 min-w-[14px] h-[14px] px-0.5 rounded-full bg-red-500 text-white text-[9px] font-bold flex items-center justify-center">
            {unread > 9 ? '9+' : unread}
          </span>
        )}
      </button>

      {open && (
        <div className="absolute bottom-full left-0 mb-2 w-80 bg-bg-elevated border border-border rounded-xl shadow-2xl overflow-hidden z-50">
          <div className="flex items-center justify-between px-4 py-2.5 border-b border-border">
            <span className="text-sm font-semibold text-fg flex items-center gap-2">
              <Bot size={13} className="text-accent" />
              Agent-Benachrichtigungen
            </span>
            <div className="flex items-center gap-1">
              {unread > 0 && (
                <button
                  onClick={handleMarkAll}
                  title="Alle als gelesen markieren"
                  className="p-1 rounded text-fg-muted hover:text-fg-soft transition-colors"
                >
                  <CheckCheck size={13} />
                </button>
              )}
              <button onClick={() => setOpen(false)} className="p-1 rounded text-fg-muted hover:text-fg-soft transition-colors">
                <X size={13} />
              </button>
            </div>
          </div>

          <div className="max-h-80 overflow-y-auto divide-y divide-border">
            {notifications.length === 0 ? (
              <p className="px-4 py-5 text-center text-xs text-fg-dim">Keine Benachrichtigungen</p>
            ) : (
              notifications.map((n) => (
                <button
                  key={n.id}
                  onClick={() => handleClick(n)}
                  className={`w-full px-4 py-3 text-left hover:bg-bg-hover transition-colors ${!n.read ? 'bg-accent/5' : ''}`}
                >
                  <div className="flex items-start gap-2">
                    {!n.read && (
                      <div className="w-1.5 h-1.5 rounded-full bg-accent mt-1.5 shrink-0" />
                    )}
                    <div className={`flex-1 min-w-0 ${n.read ? 'pl-3.5' : ''}`}>
                      <p className="text-xs font-medium text-fg-soft truncate">{n.taskTitle}</p>
                      <p className="text-[10px] text-accent mt-0.5">{AGENT_ROLE_LABEL[n.agentRole]}</p>
                      <p className="text-[11px] text-fg-muted mt-1 line-clamp-2">{n.message}</p>
                      <p className="text-[10px] text-fg-dim mt-1">{timeAgo(n.createdAt)}</p>
                    </div>
                  </div>
                </button>
              ))
            )}
          </div>
        </div>
      )}
    </div>
  )
}
