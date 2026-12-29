# ACTOR: Engineering- und Dokumentationsleitfaden

## Produkt und Architektur

ACTOR ist eine Electron-Desktop-Anwendung für Softwareteams. Der Desktop-Client (Electron/React/TypeScript) kommuniziert über die gesicherte IPC-Grenze; das Spring-Boot-Backend stellt Domänen- und Integrationsfunktionen bereit. Die Architektur, Domänenregeln und Sicherheitsinvarianten stehen ausführlicher in [GEMINI.md](../GEMINI.md), [CLAUDE.md](../CLAUDE.md) und den kanonischen Unterlagen.

Wichtige Grenzen:

- Frontend-Domänen liegen unter `frontend/src/renderer/src/`; Backend-Domänen unter `backend/src/main/java/com/actor/`.
- Frontend-API-Aufrufe laufen über `useAppStore`; UI-Komponenten greifen nicht direkt auf API-Clients zu.
- Electron-Context-Isolation, `nodeIntegration: false`, `sandbox: true` und IPC-Tokenablage sind Sicherheitsgrenzen, keine optionalen Stilregeln.
- Backend-API-Grenzen verwenden DTOs, Autorisierung und Flyway-Migrationen gemäß den bestehenden Projektregeln.

## Dokumentationsquellen

- [Einführung](../INTRODUCTION.md) beschreibt Einstieg, Architektur, Start und Prüfung.
- [GEMINI.md](../GEMINI.md) ist der ausführliche technische Leitfaden.
- [CLAUDE.md](../CLAUDE.md) bündelt aktuelle Regeln, Projektstatus und agentenbezogene Abläufe.
- [.claude/docs/](../.claude/docs/) ist die kanonische Detaildokumentation. `.agents/docs/` ist die synchronisierte Spiegelung; nach Änderungen den vorgesehenen [Sync](../scripts/sync-agent-docs.ps1) verwenden.
- [Lokale Demo](local-demo.md) dokumentiert Testkonto, Seed-Daten und Zustand des isolierten Demo-Stacks.

## Entwicklungsablauf

1. Vor dem Ändern einer Domäne die zugehörigen Detaildokumente, Verträge und Invarianten lesen.
2. Änderungen an Backend, IPC, Frontend und Migrationen zusammenhängend nachvollziehen; keine Sicherheitsgrenze durch einen UI- oder IPC-Shortcut umgehen.
3. Dokumentationen und gegebenenfalls die Spiegelung aktualisieren. Geplante Features als solche kennzeichnen.
4. Die projektspezifischen Skills unter [`.agents/skills/`](../.agents/skills/) für Frontend, Backend, Infrastruktur und Verifikation verwenden.
5. Relevante Builds und Tests aus [Einführung](../INTRODUCTION.md) bzw. [GEMINI.md](../GEMINI.md) ausführen; Ergebnisse nicht auslassen oder als erfolgreich darstellen, wenn sie nicht gelaufen sind.

## Git-Historie und Pull Requests

Für freigegebene Historienbereinigungen gilt die lokale
[Checkliste](../.agents/skills/git-historienbereinigung/SKILL.md): Zugangsdaten zuerst
sperren oder rotieren, Referenzen und Sicherungen prüfen und GitHub-PR-Refs gesondert behandeln.
