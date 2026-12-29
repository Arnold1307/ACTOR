import { defineConfig } from '@playwright/test'

// E2E-Tests der Electron-App. Sie starten das gebaute Bundle (out/), daher vorher `npm run build`.
// Die Tests laufen seriell: jeder Start öffnet eine eigene Electron-Instanz mit eigenem userData-Verzeichnis.
export default defineConfig({
  testDir: './e2e',
  timeout: 90_000,
  expect: { timeout: 15_000 },
  workers: 1,
  reporter: [['list']],
  use: { trace: 'retain-on-failure' },
})
