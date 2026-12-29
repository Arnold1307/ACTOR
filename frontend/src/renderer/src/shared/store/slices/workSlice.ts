import type { StoreApi } from 'zustand'
import type { AppStore } from '../useAppStore'
import { Sprint, Task, TaskColumn, TaskPriority, Agent, CoderActionResult, KnowledgeBaseResult, SprintCompletionResult, PlanNextSprintRequest, SprintPlanSuggestion } from '../../types'
import { sprintsApi, CreateSprintRequest } from '../../../work/sprints'
import { tasksApi, CreateTaskRequest, UpdateTaskRequest } from '../../../work/tasks'
import { backlogApi, CreateBacklogTaskRequest } from '../../../work/backlogApi'

// ── Helpers ──────────────────────────────────────────────
function patchTask(
  state: Pick<AppStore, 'activeSprint' | 'allSprints' | 'backlogTasks'>,
  taskId: string,
  updater: (t: Task) => Task
) {
  return {
    activeSprint: state.activeSprint
      ? { ...state.activeSprint, tasks: state.activeSprint.tasks.map((t) => (t.id === taskId ? updater(t) : t)) }
      : null,
    allSprints: state.allSprints.map((s) => ({
      ...s,
      tasks: s.tasks.map((t) => (t.id === taskId ? updater(t) : t)),
    })),
    backlogTasks: state.backlogTasks.map((t) => (t.id === taskId ? updater(t) : t)),
  }
}

function findTask(
  state: Pick<AppStore, 'activeSprint' | 'allSprints' | 'backlogTasks'>,
  taskId: string
): Task | undefined {
  return (
    state.activeSprint?.tasks.find((t) => t.id === taskId) ??
    state.allSprints.flatMap((s) => s.tasks).find((t) => t.id === taskId) ??
    state.backlogTasks.find((t) => t.id === taskId)
  )
}

// ── State ────────────────────────────────────────────────
export interface WorkState {
  activeSprint: Sprint | null
  allSprints: Sprint[]
  backlogTasks: Task[]
  agents: Agent[]
  agentProcessing: boolean
  coderProcessing: boolean
}

// ── Actions ──────────────────────────────────────────────
export interface WorkActions {
  createTask(data: CreateTaskRequest): Promise<Task>
  createBacklogTask(data: Pick<CreateBacklogTaskRequest, 'description' | 'documentId'>): Promise<Task>
  updateTask(taskId: string, data: UpdateTaskRequest): Promise<void>
  moveTask(taskId: string, column: TaskColumn): Promise<void>
  deleteTask(taskId: string): Promise<void>
  addComment(taskId: string, content: string): Promise<void>
  appendTaskComment(taskId: string, comment: import('../../types').TaskComment): void
  sendAgentMessage(taskId: string, userMessage?: string, documentIds?: string[]): Promise<void>
  triggerCoderAction(taskId: string, projectPath: string, opts?: { message?: string; documentIds?: string[]; vcsConnectionId?: string }): Promise<CoderActionResult>
  triggerKnowledgeBaseAction(taskId: string): Promise<KnowledgeBaseResult>
  assignTask(taskId: string, userId: string): Promise<void>
  unassignTask(taskId: string): Promise<void>
  addWatcher(taskId: string, userId: string): Promise<void>
  removeWatcher(taskId: string, userId: string): Promise<void>
  createTaskForTeam(teamId: string, data: { title?: string; description: string; priority?: TaskPriority; documentId?: string; velocity?: number }): Promise<Task>
  createSprint(data: CreateSprintRequest): Promise<Sprint>
  setSprintActive(sprintId: string): Promise<void>
  moveTaskToSprint(taskId: string, sprintId: string): Promise<void>
  moveTaskToBacklog(taskId: string, sprintId: string): Promise<void>
  reorderSprintTasks(sprintId: string, taskIds: string[]): Promise<void>
  loadAllSprints(): Promise<void>
  completeSprint(sprintId: string): Promise<SprintCompletionResult>
  planNextSprint(data: PlanNextSprintRequest): Promise<Sprint>
  suggestSprintPlan(goal: string, capacityPoints: number): Promise<SprintPlanSuggestion>
  cancelPipeline(taskId: string): Promise<void>
}

// ── Slice ────────────────────────────────────────────────
export type WorkSlice = WorkState & WorkActions

export function createWorkSlice(
  set: (partial: Partial<AppStore> | ((s: AppStore) => Partial<AppStore>)) => void,
  get: () => AppStore,
  _api: StoreApi<AppStore>
): WorkSlice {
  return {
    // State
    activeSprint: null,
    allSprints: [],
    backlogTasks: [],
    agents: [],
    agentProcessing: false,
    coderProcessing: false,

    // Actions
    async createTask(data) {
      const task = await tasksApi.create(data)
      set((s) => ({
        activeSprint: s.activeSprint
          ? { ...s.activeSprint, tasks: [...s.activeSprint.tasks, task] }
          : null,
      }))
      return task
    },

    async createBacklogTask(data) {
      const { currentTeam } = get()
      if (!currentTeam) throw new Error('Kein Team ausgewählt')
      const task = await backlogApi.createTask(currentTeam.id, {
        description: data.description,
        documentId: data.documentId,
      })
      set((s) => ({ backlogTasks: [...s.backlogTasks, task] }))
      return task
    },

    async updateTask(taskId, data) {
      const prev = findTask(get(), taskId)
      set((s) => patchTask(s, taskId, (t) => ({ ...t, ...data, updatedAt: new Date().toISOString() })))
      try {
        const updated = await tasksApi.update(taskId, data)
        set((s) => patchTask(s, taskId, () => updated))
      } catch {
        if (prev) set((s) => patchTask(s, taskId, () => prev))
      }
    },

    async moveTask(taskId, column) {
      const prev = findTask(get(), taskId)
      set((s) => patchTask(s, taskId, (t) => ({ ...t, column })))
      try {
        await tasksApi.move(taskId, column)
      } catch {
        if (prev) set((s) => patchTask(s, taskId, () => prev))
      }
    },

    async deleteTask(taskId) {
      await tasksApi.delete(taskId)
      set((s) => ({
        activeSprint: s.activeSprint
          ? { ...s.activeSprint, tasks: s.activeSprint.tasks.filter((t) => t.id !== taskId) }
          : null,
        backlogTasks: s.backlogTasks.filter((t) => t.id !== taskId),
      }))
    },

    async assignTask(taskId, userId) {
      const prev = findTask(get(), taskId)
      const member = get().teamMembers.find((m) => m.id === userId)
      set((s) => patchTask(s, taskId, (t) => ({ ...t, assigneeId: userId, assigneeUsername: member?.username })))
      try {
        await tasksApi.assign(taskId, userId)
      } catch {
        if (prev) set((s) => patchTask(s, taskId, () => prev))
      }
    },

    async unassignTask(taskId) {
      const prev = findTask(get(), taskId)
      set((s) => patchTask(s, taskId, (t) => ({ ...t, assigneeId: undefined, assigneeUsername: undefined })))
      try {
        await tasksApi.unassign(taskId)
      } catch {
        if (prev) set((s) => patchTask(s, taskId, () => prev))
      }
    },

    async addWatcher(taskId, userId) {
      const member = get().teamMembers.find((m) => m.id === userId)
      if (!member) return
      set((s) => patchTask(s, taskId, (t) => ({
        ...t,
        watchers: [...(t.watchers ?? []), { userId, username: member.username }],
      })))
      try {
        await tasksApi.addWatcher(taskId, userId)
      } catch {
        set((s) => patchTask(s, taskId, (t) => ({
          ...t,
          watchers: t.watchers.filter((w) => w.userId !== userId),
        })))
      }
    },

    async removeWatcher(taskId, userId) {
      const prev = findTask(get(), taskId)
      set((s) => patchTask(s, taskId, (t) => ({
        ...t,
        watchers: t.watchers.filter((w) => w.userId !== userId),
      })))
      try {
        await tasksApi.removeWatcher(taskId, userId)
      } catch {
        if (prev) set((s) => patchTask(s, taskId, () => prev))
      }
    },

    async createTaskForTeam(teamId, data) {
      const { currentTeam } = get()
      const task = await backlogApi.createTask(teamId, data)
      if (currentTeam?.id === teamId) {
        set((s) => ({ backlogTasks: [...s.backlogTasks, task] }))
      }
      return task
    },

    async addComment(taskId, content) {
      const comment = await tasksApi.addComment(taskId, content)
      set((s) => patchTask(s, taskId, (t) => ({ ...t, comments: [...t.comments, comment] })))
    },

    appendTaskComment(taskId, comment) {
      set((s) => patchTask(s, taskId, (t) => ({ ...t, comments: [...t.comments, comment] })))
    },

    async sendAgentMessage(taskId, userMessage, documentIds) {
      set({ agentProcessing: true, error: null })
      try {
        await tasksApi.sendAgentMessage(taskId, userMessage, documentIds)
      } catch (err: any) {
        set({ error: err.response?.data?.message ?? 'Agenten-Aufruf fehlgeschlagen' })
      } finally {
        set({ agentProcessing: false })
      }
    },

    async triggerCoderAction(taskId, projectPath, opts) {
      set({ coderProcessing: true, error: null })
      try {
        const result = await tasksApi.triggerCoderAction(taskId, projectPath, opts)
        return result
      } catch (err: any) {
        const msg = err.response?.data?.message ?? 'Coder-Aktion fehlgeschlagen'
        console.error('[CoderAgent] Fehler:', {
          message: msg,
          taskId,
          projectPath,
          httpStatus: err.response?.status,
          httpError: err.response?.data?.error,
          detail: err.response?.data,
        })
        set({ error: msg })
        throw new Error(msg)
      } finally {
        set({ coderProcessing: false })
      }
    },

    async triggerKnowledgeBaseAction(taskId) {
      set({ agentProcessing: true, error: null })
      try {
        const result = await tasksApi.triggerKnowledgeBaseAction(taskId)
        return result
      } catch (err: any) {
        const msg = err.response?.data?.message ?? 'Knowledge Base Aktion fehlgeschlagen'
        set({ error: msg })
        throw new Error(msg)
      } finally {
        set({ agentProcessing: false })
      }
    },

    async createSprint(data) {
      const { currentTeam } = get()
      if (!currentTeam) throw new Error('Kein Team ausgewählt')
      const sprint = await sprintsApi.create(currentTeam.id, data)
      set((s) => ({ allSprints: [sprint, ...s.allSprints] }))
      return sprint
    },

    async setSprintActive(sprintId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const sprint = await sprintsApi.setActive(currentTeam.id, sprintId)
      set((s) => ({
        activeSprint: sprint,
        allSprints: s.allSprints.map((sp) =>
          sp.id === sprintId ? sprint : sp.status === 'ACTIVE' ? { ...sp, status: 'PLANNED' } : sp
        ),
      }))
    },

    async moveTaskToSprint(taskId, sprintId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const task = await sprintsApi.moveTaskToSprint(currentTeam.id, sprintId, taskId)
      // remove from backlog, add to sprint in allSprints
      set((s) => ({
        backlogTasks: s.backlogTasks.filter((t) => t.id !== taskId),
        allSprints: s.allSprints.map((sp) =>
          sp.id === sprintId ? { ...sp, tasks: [...sp.tasks, task] } : sp
        ),
        activeSprint:
          s.activeSprint?.id === sprintId
            ? { ...s.activeSprint, tasks: [...s.activeSprint.tasks, task] }
            : s.activeSprint,
      }))
    },

    async moveTaskToBacklog(taskId, sprintId) {
      const { currentTeam } = get()
      if (!currentTeam) return
      const task = await sprintsApi.moveTaskToBacklog(currentTeam.id, sprintId, taskId)
      set((s) => ({
        backlogTasks: [...s.backlogTasks, task],
        allSprints: s.allSprints.map((sp) =>
          sp.id === sprintId ? { ...sp, tasks: sp.tasks.filter((t) => t.id !== taskId) } : sp
        ),
        activeSprint:
          s.activeSprint?.id === sprintId
            ? { ...s.activeSprint, tasks: s.activeSprint.tasks.filter((t) => t.id !== taskId) }
            : s.activeSprint,
      }))
    },

    async reorderSprintTasks(sprintId, taskIds) {
      const { currentTeam } = get()
      if (!currentTeam) return
      // Optimistic: update task positions in allSprints and activeSprint
      const applyOrder = (tasks: Task[]): Task[] => {
        const ordered = [...tasks].sort((a, b) => {
          const ai = taskIds.indexOf(a.id)
          const bi = taskIds.indexOf(b.id)
          if (ai === -1 && bi === -1) return 0
          if (ai === -1) return 1
          if (bi === -1) return -1
          return ai - bi
        })
        return ordered.map((t, i) => ({ ...t, position: i }))
      }
      set((s) => ({
        allSprints: s.allSprints.map((sp) =>
          sp.id === sprintId ? { ...sp, tasks: applyOrder(sp.tasks) } : sp
        ),
        activeSprint:
          s.activeSprint?.id === sprintId
            ? { ...s.activeSprint, tasks: applyOrder(s.activeSprint.tasks) }
            : s.activeSprint,
      }))
      await sprintsApi.reorderTasks(currentTeam.id, sprintId, taskIds)
    },

    async loadAllSprints() {
      const { currentTeam } = get()
      if (!currentTeam) return
      const allSprints = await sprintsApi.getAll(currentTeam.id)
      set({ allSprints })
    },

    async completeSprint(sprintId) {
      const { currentTeam } = get()
      if (!currentTeam) throw new Error('Kein Team ausgewählt')
      const result = await sprintsApi.completeSprint(currentTeam.id, sprintId)
      set((s) => ({
        activeSprint: null,
        allSprints: s.allSprints.map((sp) => (sp.id === sprintId ? result.sprint : sp)),
      }))
      return result
    },

    async planNextSprint(data) {
      const { currentTeam } = get()
      if (!currentTeam) throw new Error('Kein Team ausgewählt')
      const sprint = await sprintsApi.planNextSprint(currentTeam.id, data)
      set((s) => ({
        allSprints: [sprint, ...s.allSprints],
        backlogTasks: s.backlogTasks.filter((t) => !data.taskIds.includes(t.id)),
      }))
      return sprint
    },

    async suggestSprintPlan(goal, capacityPoints) {
      const { currentTeam } = get()
      if (!currentTeam) throw new Error('Kein Team ausgewählt')
      return sprintsApi.getAiSuggestion(currentTeam.id, goal, capacityPoints)
    },

    async cancelPipeline(taskId) {
      await tasksApi.cancelPipeline(taskId)
    },
  }
}
