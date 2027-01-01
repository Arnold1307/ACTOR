# Workflow – ACTOR

Der Weg einer Aufgabe durch die Agenten-Pipeline, die Sprint-Steuerung und der Import einer Spec von außen.

## 1. Aufgabenweg durch die Agenten-Pipeline

```
REQUIREMENT_ENGINEER → ANALYST → ARCHITECT → CODER → TESTER → AI_KNOWLEDGE_BASE → DEVOPS → FINISH
```

Jede Spalte ist ein Agent. Die Aufgabe wandert per Drag & Drop in die nächste Spalte; der Agent erzeugt dort sein Ergebnis und gibt es als Kontext an den nächsten weiter.

| Spalte | Agent erzeugt | Nächster Schritt |
|---|---|---|
| REQUIREMENT_ENGINEER | User Stories, Akzeptanzkriterien | ANALYST |
| ANALYST | Machbarkeit, Risiken, Recherche | ARCHITECT |
| ARCHITECT | ADRs, API-Verträge | CODER |
| CODER | Code, Branch, Pull Request (nach Push durch den Benutzer) | TESTER |
| TESTER | Testpläne, Testfälle | AI_KNOWLEDGE_BASE |
| AI_KNOWLEDGE_BASE | Dokumentation aus dem Ergebnis | DEVOPS |
| DEVOPS | CI/CD-Konfiguration, Deployment-Plan | FINISH |
| FINISH | – | KI-Aktionen gesperrt (Backend-Guard) |

**Autonomer Durchlauf:** „Run Pipeline“ führt alle Agenten nacheinander aus; Pause, Fortsetzen und Abbruch sind möglich.

**Gate vor CODER:** Ohne Design-Freigabe oder Ergebnis des Architect-Agenten kommt keine Aufgabe nach CODER. Das gilt für Verschieben und Bearbeiten; neue Aufgaben können dort nicht beginnen.

**Gate nach CODER:** Der Coder pusht nicht selbst. Der Benutzer entscheidet nach dem Diff, ob der Branch entsteht.

## 2. Sprint-Steuerung

1. Aufgabe im Backlog anlegen (Ersteller wird Beobachter).
2. Aufgabe per Drag & Drop in einen geplanten oder aktiven Sprint ziehen.
3. Der Sprint-Scheduler aktiviert den Sprint am Startdatum (täglich 00:00).
4. Am Enddatum schließt er den Sprint: unfertige Aufgaben wandern weiter, eine Retro entsteht. Ein abgeschlossener Sprint lässt sich nicht wieder aktivieren.

## 3. Import einer Spec von außen

```
SpecLab exportiert factory-spec/v1 (Markdown, Prüfsumme)
        │  POST /api/v1/work/specs/import   (Header X-Actor-Handoff-Token)
        ▼
ACTOR prüft Format und Token ──► fehlt Token oder passt nicht: 401, Fachservice wird nicht aufgerufen
        │
        ▼
Aufgaben und Dokumente anlegen ──► Import-Quittung zurück
        │
        ▼
Gleiche Prüfsumme erneut: vorhandene IDs, kein Doppelimport
```

Teams importieren über `POST /api/v1/teams/{teamId}/specs/import`.

## 4. Befund-Rückkanal

Prüfstand-Befunde kommen über `POST /api/v1/work/tasks/{taskId}/review-feedback` (Token wie beim Import). Der Empfang ist vorhanden; der Vertrag mit dem Prüfstand-Format ist noch nicht End-to-End geprüft.

## Offen

- Wissen aus company-brain und Skills aus company-mcp fließen noch nicht in die Agenten-Prompts.
- ADR-Register und Design-Stufe vor dem Coder.
