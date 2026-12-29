import { describe, it, expect, vi } from 'vitest'

// Mock API modules before importing the store
vi.mock('../../../identity/auth', () => ({
  authApi: { login: vi.fn(), register: vi.fn(), me: vi.fn(), logout: vi.fn(), uploadLogo: vi.fn(), updateLlmSettings: vi.fn(), acceptInvitation: vi.fn() },
}))

vi.mock('../../../team/teams', () => ({
  teamsApi: { getMyTeams: vi.fn(() => Promise.resolve([])), getTeamMembers: vi.fn(() => Promise.resolve([])), createTeam: vi.fn(), updateTeam: vi.fn(), deleteTeam: vi.fn(), inviteMember: vi.fn(), removeMember: vi.fn(), updateMemberRole: vi.fn(), selectTeam: vi.fn() },
  DocumentPermissions: {},
}))

vi.mock('../../../identity/absencesApi', () => ({
  absencesApi: { getMyAbsences: vi.fn(() => Promise.resolve([])), getTeamAbsences: vi.fn(() => Promise.resolve([])), createAbsence: vi.fn(), deleteAbsence: vi.fn() },
  CreateAbsenceRequest: {},
}))

vi.mock('../../api/client', () => ({
  getApiClient: vi.fn(),
  initApiClient: vi.fn(),
}))

vi.mock('../../../work/sprints', () => ({
  sprintsApi: { getAll: vi.fn(), getActive: vi.fn(), create: vi.fn(), setActive: vi.fn(), moveTaskToSprint: vi.fn(), moveTaskToBacklog: vi.fn(), reorderTasks: vi.fn(), completeSprint: vi.fn(), planNextSprint: vi.fn(), getAiSuggestion: vi.fn() },
  CreateSprintRequest: {},
}))

vi.mock('../../../work/tasks', () => ({
  tasksApi: { create: vi.fn(), update: vi.fn(), move: vi.fn(), delete: vi.fn(), assign: vi.fn(), unassign: vi.fn(), addWatcher: vi.fn(), removeWatcher: vi.fn(), addComment: vi.fn(), sendAgentMessage: vi.fn(), triggerCoderAction: vi.fn(), triggerKnowledgeBaseAction: vi.fn(), cancelPipeline: vi.fn() },
  CreateTaskRequest: {},
  UpdateTaskRequest: {},
}))

vi.mock('../../../work/backlogApi', () => ({
  backlogApi: { getBacklog: vi.fn(), createTask: vi.fn() },
  CreateBacklogTaskRequest: {},
}))

vi.mock('../../../work/agents', () => ({
  agentsApi: { getAgents: vi.fn(), getAllForAdmin: vi.fn(), toggleActive: vi.fn(), update: vi.fn() },
}))

vi.mock('../../../team/adminTeamsApi', () => ({
  adminTeamsApi: { getAllTeams: vi.fn() },
}))

vi.mock('../../../integration/vcs', () => ({
  vcsApi: { listConnections: vi.fn(), createConnection: vi.fn(), deleteConnection: vi.fn(), testConnection: vi.fn(), listBranches: vi.fn(), createPR: vi.fn() },
}))

vi.mock('../../../integration/mcp', () => ({
  mcpApi: { listConnections: vi.fn(), createConnection: vi.fn(), deleteConnection: vi.fn() },
  CreateMcpConnectionRequest: {},
}))

vi.mock('../../../collaboration/messagesApi', () => ({
  messagesApi: { getMessages: vi.fn(), sendMessage: vi.fn(), getUnreadCount: vi.fn(), markRead: vi.fn() },
}))

vi.mock('../../../collaboration/documents', () => ({
  documentsApi: { list: vi.fn(), get: vi.fn(), create: vi.fn(), update: vi.fn(), delete: vi.fn(), count: vi.fn() },
}))

vi.mock('../../../collaboration/agentChatApi', () => ({
  agentChatApi: { getEntries: vi.fn(), sendMessage: vi.fn() },
}))

import { useAppStore } from '../useAppStore'
import { sprintsApi } from '../../../work/sprints'
import { tasksApi } from '../../../work/tasks'

describe('workSlice', () => {
  it('exports the workSlice in the store', () => {
    const state = useAppStore.getState()
    // Verify all work-slice state fields exist
    expect(state).toHaveProperty('activeSprint')
    expect(state).toHaveProperty('allSprints')
    expect(state).toHaveProperty('backlogTasks')
    expect(state).toHaveProperty('agents')
    expect(state).toHaveProperty('agentProcessing')
    expect(state).toHaveProperty('coderProcessing')
  })

  it('initializes work-slice state with defaults', () => {
    const state = useAppStore.getState()
    expect(state.activeSprint).toBeNull()
    expect(state.allSprints).toEqual([])
    expect(state.backlogTasks).toEqual([])
    expect(state.agents).toEqual([])
    expect(state.agentProcessing).toBe(false)
    expect(state.coderProcessing).toBe(false)
  })

  it('exports work-slice action methods', () => {
    const state = useAppStore.getState()
    expect(typeof state.createTask).toBe('function')
    expect(typeof state.updateTask).toBe('function')
    expect(typeof state.moveTask).toBe('function')
    expect(typeof state.deleteTask).toBe('function')
    expect(typeof state.sendAgentMessage).toBe('function')
    expect(typeof state.createSprint).toBe('function')
  })

  it('requests an AI sprint suggestion for the selected team', async () => {
    const suggestion = { recommendation: 'Keep scope small', selectedTaskIds: ['task-1'], totalEstimatedPoints: 3, warnings: [] }
    useAppStore.setState({ currentTeam: { id: 'team-1' } as never })
    vi.mocked(sprintsApi.getAiSuggestion).mockResolvedValue(suggestion)
    await expect(useAppStore.getState().suggestSprintPlan('Ship feature', 10)).resolves.toEqual(suggestion)
    expect(sprintsApi.getAiSuggestion).toHaveBeenCalledWith('team-1', 'Ship feature', 10)
  })

  it('delegates pipeline cancellation to the tasks API', async () => {
    vi.mocked(tasksApi.cancelPipeline).mockResolvedValue()
    await useAppStore.getState().cancelPipeline('task-1')
    expect(tasksApi.cancelPipeline).toHaveBeenCalledWith('task-1')
  })
})
