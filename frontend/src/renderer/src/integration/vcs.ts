import { getApiClient } from '../shared/api/client'
import { VcsConnection, VcsProvider } from '../shared/types'

export interface CreateVcsConnectionRequest {
  provider: VcsProvider
  name: string
  repoUrl: string
  accessToken: string
  defaultBranch?: string
}

export const vcsApi = {
  getConnections: async (teamId: string): Promise<VcsConnection[]> => {
    const res = await getApiClient().get<VcsConnection[]>(`/teams/${teamId}/vcs`)
    return res.data
  },

  createConnection: async (teamId: string, data: CreateVcsConnectionRequest): Promise<VcsConnection> => {
    const res = await getApiClient().post<VcsConnection>(`/teams/${teamId}/vcs`, data)
    return res.data
  },

  deleteConnection: async (teamId: string, connectionId: string): Promise<void> => {
    await getApiClient().delete(`/teams/${teamId}/vcs/${connectionId}`)
  },

  testConnection: async (teamId: string, connectionId: string): Promise<{ ok: boolean }> => {
    const res = await getApiClient().get<{ ok: boolean }>(`/teams/${teamId}/vcs/${connectionId}/test`)
    return res.data
  },

  listBranches: async (teamId: string, connectionId: string): Promise<string[]> => {
    const res = await getApiClient().get<string[]>(
      `/teams/${teamId}/vcs/${connectionId}/branches`
    )
    return res.data
  },

  createPR: async (teamId: string, req: {
    connectionId: string
    sourceBranch: string
    targetBranch: string
    title: string
    body: string
  }): Promise<string> => {
    // Returns the PR URL. Endpoint wired when M2 implements the push+PR action.
    const res = await getApiClient().post<{ prUrl: string }>(
      `/teams/${teamId}/vcs/create-pr`,
      req
    )
    return res.data.prUrl
  },
}
