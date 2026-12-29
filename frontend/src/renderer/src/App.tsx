import { lazy, Suspense, useEffect, useState } from 'react'
import { HashRouter, Routes, Route, Navigate } from 'react-router-dom'
import { initApiClient } from './shared/api/client'
import { useAppStore } from './shared/store/useAppStore'
import { StartupCheckResult } from './shared/types'
import { authApi } from './identity/auth'
import SetupScreen from './shared/SetupScreen'
import Layout from './shared/components/Layout'
import { PageHelpControl } from './shared/components/PageHelp'

const WelcomeScreen = lazy(() => import('./identity/WelcomeScreen'))
const Login = lazy(() => import('./identity/Login'))
const Onboarding = lazy(() => import('./team/Onboarding'))
const AcceptInvitation = lazy(() => import('./identity/AcceptInvitation'))
const AdminTeams = lazy(() => import('./team/AdminTeams'))
const AdminAgents = lazy(() => import('./team/AdminAgents'))
const AdminUsers = lazy(() => import('./identity/AdminUsers'))
const AdminAuditLog = lazy(() => import('./shared/components/AdminAuditLog'))
const Dashboard = lazy(() => import('./work/Dashboard'))
const Sprint = lazy(() => import('./work/Sprint'))
const Backlog = lazy(() => import('./work/Backlog'))
const PersonalDetails = lazy(() => import('./identity/PersonalDetails'))
const Settings = lazy(() => import('./team/Settings'))
const TeamPage = lazy(() => import('./team/TeamPage'))
const TaskDetail = lazy(() => import('./work/TaskDetail'))
const DocLib = lazy(() => import('./collaboration/DocLib'))
const DocDetail = lazy(() => import('./collaboration/DocDetail'))
const Messages = lazy(() => import('./collaboration/Messages'))
const SprintDetail = lazy(() => import('./work/SprintDetail'))
const InfoPage = lazy(() => import('./shared/components/InfoPage'))
const AgentDetail = lazy(() => import('./work/AgentDetail'))
const HarnessHub = lazy(() => import('./integration/HarnessHub'))
const FeatureSummaryBlock = lazy(() => import('./work/FeatureSummaryBlock'))
const CreatePRDialog = lazy(() => import('./work/CreatePRDialog'))
const Connectivity = lazy(() => import('./integration/Connectivity'))

type AppState = 'loading' | 'setup-required' | 'first-run' | 'login' | 'onboarding' | 'accept-invitation' | 'app'

export default function App() {
  const [appState, setAppState] = useState<AppState>('loading')
  const [startupResult, setStartupResult] = useState<StartupCheckResult | null>(null)
  const [inviteToken, setInviteToken] = useState<string | null>(null)
  const { initialize, user } = useAppStore()

  useEffect(() => {
    async function init() {
      const result: StartupCheckResult = await window.electron.checkDependencies()
      setStartupResult(result)
      if (!result.ok) {
        setAppState('setup-required')
        return
      }

      const backendUrl = await window.electron.getBackendUrl()
      initApiClient(backendUrl)

      // Check if first-run setup is needed
      try {
        const { adminExists } = await authApi.setupStatus()
        if (!adminExists) {
          setAppState('first-run')
          return
        }
      } catch {
        // backend not reachable — fall through to login, will show error there
      }

      // Check for pending deep-link invitation
      const pendingToken = await window.electron.getPendingInviteToken()
      if (pendingToken) {
        setInviteToken(pendingToken)
        setAppState('accept-invitation')
        return
      }

      const status = await initialize()
      if (status !== 'ok') { setAppState('login'); return }
      const currentUser = useAppStore.getState().user
      const teams = useAppStore.getState().teams
      // Admin never needs onboarding — they manage teams from their own view
      if (currentUser?.role === 'ADMIN') { setAppState('app'); return }
      setAppState(teams.length === 0 ? 'onboarding' : 'app')
    }
    init()

    // Also listen for deep links while app is running
    window.electron.onInvitation((token: string) => {
      setInviteToken(token)
      setAppState('accept-invitation')
    })
  }, [initialize])

  if (appState === 'loading') {
    return (
      <div className="flex items-center justify-center h-full bg-bg-base">
        <div className="flex flex-col items-center gap-4">
          <div className="w-12 h-12 rounded-xl bg-accent flex items-center justify-center text-white font-bold text-xl">A</div>
          <div className="text-fg-muted text-sm">Initialisierung...</div>
        </div>
      </div>
    )
  }

  if (appState === 'setup-required') {
    return (
      <>
        <PageHelpControl pathname="/setup-required" standalone />
        <SetupScreen
          result={startupResult!}
          onRetry={() => { setAppState('loading'); window.location.reload() }}
        />
      </>
    )
  }

  if (appState === 'first-run') {
    return (
      <>
        <PageHelpControl pathname="/first-run" standalone />
        <Suspense fallback={<RouteLoading />}>
          <WelcomeScreen
            onSetupDone={async (token, adminUser) => {
              await window.electron.setAuthToken(token)
              useAppStore.setState({ user: adminUser, teams: [] })
              setAppState('app')
            }}
          />
        </Suspense>
      </>
    )
  }

  if (appState === 'login' && !user) {
    return (
      <>
        <PageHelpControl pathname="/login" standalone />
        <Suspense fallback={<RouteLoading />}>
          <Login
            onSuccess={(hasTeams) => {
              const u = useAppStore.getState().user
              if (u?.role === 'ADMIN') { setAppState('app'); return }
              setAppState(hasTeams ? 'app' : 'onboarding')
            }}
          />
        </Suspense>
      </>
    )
  }

  if (appState === 'onboarding' && user) {
    return (
      <>
        <PageHelpControl pathname="/onboarding" standalone />
        <Suspense fallback={<RouteLoading />}>
          <Onboarding onTeamCreated={() => setAppState('app')} />
        </Suspense>
      </>
    )
  }

  if (appState === 'accept-invitation' && inviteToken) {
    return (
      <>
        <PageHelpControl pathname="/accept-invitation" standalone />
        <Suspense fallback={<RouteLoading />}>
          <AcceptInvitation
            token={inviteToken}
            onAccepted={() => setAppState('app')}
          />
        </Suspense>
      </>
    )
  }

  return (
    <HashRouter>
      <Suspense fallback={<RouteLoading />}>
      <Routes>
        <Route path="/" element={<Layout />}>
          <Route index element={<Navigate to="/dashboard" replace />} />
          <Route path="dashboard" element={<Dashboard />} />
          <Route path="sprint" element={<Sprint />} />

          <Route path="backlog" element={<Backlog />} />
          <Route path="sprints/:sprintId" element={<SprintDetail />} />
          <Route path="tasks/:taskId" element={<TaskDetail />} />
          <Route path="documentation" element={<DocLib />} />
          <Route path="documentation/:documentId" element={<DocDetail />} />
          <Route path="messages" element={<Messages />} />
          <Route path="harnesses" element={<HarnessHub />} />
          <Route path="connectivity" element={<Connectivity />} />
          <Route path="personal" element={<Navigate to="/personal-details" replace />} />
          <Route path="personal-details" element={<PersonalDetails />} />
          <Route path="settings" element={<Settings />} />
          <Route path="team" element={<TeamPage />} />
          <Route path="admin-teams" element={<AdminTeams />} />
          <Route path="admin-agents" element={<AdminAgents />} />
          <Route path="admin-users" element={<AdminUsers />} />
          <Route path="admin-audit" element={<AdminAuditLog />} />
          <Route path="info" element={<InfoPage />} />
          <Route path="agents/:agentId" element={<AgentDetail />} />
          {import.meta.env.DEV && (
            <>
              <Route path="dev/create-pr" element={
                <div className="p-8">
                  <CreatePRDialog
                    ticketTitle="Add user login page"
                    prDescription="Created a login page with email/password fields and forgot-password flow."
                    sourceBranch="feature/add-user-login-page"
                    vcsConnection={{ id: 'test-id', name: 'My Repo', provider: 'GITHUB', repoUrl: 'https://github.com/org/repo', teamId: 'test-team', defaultBranch: 'main', active: true }}
                    onClose={() => {}}
                    onCreated={(url) => alert('PR created: ' + url)}
                  />
                </div>
              } />
              <Route path="dev/feature-summary" element={
                <div className="p-8 max-w-lg">
                  <FeatureSummaryBlock
                    summary={{
                      prose: "I created a login page with email and password fields, a 'Remember me' checkbox, and a forgot-password link.",
                      files: [
                        { path: 'src/pages/Login.tsx', changeType: 'NEW', description: 'Login form component' },
                        { path: 'src/router.tsx', changeType: 'EDIT', description: 'Added /login route' },
                        { path: 'src/styles/auth.css', changeType: 'DELETE', description: 'Removed old styles' },
                      ]
                    }}
                    onApprove={() => alert('Approve clicked')}
                    onRequestChanges={(msg) => alert('Revise: ' + msg)}
                  />
                </div>
              } />
            </>
          )}
        </Route>
      </Routes>
      </Suspense>
    </HashRouter>
  )
}

function RouteLoading() {
  return <div className="flex h-full items-center justify-center bg-bg-base text-sm text-fg-muted">Ansicht wird geladen…</div>
}
