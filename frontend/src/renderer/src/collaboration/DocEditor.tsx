import { useCallback, useEffect, useRef, useState } from 'react'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import {
  Save, Eye, Edit3, Columns, ExternalLink, Link, ArrowLeft, Loader, Trash2
} from 'lucide-react'
import { TeamDocument } from '../shared/types'
import { useAppStore } from '../shared/store/useAppStore'
import { documentsApi } from './documents'

type ViewMode = 'split' | 'edit' | 'preview'

interface Props {
  doc: TeamDocument
  teamId: string
  onBack: () => void
  onUpdated: (doc: TeamDocument) => void
  onDeleted: (docId: string) => void
  onNavigateTo: (docId: string) => void
  canEdit: boolean
}

export default function DocEditor({
  doc,
  teamId,
  onBack,
  onUpdated,
  onDeleted,
  onNavigateTo,
  canEdit,
}: Props) {
  const downloadDocumentFile = useAppStore((s) => s.downloadDocumentFile)
  const [viewMode, setViewMode] = useState<ViewMode>('split')
  const [title, setTitle] = useState(doc.title)
  const [content, setContent] = useState(doc.content ?? '')
  const [saving, setSaving] = useState(false)
  const [saved, setSaved] = useState(true)
  const [deleting, setDeleting] = useState(false)

  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null)
  const docIdRef = useRef(doc.id)

  // Reset state when doc changes
  useEffect(() => {
    docIdRef.current = doc.id
    setTitle(doc.title)
    setContent(doc.content ?? '')
    setSaved(true)
    if (debounceRef.current) clearTimeout(debounceRef.current)
  }, [doc.id])

  const persistSave = useCallback(
    async (currentTitle: string, currentContent: string) => {
      if (!canEdit) return
      setSaving(true)
      try {
        const updated = await documentsApi.updateDocument(
          teamId,
          docIdRef.current,
          currentTitle,
          currentContent,
          doc.folderPath
        )
        setSaved(true)
        onUpdated(updated)
      } catch {
        // silent — user sees the unsaved dot
      } finally {
        setSaving(false)
      }
    },
    [canEdit, teamId, doc.folderPath, onUpdated]
  )

  function scheduleAutoSave(newTitle: string, newContent: string) {
    setSaved(false)
    if (debounceRef.current) clearTimeout(debounceRef.current)
    debounceRef.current = setTimeout(() => {
      persistSave(newTitle, newContent)
    }, 1500)
  }

  function handleTitleChange(v: string) {
    setTitle(v)
    scheduleAutoSave(v, content)
  }

  function handleContentChange(v: string) {
    setContent(v)
    scheduleAutoSave(title, v)
  }

  async function handleDelete() {
    if (!window.confirm(`"${doc.title}" wirklich löschen?`)) return
    setDeleting(true)
    try {
      await documentsApi.delete(teamId, doc.id)
      onDeleted(doc.id)
    } finally {
      setDeleting(false)
    }
  }

  const showLinks = doc.linksTo.length > 0 || doc.linkedFrom.length > 0

  return (
    <div className="flex flex-col h-full">
      {/* Header */}
      <div className="flex items-center gap-2 px-4 py-2 border-b border-border shrink-0">
        <button
          onClick={onBack}
          className="p-1 rounded hover:bg-bg-elevated text-fg-muted hover:text-fg-soft transition-colors"
          title="Zurück"
        >
          <ArrowLeft size={15} />
        </button>

        <input
          value={title}
          onChange={(e) => handleTitleChange(e.target.value)}
          disabled={!canEdit}
          className="flex-1 bg-transparent text-fg font-semibold text-sm focus:outline-none placeholder-fg-dim disabled:cursor-default"
          placeholder="Titel…"
        />

        <div className="flex items-center gap-1 ml-auto shrink-0">
          {/* Save indicator */}
          {canEdit && (
            <span className="flex items-center gap-1 text-[11px] text-fg-dim w-14 justify-end">
              {saving ? (
                <><Loader size={11} className="animate-spin" /> Speichern</>
              ) : saved ? (
                <><Save size={11} className="text-emerald-700" /> Gespeichert</>
              ) : (
                <><span className="w-1.5 h-1.5 rounded-full bg-amber-400 inline-block" /> Ungespeichert</>
              )}
            </span>
          )}

          {doc.fileUrl && (
            <button
              type="button"
              onClick={() => downloadDocumentFile(doc.id, doc.title)}
              className="p-1.5 rounded hover:bg-bg-elevated text-fg-muted hover:text-fg-soft transition-colors"
              title="Originaldatei herunterladen"
            >
              <ExternalLink size={13} />
            </button>
          )}

          {/* View mode toggle */}
          <div className="flex border border-border rounded overflow-hidden ml-2">
            {([['split', <Columns size={12} />, 'Split'], ['edit', <Edit3 size={12} />, 'Editor'], ['preview', <Eye size={12} />, 'Vorschau']] as const).map(
              ([mode, icon, label]) => (
                <button
                  key={mode}
                  onClick={() => setViewMode(mode as ViewMode)}
                  title={label as string}
                  className={`px-2 py-1 transition-colors ${
                    viewMode === mode
                      ? 'bg-accent/20 text-accent'
                      : 'text-fg-muted hover:text-fg-soft hover:bg-bg-elevated'
                  }`}
                >
                  {icon}
                </button>
              )
            )}
          </div>

          {canEdit && (
            <button
              onClick={handleDelete}
              disabled={deleting}
              className="p-1.5 rounded hover:bg-red-100/30 text-fg-dim hover:text-red-700 transition-colors ml-1"
              title="Löschen"
            >
              {deleting ? <Loader size={13} className="animate-spin" /> : <Trash2 size={13} />}
            </button>
          )}
        </div>
      </div>

      {/* Editor area */}
      <div className="flex flex-1 overflow-hidden">
        {/* Editor pane */}
        {(viewMode === 'split' || viewMode === 'edit') && (
          <div className={`flex flex-col ${viewMode === 'split' ? 'w-1/2 border-r border-border' : 'w-full'}`}>
            <textarea
              value={content}
              onChange={(e) => handleContentChange(e.target.value)}
              disabled={!canEdit}
              placeholder="Markdown schreiben… [[Wiki-Links]] werden unterstützt."
              className="flex-1 bg-bg-elevated text-fg-soft text-sm font-mono p-4 resize-none focus:outline-none placeholder-fg-dim disabled:cursor-default leading-relaxed"
              spellCheck={false}
            />
          </div>
        )}

        {/* Preview pane */}
        {(viewMode === 'split' || viewMode === 'preview') && (
          <div className={`overflow-y-auto ${viewMode === 'split' ? 'w-1/2' : 'w-full'}`}>
            <div className="p-5">
              {content ? (
                <ReactMarkdown
                  remarkPlugins={[remarkGfm]}
                  components={{
                    a({ href, children }) {
                      // Handle doc://uuid internal links
                      if (href?.startsWith('doc://')) {
                        const docId = href.replace('doc://', '')
                        return (
                          <button
                            onClick={() => onNavigateTo(docId)}
                            className="text-violet-700 hover:text-violet-700 underline decoration-dotted cursor-pointer transition-colors inline"
                          >
                            {children}
                          </button>
                        )
                      }
                      return (
                        <a
                          href={href}
                          target="_blank"
                          rel="noreferrer"
                          className="text-blue-700 hover:text-blue-700 underline"
                        >
                          {children}
                        </a>
                      )
                    },
                    h1: ({ children }) => (
                      <h1 className="text-xl font-bold text-fg mt-6 mb-3 pb-2 border-b border-border">
                        {children}
                      </h1>
                    ),
                    h2: ({ children }) => (
                      <h2 className="text-lg font-semibold text-fg mt-5 mb-2">{children}</h2>
                    ),
                    h3: ({ children }) => (
                      <h3 className="text-base font-semibold text-fg mt-4 mb-2">{children}</h3>
                    ),
                    p: ({ children }) => (
                      <p className="text-fg-soft text-sm leading-relaxed mb-3">{children}</p>
                    ),
                    pre: ({ children }) => (
                      <pre className="bg-bg-elevated rounded-lg p-3 overflow-x-auto mb-3">{children}</pre>
                    ),
                    code({ className, children, ...props }: any) {
                      const isBlock = /language-/.test(className ?? '')
                      return isBlock ? (
                        <code className="text-fg-soft text-[12px] font-mono" {...props}>{children}</code>
                      ) : (
                        <code className="bg-bg-elevated text-emerald-700 px-1 py-0.5 rounded text-[12px] font-mono" {...props}>
                          {children}
                        </code>
                      )
                    },
                    ul: ({ children }) => <ul className="list-disc list-inside text-fg-soft text-sm mb-3 space-y-1 pl-2">{children}</ul>,
                    ol: ({ children }) => <ol className="list-decimal list-inside text-fg-soft text-sm mb-3 space-y-1 pl-2">{children}</ol>,
                    li: ({ children }) => <li className="leading-relaxed">{children}</li>,
                    blockquote: ({ children }) => (
                      <blockquote className="border-l-2 border-accent pl-3 my-3 text-fg-muted text-sm italic">
                        {children}
                      </blockquote>
                    ),
                    table: ({ children }) => (
                      <div className="overflow-x-auto mb-3">
                        <table className="w-full text-sm border-collapse">{children}</table>
                      </div>
                    ),
                    th: ({ children }) => (
                      <th className="border border-border px-3 py-1.5 text-left text-xs font-semibold text-fg-soft bg-bg-elevated">
                        {children}
                      </th>
                    ),
                    td: ({ children }) => (
                      <td className="border border-border px-3 py-1.5 text-fg-muted text-xs">{children}</td>
                    ),
                    hr: () => <hr className="border-border my-4" />,
                  }}
                >
                  {content}
                </ReactMarkdown>
              ) : (
                <p className="text-fg-dim text-sm italic">Noch kein Inhalt.</p>
              )}
            </div>
          </div>
        )}
      </div>

      {/* Links panel */}
      {showLinks && (
        <div className="border-t border-border px-4 py-2 shrink-0 flex gap-6">
          {doc.linksTo.length > 0 && (
            <div>
              <span className="text-[11px] text-fg-muted font-medium uppercase tracking-wide mr-2">
                <Link size={10} className="inline mr-1" />
                Verlinkt auf
              </span>
              {doc.linksTo.map((l) => (
                <button
                  key={l.id}
                  onClick={() => onNavigateTo(l.id)}
                  className="text-[11px] text-violet-700 hover:text-violet-700 mr-2 underline decoration-dotted"
                >
                  {l.title}
                </button>
              ))}
            </div>
          )}
          {doc.linkedFrom.length > 0 && (
            <div>
              <span className="text-[11px] text-fg-muted font-medium uppercase tracking-wide mr-2">
                Referenziert von
              </span>
              {doc.linkedFrom.map((l) => (
                <button
                  key={l.id}
                  onClick={() => onNavigateTo(l.id)}
                  className="text-[11px] text-violet-700 hover:text-violet-700 mr-2 underline decoration-dotted"
                >
                  {l.title}
                </button>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
