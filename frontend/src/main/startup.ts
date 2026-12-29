import { spawnSync } from 'child_process'

export interface StartupCheckResult {
  ok: boolean
  missing: string[]
  details: Record<string, { installed: boolean; version?: string }>
}

function checkBinary(cmd: string, versionFlag = '--version'): { installed: boolean; version?: string } {
  try {
    const result = spawnSync(cmd, [versionFlag], {
      timeout: 5000,
      encoding: 'utf8',
      windowsHide: true,
      stdio: ['ignore', 'pipe', 'pipe']
    })
    if (result.error || result.status !== 0) return { installed: false }

    const output = `${result.stdout ?? ''}${result.stderr ?? ''}`.trim()
    return { installed: true, version: output.split(/\r?\n/)[0] }
  } catch {
    return { installed: false }
  }
}

export function runStartupChecks(): StartupCheckResult {
  const git = checkBinary('git')
  const claudeCode = checkBinary('claude', '--version')

  const details = {
    git,
    'claude-code': claudeCode
  }

  const missing: string[] = []
  if (!git.installed) missing.push('git')
  if (!claudeCode.installed) missing.push('claude-code')

  return {
    ok: missing.length === 0,
    missing,
    details
  }
}
