import { useState } from 'react'
import { ExternalLink, GitPullRequest, CheckCircle2, XCircle, Loader, Clock, Play } from 'lucide-react'
import { TaskAgentResult, PrStatusMetadata } from '../shared/types'
import { tasksApi } from './tasks'

interface Props {
  taskId: string
  result: TaskAgentResult | null
  onResultUpdated: (result: TaskAgentResult) => void
}

function PipelineBadge({ status }: { status: string | null }) {
  if (!status) return null
  if (status === 'SUCCESS') return <span className="flex items-center gap-1 text-xs text-emerald-700"><CheckCircle2 size={11} />Pipeline OK</span>
  if (status === 'FAILED')  return <span className="flex items-center gap-1 text-xs text-red-700"><XCircle size={11} />Pipeline fehlgeschlagen</span>
  if (status === 'RUNNING') return <span className="flex items-center gap-1 text-xs text-blue-700"><Loader size={11} className="animate-spin" />Pipeline läuft</span>
  return <span className="flex items-center gap-1 text-xs text-fg-muted"><Clock size={11} />Pipeline ausstehend</span>
}

function PrStatusBadge({ status }: { status: string }) {
  if (status === 'MERGED') return <span className="flex items-center gap-1 text-xs text-purple-700"><CheckCircle2 size={11} />Merged</span>
  if (status === 'CLOSED') return <span className="flex items-center gap-1 text-xs text-fg-muted"><XCircle size={11} />Geschlossen</span>
  if (status === 'OPEN')   return <span className="flex items-center gap-1 text-xs text-blue-700"><GitPullRequest size={11} />Offen</span>
  return <span className="text-xs text-red-700">Fehler</span>
}

export default function DevOpsResult({ taskId, result, onResultUpdated }: Props) {
  const [creating, setCreating] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const meta = result?.metadata as PrStatusMetadata | undefined

  async function handleCreatePr() {
    setCreating(true)
    setError(null)
    try {
      const res = await tasksApi.createPr(taskId)
      onResultUpdated(res)
    } catch {
      setError('Fehler beim Erstellen des Pull Requests')
    } finally {
      setCreating(false)
    }
  }

  // Ohne PR gibt es nichts anzuzeigen; der Knopf bleibt, damit ein neuer Versuch möglich ist.
  const failed = meta?.prStatus === 'ERROR'

  if (!result || !meta || failed) {
    return (
      <div className="space-y-3">
        {failed
          ? <p role="alert" className="text-xs text-red-700">
              Der Pull Request konnte nicht erstellt werden. Bitte Verbindung und Rechte des Tokens prüfen. Der Branch {meta?.branchName} bleibt erhalten.
            </p>
          : <p className="text-xs text-fg-muted">Noch kein Pull Request erstellt.</p>}
        <button
          onClick={handleCreatePr}
          disabled={creating}
          className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-pink-100/20 hover:bg-pink-100/30 text-pink-700 border border-pink-900/40 rounded-lg transition-colors disabled:opacity-50"
        >
          {creating ? <Loader size={12} className="animate-spin" /> : <Play size={12} />}
          {creating ? 'Erstellt PR…' : failed ? 'Erneut versuchen' : 'Pull Request erstellen'}
        </button>
        {error && <p className="text-[11px] text-red-700">{error}</p>}
      </div>
    )
  }

  return (
    <div className="space-y-3">
      <div className="bg-bg-elevated rounded-lg border border-border p-3 space-y-2">
        <div className="flex items-center gap-3 flex-wrap">
          <PrStatusBadge status={meta.prStatus} />
          <PipelineBadge status={meta.pipelineStatus ?? null} />
        </div>
        <div className="flex items-center gap-2 flex-wrap text-xs text-fg-muted">
          <span className="font-mono text-fg-muted">{meta.branchName}</span>
          <span>·</span>
          <span>{meta.vcsProvider}</span>
          {meta.prNumber > 0 && <><span>·</span><span>#{meta.prNumber}</span></>}
        </div>
        {meta.mergedAt && (
          <p className="text-[10px] text-fg-dim">
            Merged: {new Date(meta.mergedAt).toLocaleString('de-DE')}
          </p>
        )}
        <p className="text-[10px] text-fg-dim">
          Zuletzt geprüft: {new Date(meta.lastCheckedAt).toLocaleString('de-DE')}
        </p>
      </div>

      <div className="flex flex-wrap gap-2">
        {meta.prUrl && (
          <button
            onClick={() => window.electron.openExternal(meta.prUrl!)}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-accent/10 hover:bg-accent/20 text-accent border border-accent/20 rounded-lg transition-colors"
          >
            <ExternalLink size={12} />
            Pull Request öffnen
          </button>
        )}
        {meta.pipelineUrl && (
          <button
            onClick={() => window.electron.openExternal(meta.pipelineUrl!)}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-bg-elevated hover:bg-bg-surface text-fg-soft border border-border rounded-lg transition-colors"
          >
            <ExternalLink size={12} />
            Pipeline öffnen
          </button>
        )}
      </div>
    </div>
  )
}
