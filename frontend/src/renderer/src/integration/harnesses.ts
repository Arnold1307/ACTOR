import { getApiClient } from '../shared/api/client'

export type HarnessCapability =
  | 'CODE_REVIEW'
  | 'SECURITY_SCAN'
  | 'SPEC_COVERAGE'
  | 'CI_GATE'
  | 'E2E'
  | 'MERGE_HANDOFF'
  | 'RELEASE_EVIDENCE'
  | 'TRACE_VALIDATION'

export interface HarnessDefinition {
  id: string
  name: string
  description: string
  category: string
  runner: string
  sourceUrl: string
  capabilities: HarnessCapability[]
  languages: string[]
  artifacts: string[]
  limitations: string[]
}

export interface HarnessCatalog {
  schemaVersion: number
  harnesses: HarnessDefinition[]
}

export interface HarnessProposal {
  connectionId: string
  catalog: HarnessCatalog
  title: string
  description: string
}

export interface HarnessRun {
  id: number
  title: string
  status: string
  conclusion: string | null
  event: string
  branch: string
  headSha: string
  htmlUrl: string
  createdAt: string
  durationMs: number | null
}

export interface HarnessWorkflowStep {
  number: number
  name: string
  status: string
  conclusion: string | null
  durationMs: number | null
}

export interface HarnessWorkflowJob {
  id: number
  name: string
  status: string
  conclusion: string | null
  durationMs: number | null
  steps: HarnessWorkflowStep[]
}

export const HARNESS_RUN_REPOSITORIES: Record<string, string> = {
  pruefstand: 'https://github.com/Arnold1307/Pipeline',
  'golden-path': 'https://github.com/Arnold1307/sdlc-plattform',
}

export const HARNESS_CAPABILITY_LABELS: Record<HarnessCapability, string> = {
  CODE_REVIEW: 'Code-Review',
  SECURITY_SCAN: 'Sicherheitsprüfung',
  SPEC_COVERAGE: 'Spezifikationsabdeckung',
  CI_GATE: 'CI-Gate',
  E2E: 'Ende-zu-Ende-Test',
  MERGE_HANDOFF: 'Übergabe und Merge',
  RELEASE_EVIDENCE: 'Release-Nachweis',
  TRACE_VALIDATION: 'Trace-Prüfung',
}

export const harnessesApi = {
  getCatalog: async (teamId: string, connectionId: string): Promise<HarnessCatalog> => {
    const response = await getApiClient().get<HarnessCatalog>(
      `/teams/${teamId}/harnesses`,
      { params: { connectionId } },
    )
    return response.data
  },

  createProposal: async (teamId: string, proposal: HarnessProposal): Promise<string> => {
    const response = await getApiClient().post<{ pullRequestUrl: string }>(
      `/teams/${teamId}/harnesses/proposals`,
      proposal,
    )
    return response.data.pullRequestUrl
  },

  getRuns: async (teamId: string, harnessId: string, connectionId: string): Promise<HarnessRun[]> => {
    const response = await getApiClient().get<HarnessRun[]>(
      `/teams/${teamId}/harnesses/${encodeURIComponent(harnessId)}/runs`,
      { params: { connectionId } },
    )
    return response.data
  },

  getRunJobs: async (
    teamId: string,
    harnessId: string,
    runId: number,
    connectionId: string,
  ): Promise<HarnessWorkflowJob[]> => {
    const response = await getApiClient().get<HarnessWorkflowJob[]>(
      `/teams/${teamId}/harnesses/${encodeURIComponent(harnessId)}/runs/${runId}/jobs`,
      { params: { connectionId } },
    )
    return response.data
  },
}
