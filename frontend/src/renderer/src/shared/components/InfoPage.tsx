import { DATA } from '../dataPalette'
import { useNavigate } from 'react-router-dom'
import {
  Bot, FileText, Kanban, GitBranch, Shield, Zap,
  Crown, Star, Code2, BarChart3, User, ChevronRight,
} from 'lucide-react'
import { useAppStore } from '../store/useAppStore'
import { AgentRole } from '../types'
import { AGENT_ROLE_META } from '../agentMeta'

/* ── small helpers ── */

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="space-y-3">
      <h2 className="text-base font-semibold text-fg border-b border-border pb-2">{title}</h2>
      {children}
    </section>
  )
}

function Card({ children, className = '' }: { children: React.ReactNode; className?: string }) {
  return (
    <div className={`bg-bg-surface border border-border rounded-xl p-4 ${className}`}>
      {children}
    </div>
  )
}

/* ── Role card ── */

interface RoleCardProps {
  icon: React.ReactNode
  color: string
  name: string
  badge: string
  desc: string
  permissions: string[]
}

function RoleCard({ icon, color, name, badge, desc, permissions }: RoleCardProps) {
  return (
    <Card>
      <div className="flex items-start gap-3 mb-3">
        <div className="w-9 h-9 rounded-lg flex items-center justify-center shrink-0" style={{ backgroundColor: `${color}22` }}>
          <span style={{ color }}>{icon}</span>
        </div>
        <div className="flex-1 min-w-0">
          <div className="flex items-center gap-2 flex-wrap">
            <span className="text-sm font-semibold text-fg">{name}</span>
            <span className="text-[10px] px-1.5 py-0.5 rounded font-mono font-medium border" style={{ color, borderColor: `${color}44`, backgroundColor: `${color}18` }}>{badge}</span>
          </div>
          <p className="text-xs text-fg-muted mt-0.5 leading-relaxed">{desc}</p>
        </div>
      </div>
      <ul className="space-y-1.5">
        {permissions.map((p) => (
          <li key={p} className="flex items-start gap-2 text-xs text-fg-muted">
            <ChevronRight size={11} className="mt-0.5 shrink-0 text-fg-dim" />
            {p}
          </li>
        ))}
      </ul>
    </Card>
  )
}

/* ── Agent card ── */

interface AgentCardProps {
  id: string
  name: string
  role: AgentRole
  desc: string
  onClick: () => void
}

function AgentCard({ name, role, desc, onClick }: AgentCardProps) {
  const meta = AGENT_ROLE_META[role]

  return (
    <div
      onClick={onClick}
      className="flex items-start gap-3 p-3 rounded-lg bg-bg-elevated border border-border cursor-pointer hover:border-border-strong hover:bg-bg-hover transition-colors"
    >
      <div className="w-8 h-8 rounded-lg flex items-center justify-center shrink-0" style={{ backgroundColor: `${meta.color}22` }}>
        <span style={{ color: meta.color }}><meta.Icon size={15} /></span>
      </div>
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2 flex-wrap">
          <span className="text-xs font-semibold text-fg">{name}</span>
          <span className="text-[10px] text-fg-muted font-mono">{role}</span>
        </div>
        <p className="text-xs text-fg-muted mt-0.5 leading-relaxed">{desc}</p>
      </div>
      <ChevronRight size={13} className="text-fg-dim shrink-0 mt-0.5" />
    </div>
  )
}

/* ── Main page ── */

export default function InfoPage() {
  const { agents } = useAppStore()
  const navigate = useNavigate()

  return (
    <div className="h-full overflow-y-auto">
      <div className="max-w-3xl mx-auto px-6 py-8 space-y-10">

        {/* Header */}
        <div>
          <h1 className="text-2xl font-bold text-fg tracking-tight">ACTOR</h1>
          <p className="text-sm text-fg-muted mt-1">Agentic Collaboration Tool for Organized Runtimes</p>
        </div>

        {/* Overview */}
        <Section title="Was ist ACTOR?">
          <Card>
            <p className="text-sm text-fg-soft leading-relaxed">
              ACTOR ist eine Desktop-Applikation für Software-Teams, die klassisches Scrum-Projektmanagement
              mit KI-Agenten verbindet. Jede Aufgabe durchläuft einen Kanban-Workflow — an jeder Station
              steht ein spezialisierter KI-Agent bereit, der die Arbeit analysiert, Code generiert,
              Tests entwirft oder Sicherheitsreviews durchführt.
            </p>
            <div className="mt-4 grid grid-cols-3 gap-3 text-center">
              {[
                { icon: <Kanban size={18} />, label: 'Kanban + Sprints', color: DATA.violet },
                { icon: <Bot size={18} />, label: 'KI-Agenten', color: DATA.blue },
                { icon: <GitBranch size={18} />, label: 'VCS-Integration', color: DATA.green },
              ].map(({ icon, label, color }) => (
                <div key={label} className="bg-bg-elevated rounded-lg p-3 border border-border flex flex-col items-center gap-2">
                  <span style={{ color }}>{icon}</span>
                  <span className="text-xs text-fg-muted">{label}</span>
                </div>
              ))}
            </div>
          </Card>
        </Section>

        {/* Team Roles */}
        <Section title="Team-Rollen">
          <p className="text-xs text-fg-muted">
            Jedes Mitglied hat pro Team genau eine Rolle. Die Rolle steuert, welche Aktionen erlaubt sind.
            Daneben gibt es eine globale System-Rolle (USER · TEAM_ADMIN · ADMIN) unabhängig davon.
          </p>

          <div className="grid grid-cols-1 gap-3">

            <RoleCard
              icon={<Crown size={16} />}
              color={DATA.amber}
              name="Scrum Master"
              badge="SCRUM_MASTER"
              desc="Verantwortlich für den Scrum-Prozess und die Sprints. Kümmert sich darum, dass das Team ungehindert arbeiten kann."
              permissions={[
                'Sprint starten (Status PLANNED → ACTIVE)',
                'Sprint abschließen und automatisches Retro-Dokument erzeugen',
                'Sprint-Planung durchführen — KI-Vorschläge aus dem Backlog auswählen',
                'Nächsten Sprint planen und Tasks aus dem Backlog zuweisen',
                'Alle weiteren Team-Aktionen wie ein normales Mitglied',
              ]}
            />

            <RoleCard
              icon={<Star size={16} />}
              color={DATA.violet}
              name="Product Owner"
              badge="PRODUCT_OWNER"
              desc="Verantwortlich für das Produkt-Backlog und die Prioritäten. Definiert, was gebaut wird."
              permissions={[
                'Dokumente im Team anlegen (Produktdokumentation, Anforderungen)',
                'Backlog-Priorisierung: Tasks nach Wichtigkeit sortieren',
                'Tasks mit Referenz-Dokumenten verknüpfen',
                'Beschreibungen und Prioritäten von Backlog-Tasks bearbeiten',
                'Alle weiteren Team-Aktionen wie ein normales Mitglied',
              ]}
            />

            <RoleCard
              icon={<Code2 size={16} />}
              color={DATA.green}
              name="Developer"
              badge="DEVELOPER"
              desc="Implementiert die Tasks. Arbeitet hauptsächlich in der Coder-Spalte des Kanban-Boards."
              permissions={[
                'Tasks in den Kanban-Spalten bearbeiten und verschieben',
                'KI-Coder-Agenten triggern: Branch erstellen, Code generieren, PR öffnen',
                'VCS-Verbindungen nutzen (GitHub / GitLab / Bitbucket)',
                'Kommentare hinterlassen und Agenten Nachrichten schicken',
                'Tasks sich selbst oder anderen zuweisen',
              ]}
            />

            <RoleCard
              icon={<BarChart3 size={16} />}
              color={DATA.blue}
              name="Business Analyst"
              badge="BUSINESS_ANALYST"
              desc="Analysiert Anforderungen und übersetzt Geschäftsziele in technische Tasks."
              permissions={[
                'Anforderungen formulieren und Tasks in REQUIREMENT_ENGINEER-Spalte bearbeiten',
                'KI-Analyse-Agenten nutzen (Requirements Engineer, Analyst)',
                'Dokumente als Kontext-Referenz an Tasks hängen',
                'Kommentare und Analysen hinterlassen',
                'Alle weiteren Team-Aktionen wie ein normales Mitglied',
              ]}
            />

            <RoleCard
              icon={<User size={16} />}
              color={DATA.slate}
              name="Member"
              badge="MEMBER"
              desc="Standard-Rolle für alle Team-Mitglieder ohne spezielles Scrum-Profil."
              permissions={[
                'Tasks ansehen, kommentieren und bearbeiten',
                'KI-Agenten auf Tasks anwenden',
                'Tasks sich selbst zuweisen',
                'Nachrichten im Team-Chat senden und lesen',
                'Dokumente ansehen (gemäß Sichtbarkeitsregeln)',
              ]}
            />

          </div>
        </Section>

        {/* Workflow */}
        <Section title="Typischer Sprint-Ablauf">
          <Card>
            <ol className="space-y-4">
              {[
                { step: '1', actor: 'Product Owner', color: DATA.violet, text: 'Legt Tasks im Backlog an und verknüpft sie mit Anforderungs-Dokumenten. Priorisiert nach Businesswert.' },
                { step: '2', actor: 'Scrum Master', color: DATA.amber, text: 'Öffnet die Sprint-Planung, wählt Tasks aus dem Backlog (KI-Vorschläge verfügbar) und startet den Sprint.' },
                { step: '3', actor: 'Developer / BA', color: DATA.green, text: 'Bearbeitet Tasks im Kanban-Board. Schiebt Karten durch die Spalten — jede Spalte aktiviert den passenden KI-Agenten.' },
                { step: '4', actor: 'Developer', color: DATA.green, text: 'Triggert den Coder-Agenten: Branch wird erstellt, Code generiert und ein Pull Request zum VCS gepusht.' },
                { step: '5', actor: 'Scrum Master', color: DATA.amber, text: 'Schließt den Sprint ab. ACTOR erzeugt automatisch ein Retrospektiv-Dokument und verschiebt offene Tasks zurück in den Backlog.' },
              ].map(({ step, actor, color, text }) => (
                <li key={step} className="flex items-start gap-3">
                  <span className="w-6 h-6 rounded-full flex items-center justify-center text-xs font-bold shrink-0 bg-bg-elevated border border-border text-fg-muted">{step}</span>
                  <div>
                    <span className="text-xs font-semibold" style={{ color }}>{actor} · </span>
                    <span className="text-xs text-fg-muted">{text}</span>
                  </div>
                </li>
              ))}
            </ol>
          </Card>
        </Section>

        {/* KI Agents */}
        <Section title="KI-Agenten & Kanban-Spalten">
          <p className="text-xs text-fg-muted">
            Jede Kanban-Spalte entspricht einem KI-Agenten. Wird ein Task in eine Spalte verschoben,
            aktiviert sich der passende Agent. Agenten nutzen RAG über alle Team-Dokumente als Kontext.
          </p>
          <div className="grid grid-cols-1 gap-2">
            {agents.length > 0 ? agents.map((agent) => (
              <AgentCard
                key={agent.id}
                id={agent.id}
                name={agent.name}
                role={agent.role}
                desc={agent.description}
                onClick={() => navigate(`/agents/${agent.id}`)}
              />
            )) : (
              <p className="text-xs text-fg-muted italic">Keine Agenten geladen.</p>
            )}
          </div>
        </Section>

        {/* Dokumente */}
        <Section title="Dokumente & Sichtbarkeit">
          <div className="grid grid-cols-2 gap-3">
            {[
              { scope: 'COMPANY', color: DATA.violet, desc: 'Alle Team-Mitglieder · Jeder kann erstellen' },
              { scope: 'TEAM', color: DATA.blue, desc: 'Alle Team-Mitglieder · Nur TEAM_ADMIN / ADMIN' },
              { scope: 'PERSONAL', color: DATA.slate, desc: 'Nur der Ersteller · Nur der Ersteller kann bearbeiten' },
            ].map(({ scope, color, desc }) => (
              <div key={scope} className="bg-bg-elevated border border-border rounded-lg p-3 flex items-start gap-2.5">
                <FileText size={14} style={{ color }} className="mt-0.5 shrink-0" />
                <div>
                  <p className="text-xs font-semibold text-fg font-mono">{scope}</p>
                  <p className="text-xs text-fg-muted mt-0.5 leading-relaxed">{desc}</p>
                </div>
              </div>
            ))}
          </div>
          <p className="text-xs text-fg-dim mt-2">
            Alle Dokumente werden automatisch in die RAG-Datenbank (pgvector) indexiert und stehen KI-Agenten als Kontext zur Verfügung.
            Sprint-Retro-Dokumente werden immer mit Scope TEAM angelegt.
          </p>
        </Section>

        {/* VCS & Connectivity */}
        <Section title="Integrations & Connectivity">
          <Card>
            <div className="space-y-3 text-xs text-fg-muted leading-relaxed">
              <p>
                <span className="text-fg font-medium">VCS-Verbindungen</span> — GitHub, GitLab oder Bitbucket.
                Der Coder-Agent nutzt die Verbindung, um automatisch einen Feature-Branch zu erstellen, Code zu committen
                und einen Pull Request zu öffnen. Access Tokens werden AES-256-verschlüsselt gespeichert.
              </p>
              <p>
                <span className="text-fg font-medium">MCP-Verbindungen</span> — Model Context Protocol (Anthropic).
                Erlaubt den Agenten, auf externe Tools zuzugreifen (GitHub-API, Jira, benutzerdefinierte Server).
                Wird unter <span className="font-mono text-fg-soft">Connectivity</span> konfiguriert.
              </p>
              <p>
                <span className="text-fg font-medium">Claude Code CLI</span> — Der Coder-Agent läuft direkt als
                Claude Code Prozess im Electron Main-Process und hat vollen Zugriff auf das Dateisystem des lokalen
                Repository-Klons.
              </p>
            </div>
          </Card>
        </Section>

        {/* Security hints */}
        <Section title="Sicherheitshinweise">
          <Card>
            <div className="flex items-start gap-3">
              <Shield size={16} className="text-emerald-700 mt-0.5 shrink-0" />
              <ul className="space-y-1.5 text-xs text-fg-muted">
                <li>JWT-Token wird sicher in <span className="font-mono text-fg-soft">electron-store</span> gespeichert — nie im Browser-LocalStorage.</li>
                <li>Alle API-Tokens (VCS, MCP) werden AES-256-verschlüsselt in der Datenbank abgelegt.</li>
                <li><span className="font-mono text-fg-soft">contextIsolation: true</span> · <span className="font-mono text-fg-soft">nodeIntegration: false</span> · <span className="font-mono text-fg-soft">sandbox: true</span> im Renderer.</li>
                <li>Kein Code mit String-Interpolation in Shell-Befehlen — ausschließlich <span className="font-mono text-fg-soft">spawn()</span>.</li>
                <li>Alle API-Eingaben werden serverseitig validiert (Spring Boot Validation + DTOs).</li>
              </ul>
            </div>
          </Card>
        </Section>

        {/* Footer */}
        <div className="flex items-center gap-2 pt-2 pb-8">
          <Zap size={13} className="text-fg-dim" />
          <p className="text-xs text-fg-dim">ACTOR v0.1.0 · Electron 45 · Spring Boot 4.1 · PostgreSQL 16 + pgvector</p>
        </div>

      </div>
    </div>
  )
}
