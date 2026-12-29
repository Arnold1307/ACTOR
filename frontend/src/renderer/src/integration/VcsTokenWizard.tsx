import { useState } from 'react'
import { X, CheckCircle2, XCircle, Loader, ChevronRight, ChevronLeft } from 'lucide-react'
import { vcsApi } from './vcs'
import { useAppStore } from '../shared/store/useAppStore'

interface Props {
  onClose: () => void
  onSaved: () => void
}

type Step = 1 | 2 | 3 | 4

interface TestResult {
  ok: boolean
  message: string
}

export default function VcsTokenWizard({ onClose, onSaved }: Props) {
  const currentTeam = useAppStore((s) => s.currentTeam)
  const [step, setStep] = useState<Step>(1)
  const [provider, setProvider] = useState<'GITHUB' | 'GITLAB'>('GITHUB')
  const [repoUrl, setRepoUrl] = useState('')
  const [repoUrlError, setRepoUrlError] = useState('')
  const [token, setToken] = useState('')
  const [showToken, setShowToken] = useState(false)
  const [name, setName] = useState('')
  const [testing, setTesting] = useState(false)
  const [testResult, setTestResult] = useState<TestResult | null>(null)
  const [, setCreatedConnectionId] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  const teamId = currentTeam?.id ?? ''

  function validateRepoUrl(url: string): string {
    if (!url.trim()) return 'Repository URL is required.'
    const github = /^https:\/\/github\.com\/[\w.-]+\/[\w.-]+(\.git)?$/
    const gitlab = /^https:\/\/[\w.-]+\/[\w./:-]+(\.git)?$/
    if (provider === 'GITHUB' && !github.test(url.trim())) {
      return 'Expected format: https://github.com/org/repo'
    }
    if (provider === 'GITLAB' && !gitlab.test(url.trim())) {
      return 'Expected format: https://gitlab.com/org/repo'
    }
    return ''
  }

  async function handleTest() {
    setTesting(true)
    setTestResult(null)
    try {
      const conn = await vcsApi.createConnection(teamId, {
        name: name || `${provider} – ${repoUrl.split('/').pop() ?? repoUrl}`,
        provider,
        repoUrl: repoUrl.trim(),
        accessToken: token,
      })
      setCreatedConnectionId(conn.id)
      const result = await vcsApi.testConnection(teamId, conn.id)
      if (result.ok) {
        setTestResult({ ok: true, message: 'Connection verified successfully.' })
      } else {
        await vcsApi.deleteConnection(teamId, conn.id)
        setCreatedConnectionId(null)
        setTestResult({ ok: false, message: 'Connection test failed. Check the token and required permissions.' })
      }
    } catch {
      setTestResult({ ok: false, message: 'Could not reach the repository. Check the URL and token.' })
    } finally {
      setTesting(false)
    }
  }

  async function handleSave() {
    setSaving(true)
    try {
      onSaved()
    } finally {
      setSaving(false)
    }
  }

  const githubInstructions = (
    <ol className="space-y-3 text-sm text-fg-soft">
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">1</span>
        <span>Go to <code className="bg-bg-elevated border border-border rounded px-1.5 py-0.5 text-xs">github.com → Settings</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">2</span>
        <span>Click <strong>Developer settings → Personal access tokens → Fine-grained tokens</strong></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">3</span>
        <span>Click <strong>Generate new token</strong>. Select your repository. Enable: <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">Contents: Read & Write</code> <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">Pull requests: Read & Write</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">4</span>
        <span>Click <strong>Generate token</strong> and copy the token that appears.</span>
      </li>
    </ol>
  )

  const gitlabInstructions = (
    <ol className="space-y-3 text-sm text-fg-soft">
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">1</span>
        <span>Go to <code className="bg-bg-elevated border border-border rounded px-1.5 py-0.5 text-xs">gitlab.com → User Settings → Access Tokens</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">2</span>
        <span>Click <strong>Add new token</strong>. Set an expiry date.</span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">3</span>
        <span>Enable scopes: <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">api</code> <code className="bg-bg-elevated border border-border rounded px-1 py-0.5 text-xs">write_repository</code></span>
      </li>
      <li className="flex gap-3">
        <span className="w-5 h-5 rounded-full bg-accent text-white text-xs font-bold flex items-center justify-center shrink-0 mt-0.5">4</span>
        <span>Click <strong>Create personal access token</strong> and copy the token.</span>
      </li>
    </ol>
  )

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
      <div className="bg-bg-surface border border-border rounded-2xl w-full max-w-lg shadow-2xl flex flex-col">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-border">
          <div>
            <h2 className="text-base font-semibold text-fg">Connect Repository</h2>
            <p className="text-xs text-fg-muted mt-0.5">Step {step} of 4</p>
          </div>
          <button onClick={onClose} className="text-fg-muted hover:text-fg-soft transition-colors">
            <X size={18} />
          </button>
        </div>

        {/* Step indicator */}
        <div className="flex gap-1.5 px-6 py-3 border-b border-border">
          {([1, 2, 3, 4] as Step[]).map((s) => (
            <div key={s} className={`h-1.5 flex-1 rounded-full transition-colors ${s <= step ? 'bg-accent' : 'bg-bg-elevated'}`} />
          ))}
        </div>

        {/* Body */}
        <div className="px-6 py-5 flex-1">
          {step === 1 && (
            <div className="space-y-4">
              <p className="text-sm text-fg-muted">Which platform hosts your repository?</p>
              <div className="grid grid-cols-2 gap-3">
                {(['GITHUB', 'GITLAB'] as const).map((p) => (
                  <button
                    key={p}
                    onClick={() => setProvider(p)}
                    className={`rounded-xl border p-4 text-center transition-all ${
                      provider === p
                        ? 'border-accent bg-accent/10 text-fg'
                        : 'border-border bg-bg-elevated text-fg-muted hover:border-accent/50'
                    }`}
                  >
                    <div className="text-2xl mb-1">{p === 'GITHUB' ? '🐙' : '🦊'}</div>
                    <div className="text-sm font-semibold">{p === 'GITHUB' ? 'GitHub' : 'GitLab'}</div>
                    <div className="text-xs text-fg-muted mt-0.5">{p === 'GITHUB' ? 'github.com' : 'gitlab.com or self-hosted'}</div>
                  </button>
                ))}
              </div>
            </div>
          )}

          {step === 2 && (
            <div className="space-y-4">
              <div>
                <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">
                  Connection name (optional)
                </label>
                <input
                  className="w-full bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent"
                  placeholder={provider === 'GITHUB' ? 'My GitHub Repo' : 'My GitLab Repo'}
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">
                  Repository URL
                </label>
                <input
                  className={`w-full bg-bg-elevated border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent ${
                    repoUrlError ? 'border-red-500' : 'border-border'
                  }`}
                  placeholder={provider === 'GITHUB' ? 'https://github.com/org/repo' : 'https://gitlab.com/org/repo'}
                  value={repoUrl}
                  onChange={(e) => { setRepoUrl(e.target.value); setRepoUrlError('') }}
                  onBlur={() => setRepoUrlError(validateRepoUrl(repoUrl))}
                />
                {repoUrlError && <p className="text-xs text-red-700 mt-1">{repoUrlError}</p>}
              </div>
            </div>
          )}

          {step === 3 && (
            <div className="space-y-4">
              <p className="text-sm font-semibold text-fg-soft">
                Create a Personal Access Token on {provider === 'GITHUB' ? 'GitHub' : 'GitLab'}
              </p>
              <p className="text-xs text-fg-muted">Follow these steps — takes about 2 minutes.</p>
              {provider === 'GITHUB' ? githubInstructions : gitlabInstructions}
              <div>
                <label className="block text-xs font-semibold text-fg-muted uppercase tracking-wide mb-1.5">
                  Paste your token
                </label>
                <div className="flex gap-2">
                  <input
                    type={showToken ? 'text' : 'password'}
                    className="flex-1 bg-bg-elevated border border-border rounded-lg px-3 py-2 text-sm text-fg placeholder-fg-dim focus:outline-none focus:border-accent font-mono"
                    placeholder={provider === 'GITHUB' ? 'github_pat_••••••••' : 'glpat-••••••••'}
                    value={token}
                    onChange={(e) => setToken(e.target.value)}
                  />
                  <button
                    onClick={() => setShowToken(!showToken)}
                    className="px-3 py-2 bg-bg-elevated border border-border rounded-lg text-xs text-fg-muted hover:text-fg transition-colors"
                  >
                    {showToken ? 'Hide' : 'Show'}
                  </button>
                </div>
                <p className="text-xs text-blue-700 mt-2">🔒 Encrypted with AES-256 — never returned by the API.</p>
              </div>
            </div>
          )}

          {step === 4 && (
            <div className="space-y-4">
              <p className="text-sm text-fg-muted">Testing connection to <code className="text-fg-soft text-xs">{repoUrl}</code></p>
              {testing && (
                <div className="flex items-center gap-3 text-sm text-fg-muted">
                  <Loader size={16} className="animate-spin" /> Verifying token permissions…
                </div>
              )}
              {testResult && (
                <div className={`flex items-start gap-3 rounded-xl border p-4 ${
                  testResult.ok ? 'border-green-500/30 bg-green-500/10' : 'border-red-500/30 bg-red-500/10'
                }`}>
                  {testResult.ok
                    ? <CheckCircle2 size={18} className="text-green-700 shrink-0 mt-0.5" />
                    : <XCircle size={18} className="text-red-700 shrink-0 mt-0.5" />}
                  <p className="text-sm text-fg-soft">{testResult.message}</p>
                </div>
              )}
              {!testing && !testResult && (
                <button
                  onClick={handleTest}
                  className="w-full py-2.5 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors"
                >
                  Test Connection
                </button>
              )}
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="flex justify-between items-center px-6 py-4 border-t border-border">
          <button
            onClick={() => step > 1 ? setStep((s) => (s - 1) as Step) : onClose()}
            className="flex items-center gap-1.5 text-sm text-fg-muted hover:text-fg transition-colors"
          >
            <ChevronLeft size={16} />
            {step === 1 ? 'Cancel' : 'Back'}
          </button>

          {step < 3 && (
            <button
              disabled={step === 2 && (!!validateRepoUrl(repoUrl) || !repoUrl.trim())}
              onClick={() => {
                if (step === 2) {
                  const err = validateRepoUrl(repoUrl)
                  if (err) { setRepoUrlError(err); return }
                }
                setStep((s) => (s + 1) as Step)
              }}
              className="flex items-center gap-1.5 px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              Next <ChevronRight size={16} />
            </button>
          )}

          {step === 3 && (
            <button
              disabled={!token.trim()}
              onClick={() => setStep(4)}
              className="flex items-center gap-1.5 px-4 py-2 bg-accent text-white rounded-lg text-sm font-semibold hover:bg-accent/90 transition-colors disabled:opacity-40 disabled:cursor-not-allowed"
            >
              Test Connection <ChevronRight size={16} />
            </button>
          )}

          {step === 4 && testResult?.ok && (
            <button
              onClick={handleSave}
              disabled={saving}
              className="flex items-center gap-1.5 px-4 py-2 bg-green-600 text-white rounded-lg text-sm font-semibold hover:bg-green-500 transition-colors disabled:opacity-40"
            >
              {saving ? <Loader size={14} className="animate-spin" /> : <CheckCircle2 size={16} />}
              Save Connection
            </button>
          )}
        </div>
      </div>
    </div>
  )
}
