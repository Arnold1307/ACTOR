import { getApiClient } from '../shared/api/client'
import { User } from '../shared/types'

export interface LoginRequest {
  email: string
  password: string
}

export interface RegisterRequest {
  email: string
  password: string
  username: string
}

export interface AuthResponse {
  token: string
  user: User
}

export const authApi = {
  setupAdmin: async (data: RegisterRequest): Promise<AuthResponse> => {
    const res = await getApiClient().post<AuthResponse>('/system/setup', data)
    getApiClient().defaults.headers.common['Authorization'] = `Bearer ${res.data.token}`
    return res.data
  },
  login: async (data: LoginRequest): Promise<AuthResponse> => {
    const res = await getApiClient().post<AuthResponse>('/auth/login', data)
    return res.data
  },

  register: async (data: RegisterRequest): Promise<AuthResponse> => {
    const res = await getApiClient().post<AuthResponse>('/auth/register', data)
    return res.data
  },

  logout: async (): Promise<void> => {
    await getApiClient().post('/auth/logout').catch((err) => {
      console.warn('Backend logout failed:', err?.response?.status ?? err?.message)
    })
  },

  me: async (): Promise<User> => {
    const res = await getApiClient().get<User>('/users/me')
    return res.data
  },

  updateProfile: async (username: string): Promise<User> => {
    const res = await getApiClient().put<User>('/users/me', { username })
    return res.data
  },

  uploadLogo: async (file: File): Promise<User> => {
    const form = new FormData()
    form.append('file', file)
    const res = await getApiClient().post<User>('/users/me/logo', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    })
    return res.data
  },

  updateLlmSettings: async (apiKey: string, model: string, baseUrl: string): Promise<User> => {
    const res = await getApiClient().put<User>('/users/me/llm-settings', { apiKey, model, baseUrl })
    return res.data
  },

  acceptInvitation: async (token: string, password: string): Promise<AuthResponse> => {
    const res = await getApiClient().post<AuthResponse>(`/invitations/${token}/accept`, { password })
    return res.data
  },

  getInvitation: async (token: string) => {
    const res = await getApiClient().get(`/invitations/${token}`)
    return res.data
  },

  setupStatus: async (): Promise<{ adminExists: boolean }> => {
    const res = await getApiClient().get<{ adminExists: boolean }>('/system/setup-status')
    return res.data
  },

  getLlmPreview: async (): Promise<{ llmBaseUrl: string | null; apiKeyMasked: string | null; llmModel: string | null } | null> => {
    const res = await getApiClient().get('/users/me/llm-preview')
    return res.status === 204 ? null : res.data
  },
}
