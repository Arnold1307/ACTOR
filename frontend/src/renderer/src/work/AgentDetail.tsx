import { useParams, useNavigate } from 'react-router-dom'
import { ArrowLeft } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { AGENT_ROLE_META } from '../shared/agentMeta'

export default function AgentDetail() {
  const { agentId } = useParams<{ agentId: string }>()
  const navigate = useNavigate()
  const agents = useAppStore((s) => s.agents)
  const agent = agents.find((a) => a.id === agentId)

  if (!agent) {
    return (
      <div className="p-6">
        <button onClick={() => navigate(-1)} className="flex items-center gap-2 text-sm text-fg-muted hover:text-fg transition-colors mb-6">
          <ArrowLeft size={15} /> Zurück
        </button>
        <p className="text-sm text-fg-muted italic">Agent nicht gefunden.</p>
      </div>
    )
  }

  const meta = AGENT_ROLE_META[agent.role]

  return (
    <div className="p-6 max-w-3xl space-y-6">
      {/* Back */}
      <button
        onClick={() => navigate(-1)}
        className="flex items-center gap-2 text-sm text-fg-muted hover:text-fg transition-colors"
      >
        <ArrowLeft size={15} /> Zurück zur Info
      </button>

      {/* Header */}
      <div className="flex items-center gap-4">
        <div
          className="w-14 h-14 rounded-xl flex items-center justify-center shrink-0"
          style={{ backgroundColor: `${meta.color}22` }}
        >
          <span style={{ color: meta.color }}><meta.Icon size={18} /></span>
        </div>
        <div>
          <h1 className="text-xl font-bold text-fg">{agent.name}</h1>
          <div className="flex items-center gap-2 mt-1 flex-wrap">
            <span className="text-[11px] font-mono px-2 py-0.5 rounded border" style={{ color: meta.color, borderColor: `${meta.color}44`, backgroundColor: `${meta.color}18` }}>
              {agent.role}
            </span>
            {agent.model && (
              <span className="text-[11px] text-fg-muted font-mono">{agent.model}</span>
            )}
            <span className={`text-[10px] px-1.5 py-0.5 rounded font-medium ${agent.active ? 'bg-emerald-100/30 text-emerald-700' : 'bg-bg-hover text-fg-muted'}`}>
              {agent.active ? 'Aktiv' : 'Inaktiv'}
            </span>
          </div>
        </div>
      </div>

      {/* Description */}
      {agent.description && (
        <section className="bg-bg-surface border border-border rounded-xl p-5">
          <h2 className="text-xs font-semibold text-fg-muted uppercase tracking-wide mb-2">Beschreibung</h2>
          <p className="text-sm text-fg-soft leading-relaxed">{agent.description}</p>
        </section>
      )}

      {/* System Prompt */}
      <section className="bg-bg-surface border border-border rounded-xl p-5">
        <h2 className="text-xs font-semibold text-fg-muted uppercase tracking-wide mb-3">Systemprompt</h2>
        {agent.systemPrompt ? (
          <pre className="text-sm text-fg-soft whitespace-pre-wrap leading-relaxed font-mono bg-bg-elevated rounded-lg p-4 overflow-x-auto border border-border">
            {agent.systemPrompt}
          </pre>
        ) : (
          <p className="text-sm text-fg-muted italic">Kein Systemprompt hinterlegt.</p>
        )}
      </section>
    </div>
  )
}
