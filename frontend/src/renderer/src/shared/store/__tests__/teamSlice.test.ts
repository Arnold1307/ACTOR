import { beforeEach, describe, expect, it, vi } from 'vitest'

const api = vi.hoisted(() => ({
  getActiveSprint: vi.fn(),
  getAllSprints: vi.fn(),
  getBacklogTasks: vi.fn(),
  getAgents: vi.fn(),
  updateAgent: vi.fn(),
  getVcsConnections: vi.fn(),
  getMcpConnections: vi.fn(),
  getMembers: vi.fn(),
  createTeam: vi.fn(),
  getUnreadCount: vi.fn(),
  getDocumentCount: vi.fn(),
}))

vi.mock('../../../work/sprints', () => ({
  sprintsApi: { getActive: api.getActiveSprint, getAll: api.getAllSprints },
}))
vi.mock('../../../work/backlogApi', () => ({ backlogApi: { getTasks: api.getBacklogTasks } }))
vi.mock('../../../work/agents', () => ({ agentsApi: { getAll: api.getAgents, update: api.updateAgent } }))
vi.mock('../../../integration/vcs', () => ({ vcsApi: { getConnections: api.getVcsConnections } }))
vi.mock('../../../integration/mcp', () => ({ mcpApi: { getConnections: api.getMcpConnections } }))
vi.mock('../../../team/teams', () => ({
  teamsApi: { getMembers: api.getMembers, createTeam: api.createTeam },
  DocumentPermissions: {},
}))
vi.mock('../../../team/adminTeamsApi', () => ({ adminTeamsApi: {} }))
vi.mock('../../../collaboration/messagesApi', () => ({ messagesApi: { getUnreadCount: api.getUnreadCount } }))
vi.mock('../../../collaboration/documents', () => ({ documentsApi: { getCount: api.getDocumentCount } }))
vi.mock('../../../identity/auth', () => ({ authApi: {} }))
vi.mock('../../../identity/absencesApi', () => ({ absencesApi: {} }))
vi.mock('../../api/client', () => ({ getApiClient: vi.fn(), initApiClient: vi.fn() }))

import { useAppStore } from '../useAppStore'

function deferred<T>() {
  let resolve!: (value: T) => void
  const promise = new Promise<T>((resolvePromise) => { resolve = resolvePromise })
  return { promise, resolve }
}

describe('teamSlice', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    useAppStore.setState({
      currentTeam: { id: 'team-a', name: 'Team A' },
      currentUserTeamRole: null,
      loadingData: true,
      error: null,
    })
  })

  it('ignores team data that finishes loading after the user switches teams', async () => {
    const staleSprint = deferred<{ id: string } | null>()
    api.getActiveSprint.mockImplementation((teamId: string) =>
      teamId === 'team-a' ? staleSprint.promise : Promise.resolve({ id: 'active-b' }),
    )
    api.getAllSprints.mockImplementation((teamId: string) => Promise.resolve([{ id: `sprint-${teamId}` }]))
    api.getBacklogTasks.mockImplementation((teamId: string) => Promise.resolve([{ id: `task-${teamId}` }]))
    api.getAgents.mockResolvedValue([])
    api.getVcsConnections.mockResolvedValue([])
    api.getMcpConnections.mockResolvedValue([])
    api.getMembers.mockResolvedValue([])
    api.getUnreadCount.mockResolvedValue(0)
    api.getDocumentCount.mockResolvedValue(0)

    const staleLoad = useAppStore.getState().loadTeamData('team-a')
    useAppStore.setState({ currentTeam: { id: 'team-b', name: 'Team B' }, loadingData: true })
    await useAppStore.getState().loadTeamData('team-b')

    staleSprint.resolve({ id: 'active-a' })
    await staleLoad

    expect(useAppStore.getState().activeSprint?.id).toBe('active-b')
    expect(useAppStore.getState().allSprints).toEqual([{ id: 'sprint-team-b' }])
    expect(useAppStore.getState().backlogTasks).toEqual([{ id: 'task-team-b' }])
    expect(useAppStore.getState().loadingData).toBe(false)
  })

  it('updates an agent through the store action and refreshes its cached record', async () => {
    const existing = { id: 'agent-1', name: 'Old', role: 'ANALYST' }
    const updated = { ...existing, name: 'New' }
    useAppStore.setState({ agents: [existing as never] })
    api.updateAgent.mockResolvedValue(updated)

    await expect(useAppStore.getState().updateAgent('agent-1', {
      name: 'New', systemPrompt: 'Prompt',
    })).resolves.toEqual(updated)
    expect(api.updateAgent).toHaveBeenCalledWith('agent-1', { name: 'New', systemPrompt: 'Prompt' })
    expect(useAppStore.getState().agents).toEqual([updated])
  })

  it('creates a team through the store and adds it to the cached team list', async () => {
    const team = { id: 'team-new', name: 'New Team' }
    api.createTeam.mockResolvedValue(team)

    await expect(useAppStore.getState().createTeam('New Team')).resolves.toEqual(team)

    expect(api.createTeam).toHaveBeenCalledWith('New Team')
    expect(useAppStore.getState().teams).toContainEqual(team)
  })
})
