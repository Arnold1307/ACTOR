import { useState } from 'react'
import { ChevronDown, ChevronUp, Bot } from 'lucide-react'
import { FeatureSummaryResult, FileSummaryItem } from '../shared/types'

interface Props {
  summary: FeatureSummaryResult
  onApprove: () => void
  onRequestChanges: (message: string) => void
  loading?: boolean
}

const CHANGE_BADGE: Record<FileSummaryItem['changeType'], { label: string; className: string }> = {
  NEW:    { label: 'NEW',  className: 'text-green-700 bg-green-400/15 border-green-400/30' },
  EDIT:   { label: 'EDIT', className: 'text-blue-700 bg-blue-400/15 border-blue-400/30' },
  DELETE: { label: 'DEL',  className: 'text-red-700 bg-red-400/15 border-red-400/30' },
}

export default function FeatureSummaryBlock({ summary, onApprove, onRequestChanges, loading }: Props) {
  const [showDiff, setShowDiff] = useState(false)
  const [revisionText, setRevisionText] = useState('')
  const [showRevision, setShowRevision] = useState(false)

  function handleRevise() {
    if (!revisionText.trim()) return
    onRequestChanges(revisionText.trim())
    setRevisionText('')
    setShowRevision(false)
  }

  return (
    <div className="flex flex-col gap-3">
      {/* AI summary card */}
      <div className="bg-bg-elevated border border-border rounded-xl p-4">
        <div className="flex items-center gap-3 mb-3">
          <div className="w-8 h-8 rounded-full bg-accent flex items-center justify-center shrink-0">
            <Bot size={16} className="text-white" />
          </div>
          <div>
            <p className="text-sm font-semibold text-fg">Here's what I built</p>
            <p className="text-xs text-fg-muted">Build complete</p>
          </div>
        </div>

        <p className="text-sm text-fg-soft leading-relaxed mb-4">{summary.prose}</p>

        {/* Changed files */}
        <p className="text-[10px] font-semibold text-fg-muted uppercase tracking-wider mb-2">
          Changed files ({summary.files.length})
        </p>
        <div className="flex flex-col gap-1.5 mb-3">
          {summary.files.map((f, i) => {
            const badge = CHANGE_BADGE[f.changeType]
            return (
              <div key={i} className="flex items-center gap-2.5 px-2.5 py-1.5 bg-bg-surface rounded-lg">
                <span className={`text-[10px] font-bold border rounded px-1.5 py-0.5 shrink-0 ${badge.className}`}>
                  {badge.label}
                </span>
                <code className="text-xs text-fg flex-1 truncate">{f.path}</code>
                {f.description && (
                  <span className="text-xs text-fg-muted truncate max-w-[180px]">{f.description}</span>
                )}
              </div>
            )
          })}
        </div>

        {/* Expand raw diffs */}
        <button
          onClick={() => setShowDiff(!showDiff)}
          className="flex items-center gap-2 w-full border border-dashed border-border rounded-lg px-3 py-2 text-xs text-fg-muted hover:text-fg-soft hover:border-accent/40 transition-colors"
        >
          {showDiff ? <ChevronUp size={13} /> : <ChevronDown size={13} />}
          {showDiff ? 'Hide raw code changes' : 'View raw code changes'}
        </button>

        {showDiff && (
          <div className="mt-3 text-xs text-fg-muted italic">
            (Raw diff view — wired in by SkillTicketDetailModal in M2)
          </div>
        )}
      </div>

      {/* Revision input */}
      {showRevision ? (
        <div className="flex gap-2">
          <input
            autoFocus
            className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
            placeholder="Describe what to change — e.g. 'Also add Google sign-in'"
            value={revisionText}
            onChange={(e) => setRevisionText(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && handleRevise()}
          />
          <button
            onClick={handleRevise}
            disabled={!revisionText.trim()}
            className="px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40"
          >
            Send
          </button>
          <button
            onClick={() => setShowRevision(false)}
            className="px-3 py-2 bg-bg-elevated border border-border rounded-lg text-sm text-fg-muted hover:text-fg transition-colors"
          >
            Cancel
          </button>
        </div>
      ) : (
        <button
          onClick={() => setShowRevision(true)}
          className="text-sm text-fg-muted hover:text-fg-soft text-left transition-colors"
        >
          + Ask AI to revise…
        </button>
      )}

      {/* Action buttons */}
      <div className="flex justify-between items-center gap-3 pt-1">
        <button
          onClick={() => setShowRevision(true)}
          className="flex-1 py-2.5 border border-red-500/40 text-red-700 rounded-xl text-sm font-semibold hover:bg-red-500/10 transition-colors"
        >
          ✗ Request Changes
        </button>
        <button
          onClick={onApprove}
          disabled={loading}
          className="flex-1 py-2.5 bg-accent text-white rounded-xl text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-50"
        >
          {loading ? '…' : '✓ Approve & Create PR →'}
        </button>
      </div>
    </div>
  )
}
