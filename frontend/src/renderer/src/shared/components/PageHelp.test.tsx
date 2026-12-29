import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it } from 'vitest'
import PageHelp, { PageHelpControl } from './PageHelp'

describe('PageHelp', () => {
  it('opens page-specific help, traps focus, and restores it after closing', async () => {
    const user = userEvent.setup()
    render(<MemoryRouter initialEntries={['/backlog']}><PageHelp /></MemoryRouter>)
    const trigger = screen.getByRole('button', { name: 'Hilfe zu Backlog' })
    await user.click(trigger)
    expect(screen.getByRole('dialog', { name: 'Backlog' })).toBeVisible()
    expect(screen.getByText(/ordnest Tasks Sprints zu/)).toBeVisible()
    expect(screen.getByRole('button', { name: 'Hilfe schließen' })).toHaveFocus()
    await user.keyboard('{Escape}')
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    expect(trigger).toHaveFocus()
  })

  it('explains dynamic detail routes instead of showing generic help', async () => {
    const user = userEvent.setup()
    render(<MemoryRouter initialEntries={['/tasks/123']}><PageHelp /></MemoryRouter>)
    await user.click(screen.getByRole('button', { name: 'Hilfe zu Taskdetails' }))
    expect(screen.getByRole('dialog', { name: 'Taskdetails' })).toBeVisible()
  })

  it('explains standalone setup screens without requiring a router', async () => {
    const user = userEvent.setup()
    render(<PageHelpControl pathname="/first-run" standalone />)
    await user.click(screen.getByRole('button', { name: 'Hilfe zu Ersteinrichtung' }))
    expect(screen.getByRole('dialog', { name: 'Ersteinrichtung' })).toBeVisible()
    expect(screen.getByText(/Administratorkonto/)).toBeVisible()
  })
})
