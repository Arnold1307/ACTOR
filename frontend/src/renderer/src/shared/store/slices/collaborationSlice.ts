import type { StoreApi } from 'zustand'
import type { AppStore } from '../useAppStore'
import { Message, TeamDocument, AgentChatEntry, DocumentScope } from '../../types'
import { messagesApi } from '../../../collaboration/messagesApi'
import { agentChatApi } from '../../../collaboration/agentChatApi'
import { documentsApi } from '../../../collaboration/documents'

// ── State ────────────────────────────────────────────────
export interface CollaborationState {
  messages: Message[]
  unreadMessageCount: number
  agentChatEntries: AgentChatEntry[]
  documents: TeamDocument[]
  documentCount: number
  currentDocument: TeamDocument | null
}

// ── Actions ──────────────────────────────────────────────
export interface CollaborationActions {
  loadMessages(): Promise<void>
  sendMessage(content: string): Promise<void>
  markMessagesRead(): Promise<void>
  loadAgentChat(): Promise<void>
  appendAgentChatEntry(entry: AgentChatEntry): void
  loadDocuments(): Promise<void>
  loadDocument(documentId: string): Promise<void>
  createTextDocument(title: string, content: string, scope?: DocumentScope, groupName?: string): Promise<void>
  uploadDocument(title: string, file: File, scope?: DocumentScope, groupName?: string): Promise<void>
  updateDocument(documentId: string, title: string, content: string): Promise<void>
  closeRetroDocument(documentId: string): Promise<void>
  deleteDocument(documentId: string): Promise<void>
  getDocumentFileBlob(documentId: string): Promise<Blob | null>
  downloadDocumentFile(documentId: string, fileName: string): Promise<void>
}

// ── Slice ────────────────────────────────────────────────
export type CollaborationSlice = CollaborationState & CollaborationActions

export function createCollaborationSlice(
  set: (partial: Partial<AppStore> | ((s: AppStore) => Partial<AppStore>)) => void,
  get: () => AppStore,
  _api: StoreApi<AppStore>
): CollaborationSlice {
  return {
    // State
    messages: [],
    unreadMessageCount: 0,
    agentChatEntries: [],
    documents: [],
    documentCount: 0,
    currentDocument: null,

    // Actions
    async loadMessages() {
      const { currentTeam } = get()
      if (!currentTeam) return
      const messages = await messagesApi.getAll(currentTeam.id)
      set({ messages })
    },

    async sendMessage(content) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const msg = await messagesApi.send(currentTeam.id, content)
      set((s) => ({ messages: [...s.messages, msg] }))
    },

    async markMessagesRead() {
      const { currentTeam } = get()
      if (!currentTeam) return
      await messagesApi.markAllRead(currentTeam.id)
      set({ unreadMessageCount: 0 })
    },

    async loadAgentChat() {
      const { currentTeam } = get()
      if (!currentTeam) return
      const agentChatEntries = await agentChatApi.getHistory(currentTeam.id)
      set({ agentChatEntries })
    },

    appendAgentChatEntry(entry) {
      set((s) => ({ agentChatEntries: [...s.agentChatEntries, entry] }))
    },

    async loadDocuments() {
      const { currentTeam } = get()
      if (!currentTeam) return
      const documents = await documentsApi.getAll(currentTeam.id)
      set({ documents, documentCount: documents.length })
    },

    async loadDocument(documentId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const doc = await documentsApi.getDocument(currentTeam.id, documentId)
      set({ currentDocument: doc })
    },

    async getDocumentFileBlob(documentId) {
      const { currentTeam } = get()
      if (!currentTeam) return null
      return documentsApi.downloadFile(currentTeam.id, documentId)
    },

    async downloadDocumentFile(documentId, fileName) {
      const blob = await get().getDocumentFileBlob(documentId)
      if (!blob) return
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = fileName
      link.click()
      URL.revokeObjectURL(url)
    },

    async createTextDocument(title, content, scope, groupName) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const doc = await documentsApi.createText(currentTeam.id, title, content, scope, groupName)
      set((s) => ({ documents: [doc, ...s.documents], documentCount: s.documentCount + 1 }))
    },

    async uploadDocument(title, file, scope, groupName) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const doc = await documentsApi.uploadFile(currentTeam.id, title, file, scope, groupName)
      set((s) => ({ documents: [doc, ...s.documents], documentCount: s.documentCount + 1 }))
    },

    async updateDocument(documentId, title, content) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const updated = await documentsApi.updateDocument(currentTeam.id, documentId, title, content)
      set((s) => ({
        currentDocument: updated,
        documents: s.documents.map((d) => (d.id === documentId ? { ...updated, content: updated.content?.slice(0, 200) } : d)),
      }))
    },

    async closeRetroDocument(documentId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const updated = await documentsApi.closeRetroDocument(currentTeam.id, documentId)
      set((s) => ({
        documents: s.documents.map((d) => d.id === documentId ? updated : d),
        currentDocument: s.currentDocument?.id === documentId ? updated : s.currentDocument,
      }))
    },

    async deleteDocument(documentId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      await documentsApi.delete(currentTeam.id, documentId)
      set((s) => ({
        documents: s.documents.filter((d) => d.id !== documentId),
        documentCount: Math.max(0, s.documentCount - 1),
        currentDocument: s.currentDocument?.id === documentId ? null : s.currentDocument,
      }))
    },
  }
}
