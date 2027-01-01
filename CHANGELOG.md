# Changelog

Alle wesentlichen Änderungen an diesem Projekt werden in dieser Datei dokumentiert.

Das Format basiert auf [Keep a Changelog](https://keepachangelog.com/de/1.0.0/).

---

## [Unveröffentlicht]

### Geändert
- Lizenz: „Alle Rechte vorbehalten“ statt MIT. Bereits unter MIT veröffentlichte Stände bleiben nach MIT nutzbar.

### Behoben
- Sicherheit: Eine Einladung an eine Adresse mit bestehendem Konto verlangt dessen Passwort. Bisher meldete der Link allein in diesem Konto an. Test: `InvitationAcceptIntegrationTest`.
- Sicherheit: Die Design-Freigabe gilt auch beim Anlegen und Ändern einer Task, nicht nur beim Verschieben nach CODER. Test: `TaskAccessIntegrationTest`.
- Abgeschlossene Sprints lassen sich nicht mehr aktivieren oder erneut abschließen. Test: `SprintServiceTest`.
- Anmeldung in der gebauten Desktop-App: Die Oberfläche lädt jetzt unter `app://.` statt `file://`. Bisher lehnte die CORS-Regel des Backends jeden Aufruf der gebauten App mit 403 ab; nur `npm run dev` funktionierte. Test: `electron.spec.ts` mit laufendem Backend.
- Healthcheck im Backend-Image nutzt `wget` und `/api/v1/health/ping`; `curl` fehlt im Image.
- Tests laufen in einem frischen Klon ohne Zugang zu weiteren Repos. Die Vertragstests mit den Fixtures aus `sdlc-contracts` tragen `@Tag("contracts")` und laufen mit `-Pcontracts`, in der CI sobald `CONTRACTS_DEPLOY_KEY` gesetzt ist.
- README: Startanleitung ohne nicht vorhandenen Maven-Wrapper und mit Laden der `.env`.
- Sicherheit: Agenten-Ergebnisse gehen nie direkt auf den Standard-Branch. `PushBranch` weist `main`, `master`, den eingetragenen und den beim Anbieter gelesenen Standard-Branch sowie mehrdeutige Namen ab; der Dialog zeigt den Grund. Gilt für Code, Docs und den automatischen Docs-Push. Tests: `PushBranchTest`, `PushTargetTest`, `VcsPushTest`.
- Sicherheit: Dateizugriff der App nur noch innerhalb des Projektordners. Nachbarordner mit gleichem Namensanfang, Links nach außen und die App-Daten mit dem Anmeldetoken sind gesperrt, und als Projektordner zählt nur ein im Dialog gewählter Ordner. Test: `guards.test.ts`.
- Sicherheit: Externe Links öffnen nur mit `http`, `https` oder `mailto`; das App-Fenster lädt keine fremden Seiten. Test: `guards.test.ts`.
- „Lokal anwenden“ schreibt Dokumentänderungen in den gewählten Projektordner und legt fehlende Ordner an. Bisher suchte die App die Dateien in ihrem eigenen Startordner und scheiterte. Schreiben nach `.git` ist gesperrt. Tests: `DocChangesResult.test.tsx`, `guards.test.ts`.
- „Branch öffnen“ bei gepushten Docs öffnet den Branch. Bisher wurde der Name statt der Adresse übergeben.
- Build-Abhängigkeiten ohne bekannte Lücken: `tar` 8, `node-gyp` 13, `plist` 5, `minimatch` 11 und `semver` 7.8.6 per `overrides`. `electron-builder` 26 verlangt noch die alten Versionen; mit Version 27 können die Einträge entfallen.
- Sicherheit: Jeder VCS-Aufruf bekommt einen eigenen Client mit eigenem Zugriffstoken (`withToken`). Bisher lag das Token im gemeinsam genutzten Spring-Bean; bei gleichzeitigen Anfragen konnte ein Aufruf das Token einer anderen Verbindung verwenden. Test: `VcsClientFactoryTest`.
- GitHub: Abgelehnte Push-Schritte nennen Schritt, HTTP-Status und Grund. Scheitert das Anlegen eines Pull oder Merge Requests, steht der Grund im Aufgabenkommentar. Test: `VcsPushTest`.
- PR-Status: Geschlossene Pull Requests werden erkannt, eine fehlgeschlagene Pipeline wird einmal gemeldet, und vor dem Pipeline-Ende gemergte Aufgaben werden weiter abgefragt. Test: `DevOpsSchedulerTest`.
- Priorität „High“ ist im hellen Design lesbar. Sie stand in Orange auf Braun, einem Rest des dunklen Designs.
- GitLab: Vorhandene Dateien werden mit `update` statt `create` übertragen. GitLab lehnte bisher jeden Push ab, der eine bestehende Datei änderte.
- Pull und Merge Requests zielen auf den Standard-Branch der VCS-Verbindung statt fest auf `main`.
- Nach einer fehlgeschlagenen PR-Erstellung lässt sich der Schritt wiederholen.

### Hinzugefügt
- Rückverfolgbare Agenten-Commits: Die Commit-Nachricht nennt die Aufgabe statt `actor: generated code` und trägt `Spec-Ref` (freigegebene Spec, auch für Teilaufgaben), `Task-Ref` und `Assisted-by: ACTOR (<Modell>)`; ohne bekanntes Modell steht nur `ACTOR`. Dieselben Zeilen stehen am Ende der PR-Beschreibung. Wurde das Spec-Dokument nach dem Import geändert, entfällt `Spec-Ref`. Tests: `ChangeMessageTest`, `PushCodeServiceTest`, `GitLabClientPushTest`.
- Transaktionale Outbox für ACTOR-Ereignisse (WS-25 T4 / AK-1): `SdlcEventOutbox` reiht `task.created`, `task.done`, `review.feedback` und `merge.approved` in der Transaktion der fachlichen Änderung ein (Migration V9 `sdlc_event_outbox`). Das Relay (`@Scheduled`) sendet mit fester `event_id` und `X-SDLC-Event-Id`; 503/Netzfehler → Backoff, nach 5 Versuchen FAILED; 4xx außer 429 → REJECTED. Die Health-Anzeige zählt REJECTED/FAILED als nicht zugestellt. Test: `SdlcEventOutboxTest` (4, Testcontainers).
- Health-Anzeige `sdlcEvents` und Zähler nicht zugestellter Ereignisse (WS-25 T8 / AK-4): Ohne `COMPANY_MCP_EVENTS_URL`, `COMPANY_MCP_SERVICE_TOKEN` oder `COMPANY_MCP_TENANT_ID` meldet `sdlcEvents` DOWN mit den Namen der fehlenden Einstellungen; die Readiness-Probe bleibt UP. Der Zähler `undelivered` zählt jedes Ereignis, das nicht gesendet wurde. Test: `SdlcEventHealthIndicatorTest` (2).
- Schematest der Ereignis-Sender (`SdlcEventSchemaContractTest`, WS-25 T6 / AK-3): Die Umschläge von `task.created`, `task.done`, `review.feedback` und `merge.approved` werden gegen `sdlc-event-v1` und die Payload-Schemas aus dem vendored sdlc-contracts 2.2.0 geprüft. Test-Abhängigkeit `com.networknt:json-schema-validator` 2.0.8 (Jackson-2-Linie).
- Vendored Maven-Repo `backend/libs/maven-repo` für `de.sdlc:sdlc-contracts` 2.2.0 (Jar, Pom und SHA1 Prüfsummen, gebaut aus Tag `v2.2.0`), in `backend/pom.xml` als Repository über `${project.baseUri}libs/maven-repo` eingebunden. Image-Build, CI und frische Klone bauen damit ohne jeden Zugang zum privaten Quell-Repo. Provenienz: `backend/libs/README.md`.
- `scripts/vendor-contracts.ps1`: spielt das Vertragspaket nach einem Versionswechsel neu ein (baut den Tag, legt Jar und Pom ab, schreibt SHA1, räumt alte Versionen weg).
- CI-Prüfung auf das vendored Vertragspaket: `.github/scripts/check-contracts-vendored.sh` (gepinnte Version, SHA1, enthaltene Schemata), eingebunden als Schritt „Check vendored contracts artifact“ in `.github/workflows/ci.yml`.
- CI-Zugang zu `Arnold1307/sdlc-contracts` über einen Read-Only-Deploy-Key (Secret `CONTRACTS_DEPLOY_KEY`) statt `CONTRACTS_READ_TOKEN`; der Checkout liefert nur noch die Test-Fixtures, die Auflösung läuft über das vendored Artefakt.
- Electron-E2E-Tests mit Playwright (`frontend/e2e/electron.spec.ts`, Start über `npm run test:e2e` in `frontend/`, das vorher mit `electron-vite build` baut): ohne git und Claude Code erscheint der Setup-Screen statt des Logins; mit Werkzeugen, aber ohne erreichbares Backend landet man auf dem Login; der Start wirft keine unbehandelten Renderer-Fehler. Ergebnis 3 von 3 grün (27. November). `@playwright/test` ist eine Dev-Dependency.

### Geändert
- CI: Der Job „Backend — Docker Build“ checkt `Arnold1307/sdlc-contracts` nicht mehr und übergibt keinen `build-contexts`-Eintrag. Der Job „Backend — Build & Test“ installiert das Vertragspaket nicht mehr aus dem Quell-Checkout in `~/.m2` (der Checkout bleibt für die Test-Fixtures); beide Jobs lösen `de.sdlc:sdlc-contracts` über das vendored Artefakt auf, genau wie ein lokaler Build.
- Agenten-Handoff `POST /api/v1/work/agent-handoff`: Das optionale Feld `source.merge_commit` (Schema `agent-handoff.schema.json` aus sdlc-contracts) wird geprüft. Erlaubt sind 7 bis 64 Kleinbuchstaben-Hex-Zeichen. Ungültige Werte werden mit HTTP 400 (`BAD_REQUEST`) abgelehnt, bevor etwas geschrieben wird. Fehlt das Feld, bleibt das Handoff gültig.
- Flyway: `V3__skill_board_foundation.sql` ist nach `V7__skill_board_foundation.sql` umnummeriert, weil die Version V3 mit `V3__task_subtasks_and_design.sql` kollidierte. **Hinweis Datenbank-Historie:** Wurde die alte V3 bereits auf einer Datenbank angewendet, steht Version 3 mit der alten Datei in `flyway_schema_history`. Vor dem Deploy Historie und Prüfsummen prüfen; kein `Flyway.repair()` ohne Plan.
- factory-spec-Import nutzt das Vertragspaket `de.sdlc:sdlc-contracts` 1.0.0. **Breaking:** Der Import verlangt jetzt eine Prüfsumme (`checksum`, SHA-256 über den Körper); ohne sie wird er mit HTTP 400 und Code `MISSING_CHECKSUM` abgelehnt. Entwürfe (`state: draft`) werden mit `NOT_APPROVED` abgelehnt. Fehlerantworten: `{"code", "message"}`.
  Entfallen: eigene Prüfsummenberechnung, die Felder `sha256` und `hash`, Aufzählungspunkte als Kriterien (nur `### AK-n` mit `**Gegeben**`/`**Wenn**`/`**Dann**`), der Standardwert `draft` für `state` und Ticket-Plan-Subtasks (nicht Teil von factory-spec/v1).
- Frontend-Abhängigkeiten aktualisiert: Electron 45 (schließt Advisories für Electron ≤ 42.11.15), React 19, react-router-dom 7, lucide-react 1.x, react-markdown 10, vitest 5, electron-vite 6, @dnd-kit/sortable 10. `npm audit --omit=dev`: 0 Vulnerabilities.
- Frontend-Toolchain auf TypeScript 7.0.2, Vite 8.3.5 und `@vitejs/plugin-react` 6.1.2; Chunking auf Rolldown aktualisiert.
- Backend: Spring Boot 4.1.2, Spring AI 2.0.2, Flyway 13.11.1, springdoc 3.2.0, Jackson 2.22.4 (CVE-2026-110879 behoben), AspectJ 1.9.26, jjwt 0.13.0, Testcontainers 2.0.5, OkHttp 5.5.1 und `org.json` 20260814.
- Frontend: `electron-store` 12 wird im CommonJS-Main-Build explizit über den ESM-Default-Export geladen; Agent-Metadaten sind zentralisiert und React-/Icon-Vendor-Chunks getrennt.
- Brand-Icon `Github` (aus lucide entfernt) durch `GitBranch` ersetzt.
- Backend: Direktnachrichten werden abgewiesen, wenn der Empfänger nicht dem adressierten Team angehört; Regressionstests für erlaubten und abgelehnten Versand ergänzt.

### Behoben
- Sicherheit: `VcsClientFactory` legte das Zugriffstoken im gemeinsam genutzten Spring-Bean ab; bei gleichzeitigen Anfragen konnte das Token einer anderen Person verwendet werden. Jeder Aufruf bekommt jetzt einen eigenen Client.
- GitLab-Push: Vorhandene Dateien werden mit `update` statt immer mit `create` übertragen.
- GitHub-Push: Abgelehnte Schritte nennen Schritt, HTTP-Status und Grund, statt an einem fehlenden Feld zu scheitern.
- Pull und Merge Requests gehen gegen den Standard-Branch der Verbindung statt fest gegen `main`; scheitert das Anlegen, steht der Grund im Aufgabenkommentar.
- GitHub-PR-Status: Geschlossene Pull Requests werden erkannt und der Pipeline-Status über den Commit statt über das ganze `head`-Objekt abgefragt. Eine fehlgeschlagene Pipeline wird einmal gemeldet statt bei jeder Abfrage. Aufgaben, die vor dem Pipeline-Ende gemergt wurden, werden weiter abgefragt.
- Repository-Namen, die auf „git“ enden (z. B. `digit`), werden nicht mehr gekürzt. Tests: `VcsPushTest` (6), `VcsClientFactoryTest` (2), `DevOpsSchedulerTest` (4).
- `POST /api/v1/tasks` ordnet `req.sprintId()` jetzt dem Sprint zu (`TaskService.create`) und prüft über `TeamSecurity.canAccessSprint` die Teammitgliedschaft (`TaskController.create`), sodass Sprint-Tasks nach Einführung von `TeamSecurity.canAccessTask` wieder bewegt, zugewiesen und kommentiert werden können (`SprintWorkflowE2ETest`, `TaskIntegrationTest`, `TaskServiceTest` 9/9, `TaskAccessIntegrationTest`; GitHub Actions CI grün, 14. Dezember).
- Backend-Image-Build ohne Zugang und ohne Zusatzkontext: `docker build backend` und `docker compose up -d` brauchten seit dem 7. Dezember einen Build-Kit-Kontext (`--build-context contracts=../sdlc-contracts`) und damit einen Checkout des privaten Vertrags-Repos auf jedem Build-Rechner; ohne ihn brach der Build mit „pull access denied … contracts“. Ersetzt durch das vendored Artefakt in `backend/libs/maven-repo`.
- Agent-Rollen `SPRINT_PLANNER` und `CODE_REVIEWER` hatten keine Icons/Farben in InfoPage und AgentDetail.
- Frontend-Typ `TeamRole` enthält nun `TEAM_ADMIN` (vom Backend gesetzt).
- Fehlende Typen `DirectMessage` / `DirectConversation` ergänzt.
- TypeScript-Fehler im Renderer (11) und ungenutzter Code entfernt; Typecheck ist grün.
- Veraltete Teamdaten bei schnellem Teamwechsel verhindert; Regressionstest deckt verspätete Antworten ab.
- Demo-Routen mit Beispieldaten sind nur noch in Dev-Builds verfügbar.

### Sicherheit
- Team-Dokumente sind nicht mehr öffentlich über `/uploads` erreichbar. Neuer Download-Endpunkt `GET /api/v1/teams/{teamId}/documents/{documentId}/file` mit Login und Sichtbarkeitsprüfung. Frontend lädt Dateien als Blob.
- Öffentlich bleiben nur Logos (`/api/v1/uploads/user-*`, `team-*`). Die Regeln nutzen jetzt das Context-Path-Präfix; zuvor griffen sie nicht.
- Demo-Seed (`V2__seed_data.sql`) nach `db/seed-dev` verschoben und nur im Profil `dev` geladen.
- Datei-Auslieferung: Content-Type nur für bekannte Endungen, sonst `application/octet-stream`; `X-Content-Type-Options: nosniff`.

### Hinzugefügt
- CI-Prüfung auf doppelte Flyway-Versionen: `.github/scripts/check-flyway-versions.sh`, eingebunden als Schritt „Check unique Flyway versions“ in `.github/workflows/ci.yml`.
- Tests für `source.merge_commit`: Service-Tests für gültige Werte, ungültige Werte (vor jedem Schreibzugriff abgelehnt) und fehlendes Feld (`ReviewFeedbackServiceTest`); Controller-Tests für den Erfolgsfall und für den HTTP-Pfad 400 mit `GlobalExceptionHandler` (`ReviewFeedbackControllerTest`).
- Tests für Agent- und Team-Rollen-Labels (`shared/types/__tests__/labels.test.ts`).
- Backend-Tests für Dokument-Dateizugriff (Unit + Integration) und Content-Type-Ermittlung.
- Frontend-Test für den authentifizierten Datei-Download (`collaboration/__tests__/documentsFile.test.ts`).
- Verbesserungsplan mit offenen Sicherheitsbefunden (`.claude/docs/improvement-plan.md`).
- Flyway-Upgrade-Integrationstest für Datenbanken mit historischer V2-Migration; bei bestehenden Datenbanken ist `Flyway.repair()` einmalig erforderlich.
- `.claude/docs` als kanonische Dokuquelle mit synchronisiertem `.agents/docs`-Spiegel (`scripts/sync-agent-docs.ps1`).
- Runtime- und Docker-Secret-Fallbacks entfernt; JWT- und AES-Schlüssel müssen aus der Umgebung kommen. Bereits veröffentlichte Schlüssel müssen rotiert werden.
- Frontend-CI von Node 20 auf Node 24 LTS umgestellt und Vitest in die Pipeline aufgenommen.

- Spec-Import aus SpecLab: `POST /api/v1/work/specs/import` und `POST /api/v1/teams/{teamId}/specs/import` übernehmen `factory-spec/v1` (4. November). Wiederholungen mit gleicher Prüfsumme liefern die bestehenden IDs zurück (idempotent, pro Team).
- Idempotente Handoff-Quittungen mit `sdlc-receipt/v1`: Flyway-Migration `V6__received_event.sql`, `ReceiptService`, Header `X-SDLC-Event-Id` und Quittungsstatus (`accepted`, `duplicate`, `rejected`) in `FactorySpecController` und `ReviewFeedbackController` (8. November).
- Import-Quittung (`FactorySpecImportReceipt`) als Rückmeldung an den Absender (4. November).
- Agenten-Handoff `POST /api/v1/work/agent-handoff` und Review-Feedback `POST /api/v1/work/tasks/{taskId}/review-feedback`; beide verlangen `ACTOR_HANDOFF_TOKEN` (4. November).
- ADR-Export (4. November).

### Geplant
- Sprint 2: WebSocket Real-Time-Updates (Spring STOMP, `/topic/team/{teamId}`)
- Sprint 2: Electron-Desktop-Benachrichtigungen (native Notifications aus Main-Prozess)
- Sprint 2: AgentNotification mark-read beim Öffnen des Agent-Chats
- Sprint 3: MCP Tool Use — echte Tool-Calls aus Agenten heraus (GitHub, JIRA, Obsidian)
- Sprint 3: Setup-Wizard — schrittweiser Onboarding-Assistent nach erstem Start
- Sprint 5: Agent Memory — Schlüsselentscheidungen teamübergreifend merken und wiederverwenden

---

## [0.7.0] — 2026-05

### Hinzugefügt
- **VcsTokenWizard**: 4-stufiger geführter Setup-Assistent für GitHub/GitLab Personal Access Tokens mit Scope-Erklärungen
- **FeatureSummaryService**: LLM-generierte Plain-English-Zusammenfassung des Entwicklungsfortschritts für den Review-Stage
- **FeatureSummaryBlock**: UI-Komponente zur Darstellung der Feature-Summary im Review-Stadium von TaskDetail/TicketDetail
- **CreatePRDialog**: Vorausgefülltes PR-Erstellungs-Modal mit Branch-Dropdown (befüllt aus `GET /vcs/{id}/branches`)
- `GET /vcs/{id}/branches`: Neuer Endpunkt — listet alle Branches einer VCS-Verbindung auf
- `GET /tasks/{id}/feature-summary`: Neuer Endpunkt — gibt LLM-generierte Feature-Summary zurück
- Neuer AgentResult-Typ: `FEATURE_SUMMARY` mit strukturierten Summary-Datensätzen

### Behoben
- Null-Guard in `VcsClient.listBranches()` bei leerem Response-Body
- Null-Guards in `FeatureSummaryService`; `LlmClient`-Fehler werden abgefangen und geloggt
- Regex-Pattern in `FeatureSummaryService` als Konstante extrahiert

---

## [0.6.0] — 2026-04

### Hinzugefügt
- **Backend Dockerfile**: Multi-Stage Build (`maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`)
- **docker-compose**: Backend-Service mit Healthcheck + `depends_on: condition: service_healthy`
- **Optionale Docker-Profile**: `--profile docling` (PDF/DOCX → Markdown via Docling) + `--profile clamav` (Virenscanner)
- **GitHub Actions CI/CD**: Backend Build + Test (Postgres Service-Container) + Docker Build; Frontend TypeScript-Check + Build
- **JWT-Blocklist**: In-Memory mit Ablauf-Tracking (`ConcurrentHashMap<String, Instant>`) + `@Scheduled` Cleanup alle 15 Minuten
- **Rate-Limiting**: `RateLimitInterceptor` — 5 Aufrufe/Minute pro User auf allen Agenten-Endpunkten (`agent-message`, `run-pipeline`, `trigger-coder`, `review-pr`)
- **Strukturiertes Logging**: `logback-spring.xml` — Plain-Text für dev-Profil, JSON für prod-Profil
- **ClamAvService**: Virenprüfung per clamd INSTREAM-Protokoll vor Datei-Speicherung (optional via `CLAMAV_ENABLED=true`)
- **Team-Switcher**: Sidebar-Bottom-Dropdown zum Wechsel zwischen mehreren Teams — aktives Team markiert, direkt navigierbar
- **Multi-Team-Support**: JWT enthält alle Team-IDs; `selectTeam()` im Store lädt Team-Daten vollständig neu
- **DoclingService**: PDF/DOCX → Markdown-Konvertierung bei Upload wenn `DOCLING_ENABLED=true`
- **PDF-Vorschau**: `<iframe>`-Einbettung in `DocDetail.tsx`; extrahierter Markdown-Inhalt darunter

---

## [0.5.0] — 2026-04

### Hinzugefügt
- **Gesundheits-Dashboard**: `SystemStatusPanel` in `Connectivity.tsx` — Ampel-Indikatoren (grün/gelb/rot) für Backend, Datenbank und LLM-Key
- **Health-Endpunkte**: `GET /api/v1/health/ping` (öffentlich, für Docker-Healthcheck) + `GET /api/v1/health/status` (auth: DB-Check + LLM-Key-Status pro User)
- **Agent-Aktivierungs-Toggle**: `Power`-Button in `AdminAgents.tsx`; Backend: `PATCH /agents/{id}/active`
- **Prompt-Templates**: Dropdown pro Agent-Rolle mit vorgefertigten System-Prompts (Standard RE, Microservices-Architekt, Security-Coder u.a.)
- **Backend**: `GET /agents/admin/all` — alle Agenten inkl. inaktiver
- **Team-Playbooks** (`PlaybookPanel` in `AdminAgents.tsx`): 4 Playbooks (Web Application, Microservices/API, Data Pipeline, Mobile App) — konfigurieren alle relevanten Agenten per Batch-Update; Grid-Ansicht mit Vorschau der betroffenen Agenten

---

## [0.4.0] — 2026-04

### Hinzugefügt
- **Autonome Agenten-Pipeline**: `PipelineService` — iteriert Kanban-Spalten, führt jeden Agenten aus, übergibt Vorgänger-Ergebnis als Kontext (3000 Zeichen)
- **Pipeline-API**: `POST /tasks/{taskId}/run-pipeline { startColumn?, stopBefore? }` → SSE-Stream (pro Agent ein `step`-Event + finales `done`-Event)
- **Pipeline-Control**: `DELETE /tasks/{taskId}/pipeline` zum Abbrechen; fehlende Agenten werden als `stage-skipped` übersprungen
- **`PipelineProgress.tsx`**: Live-Fortschrittsanzeige in TaskDetail/TicketDetail mit Spalten-Highlighting + Stopp-Button
- **Sprint-Burndown-Chart**: SVG-Chart (ohne externe Bibliothek) in `SprintDetail.tsx`
- **Burndown-API**: `GET /teams/{teamId}/sprints/{sprintId}/burndown` → `{ totalPoints, completedPoints, ideal[], actual[] }`
- **Notification Bell**: `NotificationBell.tsx` in Sidebar — Badge + Popup-Liste + mark-all-read + Navigation zu Task
- **Auto-Poll**: alle 30 Sekunden `GET /agent-notifications/unread-count`

---

## [0.3.0] — 2026-04

### Hinzugefügt
- **AdminAgents.tsx**: Agenten-Liste + Edit-Modal (Name, System-Prompt, MCP-Verbindungen) + Aktivierungs-Toggle + Prompt-Templates
- **AdminUsers.tsx**: User-Liste + LLM-Settings-Panel
- **GitLabClient**: `getPullRequestInfo()` via `GET /projects/:id/merge_requests/:iid`
- **GitLabClient**: `getPipelineStatus()` via `GET /projects/:id/pipelines?ref=branch`

### Behoben
- `fs:writeFile` IPC: `isAllowedPath()` prüft gegen `app.getPath('userData')` + alle Projekt-Pfade (Sicherheitslücke U-4)
- Notes-State von `localStorage` auf `electron-store` migriert (ADR-002-Konformität, inkl. localStorage-Migration beim Start)
- Axios-Interceptor: Exponentielles Backoff 1s/2s/4s bei Network-Error vor Login (KI-1)
- DocFileTree: Upload- und Erstellen-Buttons für TEAM-Scope nur für TEAM_ADMIN/ADMIN sichtbar (KI-8)

---

## [0.2.0] — 2026-04

### Hinzugefügt
- **Agent Result Blocks**: `AgentResultBlock.tsx` — Haupt-Wrapper für 4 Ergebnis-Typen, eingebettet in TaskDetail + TicketDetail
- **`CodeDiffResult.tsx`**: Klappbare Dateiliste + "Code pushen"-Button + `PushCodeDialog` (Branch-Name-Eingabe)
- **`DocChangesResult.tsx`**: Dateiliste + "Lokal anwenden" (IPC `writeFile`) + "Zu Branch pushen"
- **`DevOpsResult.tsx`**: PR-Status-Badge, Pipeline-Badge, PR/Pipeline-Links
- **`GitFileDiff.tsx`**: Klappbarer Datei-Diff-Viewer (ADDED/MODIFIED/DELETED, syntaxfarbig)
- **DevOps-Scheduler**: PR-Status-Polling alle 5 Minuten, automatisches FINISH bei Merge
- **Agent-Chat**: Direktnachrichten mit Agenten, @Doc/@Task-Mention, SSE-Streaming in `Messages.tsx`
- **Agent-Notifications**: Proaktive Benachrichtigungen, mark-read, unread-count Badge
- **Flyway V8**: `agent_chat_messages`-Tabelle
- **IPC-Handler**: `openExternal`, `readFile`, `writeFile` (mit Pfad-Guard)

---

## [0.1.0] — 2026-04

### Hinzugefügt
- **Kanban-Board**: 8 Spalten (REQUIREMENT_ENGINEER → DEVOPS + FINISH), Drag & Drop via @dnd-kit, kein "Task hinzufügen" im aktiven Sprint
- **Auth-System**: Register, Login, Logout, JWT (BCrypt 12, In-Memory-Blocklist), `electron-store` für Token (nie localStorage)
- **8 KI-Agenten**: Requirements Engineer, Analyst, Researcher, Architect, Coder, Tester, Security Reviewer, DevOps — je mit individuellem System-Prompt
- **Coder-Agent**: CODE_DIFF generieren → Branch erstellen → Code pushen → Pull Request öffnen
- **RAG-Kontext**: pgvector-Embeddings (text-embedding-3-small via OpenRouter), Cosinus-Ähnlichkeit, Team-Scope, top-5 Similar
- **SSE-Streaming**: Agenten-Antworten werden live gestreamt (TaskDetail + TicketDetail)
- **Sprint-Management**: Erstellen mit Overlap-Validierung, Aktivieren (SprintScheduler), Abschließen, Auto-Carry-Over offener Tasks
- **Backlog**: Task-Liste, Prioritäten, Sprint-Zuweisung, Story-Points
- **Dokumentationsbibliothek (DocLib)**: 4 Scopes (COMPANY/TEAM/GROUP/PERSONAL), Obsidian-ähnlicher Editor, Wiki-Links, Datei-Upload (PDF/TXT/MD/DOC/DOCX, ≤20 MB)
- **Team-Chat**: Messages-Seite mit Unread-Count-Tracking
- **VCS-Verbindungen**: GitHub + GitLab (Tokens AES-256-verschlüsselt in DB)
- **MCP-Verbindungen**: GitHub, GitLab, JIRA, Custom
- **Admin-Panel**: Team-Verwaltung, User-Rollen, Einladungssystem per E-Mail
- **Abwesenheitskalender**: Woche/Monat/Jahr-Ansicht, farbcodiert
- **Flyway V1–V7**: Vollständiges Schema + Demo-Seed-Daten (13 User, 3 Teams, 9 Sprints)
- **Docker Compose**: PostgreSQL 16 + pgvector
