import { useState, useEffect } from 'react'
import { X, Loader, ChevronDown, Sparkles } from 'lucide-react'
import { TaskPriority, PRIORITY_TEXT } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import { tasksApi } from './tasks'

const PRIORITY_OPTIONS: TaskPriority[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL']

interface Props {
  onClose: () => void
}

export default function CreateTaskModal({ onClose }: Props) {
  const { teams, currentTeam, createTaskForTeam, documents, loadDocuments } = useAppStore()

  const [title, setTitle]             = useState('')
  const [description, setDescription] = useState('')
  const [priority, setPriority]       = useState<TaskPriority>('MEDIUM')
  const [velocity, setVelocity]       = useState<number | undefined>(undefined)
  const [teamId, setTeamId]           = useState(currentTeam?.id ?? '')
  const [documentId, setDocumentId]   = useState('')
  const [saving, setSaving]           = useState(false)
  const [generatingTitle, setGeneratingTitle] = useState(false)
  const [error, setError]             = useState<string | null>(null)

  useEffect(() => {
    if (documents.length === 0) loadDocuments()
  }, [])

  async function handleGenerateTitle() {
    if (!description.trim() || generatingTitle) return
    setGeneratingTitle(true)
    try {
      const generated = await tasksApi.generateTitle(description.trim())
      setTitle(generated)
    } finally {
      setGeneratingTitle(false)
    }
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (!description.trim()) return
    setSaving(true)
    setError(null)
    try {
      await createTaskForTeam(teamId, {
        title: title.trim() || undefined,
        description: description.trim(),
        priority,
        documentId: documentId || undefined,
        velocity,
      })
      onClose()
    } catch (err: any) {
      setError(err.response?.data?.message ?? 'Fehler beim Erstellen des Tasks')
    } finally {
      setSaving(false)
    }
  }

  const isOtherTeam = teamId !== currentTeam?.id
  const selectedTeamName = teams.find((t) => t.id === teamId)?.name

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm">
      <div className="bg-bg-surface border border-border rounded-2xl p-6 w-[500px] shadow-2xl space-y-4">

        {/* Header */}
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-fg">Task erstellen</h2>
          <button onClick={onClose} className="text-fg-muted hover:text-fg-soft transition-colors">
            <X size={16} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="space-y-4">
          {/* Title */}
          <div>
            <div className="flex items-center justify-between mb-1">
              <label className="text-xs font-medium text-fg-muted">Titel</label>
              <button
                type="button"
                onClick={handleGenerateTitle}
                disabled={!description.trim() || generatingTitle}
                className="flex items-center gap-1 text-[11px] text-accent hover:text-accent-hover disabled:opacity-40 disabled:cursor-not-allowed transition-colors"
              >
                {generatingTitle
                  ? <Loader size={11} className="animate-spin" />
                  : <Sparkles size={11} />}
                KI generieren
              </button>
            </div>
            <input
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Task-Titel..."
              autoFocus
              maxLength={50}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors"
            />
            {title && (
              <p className={`text-[10px] mt-0.5 text-right ${title.length > 45 ? 'text-amber-700' : 'text-fg-dim'}`}>
                {title.length}/50
              </p>
            )}
          </div>

          {/* Description */}
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">
              Beschreibung <span className="text-red-700">*</span>
            </label>
            <textarea
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Was soll erledigt werden? Wird als Prompt für den KI-Agenten verwendet..."
              rows={4}
              required
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent transition-colors resize-none"
            />
          </div>

          {/* Priority */}
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">Priorität</label>
            <div className="flex gap-2">
              {PRIORITY_OPTIONS.map((p) => (
                <button
                  key={p}
                  type="button"
                  onClick={() => setPriority(p)}
                  className={`flex-1 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                    priority === p
                      ? 'border-current bg-current/10'
                      : 'border-border text-fg-muted hover:text-fg-soft'
                  } ${PRIORITY_TEXT[p]}`}
                >
                  {p.charAt(0) + p.slice(1).toLowerCase()}
                </button>
              ))}
            </div>
          </div>

          {/* Velocity */}
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">
              Velocity <span className="text-fg-dim">(Story Points)</span>
            </label>
            <div className="flex gap-2">
              {([1, 2, 4, 8] as const).map((v) => (
                <button
                  key={v}
                  type="button"
                  onClick={() => setVelocity(velocity === v ? undefined : v)}
                  className={`flex-1 py-1.5 rounded-lg text-xs font-medium border transition-colors ${
                    velocity === v
                      ? 'border-accent bg-accent/10 text-accent'
                      : 'border-border text-fg-muted hover:text-fg-soft hover:border-border-strong'
                  }`}
                >
                  {v}
                </button>
              ))}
            </div>
          </div>

          {/* Team */}
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">Team</label>
            <select
              value={teamId}
              onChange={(e) => setTeamId(e.target.value)}
              className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg focus:outline-none focus:border-accent transition-colors"
            >
              {teams.map((t) => (
                <option key={t.id} value={t.id}>{t.name}</option>
              ))}
            </select>
            {isOtherTeam && selectedTeamName && (
              <p className="mt-1.5 text-xs text-amber-700/80">
                Ticket wird im Backlog von „{selectedTeamName}" erstellt.
              </p>
            )}
          </div>

          {/* Document */}
          <div>
            <label className="block text-xs font-medium text-fg-muted mb-1">
              Dokument <span className="text-fg-dim">(optional)</span>
            </label>
            <div className="relative">
              <select
                value={documentId}
                onChange={(e) => setDocumentId(e.target.value)}
                className="appearance-none w-full bg-bg-elevated border border-border rounded-lg pl-3 pr-8 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent transition-colors"
              >
                <option value="">Kein Dokument</option>
                {documents.map((d) => (
                  <option key={d.id} value={d.id}>{d.title}</option>
                ))}
              </select>
              <ChevronDown size={14} className="absolute right-2 top-1/2 -translate-y-1/2 text-fg-muted pointer-events-none" />
            </div>
          </div>

          {error && <p className="text-xs text-red-700">{error}</p>}

          {/* Actions */}
          <div className="flex justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={onClose}
              className="text-sm text-fg-muted hover:text-fg px-3 py-2 transition-colors"
            >
              Abbrechen
            </button>
            <button
              type="submit"
              disabled={saving || !description.trim() || !teamId}
              className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm font-medium px-4 py-2 rounded-lg transition-colors"
            >
              {saving && <Loader size={13} className="animate-spin" />}
              Erstellen
            </button>
          </div>
        </form>
      </div>
    </div>
  )
}
