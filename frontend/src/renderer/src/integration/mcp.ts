import { getApiClient } from '../shared/api/client'
import { McpConnection, McpProvider } from '../shared/types'

export interface CreateMcpConnectionRequest {
  provider: McpProvider
  name: string
  serverUrl?: string
  personalToken: string
}

export const mcpApi = {
  getConnections: async (teamId: string): Promise<McpConnection[]> => {
    const res = await getApiClient().get<McpConnection[]>(`/teams/${teamId}/mcp`)
    return res.data
  },

  createConnection: async (teamId: string, data: CreateMcpConnectionRequest): Promise<McpConnection> => {
    const res = await getApiClient().post<McpConnection>(`/teams/${teamId}/mcp`, data)
    return res.data
  },

  deleteConnection: async (teamId: string, connectionId: string): Promise<void> => {
    await getApiClient().delete(`/teams/${teamId}/mcp/${connectionId}`)
  },

  testConnection: async (teamId: string, connectionId: string): Promise<{ ok: boolean; message?: string }> => {
    const res = await getApiClient().get<{ ok: boolean; message?: string }>(
      `/teams/${teamId}/mcp/${connectionId}/test`
    )
    return res.data
  },
}
