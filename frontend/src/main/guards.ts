import { lstat, realpath } from 'fs/promises'
import { basename, dirname, isAbsolute, join, relative, resolve, sep } from 'path'

// Andere Schemata (file:, ms-msdt:, eigene Protokolle …) können Programme auf dem Rechner starten.
const EXTERNAL_PROTOCOLS = ['https:', 'http:', 'mailto:']

/** Normalisierte Adresse, wenn sie im Browser oder Mailprogramm geöffnet werden darf, sonst null. */
export function safeExternalUrl(url: unknown): string | null {
  if (typeof url !== 'string') return null
  try {
    const parsed = new URL(url)
    return EXTERNAL_PROTOCOLS.includes(parsed.protocol) ? parsed.href : null
  } catch {
    return null
  }
}

/** Dieselbe Seite, abgesehen vom Teil hinter `#`. */
export function isSamePage(url: string, current: string): boolean {
  return url.split('#')[0] === current.split('#')[0]
}

export function isInside(root: string, target: string): boolean {
  const rel = relative(root, target)
  return rel !== '..' && !rel.startsWith(`..${sep}`) && !isAbsolute(rel)
}

// Löst symbolische Links auf. Was es noch nicht gibt, zählt zum nächsten vorhandenen Ordner darüber.
async function realTarget(path: string): Promise<string> {
  try {
    await lstat(path)
  } catch (error) {
    if ((error as NodeJS.ErrnoException).code !== 'ENOENT' || dirname(path) === path) throw error
    return join(await realTarget(dirname(path)), basename(path))
  }
  return realpath(path) // Ein Link ins Leere scheitert hier: Schreiben würde sonst sein Ziel anlegen.
}

// Eine Datei in .git (etwa hooks/pre-commit) würde beim nächsten git-Befehl ausgeführt.
const GIT_DIR = /(^|[\\/])\.git([\\/:]|$)/i

/**
 * Echter Pfad, wenn er in einem der Projektordner liegt, aber weder im gesperrten Ordner noch in .git, sonst null.
 * Nur mit dem Rückgabewert weiterarbeiten: Der übergebene Pfad kann über einen Link woandershin zeigen.
 */
export async function resolveProjectPath(path: unknown, roots: string[], forbidden: string): Promise<string | null> {
  if (typeof path !== 'string' || !path) return null
  try {
    const target = await realTarget(resolve(path))
    if (isInside(await realpath(forbidden), target)) return null
    for (const root of roots) {
      const realRoot = await realpath(root).catch(() => null)
      if (realRoot && isInside(realRoot, target) && !GIT_DIR.test(relative(realRoot, target))) return target
    }
  } catch {
    // Ordner fehlt oder ist nicht lesbar: ablehnen.
  }
  return null
}
