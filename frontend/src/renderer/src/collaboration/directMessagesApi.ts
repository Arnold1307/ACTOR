import { getApiClient } from '../shared/api/client'
import { DirectMessage, DirectConversation } from '../shared/types'

export const directMessagesApi = {
  getConversations: async (teamId: string): Promise<DirectConversation[]> => {
    const res = await getApiClient().get<DirectConversation[]>(
      `/teams/${teamId}/direct-messages/conversations`
    )
    return res.data
  },

  getConversation: async (teamId: string, partnerId: string): Promise<DirectMessage[]> => {
    const res = await getApiClient().get<DirectMessage[]>(
      `/teams/${teamId}/direct-messages/${partnerId}`
    )
    return res.data
  },

  send: async (teamId: string, receiverId: string, content: string): Promise<DirectMessage> => {
    const res = await getApiClient().post<DirectMessage>(
      `/teams/${teamId}/direct-messages/${receiverId}`,
      { content }
    )
    return res.data
  },
}
