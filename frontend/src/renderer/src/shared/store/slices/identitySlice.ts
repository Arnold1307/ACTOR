import type { StoreApi } from 'zustand'
import type { AppStore } from '../useAppStore'
import { User, UserAbsence, TeamAbsenceEntry, AdminUser, AuditPage } from '../../types'
import { authApi } from '../../../identity/auth'
import { teamsApi } from '../../../team/teams'
import { absencesApi, CreateAbsenceRequest } from '../../../identity/absencesApi'
import { getApiClient } from '../../api/client'

export type InitResult = 'ok' | 'needs-login'

// ── State ────────────────────────────────────────────────
export interface IdentityState {
  user: User | null
  notes: string
  initializing: boolean
  error: string | null
  myAbsences: UserAbsence[]
  teamAbsences: TeamAbsenceEntry[]
  adminUsers: AdminUser[]
}

// ── Actions ──────────────────────────────────────────────
export interface IdentityActions {
  initialize(): Promise<InitResult>
  login(email: string, password: string): Promise<void>
  register(email: string, password: string, username: string): Promise<void>
  setupAdmin(email: string, password: string, username: string): Promise<{ token: string; user: User }>
  updateProfile(username: string): Promise<User>
  logout(): Promise<void>
  setNotes(notes: string): void
  setError(error: string | null): void
  loadMyAbsences(): Promise<void>
  loadTeamAbsences(): Promise<void>
  createAbsence(data: CreateAbsenceRequest): Promise<UserAbsence>
  deleteAbsence(absenceId: string): Promise<void>
  loadAdminUsers(): Promise<void>
  loadAuditLog(params: Record<string, string | number>): Promise<AuditPage>
  setUserLlmSettings(userId: string, llmBaseUrl: string, apiKey: string, llmModel: string): Promise<void>
  uploadUserLogo(file: File): Promise<void>
  updateLlmSettings(apiKey: string, model: string, baseUrl: string): Promise<void>
  acceptInvitation(token: string, password: string): Promise<void>
}

// ── Slice ────────────────────────────────────────────────
export type IdentitySlice = IdentityState & IdentityActions

export function createIdentitySlice(
  set: (partial: Partial<AppStore> | ((s: AppStore) => Partial<AppStore>)) => void,
  get: () => AppStore,
  _api: StoreApi<AppStore>
): IdentitySlice {
  return {
    // State
    user: null,
    notes: '',
    initializing: true,
    error: null,
    myAbsences: [],
    teamAbsences: [],
    adminUsers: [],

    // Actions
    async initialize() {
      set({ initializing: true })
      const [token, savedNotes] = await Promise.all([
        window.electron.getAuthToken(),
        window.electron.getNotes(),
      ])
      set({ notes: savedNotes })
      if (!token) {
        set({ initializing: false })
        return 'needs-login'
      }
      try {
        const user = await authApi.me()
        const teams = await teamsApi.getMyTeams()
        set({ user, teams })
        if (teams.length > 0) {
          await get().selectTeam(teams[0].id)
        }
        return 'ok'
      } catch {
        await window.electron.setAuthToken(null)
        set({ user: null, initializing: false })
        return 'needs-login'
      } finally {
        set({ initializing: false })
      }
    },

    async login(email, password) {
      const { token, user } = await authApi.login({ email, password })
      await window.electron.setAuthToken(token)
      try {
        const teams = await teamsApi.getMyTeams()
        set({ user, teams })
        if (teams.length > 0) {
          await get().selectTeam(teams[0].id)
        }
      } catch {
        await window.electron.setAuthToken(null)
        throw new Error('Login erfolgreich, aber Team-Daten konnten nicht geladen werden.')
      }
    },

    async register(email, password, username) {
      const { token, user } = await authApi.register({ email, password, username })
      await window.electron.setAuthToken(token)
      try {
        const teams = await teamsApi.getMyTeams()
        set({ user, teams })
        if (teams.length > 0) {
          await get().selectTeam(teams[0].id)
        }
      } catch {
        await window.electron.setAuthToken(null)
        throw new Error('Registrierung erfolgreich, aber Team-Daten konnten nicht geladen werden.')
      }
    },

    async setupAdmin(email, password, username) {
      const response = await authApi.setupAdmin({ email, password, username })
      set({ user: response.user })
      return response
    },

    async updateProfile(username) {
      const user = await authApi.updateProfile(username)
      set({ user })
      return user
    },

    async logout() {
      try {
        await authApi.logout()
      } catch {
        // best-effort
      }
      await window.electron.setAuthToken(null)
      await window.electron.clearUser().catch(() => { })
      await window.electron.clearNotes().catch(() => { })
      set({
        user: null,
        teams: [],
        currentTeam: null,
        teamMembers: [],
        currentUserTeamRole: null,
        activeSprint: null,
        allSprints: [],
        backlogTasks: [],
        agents: [],
        vcsConnections: [],
        mcpConnections: [],
        messages: [],
        unreadMessageCount: 0,
        agentChatEntries: [],
        documents: [],
        documentCount: 0,
        currentDocument: null,
      })
    },

    setNotes(notes) {
      window.electron.setNotes(notes)
      set({ notes })
    },

    setError(error) {
      set({ error })
    },

    async loadMyAbsences() {
      const absences = await absencesApi.getMyAbsences()
      set({ myAbsences: absences })
    },

    async loadTeamAbsences() {
      const { currentTeam } = get()
      if (!currentTeam) return
      const absences = await absencesApi.getTeamAbsences(currentTeam.id)
      set({ teamAbsences: absences })
    },

    async createAbsence(data) {
      const absence = await absencesApi.createAbsence(data)
      const { user } = get()
      set((s) => ({
        myAbsences: [...s.myAbsences, absence].sort((a, b) => a.startDate.localeCompare(b.startDate)),
        teamAbsences: user
          ? [...s.teamAbsences, {
              id: absence.id,
              userId: user.id,
              username: user.username,
              startDate: absence.startDate,
              endDate: absence.endDate,
              reason: absence.reason,
            }].sort((a, b) => a.startDate.localeCompare(b.startDate))
          : s.teamAbsences,
      }))
      return absence
    },

    async deleteAbsence(absenceId) {
      await absencesApi.deleteAbsence(absenceId)
      set((s) => ({
        myAbsences: s.myAbsences.filter((a) => a.id !== absenceId),
        teamAbsences: s.teamAbsences.filter((a) => a.id !== absenceId),
      }))
    },

    async loadAdminUsers() {
      const res = await getApiClient().get<AdminUser[]>('/admin/users')
      set({ adminUsers: res.data })
    },

    async loadAuditLog(params) {
      const res = await getApiClient().get<AuditPage>('/audit', { params })
      return res.data
    },

    async setUserLlmSettings(userId, llmBaseUrl, apiKey, llmModel) {
      await getApiClient().put(`/admin/users/${userId}/llm-settings`, { llmBaseUrl, apiKey, llmModel })
    },

    async uploadUserLogo(file) {
      const updatedUser = await authApi.uploadLogo(file)
      set({ user: updatedUser })
    },

    async updateLlmSettings(apiKey, model, baseUrl) {
      const updatedUser = await authApi.updateLlmSettings(apiKey, model, baseUrl)
      set({ user: updatedUser })
    },

    async acceptInvitation(token, password) {
      const { token: jwt, user } = await authApi.acceptInvitation(token, password)
      await window.electron.setAuthToken(jwt)
      await window.electron.clearPendingInviteToken()
      const teams = await teamsApi.getMyTeams()
      set({ user, teams })
      if (teams.length > 0) await get().selectTeam(teams[0].id)
    },
  }
}
