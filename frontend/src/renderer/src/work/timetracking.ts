import { getApiClient } from '../shared/api/client'
import { TaskTimeEntry } from '../shared/types'

export const timeTrackingApi = {
  start(taskId: string): Promise<TaskTimeEntry> {
    return getApiClient().post(`/tasks/${taskId}/time/start`).then((r) => r.data)
  },

  stop(taskId: string, entryId: string): Promise<TaskTimeEntry> {
    return getApiClient().post(`/tasks/${taskId}/time/${entryId}/stop`).then((r) => r.data)
  },

  getEntries(taskId: string): Promise<TaskTimeEntry[]> {
    return getApiClient().get(`/tasks/${taskId}/time`).then((r) => r.data)
  },

  getActive(taskId: string): Promise<TaskTimeEntry | null> {
    return getApiClient()
      .get(`/tasks/${taskId}/time/active`)
      .then((r) => r.data)
      .catch(() => null)
  },

  getTotal(taskId: string): Promise<number> {
    return getApiClient().get(`/tasks/${taskId}/time/total`).then((r) => r.data)
  },
}

export function formatDuration(seconds: number): string {
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  const s = seconds % 60
  if (h > 0) return `${h}h ${m}m`
  if (m > 0) return `${m}m ${s}s`
  return `${s}s`
}
