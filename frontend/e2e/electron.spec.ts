import { test, expect, _electron as electron, type ElectronApplication, type Page } from '@playwright/test'
import * as fs from 'node:fs'
import * as os from 'node:os'
import * as path from 'node:path'

const appDir = path.resolve(__dirname, '..')
const appEntry = path.join(appDir, 'out', 'main', 'index.js')

// Platzhalter-Binaries für git und claude: die App prüft beim Start nur, ob sie `--version` ausführen kann.
// Unter Windows startet spawnSync keine .cmd-Dateien, daher kopieren wir node als .exe.
function makeFakeToolsDir(withTools: boolean): string {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'actor-e2e-bin-'))
  if (!withTools) return dir
  if (process.platform === 'win32') {
    fs.copyFileSync(process.execPath, path.join(dir, 'git.exe'))
    fs.copyFileSync(process.execPath, path.join(dir, 'claude.exe'))
  } else {
    for (const tool of ['git', 'claude']) {
      const file = path.join(dir, tool)
      fs.writeFileSync(file, '#!/bin/sh\necho "fake 1.0.0"\n')
      fs.chmodSync(file, 0o755)
    }
  }
  return dir
}

// PATH ohne git/claude: nur das Systemverzeichnis unter Windows, sonst ein leeres Verzeichnis.
function pathWithoutTools(): string {
  if (process.platform === 'win32') return path.join(process.env.SystemRoot ?? 'C:\\Windows', 'System32')
  return makeFakeToolsDir(false)
}

async function launch(pathValue: string): Promise<{ app: ElectronApplication; page: Page; userData: string }> {
  const userData = fs.mkdtempSync(path.join(os.tmpdir(), 'actor-e2e-data-'))
  const app = await electron.launch({
    args: [appEntry, `--user-data-dir=${userData}`],
    env: { ...process.env, PATH: pathValue },
    timeout: 60_000,
  })
  const page = await app.firstWindow()
  return { app, page, userData }
}

test.describe('Start der Electron-App', () => {
  test('ohne git und Claude Code zeigt die App den Setup-Screen statt des Logins', async () => {
    const { app, page } = await launch(pathWithoutTools())
    try {
      await expect(page.getByRole('heading', { name: 'Setup erforderlich' })).toBeVisible()
      await expect(page.getByText('claude-code', { exact: true })).toBeVisible()
      await expect(page.getByText('git', { exact: true })).toBeVisible()
      await expect(page.getByRole('button', { name: /Erneut pr.fen/ })).toBeVisible()
      await expect(page.getByRole('heading', { name: 'Willkommen bei ACTOR' })).toHaveCount(0)
    } finally {
      await app.close()
    }
  })

  test.describe('Navigation mit lokalem Live-Backend', () => {
    const backend = process.env.ACTOR_E2E_LIVE_URL
    const password = process.env.ACTOR_E2E_DEMO_PASSWORD
    test.skip(!backend || !password, 'Benötigt ein isoliertes ACTOR-Demo-Backend und Demo-Passwort')

    for (const role of [
      { email: 'alice@actor.dev', links: ['Dashboard', 'Tasks / Sprint', 'Backlog', 'Harness Hub', 'Verbindungen', 'Team', 'Mein Profil', 'Dokumentation', 'Nachrichten', 'Info'] },
      { email: 'admin@actor.dev', links: ['Teams', 'Agenten', 'Benutzer', 'Audit Log', 'Settings', 'Info'] },
    ]) {
      test(`${role.email}: alle Navigationsziele bei unterstützten Fenstergrößen`, async () => {
        test.setTimeout(180_000)
        const tools = makeFakeToolsDir(true)
        const { app, page, userData } = await launch(tools)
        try {
          await page.evaluate((url) => window.electron.setBackendUrl(url), backend!)
          await page.reload()
          await page.getByPlaceholder('deine@email.de').fill(role.email)
          await page.locator('input[type="password"]').fill(password!)
          await page.locator('button[type="submit"]').click()
          const nav = page.getByRole('navigation', { name: 'Hauptnavigation' })
          await expect(nav).toBeVisible()

          for (const size of [{ width: 1024, height: 700 }, { width: 1440, height: 900 }]) {
            await app.evaluate(({ BrowserWindow }, dimensions) => {
              BrowserWindow.getAllWindows()[0].setSize(dimensions.width, dimensions.height)
            }, size)
            for (const label of role.links) {
              const link = nav.getByRole('link', { name: new RegExp(`^${label}`) })
              const href = await link.getAttribute('href')
              await link.scrollIntoViewIfNeeded()
              await link.click()
              await expect(page).toHaveURL(new RegExp(`${href!.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`))
              await expect(page.locator('main')).not.toBeEmpty()
              const dimensions = await page.evaluate(() => ({
                width: document.documentElement.clientWidth,
                scrollWidth: document.documentElement.scrollWidth,
                mainWidth: document.querySelector('main')?.getBoundingClientRect().width ?? 0,
              }))
              expect(dimensions.scrollWidth, `${label} bei ${size.width}px`).toBeLessThanOrEqual(dimensions.width)
              expect(dimensions.mainWidth, `${label} bei ${size.width}px`).toBeGreaterThan(0)
            }
          }
        } finally {
          await app.close()
          fs.rmSync(userData, { recursive: true, force: true })
          fs.rmSync(tools, { recursive: true, force: true })
        }
      })
    }
  })

  test('mit Werkzeugen, aber ohne erreichbares Backend landet man auf dem Login', async () => {
    const { app, page } = await launch(makeFakeToolsDir(true))
    try {
      // Backend auf einen geschlossenen Port umstellen, dann Init neu ausführen.
      await page.evaluate(() => (window as unknown as { electron: { setBackendUrl: (u: string) => Promise<unknown> } })
        .electron.setBackendUrl('http://127.0.0.1:9'))
      await page.reload()
      await expect(page.getByRole('heading', { name: 'Willkommen bei ACTOR' })).toBeVisible()
      await expect(page.getByPlaceholder('deine@email.de')).toBeVisible()
      await expect(page.getByRole('button', { name: 'Registrieren' })).toBeVisible()
      // Ohne Eingaben ist der Anmelden-Button deaktiviert.
      await expect(page.locator('button[type="submit"]')).toBeDisabled()
    } finally {
      await app.close()
    }
  })

  test('der Start wirft keine unbehandelten Fehler im Renderer', async () => {
    const { app, page } = await launch(makeFakeToolsDir(true))
    const errors: string[] = []
    page.on('pageerror', (err) => errors.push(err.message))
    try {
      await expect(page.getByRole('heading', { name: 'Willkommen bei ACTOR' })).toBeVisible()
      expect(errors).toEqual([])
    } finally {
      await app.close()
    }
  })

  test('Links, Dateizugriff und Navigation sind auf das Erlaubte begrenzt', async () => {
    const { app, page, userData } = await launch(makeFakeToolsDir(true))
    try {
      await expect(page.getByRole('heading', { name: 'Willkommen bei ACTOR' })).toBeVisible()
      // Nichts wirklich öffnen, nur mitschreiben.
      await app.evaluate(({ shell }) => {
        const opened: string[] = []
        ;(globalThis as Record<string, unknown>).opened = opened
        shell.openExternal = async (url: string) => { opened.push(url) }
      })
      const opened = () => app.evaluate(() => (globalThis as Record<string, unknown>).opened)
      const before = page.url()

      const result = await page.evaluate(async (dir) => {
        const api = (window as unknown as { electron: {
          openExternal: (u: string) => Promise<void>
          readFile: (p: string) => Promise<{ content: string | null }>
          writeFile: (p: string, c: string) => Promise<{ success: boolean }>
          setLocalProjectPath: (u: string, t: string, p: string | null) => Promise<void>
        } }).electron
        await api.openExternal('file:///C:/Windows/System32/calc.exe')
        await api.openExternal('https://example.org/direkt')
        window.open('ms-msdt:/id')
        window.open('https://example.org/fenster')
        const setPath = await api.setLocalProjectPath('u', 't', dir).then(() => 'angenommen', () => 'abgelehnt')
        const read = await api.readFile(`${dir}/config.json`)
        const write = await api.writeFile(`${dir}/neu.txt`, 'x')
        return { setPath, read: read.content, write: write.success }
      }, userData)
      expect(result).toEqual({ setPath: 'abgelehnt', read: null, write: false })
      expect(fs.existsSync(path.join(userData, 'neu.txt'))).toBe(false)

      await page.evaluate(() => { window.location.href = 'https://example.org/navigation' })
      await expect.poll(opened).toEqual([
        'https://example.org/direkt', 'https://example.org/fenster', 'https://example.org/navigation',
      ])
      expect(page.url()).toBe(before)

      // Neuladen durch die App selbst bleibt möglich.
      await page.evaluate(() => { (window as unknown as { alt: boolean }).alt = true; window.location.reload() })
      await expect.poll(() => page.evaluate(() => 'alt' in window).catch(() => true)).toBe(false)
      await expect(page.getByRole('heading', { name: 'Willkommen bei ACTOR' })).toBeVisible()
    } finally {
      await app.close()
    }
  })

  test('im gewählten Projektordner darf die App schreiben, in .git nicht', async () => {
    const { app, page } = await launch(makeFakeToolsDir(true))
    const project = fs.mkdtempSync(path.join(os.tmpdir(), 'actor-e2e-projekt-'))
    try {
      await app.evaluate(({ dialog }, dir) => {
        dialog.showOpenDialog = (async () => ({ canceled: false, filePaths: [dir] })) as typeof dialog.showOpenDialog
      }, project)
      const result = await page.evaluate(async () => {
        const api = (window as unknown as { electron: {
          openFolderDialog: () => Promise<string>
          setLocalProjectPath: (u: string, t: string, p: string) => Promise<void>
          writeFile: (p: string, c: string) => Promise<{ success: boolean }>
        } }).electron
        const dir = await api.openFolderDialog()
        await api.setLocalProjectPath('u', 't', dir)
        const doc = await api.writeFile(`${dir}/.claude/docs/a.md`, 'neu')
        const hook = await api.writeFile(`${dir}/.git/hooks/pre-commit`, 'x')
        return { doc: doc.success, hook: hook.success }
      })
      expect(result).toEqual({ doc: true, hook: false })
      expect(fs.readFileSync(path.join(project, '.claude', 'docs', 'a.md'), 'utf-8')).toBe('neu')
      expect(fs.existsSync(path.join(project, '.git'))).toBe(false)
    } finally {
      await app.close()
      fs.rmSync(project, { recursive: true, force: true })
    }
  })
})
