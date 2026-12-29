import { getApiClient } from '../shared/api/client'
import { AgentMemory, AgentRole } from '../shared/types'

export const memoryApi = {
  getAll(teamId: string, agentRole?: AgentRole): Promise<AgentMemory[]> {
    const params = agentRole ? { agentRole } : {}
    return getApiClient().get(`/teams/${teamId}/memories`, { params }).then((r) => r.data)
  },

  save(teamId: string, agentRole: AgentRole, summary: string, sourceTaskId?: string): Promise<AgentMemory> {
    return getApiClient()
      .post(`/teams/${teamId}/memories`, { agentRole, summary, sourceTaskId })
      .then((r) => r.data)
  },

  togglePin(teamId: string, memoryId: string): Promise<AgentMemory> {
    return getApiClient().patch(`/teams/${teamId}/memories/${memoryId}/pin`).then((r) => r.data)
  },

  delete(teamId: string, memoryId: string): Promise<void> {
    return getApiClient().delete(`/teams/${teamId}/memories/${memoryId}`)
  },
}
