import { getApiClient } from '../shared/api/client'
import { Task, TaskColumn, TaskPriority } from '../shared/types'

export interface CreateBacklogTaskRequest {
  title?: string
  description: string
  priority?: TaskPriority
  column?: TaskColumn
  documentId?: string
  velocity?: number
}

export interface JiraImportRequest {
  connectionId: string
  jql?: string
  maxResults?: number
}

export interface JiraImportResult {
  imported: number
  skipped: number
  importedKeys: string[]
}

export const backlogApi = {
  getTasks: async (teamId: string): Promise<Task[]> => {
    const res = await getApiClient().get<Task[]>(`/teams/${teamId}/backlog`)
    return res.data
  },

  createTask: async (teamId: string, data: CreateBacklogTaskRequest): Promise<Task> => {
    const res = await getApiClient().post<Task>(`/teams/${teamId}/backlog/tasks`, data)
    return res.data
  },

  importFromJira: async (teamId: string, data: JiraImportRequest): Promise<JiraImportResult> => {
    const res = await getApiClient().post<JiraImportResult>(`/teams/${teamId}/backlog/import/jira`, data)
    return res.data
  },
}
