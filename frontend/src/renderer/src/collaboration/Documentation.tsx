import { useCallback, useEffect, useRef, useState } from 'react'
import { Loader, X, File, Upload, FileText, Plus, AlertCircle } from 'lucide-react'
import { useAppStore } from '../shared/store/useAppStore'
import { documentsApi } from './documents'
import { TeamDocument, DocumentScope } from '../shared/types'
import DocFileTree from './DocFileTree'
import DocEditor from './DocEditor'

type PanelMode = 'none' | 'new-text' | 'upload'

const SCOPE_LABELS: Record<DocumentScope, string> = {
  COMPANY: 'Unternehmen',
  TEAM: 'Team',
  GROUP: 'Gruppe',
  PERSONAL: 'Persönlich',
}

export default function Documentation() {
  const { user, currentTeam, documents, loadDocuments, currentUserTeamRole } = useAppStore()
  const [loading, setLoading] = useState(false)
  const [selectedDoc, setSelectedDoc] = useState<TeamDocument | null>(null)
  const [localDocs, setLocalDocs] = useState<TeamDocument[]>([])
  const [panel, setPanel] = useState<PanelMode>('none')
  const [panelScope, setPanelScope] = useState<DocumentScope>('TEAM')
  const [panelFolder, setPanelFolder] = useState<string>('')

  // new-text form
  const [newTitle, setNewTitle] = useState('')
  const [newContent, setNewContent] = useState('')
  const [saving, setSaving] = useState(false)

  // upload form
  const fileRef = useRef<HTMLInputElement>(null)
  const [uploadTitle, setUploadTitle] = useState('')
  const [uploadFile, setUploadFile] = useState<File | null>(null)
  const [uploading, setUploading] = useState(false)
  const [uploadError, setUploadError] = useState<string | null>(null)
  const [saveError, setSaveError] = useState<string | null>(null)

  const teamId = currentTeam?.id ?? ''

  useEffect(() => {
    if (!teamId) return
    setLoading(true)
    loadDocuments().finally(() => setLoading(false))
  }, [teamId])

  useEffect(() => {
    setLocalDocs(documents)
  }, [documents])

  // Keep selectedDoc in sync if it was updated
  useEffect(() => {
    if (!selectedDoc) return
    const fresh = localDocs.find((d) => d.id === selectedDoc.id)
    if (fresh && fresh.updatedAt !== selectedDoc.updatedAt) {
      setSelectedDoc(fresh)
    }
  }, [localDocs])

  function openPanel(mode: PanelMode, scope: DocumentScope, folder?: string) {
    setPanel(mode)
    setPanelScope(scope)
    setPanelFolder(folder ?? '')
    setNewTitle('')
    setNewContent('')
    setUploadTitle('')
    setUploadFile(null)
    setUploadError(null)
    setSaveError(null)
  }

  async function handleSaveText(e: React.FormEvent) {
    e.preventDefault()
    if (!newTitle.trim()) return
    setSaving(true)
    setSaveError(null)
    try {
      const created = await documentsApi.createText(
        teamId,
        newTitle.trim(),
        newContent,
        panelScope,
        undefined,
        panelFolder || undefined
      )
      setLocalDocs((prev) => [created, ...prev])
      setSelectedDoc(created)
      setPanel('none')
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
      const created = await documentsApi.uploadFile(
        teamId,
        uploadTitle.trim(),
        uploadFile,
        panelScope,
        undefined,
        panelFolder || undefined
      )
      setLocalDocs((prev) => [created, ...prev])
      setSelectedDoc(created)
      setPanel('none')
    } catch (err: any) {
      setUploadError(err?.response?.data?.message ?? 'Fehler beim Hochladen.')
    } finally {
      setUploading(false)
    }
  }

  const handleUpdated = useCallback((updated: TeamDocument) => {
    setLocalDocs((prev) => prev.map((d) => (d.id === updated.id ? updated : d)))
    setSelectedDoc(updated)
  }, [])

  const handleDeleted = useCallback((docId: string) => {
    setLocalDocs((prev) => prev.filter((d) => d.id !== docId))
    setSelectedDoc(null)
  }, [])

  const handleNavigateTo = useCallback(
    async (docId: string) => {
      const local = localDocs.find((d) => d.id === docId)
      if (local) {
        // Load full doc (with content + links)
        try {
          const full = await documentsApi.getDocument(teamId, docId)
          setSelectedDoc(full)
        } catch {
          setSelectedDoc(local)
        }
        return
      }
      try {
        const full = await documentsApi.getDocument(teamId, docId)
        setSelectedDoc(full)
      } catch {
        // ignore
      }
    },
    [localDocs, teamId]
  )

  async function handleSelectDoc(doc: TeamDocument) {
    // Load the full document (with content + links)
    try {
      const full = await documentsApi.getDocument(teamId, doc.id)
      setSelectedDoc(full)
    } catch {
      setSelectedDoc(doc)
    }
    setPanel('none')
  }

  const isAdmin = user?.role === 'ADMIN' || currentUserTeamRole === 'TEAM_ADMIN'
  const isPo = currentUserTeamRole === 'PRODUCT_OWNER'

  function canCreate(scope: DocumentScope): boolean {
    if (scope === 'PERSONAL') return true
    if (scope === 'TEAM') return isAdmin || isPo
    if (scope === 'COMPANY') return isAdmin
    return false
  }

  function docCanEdit(doc: TeamDocument): boolean {
    if (doc.retro) return !doc.retroClosed
    return isAdmin || (isPo && doc.scope === 'TEAM') || doc.createdById === user?.id
  }

  return (
    <div className="flex h-full overflow-hidden">
      {/* ── Left: File Tree ─────────────────────────────────── */}
      <div className="w-56 shrink-0 border-r border-border flex flex-col bg-bg-surface overflow-hidden">
        {loading ? (
          <div className="flex justify-center pt-8">
            <Loader size={16} className="animate-spin text-fg-dim" />
          </div>
        ) : (
          <DocFileTree
            documents={localDocs}
            selectedId={selectedDoc?.id ?? null}
            canCreate={canCreate}
            onSelect={handleSelectDoc}
            onNewDocument={(scope, folder) => openPanel('new-text', scope, folder)}
            onUpload={(scope, folder) => openPanel('upload', scope, folder)}
          />
        )}
      </div>

      {/* ── Main: Editor or Welcome ──────────────────────────── */}
      <div className="flex-1 overflow-hidden flex flex-col">
        {panel !== 'none' && (
          <div className="border-b border-border bg-bg-surface">
            <div className="flex items-center justify-between px-4 py-2">
              <span className="text-sm font-semibold text-fg">
                {panel === 'new-text' ? (
                  <><FileText size={14} className="inline mr-1.5 text-emerald-700" />Neues Dokument — {SCOPE_LABELS[panelScope]}</>
                ) : (
                  <><Upload size={14} className="inline mr-1.5 text-blue-700" />Hochladen — {SCOPE_LABELS[panelScope]}</>
                )}
              </span>
              <button onClick={() => setPanel('none')} className="text-fg-muted hover:text-fg-soft">
                <X size={14} />
              </button>
            </div>

            {panel === 'new-text' && (
              <form onSubmit={handleSaveText} className="px-4 pb-3 space-y-2">
                <input
                  value={newTitle}
                  onChange={(e) => setNewTitle(e.target.value)}
                  placeholder="Titel…"
                  required
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-1.5 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
                />
                <input
                  value={panelFolder}
                  onChange={(e) => setPanelFolder(e.target.value)}
                  placeholder="Ordner (optional, z.B. API/Design)"
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-1.5 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
                />
                {saveError && (
                  <p className="text-xs text-red-700 flex items-center gap-1.5">
                    <AlertCircle size={12} /> {saveError}
                  </p>
                )}
                <div className="flex justify-end">
                  <button
                    type="submit"
                    disabled={saving || !newTitle.trim()}
                    className="flex items-center gap-1.5 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm px-3 py-1.5 rounded-lg transition-colors"
                  >
                    {saving ? <Loader size={13} className="animate-spin" /> : <Plus size={13} />}
                    Erstellen
                  </button>
                </div>
              </form>
            )}

            {panel === 'upload' && (
              <form onSubmit={handleUpload} className="px-4 pb-3 space-y-2">
                <input
                  value={uploadTitle}
                  onChange={(e) => setUploadTitle(e.target.value)}
                  placeholder="Dokumenttitel…"
                  required
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-1.5 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
                />
                <div className="flex gap-2">
                  <input
                    value={panelFolder}
                    onChange={(e) => setPanelFolder(e.target.value)}
                    placeholder="Ordner (optional)"
                    className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-1.5 text-sm text-fg-soft placeholder-fg-dim focus:outline-none focus:border-accent"
                  />
                </div>
                <div className="flex gap-2">
                  <label className="flex-1 flex items-center gap-2 bg-bg-elevated border border-border hover:border-accent text-fg-soft text-sm px-3 py-1.5 rounded-lg cursor-pointer transition-colors">
                    <File size={13} />
                    {uploadFile ? uploadFile.name : 'PDF / DOCX / TXT / MD'}
                    <input
                      ref={fileRef}
                      type="file"
                      accept=".pdf,.txt,.md,.doc,.docx"
                      className="hidden"
                      onChange={(e) => { setUploadFile(e.target.files?.[0] ?? null); setUploadError(null) }}
                    />
                  </label>
                  <button
                    type="submit"
                    disabled={uploading || !uploadFile || !uploadTitle.trim()}
                    className="flex items-center gap-1.5 bg-accent hover:bg-accent-hover disabled:opacity-60 text-white text-sm px-3 py-1.5 rounded-lg transition-colors"
                  >
                    {uploading ? <Loader size={13} className="animate-spin" /> : <Upload size={13} />}
                    Hochladen
                  </button>
                </div>
                {uploadError && (
                  <p className="text-xs text-red-700 flex items-center gap-1.5">
                    <AlertCircle size={12} /> {uploadError}
                  </p>
                )}
              </form>
            )}
          </div>
        )}

        {selectedDoc ? (
          <DocEditor
            key={selectedDoc.id}
            doc={selectedDoc}
            teamId={teamId}
            onBack={() => setSelectedDoc(null)}
            onUpdated={handleUpdated}
            onDeleted={handleDeleted}
            onNavigateTo={handleNavigateTo}
            canEdit={docCanEdit(selectedDoc)}
          />
        ) : (
          <EmptyState
            docsCount={localDocs.length}
            onNew={() => openPanel('new-text', 'TEAM')}
            onUpload={() => openPanel('upload', 'TEAM')}
          />
        )}
      </div>
    </div>
  )
}

function EmptyState({
  docsCount,
  onNew,
  onUpload,
}: {
  docsCount: number
  onNew: () => void
  onUpload: () => void
}) {
  return (
    <div className="flex flex-col items-center justify-center h-full text-center gap-4 p-8">
      <FileText size={40} className="text-fg-dim" />
      <div>
        <p className="text-fg-muted font-medium">
          {docsCount === 0 ? 'Noch keine Dokumente vorhanden' : 'Dokument auswählen'}
        </p>
        <p className="text-fg-dim text-sm mt-1">
          {docsCount === 0
            ? 'Erstelle ein Dokument oder lade eine Datei hoch.'
            : 'Wähle ein Dokument aus dem Baum links aus.'}
        </p>
      </div>
      {docsCount === 0 && (
        <div className="flex gap-2">
          <button
            onClick={onNew}
            className="flex items-center gap-1.5 bg-accent hover:bg-accent-hover text-white text-sm px-4 py-2 rounded-lg transition-colors"
          >
            <Plus size={14} /> Text schreiben
          </button>
          <button
            onClick={onUpload}
            className="flex items-center gap-1.5 bg-bg-elevated border border-border hover:border-accent text-fg-soft text-sm px-4 py-2 rounded-lg transition-colors"
          >
            <Upload size={14} /> Datei hochladen
          </button>
        </div>
      )}
    </div>
  )
}
