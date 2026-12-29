import type ElectronStore from 'electron-store'

// electron-store 12 ist ESM-only. Der Main-Build ist CJS: require() liefert dort
// das Namespace-Objekt, der Konstruktor liegt unter .default (Node >= 22.12, Electron 45).
// Ohne diesen Zugriff scheitert der App-Start mit "Store is not a constructor".
// eslint-disable-next-line @typescript-eslint/no-require-imports
const Store: typeof ElectronStore = require('electron-store').default

export interface StoredUser {
  id: string
  name: string
  team?: string
  role?: string
  loginAt: string
}

interface StoreSchema {
  user: StoredUser | null
  backendUrl: string
  theme: 'dark' | 'light'
  authToken: string | null
  pendingInviteToken: string | null
  projectPaths: Record<string, string>
  notes: string
}

export const store = new Store<StoreSchema>({
  defaults: {
    user: null,
    backendUrl: 'http://localhost:8080',
    theme: 'dark',
    authToken: null,
    pendingInviteToken: null,
    projectPaths: {},
    notes: '',
  }
})

export function getUser(): StoredUser | null {
  return store.get('user')
}

export function setUser(user: StoredUser): void {
  store.set('user', user)
}

export function clearUser(): void {
  store.set('user', null)
}

export function getBackendUrl(): string {
  return store.get('backendUrl')
}

export function setBackendUrl(url: string): void {
  store.set('backendUrl', url)
}

export function getAuthToken(): string | null {
  return store.get('authToken')
}

export function setAuthToken(token: string | null): void {
  store.set('authToken', token)
}

export function getPendingInviteToken(): string | null {
  return store.get('pendingInviteToken')
}

export function setPendingInviteToken(token: string | null): void {
  store.set('pendingInviteToken', token)
}

export function getLocalProjectPath(userId: string, teamId: string): string | null {
  const paths = store.get('projectPaths') ?? {}
  return paths[`${userId}_${teamId}`] ?? null
}

export function setLocalProjectPath(userId: string, teamId: string, path: string | null): void {
  const paths = store.get('projectPaths') ?? {}
  const key = `${userId}_${teamId}`
  if (path === null) {
    delete paths[key]
  } else {
    paths[key] = path
  }
  store.set('projectPaths', paths)
}

export function getAllProjectPaths(): string[] {
  const paths = store.get('projectPaths') ?? {}
  return Object.values(paths)
}

export function getNotes(): string {
  return store.get('notes') ?? ''
}

export function setNotes(notes: string): void {
  store.set('notes', notes)
}

export function clearNotes(): void {
  store.delete('notes')
}
