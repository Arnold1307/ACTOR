import { beforeEach, describe, expect, it, vi } from 'vitest'
import '@testing-library/jest-dom/vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import Onboarding from './Onboarding'

const store = vi.hoisted(() => ({
  user: { username: 'Mira' },
  createTeam: vi.fn(),
  selectTeam: vi.fn(),
}))

vi.mock('../shared/store/useAppStore', () => ({
  useAppStore: Object.assign(
    (selector?: (state: typeof store) => unknown) => selector ? selector(store) : store,
    {},
  ),
}))

describe('Onboarding', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    store.createTeam.mockResolvedValue({ id: 'team-1', name: 'Product Team' })
    store.selectTeam.mockResolvedValue(undefined)
  })

  it('creates and selects the named team before finishing onboarding', async () => {
    const user = userEvent.setup()
    const onTeamCreated = vi.fn()
    render(<Onboarding onTeamCreated={onTeamCreated} />)

    const nameInput = screen.getByRole('textbox', { name: /name des teams/i })
    expect(nameInput).toHaveValue('Team Mira')
    expect(screen.getByText(/gemeinsamen arbeitsbereich/i)).toBeInTheDocument()

    await user.clear(nameInput)
    await user.type(nameInput, '  Product Team  ')
    await user.click(screen.getByRole('button', { name: /team erstellen/i }))

    expect(store.createTeam).toHaveBeenCalledWith('Product Team')
    expect(store.selectTeam).toHaveBeenCalledWith('team-1')
    expect(onTeamCreated).toHaveBeenCalledOnce()
  })

  it('keeps the name available and explains how to recover when creation fails', async () => {
    const user = userEvent.setup()
    store.createTeam.mockRejectedValue(new Error('network unavailable'))
    render(<Onboarding onTeamCreated={vi.fn()} />)

    const nameInput = screen.getByRole('textbox', { name: /name des teams/i })
    await user.clear(nameInput)
    await user.type(nameInput, 'Product Team')
    await user.click(screen.getByRole('button', { name: /team erstellen/i }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Team konnte nicht erstellt werden. Bitte versuche es erneut.',
    )
    expect(nameInput).toHaveValue('Product Team')
    expect(store.selectTeam).not.toHaveBeenCalled()
  })
})
