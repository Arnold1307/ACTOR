import { useState } from 'react'
import { CheckCircle2, GitBranch, FolderOpen, Loader, ExternalLink } from 'lucide-react'
import { TaskAgentResult, DocChangesMetadata } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import { tasksApi } from './tasks'
import GitFileDiff from './GitFileDiff'
import PushCodeDialog from './PushCodeDialog'

interface Props {
  result: TaskAgentResult
  onResultUpdated: (result: TaskAgentResult) => void
}

export default function DocChangesResult({ result, onResultUpdated }: Props) {
  const { user, currentTeam } = useAppStore()
  const meta = result.metadata as DocChangesMetadata
  const [applying, setApplying] = useState(false)
  const [applyError, setApplyError] = useState<string | null>(null)
  const [applied, setApplied] = useState(false)
  const [showPushDialog, setShowPushDialog] = useState(false)
  const [pushing, setPushing] = useState(false)
  const [pushError, setPushError] = useState<string | null>(null)

  const isPushed = meta?.status === 'PUSHED'

  async function handleApplyLocal() {
    if (!meta?.docFiles?.length) return
    setApplying(true)
    setApplyError(null)
    const projectPath = user && currentTeam
      ? await window.electron.getLocalProjectPath(user.id, currentTeam.id)
      : null
    if (!projectPath) {
      setApplying(false)
      setApplyError('Kein Projektordner gewählt. Bitte zuerst unter Connectivity festlegen.')
      return
    }
    const errors: string[] = []
    for (const f of meta.docFiles) {
      if (f.changeType === 'DELETED') continue
      const res = await window.electron.writeFile(`${projectPath}/${f.path}`, f.newContent)
      if (!res.success) errors.push(f.path)
    }
    setApplying(false)
    if (errors.length) {
      setApplyError(`Fehler bei: ${errors.join(', ')}`)
    } else {
      setApplied(true)
    }
  }

  async function handlePush(branchName: string) {
    setPushing(true)
    setPushError(null)
    try {
      const res = await tasksApi.pushDocs(result.taskId, branchName || undefined)
      onResultUpdated(res)
      setShowPushDialog(false)
    } catch (err: any) {
      setPushError(err?.response?.data?.message ?? 'Fehler beim Pushen der Docs')
    } finally {
      setPushing(false)
    }
  }

  if (!meta) return null

  return (
    <div className="space-y-3">
      {/* Status */}
      <div className="flex items-center gap-2 flex-wrap">
        {isPushed ? (
          <span className="flex items-center gap-1 text-xs text-emerald-700">
            <CheckCircle2 size={12} />
            Docs gepusht
          </span>
        ) : applied ? (
          <span className="flex items-center gap-1 text-xs text-purple-700">
            <CheckCircle2 size={12} />
            Lokal angewendet
          </span>
        ) : (
          <span className="text-xs text-amber-700">Ausstehend</span>
        )}
        {meta.coderBranchName && (
          <>
            <span className="text-xs text-fg-dim">·</span>
            <span className="flex items-center gap-1 text-xs font-mono text-fg-muted">
              <GitBranch size={11} />
              {meta.coderBranchName}
            </span>
          </>
        )}
      </div>

      {/* File diffs */}
      {meta.docFiles?.length > 0 && (
        <GitFileDiff files={meta.docFiles} />
      )}

      {/* Actions */}
      <div className="flex flex-wrap gap-2">
        {!isPushed && !applied && (
          <button
            onClick={handleApplyLocal}
            disabled={applying}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-purple-100/20 hover:bg-purple-100/30 text-purple-700 border border-purple-900/40 rounded-lg transition-colors disabled:opacity-50"
          >
            {applying ? <Loader size={12} className="animate-spin" /> : <FolderOpen size={12} />}
            Lokal anwenden
          </button>
        )}
        {!isPushed && (
          <button
            onClick={() => setShowPushDialog(true)}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-emerald-100/20 hover:bg-emerald-100/30 text-emerald-700 border border-emerald-900/40 rounded-lg transition-colors"
          >
            <GitBranch size={12} />
            Zu Branch pushen
          </button>
        )}
        {isPushed && meta.branchUrl && (
          <button
            onClick={() => window.electron.openExternal(meta.branchUrl!)}
            className="flex items-center gap-1.5 text-xs font-medium px-3 py-1.5 bg-bg-elevated text-fg-soft border border-border rounded-lg transition-colors"
          >
            <ExternalLink size={12} />
            Branch öffnen
          </button>
        )}
      </div>

      {applyError && <p className="text-[11px] text-red-700">{applyError}</p>}
      {pushError && <p className="text-[11px] text-red-700">{pushError}</p>}

      {showPushDialog && (
        <PushCodeDialog
          defaultBranch={meta.coderBranchName ?? ''}
          onConfirm={handlePush}
          onCancel={() => setShowPushDialog(false)}
          pushing={pushing}
          error={pushError}
        />
      )}
    </div>
  )
}
