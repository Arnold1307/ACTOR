import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import Dashboard from './Dashboard'

const store = vi.hoisted(() => ({
  activeSprint: null,
  backlogTasks: [{ id: 'task-1', title: 'Testaufgabe', assigneeId: 'user-1', column: 'TODO', priority: 'HIGH', watchers: [] }],
  user: { id: 'user-1', username: 'Alex' },
  notes: '',
  setNotes: vi.fn(),
  unreadMessageCount: 0,
  documentCount: 0,
}))

vi.mock('../shared/store/useAppStore', () => ({
  useAppStore: () => store,
}))
vi.mock('../shared/components/MonitoringWidget', () => ({ default: () => null }))

describe('Dashboard', () => {
  it('exposes dashboard cards and individual tasks as keyboard-accessible links', async () => {
    const user = userEvent.setup()
    render(<MemoryRouter><Dashboard /></MemoryRouter>)
    const card = screen.getByRole('link', { name: 'Meine Tasks' })
    const task = screen.getByRole('link', { name: /Testaufgabe/ })
    expect(card).toHaveAttribute('href', '/sprint')
    expect(task).toHaveAttribute('href', '/tasks/task-1')
    await user.tab()
    expect(card).toHaveFocus()
    await user.tab()
    expect(task).toHaveFocus()
    expect(screen.getByLabelText('Notizen')).toBeInTheDocument()
  })

  it('suggests a next step when there are no assigned tasks', () => {
    const tasks = store.backlogTasks
    store.backlogTasks = []
    try {
      render(<MemoryRouter><Dashboard /></MemoryRouter>)
      expect(screen.getByText(/Keine zugewiesenen Tasks\. Sprint öffnen/)).toBeInTheDocument()
      expect(screen.getByRole('link', { name: 'Meine Tasks' })).toHaveAttribute('href', '/sprint')
    } finally {
      store.backlogTasks = tasks
    }
  })
})
