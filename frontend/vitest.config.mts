import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react({ jsxImportSource: 'react' })],
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/renderer/src/test/setup.ts'],
    include: ['src/renderer/src/**/*.{test,spec}.{ts,tsx}', 'src/main/**/*.test.ts'],
    globals: true,
  },
  resolve: {
    alias: {
      '@': `${import.meta.dirname}/src/renderer/src`,
      '@renderer': `${import.meta.dirname}/src/renderer/src`,
    },
  },
})
