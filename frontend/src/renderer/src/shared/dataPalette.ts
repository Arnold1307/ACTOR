/**
 * Datenfarben für Diagramme, Mitglieder, Agenten und Gültigkeitsbereiche.
 * Die einzige Stelle mit festen Hex-Werten außerhalb der Tokens in index.css.
 * Komponenten importieren DATA statt Hex-Werte zu schreiben; so bleibt die Palette
 * an einer Stelle pflegbar und ein Guard (design-tokens.test.ts) findet Abweichungen.
 */
export const DATA = {
  violet: '#8b5cf6',
  blue: '#3b82f6',
  green: '#10b981',
  amber: '#f59e0b',
  red: '#ef4444',
  pink: '#ec4899',
  cyan: '#06b6d4',
  orange: '#f97316',
  indigo: '#6366f1',
  purple: '#a78bfa',
  slate: '#64748b',
  ink: '#475569',
  line: '#334155',
  blueLight: '#60a5fa',
  orangeLight: '#fb923c',
  purpleStrong: '#a855f7',
  slateLight: '#94a3b8',
  greenBright: '#22c55e',
  teal: '#14b8a6',
} as const

/** Reihenfolge für Mitglieder- und Avatarfarben (wie bisher). */
export const MEMBER_PALETTE = [DATA.violet, DATA.blue, DATA.green, DATA.amber, DATA.red, DATA.pink, DATA.cyan, DATA.orange] as const
