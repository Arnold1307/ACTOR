import { useState, useRef, useEffect } from 'react'
import { NavLink, useNavigate } from 'react-router-dom'
import {
  LayoutDashboard, Kanban, List, Users, Settings, ChevronRight, FileText, GitBranch,
  MessageSquare, Info, ChevronDown, Check, Building2, Bot, CalendarDays, Shield, LogOut,
  FlaskConical,
  type LucideIcon,
} from 'lucide-react'
import { useAppStore } from '../store/useAppStore'
import { getApiClient } from '../api/client'
import NotificationBell from '../../work/NotificationBell'

function resolveUrl(path?: string | null): string | null {
  if (!path) return null
  if (path.startsWith('http')) return path
  const base = (getApiClient().defaults.baseURL ?? '').replace('/api/v1', '')
  return base + path
}

export default function Sidebar({ isOpen }: { isOpen: boolean }) {
  const navigate = useNavigate()
  const user = useAppStore((s) => s.user)
  const currentTeam = useAppStore((s) => s.currentTeam)
  const teams = useAppStore((s) => s.teams)
  const selectTeam = useAppStore((s) => s.selectTeam)
  const logout = useAppStore((s) => s.logout)
  const unreadMessageCount = useAppStore((s) => s.unreadMessageCount)
  const userLogoUrl = resolveUrl(user?.logoUrl)
  const teamLogoUrl = resolveUrl(currentTeam?.logoUrl)

  const [switcherOpen, setSwitcherOpen] = useState(false)
  const switcherRef = useRef<HTMLDivElement>(null)

  const isAdmin = user?.role === 'ADMIN'

  useEffect(() => {
    function handleClick(e: MouseEvent) {
      if (switcherRef.current && !switcherRef.current.contains(e.target as Node)) {
        setSwitcherOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClick)
    return () => document.removeEventListener('mousedown', handleClick)
  }, [])

  interface NavItem { to: string; icon: LucideIcon; label: string; badge?: number }

  const adminNavGroups: { label: string; items: NavItem[] }[] = [
    { label: 'Verwaltung', items: [
      { to: '/admin-teams', icon: Building2, label: 'Teams' },
      { to: '/admin-agents', icon: Bot, label: 'Agenten' },
      { to: '/admin-users', icon: Users, label: 'Benutzer' },
      { to: '/admin-audit', icon: Shield, label: 'Audit Log' },
    ] },
    { label: 'System', items: [
      { to: '/settings', icon: Settings, label: 'Settings' },
      { to: '/info', icon: Info, label: 'Info' },
    ] },
  ]

  const userNavGroups: { label: string; items: NavItem[] }[] = [
    { label: 'Arbeit', items: [
      { to: '/dashboard', icon: LayoutDashboard, label: 'Dashboard' },
      { to: '/sprint', icon: Kanban, label: 'Tasks / Sprint' },
      { to: '/backlog', icon: List, label: 'Backlog' },
      { to: '/harnesses', icon: FlaskConical, label: 'Harness Hub' },
      { to: '/connectivity', icon: GitBranch, label: 'Verbindungen' },
    ] },
    { label: 'Zusammenarbeit', items: [
      { to: '/team', icon: Building2, label: 'Team' },
      { to: '/personal-details', icon: CalendarDays, label: 'Mein Profil' },
      { to: '/documentation', icon: FileText, label: 'Dokumentation' },
      { to: '/messages', icon: MessageSquare, label: 'Nachrichten', badge: unreadMessageCount },
      { to: '/info', icon: Info, label: 'Info' },
    ] },
  ]

  const navGroups = isAdmin ? adminNavGroups : userNavGroups

  return (
    <aside
      className={`bg-bg-surface border-r border-border flex flex-col shrink-0 overflow-hidden transition-all duration-200 ${
        isOpen ? 'w-56' : 'w-14'
      }`}
    >
      {/* User Info */}
      <div className={`border-b border-border shrink-0 ${isOpen ? 'p-4' : 'p-2'}`}>
        <div className="flex items-center gap-3">
          <div className="w-8 h-8 rounded-full bg-accent flex items-center justify-center text-white text-xs font-semibold shrink-0 overflow-hidden">
            {userLogoUrl
              ? <img src={userLogoUrl} alt="avatar" className="w-full h-full object-cover" />
              : (user ? user.username.slice(0, 2).toUpperCase() : '??')}
          </div>
          {isOpen && (
            <div className="min-w-0">
              <p className="text-sm font-medium text-fg truncate">{user?.username}</p>
              <p className="text-xs text-fg-muted truncate">{currentTeam?.name ?? ''}</p>
            </div>
          )}
        </div>
      </div>

      {/* Navigation */}
      <nav aria-label="Hauptnavigation" className="min-h-0 flex-1 overflow-y-auto p-2 space-y-0.5">
        {navGroups.map((group) => (
          <div key={group.label}>
            {isOpen && <p className="px-3 pt-3 pb-1 text-xs font-semibold text-fg-muted">{group.label}</p>}
            {group.items.map(({ to, icon: Icon, label, badge }) => (
              <NavLink
                key={to}
                to={to}
                aria-label={badge ? `${label}, ${badge} ungelesen` : label}
                title={isOpen ? undefined : label}
                className={({ isActive }) =>
                  `flex items-center gap-3 px-3 py-2 rounded-lg text-sm transition-colors group ${
                    isActive
                      ? 'bg-accent text-white font-medium'
                      : 'text-fg-muted hover:text-fg hover:bg-bg-hover'
                  } ${!isOpen ? 'justify-center px-0' : ''}`
                }
              >
                {({ isActive }) => (
                  <>
                    <div className="relative shrink-0">
                      <Icon size={16} />
                      {!isOpen && badge !== undefined && badge > 0 && (
                        <span className="absolute -top-1 -right-1 min-w-[14px] h-[14px] px-0.5 rounded-full bg-red-500 text-white text-[9px] font-bold flex items-center justify-center">
                          {badge > 9 ? '9+' : badge}
                        </span>
                      )}
                    </div>
                    {isOpen && (
                      <>
                        <span className="flex-1">{label}</span>
                        {badge !== undefined && badge > 0 && (
                          <span className="min-w-[18px] h-[18px] px-1 rounded-full bg-red-500 text-white text-[10px] font-bold flex items-center justify-center">
                            {badge > 99 ? '99+' : badge}
                          </span>
                        )}
                        {isActive && (badge === undefined || badge === 0) && (
                          <ChevronRight size={14} className="shrink-0 opacity-70" />
                        )}
                      </>
                    )}
                  </>
                )}
              </NavLink>
            ))}
          </div>
        ))}
      </nav>

      {/* Notification Bell (non-admin only) */}
      {!isAdmin && isOpen && (
        <div className="px-3 pb-2">
          <NotificationBell />
        </div>
      )}

      {/* Bottom — Team Switcher (hidden for admin) */}
      {!isAdmin && <div className="border-t border-border" ref={switcherRef}>
        <button
          onClick={() => isOpen && teams.length > 1 && setSwitcherOpen((v) => !v)}
          className={`w-full flex items-center gap-2 p-4 hover:bg-bg-hover transition-colors ${
            teams.length > 1 && isOpen ? 'cursor-pointer' : 'cursor-default'
          }`}
          title={isOpen ? undefined : currentTeam?.name}
        >
          <div className="shrink-0">
            {teamLogoUrl
              ? <img src={teamLogoUrl} alt="team" className="w-6 h-6 rounded object-cover" />
              : <div className="w-6 h-6 rounded bg-bg-elevated flex items-center justify-center text-fg-muted text-[10px] font-bold">
                  {currentTeam?.name?.slice(0, 1) ?? 'T'}
                </div>}
          </div>
          {isOpen && (
            <>
              <p className="text-xs text-fg-muted truncate flex-1 text-left">{currentTeam?.name ?? 'ACTOR'}</p>
              {teams.length > 1 && <ChevronDown size={12} className={`text-fg-muted shrink-0 transition-transform ${switcherOpen ? 'rotate-180' : ''}`} />}
            </>
          )}
        </button>

        {/* Dropdown — fixed to escape aside overflow-hidden */}
        {switcherOpen && isOpen && (
          <div className="fixed bottom-16 left-2 w-52 bg-bg-elevated border border-border rounded-xl shadow-xl overflow-hidden z-50">
            {teams.map((team) => {
              const logoUrl = resolveUrl(team.logoUrl)
              const isActive = team.id === currentTeam?.id
              return (
                <button
                  key={team.id}
                  onClick={async () => { setSwitcherOpen(false); await selectTeam(team.id); navigate('/dashboard') }}
                  className="w-full flex items-center gap-3 px-3 py-2.5 hover:bg-bg-hover transition-colors text-left"
                >
                  <div className="shrink-0">
                    {logoUrl
                      ? <img src={logoUrl} alt="team" className="w-6 h-6 rounded object-cover" />
                      : <div className="w-6 h-6 rounded bg-bg-surface flex items-center justify-center text-fg-muted text-[10px] font-bold">
                          {team.name.slice(0, 1).toUpperCase()}
                        </div>}
                  </div>
                  <span className="flex-1 text-sm text-fg truncate">{team.name}</span>
                  {isActive && <Check size={13} className="text-accent shrink-0" />}
                </button>
              )
            })}
          </div>
        )}
      </div>}

      <div className="border-t border-border p-2">
        <button
          type="button"
          onClick={async () => { await logout(); window.location.reload() }}
          aria-label="Abmelden"
          title={isOpen ? undefined : 'Abmelden'}
          className={`w-full flex items-center gap-3 px-3 py-2 rounded-lg text-sm text-fg-muted hover:text-fg hover:bg-bg-hover transition-colors ${!isOpen ? 'justify-center px-0' : ''}`}
        >
          <LogOut size={16} className="shrink-0" />
          {isOpen && <span>Abmelden</span>}
        </button>
      </div>
    </aside>
  )
}
