import { getApiClient } from '../shared/api/client'
import { UserAbsence, TeamAbsenceEntry } from '../shared/types'

export interface CreateAbsenceRequest {
  startDate: string
  endDate: string
  reason?: string
}

export const absencesApi = {
  getMyAbsences: (): Promise<UserAbsence[]> =>
    getApiClient().get('/users/me/absences').then((r) => r.data),

  createAbsence: (data: CreateAbsenceRequest): Promise<UserAbsence> =>
    getApiClient().post('/users/me/absences', data).then((r) => r.data),

  deleteAbsence: (absenceId: string): Promise<void> =>
    getApiClient().delete(`/users/me/absences/${absenceId}`).then(() => {}),

  getTeamAbsences: (teamId: string): Promise<TeamAbsenceEntry[]> =>
    getApiClient().get(`/teams/${teamId}/absences`).then((r) => r.data),
}
