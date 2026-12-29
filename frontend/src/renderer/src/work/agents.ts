import { getApiClient } from '../shared/api/client'
import { Agent, HealthStatus } from '../shared/types'

export interface UpdateAgentRequest {
  name: string
  systemPrompt: string
  description?: string
  model?: string | null
}

export const agentsApi = {
  getAll: async (): Promise<Agent[]> => {
    const res = await getApiClient().get<Agent[]>('/agents')
    return res.data
  },

  getAllForAdmin: async (): Promise<Agent[]> => {
    const res = await getApiClient().get<Agent[]>('/agents/admin/all')
    return res.data
  },

  getById: async (agentId: string): Promise<Agent> => {
    const res = await getApiClient().get<Agent>(`/agents/${agentId}`)
    return res.data
  },

  toggleActive: async (agentId: string): Promise<Agent> => {
    const res = await getApiClient().patch<Agent>(`/agents/${agentId}/active`)
    return res.data
  },

  update: async (agentId: string, data: UpdateAgentRequest): Promise<Agent> => {
    const res = await getApiClient().put<Agent>(`/agents/${agentId}`, data)
    return res.data
  },
}

export const healthApi = {
  ping: async (): Promise<boolean> => {
    try {
      const baseUrl = (getApiClient().defaults.baseURL ?? 'http://localhost:8080/api/v1')
        .replace('/api/v1', '')
      const controller = new AbortController()
      const timeout = setTimeout(() => controller.abort(), 3000)
      const res = await fetch(`${baseUrl}/api/v1/health/ping`, { signal: controller.signal })
      clearTimeout(timeout)
      return res.ok
    } catch {
      return false
    }
  },

  status: async (): Promise<HealthStatus> => {
    const res = await getApiClient().get<HealthStatus>('/health/status')
    return res.data
  },
}
