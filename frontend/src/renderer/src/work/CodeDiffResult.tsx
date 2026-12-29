import { useState } from 'react'
import { GitBranch, ExternalLink, CheckCircle2, Loader, AlertCircle } from 'lucide-react'
import { TaskAgentResult, CodeDiffMetadata } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import { tasksApi } from './tasks'
import GitFileDiff from './GitFileDiff'
import PushCodeDialog from './PushCodeDialog'

interface Props {
  result: TaskAgentResult
  onResultUpdated: (result: TaskAgentResult) => void
}

export default function CodeDiffResult({ result, onResultUpdated }: Props) {
  const meta = result.metadata as CodeDiffMetadata
  const vcsConnections = useAppStore((s) => s.vcsConnections)
  const [showDialog, setShowDialog] = useState(false)
  const [pushing, setPushing] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const isPushed = meta?.status === 'PUSHED'
  const hasGithubOrGitlab = vcsConnections.some(
    (c) => c.active && (c.provider === 'GITHUB' || c.provider === 'GITLAB')
  )

  async function handlePush(branchName: string) {
    setPushing(true)
    setError(null)
    try {
      const res = await tasksApi.pushCode(result.taskId, branchName || undefined)
      onResultUpdated(res.agentResult)
      setShowDialog(false)
    } catch (err: any) {
      setError(err?.response?.data?.message ?? 'Fehler beim Pushen des Codes')
    } finally {
      setPushing(false)
    }
  }

  function openBranchUrl() {
    if (meta?.branchUrl) window.electron.openExternal(meta.branchUrl)
  }

  if (!meta) return null

  return (
    <div className="space-y-3">
      {/* Status bar */}
      <div className="flex items-center gap-3">
        {isPushed ? (
          <div className="flex items-center gap-1.5 text-xs text-emerald-700">
            <CheckCircle2 size={13} />
            Code gepusht
          </div>
        ) : (
          <span className="text-xs text-amber-700">Ausstehend — noch nicht gepusht</span>
        )}
        <span className="text-xs text-fg-dim">·</span>
        <span className="text-xs text-fg-muted">{meta.vcsProvider}</span>
        {meta.branchName && (
          <>
            <span className="text-xs text-fg-dim">·</span>
            <span className="flex items-center gap-1 text-xs font-mono text-fg-muted">
              <GitBranch size={11} />
              {meta.branchName}
            </span>
          </>
        )}
      </div>

      {/* File list */}
      {meta.files?.length > 0 && (
        <GitFileDiff files={meta.files} />
      )}

      {/* Actions */}
      <div className="flex flex-wrap items-center gap-2">
        {!isPushed && (
          <div className="flex items-center gap-2">
            <button
              onClick={() => setShowDialog(true)}
              disabled={!hasGithubOrGitlab}
              title={
                !hasGithubOrGitlab
                  ? 'Keine aktive GitHub- oder GitLab-Verbindung vorhanden'
                  : 'Branch erstellen und Code pushen'
              }
              className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-emerald-100/20 hover:bg-emerald-100/30 text-emerald-700 border border-emerald-900/40 rounded-lg transition-colors disabled:opacity-40 disabled:cursor-not-allowed disabled:hover:bg-emerald-100/20"
            >
              <GitBranch size={12} />
              Erstellen
            </button>
            {!hasGithubOrGitlab && (
              <span className="flex items-center gap-1 text-[10px] text-amber-700/80">
                <AlertCircle size={11} />
                GitHub / GitLab VCS erforderlich
              </span>
            )}
          </div>
        )}
        {isPushed && meta.branchUrl && (
          <button
            onClick={openBranchUrl}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-bg-elevated hover:bg-bg-surface text-fg-soft border border-border rounded-lg transition-colors"
          >
            <ExternalLink size={12} />
            Branch öffnen
          </button>
        )}
        {isPushed && meta.prUrl && (
          <button
            onClick={() => window.electron.openExternal(meta.prUrl!)}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-accent/10 hover:bg-accent/20 text-accent border border-accent/20 rounded-lg transition-colors"
          >
            <ExternalLink size={12} />
            Pull Request
          </button>
        )}
      </div>

      {error && <p className="text-[11px] text-red-700">{error}</p>}

      {showDialog && (
        <PushCodeDialog
          defaultBranch={meta.branchName ?? ''}
          onConfirm={handlePush}
          onCancel={() => setShowDialog(false)}
          pushing={pushing || false}
          error={error}
        />
      )}

      {pushing && (
        <div className="flex items-center gap-2 text-xs text-fg-muted">
          <Loader size={12} className="animate-spin" />
          Branch wird erstellt und Code gepusht…
        </div>
      )}
    </div>
  )
}
