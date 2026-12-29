import { useState } from 'react'
import { ChevronDown, ChevronRight, FilePlus, FileEdit, FileX } from 'lucide-react'
import { CodeFileEntry, DocFileEntry } from '../shared/types'

type FileEntry = CodeFileEntry | DocFileEntry

function getContent(entry: FileEntry): string {
  if ('content' in entry) return entry.content
  return entry.newContent
}

interface Props {
  files: FileEntry[]
}

function changeTypeStyle(type: 'ADDED' | 'MODIFIED' | 'DELETED') {
  if (type === 'ADDED')    return { icon: FilePlus,  cls: 'text-emerald-700', label: 'NEU' }
  if (type === 'DELETED')  return { icon: FileX,     cls: 'text-red-700',     label: 'GELÖSCHT' }
  return                          { icon: FileEdit,  cls: 'text-amber-700',   label: 'GEÄNDERT' }
}

function DiffLine({ line }: { line: string }) {
  if (line.startsWith('+')) return <span className="block bg-emerald-100/20 text-emerald-700">{line}</span>
  if (line.startsWith('-')) return <span className="block bg-red-100/20 text-red-700">{line}</span>
  return <span className="block text-fg-muted">{line}</span>
}

export default function GitFileDiff({ files }: Props) {
  const [open, setOpen] = useState<Set<string>>(new Set())

  function toggle(path: string) {
    setOpen((prev) => {
      const next = new Set(prev)
      if (next.has(path)) next.delete(path); else next.add(path)
      return next
    })
  }

  return (
    <div className="space-y-1">
      {files.map((f) => {
        const { icon: Icon, cls, label } = changeTypeStyle(f.changeType)
        const content = getContent(f)
        const isOpen = open.has(f.path)
        return (
          <div key={f.path} className="border border-border rounded-lg overflow-hidden">
            <button
              onClick={() => toggle(f.path)}
              className="w-full flex items-center gap-2 px-3 py-2 bg-bg-elevated hover:bg-bg-surface transition-colors text-left"
            >
              {isOpen ? <ChevronDown size={13} className="text-fg-muted shrink-0" /> : <ChevronRight size={13} className="text-fg-muted shrink-0" />}
              <Icon size={13} className={`${cls} shrink-0`} />
              <span className="flex-1 text-xs text-fg-soft font-mono truncate">{f.path}</span>
              <span className={`text-[10px] font-medium px-1.5 py-0.5 rounded ${cls} bg-current/10`}>
                {label}
              </span>
            </button>
            {isOpen && (
              <pre className="text-[10px] font-mono leading-relaxed p-3 bg-bg-base overflow-x-auto max-h-72">
                {content.split('\n').map((line, i) => (
                  <DiffLine key={i} line={line} />
                ))}
              </pre>
            )}
          </div>
        )
      })}
    </div>
  )
}
