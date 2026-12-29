import { describe, it, expect, vi, beforeEach } from 'vitest'
import { getApiClient } from '../../api/client'
import { authApi } from '../../../identity/auth'

// Mock API modules before importing the store
vi.mock('../../../identity/auth', () => ({
  authApi: {
    login: vi.fn(),
    register: vi.fn(),
    setupAdmin: vi.fn(),
    updateProfile: vi.fn(),
    me: vi.fn(),
    logout: vi.fn(),
    uploadLogo: vi.fn(),
    updateLlmSettings: vi.fn(),
    acceptInvitation: vi.fn(),
  },
}))

vi.mock('../../../team/teams', () => ({
  teamsApi: {
    getMyTeams: vi.fn(() => Promise.resolve([])),
    getTeamMembers: vi.fn(() => Promise.resolve([])),
    createTeam: vi.fn(),
    updateTeam: vi.fn(),
    deleteTeam: vi.fn(),
    inviteMember: vi.fn(),
    removeMember: vi.fn(),
    updateMemberRole: vi.fn(),
    selectTeam: vi.fn(),
  },
  DocumentPermissions: {},
}))

vi.mock('../../../identity/absencesApi', () => ({
  absencesApi: {
    getMyAbsences: vi.fn(() => Promise.resolve([])),
    getTeamAbsences: vi.fn(() => Promise.resolve([])),
    createAbsence: vi.fn(),
    deleteAbsence: vi.fn(),
  },
  CreateAbsenceRequest: {},
}))

vi.mock('../../api/client', () => ({
  getApiClient: vi.fn(),
  initApiClient: vi.fn(),
}))

vi.mock('../../../work/sprints', () => ({
  sprintsApi: { getAll: vi.fn(), getActive: vi.fn(), create: vi.fn(), setActive: vi.fn(), moveTaskToSprint: vi.fn(), moveTaskToBacklog: vi.fn(), reorderTasks: vi.fn(), completeSprint: vi.fn(), planNextSprint: vi.fn() },
  CreateSprintRequest: {},
}))

vi.mock('../../../work/tasks', () => ({
  tasksApi: { create: vi.fn(), update: vi.fn(), move: vi.fn(), delete: vi.fn(), assign: vi.fn(), unassign: vi.fn(), addWatcher: vi.fn(), removeWatcher: vi.fn(), addComment: vi.fn(), sendAgentMessage: vi.fn(), triggerCoderAction: vi.fn(), triggerKnowledgeBaseAction: vi.fn() },
  CreateTaskRequest: {},
  UpdateTaskRequest: {},
}))

vi.mock('../../../work/backlogApi', () => ({
  backlogApi: { getBacklog: vi.fn(), createTask: vi.fn() },
  CreateBacklogTaskRequest: {},
}))

vi.mock('../../../work/agents', () => ({
  agentsApi: { getAgents: vi.fn() },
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

describe('identitySlice', () => {
  beforeEach(() => {
    // Reset store to initial state before each test
    useAppStore.setState({
      user: null,
      notes: '',
      initializing: true,
      error: null,
    })
    // Reset mock call counts
    vi.clearAllMocks()
  })

  describe('setNotes', () => {
    it('updates notes state', () => {
      useAppStore.getState().setNotes('my notes')
      expect(useAppStore.getState().notes).toBe('my notes')
    })

    it('persists notes via electron IPC', () => {
      useAppStore.getState().setNotes('persisted')
      expect(window.electron.setNotes).toHaveBeenCalledWith('persisted')
    })

    it('replaces previous notes', () => {
      useAppStore.getState().setNotes('first')
      useAppStore.getState().setNotes('second')
      expect(useAppStore.getState().notes).toBe('second')
    })
  })

  describe('setError', () => {
    it('sets error message', () => {
      useAppStore.getState().setError('something broke')
      expect(useAppStore.getState().error).toBe('something broke')
    })

    it('clears error when set to null', () => {
      useAppStore.getState().setError('oops')
      useAppStore.getState().setError(null)
      expect(useAppStore.getState().error).toBeNull()
    })
  })

  describe('loadAuditLog', () => {
    it('requests and returns a filtered audit page', async () => {
      const page = { content: [], totalElements: 0, totalPages: 0, number: 0, size: 50 }
      const get = vi.fn().mockResolvedValue({ data: page })
      vi.mocked(getApiClient).mockReturnValue({ get } as never)
      const params = { page: 0, size: 50, action: 'TASK_MOVED' }

      await expect(useAppStore.getState().loadAuditLog(params)).resolves.toEqual(page)
      expect(get).toHaveBeenCalledWith('/audit', { params })
    })
  })

  it('stores and returns the admin created during initial setup', async () => {
    const user = { id: 'admin-1', username: 'Admin' } as never
    vi.mocked(authApi.setupAdmin).mockResolvedValue({ token: 'jwt', user })
    await expect(useAppStore.getState().setupAdmin('a@b.test', 'password123', 'Admin'))
      .resolves.toEqual({ token: 'jwt', user })
    expect(useAppStore.getState().user).toBe(user)
  })

  it('updates the stored profile after the API succeeds', async () => {
    const user = { id: 'user-1', username: 'Updated' } as never
    vi.mocked(authApi.updateProfile).mockResolvedValue(user)
    await expect(useAppStore.getState().updateProfile('Updated')).resolves.toBe(user)
    expect(useAppStore.getState().user).toBe(user)
  })

  it('clears the local session when logging out', async () => {
    useAppStore.setState({ user: { id: 'user-1', username: 'User' } as never, teams: [{ id: 'team-1' } as never] })
    vi.mocked(authApi.logout).mockResolvedValue()

    await useAppStore.getState().logout()

    expect(authApi.logout).toHaveBeenCalledOnce()
    expect(window.electron.setAuthToken).toHaveBeenCalledWith(null)
    expect(useAppStore.getState().user).toBeNull()
    expect(useAppStore.getState().teams).toEqual([])
  })
})
