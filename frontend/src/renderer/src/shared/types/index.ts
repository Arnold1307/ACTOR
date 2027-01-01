import { DATA } from '../dataPalette'
// Domain types aligned with Spring Boot backend

export type AgentRole =
  | 'REQUIREMENT_ENGINEER'
  | 'ANALYST'
  | 'ARCHITECT'
  | 'CODER'
  | 'TESTER'
  | 'AI_KNOWLEDGE_BASE'
  | 'DEVOPS'
  | 'FINISH'
  | 'SPRINT_PLANNER'
  | 'CODE_REVIEWER'

export type TaskColumn = AgentRole

export type TaskPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'

export type SprintStatus = 'PLANNED' | 'ACTIVE' | 'COMPLETED'

export type CommentAuthorType = 'USER' | 'AGENT'

export type VcsProvider = 'GITHUB' | 'GITLAB' | 'BITBUCKET'

export type McpProvider = 'GITHUB' | 'GITLAB' | 'JIRA' | 'OBSIDIAN' | 'CUSTOM' | 'COMPANY_MCP' | 'COMPANY_BRAIN'

export type UserRole = 'USER' | 'TEAM_ADMIN' | 'ADMIN'

export type TeamRole = 'MEMBER' | 'TEAM_ADMIN' | 'PRODUCT_OWNER' | 'SCRUM_MASTER' | 'DEVELOPER' | 'BUSINESS_ANALYST'

export type ViewMode = 'week' | 'month' | 'year'

export type DocumentSourceType = 'TEXT' | 'FILE'

export type DocumentScope = 'COMPANY' | 'TEAM' | 'GROUP' | 'PERSONAL'

export interface User {
  id: string
  email: string
  username: string
  role: UserRole
  logoUrl?: string
  hasLlmKey?: boolean
  llmModel?: string
  llmBaseUrl?: string
}

export interface TeamMember {
  id: string
  email: string
  username: string
  role: UserRole
  teamRole: TeamRole
  canUploadCompany: boolean
  canUploadTeam: boolean
  canUploadGroup: boolean
}

export interface SprintCompletionResult {
  sprint: Sprint
  retroDocument: TeamDocument
}

export interface SprintPlanningData {
  completedSprintId: string
  completedSprintName: string
  backlogTasks: Task[]
  suggestedTasks: Task[]
}

export interface PlanNextSprintRequest {
  name: string
  goal?: string
  startDate: string
  endDate: string
  taskIds: string[]
}

export interface Team {
  id: string
  name: string
  logoUrl?: string
  members?: TeamMember[]
}

export interface InvitationDto {
  id: string
  teamName: string
  inviterName: string
  email: string
  teamRole: TeamRole
  expired: boolean
  expiresAt: string
  accountExists: boolean
}

export interface Agent {
  id: string
  name: string
  role: AgentRole
  description: string
  model: string
  active: boolean
  systemPrompt?: string
}

export interface TaskComment {
  id: string
  taskId: string
  content: string
  authorType: CommentAuthorType
  authorUsername?: string
  agentName?: string
  agentRole?: AgentRole
  createdAt: string
}

export interface TaskWatcher {
  userId: string
  username: string
}

export interface Task {
  id: string
  title: string
  description: string
  priority: TaskPriority
  column: TaskColumn
  sprintId?: string
  backlogId?: string
  assigneeId?: string
  assigneeUsername?: string
  selectedAgent?: Agent
  comments: TaskComment[]
  createdAt: string
  updatedAt: string
  documentId?: string
  documentTitle?: string
  watchers: TaskWatcher[]
  velocity?: number
  position?: number
}

export interface Sprint {
  id: string
  teamId: string
  name: string
  goal?: string
  startDate: string
  endDate: string
  status: SprintStatus
  tasks: Task[]
}

export interface Message {
  id: string
  teamId: string
  senderId?: string
  senderUsername?: string
  content: string
  createdAt: string
}

export interface DocumentLink {
  id: string
  title: string
}

export interface TeamDocument {
  id: string
  teamId: string
  createdById?: string
  createdByUsername?: string
  title: string
  content?: string
  fileUrl?: string
  sourceType: DocumentSourceType
  scope: DocumentScope
  groupName?: string
  folderPath?: string
  createdAt: string
  updatedAt: string
  outgoingLinkCount: number
  linksTo: DocumentLink[]
  linkedFrom: DocumentLink[]
  retro?: boolean
  retroClosed?: boolean
}

export interface McpConnection {
  id: string
  teamId: string
  provider: McpProvider
  name: string
  serverUrl?: string
  active: boolean
  lastTestedAt?: string
  lastTestOk?: boolean
}

export interface VcsConnection {
  id: string
  teamId: string
  provider: VcsProvider
  name: string
  repoUrl: string
  defaultBranch: string
  active: boolean
}

export interface AgentChatEntry {
  id: string
  content: string
  fromAgent: boolean
  source: 'NOTIFICATION' | 'CHAT'
  agentRole?: string
  taskId?: string
  taskTitle?: string
  read: boolean
  createdAt: string
}

export interface ServiceStatus {
  id: string
  name: string
  url?: string
  status: 'up' | 'degraded' | 'down'
  responseTime?: number
  lastChecked: string
}

export interface StartupCheckResult {
  ok: boolean
  missing: string[]
  details: Record<string, { installed: boolean; version?: string }>
}

export interface AdminUser {
  id: string
  email: string
  username: string
  role: UserRole
  logoUrl?: string
  hasLlmKey: boolean
  llmModel?: string
  llmBaseUrl?: string
  teamNames: string[]
}

export interface LlmPreview {
  llmBaseUrl: string | null
  apiKeyMasked: string | null
  llmModel: string | null
}

export interface UserAbsence {
  id: string
  startDate: string
  endDate: string
  reason?: string
}

export interface TeamAbsenceEntry {
  id: string
  userId: string
  username: string
  startDate: string
  endDate: string
  reason?: string
}

export const AGENT_ROLE_LABEL: Record<AgentRole, string> = {
  REQUIREMENT_ENGINEER: 'Requirement Engineer',
  ANALYST:              'Analyst & Research',
  ARCHITECT:            'Architekt',
  CODER:                'Coder & Security',
  TESTER:               'Tester',
  AI_KNOWLEDGE_BASE:    'AI Knowledge Base',
  DEVOPS:               'DevOps',
  FINISH:               'Finish',
  SPRINT_PLANNER:       'Sprint Planner',
  CODE_REVIEWER:        'Code Reviewer',
}

export interface CoderActionResult {
  branchName: string
  prUrl?: string
  message: string
}

export interface KnowledgeBaseResult {
  filePath: string
  content: string
}

// Agent Result Blocks

export type AgentResultType = 'TEXT' | 'CODE_DIFF' | 'DOC_CHANGES' | 'PR_STATUS' | 'REVIEW'

export interface CodeFileEntry {
  path: string
  content: string
  changeType: 'ADDED' | 'MODIFIED' | 'DELETED'
}

export interface DocFileEntry {
  path: string
  newContent: string
  changeType: 'ADDED' | 'MODIFIED' | 'DELETED'
}

export interface CodeDiffMetadata {
  status: 'PENDING' | 'PUSHED'
  vcsProvider: string
  repoUrl: string
  vcsConnectionId?: string
  branchName: string | null
  branchUrl: string | null
  prUrl: string | null
  pushedAt: string | null
  files: CodeFileEntry[]
}

export interface DocChangesMetadata {
  status: 'PENDING' | 'APPLIED_LOCAL' | 'PUSHED'
  coderBranchName: string | null
  branchUrl?: string | null
  pushedAt: string | null
  docFiles: DocFileEntry[]
}

export interface PrStatusMetadata {
  prUrl: string | null
  prNumber: number
  branchName: string
  vcsProvider: string
  prStatus: 'OPEN' | 'MERGED' | 'CLOSED' | 'ERROR'
  pipelineStatus: 'PENDING' | 'RUNNING' | 'SUCCESS' | 'FAILED' | null
  pipelineUrl: string | null
  mergedAt: string | null
  lastCheckedAt: string
}

export interface TaskAgentResult {
  id: string
  taskId: string
  agentRole: AgentRole
  resultType: AgentResultType
  textContent?: string
  metadata?: CodeDiffMetadata | DocChangesMetadata | PrStatusMetadata
  createdAt: string
  updatedAt: string
}

export interface PushCodeResult {
  branchName: string
  branchUrl: string
  provider: string
  agentResult: TaskAgentResult
}

export interface AgentNotification {
  id: string
  taskId: string
  taskTitle: string
  agentRole: AgentRole
  message: string
  read: boolean
  createdAt: string
}

// UI constants

export interface KanbanColumnDef {
  id: TaskColumn
  label: string
  color: string
}

export const KANBAN_COLUMNS: KanbanColumnDef[] = [
  { id: 'REQUIREMENT_ENGINEER', label: 'Requirement Engineer', color: DATA.violet },
  { id: 'ANALYST',              label: 'Analyst & Research',   color: DATA.blue },
  { id: 'ARCHITECT',            label: 'Architekt',            color: DATA.amber },
  { id: 'CODER',                label: 'Coder & Security',     color: DATA.green },
  { id: 'TESTER',               label: 'Tester',               color: DATA.orange },
  { id: 'AI_KNOWLEDGE_BASE',    label: 'AI Knowledge Base',    color: DATA.purpleStrong },
  { id: 'DEVOPS',               label: 'DevOps',               color: DATA.pink },
  { id: 'FINISH',               label: 'Finish',               color: DATA.greenBright },
]

export const SPRINT_COLUMNS: KanbanColumnDef[] = KANBAN_COLUMNS.filter(
  (c) => c.id !== 'REQUIREMENT_ENGINEER'
)

export const PRIORITY_BADGE: Record<TaskPriority, string> = {
  LOW:      'bg-bg-hover/60 text-fg-muted',
  MEDIUM:   'bg-blue-100/40 text-blue-700',
  HIGH:     'bg-orange-100/40 text-orange-700',
  CRITICAL: 'bg-red-100/40 text-red-700',
}

export const PRIORITY_DOT: Record<TaskPriority, string> = {
  LOW:      'bg-fg-dim',
  MEDIUM:   'bg-blue-400',
  HIGH:     'bg-orange-400',
  CRITICAL: 'bg-red-500',
}

export const PRIORITY_TEXT: Record<TaskPriority, string> = {
  LOW:      'text-fg-muted',
  MEDIUM:   'text-blue-700',
  HIGH:     'text-orange-400',
  CRITICAL: 'text-red-700',
}

export const TEAM_ROLE_BADGE: Record<TeamRole, string> = {
  MEMBER:           'bg-bg-hover/40 text-fg-muted',
  TEAM_ADMIN:       'bg-emerald-100/40 text-emerald-700',
  DEVELOPER:      'bg-blue-100/40 text-blue-700',
  BUSINESS_ANALYST: 'bg-cyan-900/40 text-cyan-400',
  PRODUCT_OWNER:    'bg-amber-100/40 text-amber-700',
  SCRUM_MASTER:     'bg-purple-100/40 text-purple-700',
}

export const TEAM_ROLE_LABEL: Record<TeamRole, string> = {
  MEMBER:           'Mitglied',
  TEAM_ADMIN:       'Team-Admin',
  DEVELOPER:      'Developer',
  BUSINESS_ANALYST: 'Business Analyst',
  PRODUCT_OWNER:    'Product Owner',
  SCRUM_MASTER:     'Scrum Master',
}

// ── Direct Messages (DirectMessageDto / DirectConversationDto) ───────────────

export interface DirectMessage {
  id: string
  teamId: string
  senderId: string
  senderUsername: string
  receiverId: string
  receiverUsername: string
  content: string
  createdAt: string
}

export interface DirectConversation {
  partnerId: string
  partnerUsername: string
  lastMessage: DirectMessage | null
}

// ── Phase 4 Types ────────────────────────────────────────────────────────────

export interface AgentMemory {
  id: string
  teamId: string
  agentRole: AgentRole
  summary: string
  sourceTaskId?: string
  sourceTaskTitle?: string
  pinned: boolean
  createdAt: string
}

export interface AuditEvent {
  id: string
  teamId?: string
  userId?: string
  username?: string
  action: string
  entityType?: string
  entityId?: string
  details?: Record<string, unknown>
  createdAt: string
}

export interface AuditPage {
  content: AuditEvent[]
  totalElements: number
  totalPages: number
  number: number
  size: number
}

export interface TaskTimeEntry {
  id: string
  taskId: string
  userId: string
  username: string
  startAt: string
  endAt?: string
  durationSeconds: number
  active: boolean
}

export interface SprintPlanSuggestion {
  recommendation: string
  selectedTaskIds: string[]
  totalEstimatedPoints: number
  warnings: string[]
}

// ── Phase 5 Types ────────────────────────────────────────────────────────────

export interface HealthStatus {
  backendOk: boolean
  dbOk: boolean
  llmConfigured: boolean
}

export interface FileSummaryItem {
  path: string
  changeType: 'NEW' | 'EDIT' | 'DELETE'
  description: string
}

export interface FeatureSummaryResult {
  prose: string
  files: FileSummaryItem[]
}
