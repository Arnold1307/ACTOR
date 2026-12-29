import type { StoreApi } from 'zustand'
import type { AppStore } from '../useAppStore'
import { VcsConnection, McpConnection, ServiceStatus } from '../../types'
import { vcsApi } from '../../../integration/vcs'
import { mcpApi, CreateMcpConnectionRequest } from '../../../integration/mcp'
import {
  HarnessCatalog,
  HarnessProposal,
  HarnessRun,
  HarnessWorkflowJob,
  harnessesApi,
} from '../../../integration/harnesses'

// ── State ────────────────────────────────────────────────
export interface IntegrationState {
  vcsConnections: VcsConnection[]
  mcpConnections: McpConnection[]
  services: ServiceStatus[]
}

// ── Actions ──────────────────────────────────────────────
export interface IntegrationActions {
  addVcsConnection(provider: string, name: string, repoUrl: string, accessToken: string, defaultBranch?: string): Promise<void>
  removeVcsConnection(connectionId: string): Promise<void>
  loadHarnessCatalog(teamId: string, connectionId: string): Promise<HarnessCatalog>
  loadHarnessRuns(teamId: string, harnessId: string, connectionId: string): Promise<HarnessRun[]>
  loadHarnessRunJobs(teamId: string, harnessId: string, runId: number, connectionId: string): Promise<HarnessWorkflowJob[]>
  proposeHarnessCatalog(teamId: string, proposal: HarnessProposal): Promise<string>
  addMcpConnection(data: CreateMcpConnectionRequest): Promise<void>
  removeMcpConnection(connectionId: string): Promise<void>
}

// ── Slice ────────────────────────────────────────────────
export type IntegrationSlice = IntegrationState & IntegrationActions

export function createIntegrationSlice(
  set: (partial: Partial<AppStore> | ((s: AppStore) => Partial<AppStore>)) => void,
  get: () => AppStore,
  _api: StoreApi<AppStore>
): IntegrationSlice {
  return {
    // State
    vcsConnections: [],
    mcpConnections: [],
    services: [],

    // Actions
    async addVcsConnection(provider, name, repoUrl, accessToken, defaultBranch) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const conn = await vcsApi.createConnection(currentTeam.id, {
        provider: provider as any,
        name,
        repoUrl,
        accessToken,
        defaultBranch,
      })
      set((s) => ({ vcsConnections: [...s.vcsConnections, conn] }))
    },

    async removeVcsConnection(connectionId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      await vcsApi.deleteConnection(currentTeam.id, connectionId)
      set((s) => ({ vcsConnections: s.vcsConnections.filter((c) => c.id !== connectionId) }))
    },

    async loadHarnessCatalog(teamId, connectionId) {
      return harnessesApi.getCatalog(teamId, connectionId)
    },

    async loadHarnessRuns(teamId, harnessId, connectionId) {
      return harnessesApi.getRuns(teamId, harnessId, connectionId)
    },

    async loadHarnessRunJobs(teamId, harnessId, runId, connectionId) {
      return harnessesApi.getRunJobs(teamId, harnessId, runId, connectionId)
    },

    async proposeHarnessCatalog(teamId, proposal) {
      return harnessesApi.createProposal(teamId, proposal)
    },

    async addMcpConnection(data) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const conn = await mcpApi.createConnection(currentTeam.id, data)
      set((s) => ({ mcpConnections: [...s.mcpConnections, conn] }))
    },

    async removeMcpConnection(connectionId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      await mcpApi.deleteConnection(currentTeam.id, connectionId)
      set((s) => ({ mcpConnections: s.mcpConnections.filter((c) => c.id !== connectionId) }))
    },
  }
}
