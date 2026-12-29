# ACTOR — Einstieg für neue Mitwirkende

ACTOR (Agentic Collaboration Tool for Organized Runtimes) verbindet ein
Team-Kanban mit Sprint- und Backlog-Verwaltung, KI-Agenten und VCS-Integration.
Das Produkt ist eine Electron-Desktop-Anwendung; Kanban-Spalten entsprechen
Arbeitsschritten wie Requirements, Analyse, Architektur, Coding und Tests.
Die FINISH-Spalte ist ein Abschlusszustand und löst keinen Agentenaufruf aus.

## Status und Funktionsumfang

Das Repository beschreibt implementierte zentrale Frontend-Workflows, ein
Spring-Backend mit DDD-Domänen sowie CI und Docker-Compose-Infrastruktur.
Funktionen umfassen Team- und Task-Verwaltung, Agenten-Pipeline, Sprint-Lifecycle,
Dokumentenbibliothek/RAG und GitHub-/GitLab-/Bitbucket-Anbindungen. Die
Roadmap führt Stabilisierungsthemen und geplante Ausbauten; die README und
[Roadmap](.agents/docs/roadmap.md) sind die aktuellen Einstiegspunkte.

## Architektur

Das React-Renderer-Fenster spricht über den sicheren Electron-Preload/IPC-Pfad
mit dem Main-Prozess und über HTTP/JSON mit dem Spring-Boot-Backend. Das Backend
greift auf PostgreSQL/pgvector zu und bindet KI- sowie VCS-Dienste an.
[Architekturdiagramm](docs/overview.svg) ·
[Detaildesign](.agents/docs/design.md) ·
[Frontend](.agents/docs/frontend.md) ·
[Backend/API](.agents/docs/api.md).

## Lokal starten

Voraussetzungen und vollständige Startbefehle stehen in der
[README-Schnellstartanleitung](README.md#schnellstart): Docker Desktop,
Java 25+, Node.js/npm und für KI-Funktionen die nötigen Provider-Zugangsdaten.
Die lokale Konfiguration basiert auf `.env.example`; echte Schlüssel gehören
nicht in versionierte Dateien. Der Dev-Seed stellt lokale Testkonten und
synthetische Aufgaben bereit; Details stehen unter [Lokale Demo](docs/local-demo.md).

![Angemeldetes ACTOR-Dashboard mit lokalem Demo-Sprint und Backlog](docs/screenshots/ui.png)

## Prüfen und weiterarbeiten

Die definierten Frontend-Skripte (`npm test`, `npm run build`) laufen aus
`frontend/`; Backend-Befehle (`mvn test`, `mvn compile -DskipTests`) aus
`backend/`. Infrastruktur- und Datenbankvoraussetzungen sowie ergänzende
Details stehen in der README und in den [Projektanweisungen](GEMINI.md).
Beginne fachlich mit [Use Cases](.agents/docs/usecases.md), danach je nach
Änderung mit [Systemdesign](.agents/docs/design.md),
[Datenbank/RAG](.agents/docs/database-rag.md) oder
[Sicherheitsmodell](.agents/docs/security.md).

## Engineering-Leitfaden und Agenten

- [Engineering- und Spezifikationsleitfaden](docs/engineering-guide.md)
- [Agent-Anweisungen](AGENTS.md)
- [Skills](.agents/skills/) und [Agents](.agents/agents/)
