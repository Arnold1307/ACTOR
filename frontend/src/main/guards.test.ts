import { mkdirSync, mkdtempSync, realpathSync, rmSync, symlinkSync, writeFileSync } from 'fs'
import { tmpdir } from 'os'
import { join } from 'path'
import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { isSamePage, resolveProjectPath, safeExternalUrl } from './guards'

describe('safeExternalUrl', () => {
  it.each(['https://github.com/acme/app/tree/x', 'http://gitlab.intern/a', 'mailto:a@example.org'])('erlaubt %s', (url) => {
    expect(safeExternalUrl(url)).toBe(url)
  })

  it.each(['file:///C:/Windows/System32/calc.exe', 'ms-msdt:/id', 'javascript:alert(1)', 'actor://invite/x',
    'C:\\Windows\\System32\\calc.exe', '\\\\server\\share\\a.exe', 'actor/task-1', '', null, undefined])('verweigert %s', (url) => {
    expect(safeExternalUrl(url)).toBeNull()
  })
})

describe('isSamePage', () => {
  it('erlaubt Neuladen und Hash-Routen, aber keine andere Seite', () => {
    expect(isSamePage('file:///app/index.html#/work', 'file:///app/index.html')).toBe(true)
    expect(isSamePage('https://example.org/', 'file:///app/index.html')).toBe(false)
    expect(isSamePage('file:///app/index.html.evil', 'file:///app/index.html')).toBe(false)
  })
})

describe('resolveProjectPath', () => {
  let base: string
  let project: string
  let userData: string
  const check = (path: unknown) => resolveProjectPath(path, [project], userData)

  beforeEach(() => {
    base = realpathSync.native(mkdtempSync(join(tmpdir(), 'actor-guards-')))
    project = join(base, 'projekt')
    userData = join(project, 'userData')
    mkdirSync(join(project, 'docs'), { recursive: true })
    mkdirSync(userData)
    mkdirSync(join(base, 'projekt-alt'))
    writeFileSync(join(project, 'docs', 'a.md'), 'a')
    writeFileSync(join(base, 'projekt-alt', 'geheim.txt'), 'x')
    writeFileSync(join(userData, 'config.json'), '{}')
  })
  afterEach(() => rmSync(base, { recursive: true, force: true }))

  it('erlaubt vorhandene und neue Dateien im Projekt', async () => {
    expect(await check(join(project, 'docs', 'a.md'))).toBe(join(project, 'docs', 'a.md'))
    expect(await check(join(project, 'docs', 'neu.md'))).toBe(join(project, 'docs', 'neu.md'))
    expect(await check(join(project, 'neu', 'tief', 'b.md'))).toBe(join(project, 'neu', 'tief', 'b.md'))
    expect(await check(join(project, '.github', 'b.md'))).toBe(join(project, '.github', 'b.md'))
    expect(await check(join(project, '..notizen.md'))).toBe(join(project, '..notizen.md'))
  })

  it('verweigert Nachbarordner mit gleichem Namensanfang', async () => {
    expect(await check(join(base, 'projekt-alt', 'geheim.txt'))).toBeNull()
  })

  it('verweigert den Ausbruch über ..', async () => {
    expect(await check(`${project}/docs/../../projekt-alt/geheim.txt`)).toBeNull()
  })

  it('verweigert Links aus dem Projekt heraus, auch für neue Dateien und ins Leere', async () => {
    symlinkSync(join(base, 'projekt-alt'), join(project, 'link'), 'junction')
    symlinkSync(join(base, 'fehlt'), join(project, 'leer'), 'junction')
    expect(await check(join(project, 'link', 'geheim.txt'))).toBeNull()
    expect(await check(join(project, 'link', 'neu.txt'))).toBeNull()
    expect(await check(join(project, 'link', 'neu', 'tief.txt'))).toBeNull()
    expect(await check(join(project, 'leer'))).toBeNull()
    expect(await check(join(project, 'leer', 'neu.txt'))).toBeNull()
  })

  it('verweigert die App-Daten mit dem Anmeldetoken, auch innerhalb des Projektordners', async () => {
    expect(await check(join(userData, 'config.json'))).toBeNull()
  })

  it('verweigert das Git-Verzeichnis, weil Hooks darin ausgeführt werden', async () => {
    mkdirSync(join(project, '.git', 'hooks'), { recursive: true })
    expect(await check(join(project, '.git', 'hooks', 'pre-commit'))).toBeNull()
    expect(await check(join(project, 'sub', '.GIT', 'config'))).toBeNull()
  })

  it('verweigert ungültige Angaben und fehlende Projektordner', async () => {
    expect(await check('')).toBeNull()
    expect(await check(undefined)).toBeNull()
    expect(await resolveProjectPath(join(project, 'docs', 'a.md'), [], userData)).toBeNull()
    expect(await resolveProjectPath(join(project, 'docs', 'a.md'), [join(base, 'weg')], userData)).toBeNull()
  })
})
