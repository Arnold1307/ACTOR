import { X } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'

type Help = { title: string; description: string; steps: string[] }

const pages: Array<{ matches: (path: string) => boolean; help: Help }> = [
  { matches: (p) => p === '/setup-required', help: { title: 'Systemvoraussetzungen', description: 'Diese Ansicht zeigt, welche lokalen Werkzeuge ACTOR zum Starten benötigt.', steps: ['Installiere die als fehlend markierten Werkzeuge und prüfe, ob sie im Systempfad erreichbar sind.', 'Starte die Prüfung erneut, wenn du die Installation abgeschlossen hast.'] } },
  { matches: (p) => p === '/first-run', help: { title: 'Ersteinrichtung', description: 'Bei der Ersteinrichtung wird das erste Administratorkonto für diese ACTOR-Instanz angelegt.', steps: ['Verwende ein sicheres Passwort und notiere die Zugangsdaten an einem geschützten Ort.', 'Melde dich anschließend mit diesem Konto an und richte dein Team ein.'] } },
  { matches: (p) => p === '/login', help: { title: 'Anmelden', description: 'Melde dich an einer bestehenden ACTOR-Instanz an.', steps: ['Prüfe die Backend-Adresse in den Einstellungen, falls keine Verbindung hergestellt werden kann.', 'Bei einer Einladung kannst du den Einladungslink verwenden, um dem Team beizutreten.'] } },
  { matches: (p) => p === '/onboarding', help: { title: 'Team einrichten', description: 'Hier erstellst du ein Team, damit du in ACTOR mit Aufgaben und Sprints arbeiten kannst.', steps: ['Gib dem Team einen verständlichen Namen und lade die passenden Personen ein.', 'Nach dem Erstellen gelangst du zur Arbeitsübersicht.'] } },
  { matches: (p) => p === '/accept-invitation', help: { title: 'Einladung annehmen', description: 'Mit dieser Einladung kannst du einem ACTOR-Team beitreten.', steps: ['Prüfe den Teamnamen und dein Benutzerkonto, bevor du fortfährst.', 'Wenn der Link abgelaufen ist, bitte eine Team-Administratorin oder einen Team-Administrator um eine neue Einladung.'] } },
  { matches: (p) => p === '/dashboard', help: { title: 'Dashboard', description: 'Die Übersicht zeigt deinen Arbeitsstand, deinen aktiven Sprint sowie wichtige Team-Aktivitäten.', steps: ['Öffne eine Karte, um direkt in den zugehörigen Bereich zu wechseln.', '„Meine Tasks“ zeigt nur Aufgaben, die dir zugewiesen sind und noch nicht erledigt sind.'] } },
  { matches: (p) => p === '/sprint' || /^\/sprints\//.test(p), help: { title: 'Sprint', description: 'Im Sprint organisierst du die laufende Arbeit über die Kanban-Phasen.', steps: ['Verschiebe Tasks zwischen den Phasen; die Karten aktualisieren ihren Status.', 'Öffne eine Task, um Verantwortliche, Anforderungen, Ergebnisse und den Verlauf einzusehen.'] } },
  { matches: (p) => p === '/backlog', help: { title: 'Backlog', description: 'Im Backlog planst du künftige Arbeit und ordnest Tasks Sprints zu.', steps: ['Filtere nach Priorität oder erstelle neue Tasks und Sprints.', 'Ziehe Tasks in die gewünschte Sprint-Zone, um sie zu terminieren.'] } },
  { matches: (p) => /^\/tasks\//.test(p), help: { title: 'Taskdetails', description: 'Hier bearbeitest du eine einzelne Aufgabe und verfolgst ihren Fortschritt durch die Agenten-Pipeline.', steps: ['Prüfe Anforderungen, Verantwortliche und Status, bevor du einen Lauf startest.', 'Bewerte erzeugte Ergebnisse und prüfe Code- oder Dokumentänderungen vor der Übernahme.'] } },
  { matches: (p) => p === '/harnesses', help: { title: 'Harness Hub', description: 'Der Harness Hub verwaltet die Laufumgebungen, die Agenten für Aufgaben verwenden.', steps: ['Verbinde oder aktiviere einen Harness, bevor du ihn in einer Task nutzt.', 'Prüfe Verfügbarkeit und Konfiguration, wenn ein Agentenlauf nicht startet.'] } },
  { matches: (p) => p === '/connectivity', help: { title: 'Verbindungen', description: 'Hier richtest du externe Systeme wie Versionskontrolle und MCP-Dienste ein.', steps: ['Füge nur die Zugangsdaten hinzu, die für dein Team benötigt werden.', 'Nach einer Änderung kannst du die Verbindung testen, bevor du sie in Workflows verwendest.'] } },
  { matches: (p) => p.startsWith('/documentation'), help: { title: 'Dokumentation', description: 'Die Dokumentationsbibliothek sammelt Teamwissen als strukturierte Dateien.', steps: ['Wähle ein Dokument aus dem Dateibaum oder lege eine neue Datei an.', 'Änderungen werden im Editor gespeichert; vergleiche Titel und Pfad vor dem Speichern.'] } },
  { matches: (p) => p === '/messages', help: { title: 'Nachrichten', description: 'Nachrichten bündelt direkte und teambezogene Kommunikation.', steps: ['Wähle links eine Unterhaltung aus und sende dort eine Antwort.', 'Ungelesene Unterhaltungen bleiben sichtbar, bis du sie öffnest.'] } },
  { matches: (p) => p === '/team', help: { title: 'Team', description: 'Diese Ansicht zeigt Mitglieder und die Arbeitskonfiguration deines aktuellen Teams.', steps: ['Prüfe Rollen und Teamzugehörigkeit, bevor du Arbeitsabläufe änderst.', 'Wechsle über die Team-Auswahl unten links zu einem anderen Arbeitsbereich.'] } },
  { matches: (p) => p === '/personal-details', help: { title: 'Mein Profil', description: 'Hier pflegst du deine persönlichen Angaben und Abwesenheiten.', steps: ['Ändere nur Angaben, die für das Team sichtbar sein sollen.', 'Speichere Änderungen, bevor du die Ansicht verlässt.'] } },
  { matches: (p) => p === '/admin-teams', help: { title: 'Teams verwalten', description: 'Als Administrator legst du Teams an und steuerst ihre organisatorische Struktur.', steps: ['Ordne neue Benutzer zunächst dem passenden Team zu.', 'Prüfe bestehende Teams vor Umbenennungen oder Löschungen auf aktive Arbeit.'] } },
  { matches: (p) => p === '/admin-agents', help: { title: 'Agenten verwalten', description: 'Hier konfigurierst du die Agententypen, die Tasks im Team ausführen können.', steps: ['Aktiviere nur Agenten, deren Verbindung und Rollenbeschreibung korrekt sind.', 'Änderungen wirken sich auf nachfolgende Agentenläufe aus.'] } },
  { matches: (p) => p === '/admin-users', help: { title: 'Benutzer verwalten', description: 'Verwalte Zugänge, Rollen und Teamzuordnungen der ACTOR-Benutzer.', steps: ['Vergib administrative Rechte nur an ausdrücklich autorisierte Personen.', 'Prüfe den Status eines eingeladenen Benutzers, wenn dieser sich nicht anmelden kann.'] } },
  { matches: (p) => p === '/admin-audit', help: { title: 'Audit Log', description: 'Das Audit Log macht administrative und sicherheitsrelevante Änderungen nachvollziehbar.', steps: ['Filtere nach Zeitraum oder Person, um einen Vorgang einzugrenzen.', 'Verwende die Einträge zur Nachvollziehbarkeit; Änderungen werden hier nicht rückgängig gemacht.'] } },
  { matches: (p) => p === '/settings', help: { title: 'Einstellungen', description: 'In den Einstellungen konfigurierst du ACTOR und die Anbindung an den Backend-Dienst.', steps: ['Ändere die Backend-Adresse nur, wenn du den gewünschten Endpunkt kennst.', 'Teste die Verbindung nach einer Änderung.'] } },
  { matches: (p) => p === '/info', help: { title: 'Info', description: 'Diese Seite erklärt ACTOR, die Systemumgebung und den aktuellen Versionsstand.', steps: ['Nutze die Versionsangaben bei Support- oder Fehleranfragen.', 'Systemdiagnosen helfen dabei, Installationsprobleme einzugrenzen.'] } },
  { matches: (p) => /^\/agents\//.test(p), help: { title: 'Agentendetails', description: 'Hier siehst du Konfiguration, Status und Ergebnisse eines konkreten Agenten.', steps: ['Prüfe zuerst den Laufstatus und anschließend die Ausgabe des Agenten.', 'Bei Fehlern beginnt die Diagnose mit den Laufdetails und der gewählten Integration.'] } },
]

export function helpForPath(path: string): Help {
  return pages.find((page) => page.matches(path))?.help ?? {
    title: 'ACTOR-Hilfe',
    description: 'Diese Ansicht unterstützt dich bei der Planung, Ausführung und Nachvollziehbarkeit teamübergreifender Arbeit.',
    steps: ['Nutze die Navigation links, um zwischen Arbeitsbereichen zu wechseln.', 'Öffne Aufgaben oder Einträge, um Details und verfügbare Aktionen anzuzeigen.'],
  }
}

export default function PageHelp() {
  const { pathname } = useLocation()
  return <PageHelpControl pathname={pathname} />
}

export function PageHelpControl({ pathname, standalone = false }: { pathname: string; standalone?: boolean }) {
  const [open, setOpen] = useState(false)
  const triggerRef = useRef<HTMLButtonElement>(null)
  const panelRef = useRef<HTMLDivElement>(null)
  const closeRef = useRef<HTMLButtonElement>(null)
  const titleId = useId()
  const descriptionId = useId()
  const help = helpForPath(pathname)

  useEffect(() => { setOpen(false) }, [pathname])
  useEffect(() => {
    if (!open) return
    const previous = document.activeElement as HTMLElement | null
    closeRef.current?.focus()
    function onKeyDown(event: KeyboardEvent) {
      if (event.key === 'Escape') { event.preventDefault(); setOpen(false); return }
      if (event.key !== 'Tab') return
      const focusable = panelRef.current?.querySelectorAll<HTMLElement>('button, [href], input, select, textarea, [tabindex]:not([tabindex="-1"])')
      if (!focusable?.length) return
      const first = focusable[0]
      const last = focusable[focusable.length - 1]
      if (event.shiftKey && document.activeElement === first) { event.preventDefault(); last.focus() }
      if (!event.shiftKey && document.activeElement === last) { event.preventDefault(); first.focus() }
    }
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('keydown', onKeyDown)
      previous?.focus()
    }
  }, [open])

  return <>
    <button ref={triggerRef} type="button" className={standalone ? 'fixed right-4 top-4 z-[60] flex h-11 min-w-11 items-center justify-center rounded-lg border border-border bg-bg-surface text-fg-muted shadow-md transition-colors hover:bg-bg-elevated hover:text-fg' : 'flex h-11 w-11 items-center justify-center text-fg-muted transition-colors hover:bg-bg-elevated hover:text-fg'} onClick={() => setOpen(true)} aria-label={`Hilfe zu ${help.title}`} aria-haspopup="dialog" aria-expanded={open}>
      <span aria-hidden="true" className="text-base font-bold">?</span>
    </button>
    {open && <div className="fixed inset-0 z-[100] grid place-items-center bg-bg-base/80 p-5" onMouseDown={(event) => { if (event.target === event.currentTarget) setOpen(false) }}>
      <div ref={panelRef} role="dialog" aria-modal="true" aria-labelledby={titleId} aria-describedby={descriptionId} className="w-full max-w-lg rounded-xl border border-border bg-bg-surface p-6 shadow-2xl">
        <div className="flex items-start justify-between gap-4">
          <div><p className="text-xs font-semibold tracking-widest text-fg-muted">SEITENHILFE</p><h2 id={titleId} className="mt-1 text-xl font-bold text-fg">{help.title}</h2></div>
          <button ref={closeRef} type="button" onClick={() => setOpen(false)} aria-label="Hilfe schließen" className="flex min-h-11 min-w-11 items-center justify-center rounded-lg text-fg-muted hover:bg-bg-hover hover:text-fg"><X size={18} aria-hidden="true" /><span className="sr-only">Schließen</span></button>
        </div>
        <p id={descriptionId} className="mt-4 text-sm leading-6 text-fg-soft">{help.description}</p>
        <ul className="mt-4 list-disc space-y-2 pl-5 text-sm leading-6 text-fg-soft">{help.steps.map((step) => <li key={step}>{step}</li>)}</ul>
        <button type="button" onClick={() => setOpen(false)} className="mt-6 min-h-11 rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-white hover:bg-accent-hover">Schließen</button>
      </div>
    </div>}
  </>
}
