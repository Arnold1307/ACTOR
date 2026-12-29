import { describe, expect, it, vi } from 'vitest'
import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import DevOpsResult from './DevOpsResult'
import type { TaskAgentResult } from '../shared/types'

const createPr = vi.hoisted(() => vi.fn())
vi.mock('./tasks', () => ({ tasksApi: { createPr } }))

function result(prStatus: string): TaskAgentResult {
  return { metadata: { prStatus, prUrl: null, prNumber: 0, branchName: 'actor/task-1', vcsProvider: 'GITLAB', lastCheckedAt: '2026-12-23T08:00:00Z' } } as unknown as TaskAgentResult
}

describe('DevOpsResult', () => {
  it('offers another attempt after the pull request failed', async () => {
    const onUpdated = vi.fn()
    createPr.mockResolvedValue(result('OPEN'))
    render(<DevOpsResult taskId="t1" result={result('ERROR')} onResultUpdated={onUpdated} />)
    expect(screen.getByRole('alert').textContent).toContain('actor/task-1')
    fireEvent.click(screen.getByRole('button', { name: 'Erneut versuchen' }))
    await waitFor(() => expect(onUpdated).toHaveBeenCalledWith(result('OPEN')))
  })

  it('does not offer a second pull request while one is open', () => {
    render(<DevOpsResult taskId="t1" result={result('OPEN')} onResultUpdated={vi.fn()} />)
    expect(screen.queryByRole('button', { name: /erstellen|versuchen/ })).toBeNull()
  })
})
