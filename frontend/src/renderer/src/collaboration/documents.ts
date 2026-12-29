import { getApiClient } from '../shared/api/client'
import { TeamDocument, DocumentScope } from '../shared/types'

export const documentsApi = {
  getAll: async (teamId: string): Promise<TeamDocument[]> => {
    const res = await getApiClient().get<TeamDocument[]>(`/teams/${teamId}/documents`)
    return res.data
  },

  getCount: async (teamId: string): Promise<number> => {
    const res = await getApiClient().get<number>(`/teams/${teamId}/documents/count`)
    return res.data
  },

  getDocument: async (teamId: string, documentId: string): Promise<TeamDocument> => {
    const res = await getApiClient().get<TeamDocument>(`/teams/${teamId}/documents/${documentId}`)
    return res.data
  },

  /** Authentifizierter Datei-Download (ersetzt den öffentlichen /uploads-Link). */
  downloadFile: async (teamId: string, documentId: string): Promise<Blob> => {
    const res = await getApiClient().get<Blob>(
      `/teams/${teamId}/documents/${documentId}/file`,
      { responseType: 'blob' }
    )
    return res.data
  },

  resolveByName: async (teamId: string, name: string): Promise<TeamDocument | null> => {
    try {
      const res = await getApiClient().get<TeamDocument>(
        `/teams/${teamId}/documents/resolve`,
        { params: { name } }
      )
      return res.data
    } catch {
      return null
    }
  },

  createText: async (
    teamId: string,
    title: string,
    content: string,
    scope: DocumentScope = 'TEAM',
    groupName?: string,
    folderPath?: string
  ): Promise<TeamDocument> => {
    const res = await getApiClient().post<TeamDocument>(`/teams/${teamId}/documents`, {
      title,
      content,
      scope,
      groupName,
      folderPath,
    })
    return res.data
  },

  uploadFile: async (
    teamId: string,
    title: string,
    file: File,
    scope: DocumentScope = 'TEAM',
    groupName?: string,
    folderPath?: string
  ): Promise<TeamDocument> => {
    const form = new FormData()
    form.append('title', title)
    form.append('file', file)
    form.append('scope', scope)
    if (groupName) form.append('groupName', groupName)
    if (folderPath) form.append('folderPath', folderPath)
    const res = await getApiClient().post<TeamDocument>(`/teams/${teamId}/documents/upload`, form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    return res.data
  },

  updateDocument: async (
    teamId: string,
    documentId: string,
    title: string,
    content: string,
    folderPath?: string
  ): Promise<TeamDocument> => {
    const res = await getApiClient().put<TeamDocument>(`/teams/${teamId}/documents/${documentId}`, {
      title,
      content,
      folderPath,
    })
    return res.data
  },

  closeRetroDocument: async (teamId: string, documentId: string): Promise<TeamDocument> => {
    const res = await getApiClient().post<TeamDocument>(`/teams/${teamId}/documents/${documentId}/close`)
    return res.data
  },

  delete: async (teamId: string, documentId: string): Promise<void> => {
    await getApiClient().delete(`/teams/${teamId}/documents/${documentId}`)
  },
}
