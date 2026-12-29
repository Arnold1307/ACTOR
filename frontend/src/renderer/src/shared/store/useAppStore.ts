import { create } from 'zustand'
import type { IdentitySlice } from './slices/identitySlice'
import type { TeamSlice } from './slices/teamSlice'
import type { WorkSlice } from './slices/workSlice'
import type { CollaborationSlice } from './slices/collaborationSlice'
import type { IntegrationSlice } from './slices/integrationSlice'
import { createIdentitySlice } from './slices/identitySlice'
import { createTeamSlice } from './slices/teamSlice'
import { createWorkSlice } from './slices/workSlice'
import { createCollaborationSlice } from './slices/collaborationSlice'
import { createIntegrationSlice } from './slices/integrationSlice'

export type InitResult = 'ok' | 'needs-login'

// ── Full Store type = union of all slices ────────────────
export interface AppStore extends IdentitySlice, TeamSlice, WorkSlice, CollaborationSlice, IntegrationSlice {}

// ── Composition entry point ──────────────────────────────
export const useAppStore = create<AppStore>()((...a) => ({
  ...createIdentitySlice(...a),
  ...createTeamSlice(...a),
  ...createWorkSlice(...a),
  ...createCollaborationSlice(...a),
  ...createIntegrationSlice(...a),
}))
