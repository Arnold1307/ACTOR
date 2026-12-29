import { getApiClient } from '../shared/api/client'
import { Team } from '../shared/types'

export const adminTeamsApi = {
  getAllTeams: async (): Promise<Team[]> => {
    const res = await getApiClient().get<Team[]>('/admin/teams')
    return res.data
  },

  createTeamWithPO: async (teamName: string, poEmail: string, poName: string): Promise<Team> => {
    const res = await getApiClient().post<Team>('/admin/teams', { teamName, poEmail, poName })
    return res.data
  },
}
