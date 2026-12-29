import type { Sprint } from '../shared/types'

/** Minimale Sprint-Laufzeit in Tagen — Spiegelbild der Backend-Regel in SprintService. */
export const MIN_SPRINT_DURATION_DAYS = 3

export type SprintDateErrors = {
  startDate?: string
  endDate?: string
  overlap?: string
}

type ExistingSprint = Pick<Sprint, 'name' | 'startDate' | 'endDate' | 'status'>

const DAY_MS = 86_400_000

const pad = (n: number) => String(n).padStart(2, '0')

/**
 * ISO-Datum (YYYY-MM-DD) als UTC-Millisekunden. Ueber UTC statt lokaler Zeitzone,
 * damit Vergleiche und Tages-Differenzen nicht vom Betreiber-Arbeitsplatz abhaengen.
 */
function toUtcMillis(iso: string): number {
  const [year, month, day] = iso.split('-').map(Number)
  return Date.UTC(year, month - 1, day)
}

/**
 * ISO-Datum (YYYY-MM-DD) aus lokalen Datumsbestandteilen.
 * Ueber toISOString() wuerde ein Datum kurz nach Mitternacht (UTC+) bzw. kurz vor
 * Mitternacht (UTC-) auf den falschen Tag rutschen — bei der Vorfuellung des
 * Sprint-Zeitraums ein echter Bug.
 */
export function toLocalIsoDate(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

function todayIso(): string {
  return toLocalIsoDate(new Date())
}

function fmt(iso: string): string {
  return new Date(toUtcMillis(iso)).toLocaleDateString('de-DE', { day: '2-digit', month: '2-digit' })
}

/**
 * Pruft Sprint-Daten nach denselben Regeln wie das Backend (SprintService):
 * Start nicht in der Vergangenheit, Ende nach Start, Mindestlaufzeit,
 * keine Ueberschneidung mit einem nicht abgeschlossenen Sprint.
 *
 * Die Ueberschneidungspruefung laeuft nur, wenn die Daten an sich plausibel sind —
 * sonst verdeckt ein Datumsfehler den eigentlichen Konflikt.
 */
export function validateSprintDates(
  startDate: string,
  endDate: string,
  sprints: ExistingSprint[],
  today: string = todayIso()
): SprintDateErrors {
  const errors: SprintDateErrors = {}
  if (!startDate || !endDate) return errors

  const start = toUtcMillis(startDate)
  const end = toUtcMillis(endDate)

  if (start < toUtcMillis(today)) {
    errors.startDate = 'Startdatum darf nicht in der Vergangenheit liegen'
  }
  if (end <= start) {
    errors.endDate = 'Enddatum muss nach dem Startdatum liegen'
  } else if (end - start < MIN_SPRINT_DURATION_DAYS * DAY_MS) {
    errors.endDate = `Sprint muss mindestens ${MIN_SPRINT_DURATION_DAYS} Tage dauern`
  }

  if (errors.startDate || errors.endDate) return errors

  const conflict = sprints.find(
    (s) =>
      s.status !== 'COMPLETED' &&
      toUtcMillis(s.startDate) <= end &&
      toUtcMillis(s.endDate) >= start
  )
  if (conflict) {
    errors.overlap = `Überschneidung mit Sprint "${conflict.name}" (${fmt(conflict.startDate)} – ${fmt(conflict.endDate)})`
  }

  return errors
}
