import { DATA } from './dataPalette'
import {
  BarChart3, BookOpen, CalendarDays, CheckCircle2, ClipboardList,
  Code2, GitPullRequest, Server, TestTube, Wrench, type LucideIcon,
} from 'lucide-react'
import type { AgentRole } from './types'

export const AGENT_ROLE_META: Record<AgentRole, { Icon: LucideIcon; color: string }> = {
  REQUIREMENT_ENGINEER: { Icon: ClipboardList, color: DATA.purple },
  ANALYST: { Icon: BarChart3, color: DATA.blueLight },
  ARCHITECT: { Icon: Wrench, color: DATA.amber },
  CODER: { Icon: Code2, color: DATA.green },
  TESTER: { Icon: TestTube, color: DATA.orangeLight },
  AI_KNOWLEDGE_BASE: { Icon: BookOpen, color: DATA.purpleStrong },
  DEVOPS: { Icon: Server, color: DATA.slateLight },
  FINISH: { Icon: CheckCircle2, color: DATA.greenBright },
  SPRINT_PLANNER: { Icon: CalendarDays, color: DATA.teal },
  CODE_REVIEWER: { Icon: GitPullRequest, color: DATA.pink },
}
