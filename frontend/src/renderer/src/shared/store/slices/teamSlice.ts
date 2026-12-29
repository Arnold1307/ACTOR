import type { StoreApi } from 'zustand'
import type { AppStore } from '../useAppStore'
import { Team, TeamMember, TeamRole, Agent } from '../../types'
import { DocumentPermissions } from '../../../team/teams'
import { teamsApi } from '../../../team/teams'
import { adminTeamsApi } from '../../../team/adminTeamsApi'
import { sprintsApi } from '../../../work/sprints'
import { backlogApi } from '../../../work/backlogApi'
import { agentsApi, UpdateAgentRequest } from '../../../work/agents'
import { vcsApi } from '../../../integration/vcs'
import { mcpApi } from '../../../integration/mcp'
import { messagesApi } from '../../../collaboration/messagesApi'
import { documentsApi } from '../../../collaboration/documents'

// ── State ────────────────────────────────────────────────
export interface TeamState {
  teams: Team[]
  currentTeam: Team | null
  teamMembers: TeamMember[]
  currentUserTeamRole: TeamRole | null
  allTeams: Team[]
  loadingData: boolean
}

// ── Actions ──────────────────────────────────────────────
export interface TeamActions {
  selectTeam(teamId: string): Promise<void>
  createTeam(teamName: string): Promise<Team>
  loadTeamData(teamId: string): Promise<void>
  refreshSprint(): Promise<void>
  updateMemberRole(userId: string, teamRole: TeamRole): Promise<void>
  updateDocumentPermissions(userId: string, perms: DocumentPermissions): Promise<void>
  inviteTeamMember(email: string, name: string, teamRole: TeamRole): Promise<void>
  loadAllTeams(): Promise<void>
  createTeamWithPO(teamName: string, poEmail: string, poName: string): Promise<void>
  loadAgentsForAdmin(): Promise<void>
  toggleAgentActive(agentId: string): Promise<Agent>
  updateAgent(agentId: string, data: UpdateAgentRequest): Promise<Agent>
  uploadTeamLogo(file: File): Promise<void>
}

// ── Slice ────────────────────────────────────────────────
export type TeamSlice = TeamState & TeamActions

export function createTeamSlice(
  set: (partial: Partial<AppStore> | ((s: AppStore) => Partial<AppStore>)) => void,
  get: () => AppStore,
  _api: StoreApi<AppStore>
): TeamSlice {
  return {
    // State
    teams: [],
    currentTeam: null,
    teamMembers: [],
    currentUserTeamRole: null,
    allTeams: [],
    loadingData: false,

    // Actions
    async selectTeam(teamId) {
      if (get().currentTeam?.id === teamId) return
      const existing = get().teams.find((t) => t.id === teamId)
      set({
        currentTeam: existing ?? { id: teamId, name: '' },
        loadingData: true,
        activeSprint: null,
        allSprints: [],
        backlogTasks: [],
        agents: [],
        vcsConnections: [],
        mcpConnections: [],
        teamMembers: [],
        currentUserTeamRole: null,
        unreadMessageCount: 0,
        documentCount: 0,
        messages: [],
        agentChatEntries: [],
        documents: [],
        currentDocument: null,
      })
      await get().loadTeamData(teamId)
    },

    async createTeam(teamName) {
      const team = await teamsApi.createTeam(teamName)
      set((s) => ({ teams: [...s.teams, team] }))
      return team
    },

    async loadTeamData(teamId) {
      set({ loadingData: true, error: null })
      try {
        const [sprint, allSprints, backlogTasks, agents, vcsConnections, mcpConnections, teamMembers, unreadMessageCount, documentCount] =
          await Promise.all([
            sprintsApi.getActive(teamId),
            sprintsApi.getAll(teamId),
            backlogApi.getTasks(teamId),
            agentsApi.getAll(),
            vcsApi.getConnections(teamId),
            mcpApi.getConnections(teamId),
            teamsApi.getMembers(teamId),
            messagesApi.getUnreadCount(teamId),
            documentsApi.getCount(teamId),
          ])
        // Team selection can change while these parallel requests are in flight.
        // Ignore a stale response so it cannot replace the newly selected team's data.
        if (get().currentTeam?.id !== teamId) return
        const { user } = get()
        const currentUserTeamRole = user
          ? (teamMembers.find((m) => m.id === user.id)?.teamRole ?? null)
          : null
        set({ activeSprint: sprint, allSprints, backlogTasks, agents, vcsConnections, mcpConnections, teamMembers, currentUserTeamRole, unreadMessageCount, documentCount })
      } catch (err: any) {
        if (get().currentTeam?.id === teamId) {
          set({ error: err.response?.data?.message ?? err.message ?? 'Datenfehler beim Laden' })
        }
      } finally {
        if (get().currentTeam?.id === teamId) set({ loadingData: false })
      }
    },

    async refreshSprint() {
      const { currentTeam } = get()
      if (!currentTeam) return
      const sprint = await sprintsApi.getActive(currentTeam.id)
      set({ activeSprint: sprint })
    },

    async updateMemberRole(userId, teamRole) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const updated = await teamsApi.updateMemberRole(currentTeam.id, userId, teamRole)
      set((s) => ({
        teamMembers: s.teamMembers.map((m) => (m.id === userId ? updated : m)),
        currentUserTeamRole: s.user?.id === userId ? teamRole : s.currentUserTeamRole,
      }))
    },

    async updateDocumentPermissions(userId, perms) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const updated = await teamsApi.updateDocumentPermissions(currentTeam.id, userId, perms)
      set((s) => ({ teamMembers: s.teamMembers.map((m) => (m.id === userId ? updated : m)) }))
    },

    async inviteTeamMember(email, name, teamRole) {
      const { currentTeam } = get()
      if (!currentTeam) return
      await teamsApi.inviteUser(currentTeam.id, email, name, teamRole)
    },

    async loadAllTeams() {
      const teams = await adminTeamsApi.getAllTeams()
      set({ allTeams: teams })
    },

    async createTeamWithPO(teamName, poEmail, poName) {
      const team = await adminTeamsApi.createTeamWithPO(teamName, poEmail, poName)
      set((s) => ({ allTeams: [...s.allTeams, team] }))
    },

    async loadAgentsForAdmin() {
      const agents = await agentsApi.getAllForAdmin()
      set({ agents })
    },

    async toggleAgentActive(agentId: string) {
      const updated = await agentsApi.toggleActive(agentId)
      set((s) => ({ agents: s.agents.map((a) => (a.id === updated.id ? updated : a)) }))
      return updated
    },

    async updateAgent(agentId, data) {
      const updated = await agentsApi.update(agentId, data)
      set((s) => ({ agents: s.agents.map((a) => (a.id === updated.id ? updated : a)) }))
      return updated
    },

    async uploadTeamLogo(file) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const updatedTeam = await teamsApi.uploadLogo(currentTeam.id, file)
      set((s) => ({
        currentTeam: updatedTeam,
        teams: s.teams.map((t) => (t.id === updatedTeam.id ? updatedTeam : t)),
      }))
    },
  }
}
