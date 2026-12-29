import React, { useState, useEffect, useCallback } from 'react'
import { Server, Database, KeyRound, Wifi, WifiOff, AlertCircle, RefreshCw } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { HealthStatus } from '../shared/types'
import { healthApi } from '../work/agents'

type StatusLevel = 'ok' | 'warn' | 'error' | 'loading' | 'unknown'

function StatusDot({ level }: { level: StatusLevel }) {
  const cls: Record<StatusLevel, string> = {
    ok:      'bg-status-green',
    warn:    'bg-yellow-400',
    error:   'bg-status-red',
    loading: 'bg-fg-dim animate-pulse',
    unknown: 'bg-bg-hover',
  }
  return <span className={`inline-block w-2.5 h-2.5 rounded-full shrink-0 ${cls[level]}`} />
}

function StatusRow({ icon: Icon, label, level, detail }: {
  icon: React.ElementType
  label: string
  level: StatusLevel
  detail?: string
}) {
  return (
    <div className="flex items-center gap-3 py-2.5 border-b border-border/50 last:border-0">
      <Icon size={15} className="text-fg-muted shrink-0" />
      <div className="flex-1 min-w-0">
        <p className="text-sm text-fg">{label}</p>
        {detail && <p className="text-xs text-fg-muted truncate">{detail}</p>}
      </div>
      <StatusDot level={level} />
    </div>
  )
}

export default function SystemStatusPanel() {
  const user = useAppStore((s) => s.user)
  const [checking, setChecking] = useState(false)
  const [backendReachable, setBackendReachable] = useState<boolean | null>(null)
  const [health, setHealth] = useState<HealthStatus | null>(null)
  const [checkedAt, setCheckedAt] = useState<Date | null>(null)

  const runCheck = useCallback(async () => {
    setChecking(true)
    try {
      const ping = await healthApi.ping()
      setBackendReachable(ping)
      if (ping) {
        try {
          const status = await healthApi.status()
          setHealth(status)
        } catch {
          setHealth(null)
        }
      } else {
        setHealth(null)
      }
    } finally {
      setChecking(false)
      setCheckedAt(new Date())
    }
  }, [])

  useEffect(() => { runCheck() }, [runCheck])

  const backendLevel: StatusLevel = checking ? 'loading' : backendReachable === null ? 'unknown' : backendReachable ? 'ok' : 'error'
  const dbLevel: StatusLevel = checking ? 'loading' : !backendReachable ? 'unknown' : health === null ? 'warn' : health.dbOk ? 'ok' : 'error'
  const llmLevel: StatusLevel = checking ? 'loading' : (user?.hasLlmKey || health?.llmConfigured) ? 'ok' : 'warn'

  return (
    <section className="bg-bg-surface rounded-xl border border-border p-5">
      <div className="flex items-center justify-between mb-4">
        <h2 className="text-sm font-semibold text-fg flex items-center gap-2">
          {backendReachable === false
            ? <WifiOff size={15} className="text-status-red" />
            : <Wifi size={15} className="text-fg-muted" />}
          System-Status
        </h2>
        <button
          onClick={runCheck}
          disabled={checking}
          className="flex items-center gap-1.5 text-xs text-fg-muted hover:text-fg transition-colors"
        >
          <RefreshCw size={12} className={checking ? 'animate-spin' : ''} />
          {checking ? 'Prüfe...' : 'Aktualisieren'}
        </button>
      </div>

      <div>
        <StatusRow icon={Server}   label="Backend"    level={backendLevel}
          detail={backendReachable === false ? 'Nicht erreichbar — läuft Docker?' : backendReachable ? 'Erreichbar' : undefined} />
        <StatusRow icon={Database} label="Datenbank"  level={dbLevel}
          detail={dbLevel === 'unknown' ? 'Backend nicht erreichbar' : dbLevel === 'ok' ? 'Verbunden' : 'Verbindung fehlgeschlagen'} />
        <StatusRow icon={KeyRound} label="LLM API Key" level={llmLevel}
          detail={llmLevel === 'ok' ? `Konfiguriert${user?.llmModel ? ' · ' + user.llmModel : ''}` : 'Nicht konfiguriert — unter Profil einrichten'} />
      </div>

      {backendReachable === false && (
        <div className="mt-4 bg-amber-100/20 border border-amber-900/30 rounded-lg px-3 py-2.5 flex items-start gap-2">
          <AlertCircle size={14} className="text-yellow-700 shrink-0 mt-0.5" />
          <p className="text-xs text-yellow-700 leading-relaxed">
            Backend nicht erreichbar. Starte es mit <code className="bg-black/30 px-1 rounded font-mono">docker compose up -d</code> im ACTOR-Verzeichnis.
          </p>
        </div>
      )}

      {checkedAt && (
        <p className="text-[11px] text-fg-dim mt-3">
          Zuletzt geprüft: {checkedAt.toLocaleTimeString()}
        </p>
      )}
    </section>
  )
}
