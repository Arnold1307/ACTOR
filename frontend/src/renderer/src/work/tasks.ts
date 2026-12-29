import { getApiClient } from '../shared/api/client'
import {
  Task, TaskComment, TaskColumn, TaskPriority,
  CoderActionResult, KnowledgeBaseResult, TaskAgentResult, PushCodeResult, AgentRole, AgentNotification
} from '../shared/types'

export interface PipelineEvent {
  type: 'pipeline-start' | 'stage-start' | 'token' | 'stage-complete' | 'stage-skipped' |
        'pipeline-complete' | 'pipeline-cancelled' | 'pipeline-error'
  column?: TaskColumn
  content?: string
  agentResult?: TaskAgentResult
  message?: string
  reason?: string
  totalColumns?: number
  columns?: TaskColumn[]
}

export async function streamPipeline(
  taskId: string,
  opts: { startColumn?: TaskColumn; stopBefore?: TaskColumn },
  onEvent: (event: PipelineEvent) => void
): Promise<void> {
  const baseUrl = getApiClient().defaults.baseURL!
  const token = await window.electron.getAuthToken()

  let response: Response
  try {
    response = await fetch(`${baseUrl}/tasks/${taskId}/run-pipeline`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify(opts),
    })
  } catch {
    onEvent({ type: 'pipeline-error', message: 'Verbindung fehlgeschlagen' })
    return
  }

  if (!response.ok) {
    onEvent({ type: 'pipeline-error', message: 'Pipeline konnte nicht gestartet werden' })
    return
  }

  const reader = response.body!.getReader()
  const decoder = new TextDecoder()
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() ?? ''
    for (const line of lines) {
      if (!line.startsWith('data:')) continue
      const data = line.slice(5).trim()
      if (!data) continue
      try {
        onEvent(JSON.parse(data) as PipelineEvent)
      } catch { /* ignore */ }
    }
  }
}

export async function streamAgentMessage(
  taskId: string,
  body: { userMessage?: string; documentIds?: string[] },
  onToken: (fullText: string) => void,
  onDone: (agentResult: TaskAgentResult) => void,
  onError: (msg: string) => void
): Promise<void> {
  const baseUrl = getApiClient().defaults.baseURL!
  const token = await window.electron.getAuthToken()

  let response: Response
  try {
    response = await fetch(`${baseUrl}/tasks/${taskId}/agent-stream`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify(body),
    })
  } catch {
    onError('Verbindung zum Server fehlgeschlagen')
    return
  }

  if (!response.ok) {
    onError('Agent-Aufruf fehlgeschlagen')
    return
  }

  const reader = response.body!.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let fullText = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() ?? ''

    for (const line of lines) {
      if (!line.startsWith('data:')) continue
      const data = line.slice(5).trim()
      if (!data) continue
      try {
        const event = JSON.parse(data)
        if (event.type === 'token') {
          fullText += event.content
          onToken(fullText)
        } else if (event.type === 'done') {
          onDone(event.agentResult as TaskAgentResult)
        } else if (event.type === 'error') {
          onError(event.message ?? 'Agenten-Fehler')
        }
      } catch { /* ignore unparseable chunks */ }
    }
  }
}

export interface CreateTaskRequest {
  title: string
  description: string
  priority: TaskPriority
  column: TaskColumn
  sprintId?: string
  backlogId?: string
}

export interface UpdateTaskRequest {
  title?: string
  description?: string
  priority?: TaskPriority
  column?: TaskColumn
  velocity?: number
  documentId?: string
  clearDocument?: boolean
}

export const tasksApi = {
  create: async (data: CreateTaskRequest): Promise<Task> => {
    const res = await getApiClient().post<Task>('/tasks', data)
    return res.data
  },

  get: async (taskId: string): Promise<Task> => {
    const res = await getApiClient().get<Task>(`/tasks/${taskId}`)
    return res.data
  },

  update: async (taskId: string, data: UpdateTaskRequest): Promise<Task> => {
    const res = await getApiClient().put<Task>(`/tasks/${taskId}`, data)
    return res.data
  },

  delete: async (taskId: string): Promise<void> => {
    await getApiClient().delete(`/tasks/${taskId}`)
  },

  move: async (taskId: string, column: TaskColumn): Promise<Task> => {
    const res = await getApiClient().patch<Task>(`/tasks/${taskId}/column`, { column })
    return res.data
  },

  addComment: async (taskId: string, content: string): Promise<TaskComment> => {
    const res = await getApiClient().post<TaskComment>(`/tasks/${taskId}/comments`, { content })
    return res.data
  },

  sendAgentMessage: async (taskId: string, userMessage?: string, documentIds?: string[]): Promise<TaskComment> => {
    const res = await getApiClient().post<TaskComment>(`/tasks/${taskId}/agent-message`, { userMessage, documentIds })
    return res.data
  },

  triggerCoderAction: async (
    taskId: string,
    projectPath: string,
    opts?: { vcsConnectionId?: string; branchName?: string; message?: string; documentIds?: string[] }
  ): Promise<CoderActionResult> => {
    const res = await getApiClient().post<CoderActionResult>(`/tasks/${taskId}/coder-action`, {
      projectPath,
      vcsConnectionId: opts?.vcsConnectionId,
      branchName: opts?.branchName,
      message: opts?.message,
      documentIds: opts?.documentIds,
    })
    return res.data
  },

  triggerKnowledgeBaseAction: async (taskId: string): Promise<KnowledgeBaseResult> => {
    const res = await getApiClient().post<KnowledgeBaseResult>(`/tasks/${taskId}/kb-action`)
    return res.data
  },

  getAgentResults: async (taskId: string): Promise<TaskAgentResult[]> => {
    const res = await getApiClient().get<TaskAgentResult[]>(`/tasks/${taskId}/agent-results`)
    return res.data
  },

  getAgentResult: async (taskId: string, role: AgentRole): Promise<TaskAgentResult | null> => {
    try {
      const res = await getApiClient().get<TaskAgentResult>(`/tasks/${taskId}/agent-result/${role}`)
      return res.data
    } catch {
      return null
    }
  },

  pushCode: async (taskId: string, branchName?: string): Promise<PushCodeResult> => {
    const res = await getApiClient().post<PushCodeResult>(
      `/tasks/${taskId}/agent-result/push-code`,
      { branchName }
    )
    return res.data
  },

  pushDocs: async (taskId: string, branchName?: string): Promise<TaskAgentResult> => {
    const res = await getApiClient().post<TaskAgentResult>(
      `/tasks/${taskId}/agent-result/push-docs`,
      { branchName }
    )
    return res.data
  },

  createPr: async (taskId: string): Promise<TaskAgentResult> => {
    const res = await getApiClient().post<TaskAgentResult>(`/tasks/${taskId}/devops/create-pr`)
    return res.data
  },

  cancelPipeline: async (taskId: string): Promise<void> => {
    await getApiClient().delete(`/tasks/${taskId}/pipeline`)
  },

  generateTitle: async (description: string): Promise<string> => {
    const res = await getApiClient().post<{ title: string }>('/tasks/generate-title', { description })
    return res.data.title
  },

  getPrStatus: async (taskId: string): Promise<TaskAgentResult | null> => {
    try {
      const res = await getApiClient().get<TaskAgentResult>(`/tasks/${taskId}/devops/pr-status`)
      return res.data
    } catch {
      return null
    }
  },

  reviewPr: async (taskId: string, prUrl: string): Promise<TaskAgentResult> => {
    const res = await getApiClient().post<TaskAgentResult>(`/tasks/${taskId}/review-pr`, { prUrl })
    return res.data
  },

  assign: async (taskId: string, userId: string): Promise<Task> => {
    const res = await getApiClient().patch<Task>(`/tasks/${taskId}/assign`, { userId })
    return res.data
  },

  unassign: async (taskId: string): Promise<Task> => {
    const res = await getApiClient().patch<Task>(`/tasks/${taskId}/unassign`, {})
    return res.data
  },

  addWatcher: async (taskId: string, userId: string): Promise<Task> => {
    const res = await getApiClient().post<Task>(`/tasks/${taskId}/watchers`, { userId })
    return res.data
  },

  removeWatcher: async (taskId: string, userId: string): Promise<Task> => {
    const res = await getApiClient().delete<Task>(`/tasks/${taskId}/watchers/${userId}`)
    return res.data
  },
}

export const agentNotificationsApi = {
  getAll: async (): Promise<AgentNotification[]> => {
    const res = await getApiClient().get<AgentNotification[]>('/agent-notifications')
    return res.data
  },
  getUnreadCount: async (): Promise<number> => {
    const res = await getApiClient().get<number>('/agent-notifications/unread-count')
    return res.data
  },
  markRead: async (id: string): Promise<void> => {
    await getApiClient().post(`/agent-notifications/${id}/mark-read`)
  },
  markAllRead: async (): Promise<void> => {
    await getApiClient().post('/agent-notifications/mark-all-read')
  },
}
