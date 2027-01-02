# Anwendungsfälle – ACTOR

ACTOR ist eine Desktop-Anwendung: Jede Kanban-Spalte ist ein KI-Agent. Die Use Cases hier fassen die Fälle aus `README.md` zusammen und ergänzen den SDLC-Bezug (Spec-Import, Handoff). Ausführlich: `.claude/docs/usecases.md`.

## Alltag im Team

### UC-1: Anmelden und Team wählen
Registrierung per E-Mail und Passwort; JWT wird lokal gespeichert; das Team wird nach dem Login automatisch gewählt.

### UC-2: Aufgaben im Sprint bearbeiten
Aufgaben entstehen nur im Backlog. Per Drag & Drop wandern sie in einen Sprint und durch die Spalten. Watcher werden automatisch oder manuell gesetzt.

### UC-3: Agenten auf einer Aufgabe ausführen
Der Agent streamt seine Antwort live (SSE). RAG-Kontext kommt aus der Dokumentenbibliothek; mit `@` lässt sich ein Dokument referenzieren. In der Spalte FINISH sind KI-Aktionen gesperrt.

### UC-4: Code erzeugen und als Pull Request einreichen
Der Coder-Agent erzeugt einen Diff (Status PENDING). Der Benutzer pusht ihn; ACTOR legt Branch und PR an (GitHub, GitLab, Bitbucket). Commit und PR nennen Spec, Aufgabe und KI-Beteiligung (`Spec-Ref`, `Task-Ref`, `Assisted-by`), damit ein Release-Nachweis die Änderung zuordnen kann.

### UC-5: Versionsverwaltung anbinden
Geführter Token-Wizard für VCS-Zugänge; Verbindungstest je Provider.

### UC-6: Externe Dienste anbinden
Persönliche API-Tokens für GitHub, GitLab, Jira und eigene Dienste; Speicherung AES-256-verschlüsselt.

### UC-7: Backlog und Sprints planen
Aufgaben mit Priorität, Velocity und Dokumentreferenz; Sprints mit Datumsbereich, Überschneidungen werden abgelehnt.

### UC-8: Dokumentenbibliothek und Wissensbasis
Dokumente auf Firmen-, Team- oder persönlicher Ebene; Upload von PDF, DOCX, TXT und MD; RAG-Indexierung für die Agenten.

### UC-9: Sprint-Abschluss mit Retro
Der Sprint-Scheduler aktiviert und schließt Sprints automatisch. Unfertige Aufgaben wandern in den nächsten Sprint oder ins Backlog; eine Retro wird erzeugt. Abgeschlossene Sprints bleiben abgeschlossen.

## Anbindung an den SDLC-Ablauf

### UC-10: Freigegebene Spec importieren
**Akteur:** Team-Lead, SpecLab als Absender.
**Ablauf:** SpecLab sendet ein `factory-spec/v1`-Paket an `POST /api/v1/work/specs/import` (oder `/teams/{teamId}/specs/import`) mit `X-Actor-Handoff-Token`. ACTOR prüft das Format, legt Aufgaben und Dokumente an und antwortet mit einer Import-Quittung.
**Ergebnis:** Aufgaben im Backlog mit Bezug zur Spec.
**Wiederholung:** Dieselbe Prüfsumme liefert die vorhandenen IDs zurück; kein doppelter Import.

### UC-11: Handoff und Befund-Rückkanal
**Akteur:** Fremdsystem mit Handoff-Token (z. B. Prüfstand-Befunde).
**Ablauf:** Agenten-Handoff über `POST /api/v1/work/agent-handoff`; Review-Feedback je Aufgabe über `POST /api/v1/work/tasks/{taskId}/review-feedback`.
**Grenze:** Der Vertrag mit dem Prüfstand-Format ist noch nicht End-to-End geprüft.

### UC-12: ADRs exportieren
Der Architect-Agent erstellt Architekturentscheidungen; sie lassen sich exportieren (seit 4. November).

## Nicht im Umfang

- Wissen aus company-brain und Skills aus company-mcp automatisch in den Agenten-Prompts (offen, siehe `TODO.md`).
- Design-Stufe und projektübergreifendes ADR-Register.
