import { AlertTriangle, CheckCircle, XCircle, RefreshCw } from 'lucide-react'
import { StartupCheckResult } from './types'

interface Props {
  result: StartupCheckResult
  onRetry: () => void
}

const INSTALL_LINKS: Record<string, { label: string; url: string }> = {
  git: { label: 'git-scm.com/downloads', url: 'https://git-scm.com/downloads' },
  'claude-code': { label: 'docs.anthropic.com/claude-code', url: 'https://docs.anthropic.com/en/docs/claude-code' }
}

export default function SetupScreen({ result, onRetry }: Props) {
  return (
    <div className="flex flex-col h-full bg-bg-base">
      {/* Fake titlebar */}
      <div className="h-10 bg-bg-surface border-b border-border titlebar-drag" />

      <div className="flex-1 flex items-center justify-center p-8">
        <div className="max-w-md w-full">
          <div className="flex items-center gap-3 mb-6">
            <AlertTriangle size={28} className="text-yellow-700" />
            <div>
              <h1 className="text-xl font-semibold text-fg">Setup erforderlich</h1>
              <p className="text-sm text-fg-muted">Folgende Abhängigkeiten wurden nicht gefunden:</p>
            </div>
          </div>

          <div className="bg-bg-surface rounded-xl border border-border divide-y divide-border mb-6">
            {Object.entries(result.details).map(([name, info]) => (
              <div key={name} className="flex items-center gap-3 p-4">
                {info.installed
                  ? <CheckCircle size={18} className="text-status-green shrink-0" />
                  : <XCircle size={18} className="text-status-red shrink-0" />
                }
                <div className="flex-1 min-w-0">
                  <p className="text-sm font-medium text-fg">{name}</p>
                  {info.installed && info.version && (
                    <p className="text-xs text-fg-muted truncate">{info.version}</p>
                  )}
                  {!info.installed && INSTALL_LINKS[name] && (
                    <p className="text-xs text-fg-muted">
                      Installation: <span className="text-accent">{INSTALL_LINKS[name].label}</span>
                    </p>
                  )}
                </div>
                {info.installed && (
                  <span className="text-xs text-status-green font-medium">Installiert</span>
                )}
                {!info.installed && (
                  <span className="text-xs text-status-red font-medium">Fehlt</span>
                )}
              </div>
            ))}
          </div>

          <div className="bg-bg-elevated rounded-lg p-4 mb-6 text-sm text-fg-muted leading-relaxed">
            Installiere die fehlenden Tools und klicke danach auf <strong className="text-fg">Erneut prüfen</strong>.
            ACTOR kann erst gestartet werden, wenn alle Voraussetzungen erfüllt sind.
          </div>

          <button
            onClick={onRetry}
            className="w-full flex items-center justify-center gap-2 bg-accent hover:bg-accent-hover text-white font-medium py-2.5 rounded-lg transition-colors"
          >
            <RefreshCw size={16} />
            Erneut prüfen
          </button>
        </div>
      </div>
    </div>
  )
}
