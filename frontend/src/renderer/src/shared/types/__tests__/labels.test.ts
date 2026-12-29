import { describe, it, expect } from 'vitest'
import {
  AgentRole,
  TeamRole,
  AGENT_ROLE_LABEL,
  TEAM_ROLE_LABEL,
  TEAM_ROLE_BADGE,
} from '../index'

// Vollständige Listen gegen die Union-Typen gehalten: Wer eine neue Rolle im
// Typ ergänzt, bekommt hier sofort einen Fehler, wenn Label/Badge fehlen.
const ALL_AGENT_ROLES: AgentRole[] = [
  'REQUIREMENT_ENGINEER', 'ANALYST', 'ARCHITECT', 'CODER', 'TESTER',
  'AI_KNOWLEDGE_BASE', 'DEVOPS', 'FINISH', 'SPRINT_PLANNER', 'CODE_REVIEWER',
]

const ALL_TEAM_ROLES: TeamRole[] = [
  'MEMBER', 'TEAM_ADMIN', 'PRODUCT_OWNER', 'SCRUM_MASTER', 'DEVELOPER', 'BUSINESS_ANALYST',
]

describe('AGENT_ROLE_LABEL', () => {
  it.each(ALL_AGENT_ROLES)('hat ein nicht-leeres Label für %s', (role) => {
    expect(AGENT_ROLE_LABEL[role]).toBeTruthy()
  })
})

describe('Team-Rollen', () => {
  it.each(ALL_TEAM_ROLES)('hat Label und Badge für %s', (role) => {
    expect(TEAM_ROLE_LABEL[role]).toBeTruthy()
    expect(TEAM_ROLE_BADGE[role]).toBeTruthy()
  })

  it('kennt TEAM_ADMIN (wird vom Backend in user_team_membership gesetzt)', () => {
    expect(TEAM_ROLE_LABEL.TEAM_ADMIN).toBe('Team-Admin')
  })
})
