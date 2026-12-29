import { getApiClient } from '../shared/api/client'
import { AgentChatEntry } from '../shared/types'

export const agentChatApi = {
  getHistory: async (teamId: string): Promise<AgentChatEntry[]> => {
    const res = await getApiClient().get<AgentChatEntry[]>(`/teams/${teamId}/agent-chat`)
    return res.data
  },
}

export async function streamAgentChat(
  teamId: string,
  content: string,
  documentIds: string[],
  taskId: string | null,
  onToken: (fullText: string) => void,
  onDone: (entry: AgentChatEntry) => void,
  onError: (msg: string) => void
): Promise<void> {
  const baseUrl = getApiClient().defaults.baseURL!
  const token = await window.electron.getAuthToken()

  let response: Response
  try {
    response = await fetch(`${baseUrl}/teams/${teamId}/agent-chat/stream`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: JSON.stringify({ content, documentIds, taskId }),
    })
  } catch {
    onError('Verbindung zum Server fehlgeschlagen')
    return
  }

  if (!response.ok) {
    onError('Agent-Chat fehlgeschlagen')
    return
  }

  const reader = response.body!.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let fullText = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() ?? ''

    for (const line of lines) {
      if (!line.startsWith('data:')) continue
      try {
        const json = JSON.parse(line.slice(5).trim())
        if (json.type === 'token') {
          fullText += json.content
          onToken(fullText)
        } else if (json.type === 'done') {
          onDone(json.entry as AgentChatEntry)
        } else if (json.type === 'error') {
          onError(json.message)
        }
      } catch { /* skip malformed line */ }
    }
  }
}
