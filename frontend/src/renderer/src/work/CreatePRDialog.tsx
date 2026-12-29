import { useState, useEffect } from 'react'
import { X, Loader, CheckCircle2, ExternalLink, ChevronDown } from 'lucide-react'
import { VcsConnection } from '../shared/types'
import { vcsApi } from '../integration/vcs'
import { useAppStore } from '../shared/store/useAppStore'

interface Props {
  ticketTitle: string
  prDescription: string
  sourceBranch: string
  vcsConnection: VcsConnection
  onClose: () => void
  onCreated: (prUrl: string) => void
}

type DialogState = 'form' | 'loading' | 'success' | 'error'

export default function CreatePRDialog({
  ticketTitle,
  prDescription,
  sourceBranch,
  vcsConnection,
  onClose,
  onCreated,
}: Props) {
  const currentTeam = useAppStore((s) => s.currentTeam)
  const teamId = currentTeam?.id ?? ''

  const [title, setTitle] = useState(ticketTitle)
  const [description, setDescription] = useState(prDescription)
  const [targetBranch, setTargetBranch] = useState('main')
  const [branches, setBranches] = useState<string[]>(['main'])
  const [branchesLoading, setBranchesLoading] = useState(true)
  const [branchDropdownOpen, setBranchDropdownOpen] = useState(false)
  const [state, setState] = useState<DialogState>('form')
  const [prUrl, setPrUrl] = useState('')
  const [errorMsg, setErrorMsg] = useState('')

  useEffect(() => {
    vcsApi.listBranches(teamId, vcsConnection.id)
      .then((b) => {
        setBranches(b)
        if (b.length > 0 && !b.includes('main')) setTargetBranch(b[0])
      })
      .catch(() => setBranches(['main']))
      .finally(() => setBranchesLoading(false))
  }, [teamId, vcsConnection.id])

  async function handleCreate() {
    setState('loading')
    try {
      const url = await vcsApi.createPR(teamId, {
        connectionId: vcsConnection.id,
        sourceBranch,
        targetBranch,
        title,
        body: description,
      })
      setPrUrl(url)
      setState('success')
      onCreated(url)
    } catch (e: unknown) {
      setErrorMsg(e instanceof Error ? e.message : 'Failed to create PR. Check the repository connection.')
      setState('error')
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
      <div className="bg-bg-surface border border-border rounded-2xl w-full max-w-lg shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-border">
          <h2 className="text-base font-semibold text-fg">Create Pull Request</h2>
          <button onClick={onClose} className="text-fg-muted hover:text-fg-soft transition-colors">
            <X size={18} />
          </button>
        </div>

        {state === 'form' && (
          <div className="px-6 py-5 flex flex-col gap-4">
            <div>
              <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">PR Title</label>
              <input
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
            </div>

            <div>
              <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">Description</label>
              <textarea
                rows={4}
                className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent resize-none"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </div>

            <div className="flex gap-3">
              <div className="flex-1">
                <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">Source branch</label>
                <div className="bg-bg-elevated border border-border rounded-lg px-3 py-2 text-xs font-mono text-fg-muted">
                  {sourceBranch}
                </div>
              </div>
              <div className="flex-1">
                <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">Merge into</label>
                <div className="relative">
                  <button
                    onClick={() => setBranchDropdownOpen(!branchDropdownOpen)}
                    className="w-full flex items-center justify-between bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg hover:border-accent/50 transition-colors"
                  >
                    <span>{branchesLoading ? '…' : targetBranch}</span>
                    <ChevronDown size={14} className="text-fg-muted" />
                  </button>
                  {branchDropdownOpen && (
                    <div className="absolute top-full mt-1 w-full bg-bg-surface border border-border rounded-lg shadow-xl z-10 max-h-40 overflow-y-auto">
                      {branches.map((b) => (
                        <button
                          key={b}
                          onClick={() => { setTargetBranch(b); setBranchDropdownOpen(false) }}
                          className={`w-full text-left px-3 py-2 text-sm hover:bg-bg-elevated transition-colors ${b === targetBranch ? 'text-accent' : 'text-fg-soft'}`}
                        >
                          {b}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </div>

            <div className="flex justify-between items-center pt-2 border-t border-border">
              <button onClick={onClose} className="text-sm text-fg-muted hover:text-fg-soft transition-colors">
                Cancel
              </button>
              <button
                onClick={handleCreate}
                disabled={!title.trim()}
                className="flex items-center gap-2 px-5 py-2.5 bg-accent text-white rounded-xl text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40"
              >
                Push &amp; Create PR
              </button>
            </div>
          </div>
        )}

        {state === 'loading' && (
          <div className="px-6 py-12 flex flex-col items-center gap-4 text-fg-muted">
            <Loader size={32} className="animate-spin" />
            <p className="text-sm">Pushing branch and creating PR&hellip;</p>
          </div>
        )}

        {state === 'success' && (
          <div className="px-6 py-8 flex flex-col items-center gap-4 text-center">
            <div className="w-14 h-14 rounded-full bg-green-500/15 border-2 border-green-500 flex items-center justify-center">
              <CheckCircle2 size={28} className="text-green-700" />
            </div>
            <div>
              <p className="text-base font-semibold text-fg">PR created successfully</p>
              <p className="text-sm text-fg-muted mt-1">Branch pushed &middot; Pull request open &middot; Ticket moved to Done</p>
            </div>
            <div className="w-full bg-bg-elevated border border-border rounded-xl px-4 py-3 text-left">
              <p className="text-xs text-fg-muted mb-1">{vcsConnection.repoUrl}</p>
              <p className="text-sm font-semibold text-fg">{title}</p>
              <div className="flex items-center gap-2 mt-2">
                <span className="text-xs font-bold text-green-700 bg-green-400/15 border border-green-400/30 rounded-full px-2 py-0.5">Open</span>
                <span className="text-xs font-mono text-fg-muted">{sourceBranch} &rarr; {targetBranch}</span>
              </div>
            </div>
            <div className="flex gap-3 w-full">
              <a
                href={prUrl}
                target="_blank"
                rel="noreferrer"
                className="flex-1 flex items-center justify-center gap-2 py-2.5 bg-accent text-white rounded-xl text-sm font-semibold hover:bg-accent/90 transition-colors"
              >
                Open PR <ExternalLink size={14} />
              </a>
              <button
                onClick={onClose}
                className="flex-1 py-2.5 bg-bg-elevated border border-border text-fg-muted rounded-xl text-sm font-semibold hover:text-fg transition-colors"
              >
                Back to Board
              </button>
            </div>
          </div>
        )}

        {state === 'error' && (
          <div className="px-6 py-8 flex flex-col items-center gap-4 text-center">
            <p className="text-sm text-red-700">{errorMsg}</p>
            <button
              onClick={() => setState('form')}
              className="px-4 py-2 bg-bg-elevated border border-border text-fg-soft rounded-lg text-sm hover:text-fg transition-colors"
            >
              Go back
            </button>
          </div>
        )}
      </div>
    </div>
  )
}
