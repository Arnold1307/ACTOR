import { Fragment, useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { ExternalLink, FlaskConical, GitPullRequest, History, ListChecks, Loader, Pencil, RefreshCw } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useAppStore } from '../shared/store/useAppStore'
import {
  HARNESS_CAPABILITY_LABELS,
  HARNESS_RUN_REPOSITORIES,
  HarnessCapability,
  HarnessCatalog,
  HarnessDefinition,
  HarnessRun,
  HarnessWorkflowJob,
} from './harnesses'

const REGISTRY_REPOSITORY = 'https://github.com/Arnold1307/sdlc-plattform'
const ALL_CAPABILITIES = Object.keys(HARNESS_CAPABILITY_LABELS) as HarnessCapability[]
const RUN_STATUS_LABELS: Record<string, string> = {
  queued: 'Warteschlange',
  in_progress: 'Läuft',
  completed: 'Abgeschlossen',
  success: 'Erfolgreich',
  failure: 'Fehlgeschlagen',
  cancelled: 'Abgebrochen',
  skipped: 'Übersprungen',
  timed_out: 'Zeitüberschreitung',
  action_required: 'Aktion erforderlich',
  neutral: 'Neutral',
  stale: 'Veraltet',
  startup_failure: 'Startfehler',
}

function normalizeRepository(url: string): string {
  return url.replace(/\.git$/, '').replace(/\/+$/, '').toLowerCase()
}

export default function HarnessHub() {
  const team = useAppStore((state) => state.currentTeam)
  const connections = useAppStore((state) => state.vcsConnections)
  const loadCatalog = useAppStore((state) => state.loadHarnessCatalog)
  const loadRuns = useAppStore((state) => state.loadHarnessRuns)
  const loadRunJobs = useAppStore((state) => state.loadHarnessRunJobs)
  const proposeCatalog = useAppStore((state) => state.proposeHarnessCatalog)
  const registryConnections = useMemo(
    () => connections.filter((connection) =>
      connection.active
      && connection.provider === 'GITHUB'
      && normalizeRepository(connection.repoUrl) === normalizeRepository(REGISTRY_REPOSITORY)),
    [connections],
  )
  const [connectionId, setConnectionId] = useState('')
  const [reloadCounter, setReloadCounter] = useState(0)
  const [catalog, setCatalog] = useState<HarnessCatalog | null>(null)
  const [selectedIds, setSelectedIds] = useState<string[]>([])
  const [loading, setLoading] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [proposalUrl, setProposalUrl] = useState<string | null>(null)
  const [editing, setEditing] = useState<HarnessDefinition | null>(null)
  const [draft, setDraft] = useState<HarnessDefinition | null>(null)
  const [runsByHarness, setRunsByHarness] = useState<Record<string, HarnessRun[]>>({})
  const [runLoadingId, setRunLoadingId] = useState<string | null>(null)
  const [runErrors, setRunErrors] = useState<Record<string, string>>({})
  const [jobsByRun, setJobsByRun] = useState<Record<string, HarnessWorkflowJob[]>>({})
  const [jobLoadingKey, setJobLoadingKey] = useState<string | null>(null)
  const [jobErrors, setJobErrors] = useState<Record<string, string>>({})
  const [openRunKey, setOpenRunKey] = useState<string | null>(null)
  const teamRequestGeneration = useRef(0)

  useEffect(() => {
    if (!registryConnections.some((connection) => connection.id === connectionId)) {
      setConnectionId(registryConnections[0]?.id ?? '')
    }
  }, [registryConnections, connectionId])

  useEffect(() => {
    teamRequestGeneration.current += 1
    setRunsByHarness({})
    setRunErrors({})
    setJobsByRun({})
    setJobErrors({})
    setOpenRunKey(null)
    setRunLoadingId(null)
    setJobLoadingKey(null)
  }, [team?.id])

  useEffect(() => {
    if (!team || !connectionId) {
      setCatalog(null)
      return
    }

    let active = true
    setLoading(true)
    setError(null)
    setProposalUrl(null)
    loadCatalog(team.id, connectionId)
      .then((result) => {
        if (active) {
          setCatalog(result)
          setSelectedIds((ids) => ids.filter((id) => result.harnesses.some((harness) => harness.id === id)))
        }
      })
      .catch(() => {
        if (active) setError('Der Harness-Katalog konnte nicht geladen werden. Prüfe die GitHub-Verbindung und versuche es erneut.')
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => { active = false }
  }, [team?.id, connectionId, loadCatalog, reloadCounter])

  function toggleComparison(id: string) {
    setSelectedIds((current) => current.includes(id)
      ? current.filter((selectedId) => selectedId !== id)
      : current.length < 3 ? [...current, id] : current)
  }

  function runnerConnection(harnessId: string) {
    const repository = HARNESS_RUN_REPOSITORIES[harnessId]
    if (!repository) return undefined
    return connections.find((connection) =>
      connection.active
      && connection.provider === 'GITHUB'
      && normalizeRepository(connection.repoUrl) === normalizeRepository(repository))
  }

  async function fetchRuns(harnessId: string) {
    const connection = runnerConnection(harnessId)
    if (!team || !connection || runLoadingId) return

    const requestGeneration = teamRequestGeneration.current
    setRunLoadingId(harnessId)
    setRunErrors((current) => ({ ...current, [harnessId]: '' }))
    try {
      const runs = await loadRuns(team.id, harnessId, connection.id)
      if (requestGeneration === teamRequestGeneration.current) {
        setRunsByHarness((current) => ({ ...current, [harnessId]: runs }))
      }
    } catch {
      if (requestGeneration === teamRequestGeneration.current) {
        setRunsByHarness((current) => ({ ...current, [harnessId]: current[harnessId] ?? [] }))
        setRunErrors((current) => ({
          ...current,
          [harnessId]: 'Die Laufhistorie konnte nicht geladen werden. Prüfe, ob die GitHub-Verbindung Actions-Läufe lesen darf.',
        }))
      }
    } finally {
      if (requestGeneration === teamRequestGeneration.current) setRunLoadingId(null)
    }
  }

  async function toggleRunDetails(harnessId: string, runId: number) {
    const runKey = `${harnessId}:${runId}`
    if (openRunKey === runKey) {
      setOpenRunKey(null)
      return
    }

    setOpenRunKey(runKey)
    const connection = runnerConnection(harnessId)
    if (!team || !connection || jobLoadingKey) return

    const requestGeneration = teamRequestGeneration.current
    setJobLoadingKey(runKey)
    setJobErrors((current) => ({ ...current, [runKey]: '' }))
    try {
      const jobs = await loadRunJobs(team.id, harnessId, runId, connection.id)
      if (requestGeneration === teamRequestGeneration.current) {
        setJobsByRun((current) => ({ ...current, [runKey]: jobs }))
      }
    } catch {
      if (requestGeneration === teamRequestGeneration.current) {
        setJobsByRun((current) => ({ ...current, [runKey]: current[runKey] ?? [] }))
        setJobErrors((current) => ({
          ...current,
          [runKey]: 'Die Laufdetails konnten nicht geladen werden. Prüfe die GitHub-Berechtigung für Actions-Läufe.',
        }))
      }
    } finally {
      if (requestGeneration === teamRequestGeneration.current) setJobLoadingKey(null)
    }
  }

  function startEditing(harness: HarnessDefinition) {
    setEditing(harness)
    setDraft({ ...harness })
    setError(null)
    setProposalUrl(null)
  }

  async function submitProposal(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!team || !catalog || !connectionId || !draft || saving) return

    setSaving(true)
    setError(null)
    try {
      const updatedCatalog = {
        ...catalog,
        harnesses: catalog.harnesses.map((harness) => harness.id === draft.id ? draft : harness),
      }
      const pullRequestUrl = await proposeCatalog(team.id, {
        connectionId,
        catalog: updatedCatalog,
        title: `Harness-Profil aktualisieren: ${draft.name}`,
        description: `Änderung des Harness-Profils **${draft.name}** über den ACTOR Harness Hub.\n\nDie Runner-Implementierung und ausführbaren Befehle wurden nicht geändert.`,
      })
      setProposalUrl(pullRequestUrl)
      setEditing(null)
      setDraft(null)
    } catch {
      setError('Der Änderungsvorschlag konnte nicht erstellt werden. Prüfe die GitHub-Berechtigung für das sdlc-plattform-Repository und versuche es erneut.')
    } finally {
      setSaving(false)
    }
  }

  const comparedHarnesses = catalog?.harnesses.filter((harness) => selectedIds.includes(harness.id)) ?? []
  const loadedRunHarnesses = catalog?.harnesses.filter((harness) => harness.id in runsByHarness) ?? []

  return (
    <div className="p-6 lg:p-8 max-w-6xl mx-auto space-y-6">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-2 text-accent mb-2">
            <FlaskConical size={20} />
            <span className="text-sm font-semibold">Qualitätssicherung</span>
          </div>
          <h1 className="text-2xl font-bold text-fg">Harness Hub</h1>
          <p className="text-sm text-fg-muted mt-1 max-w-2xl">
            Entdecke vorhandene Prüf-Harnesses, vergleiche ihre Fähigkeiten und schlage Änderungen am Katalog vor.
          </p>
        </div>
        {registryConnections.length > 1 && (
          <label className="text-sm text-fg-muted">
            GitHub-Verbindung
            <select
              value={connectionId}
              onChange={(event) => setConnectionId(event.target.value)}
              className="block mt-1 min-w-64 rounded-lg border border-border bg-bg-surface px-3 py-2 text-fg"
            >
              {registryConnections.map((connection) => (
                <option key={connection.id} value={connection.id}>{connection.name}</option>
              ))}
            </select>
          </label>
        )}
      </header>

      {!team && (
        <div role="alert" className="rounded-lg border border-status-red/30 bg-status-red/10 p-4 text-sm text-fg">
          Wähle zuerst ein Team aus, um dessen GitHub-Verbindungen zu verwenden.
        </div>
      )}

      {team && registryConnections.length === 0 && (
        <section className="rounded-xl border border-border bg-bg-surface p-6">
          <h2 className="font-semibold text-fg">GitHub-Verbindung zum Katalog fehlt</h2>
          <p className="text-sm text-fg-muted mt-2">
            Verbinde ein GitHub-Konto mit Zugriff auf <code>{REGISTRY_REPOSITORY}</code>. Der Token bleibt verschlüsselt im Backend.
          </p>
          <Link to="/connectivity" className="inline-flex mt-4 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white hover:bg-accent-hover">
            GitHub-Verbindung einrichten
          </Link>
        </section>
      )}

      {loading && (
        <div role="status" className="flex items-center gap-2 py-8 text-sm text-fg-muted">
          <Loader size={16} className="animate-spin" /> Harness-Katalog wird geladen …
        </div>
      )}

      {error && (
        <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-status-red/30 bg-status-red/10 p-4 text-sm text-fg">
          <span>{error}</span>
          {connectionId && team && (
            <button type="button" onClick={() => setReloadCounter((count) => count + 1)} className="inline-flex items-center gap-2 font-medium text-accent">
              <RefreshCw size={14} /> Erneut laden
            </button>
          )}
        </div>
      )}

      {proposalUrl && (
        <div role="status" className="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-status-green/30 bg-status-green/10 p-4 text-sm text-fg">
          <span>Änderungsvorschlag erstellt. Der Katalog wird nach dem Merge aktualisiert.</span>
          <a href={proposalUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-2 font-medium text-accent">
            Pull Request öffnen <ExternalLink size={14} />
          </a>
        </div>
      )}

      {catalog && !loading && (
        <>
          <section aria-labelledby="harness-list-title" className="space-y-3">
            <div className="flex flex-wrap items-end justify-between gap-3">
              <div>
                <h2 id="harness-list-title" className="text-lg font-semibold text-fg">Verfügbare Harnesses</h2>
                <p className="text-xs text-fg-muted mt-1">Vergleiche bis zu drei Einträge anhand ihrer dokumentierten Fähigkeiten.</p>
              </div>
              <span className="text-xs text-fg-muted">Katalogschema v{catalog.schemaVersion}</span>
            </div>

            <div className="grid gap-4 md:grid-cols-2">
              {catalog.harnesses.map((harness) => (
                <article key={harness.id} className="rounded-xl border border-border bg-bg-surface p-5 space-y-4">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <p className="text-xs font-medium uppercase tracking-wide text-accent">{harness.category}</p>
                      <h3 className="mt-1 text-lg font-semibold text-fg">{harness.name}</h3>
                    </div>
                    <button
                      type="button"
                      onClick={() => startEditing(harness)}
                      className="inline-flex shrink-0 items-center gap-1.5 rounded-lg border border-border px-3 py-2 text-xs font-medium text-fg-soft hover:bg-bg-hover"
                      aria-label={`${harness.name} bearbeiten`}
                    >
                      <Pencil size={14} /> Bearbeiten
                    </button>
                  </div>
                  <p className="text-sm leading-relaxed text-fg-muted">{harness.description}</p>
                  <div className="flex flex-wrap gap-1.5">
                    {harness.capabilities.map((capability) => (
                      <span key={capability} className="rounded-full bg-accent-muted px-2.5 py-1 text-xs font-medium text-accent">
                        {HARNESS_CAPABILITY_LABELS[capability]}
                      </span>
                    ))}
                  </div>
                  <dl className="grid grid-cols-[7rem_1fr] gap-x-3 gap-y-2 text-xs">
                    <dt className="text-fg-muted">Runner</dt><dd className="text-fg">{harness.runner}</dd>
                    <dt className="text-fg-muted">Sprachen</dt><dd className="text-fg">{harness.languages.join(', ') || 'Nicht angegeben'}</dd>
                    <dt className="text-fg-muted">Nachweise</dt><dd className="text-fg">{harness.artifacts.join(', ') || 'Keine angegeben'}</dd>
                  </dl>
                  {harness.limitations.length > 0 && (
                    <p className="border-t border-border pt-3 text-xs text-fg-muted">
                      <strong className="text-fg-soft">Beachten:</strong> {harness.limitations.join(' ')}
                    </p>
                  )}
                  {HARNESS_RUN_REPOSITORIES[harness.id] && (
                    <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border pt-3">
                      <span className="text-xs text-fg-muted">Nur lesender Zugriff auf GitHub Actions</span>
                      {runnerConnection(harness.id) ? (
                        <button
                          type="button"
                          onClick={() => fetchRuns(harness.id)}
                          disabled={runLoadingId !== null}
                          className="inline-flex items-center gap-1.5 rounded-lg border border-border px-3 py-2 text-xs font-medium text-fg-soft hover:bg-bg-hover disabled:opacity-60"
                        >
                          {runLoadingId === harness.id
                            ? <Loader size={14} className="animate-spin" />
                            : <History size={14} />}
                          {runsByHarness[harness.id] ? 'Laufhistorie aktualisieren' : 'Laufhistorie laden'}
                        </button>
                      ) : (
                        <Link to="/connectivity" className="text-xs font-medium text-accent hover:underline">
                          GitHub-Verbindung zum Runner einrichten
                        </Link>
                      )}
                    </div>
                  )}
                  <div className="flex items-center justify-between border-t border-border pt-3">
                    <a href={harness.sourceUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-xs text-accent hover:underline">
                      Quelle ansehen <ExternalLink size={12} />
                    </a>
                    <label className="inline-flex items-center gap-2 text-xs text-fg-soft">
                      <input
                        type="checkbox"
                        aria-label={`Vergleichen: ${harness.name}`}
                        checked={selectedIds.includes(harness.id)}
                        onChange={() => toggleComparison(harness.id)}
                        disabled={!selectedIds.includes(harness.id) && selectedIds.length >= 3}
                      />
                      Vergleichen
                    </label>
                  </div>
                </article>
              ))}
            </div>
          </section>

          {comparedHarnesses.length > 0 && (
            <section aria-labelledby="comparison-title" className="rounded-xl border border-border bg-bg-surface p-5">
              <h2 id="comparison-title" className="text-lg font-semibold text-fg">Fähigkeiten im Vergleich</h2>
              <div className="mt-4 overflow-x-auto">
                <table className="w-full min-w-[36rem] border-collapse text-sm">
                  <thead>
                    <tr className="border-b border-border text-left">
                      <th scope="col" className="py-3 pr-4 text-xs font-medium text-fg-muted">Fähigkeit</th>
                      {comparedHarnesses.map((harness) => (
                        <th key={harness.id} scope="col" className="px-3 py-3 text-fg">{harness.name}</th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {ALL_CAPABILITIES.map((capability) => (
                      <tr key={capability} className="border-b border-border last:border-0">
                        <th scope="row" className="py-3 pr-4 text-left font-medium text-fg-soft">
                          {HARNESS_CAPABILITY_LABELS[capability]}
                        </th>
                        {comparedHarnesses.map((harness) => {
                          const available = harness.capabilities.includes(capability)
                          return (
                            <td key={harness.id} className="px-3 py-3 text-fg">
                              <span aria-label={available ? 'Unterstützt' : 'Nicht dokumentiert'}>
                                {available ? '✓' : '—'}
                              </span>
                            </td>
                          )
                        })}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <p className="mt-3 text-xs text-fg-muted">
                Der Vergleich zeigt dokumentierte Unterstützung, keine Aussage über Qualität oder Laufresultate.
              </p>
            </section>
          )}

          {loadedRunHarnesses.length > 1 && (
            <section aria-labelledby="latest-runs-title" className="rounded-xl border border-border bg-bg-surface p-5">
              <h2 id="latest-runs-title" className="text-lg font-semibold text-fg">Letzte GitHub-Actions-Läufe</h2>
              <p className="mt-1 text-xs text-fg-muted">
                Das sind CI-Läufe in den Runner-Repositories, keine gemeinsamen Tests derselben Ziel-Codebasis.
              </p>
              <div className="mt-4 overflow-x-auto">
                <table className="w-full min-w-[42rem] border-collapse text-sm">
                  <thead>
                    <tr className="border-b border-border text-left text-xs text-fg-muted">
                      <th scope="col" className="py-2 pr-3">Harness</th>
                      <th scope="col" className="px-3 py-2">Status</th>
                      <th scope="col" className="px-3 py-2">Auslöser</th>
                      <th scope="col" className="px-3 py-2">Commit</th>
                      <th scope="col" className="px-3 py-2">Dauer</th>
                      <th scope="col" className="px-3 py-2">Lauf</th>
                    </tr>
                  </thead>
                  <tbody>
                    {loadedRunHarnesses.map((harness) => {
                      const run = runsByHarness[harness.id][0]
                      return (
                        <tr key={harness.id} className="border-b border-border last:border-0">
                          <th scope="row" className="py-3 pr-3 text-left font-medium text-fg">{harness.name}</th>
                          <td className="px-3 py-3 text-fg-soft">
                            {run
                              ? RUN_STATUS_LABELS[run.conclusion ?? run.status] ?? run.conclusion ?? run.status
                              : 'Keine Läufe gefunden'}
                          </td>
                          <td className="px-3 py-3 text-fg-muted">{run?.event ?? '—'}</td>
                          <td className="px-3 py-3 font-mono text-xs text-fg-muted">{run?.headSha.slice(0, 7) || '—'}</td>
                          <td className="px-3 py-3 text-xs text-fg-muted">
                            {run?.durationMs == null
                              ? '—'
                              : `${Math.floor(run.durationMs / 60000)} min ${Math.floor((run.durationMs % 60000) / 1000)} s`}
                          </td>
                          <td className="px-3 py-3">
                            {run?.htmlUrl && (
                              <a href={run.htmlUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-xs text-accent hover:underline">
                                Öffnen <ExternalLink size={12} />
                              </a>
                            )}
                          </td>
                        </tr>
                      )
                    })}
                  </tbody>
                </table>
              </div>
              <p className="mt-3 text-xs text-fg-muted">
                Status und Dauer sind Metadaten, keine Qualitätsbewertung. Ein fairer Harness-Vergleich benötigt dasselbe Szenario, dieselbe Ziel-Codebasis und eine vergleichbare Konfiguration.
              </p>
            </section>
          )}

          {Object.keys(runsByHarness).map((harnessId) => {
            const harness = catalog.harnesses.find((item) => item.id === harnessId)
            if (!harness) return null
            return (
              <section key={harnessId} aria-labelledby={`runs-title-${harnessId}`} className="rounded-xl border border-border bg-bg-surface p-5">
                <h2 id={`runs-title-${harnessId}`} className="text-lg font-semibold text-fg">
                  Laufhistorie: {harness.name}
                </h2>
                {runErrors[harnessId] && (
                  <p role="alert" className="mt-3 text-sm text-status-red">{runErrors[harnessId]}</p>
                )}
                {runsByHarness[harnessId].length === 0 ? (
                  <p className="mt-3 text-sm text-fg-muted">Für diesen Workflow wurden keine Läufe gefunden.</p>
                ) : (
                  <div className="mt-4 overflow-x-auto">
                    <table className="w-full min-w-[42rem] border-collapse text-sm">
                      <thead>
                        <tr className="border-b border-border text-left text-xs text-fg-muted">
                          <th scope="col" className="py-2 pr-3">Lauf</th>
                          <th scope="col" className="px-3 py-2">Status</th>
                          <th scope="col" className="px-3 py-2">Auslöser</th>
                          <th scope="col" className="px-3 py-2">Branch / Commit</th>
                          <th scope="col" className="px-3 py-2">Gestartet</th>
                          <th scope="col" className="px-3 py-2">Dauer</th>
                          <th scope="col" className="px-3 py-2">Details</th>
                        </tr>
                      </thead>
                      <tbody>
                        {runsByHarness[harnessId].map((run) => {
                          const runKey = `${harnessId}:${run.id}`
                          const isOpen = openRunKey === runKey
                          return (
                            <Fragment key={run.id}>
                              <tr className="border-b border-border last:border-0">
                                <td className="py-3 pr-3 text-fg">{run.title}</td>
                                <td className="px-3 py-3 text-fg-soft">
                                  {RUN_STATUS_LABELS[run.conclusion ?? run.status] ?? run.conclusion ?? run.status}
                                </td>
                                <td className="px-3 py-3 text-fg-muted">{run.event}</td>
                                <td className="px-3 py-3 text-xs text-fg-muted">
                                  {run.branch || '—'}{run.headSha ? ` · ${run.headSha.slice(0, 7)}` : ''}
                                </td>
                                <td className="px-3 py-3 text-xs text-fg-muted">
                                  {run.createdAt ? new Date(run.createdAt).toLocaleString() : '—'}
                                </td>
                                <td className="px-3 py-3 text-xs text-fg-muted">
                                  {run.durationMs == null
                                    ? '—'
                                    : `${Math.floor(run.durationMs / 60000)} min ${Math.floor((run.durationMs % 60000) / 1000)} s`}
                                </td>
                                <td className="px-3 py-3">
                                  <div className="flex items-center gap-3">
                                    <button
                                      type="button"
                                      onClick={() => toggleRunDetails(harnessId, run.id)}
                                      disabled={jobLoadingKey !== null}
                                      aria-label={`${isOpen ? 'Schritte ausblenden' : 'Schritte anzeigen'}: ${run.title}`}
                                      className="inline-flex items-center gap-1 text-xs text-accent hover:underline disabled:opacity-60"
                                    >
                                      {jobLoadingKey === runKey
                                        ? <Loader size={12} className="animate-spin" />
                                        : <ListChecks size={12} />}
                                      Schritte
                                    </button>
                                    <a href={run.htmlUrl} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1 text-xs text-accent hover:underline">
                                      Lauf <ExternalLink size={12} />
                                    </a>
                                  </div>
                                </td>
                              </tr>
                              {isOpen && (
                                <tr key={`${run.id}-jobs`} className="border-b border-border">
                                  <td colSpan={7} className="bg-bg-elevated p-4">
                                    {jobLoadingKey === runKey && (
                                      <p role="status" className="flex items-center gap-2 text-sm text-fg-muted">
                                        <Loader size={14} className="animate-spin" /> Jobs und Schritte werden geladen …
                                      </p>
                                    )}
                                    {jobErrors[runKey] && <p role="alert" className="text-sm text-status-red">{jobErrors[runKey]}</p>}
                                    {!jobLoadingKey && !jobErrors[runKey] && jobsByRun[runKey]?.length === 0 && (
                                      <p className="text-sm text-fg-muted">Für diesen Lauf wurden keine Jobs gefunden.</p>
                                    )}
                                    {jobsByRun[runKey]?.length > 0 && (
                                      <div className="space-y-3">
                                        {jobsByRun[runKey].map((job) => (
                                          <article key={job.id} className="rounded-lg border border-border bg-bg-surface p-3">
                                            <div className="flex flex-wrap items-center justify-between gap-2">
                                              <h3 className="font-medium text-fg">{job.name}</h3>
                                              <span className="text-xs text-fg-muted">
                                                {RUN_STATUS_LABELS[job.conclusion ?? job.status] ?? job.conclusion ?? job.status}
                                                {job.durationMs != null && ` · ${Math.floor(job.durationMs / 1000)} s`}
                                              </span>
                                            </div>
                                            {job.steps.length > 0 && (
                                              <ol className="mt-2 space-y-1">
                                                {job.steps.map((step) => (
                                                  <li key={step.number} className="flex flex-wrap justify-between gap-2 text-xs text-fg-muted">
                                                    <span>{step.number}. {step.name}</span>
                                                    <span>
                                                      {RUN_STATUS_LABELS[step.conclusion ?? step.status] ?? step.conclusion ?? step.status}
                                                      {step.durationMs != null && ` · ${Math.floor(step.durationMs / 1000)} s`}
                                                    </span>
                                                  </li>
                                                ))}
                                              </ol>
                                            )}
                                          </article>
                                        ))}
                                      </div>
                                    )}
                                  </td>
                                </tr>
                              )}
                            </Fragment>
                          )
                        })}
                      </tbody>
                    </table>
                  </div>
                )}
              </section>
            )
          })}
          {Object.keys(runsByHarness).length > 0 && (
            <p className="text-xs text-fg-muted">
              Laufstatus und Dauer sind reine GitHub-Metadaten. Ergebnisse verschiedener Harnesses sind ohne identisches Szenario, denselben Commit und vergleichbare Konfiguration nicht direkt vergleichbar.
            </p>
          )}
        </>
      )}

      {editing && draft && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" role="presentation">
          <section role="dialog" aria-modal="true" aria-labelledby="harness-editor-title" className="max-h-[90vh] w-full max-w-2xl overflow-y-auto rounded-xl border border-border bg-bg-surface p-6 shadow-2xl">
            <div className="flex items-start justify-between gap-4">
              <div>
                <h2 id="harness-editor-title" className="text-xl font-semibold text-fg">Harness-Profil bearbeiten</h2>
                <p className="mt-1 text-sm text-fg-muted">
                  Änderungen werden als Pull Request vorgeschlagen. Runner und Quellpfad bleiben unverändert.
                </p>
              </div>
              <button type="button" onClick={() => { setEditing(null); setDraft(null) }} className="text-sm text-fg-muted hover:text-fg">
                Schließen
              </button>
            </div>
            <form onSubmit={submitProposal} className="mt-5 space-y-4">
              <label className="block text-sm font-medium text-fg-soft">
                Name
                <input required maxLength={100} value={draft.name} onChange={(event) => setDraft({ ...draft, name: event.target.value })} className="mt-1 block w-full rounded-lg border border-border bg-bg-base px-3 py-2 text-sm text-fg" />
              </label>
              <label className="block text-sm font-medium text-fg-soft">
                Kategorie
                <input required maxLength={80} value={draft.category} onChange={(event) => setDraft({ ...draft, category: event.target.value })} className="mt-1 block w-full rounded-lg border border-border bg-bg-base px-3 py-2 text-sm text-fg" />
              </label>
              <label className="block text-sm font-medium text-fg-soft">
                Beschreibung
                <textarea required maxLength={1000} rows={3} value={draft.description} onChange={(event) => setDraft({ ...draft, description: event.target.value })} className="mt-1 block w-full rounded-lg border border-border bg-bg-base px-3 py-2 text-sm text-fg" />
              </label>
              <fieldset>
                <legend className="text-sm font-medium text-fg-soft">Dokumentierte Fähigkeiten</legend>
                <div className="mt-2 grid gap-2 sm:grid-cols-2">
                  {ALL_CAPABILITIES.map((capability) => (
                    <label key={capability} className="flex items-center gap-2 text-sm text-fg">
                      <input
                        type="checkbox"
                        checked={draft.capabilities.includes(capability)}
                        onChange={(event) => setDraft({
                          ...draft,
                          capabilities: event.target.checked
                            ? [...draft.capabilities, capability]
                            : draft.capabilities.filter((value) => value !== capability),
                        })}
                      />
                      {HARNESS_CAPABILITY_LABELS[capability]}
                    </label>
                  ))}
                </div>
              </fieldset>
              <label className="block text-sm font-medium text-fg-soft">
                Unterstützte Sprachen (durch Kommas getrennt)
                <input value={draft.languages.join(', ')} onChange={(event) => setDraft({ ...draft, languages: event.target.value.split(',').map((value) => value.trim()).filter(Boolean) })} className="mt-1 block w-full rounded-lg border border-border bg-bg-base px-3 py-2 text-sm text-fg" />
              </label>
              <label className="block text-sm font-medium text-fg-soft">
                Erzeugte Nachweise (durch Kommas getrennt)
                <input value={draft.artifacts.join(', ')} onChange={(event) => setDraft({ ...draft, artifacts: event.target.value.split(',').map((value) => value.trim()).filter(Boolean) })} className="mt-1 block w-full rounded-lg border border-border bg-bg-base px-3 py-2 text-sm text-fg" />
              </label>
              <label className="block text-sm font-medium text-fg-soft">
                Einschränkungen (eine pro Zeile)
                <textarea
                  maxLength={4000}
                  rows={3}
                  value={draft.limitations.join('\n')}
                  onChange={(event) => setDraft({
                    ...draft,
                    limitations: event.target.value.split(/\r?\n/).map((value) => value.trim()).filter(Boolean),
                  })}
                  className="mt-1 block w-full rounded-lg border border-border bg-bg-base px-3 py-2 text-sm text-fg"
                />
              </label>
              <div className="rounded-lg bg-bg-elevated p-3 text-xs text-fg-muted">
                Ausführbare Befehle, Runner und Quellpfad werden hier nicht bearbeitet. Solche Änderungen müssen direkt im Runner-Repository reviewed werden.
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button type="button" onClick={() => { setEditing(null); setDraft(null) }} disabled={saving} className="rounded-lg border border-border px-4 py-2 text-sm text-fg-soft hover:bg-bg-hover">
                  Abbrechen
                </button>
                <button type="submit" disabled={saving} className="inline-flex items-center gap-2 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-white hover:bg-accent-hover disabled:opacity-60">
                  {saving ? <Loader size={15} className="animate-spin" /> : <GitPullRequest size={15} />}
                  {saving ? 'Vorschlag wird erstellt …' : 'Änderung als PR vorschlagen'}
                </button>
              </div>
            </form>
          </section>
        </div>
      )}
    </div>
  )
}
