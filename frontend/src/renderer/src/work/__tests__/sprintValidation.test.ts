import { describe, it, expect } from 'vitest'
import { validateSprintDates, toLocalIsoDate, MIN_SPRINT_DURATION_DAYS } from '../sprintValidation'

const TODAY = '2026-10-22'

function existing(name: string, startDate: string, endDate: string, status: 'PLANNED' | 'ACTIVE' | 'COMPLETED') {
  return { name, startDate, endDate, status }
}

describe('validateSprintDates', () => {
  it('akzeptiert einen gueltigen Zeitraum ohne bestehende Sprints', () => {
    expect(validateSprintDates('2026-10-23', '2026-11-06', [], TODAY)).toEqual({})
  })

  it('akzeptiert das heutige Datum als Start', () => {
    expect(validateSprintDates(TODAY, '2026-11-05', [], TODAY)).toEqual({})
  })

  it('lehnt ein Startdatum in der Vergangenheit ab', () => {
    const errors = validateSprintDates('2026-10-21', '2026-11-05', [], TODAY)
    expect(errors.startDate).toBe('Startdatum darf nicht in der Vergangenheit liegen')
  })

  it('lehnt ein Enddatum gleich dem Startdatum ab', () => {
    const errors = validateSprintDates('2026-10-23', '2026-10-23', [], TODAY)
    expect(errors.endDate).toBe('Enddatum muss nach dem Startdatum liegen')
  })

  it('lehnt ein Enddatum vor dem Startdatum ab', () => {
    const errors = validateSprintDates('2026-10-23', '2026-10-20', [], TODAY)
    expect(errors.endDate).toBe('Enddatum muss nach dem Startdatum liegen')
  })

  it('lehnt einen Sprint unter der Mindestlaufzeit ab', () => {
    // 23.10. bis 25.10. sind 2 Tage — eine unter der Mindestlaufzeit von 3
    const errors = validateSprintDates('2026-10-23', '2026-10-25', [], TODAY)
    expect(errors.endDate).toBe(`Sprint muss mindestens ${MIN_SPRINT_DURATION_DAYS} Tage dauern`)
  })

  it('akzeptiert genau die Mindestlaufzeit', () => {
    const errors = validateSprintDates('2026-10-23', '2026-10-26', [], TODAY)
    expect(errors).toEqual({})
  })

  it('meldet Ueberschneidung mit einem ACTIVE Sprint', () => {
    const errors = validateSprintDates(
      '2026-10-23',
      '2026-11-06',
      [existing('Sprint 3', '2026-10-28', '2026-11-12', 'ACTIVE')],
      TODAY
    )
    expect(errors.overlap).toContain('Sprint 3')
  })

  it('meldet Ueberschneidung mit einem PLANNED Sprint', () => {
    const errors = validateSprintDates(
      '2026-10-23',
      '2026-11-06',
      [existing('Sprint 4', '2026-11-01', '2026-11-15', 'PLANNED')],
      TODAY
    )
    expect(errors.overlap).toContain('Sprint 4')
  })

  it('meldet Ueberschneidung wenn sich nur die Grenzen beruehren', () => {
    const errors = validateSprintDates(
      '2026-10-23',
      '2026-11-06',
      [existing('Sprint 3', '2026-11-06', '2026-11-20', 'ACTIVE')],
      TODAY
    )
    expect(errors.overlap).toContain('Sprint 3')
  })

  it('ignoret abgeschlossene Sprints bei der Ueberschneidungspruefung', () => {
    const errors = validateSprintDates(
      '2026-10-23',
      '2026-11-06',
      [existing('Sprint 2', '2026-10-28', '2026-11-12', 'COMPLETED')],
      TODAY
    )
    expect(errors).toEqual({})
  })

  it('zeigt den Ueberschneidungszeitraum des Konflikts an', () => {
    const errors = validateSprintDates(
      '2026-10-23',
      '2026-11-06',
      [existing('Sprint 3', '2026-10-28', '2026-11-12', 'ACTIVE')],
      TODAY
    )
    expect(errors.overlap).toContain('28.10. – 12.11.')
  })

  it('ueberspringt die Ueberschneidungspruefung bei ungültigen Daten', () => {
    const errors = validateSprintDates(
      '2026-10-10',
      '2026-10-09',
      [existing('Sprint 3', '2026-10-28', '2026-11-12', 'ACTIVE')],
      TODAY
    )
    expect(errors.overlap).toBeUndefined()
  })

  it('liefert keine Fehler wenn ein Feld leer ist', () => {
    expect(validateSprintDates('', '', [], TODAY)).toEqual({})
    expect(validateSprintDates('2026-10-23', '', [], TODAY)).toEqual({})
    expect(validateSprintDates('', '2026-11-06', [], TODAY)).toEqual({})
  })
})

describe('toLocalIsoDate', () => {
  it('formatiert lokales Datum mit fuehrenden Nullen', () => {
    expect(toLocalIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05')
    expect(toLocalIsoDate(new Date(2026, 9, 22))).toBe('2026-10-22')
  })

  it('nutzt die lokale Zeitzone statt UTC', () => {
    // 23:30 lokal am 22.10. — in UTC waere das schon der 23.10.
    const lateEvening = new Date(2026, 9, 22, 23, 30)
    expect(toLocalIsoDate(lateEvening)).toBe('2026-10-22')
  })
})
