import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import {
  ChevronLeft, FileText, File, Loader, Pencil, Trash2,
  Download, ExternalLink, Check, X, Link2, ArrowRight, ArrowLeft,
  Lock, RotateCcw
} from 'lucide-react'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import type { Components } from 'react-markdown'
import { useAppStore } from '../shared/store/useAppStore'


function MarkdownContent({ content, onDocLinkClick }: {
  content: string
  onDocLinkClick: (docId: string) => void
}) {
  const components: Components = {
    a({ href, children }) {
      if (href?.startsWith('doc://')) {
        const docId = href.replace('doc://', '')
        return (
          <button
            onClick={() => onDocLinkClick(docId)}
            className="inline-flex items-center gap-1 text-violet-700 hover:text-violet-700 underline underline-offset-2 transition-colors"
          >
            <Link2 size={11} />
            {children}
          </button>
        )
      }
      return (
        <a
          href={href}
          target="_blank"
          rel="noreferrer"
          className="text-blue-700 hover:text-blue-700 underline underline-offset-2 transition-colors"
        >
          {children}
        </a>
      )
    },
    h1({ children }) {
      return <h1 className="text-2xl font-bold text-fg mt-7 mb-3 pb-2 border-b border-border">{children}</h1>
    },
    h2({ children }) {
      return <h2 className="text-xl font-semibold text-fg mt-6 mb-2">{children}</h2>
    },
    h3({ children }) {
      return <h3 className="text-lg font-medium text-fg mt-5 mb-2">{children}</h3>
    },
    h4({ children }) {
      return <h4 className="text-base font-medium text-fg-soft mt-4 mb-1">{children}</h4>
    },
    p({ children }) {
      return <p className="text-fg-soft mb-3 leading-relaxed">{children}</p>
    },
    code({ className, children, ...props }) {
      const isBlock = className?.startsWith('language-')
      if (isBlock) {
        return (
          <code className="block bg-bg-elevated border border-border rounded-lg p-4 overflow-x-auto text-sm font-mono text-emerald-700 mb-3 whitespace-pre">
            {children}
          </code>
        )
      }
      return (
        <code className="bg-bg-elevated text-emerald-700 px-1.5 py-0.5 rounded text-[0.85em] font-mono" {...props}>
          {children}
        </code>
      )
    },
    pre({ children }) {
      return <pre className="mb-3 overflow-x-auto">{children}</pre>
    },
    ul({ children }) {
      return <ul className="list-disc list-outside pl-5 text-fg-soft mb-3 space-y-1">{children}</ul>
    },
    ol({ children }) {
      return <ol className="list-decimal list-outside pl-5 text-fg-soft mb-3 space-y-1">{children}</ol>
    },
    li({ children }) {
      return <li className="leading-relaxed">{children}</li>
    },
    blockquote({ children }) {
      return (
        <blockquote className="border-l-4 border-accent/50 pl-4 text-fg-muted italic mb-3 bg-bg-elevated/50 py-1 rounded-r">
          {children}
        </blockquote>
      )
    },
    table({ children }) {
      return (
        <div className="overflow-x-auto mb-3">
          <table className="w-full text-sm text-fg-soft border-collapse">{children}</table>
        </div>
      )
    },
    thead({ children }) {
      return <thead className="bg-bg-elevated">{children}</thead>
    },
    th({ children }) {
      return <th className="border border-border px-3 py-2 text-left font-medium text-fg">{children}</th>
    },
    td({ children }) {
      return <td className="border border-border px-3 py-2">{children}</td>
    },
    tr({ children }) {
      return <tr className="hover:bg-bg-elevated/50 transition-colors">{children}</tr>
    },
    hr() {
      return <hr className="border-border my-5" />
    },
    strong({ children }) {
      return <strong className="font-semibold text-fg">{children}</strong>
    },
  }

  return (
    <div className="min-w-0">
      <ReactMarkdown remarkPlugins={[remarkGfm]} components={components}>
        {content}
      </ReactMarkdown>
    </div>
  )
}

export default function DocDetail() {
  const { documentId } = useParams<{ documentId: string }>()
  const navigate = useNavigate()
  const { user, currentDocument, currentUserTeamRole, loadDocument, updateDocument, deleteDocument, closeRetroDocument } = useAppStore()
  const isAdmin = user?.role === 'ADMIN' || user?.role === 'TEAM_ADMIN'
  const isPo = currentUserTeamRole === 'PRODUCT_OWNER'
  const isPoOrAdmin = isAdmin || isPo

  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [editing, setEditing] = useState(false)
  const [editTitle, setEditTitle] = useState('')
  const [editContent, setEditContent] = useState('')
  const [saving, setSaving] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [closing, setClosing] = useState(false)
  const [previewUrl, setPreviewUrl] = useState<string | null>(null)

  const getDocumentFileBlob = useAppStore((s) => s.getDocumentFileBlob)
  const downloadDocumentFile = useAppStore((s) => s.downloadDocumentFile)
  const isPdfFile = currentDocument?.sourceType === 'FILE'
    && !!currentDocument.fileUrl
    && currentDocument.fileUrl.toLowerCase().endsWith('.pdf')
  const currentDocId = currentDocument?.id

  // PDF-Vorschau: Datei authentifiziert laden und als Blob-URL anzeigen.
  // Die URL wird beim Verlassen/Wechsel des Dokuments wieder freigegeben.
  useEffect(() => {
    if (!currentDocId || !isPdfFile) return
    let objectUrl: string | null = null
    let cancelled = false
    getDocumentFileBlob(currentDocId)
      .then((blob) => {
        if (!blob || cancelled) return
        objectUrl = URL.createObjectURL(blob)
        setPreviewUrl(objectUrl)
      })
      .catch(() => { /* Vorschau bleibt aus; Download-Button zeigt Fehler */ })
    return () => {
      cancelled = true
      if (objectUrl) URL.revokeObjectURL(objectUrl)
      setPreviewUrl(null)
    }
  }, [currentDocId, isPdfFile, getDocumentFileBlob])

  useEffect(() => {
    if (!documentId) return
    setLoading(true)
    setError(null)
    loadDocument(documentId)
      .catch(() => setError('Dokument konnte nicht geladen werden.'))
      .finally(() => setLoading(false))
  }, [documentId])

  function startEdit() {
    if (!currentDocument) return
    setEditTitle(currentDocument.title)
    setEditContent(currentDocument.content ?? '')
    setEditing(true)
  }

  function cancelEdit() {
    setEditing(false)
    setEditTitle('')
    setEditContent('')
  }

  async function handleSave() {
    if (!documentId || !editTitle.trim()) return
    setSaving(true)
    try {
      await updateDocument(documentId, editTitle.trim(), editContent)
      setEditing(false)
    } catch {
      setError('Speichern fehlgeschlagen.')
    } finally {
      setSaving(false)
    }
  }

  async function handleDelete() {
    if (!documentId) return
    if (!window.confirm('Dokument wirklich löschen? Diese Aktion kann nicht rückgängig gemacht werden.')) return
    setDeleting(true)
    try {
      await deleteDocument(documentId)
      navigate('/documentation')
    } finally {
      setDeleting(false)
    }
  }

  async function handleCloseRetro() {
    if (!documentId) return
    if (!window.confirm('Retrospektive schließen? Danach kann das Dokument nicht mehr bearbeitet werden.')) return
    setClosing(true)
    try {
      await closeRetroDocument(documentId)
    } catch {
      setError('Schließen fehlgeschlagen.')
    } finally {
      setClosing(false)
    }
  }

  if (loading) {
    return (
      <div className="flex justify-center items-center h-full pt-24">
        <Loader size={20} className="animate-spin text-fg-muted" />
      </div>
    )
  }

  if (error || !currentDocument) {
    return (
      <div className="p-6">
        <button onClick={() => navigate('/documentation')} className="flex items-center gap-1.5 text-sm text-fg-muted hover:text-fg mb-6 transition-colors">
          <ChevronLeft size={15} />
          Dokumentation
        </button>
        <p className="text-sm text-red-700">{error ?? 'Dokument nicht gefunden.'}</p>
      </div>
    )
  }

  const doc = currentDocument
  const isFile = doc.sourceType === 'FILE'
  const hasFile = !!doc.fileUrl
  const hasLinks = (doc.linksTo?.length ?? 0) > 0 || (doc.linkedFrom?.length ?? 0) > 0

  const isRetro = doc.retro === true
  const isRetroClosed = doc.retroClosed === true
  const isOwner = doc.createdById === user?.id
  const canEdit = isRetro
    ? !isRetroClosed
    : isAdmin || (isPo && doc.scope === 'TEAM') || isOwner
  const canDelete = !isRetro && (isAdmin || (isPo && doc.scope === 'TEAM') || isOwner)

  return (
    <div className="p-6 space-y-5 max-w-4xl">
      {/* Breadcrumb + Actions */}
      <div className="flex items-center justify-between">
        <button
          onClick={() => navigate('/documentation')}
          className="flex items-center gap-1.5 text-sm text-fg-muted hover:text-fg transition-colors"
        >
          <ChevronLeft size={15} />
          Dokumentation
        </button>
        {canEdit && !editing && (
          <div className="flex items-center gap-2">
            {!isFile && (
              <button
                onClick={startEdit}
                className="flex items-center gap-1.5 text-sm text-fg-muted hover:text-fg bg-bg-surface border border-border px-3 py-1.5 rounded-lg transition-colors"
              >
                <Pencil size={13} />
                Bearbeiten
              </button>
            )}
            {isRetro && !isRetroClosed && isPoOrAdmin && (
              <button
                onClick={handleCloseRetro}
                disabled={closing}
                className="flex items-center gap-1.5 text-sm text-amber-700 hover:text-amber-700 bg-bg-surface border border-border px-3 py-1.5 rounded-lg transition-colors disabled:opacity-60"
              >
                {closing ? <Loader size={13} className="animate-spin" /> : <Lock size={13} />}
                Retro schließen
              </button>
            )}
            {canDelete && (
              <button
                onClick={handleDelete}
                disabled={deleting}
                className="flex items-center gap-1.5 text-sm text-red-700 hover:text-red-700 bg-bg-surface border border-border px-3 py-1.5 rounded-lg transition-colors disabled:opacity-60"
              >
                {deleting ? <Loader size={13} className="animate-spin" /> : <Trash2 size={13} />}
                Löschen
              </button>
            )}
          </div>
        )}
        {editing && (
          <div className="flex items-center gap-2">
            <button
              onClick={cancelEdit}
              className="flex items-center gap-1.5 text-sm text-fg-muted hover:text-fg bg-bg-surface border border-border px-3 py-1.5 rounded-lg transition-colors"
            >
              <X size={13} />
              Abbrechen
            </button>
            <button
              onClick={handleSave}
              disabled={saving || !editTitle.trim()}
              className="flex items-center gap-1.5 text-sm text-white bg-accent hover:bg-accent-hover px-3 py-1.5 rounded-lg transition-colors disabled:opacity-60"
            >
              {saving ? <Loader size={13} className="animate-spin" /> : <Check size={13} />}
              Speichern
            </button>
          </div>
        )}
      </div>

      {/* Title */}
      <div className="flex items-start gap-3">
        <div
          className={`w-9 h-9 rounded-lg flex items-center justify-center shrink-0 mt-0.5 ${isFile ? 'bg-accent-muted' : 'bg-emerald-100'}`}>
          {isFile
            ? <File size={17} className="text-blue-700" />
            : <FileText size={17} className="text-emerald-700" />}
        </div>
        <div className="flex-1 min-w-0">
          {editing ? (
            <input
              value={editTitle}
              onChange={(e) => setEditTitle(e.target.value)}
              autoFocus
              className="w-full text-xl font-bold bg-bg-elevated border border-border rounded-lg px-3 py-1.5 text-fg focus:outline-none focus:border-accent"
            />
          ) : (
            <h1 className="text-xl font-bold text-fg break-words">{doc.title}</h1>
          )}
        </div>
      </div>

      {/* Metadata */}
      <div className="flex flex-wrap items-center gap-3 text-xs text-fg-muted border-b border-border pb-4">
        <span className={`px-2 py-0.5 rounded font-medium ${
          isFile ? 'bg-blue-100/30 text-blue-700' : 'bg-emerald-100/30 text-emerald-700'
        }`}>
          {isFile ? 'Datei' : 'Text'}
        </span>
        {isRetro && (
          <span className="flex items-center gap-1 px-2 py-0.5 rounded font-medium bg-amber-100/30 text-amber-700">
            <RotateCcw size={10} />
            Retrospektive
          </span>
        )}
        {isRetroClosed && (
          <span className="flex items-center gap-1 px-2 py-0.5 rounded font-medium bg-bg-hover/50 text-fg-muted">
            <Lock size={10} />
            Geschlossen
          </span>
        )}
        {hasLinks && (
          <span className="flex items-center gap-1 px-2 py-0.5 rounded font-medium bg-violet-100/30 text-violet-700">
            <Link2 size={10} />
            {(doc.linksTo?.length ?? 0) + (doc.linkedFrom?.length ?? 0)} Verlinkungen
          </span>
        )}
        {doc.createdByUsername && <span>Von {doc.createdByUsername}</span>}
        <span>Erstellt {new Date(doc.createdAt).toLocaleDateString('de-DE')}</span>
        {doc.updatedAt !== doc.createdAt && (
          <span>Aktualisiert {new Date(doc.updatedAt).toLocaleDateString('de-DE')}</span>
        )}
      </div>

      {/* Content */}
      {isFile ? (
        <div className="space-y-4">
          {hasFile && (
            <button
              type="button"
              onClick={() => downloadDocumentFile(doc.id, doc.title)}
              className="inline-flex items-center gap-2 bg-bg-surface border border-border hover:border-accent text-fg-soft text-sm px-4 py-2 rounded-lg transition-colors"
            >
              <Download size={14} />
              Datei herunterladen
              <ExternalLink size={12} className="text-fg-muted" />
            </button>
          )}
          {isPdfFile && previewUrl && (
            <iframe
              src={previewUrl}
              className="w-full h-[600px] rounded-lg border border-border bg-bg-surface"
              title={doc.title}
            />
          )}
          {/* Show extracted Markdown content if available (via Docling) */}
          {doc.content && (
            <div className="bg-bg-surface rounded-xl border border-border p-5 mt-4">
              <p className="text-xs text-fg-muted mb-4 flex items-center gap-1.5">
                <FileText size={11} />
                Extrahierter Inhalt
              </p>
              <MarkdownContent
                content={doc.content}
                onDocLinkClick={(id) => navigate(`/documentation/${id}`)}
              />
            </div>
          )}
          {!hasFile && (
            <p className="text-sm text-fg-muted italic">Keine Datei verfügbar.</p>
          )}
        </div>
      ) : isRetroClosed ? (
        <div className="space-y-3">
          <div className="flex items-center gap-2 text-xs text-fg-muted bg-bg-elevated/40 border border-border/50 rounded-lg px-3 py-2">
            <Lock size={12} className="text-fg-muted shrink-0" />
            Diese Retrospektive wurde geschlossen und ist nur noch lesbar.
          </div>
          <div className="bg-bg-surface rounded-xl border border-border p-5">
            {doc.content ? (
              <MarkdownContent
                content={doc.content}
                onDocLinkClick={(id) => navigate(`/documentation/${id}`)}
              />
            ) : (
              <p className="text-sm text-fg-muted italic">Kein Inhalt vorhanden.</p>
            )}
          </div>
        </div>
      ) : editing ? (
        <div className="space-y-2">
          <p className="text-xs text-fg-muted">
            Verlinkungen: <code className="text-violet-700">[[Dokumenttitel]]</code> oder{' '}
            <code className="text-violet-700">[[Titel|Anzeigetext]]</code>
          </p>
          <textarea
            value={editContent}
            onChange={(e) => setEditContent(e.target.value)}
            rows={20}
            className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft focus:outline-none focus:border-accent resize-none font-mono leading-relaxed"
            placeholder="Inhalt (Markdown). Verwende [[Dokumenttitel]] für interne Verlinkungen..."
          />
        </div>
      ) : (
        <div className="bg-bg-surface rounded-xl border border-border p-5">
          {doc.content ? (
            <MarkdownContent
              content={doc.content}
              onDocLinkClick={(id) => navigate(`/documentation/${id}`)}
            />
          ) : (
            <p className="text-sm text-fg-muted italic">Kein Inhalt vorhanden.</p>
          )}
        </div>
      )}

      {/* Linked Documents Panel */}
      {hasLinks && (
        <div className="bg-bg-surface rounded-xl border border-border p-4 space-y-4">
          <h3 className="text-sm font-semibold text-fg-soft flex items-center gap-2">
            <Link2 size={14} className="text-violet-700" />
            Verlinkte Dokumente
          </h3>

          {(doc.linksTo?.length ?? 0) > 0 && (
            <div className="space-y-2">
              <p className="text-xs text-fg-muted flex items-center gap-1.5">
                <ArrowRight size={11} />
                Dieses Dokument verweist auf:
              </p>
              <div className="flex flex-wrap gap-2">
                {doc.linksTo.map((link) => (
                  <button
                    key={link.id}
                    onClick={() => navigate(`/documentation/${link.id}`)}
                    className="flex items-center gap-1.5 bg-bg-elevated border border-border hover:border-violet-500/50 text-fg-soft hover:text-fg text-xs px-3 py-1.5 rounded-lg transition-colors group"
                  >
                    <FileText size={11} className="text-emerald-700 group-hover:text-emerald-700" />
                    {link.title}
                    <ArrowRight size={10} className="text-fg-dim group-hover:text-fg-muted ml-0.5" />
                  </button>
                ))}
              </div>
            </div>
          )}

          {(doc.linkedFrom?.length ?? 0) > 0 && (
            <div className="space-y-2">
              <p className="text-xs text-fg-muted flex items-center gap-1.5">
                <ArrowLeft size={11} />
                Referenziert von:
              </p>
              <div className="flex flex-wrap gap-2">
                {doc.linkedFrom.map((link) => (
                  <button
                    key={link.id}
                    onClick={() => navigate(`/documentation/${link.id}`)}
                    className="flex items-center gap-1.5 bg-bg-elevated border border-border hover:border-violet-500/50 text-fg-soft hover:text-fg text-xs px-3 py-1.5 rounded-lg transition-colors group"
                  >
                    <FileText size={11} className="text-violet-700 group-hover:text-violet-700" />
                    {link.title}
                  </button>
                ))}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  )
}
