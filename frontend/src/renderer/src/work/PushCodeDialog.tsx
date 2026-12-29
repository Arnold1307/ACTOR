import { useState } from 'react'
import { X, GitBranch } from 'lucide-react'

interface Props {
  defaultBranch?: string
  onConfirm: (branchName: string) => void
  onCancel: () => void
  pushing: boolean
  error?: string | null
}

export default function PushCodeDialog({ defaultBranch = '', onConfirm, onCancel, pushing, error }: Props) {
  const [branch, setBranch] = useState(defaultBranch)

  return (
    <div className="fixed inset-0 bg-black/60 flex items-center justify-center z-50">
      <div className="bg-bg-surface border border-border rounded-xl shadow-2xl w-full max-w-sm p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <GitBranch size={16} className="text-emerald-700" />
            <h3 className="text-sm font-semibold text-fg">Branch benennen</h3>
          </div>
          <button onClick={onCancel} className="text-fg-muted hover:text-fg-soft transition-colors">
            <X size={15} />
          </button>
        </div>

        <div>
          <label className="block text-xs font-medium text-fg-muted mb-1.5">Branch-Name</label>
          <input
            autoFocus
            value={branch}
            onChange={(e) => setBranch(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter' && branch.trim() && !pushing) onConfirm(branch.trim())
              if (e.key === 'Escape') onCancel()
            }}
            placeholder="feature/mein-feature"
            className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg font-mono placeholder-fg-dim focus:outline-none focus:border-accent"
          />
          <p className="mt-1 text-[10px] text-fg-dim">
            Leer lassen für automatischen Namen
          </p>
          {error && <p className="mt-1 text-[11px] text-red-700">{error}</p>}
        </div>

        <div className="flex gap-2 justify-end">
          <button
            onClick={onCancel}
            disabled={pushing}
            className="px-3 py-1.5 text-xs text-fg-muted hover:text-fg border border-border rounded-lg transition-colors disabled:opacity-50"
          >
            Abbrechen
          </button>
          <button
            onClick={() => onConfirm(branch.trim())}
            disabled={pushing}
            className="px-4 py-1.5 text-xs font-medium bg-emerald-700 hover:bg-emerald-600 text-white rounded-lg transition-colors disabled:opacity-50 flex items-center gap-1.5"
          >
            <GitBranch size={12} />
            {pushing ? 'Wird gepusht…' : 'Pushen'}
          </button>
        </div>
      </div>
    </div>
  )
}
