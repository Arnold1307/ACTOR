import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it } from 'vitest'
import { useAppStore } from '../../shared/store/useAppStore'
import type { TaskAgentResult } from '../../shared/types'
import { electronMock } from '../../test/setup'
import DocChangesResult from '../DocChangesResult'

const result = {
  taskId: 't1',
  metadata: {
    status: 'PENDING', coderBranchName: null, pushedAt: null,
    docFiles: [
      { path: '.claude/docs/a.md', newContent: 'neu', changeType: 'MODIFIED' },
      { path: 'alt.md', newContent: '', changeType: 'DELETED' },
    ],
  },
} as unknown as TaskAgentResult

describe('Lokal anwenden', () => {
  beforeEach(() => {
    electronMock.writeFile.mockClear()
    useAppStore.setState({ user: { id: 'u1' }, currentTeam: { id: 'team1' } } as never)
    render(<DocChangesResult result={result} onResultUpdated={() => {}} />)
  })

  it('schreibt in den gewählten Projektordner', async () => {
    electronMock.getLocalProjectPath.mockResolvedValueOnce('C:\\projekt')
    fireEvent.click(screen.getByRole('button', { name: 'Lokal anwenden' }))
    expect(await screen.findByText('Lokal angewendet')).toBeInTheDocument()
    expect(electronMock.getLocalProjectPath).toHaveBeenCalledWith('u1', 'team1')
    expect(electronMock.writeFile.mock.calls).toEqual([['C:\\projekt/.claude/docs/a.md', 'neu']])
  })

  it('nennt den Grund, wenn kein Projektordner gewählt ist', async () => {
    fireEvent.click(screen.getByRole('button', { name: 'Lokal anwenden' }))
    expect(await screen.findByText(/Kein Projektordner gewählt/)).toBeInTheDocument()
    expect(electronMock.writeFile).not.toHaveBeenCalled()
  })
})
