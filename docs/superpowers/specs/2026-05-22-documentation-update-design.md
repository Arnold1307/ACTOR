# Design: Dokumentations-Update — README, CHANGELOG, .claude/docs

**Datum:** 2026-05-22  
**Sprache:** Deutsch  
**Scope:** README.md (neu), CHANGELOG.md (neu), alle .claude/docs/*.md (aktualisieren)

---

## Ziel

Vollständige Dokumentation des ACTOR-Projekts auf Stand 2026-05-22 bringen. Neue Features seit 2026-04-29 (VcsTokenWizard, FeatureSummaryService, FeatureSummaryBlock, CreatePRDialog, listBranches) einarbeiten. Fehlende Root-Dokumente README.md und CHANGELOG.md erstellen.

---

## README.md (neu, Deutsch)

Sections in dieser Reihenfolge:
1. Projekt-Header (Titel + Kurzbeschreibung)
2. Was ist ACTOR? (1 Absatz)
3. Kern-Features (8 Bullets mit Subpoints)
4. Tech-Stack-Tabelle
5. Architekturdiagramm (ASCII aus overview.md)
6. Voraussetzungen (Docker, Java 21, Node 20, Claude API Key)
7. Schnellstart (4 Schritte: clone → .env → docker compose → npm run dev)
8. Entwicklung (Backend-Befehle, Frontend-Befehle)
9. Projektstruktur (Verzeichnisbaum)
10. Weiterführende Dokumentation (Links zu .claude/docs/)

---

## CHANGELOG.md (neu, Deutsch, Keep a Changelog)

Format: https://keepachangelog.com — Gruppen: Hinzugefügt / Geändert / Behoben / Entfernt

Versionen (neueste zuerst):
- `[Unveröffentlicht]` — Sprint 3+ (MCP Tool Use, WebSocket, Agent Memory)
- `[0.7.0] — 2026-05` — PO-Friendly VCS: VcsTokenWizard, FeatureSummaryService/Block, CreatePRDialog, listBranches
- `[0.6.0] — 2026-04` — Infrastruktur: Dockerfile, JWT-Blocklist, Rate-Limiting, ClamAV, Team-Switcher, Docling
- `[0.5.0] — 2026-04` — Non-Technical UX: Health-Dashboard, Agent-Toggle, Playbooks
- `[0.4.0] — 2026-04` — Sprint 2: Autonome Pipeline, Burndown-Chart, Notification Bell
- `[0.3.0] — 2026-04` — Sprint 1: Sicherheits-Fixes, Admin-UI, GitLab-Fix
- `[0.2.0] — 2026-04` — Agent Result Blocks, Coder Agent, Agent Chat, Agent-Notifications
- `[0.1.0] — 2026-04` — Initiales System: Kanban, Auth, RAG, DocLib, Sprint-Management

---

## .claude/docs/ Updates

| Datei | Änderung |
|---|---|
| `overview.md` | Status-Tabelle auf 2026-05-22 setzen; neue Features (VcsTokenWizard, FeatureSummaryService, FeatureSummaryBlock, CreatePRDialog) in Core Features ergänzen |
| `tasks.md` | Neue erledigte Items aus recent commits (0.7.0-Features) als [x] eintragen |
| `next-steps.md` | Datum aktualisieren, erledigte P2-Punkte abchecken |
| `roadmap.md` | Datum + ggf. neue Phasen-Fortschritte aktualisieren |
| `frontend.md` | Neue Komponenten (VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog) in Komponentenliste ergänzen |
| `api.md` | `GET /vcs/{id}/branches` + `GET /tasks/{id}/feature-summary` Endpunkte ergänzen |
| `CLAUDE.md` (root + .claude/) | Status-Tabellen auf aktuellen Stand bringen |

---

## Constraints

- Keine Codeänderungen — nur Markdown-Dateien
- Deutsch durchgehend
- Keine Emojis
- CHANGELOG-Einträge basieren auf git log + tasks.md — keine erfundenen Details
