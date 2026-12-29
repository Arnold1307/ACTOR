import React, { useEffect, useState } from 'react'
import { Bot, Loader, Save, ChevronDown, ChevronRight, AlertCircle, Check, Pin, Trash2, Plus, Power, FileText, BookOpen, Sparkles } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { Agent, AgentMemory, AgentRole, AGENT_ROLE_LABEL } from '../shared/types'
import { memoryApi } from '../work/memory'

const MODEL_PRESETS = [
  { value: '', label: '— Standard (aus Benutzerprofil) —' },
  { value: 'claude-opus-4-7', label: 'Claude Opus 4.7 (stärkste)' },
  { value: 'claude-sonnet-4-6', label: 'Claude Sonnet 4.6 (empfohlen)' },
  { value: 'claude-haiku-4-5-20251001', label: 'Claude Haiku 4.5 (schnell)' },
  { value: '__custom', label: 'Eigenes Modell...' },
]

const PROMPT_TEMPLATES: Record<AgentRole, { label: string; prompt: string }[]> = {
  REQUIREMENT_ENGINEER: [
    { label: 'Standard RE', prompt: 'Du bist ein erfahrener Requirements Engineer. Analysiere die Anforderungen des Tickets sorgfältig. Erstelle klar strukturierte User Stories mit Akzeptanzkriterien. Identifiziere Abhängigkeiten, Risiken und offene Fragen.' },
  ],
  ANALYST: [
    { label: 'Standard Analyst', prompt: 'Du bist ein erfahrener Business Analyst. Analysiere die vorliegenden Informationen und erstelle eine strukturierte Analyse mit Empfehlungen. Berücksichtige Stakeholder-Anforderungen und technische Machbarkeit.' },
  ],
  ARCHITECT: [
    { label: 'Standard Architekt', prompt: 'Du bist ein erfahrener Software-Architekt. Entwirf eine skalierbare, wartbare Architektur für das beschriebene Feature. Berücksichtige NFRs, Security und bestehende Systemgrenzen.' },
    { label: 'Microservices', prompt: 'Du bist ein Microservices-Architekt. Entwirf eine Service-Architektur mit klaren Domänengrenzen, API-Contracts, Event-Flows und Deployment-Strategie.' },
  ],
  CODER: [
    { label: 'Standard Coder', prompt: 'Du bist ein erfahrener Software-Entwickler. Implementiere das Feature gemäß den Anforderungen. Schreibe sauberen, testbaren Code nach SOLID-Prinzipien. Beachte Security Best Practices.' },
    { label: 'Security-Fokus', prompt: 'Du bist ein Security Engineer. Überprüfe und implementiere das Feature mit besonderem Fokus auf OWASP Top 10, Input-Validierung, Authentifizierung und sichere Datenspeicherung.' },
  ],
  TESTER: [
    { label: 'Standard Tester', prompt: 'Du bist ein erfahrener QA Engineer. Erstelle eine umfassende Test-Strategie mit Unit-, Integration- und E2E-Tests. Identifiziere Edge Cases und Fehlerszenarien.' },
  ],
  AI_KNOWLEDGE_BASE: [
    { label: 'Standard KB', prompt: 'Du bist ein Knowledge Base Agent. Pflege und erweitere die Projekt-Dokumentation. Erstelle klare, strukturierte Dokumentation die für das gesamte Team verständlich ist.' },
  ],
  DEVOPS: [
    { label: 'Standard DevOps', prompt: 'Du bist ein erfahrener DevOps Engineer. Erstelle CI/CD-Pipelines, Docker-Konfigurationen und Deployment-Skripte. Fokus auf Automatisierung, Monitoring und Reliability.' },
  ],
  FINISH: [
    { label: 'Standard Finish', prompt: 'Du bist ein Abschluss-Reviewer. Prüfe das fertige Feature auf Vollständigkeit, Qualität und Dokumentation. Erstelle ein abschließendes Review mit Empfehlungen.' },
  ],
  SPRINT_PLANNER: [
    { label: 'Standard Planner', prompt: 'Du bist ein erfahrener Scrum Master und Sprint Planner. Analysiere den Backlog und die Team-Kapazität. Schlage einen optimalen Sprint-Plan vor basierend auf Prioritäten, Story Points und Abhängigkeiten. Gib deine Antwort als JSON zurück.' },
  ],
  CODE_REVIEWER: [
    { label: 'Standard Reviewer', prompt: 'Du bist ein erfahrener Code Reviewer. Führe ein gründliches Code Review durch. Fokus auf Code-Qualität, Security, Performance, Testabdeckung und Best Practices. Erstelle konstruktives, detailliertes Feedback.' },
  ],
}

interface PlaybookDef {
  id: string
  label: string
  description: string
  icon: string
  prompts: Partial<Record<AgentRole, string>>
}

const PLAYBOOKS: PlaybookDef[] = [
  {
    id: 'webapp',
    label: 'Web Application',
    description: 'React/Vue Frontend + REST API + PostgreSQL — klassische Fullstack-Entwicklung',
    icon: '🌐',
    prompts: {
      REQUIREMENT_ENGINEER: 'Du bist Requirements Engineer für eine Web-Applikation (React Frontend + REST API). Erstelle User Stories mit Akzeptanzkriterien, UI-Anforderungen und API-Contracts. Berücksichtige Browser-Kompatibilität, Barrierefreiheit und Performance.',
      ANALYST: 'Du bist Business Analyst für eine Web-Applikation. Analysiere Nutzerflüsse, erstelle Wireframe-Beschreibungen und definiere KPIs. Bewerte technische Machbarkeit im Frontend und Backend.',
      ARCHITECT: 'Du bist Software-Architekt für eine Web-Applikation. Entwirf React-Component-Hierarchien, REST API-Struktur, Datenbankschema und Authentifizierungsflüsse. Fokus auf SPA-Performance und SEO-Optimierung.',
      CODER: 'Du bist Full-Stack-Entwickler (React + TypeScript + Node.js/Spring Boot). Implementiere Features mit sauberen Komponenten, API-Endpunkten und Datenbankschemas. Beachte CORS, XSS-Schutz und SQL-Injection-Prävention.',
      TESTER: 'Du bist QA Engineer für eine Web-Applikation. Erstelle Unit-Tests (Jest/Vitest), Integration-Tests und E2E-Tests (Playwright/Cypress). Teste Cross-Browser-Kompatibilität und Responsive Design.',
      DEVOPS: 'Du bist DevOps Engineer für eine Web-Applikation. Konfiguriere Docker, nginx, CI/CD-Pipelines und Hosting (Vercel/Netlify/AWS). Optimiere Build-Prozesse und implementiere Monitoring.',
    }
  },
  {
    id: 'microservices',
    label: 'Microservices / API',
    description: 'Event-driven Microservices mit REST/gRPC, Message Broker, Service Mesh',
    icon: '🔧',
    prompts: {
      REQUIREMENT_ENGINEER: 'Du bist Requirements Engineer für Microservices. Definiere Service-Grenzen, API-Contracts (OpenAPI), Event-Schemas und SLOs. Identifiziere Daten-Ownership und Transaktionsgrenzen.',
      ANALYST: 'Du bist Analyst für Microservices-Architektur. Analysiere Bounded Contexts, Datenflüsse zwischen Services und potenzielle Bottlenecks. Erstelle Sequence-Diagramme für kritische Flows.',
      ARCHITECT: 'Du bist Microservices-Architekt. Entwirf Service-Dekomposition, API-Gateway-Konfiguration, Event-Bus-Schemas (Kafka/RabbitMQ) und Datenbankstrategien (DB per Service). Beachte Saga-Pattern für Transaktionen.',
      CODER: 'Du bist Backend-Entwickler für Microservices (Spring Boot/FastAPI). Implementiere Services mit sauberen API-Contracts, Event-Publishing, Circuit Breaker und Health Checks. Beachte idempotente Operationen.',
      TESTER: 'Du bist QA Engineer für Microservices. Erstelle Contract-Tests (Pact), Integration-Tests mit Testcontainers und Chaos-Tests. Teste Service-Resilience bei Downstream-Ausfällen.',
      DEVOPS: 'Du bist DevOps Engineer für Microservices. Konfiguriere Kubernetes-Deployments, Helm Charts, Service Mesh (Istio/Linkerd), Distributed Tracing (Jaeger) und zentrale Log-Aggregation.',
    }
  },
  {
    id: 'datapipeline',
    label: 'Data Pipeline / Analytics',
    description: 'ETL/ELT-Pipelines, Data Warehouse, Analytics-Dashboards',
    icon: '📊',
    prompts: {
      REQUIREMENT_ENGINEER: 'Du bist Requirements Engineer für Data Pipelines. Definiere Datenquellen, Transformationsregeln, SLAs für Datenfreshness, Data-Quality-Anforderungen und Compliance-Vorgaben (DSGVO).',
      ANALYST: 'Du bist Data Analyst. Analysiere Datenstrukturen, identifiziere KPIs, erstelle Metriken-Definitionen und Analysekonzepte. Bewerte Datenqualität und fehlende Datenpunkte.',
      ARCHITECT: 'Du bist Data Architect. Entwirf Pipeline-Architektur (Batch/Streaming), Datenbankschemas (Star Schema, Data Vault), Partitionierungsstrategien und Data Catalog-Konzepte.',
      CODER: 'Du bist Data Engineer (Python/Spark/dbt). Implementiere ETL-Jobs, Transformationen, Datenvalidierungen und Scheduler-Konfigurationen. Beachte Idempotenz, Fehlerbehandlung und Logging.',
      TESTER: 'Du bist QA Engineer für Data Pipelines. Erstelle Datenqualitäts-Tests (Great Expectations), Pipeline-Tests mit Testdaten und Regressionstests für Transformationslogik.',
      DEVOPS: 'Du bist DataOps Engineer. Konfiguriere Airflow/Prefect DAGs, CI/CD für Datenpipelines, Monitoring (DataDog/Grafana) und Alerting bei Datenqualitäts-Verletzungen.',
    }
  },
  {
    id: 'mobile',
    label: 'Mobile App',
    description: 'iOS/Android mit React Native oder Flutter + Backend API',
    icon: '📱',
    prompts: {
      REQUIREMENT_ENGINEER: 'Du bist Requirements Engineer für eine Mobile App. Erstelle User Stories mit Plattform-spezifischen Anforderungen (iOS/Android), Offline-Funktionalität, Push-Notifications und App-Store-Richtlinien.',
      ANALYST: 'Du bist Mobile UX Analyst. Analysiere Nutzerflüsse, erstelle App-Navigation-Konzepte, berücksichtige Mobile-First-Patterns, Gestensteuerung und Performance auf unterschiedlichen Geräten.',
      ARCHITECT: 'Du bist Mobile-Architekt. Entwirf App-Architektur (MVVM/Clean Architecture), API-Integration, Offline-First-Strategie, Push-Notification-Flow und App-Update-Strategie.',
      CODER: 'Du bist Mobile-Entwickler (React Native/Flutter). Implementiere Features mit plattformübergreifendem Code, Native Modules wo nötig, und beachte Performance, Accessibility und App-Store-Guidelines.',
      TESTER: 'Du bist Mobile QA Engineer. Erstelle Tests für iOS und Android, Gerätematrix-Tests, Offline-Szenarien, Push-Notification-Tests und App-Store-Screenshots.',
      DEVOPS: 'Du bist Mobile DevOps Engineer. Konfiguriere Fastlane, App Store Connect / Google Play Deployments, Beta-Distribution (TestFlight/Firebase), OTA-Updates und Crash-Reporting.',
    }
  },
]

function PlaybookPanel({ agents, onApplied }: { agents: Agent[]; onApplied: () => void }) {
  const updateAgent = useAppStore((s) => s.updateAgent)
  const [selected, setSelected] = useState<PlaybookDef | null>(null)
  const [applying, setApplying] = useState(false)
  const [done, setDone] = useState(false)

  async function applyPlaybook() {
    if (!selected) return
    setApplying(true)
    try {
      await Promise.all(
        agents.flatMap((a) => {
          const systemPrompt = selected.prompts[a.role as AgentRole]
          return systemPrompt ? [updateAgent(a.id, { name: a.name, systemPrompt })] : []
        })
      )
      setDone(true)
      setTimeout(() => { setDone(false); setSelected(null); onApplied() }, 1500)
    } finally {
      setApplying(false)
    }
  }

  return (
    <section className="bg-bg-surface border border-accent/30 rounded-xl p-5 mb-6">
      <div className="flex items-center gap-2 mb-1">
        <BookOpen size={15} className="text-accent" />
        <h2 className="text-sm font-semibold text-fg">Team Playbook</h2>
        <span className="text-[10px] bg-accent/20 text-accent px-1.5 py-0.5 rounded font-medium">Neu</span>
      </div>
      <p className="text-xs text-fg-muted mb-4">
        Wähle ein Playbook um alle Agenten auf einen bestimmten Anwendungsfall zu optimieren.
      </p>

      <div className="grid grid-cols-2 gap-2 mb-4">
        {PLAYBOOKS.map((pb) => (
          <button
            key={pb.id}
            onClick={() => setSelected(selected?.id === pb.id ? null : pb)}
            className={`text-left p-3 rounded-lg border transition-colors ${
              selected?.id === pb.id
                ? 'border-accent bg-accent/10'
                : 'border-border bg-bg-elevated hover:border-border-strong'
            }`}
          >
            <div className="flex items-center gap-2 mb-0.5">
              <span className="text-base">{pb.icon}</span>
              <p className="text-xs font-semibold text-fg">{pb.label}</p>
            </div>
            <p className="text-[11px] text-fg-muted leading-relaxed">{pb.description}</p>
          </button>
        ))}
      </div>

      {selected && (
        <div className="bg-bg-elevated rounded-lg p-3 mb-3">
          <p className="text-xs text-fg-muted mb-1">
            Dieses Playbook aktualisiert {Object.keys(selected.prompts).length} Agenten-Prompts:
          </p>
          <div className="flex flex-wrap gap-1">
            {Object.keys(selected.prompts).map((role) => (
              <span key={role} className="text-[10px] bg-accent/20 text-accent px-1.5 py-0.5 rounded">
                {AGENT_ROLE_LABEL[role as AgentRole] ?? role}
              </span>
            ))}
          </div>
        </div>
      )}

      <button
        onClick={applyPlaybook}
        disabled={!selected || applying || done}
        className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
      >
        {applying ? <Loader size={13} className="animate-spin" /> : done ? <Check size={13} /> : <Sparkles size={13} />}
        {applying ? 'Wird angewendet...' : done ? 'Angewendet!' : 'Playbook anwenden'}
      </button>
    </section>
  )
}

export default function AdminAgents() {
  const agents = useAppStore((s) => s.agents)
  const loadAgents = useAppStore((s) => s.loadAgentsForAdmin)
  const toggleAgentActive = useAppStore((s) => s.toggleAgentActive)
  const updateAgent = useAppStore((s) => s.updateAgent)
  const currentTeam = useAppStore((s) => s.currentTeam)

  const [loading, setLoading] = useState(false)
  const [openId, setOpenId] = useState<string | null>(null)
  const [saving, setSaving] = useState<string | null>(null)
  const [saved, setSaved] = useState<string | null>(null)
  const [toggling, setToggling] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [showTemplates, setShowTemplates] = useState<string | null>(null)

  const [edits, setEdits] = useState<Record<string, { systemPrompt: string; description: string; modelPreset: string; modelCustom: string }>>({})
  const [memories, setMemories] = useState<Record<string, AgentMemory[]>>({})
  const [newMemoryText, setNewMemoryText] = useState<Record<string, string>>({})
  const [savingMemory, setSavingMemory] = useState<string | null>(null)

  async function loadMemories(role: AgentRole) {
    if (!currentTeam) return
    try {
      const list = await memoryApi.getAll(currentTeam.id, role)
      setMemories((prev) => ({ ...prev, [role]: list }))
    } catch {}
  }

  async function handleSaveMemory(role: AgentRole) {
    if (!currentTeam || !newMemoryText[role]?.trim()) return
    setSavingMemory(role)
    try {
      await memoryApi.save(currentTeam.id, role, newMemoryText[role].trim())
      setNewMemoryText((prev) => ({ ...prev, [role]: '' }))
      await loadMemories(role)
    } finally {
      setSavingMemory(null)
    }
  }

  async function handleDeleteMemory(role: AgentRole, memoryId: string) {
    if (!currentTeam) return
    await memoryApi.delete(currentTeam.id, memoryId)
    await loadMemories(role)
  }

  async function handleTogglePin(role: AgentRole, memoryId: string) {
    if (!currentTeam) return
    await memoryApi.togglePin(currentTeam.id, memoryId)
    await loadMemories(role)
  }

  useEffect(() => {
    setLoading(true)
    loadAgents().finally(() => setLoading(false))
  }, [])

  function toggleOpen(id: string, agent: Agent) {
    if (openId === id) { setOpenId(null); return }
    setOpenId(id)
    loadMemories(agent.role as AgentRole)
    if (!edits[id]) {
      const m = agent.model ?? ''
      const isKnown = MODEL_PRESETS.some((p) => p.value === m)
      setEdits((prev) => ({
        ...prev,
        [id]: {
          systemPrompt: agent.systemPrompt ?? '',
          description: agent.description ?? '',
          modelPreset: isKnown ? m : (m ? '__custom' : ''),
          modelCustom: (!isKnown && m) ? m : '',
        }
      }))
    }
  }

  function patch(id: string, field: string, value: string) {
    setEdits((prev) => ({ ...prev, [id]: { ...prev[id], [field]: value } }))
  }

  function resolveModel(edit: { modelPreset: string; modelCustom: string }): string | null {
    if (!edit.modelPreset || edit.modelPreset === '') return null
    if (edit.modelPreset === '__custom') return edit.modelCustom.trim() || null
    return edit.modelPreset
  }

  function applyTemplate(agentId: string, prompt: string) {
    patch(agentId, 'systemPrompt', prompt)
    setShowTemplates(null)
  }

  async function handleSave(agent: Agent) {
    setSaving(agent.id)
    setError(null)
    try {
      const edit = edits[agent.id]
      await updateAgent(agent.id, {
        name: agent.name,
        systemPrompt: edit.systemPrompt,
        description: edit.description,
        model: resolveModel(edit),
      })
      setSaved(agent.id)
      await loadAgents()
      setTimeout(() => setSaved(null), 2000)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'Fehler beim Speichern.')
    } finally {
      setSaving(null)
    }
  }

  async function handleToggleActive(agent: Agent, e: React.MouseEvent) {
    e.stopPropagation()
    setToggling(agent.id)
    try {
      await toggleAgentActive(agent.id)
    } catch {
      setError('Fehler beim Ändern des Agenten-Status.')
    } finally {
      setToggling(null)
    }
  }

  return (
    <div className="p-6 max-w-3xl">
      <div className="mb-6">
        <h1 className="text-lg font-bold text-fg flex items-center gap-2">
          <Bot size={18} className="text-accent" />
          Agenten
        </h1>
        <p className="text-sm text-fg-muted mt-0.5">{agents.length} Agenten konfiguriert</p>
      </div>

      {!loading && agents.length > 0 && (
        <PlaybookPanel agents={agents} onApplied={() => loadAgents()} />
      )}

      {error && (
        <div className="flex items-center gap-2 bg-red-100/20 border border-red-900/40 text-red-700 text-sm px-4 py-3 rounded-xl mb-4">
          <AlertCircle size={14} /> {error}
        </div>
      )}

      {loading ? (
        <div className="flex justify-center pt-10"><Loader size={18} className="animate-spin text-fg-muted" /></div>
      ) : (
        <div className="space-y-2">
          {agents.map((agent) => {
            const isOpen = openId === agent.id
            const edit = edits[agent.id]
            const isSaving = saving === agent.id
            const isSaved = saved === agent.id
            const isToggling = toggling === agent.id
            const templates = PROMPT_TEMPLATES[agent.role as AgentRole] ?? []

            return (
              <div key={agent.id} className={`bg-bg-surface border rounded-xl overflow-hidden transition-colors ${agent.active ? 'border-border' : 'border-border/40 opacity-60'}`}>
                <button
                  onClick={() => toggleOpen(agent.id, agent)}
                  className="w-full flex items-center gap-3 px-4 py-3 hover:bg-bg-hover transition-colors text-left"
                >
                  <span className="text-accent shrink-0">
                    {isOpen ? <ChevronDown size={15} /> : <ChevronRight size={15} />}
                  </span>
                  <div className="flex-1 min-w-0">
                    <p className={`text-sm font-semibold ${agent.active ? 'text-fg' : 'text-fg-muted'}`}>{agent.name}</p>
                    <p className="text-xs text-fg-muted">{AGENT_ROLE_LABEL[agent.role as AgentRole] ?? agent.role}</p>
                  </div>
                  <span className={`text-xs px-2 py-0.5 rounded-full ${agent.active ? 'bg-status-green/20 text-status-green' : 'bg-bg-hover/40 text-fg-muted'}`}>
                    {agent.active ? 'aktiv' : 'inaktiv'}
                  </span>
                  <button
                    onClick={(e) => handleToggleActive(agent, e)}
                    disabled={isToggling}
                    title={agent.active ? 'Deaktivieren' : 'Aktivieren'}
                    className={`p-1.5 rounded-lg transition-colors ${
                      agent.active
                        ? 'text-status-green hover:bg-red-100/20 hover:text-status-red'
                        : 'text-fg-dim hover:bg-green-100/20 hover:text-status-green'
                    }`}
                  >
                    {isToggling ? <Loader size={14} className="animate-spin" /> : <Power size={14} />}
                  </button>
                </button>

                {isOpen && edit && (
                  <div className="border-t border-border px-4 pb-5 pt-4 space-y-4">
                    <div>
                      <label className="text-xs text-fg-muted mb-1 block">Modell</label>
                      <select
                        value={edit.modelPreset}
                        onChange={(e) => patch(agent.id, 'modelPreset', e.target.value)}
                        className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent"
                      >
                        {MODEL_PRESETS.map((p) => (
                          <option key={p.value} value={p.value}>{p.label}</option>
                        ))}
                      </select>
                      {edit.modelPreset === '__custom' && (
                        <input
                          value={edit.modelCustom}
                          onChange={(e) => patch(agent.id, 'modelCustom', e.target.value)}
                          placeholder="z.B. claude-opus-4-7"
                          className="mt-2 w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent font-mono"
                        />
                      )}
                    </div>
                    <div>
                      <label className="text-xs text-fg-muted mb-1 block">Beschreibung</label>
                      <input
                        value={edit.description}
                        onChange={(e) => patch(agent.id, 'description', e.target.value)}
                        placeholder="Kurzbeschreibung"
                        className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                      />
                    </div>
                    <div>
                      <div className="flex items-center justify-between mb-1">
                        <label className="text-xs text-fg-muted">System-Prompt</label>
                        {templates.length > 0 && (
                          <div className="relative">
                            <button
                              onClick={() => setShowTemplates(showTemplates === agent.id ? null : agent.id)}
                              className="flex items-center gap-1 text-xs text-accent hover:text-accent-hover transition-colors"
                            >
                              <FileText size={11} />
                              Vorlage laden
                            </button>
                            {showTemplates === agent.id && (
                              <div className="absolute right-0 top-6 w-56 bg-bg-elevated border border-border rounded-lg shadow-xl z-10 overflow-hidden">
                                {templates.map((t) => (
                                  <button
                                    key={t.label}
                                    onClick={() => applyTemplate(agent.id, t.prompt)}
                                    className="w-full text-left text-xs text-fg-soft hover:bg-bg-hover px-3 py-2 transition-colors"
                                  >
                                    {t.label}
                                  </button>
                                ))}
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                      <textarea
                        value={edit.systemPrompt}
                        onChange={(e) => patch(agent.id, 'systemPrompt', e.target.value)}
                        rows={8}
                        placeholder="Du bist ein..."
                        className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent resize-y font-mono"
                      />
                    </div>

                    <div className="flex justify-end">
                      <button
                        onClick={() => handleSave(agent)}
                        disabled={isSaving}
                        className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-50 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
                      >
                        {isSaving ? <Loader size={13} className="animate-spin" /> : isSaved ? <Check size={13} /> : <Save size={13} />}
                        {isSaving ? 'Speichere...' : isSaved ? 'Gespeichert' : 'Speichern'}
                      </button>
                    </div>

                    {/* Memory Management */}
                    {currentTeam && (
                      <div className="border-t border-border/50 pt-4 space-y-2">
                        <p className="text-xs font-semibold text-fg-muted flex items-center gap-1.5">
                          <Pin size={11} />
                          Team-Gedächtnis ({(memories[agent.role] ?? []).length} Einträge)
                        </p>
                        <div className="space-y-1 max-h-48 overflow-y-auto">
                          {(memories[agent.role] ?? []).map((m) => (
                            <div key={m.id} className="flex items-start gap-2 bg-bg-elevated rounded-lg px-2.5 py-1.5">
                              <p className="flex-1 text-xs text-fg-soft leading-relaxed">{m.summary}</p>
                              <div className="flex gap-1 shrink-0 mt-0.5">
                                <button
                                  onClick={() => handleTogglePin(agent.role as AgentRole, m.id)}
                                  className={`p-0.5 rounded transition-colors ${m.pinned ? 'text-amber-700' : 'text-fg-dim hover:text-amber-700'}`}
                                  title={m.pinned ? 'Entpinnen' : 'Anpinnen'}
                                >
                                  <Pin size={11} />
                                </button>
                                <button
                                  onClick={() => handleDeleteMemory(agent.role as AgentRole, m.id)}
                                  className="p-0.5 text-fg-dim hover:text-red-700 rounded transition-colors"
                                  title="Löschen"
                                >
                                  <Trash2 size={11} />
                                </button>
                              </div>
                            </div>
                          ))}
                          {(memories[agent.role] ?? []).length === 0 && (
                            <p className="text-xs text-fg-dim italic">Keine Erinnerungen.</p>
                          )}
                        </div>
                        <div className="flex gap-2">
                          <input
                            value={newMemoryText[agent.role] ?? ''}
                            onChange={(e) => setNewMemoryText((prev) => ({ ...prev, [agent.role]: e.target.value }))}
                            onKeyDown={(e) => e.key === 'Enter' && handleSaveMemory(agent.role as AgentRole)}
                            placeholder="Neue Erinnerung eingeben…"
                            maxLength={200}
                            className="flex-1 bg-bg-elevated border border-border rounded px-2.5 py-1.5 text-xs text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
                          />
                          <button
                            onClick={() => handleSaveMemory(agent.role as AgentRole)}
                            disabled={!newMemoryText[agent.role]?.trim() || savingMemory === agent.role}
                            className="flex items-center gap-1 text-xs px-2.5 py-1.5 bg-accent/20 hover:bg-accent/40 text-accent rounded disabled:opacity-40 transition-colors"
                          >
                            {savingMemory === agent.role ? <Loader size={11} className="animate-spin" /> : <Plus size={11} />}
                          </button>
                        </div>
                      </div>
                    )}
                  </div>
                )}
              </div>
            )
          })}
        </div>
      )}
    </div>
  )
}
