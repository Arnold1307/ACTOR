import { getApiClient } from '../shared/api/client'
import { InvitationDto, Team, TeamMember, TeamRole } from '../shared/types'

export interface DocumentPermissions {
  canUploadCompany?: boolean
  canUploadTeam?: boolean
  canUploadGroup?: boolean
}

export const teamsApi = {
  getMyTeams: async (): Promise<Team[]> => {
    const res = await getApiClient().get<Team[]>('/users/me/teams')
    return res.data
  },

  getTeam: async (teamId: string): Promise<Team> => {
    const res = await getApiClient().get<Team>(`/teams/${teamId}`)
    return res.data
  },

  createTeam: async (name: string): Promise<Team> => {
    const res = await getApiClient().post<Team>('/teams', { name })
    return res.data
  },

  getMembers: async (teamId: string): Promise<TeamMember[]> => {
    const res = await getApiClient().get<TeamMember[]>(`/teams/${teamId}/members`)
    return res.data
  },

  updateMemberRole: async (teamId: string, userId: string, teamRole: TeamRole): Promise<TeamMember> => {
    const res = await getApiClient().patch<TeamMember>(`/teams/${teamId}/members/${userId}/role`, { teamRole })
    return res.data
  },

  updateDocumentPermissions: async (teamId: string, userId: string, perms: DocumentPermissions): Promise<TeamMember> => {
    const res = await getApiClient().patch<TeamMember>(`/teams/${teamId}/members/${userId}/document-permissions`, perms)
    return res.data
  },

  uploadLogo: async (teamId: string, file: File): Promise<Team> => {
    const form = new FormData()
    form.append('file', file)
    const res = await getApiClient().post<Team>(`/teams/${teamId}/logo`, form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    return res.data
  },

  inviteUser: async (teamId: string, email: string, name: string, teamRole: TeamRole): Promise<InvitationDto> => {
    const res = await getApiClient().post<InvitationDto>(`/teams/${teamId}/invitations`, { email, name, teamRole })
    return res.data
  },
}
