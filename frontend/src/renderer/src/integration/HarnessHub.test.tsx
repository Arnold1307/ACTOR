import { beforeEach, describe, expect, it, vi } from 'vitest'
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import HarnessHub from './HarnessHub'

const store = vi.hoisted(() => ({
  currentTeam: { id: 'team-1', name: 'Team One' },
  vcsConnections: [{
    id: 'connection-1',
    name: 'Platform repo',
    provider: 'GITHUB',
    repoUrl: 'https://github.com/Arnold1307/sdlc-plattform.git',
    active: true,
  }],
  loadHarnessCatalog: vi.fn(),
  loadHarnessRuns: vi.fn(),
  loadHarnessRunJobs: vi.fn(),
  proposeHarnessCatalog: vi.fn(),
}))

vi.mock('../shared/store/useAppStore', () => ({
  useAppStore: (selector: (value: typeof store) => unknown) => selector(store),
}))

const catalog = {
  schemaVersion: 1,
  harnesses: [
    {
      id: 'pruefstand',
      name: 'Prüfstand',
      description: 'Prüft Code.',
      category: 'Codequalität',
      runner: 'GitHub Action',
      sourceUrl: 'https://github.com/example/pipeline',
      capabilities: ['SECURITY_SCAN', 'CI_GATE'] as const,
      languages: ['Java'],
      artifacts: ['SARIF'],
      limitations: [],
    },
    {
      id: 'golden-path',
      name: 'Golden Path',
      description: 'Prüft den SDLC.',
      category: 'Ende zu Ende',
      runner: 'Python',
      sourceUrl: 'https://github.com/example/platform',
      capabilities: ['E2E', 'TRACE_VALIDATION'] as const,
      languages: ['Java', 'Python'],
      artifacts: ['Laufprotokoll'],
      limitations: [],
    },
  ],
}

function renderHub() {
  return render(<MemoryRouter><HarnessHub /></MemoryRouter>)
}

describe('HarnessHub', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    store.currentTeam = { id: 'team-1', name: 'Team One' }
    store.vcsConnections = [{ ...store.vcsConnections[0], active: true }]
    store.loadHarnessCatalog.mockResolvedValue(catalog)
    store.loadHarnessRuns.mockResolvedValue([{
      id: 21,
      title: 'golden-path',
      status: 'completed',
      conclusion: 'success',
      event: 'schedule',
      branch: 'main',
      headSha: 'abcdef123456',
      htmlUrl: 'https://github.com/example/platform/actions/runs/21',
      createdAt: '2026-12-17T10:00:00Z',
      durationMs: 125000,
    }])
    store.loadHarnessRunJobs.mockResolvedValue([{
      id: 31,
      name: 'unit-tests',
      status: 'completed',
      conclusion: 'success',
      durationMs: 120000,
      steps: [{
        number: 1,
        name: 'Run unit tests',
        status: 'completed',
        conclusion: 'success',
        durationMs: 115000,
      }],
    }])
    store.proposeHarnessCatalog.mockResolvedValue('https://github.com/example/pull/42')
  })

  it('loads the catalog and compares documented capabilities', async () => {
    renderHub()

    expect(await screen.findByRole('heading', { name: 'Prüfstand' })).toBeInTheDocument()
    expect(screen.getByText('Sicherheitsprüfung')).toBeInTheDocument()
    fireEvent.click(screen.getByLabelText('Vergleichen: Prüfstand'))
    fireEvent.click(screen.getByLabelText('Vergleichen: Golden Path'))

    expect(screen.getByRole('heading', { name: 'Fähigkeiten im Vergleich' })).toBeInTheDocument()
    expect(screen.getAllByLabelText('Nicht dokumentiert').length).toBeGreaterThan(0)
    expect(store.loadHarnessCatalog).toHaveBeenCalledWith('team-1', 'connection-1')
  })

  it('does not use an inactive catalog connection', async () => {
    store.vcsConnections[0] = { ...store.vcsConnections[0], active: false }
    renderHub()

    expect(await screen.findByRole('heading', { name: 'GitHub-Verbindung zum Katalog fehlt' })).toBeInTheDocument()
    expect(store.loadHarnessCatalog).not.toHaveBeenCalled()
  })

  it('submits metadata edits as a pull request proposal', async () => {
    renderHub()
    fireEvent.click(await screen.findByRole('button', { name: 'Prüfstand bearbeiten' }))
    fireEvent.change(screen.getByLabelText('Beschreibung'), { target: { value: 'Neue Beschreibung' } })
    fireEvent.change(screen.getByLabelText('Einschränkungen (eine pro Zeile)'), {
      target: { value: 'Braucht Docker\nBenötigt vorbereitete Spezifikationen' },
    })
    fireEvent.click(screen.getByRole('button', { name: /Änderung als PR vorschlagen/i }))

    await waitFor(() => expect(store.proposeHarnessCatalog).toHaveBeenCalledOnce())
    const proposal = store.proposeHarnessCatalog.mock.calls[0][1]
    expect(proposal.catalog.harnesses[0].description).toBe('Neue Beschreibung')
    expect(proposal.catalog.harnesses[0].limitations).toEqual([
      'Braucht Docker',
      'Benötigt vorbereitete Spezifikationen',
    ])
    expect(proposal.connectionId).toBe('connection-1')
    expect(await screen.findByRole('link', { name: /Pull Request öffnen/i })).toHaveAttribute(
      'href',
      'https://github.com/example/pull/42',
    )
  })

  it('loads read-only GitHub Actions history through the matching repository connection', async () => {
    renderHub()
    fireEvent.click(await screen.findByRole('button', { name: 'Laufhistorie laden' }))

    expect(await screen.findByRole('heading', { name: 'Laufhistorie: Golden Path' })).toBeInTheDocument()
    expect(await screen.findByText('Erfolgreich')).toBeInTheDocument()
    expect(screen.getByText('2 min 5 s')).toBeInTheDocument()
    expect(store.loadHarnessRuns).toHaveBeenCalledWith('team-1', 'golden-path', 'connection-1')
    expect(screen.getByRole('link', { name: /Lauf/i })).toHaveAttribute(
      'href',
      'https://github.com/example/platform/actions/runs/21',
    )
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Schritte anzeigen: golden-path' }))
    })
    expect(store.loadHarnessRunJobs).toHaveBeenCalledWith('team-1', 'golden-path', 21, 'connection-1')
    expect(screen.getByRole('button', { name: 'Schritte ausblenden: golden-path' })).toBeInTheDocument()
    expect(await screen.findByText(/Run unit tests/)).toBeInTheDocument()
  })

  it('compares latest run metadata after loading histories for both harnesses', async () => {
    store.vcsConnections = [
      ...store.vcsConnections,
      {
        id: 'pipeline-connection',
        name: 'Pipeline repo',
        provider: 'GITHUB',
        repoUrl: 'https://github.com/Arnold1307/Pipeline',
        active: true,
      },
    ]
    renderHub()

    const pruefstand = (await screen.findByRole('heading', { name: 'Prüfstand' })).closest('article')
    const goldenPath = (await screen.findByRole('heading', { name: 'Golden Path' })).closest('article')
    if (!pruefstand || !goldenPath) throw new Error('Harness-Karten wurden nicht gerendert.')
    await act(async () => {
      fireEvent.click(within(pruefstand).getByRole('button', { name: 'Laufhistorie laden' }))
    })
    await screen.findByRole('heading', { name: 'Laufhistorie: Prüfstand' })
    await act(async () => {
      fireEvent.click(within(goldenPath).getByRole('button', { name: 'Laufhistorie laden' }))
    })

    expect(await screen.findByRole('heading', { name: 'Letzte GitHub-Actions-Läufe' })).toBeInTheDocument()
    expect(store.loadHarnessRuns).toHaveBeenNthCalledWith(1, 'team-1', 'pruefstand', 'pipeline-connection')
    expect(store.loadHarnessRuns).toHaveBeenNthCalledWith(2, 'team-1', 'golden-path', 'connection-1')
  })
})
