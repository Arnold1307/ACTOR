import { getApiClient } from '../shared/api/client'
import { Sprint, Task, SprintCompletionResult, SprintPlanningData, PlanNextSprintRequest } from '../shared/types'

export interface BurndownPoint { date: string; remaining: number }
export interface BurndownData {
  totalPoints: number
  completedPoints: number
  ideal: BurndownPoint[]
  actual: BurndownPoint[]
}

export interface CreateSprintRequest {
  name: string
  goal?: string
  startDate: string
  endDate: string
}

export const sprintsApi = {
  getActive: async (teamId: string): Promise<Sprint | null> => {
    try {
      const res = await getApiClient().get<Sprint>(`/teams/${teamId}/sprints/active`)
      return res.data
    } catch (e: any) {
      if (e.response?.status === 404) return null
      throw e
    }
  },

  getAll: async (teamId: string): Promise<Sprint[]> => {
    const res = await getApiClient().get<Sprint[]>(`/teams/${teamId}/sprints`)
    return res.data
  },

  create: async (teamId: string, data: CreateSprintRequest): Promise<Sprint> => {
    const res = await getApiClient().post<Sprint>(`/teams/${teamId}/sprints`, data)
    return res.data
  },

  setActive: async (teamId: string, sprintId: string): Promise<Sprint> => {
    const res = await getApiClient().patch<Sprint>(`/teams/${teamId}/sprints/${sprintId}/status`, {
      status: 'ACTIVE',
    })
    return res.data
  },

  moveTaskToSprint: async (teamId: string, sprintId: string, taskId: string): Promise<Task> => {
    const res = await getApiClient().post<Task>(
      `/teams/${teamId}/sprints/${sprintId}/tasks/${taskId}`
    )
    return res.data
  },

  moveTaskToBacklog: async (teamId: string, sprintId: string, taskId: string): Promise<Task> => {
    const res = await getApiClient().delete<Task>(
      `/teams/${teamId}/sprints/${sprintId}/tasks/${taskId}`
    )
    return res.data
  },

  completeSprint: async (teamId: string, sprintId: string): Promise<SprintCompletionResult> => {
    const res = await getApiClient().post<SprintCompletionResult>(
      `/teams/${teamId}/sprints/${sprintId}/complete`
    )
    return res.data
  },

  getPlanningData: async (teamId: string, sprintId: string): Promise<SprintPlanningData> => {
    const res = await getApiClient().get<SprintPlanningData>(
      `/teams/${teamId}/sprints/${sprintId}/planning`
    )
    return res.data
  },

  planNextSprint: async (teamId: string, data: PlanNextSprintRequest): Promise<Sprint> => {
    const res = await getApiClient().post<Sprint>(`/teams/${teamId}/sprints/plan`, data)
    return res.data
  },

  getAiSuggestion: async (teamId: string, goal: string, capacityPoints: number): Promise<import('../shared/types').SprintPlanSuggestion> => {
    const res = await getApiClient().post<import('../shared/types').SprintPlanSuggestion>(
      `/teams/${teamId}/sprints/ai-suggestion`, { goal, capacityPoints }
    )
    return res.data
  },

  reorderTasks: async (teamId: string, sprintId: string, taskIds: string[]): Promise<void> => {
    await getApiClient().patch(`/teams/${teamId}/sprints/${sprintId}/tasks/reorder`, { taskIds })
  },

  getBurndown: async (teamId: string, sprintId: string): Promise<BurndownData> => {
    const res = await getApiClient().get<BurndownData>(
      `/teams/${teamId}/sprints/${sprintId}/burndown`
    )
    return res.data
  },
}
