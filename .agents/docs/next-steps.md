# Next Steps — Roadmap & Offene Punkte

Stand: 2026-05-22. Backend & Frontend Phase 6 + Sprint 2.1 abgeschlossen — VcsTokenWizard, FeatureSummaryBlock, CreatePRDialog, PipelineProgress, NotificationBell, Sprint-Burndown, Team-Switcher, PDF-Preview frontendseitig; alpine Dockerfile, ClamAvService, JWT-Blocklist-Expiry, Rate-Limiting, JSON-Logging, optionale Docling-/ClamAV-Profile backendseitig. Vollständige Liste siehe Kurzübersicht. Diese Datei wurde am 2026-05-22 mit dem CLAUDE.md-Status abgeglichen.

---

## Kurzübersicht — Was ist fertig

| Bereich | Status |
|---|---|
| Auth (Register, Login, Logout, JWT) | ✅ Fertig |
| Team-Verwaltung (CRUD, Members, Roles) | ✅ Fertig |
| Admin-Panel (User-/Team-Verwaltung) | ✅ Fertig |
| Einladungssystem (E-Mail, Accept-Link) | ✅ Fertig |
| Sprint-Management (Create, Active, Complete, Planning) | ✅ Fertig |
| Backlog (Tasks, Priorisierung) | ✅ Fertig |
| Kanban-Board (Drag & Drop, Spalten) | ✅ Fertig |
| Task-Detail (Kommentare, Assignee, Agent, Coder) | ✅ Fertig |
| Agent @-Mention (Dokument-Referenz im Agenten-Input) | ✅ Fertig |
| Agent-Streaming SSE — TicketDetail (Popup) | ✅ Fertig |
| Agent-Streaming SSE — TaskDetail (Vollseite) | ✅ Fertig (2026-04-29) |
| Task-Detail Konsistenz (Popup = Vollseite) | ✅ Fertig (2026-04-29) |
| FINISH-Spalte (Abschluss-Kolonne) | ✅ Fertig (2026-04-29) |
| FINISH-Guard Backend (kein Agent für abgeschl. Tasks) | ✅ Fertig (2026-04-29) |
| FINISH-Tasks im Dashboard ausblenden | ✅ Fertig (2026-04-29) |
| Kein Task-Erstellen im aktiven Sprint (Kanban) | ✅ Fertig (2026-04-29) |
| Auto-Watcher beim Task-Erstellen | ✅ Fertig (2026-04-29) |
| Velocity-Picker in TaskDetail | ✅ Fertig (2026-04-29) |
| „Mir zuweisen"-Button in TaskDetail | ✅ Fertig (2026-04-29) |
| Spalten-spezifischer Agent-Header (Farbe + Label) | ✅ Fertig (2026-04-29) |
| Sprint Auto-Aktivierung (Scheduler, kein Button) | ✅ Fertig (2026-04-29) |
| Keine überlappenden Sprints (Overlap-Validierung) | ✅ Fertig (2026-04-29) |
| Kein Drag in COMPLETED Sprints | ✅ Fertig (2026-04-29) |
| Auto-Carry-Over offener Tasks bei Sprint-Ablauf | ✅ Fertig (2026-04-29) |
| Velocity-Kreis auf TicketCard | ✅ Fertig (2026-04-29) |
| Gesamt-Story-Points in Sprint-Übersicht | ✅ Fertig (2026-04-29) |
| Agent-System (LLM-Rollen, RAG, Message-Flow) | ✅ Fertig |
| Coder-Agent (Zwei-Schritt: CODE_DIFF generieren → manuell pushen) | ✅ Fertig |
| Agent Result Blocks (TEXT/CODE_DIFF/DOC_CHANGES/PR_STATUS) | ✅ Fertig (2026-04-29) |
| AgentResultBlock-Komponente (TaskDetail + TicketDetail) | ✅ Fertig (2026-04-29) |
| CodeDiffResult (Datei-Diff + Push-Dialog) | ✅ Fertig (2026-04-29) |
| DocChangesResult (Lokal anwenden + Branch-Push) | ✅ Fertig (2026-04-29) |
| DevOpsResult (PR-Status + Pipeline-Badge + Links) | ✅ Fertig (2026-04-29) |
| GitFileDiff-Komponente (klappbar, ADDED/MODIFIED/DELETED) | ✅ Fertig (2026-04-29) |
| DevOps-Scheduler (PR-Status-Polling, Auto-FINISH bei Merge) | ✅ Fertig (2026-04-29) |
| AgentNotifications (proaktiv, mark-read, unread-count) | ✅ Fertig (2026-04-29) |
| Agent-Chat (Direktnachrichten mit Agent, @Doc/@Task-Mention, SSE-Streaming) | ✅ Fertig (2026-04-29) |
| IPC: openExternal, readFile, writeFile | ✅ Fertig (2026-04-29) |
| VCS-Connections (GitHub, GitLab) | ✅ Fertig |
| MCP-Connections | ✅ Fertig |
| Team-Chat (Messages, Unread) | ✅ Fertig |
| DocLib (Scope-Tabs, Text/File, Search, Permissions) | ✅ Fertig |
| Documentation (Obsidian-Editor, DocFileTree, Wiki-Links) | ✅ Fertig |
| RAG (pgvector Embeddings, Chunk-Indexing) | ✅ Fertig |
| File-Upload (PDF, TXT, MD, DOC, DOCX, 20 MB) | ✅ Fertig |
| LLM-Settings (Admin: API-Key, Model, Base-URL) | ✅ Fertig |
| Avatar-Upload (User + Team Logo) | ✅ Fertig |
| Flyway Migrations V1–V8 | ✅ Fertig |
| VCS: listBranches (GET /vcs/{id}/branches) | ✅ Fertig (2026-05-22) |
| VCS: VcsTokenWizard (4-Step PAT Setup) | ✅ Fertig (2026-05-22) |
| FeatureSummaryService (LLM Plain-English Summary) | ✅ Fertig (2026-05-22) |
| FeatureSummaryBlock (UI für Review-Stage) | ✅ Fertig (2026-05-22) |
| CreatePRDialog (PR-Modal mit Branch-Dropdown) | ✅ Fertig (2026-05-22) |
| NotificationBell (Sidebar, unread-count, 30s-Polling) | ✅ Fertig (2026-05-22) |
| Sprint-Burndown + Column-Distribution Charts (SprintDetail) | ✅ Fertig (2026-05-22) |
| Autonomous Pipeline (PipelineService + SSE + PipelineProgress) | ✅ Fertig (2026-05-22) |
| Team-Switcher + PDF-Preview | ✅ Fertig (2026-05-22) |
| Backend Dockerfile (alpine, multi-stage) | ✅ Fertig (2026-05-22) |
| JSON Structured Logging (logback-spring.xml, prod-Profil) | ✅ Fertig (2026-05-22) |
| JWT-Blocklist mit Expiry-Cleanup | ✅ Fertig (2026-05-22) |
| Rate-Limiting auf Agent-Endpoints (RateLimitInterceptor) | ✅ Fertig (2026-05-22) |
| ClamAV-Integration (ClamAvService, optional via docker profile) | ✅ Fertig (2026-05-22) |
| Docling optional via docker profile | ✅ Fertig (2026-05-22) |
| GitHub Actions CI (Backend build+test + Docker build + FE type-check) | ✅ Fertig (2026-05-22) |
| Markdown-Rendering in DocDetail (react-markdown + remark-gfm) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |
| CORS-Härtung auf `app://.` + `http://localhost:*` (SecurityConfig) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |
| DocFileTree TEAM-Guard (canCreate-Prop, Admin-Check) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |
| Axios Retry-Logik mit Exponential Backoff (1s/2s/4s) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |
| GitLabClient.getPullRequestInfo() (MR-Status + Pipeline) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |
| PDF-Preview im DocDetail (iframe) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |
| Docker-Healthcheck im docker-compose (Backend → /api/v1/health/ping) | ✅ Fertig (vor 2026-05-22, in Reconciliation entdeckt) |

---

## Nächste Feature-Prioritäten

### P1 — Stabilität & UX (sofort)

- _Alle ursprünglichen P1-Punkte (Markdown-Rendering in DocDetail, CORS-Härtung, DocFileTree TEAM-Guard, Retry-Logik) sind erledigt — siehe Kurzübersicht. KI-1, KI-2, KI-4 und KI-8 sind in `others.md` als Closed markiert._

### P2 — Fehlende Features

- **AgentNotification mark-read im Chat**: Agent-Chat zeigt Notifications, aber mark-read wird im Chat nicht getriggert — `POST /agent-notifications/mark-read` beim Öffnen des Chats aufrufen oder beim Anzeigen einer Notification
- **DocLib v2 — Editor-Integration**: Obsidian-Editor auch im DocLib-Card-Detail öffnen (statt separater Route), Wiki-Link-Autocomplete im Inline-Editor
- **Real-time Notifications**: WebSocket/SSE für neue Messages und Task-Kommentare (Notification-Bell ist aktuell 30s-Polling)
- **Backlog-Filter**: Nach Priorität, Assignee, Column filtern
- **Watcher-Benachrichtigung**: Push-Notification bei neuen Kommentaren auf beobachteten Tasks
- **Sprint-Abschluss-Metriken**: FINISH-Tasks als „Done" in Retrospektive-Dokument zählen (statt nur DEVOPS)

### P3 — Infrastruktur

- _Alle ursprünglichen P3-Punkte (Backend-Dockerfile, JSON-Logging, JWT-Blocklist-TTL, Rate-Limiting, Health-Endpoint Docker-Healthcheck) sind erledigt — siehe Kurzübersicht._

### P4 — Langfristig

- **Mobile / Web-Version**: Electron-Frontend als Web-App (ohne IPC-Layer)
- **Multi-Team-Support**: User in mehreren Teams gleichzeitig (JWT enthält bereits alle Team-IDs)
- _Docling- und ClamAV-Integration sind als optionale docker-Profile bereits implementiert — Aktivierung ist eine Deploy-Entscheidung, kein Build-Punkt mehr._
- _PDF-Preview im DocDetail (iframe) ist bereits implementiert — siehe Kurzübersicht._

---

## Technische Schulden

| Schuld | Datei(en) | Aufwand |
|---|---|---|
| Sprint-Datums-Validierung nur Backend-seitig | `Sprint.tsx`, `SprintPlanning.tsx` | Klein |

---

## Referenz-Dateien

| Frage | Datei |
|---|---|
| REST-Kontrakte | `api.md` |
| DB-Schema & Migrationen | `database-rag.md` |
| Domain-Entitäten | `domain-model.md` |
| LLM-/Agent-Flows | `agent-flows.md` |
| Frontend-Architektur | `frontend.md` |
| Bekannte Bugs | `others.md` |
| Admin-Setup & Onboarding | `admin-onboarding.md` |
| DocLib v2 Architektur | `doclib-v2-architecture.md` |
