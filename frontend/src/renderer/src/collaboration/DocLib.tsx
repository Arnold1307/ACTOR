import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { Plus, Upload, File, FileText, Loader, Search, X, Building2, Users, User, Link2, AlertCircle } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { DocumentScope, TeamDocument } from '../shared/types'

type ScopeTab = DocumentScope

const SCOPE_TABS: { id: ScopeTab; label: string; icon: React.ReactNode; color: string }[] = [
  { id: 'COMPANY',  label: 'Unternehmen', icon: <Building2 size={14} />, color: 'text-violet-700' },
  { id: 'TEAM',     label: 'Team',        icon: <Users size={14} />,     color: 'text-blue-700'   },
  { id: 'PERSONAL', label: 'Persönlich',  icon: <User size={14} />,      color: 'text-amber-700'  },
]

export default function DocLib() {
  const navigate = useNavigate()
  const { user, documents, documentCount, loadDocuments, createTextDocument, uploadDocument } = useAppStore()

  const [activeScope, setActiveScope] = useState<ScopeTab>('TEAM')
  const [loading, setLoading] = useState(false)
  const [search, setSearch] = useState('')
  const [mode, setMode] = useState<'list' | 'new-text' | 'upload'>('list')

  // new text form
  const [title, setTitle] = useState('')
  const [content, setContent] = useState('')
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)

  // upload form
  const [uploadTitle, setUploadTitle] = useState('')
  const [uploadFile, setUploadFile] = useState<File | null>(null)
  const [uploading, setUploading] = useState(false)
  const [uploadError, setUploadError] = useState<string | null>(null)
  const fileRef = useRef<HTMLInputElement>(null)

  const isAdmin = user?.role === 'ADMIN' || user?.role === 'TEAM_ADMIN'

  useEffect(() => {
    setLoading(true)
    loadDocuments().finally(() => setLoading(false))
  }, [])

  const scopedDocs = documents.filter((d) => d.scope === activeScope)
  const filtered = scopedDocs.filter((d) =>
    d.title.toLowerCase().includes(search.toLowerCase())
  )

  const canCreateInScope = (scope: ScopeTab) =>
    scope === 'PERSONAL' ? true : isAdmin

  function handleScopeChange(scope: ScopeTab) {
    setActiveScope(scope)
    setMode('list')
    setSearch('')
  }

  async function handleSaveText(e: React.FormEvent) {
    e.preventDefault()
    if (!title.trim()) return
    setSaving(true)
    setSaveError(null)
    try {
      await createTextDocument(title.trim(), content, activeScope)
      setTitle('')
      setContent('')
      setMode('list')
    } catch (err: any) {
      setSaveError(err?.response?.data?.message ?? 'Fehler beim Speichern.')
    } finally {
      setSaving(false)
    }
  }

  async function handleUpload(e: React.FormEvent) {
    e.preventDefault()
    if (!uploadFile || !uploadTitle.trim()) return
    setUploading(true)
    setUploadError(null)
    try {
      await uploadDocument(uploadTitle.trim(), uploadFile, activeScope)
      setUploadTitle('')
      setUploadFile(null)
      if (fileRef.current) fileRef.current.value = ''
      setMode('list')
    } catch (err: any) {
      setUploadError(err?.response?.data?.message ?? 'Fehler beim Hochladen.')
    } finally {
      setUploading(false)
    }
  }

  function cancelForm() {
    setMode('list')
    setTitle('')
    setContent('')
    setSaveError(null)
    setUploadTitle('')
    setUploadFile(null)
    setUploadError(null)
  }

  const tabInfo = SCOPE_TABS.find((t) => t.id === activeScope)!

  function ScopeDescription({ scope }: { scope: ScopeTab }) {
    const descriptions: Record<ScopeTab, string> = {
      COMPANY:  'Unternehmensweite Dokumente — für alle Mitglieder sichtbar.',
      TEAM:     'Team-Bibliothek — alle können lesen, Admins verwalten.',
      GROUP:    '',
      PERSONAL: 'Persönliche Notizen — nur du siehst sie.',
    }
    return <p className="text-xs text-fg-muted mt-0.5">{descriptions[scope]}</p>
  }

  function DocCard({ doc }: { doc: TeamDocument }) {
    return (
      <button
        key={doc.id}
        onClick={() => navigate(`/documentation/${doc.id}`)}
        className="bg-bg-surface border border-border rounded-xl p-4 text-left hover:border-border-strong transition-colors flex flex-col gap-2 group"
      >
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2 min-w-0">
            {doc.sourceType === 'FILE'
              ? <File size={15} className="text-blue-700 shrink-0" />
              : <FileText size={15} className="text-emerald-700 shrink-0" />}
            <span className="text-sm font-medium text-fg truncate group-hover:text-accent transition-colors">
              {doc.title}
            </span>
          </div>
          <div className="flex items-center gap-1.5 shrink-0">
            {doc.groupName && (
              <span className="text-[10px] px-1.5 py-0.5 rounded bg-emerald-100/30 text-emerald-700 font-medium">
                {doc.groupName}
              </span>
            )}
            {doc.outgoingLinkCount > 0 && (
              <span className="flex items-center gap-0.5 text-[10px] px-1.5 py-0.5 rounded bg-violet-100/30 text-violet-700 font-medium">
                <Link2 size={9} />
                {doc.outgoingLinkCount}
              </span>
            )}
            <span className={`text-[10px] px-1.5 py-0.5 rounded font-medium ${
              doc.sourceType === 'FILE'
                ? 'bg-blue-100/30 text-blue-700'
                : 'bg-emerald-100/30 text-emerald-700'
            }`}>
              {doc.sourceType === 'FILE' ? 'Datei' : 'Text'}
            </span>
          </div>
        </div>
        {doc.content && (
          <p className="text-xs text-fg-muted line-clamp-2 leading-relaxed">{doc.content}</p>
        )}
        <div className="flex items-center justify-between mt-auto pt-1">
          <span className="text-[11px] text-fg-dim">{doc.createdByUsername ?? '—'}</span>
          <span className="text-[11px] text-fg-dim">
            {new Date(doc.updatedAt).toLocaleDateString('de-DE')}
          </span>
        </div>
      </button>
    )
  }

  return (
    <div className="p-6 space-y-5">
      {/* Header */}
      <div className="flex items-start justify-between">
        <div>
          <h1 className="text-lg font-bold text-fg">Dokumentenbibliothek</h1>
          <p className="text-sm text-fg-muted mt-0.5">{documentCount} {documentCount === 1 ? 'Dokument' : 'Dokumente'} gesamt</p>
        </div>
        {canCreateInScope(activeScope) && mode === 'list' && (
          <div className="flex gap-2">
            <button
              onClick={() => setMode('upload')}
              className="flex items-center gap-1.5 bg-bg-surface border border-border hover:border-accent text-fg-soft text-sm px-3 py-2 rounded-lg transition-colors"
            >
              <Upload size={14} />
              Datei
            </button>
            <button
              onClick={() => setMode('new-text')}
              className="flex items-center gap-1.5 bg-accent hover:bg-accent-hover text-white text-sm px-3 py-2 rounded-lg transition-colors"
            >
              <Plus size={14} />
              Text schreiben
            </button>
          </div>
        )}
        {mode !== 'list' && (
          <button onClick={cancelForm} className="text-sm text-fg-muted hover:text-fg transition-colors">
            Abbrechen
          </button>
        )}
      </div>

      {/* Scope Tabs */}
      <div className="flex gap-1 bg-bg-surface border border-border rounded-xl p-1">
        {SCOPE_TABS.map((tab) => {
          const count = documents.filter((d) => d.scope === tab.id).length
          const isActive = activeScope === tab.id
          return (
            <button
              key={tab.id}
              onClick={() => handleScopeChange(tab.id)}
              className={`flex-1 flex items-center justify-center gap-2 px-3 py-2 rounded-lg text-sm font-medium transition-colors ${
                isActive
                  ? 'bg-bg-elevated text-fg shadow-sm'
                  : 'text-fg-muted hover:text-fg-soft'
              }`}
            >
              <span className={isActive ? tab.color : ''}>{tab.icon}</span>
              <span>{tab.label}</span>
              {count > 0 && (
                <span className={`text-xs px-1.5 py-0.5 rounded-full ${
                  isActive ? 'bg-accent/20 text-accent' : 'bg-bg-elevated text-fg-dim'
                }`}>
                  {count}
                </span>
              )}
            </button>
          )
        })}
      </div>

      {/* Scope description */}
      {mode === 'list' && <ScopeDescription scope={activeScope} />}

      {/* New text form */}
      {mode === 'new-text' && (
        <form onSubmit={handleSaveText} className="bg-bg-surface rounded-xl border border-border p-4 space-y-3">
          <h3 className="text-sm font-semibold text-fg">
            Neues Textdokument — {tabInfo.label}
          </h3>
          <input
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="Titel..."
            required
            autoFocus
            className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
          />
          <textarea
            value={content}
            onChange={(e) => setContent(e.target.value)}
            placeholder="Inhalt (Markdown)..."
            rows={12}
            className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent resize-none font-mono"
          />
          {saveError && (
            <p className="text-xs text-red-700 flex items-center gap-1.5">
              <AlertCircle size={12} /> {saveError}
            </p>
          )}
          <div className="flex justify-end">
            <button
              type="submit"
              disabled={saving || !title.trim()}
              className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm px-4 py-2 rounded-lg transition-colors"
            >
              {saving && <Loader size={13} className="animate-spin" />}
              Speichern
            </button>
          </div>
        </form>
      )}

      {/* Upload form */}
      {mode === 'upload' && (
        <form onSubmit={handleUpload} className="bg-bg-surface rounded-xl border border-border p-4 space-y-3">
          <h3 className="text-sm font-semibold text-fg">
            Datei hochladen — {tabInfo.label}
          </h3>
          <input
            value={uploadTitle}
            onChange={(e) => setUploadTitle(e.target.value)}
            placeholder="Dokumenttitel..."
            required
            autoFocus
            className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
          />
          <label className="flex items-center gap-2 bg-bg-elevated border border-border hover:border-accent text-fg-soft text-sm px-3 py-2 rounded-lg cursor-pointer transition-colors w-full">
            <File size={14} />
            {uploadFile ? uploadFile.name : 'PDF / TXT / MD / DOC / DOCX (max 20 MB)'}
            <input
              ref={fileRef}
              type="file"
              accept=".pdf,.txt,.md,.doc,.docx"
              className="hidden"
              onChange={(e) => setUploadFile(e.target.files?.[0] ?? null)}
            />
          </label>
          {uploadError && (
            <p className="text-xs text-red-700 flex items-center gap-1.5">
              <AlertCircle size={12} /> {uploadError}
            </p>
          )}
          <div className="flex justify-end">
            <button
              type="submit"
              disabled={uploading || !uploadFile || !uploadTitle.trim()}
              className="flex items-center gap-2 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm px-4 py-2 rounded-lg transition-colors"
            >
              {uploading ? <Loader size={13} className="animate-spin" /> : <Upload size={13} />}
              Hochladen
            </button>
          </div>
        </form>
      )}

      {/* Search */}
      {mode === 'list' && scopedDocs.length > 0 && (
        <div className="relative">
          <Search size={14} className="absolute left-3 top-1/2 -translate-y-1/2 text-fg-muted" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder={`${tabInfo.label}-Dokumente durchsuchen...`}
            className="w-full bg-bg-surface border border-border rounded-lg pl-9 pr-8 py-2 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
          />
          {search && (
            <button onClick={() => setSearch('')} className="absolute right-3 top-1/2 -translate-y-1/2 text-fg-muted hover:text-fg-soft">
              <X size={13} />
            </button>
          )}
        </div>
      )}

      {/* Document grid */}
      {loading ? (
        <div className="flex justify-center pt-12">
          <Loader size={18} className="animate-spin text-fg-muted" />
        </div>
      ) : mode === 'list' && filtered.length === 0 ? (
        <div className="flex flex-col items-center justify-center py-16 gap-3">
          <span className={`${tabInfo.color} opacity-40`}>
            {tabInfo.icon && <span style={{ fontSize: 32 }}>{tabInfo.icon}</span>}
          </span>
          <FileText size={32} className="text-fg-dim" />
          <p className="text-sm text-fg-muted">
            {search
              ? 'Keine Dokumente gefunden.'
              : `Noch keine ${tabInfo.label}-Dokumente vorhanden.`}
          </p>
          {canCreateInScope(activeScope) && !search && (
            <button
              onClick={() => setMode('new-text')}
              className="flex items-center gap-1.5 text-sm text-accent hover:text-accent-hover transition-colors mt-1"
            >
              <Plus size={14} />
              Erstes Dokument erstellen
            </button>
          )}
        </div>
      ) : mode === 'list' ? (
        <div className="grid grid-cols-3 gap-3">
          {filtered.map((doc) => (
            <DocCard key={doc.id} doc={doc} />
          ))}
        </div>
      ) : null}
    </div>
  )
}
