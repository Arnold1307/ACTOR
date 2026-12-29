import { useState } from 'react'
import { ChevronRight, ChevronDown, FileText, File, Folder, FolderOpen, Plus, Upload } from 'lucide-react'
import { TeamDocument, DocumentScope } from '../shared/types'

interface Props {
  documents: TeamDocument[]
  selectedId: string | null
  canCreate: (scope: DocumentScope) => boolean
  onSelect: (doc: TeamDocument) => void
  onNewDocument: (scope: DocumentScope, folderPath?: string) => void
  onUpload: (scope: DocumentScope, folderPath?: string) => void
}

interface TreeNode {
  folder: string | null
  docs: TeamDocument[]
}

const SCOPE_LABELS: Record<DocumentScope, string> = {
  COMPANY: 'Unternehmen',
  TEAM: 'Team',
  GROUP: 'Gruppe',
  PERSONAL: 'Persönlich',
}

const SCOPE_ORDER: DocumentScope[] = ['COMPANY', 'TEAM', 'PERSONAL']

function buildTree(docs: TeamDocument[]): Record<string, TreeNode[]> {
  const result: Record<string, TreeNode[]> = {}

  for (const scope of SCOPE_ORDER) {
    const scopeDocs = docs.filter((d) => d.scope === scope)
    const folderMap = new Map<string, TeamDocument[]>()

    for (const doc of scopeDocs) {
      const key = doc.folderPath ?? ''
      if (!folderMap.has(key)) folderMap.set(key, [])
      folderMap.get(key)!.push(doc)
    }

    const nodes: TreeNode[] = []
    const sortedKeys = Array.from(folderMap.keys()).sort()
    for (const k of sortedKeys) {
      nodes.push({ folder: k || null, docs: folderMap.get(k)! })
    }
    result[scope] = nodes
  }

  return result
}

export default function DocFileTree({ documents, selectedId, canCreate, onSelect, onNewDocument, onUpload }: Props) {
  const [expandedScopes, setExpandedScopes] = useState<Set<string>>(new Set(['TEAM', 'PERSONAL']))
  const [expandedFolders, setExpandedFolders] = useState<Set<string>>(new Set())
  const [hoveredScope, setHoveredScope] = useState<string | null>(null)

  const tree = buildTree(documents)

  function toggleScope(scope: string) {
    setExpandedScopes((prev) => {
      const next = new Set(prev)
      next.has(scope) ? next.delete(scope) : next.add(scope)
      return next
    })
  }

  function toggleFolder(key: string) {
    setExpandedFolders((prev) => {
      const next = new Set(prev)
      next.has(key) ? next.delete(key) : next.add(key)
      return next
    })
  }

  return (
    <div className="flex flex-col h-full select-none">
      <div className="px-3 py-2 border-b border-border flex items-center justify-between">
        <span className="text-xs font-semibold text-fg-muted uppercase tracking-wider">Dokumente</span>
      </div>

      <div className="flex-1 overflow-y-auto py-1">
        {SCOPE_ORDER.map((scope) => {
          const nodes = tree[scope] ?? []
          const totalDocs = nodes.reduce((s, n) => s + n.docs.length, 0)
          const isExpanded = expandedScopes.has(scope)

          return (
            <div key={scope}>
              <div
                className="flex items-center gap-1 px-2 py-1.5 cursor-pointer group hover:bg-bg-elevated rounded mx-1"
                onClick={() => toggleScope(scope)}
                onMouseEnter={() => setHoveredScope(scope)}
                onMouseLeave={() => setHoveredScope(null)}
              >
                <span className="text-fg-muted w-3.5 shrink-0">
                  {isExpanded ? <ChevronDown size={12} /> : <ChevronRight size={12} />}
                </span>
                <span className="text-xs font-medium text-fg-muted flex-1">{SCOPE_LABELS[scope]}</span>
                <span className="text-[10px] text-fg-dim mr-1">{totalDocs}</span>
                {hoveredScope === scope && canCreate(scope) && (
                  <div className="flex gap-1" onClick={(e) => e.stopPropagation()}>
                    <button
                      title="Neues Dokument"
                      onClick={() => onNewDocument(scope)}
                      className="p-0.5 rounded hover:text-accent text-fg-dim transition-colors"
                    >
                      <Plus size={11} />
                    </button>
                    <button
                      title="Datei hochladen"
                      onClick={() => onUpload(scope)}
                      className="p-0.5 rounded hover:text-accent text-fg-dim transition-colors"
                    >
                      <Upload size={11} />
                    </button>
                  </div>
                )}
              </div>

              {isExpanded && (
                <div className="ml-3">
                  {nodes.length === 0 && (
                    <div className="px-3 py-1 text-[11px] text-fg-dim italic">Leer</div>
                  )}
                  {nodes.map((node) => {
                    if (!node.folder) {
                      return node.docs.map((doc) => (
                        <DocRow
                          key={doc.id}
                          doc={doc}
                          selected={selectedId === doc.id}
                          onSelect={onSelect}
                          indent={0}
                        />
                      ))
                    }

                    const folderKey = `${scope}:${node.folder}`
                    const isFolderOpen = expandedFolders.has(folderKey)

                    return (
                      <div key={node.folder}>
                        <div
                          className="flex items-center gap-1.5 px-2 py-1 cursor-pointer hover:bg-bg-elevated rounded mx-1 group"
                          onClick={() => toggleFolder(folderKey)}
                        >
                          <span className="text-fg-muted">
                            {isFolderOpen ? <FolderOpen size={12} /> : <Folder size={12} />}
                          </span>
                          <span className="text-[12px] text-fg-muted flex-1 truncate">{node.folder}</span>
                          <span className="text-[10px] text-fg-dim">{node.docs.length}</span>
                        </div>
                        {isFolderOpen &&
                          node.docs.map((doc) => (
                            <DocRow
                              key={doc.id}
                              doc={doc}
                              selected={selectedId === doc.id}
                              onSelect={onSelect}
                              indent={1}
                            />
                          ))}
                      </div>
                    )
                  })}
                </div>
              )}
            </div>
          )
        })}
      </div>
    </div>
  )
}

function DocRow({
  doc,
  selected,
  onSelect,
  indent,
}: {
  doc: TeamDocument
  selected: boolean
  onSelect: (d: TeamDocument) => void
  indent: number
}) {
  return (
    <div
      className={`flex items-center gap-1.5 px-2 py-1 cursor-pointer rounded mx-1 transition-colors text-[12px] truncate
        ${selected ? 'bg-accent/20 text-accent' : 'text-fg-muted hover:bg-bg-elevated hover:text-fg'}`}
      style={{ paddingLeft: indent * 12 + 8 }}
      onClick={() => onSelect(doc)}
      title={doc.title}
    >
      {doc.sourceType === 'FILE' ? (
        <File size={11} className="shrink-0 text-blue-700" />
      ) : (
        <FileText size={11} className="shrink-0 text-emerald-700" />
      )}
      <span className="truncate">{doc.title}</span>
      {doc.outgoingLinkCount > 0 && (
        <span className="ml-auto text-[10px] text-fg-dim shrink-0">{doc.outgoingLinkCount}</span>
      )}
    </div>
  )
}
