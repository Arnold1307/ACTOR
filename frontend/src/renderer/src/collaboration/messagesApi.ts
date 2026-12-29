import { getApiClient } from '../shared/api/client'
import { Message } from '../shared/types'

export const messagesApi = {
  getAll: async (teamId: string): Promise<Message[]> => {
    const res = await getApiClient().get<Message[]>(`/teams/${teamId}/messages`)
    return res.data
  },

  send: async (teamId: string, content: string): Promise<Message> => {
    const res = await getApiClient().post<Message>(`/teams/${teamId}/messages`, { content })
    return res.data
  },

  getUnreadCount: async (teamId: string): Promise<number> => {
    const res = await getApiClient().get<{ count: number }>(`/teams/${teamId}/messages/unread-count`)
    return res.data.count
  },

  markAllRead: async (teamId: string): Promise<void> => {
    await getApiClient().post(`/teams/${teamId}/messages/mark-read`)
  },
}
