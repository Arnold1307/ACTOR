import { render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import Sidebar from './Sidebar'

const state = vi.hoisted(() => ({
  user: { username: 'Alex', role: 'USER', logoUrl: null },
  currentTeam: null,
  teams: [],
  selectTeam: vi.fn(),
  logout: vi.fn(),
  unreadMessageCount: 2,
}))

vi.mock('../store/useAppStore', () => ({
  useAppStore: (selector: (value: typeof state) => unknown) => selector(state),
}))
vi.mock('../api/client', () => ({ getApiClient: () => ({ defaults: { baseURL: '' } }) }))
vi.mock('../../work/NotificationBell', () => ({ default: () => null }))

describe('Sidebar', () => {
  it('groups work links for users and keeps collapsed navigation accessible', () => {
    state.user.role = 'USER'
    render(<MemoryRouter><Sidebar isOpen={false} /></MemoryRouter>)
    const navigation = screen.getByRole('navigation', { name: 'Hauptnavigation' })
    expect(within(navigation).getByRole('link', { name: 'Dashboard' })).toHaveAttribute('href', '/dashboard')
    expect(within(navigation).getByRole('link', { name: 'Nachrichten, 2 ungelesen' })).toHaveAttribute('href', '/messages')
    expect(within(navigation).queryByRole('link', { name: 'Benutzer' })).not.toBeInTheDocument()
  })

  it('shows administration groups only for admins', () => {
    state.user.role = 'ADMIN'
    render(<MemoryRouter><Sidebar isOpen /></MemoryRouter>)
    expect(screen.getByText('Verwaltung')).toBeInTheDocument()
    expect(screen.getByText('System')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Benutzer' })).toHaveAttribute('href', '/admin-users')
    expect(screen.queryByRole('link', { name: 'Dashboard' })).not.toBeInTheDocument()
  })
})
