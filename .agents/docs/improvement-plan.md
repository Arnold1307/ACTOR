# Verbesserungsplan — Stand 2026-10-25

Ergebnis einer Bestandsaufnahme (Fachlich, Technisch, Frontend) inkl. Abhängigkeits-Update.
Ordnet alles nach **Erledigt**, **Doing** (nächste Schritte) und **Backlog** (geplant).
Ergänzt `tasks.md` (Sprint-Board) und `roadmap.md` (Strategie); Bugs/Tech-Debt-IDs stammen aus `tasks.md`.

---

## 1. Erledigt in dieser Runde

### 1.1 Abhängigkeiten

| Bereich | Vorher | Nachher | Begründung |
|---|---|---|---|
| Electron | 41.3.0 | **45.0.0** | Advisories `<=42.11.15` (high) — Electron 41 war betroffen |
| react-router-dom | 6.30 | **7.18.4** | Open-Redirect-Advisory (moderate) in 6.x; Deklarativ-API unverändert |
| React / react-dom | 18.3.1 | **19.3.1** | Typecheck und Build ohne Codeänderung |
| @types/react(-dom) | 18.3 | **19.3** | passend zu React 19 |
| lucide-react | 0.511 | **1.61** | Brand-Icons entfernt → `Github` durch `GitBranch` ersetzt |
| react-markdown | 9.1 | **10.1** | ohne Anpassungen nötig |
| vitest / jsdom / msw / jest-dom | 4.1 / 29 / 2.14 / 6.9 | **5.0 / 30 / 3.0 / 7.0** | Aktueller Stand: 44/44 Frontend-Tests grün |
| electron-vite / Vite | 5.0 / 7.x | **6.0 / 8.3.5** | Vite 8/Rolldown-Migration inkl. `codeSplitting` |
| TypeScript | 5.9.3 | **7.0.2** | Typecheck mit nativer Compiler-Linie grün |
| @vitejs/plugin-react | SWC 4.3 | **6.1.2** | Vite-8/Oxc-kompatibel; SWC ohne Plugins entfernt |
| @dnd-kit/sortable | 8.0 | **10.0** | Peer `@dnd-kit/core ^6.3` passt |
| axios, zustand, tailwind, @tailwindcss/vite, testing-library | Minor/Patch | aktuell | `npm update` innerhalb der Ranges |
| Spring Boot (Parent) | 4.0.5 | **4.1.2** | Minor-Upgrade; Hauptcode kompiliert |
| Spring AI BOM | 2.0.0-**M6** (Milestone) | **2.0.2** (GA) | Milestone durch GA ersetzt, kompiliert ohne Änderungen |
| springdoc-openapi | 2.8.6 | **3.2.0** | aktuelle stabile Boot-4-Linie |
| jjwt | 0.12.6 | **0.13.0** | aktuelle Linie |
| OkHttp (+ SSE/Test) | 4.12.0 | **5.5.1** | aktueller stabiler Release; Backend-Tests grün |
| org.json | 20251224 | **20260814** | behebt u. a. CVE-2026-59171 aus dem vorherigen Release |
| Flyway Core/PostgreSQL | 12.4.0 | **13.11.1** | aktueller stabiler Release; historische Upgrade- und Testcontainer-Migrationen grün |
| Jackson 2 BOM (legacy integration mapper) | 2.21.7 | **2.22.4** | patched CVE-2026-110879; alle Jackson-2-Module werden BOM-aligned |
| AspectJ Weaver | 1.9.25.1 | **1.9.26** | aktueller stabiler Release |

Verifikation: `npm audit` (inkl. Dev-Abhängigkeiten) → **0 Vulnerabilities**. `tsc` (web + node) → 0 Fehler.
`electron-vite build` → grün. Vitest → **55/55** (inkl. Logout-, IPC-Authentifizierungs- und Retry-Regressionstests). API-Client-Tests prüfen den Bearer-Token aus Electron IPC, Requests ohne gespeicherten Token, maximal drei Retries bei Netzwerkfehlern und keine Wiederholung bei Timeouts. Das Vitest-Setup ergänzt `window.electron` am bestehenden jsdom-Fenster, statt `window.location` durch Objekt-Spread zu verlieren. Letzter Backend-Lauf `mvn -B verify -Pdocker` → **140 Tests, 0 Fehler** (inkl. Testcontainers-IT, mit Flyway 13 und wiederhergestellter Upload-Testabdeckung).

Am 2026-10-25 wurde bei der erneuten Prüfung erkannt, dass Jackson databind 2.21.7 von CVE-2026-110879 betroffen ist. Das Jackson-2-BOM wurde auf 2.22.4 angehoben; der offizielle Advisory nennt 2.21.8 und 2.22.4 als gepatchte Versionen. Spring Boot 4.2.0-RC1 und Spring AI 2.1.0-RC1 bleiben Vorabversionen und wurden nicht übernommen.

### 1.2 Weitere Versionsentscheidungen

| Paket | Status | Grund / Vorgehen |
|---|---|---|
| **electron-store** 8.2 → 12 | **erledigt (D-3)** | v12 ist **nur ESM**. Im CJS-Main-Build wird der Default-Export explizit über `.default` geladen. |
| TypeScript 5.9 → 7.0.2 | **erledigt** | Vite/Vitest/React-Tooling geprüft; Typecheck, Tests und Build grün |
| Spring Boot 4.0.9 → 4.1.2 | **erledigt (D-6)** | Upgrade samt Anpassungen; Hauptcode kompiliert |
| Testcontainers 1.21.4 → 2.0.5 | **erledigt (D-6)** | Umbenannte Artefakte und Imports migriert |
| OkHttp 4.12 → 5.5.1 | **erledigt** | Haupt- und Test-Abhängigkeiten aktualisiert; `mvn verify -Pdocker` grün |

### 1.3 Frontend-Fixes (TypeScript-Fehler = echte Lücken)

- **`SPRINT_PLANNER` und `CODE_REVIEWER`** fehlten in den Agent-Maps `InfoPage.tsx` und `AgentDetail.tsx`
  → Icon/Farbe fehlten für die zwei neuesten Agenten-Rollen. Ergänzt.
- **`TEAM_ADMIN`** fehlte im Frontend-Typ `TeamRole`, obwohl Backend und DB die Rolle setzen (TD-4).
  Die Guards in `Documentation.tsx` waren im Typsystem unmöglich. Typ, Label und Badge ergänzt.
- **`DirectMessage` / `DirectConversation`** waren importiert, aber nicht definiert (`directMessagesApi.ts`).
  Typen nach DTO (`DirectMessageDto`, `DirectConversationDto`) ergänzt.
- **Sidebar**: `badge` war im Nav-Item-Typ nicht vorhanden (Typfehler, Badge zur Laufzeit trotzdem nutzbar). Typ `NavItem` ergänzt.
- **TaskDetail**: Handler verwendeten `task` nach dem Null-Check ohne Narrowing (Funktionsdeklarationen). Guards ergänzt.
- Ungenutzter Code entfernt: `visibleSprints` (Views filtern selbst), `allPts`, `poEmail`-State, diverse Imports.
  Aufgefallen: `visibleSprints` war tot — die Filterung passiert in `WeekView`/`MonthView`/`YearView`.

Frontend-Typecheck: **0 Fehler** (vorher 11+ im Renderer, 2 in `electron.vite.config.ts`).

### 1.4 Tests & Doku

- `frontend/src/renderer/src/shared/types/__tests__/labels.test.ts` — stellt sicher, dass jede Agent- und Team-Rolle Label/Badge hat (Regressionsschutz für genau die oben gefundene Lücke).

---

## 2. Bugs & Probleme

### 2.1 Behoben in dieser Runde
Siehe 1.3. Zusätzlich wurde **S-6** behoben: DMs können nur noch an Empfänger gesendet werden, die zum angegebenen Team gehören. Vorher prüfte der Endpunkt nur die Teammitgliedschaft des Absenders. Beim erneuten Dateifluss-Audit wurde außerdem erkannt, dass Dokumentlöschung bisher nur Embeddings und Datenbankzeile entfernte. Die generierte Upload-Datei wird jetzt erst nach erfolgreichem DB-Commit gelöscht; Regressionstests decken Commit-Reihenfolge, Dateilöschung und Ablehnung fremder Dateinamen ab.

### 2.2 Offen — Sicherheit (Priorität vor Features)

| ID | Problem | Risiko | Vorschlag |
|---|---|---|---|
| **S-1** | ~~`GET /uploads/**` ohne Auth~~ → **behoben (Runde 2)**: Öffentlich sind nur noch `/api/v1/uploads/user-*` und `team-*` (Logos). Dokumente laufen über `GET /teams/{id}/documents/{docId}/file` mit Login und Sichtbarkeitsprüfung. Frontend lädt als Blob. Bestehende Dokument-URLs in `/uploads/doc-*` sind damit für anonyme Abrufe gesperrt. | ~~Hoch~~ | Erledigt — Tests: `DocumentIntegrationTest` (3 neue Fälle), `DocumentFileAccessTest` |
| **S-2** | ~~Demo-User mit bekanntem Passwort in jeder Umgebung~~ → **behoben (Runde 2)**: Seed nach `db/seed-dev/`, nur im Profil `dev` geladen. `ignore-migration-patterns: "*:missing"` verhindert Startfehler auf bereits migrierten Datenbanken. | ~~Hoch~~ | Erledigt. **Offen:** Upgrade-Pfad mit bestehender V2-Historie nicht automatisiert getestet (siehe Hinweis unten). |
| S-3 | ~~`FileController` Fallback `image/jpeg`~~ → **behoben (Runde 2)**: `FileStorageService.contentTypeFor()` mit `application/octet-stream`-Fallback, `X-Content-Type-Options: nosniff` auf allen Datei-Antworten. | ~~Mittel~~ | Erledigt — `FileStorageServiceContentTypeTest` |
| S-4 | Logos/Uploads teilen ein Verzeichnis; Dateinamen enthalten User-/Team-ID (`user-<id>-<uuid>`) | Niedrig | Nach S-1 mit Unterverzeichnissen trennen. |

### 2.3 Offen — Technische Schulden (aus `tasks.md`)

- **U-2** `agent_chat_messages` vs. `direct_messages` — doppelter Kanal. *Offen.*
- **TD-8** `.agents/docs/` spiegelt `.claude/docs/`; `.claude/docs` ist kanonisch und `scripts/sync-agent-docs.ps1` synchronisiert Markdown-Dateien. *Erledigt.*

### 2.4 Offen — Frontend-Befunde

- **F-1** Der gemischte statische/dynamische Import von `shared/api/client.ts` wurde auf statische Imports vereinheitlicht; React- und Icon-Vendor-Chunks sind getrennt (D-5). *Erledigt.*
- **F-2** Logik-Verletzung der Projektregel „API-Calls nur über `useAppStore`-Actions“: mehrere Komponenten rufen weiterhin direkt `getApiClient()` auf; `directMessagesApi.ts` ist **nirgends verwendet** (DM-Feature nur halb verdrahtet, U-2). Audit-Log-Aufruf wurde als erster Teil nach `loadAuditLog` im Store migriert und getestet.
- **F-3** Agent-Metadaten wurden in einer zentralen Konstante zusammengeführt (D-5). *Erledigt.*
- **F-4** `WelcomeScreen`: PO-E-Mail-Feld im Schritt 2 fehlt, obwohl Team/PO-Einladung im Konzept steht. Feature fehlt, nicht nur Code.
- **F-5** Mehrere `TODO`-artige ungenutzte Props/States (`createdConnectionId`, `teamId` in Modals) — Ergebnis von Refactorings; prüfen, ob Funktion fehlt.
- **F-6** Electron-Sicherheit: `contextIsolation`/`sandbox` nach Electron-45-Upgrade prüfen. Electron-Start und Basisansichten wurden manuell geöffnet; Sicherheitseinstellungen separat gegenprüfen.
- **F-7** Nach Electron-45/Router-7 sollte die App manuell geprüft werden. Electron-Start, Demo-Login, Dashboard und Sprint-Board rendern; Download, Logo-Assets und Agent-Lauf bleiben wegen fehlender Testdateien/LLM-Zugang offen (D-4).

### 2.5 Offen — Backend

- **B-0 (gefunden und behoben in Runde 2):** Security-Regeln für `/uploads/**` fehlte das Context-Path-Präfix `/api/v1`. Die Regel griff nie, Anfragen fielen auf `anyRequest().authenticated()` → 403 für anonyme Logo-Abrufe (`<img>`-Tags senden kein JWT). Der Test hat das aufgedeckt. Die Regeln heißen jetzt `/api/v1/uploads/user-*` und `/api/v1/uploads/team-*`. **Offen:** Im Frontend nicht visuell geprüft, ob Logos jetzt angezeigt werden.
- **B-1** `electron-store` v12-Migration. *Erledigt (D-3).*
- **B-2** Spring Boot 4.1.x-Linie evaluieren. *Erledigt (D-6; 4.1.2).*
- **B-3** `Testcontainers` 2.x-Migration. *Erledigt (D-6; 2.0.5).*

### 2.6 Audit-Funde und Sicherheitsstatus (2026-10-25)

- **S-5 — Credentials in Default-Konfiguration:** Runtime- und Docker-Defaults mit JWT-, AES- und LLM-Schlüsseln wurden entfernt. JWT/AES sind jetzt notwendige Umgebungswerte; `.env.example` zeigt nur noch Platzhalter. Test-Kontexte verwenden separate Testwerte. **Noch offen:** bereits veröffentlichte Schlüssel rotieren. Vor Austausch des AES-Schlüssels müssen gespeicherte VCS/MCP/API-Secrets mit dem alten Schlüssel entschlüsselt und mit dem neuen neu verschlüsselt werden. Git-Historie ist nicht umgeschrieben.
- **TD-10 — Teamwechsel-Race:** verspätete `loadTeamData`-Antworten konnten die Daten des neu gewählten Teams überschreiben. Antwort-, Fehler- und Loading-Updates sind jetzt an die noch aktuelle Team-ID gebunden; Regressionstest ergänzt.
- **TD-11 — Demo-Routen in Produktion:** Mock-Routen `dev/create-pr` und `dev/feature-summary` sind auf Development-Builds begrenzt.
- **CI:** Node 20 war EOL und Frontend-Tests liefen nicht in CI. Workflow nutzt Node 24 LTS und führt Vitest aus.
- **Frontend-Performance:** Route-Level Lazy Loading reduziert den Root-Entry auf 297 KB raw und die geschätzten initialen JS-Chunks auf ca. 927 KB raw. Noch offen ist die Messung der komprimierten Übertragungsgröße und eine mögliche weitere Aufteilung gemeinsam genutzter Rich-Text-Abhängigkeiten.
- **Frontend-Architektur:** UI-Dateien rufen teilweise `getApiClient()` direkt auf; das verletzt die Store-Action-Grenze.
- **MCP-Sicherheitsgrenze:** MCP-Tool-Ausführung ist vorhanden. Schreibende Tools haben noch keine separate Nutzerfreigabe/Auditspur; Custom-Server-URLs brauchen SSRF-Schutz, und gleichartige Mehrfach-Verbindungen sind nicht individuell im Toolnamen adressierbar.
- **Backend-Testwarnung beseitigt:** `android-json` aus Test-Classpath ausgeschlossen, da zusätzlich `org.json:json` vorhanden war.
- **S-6 — DM-Empfänger außerhalb des Teams:** Vor dem Fix konnte ein Teammitglied Nachrichten für beliebige Nutzer-IDs in ein Team schreiben. `DirectMessageService` prüft jetzt die Empfänger-Mitgliedschaft und antwortet bei fehlender Mitgliedschaft mit derselben 404-Meldung wie bei einem unbekannten Empfänger. Zwei Regressionstests decken Ablehnung und legitimen Versand ab.

---

## 3. Doing — nächste Schritte (priorisiert)

| # | Aufgabe | Bezug | Aufwand |
|---|---|---|---|
| ~~D-1~~ | ~~Dokument-Download hinter Auth (S-1)~~ — **erledigt (Runde 2)** | Sicherheit | — |
| ~~D-2~~ | ~~Demo-Seed auf Dev-Profil (S-2)~~ — **erledigt (Runde 2)** | Sicherheit | — |
| ~~D-7~~ | ~~Fallback und nosniff (S-3)~~ — **erledigt (Runde 2)** | Sicherheit | — |
| ~~D-3~~ | ~~`electron-store` 12 mit CJS-Zugriff auf den ESM-Default-Export — **erledigt**~~ | Deps | — |
| D-4 | **teilweise geprüft:** Electron-Start, Demo-Login, Dashboard und Sprint-Board rendern; Admin-Abmeldung ist sichtbar. Read-only API-Smoke-Test liefert 2 Teams und 7 Textdokumente. Es gibt keine Datei-/PDF-Dokumente und keine Team-/Nutzerlogos in den Seed-Daten; Upload/Download und Logo-Abrufe bleiben offen. Agent-Lauf bleibt offen, weil im lokalen Backend kein LLM-Zugangsschlüssel konfiguriert ist. | QA | S |
| ~~D-5~~ | ~~Zentrale Agent-Meta-Konstante, statische `client`-Imports und React/Icon-Vendor-Chunks — **erledigt**~~ | Frontend | — |
| ~~D-6~~ | ~~Spring Boot 4.1.2 und Testcontainers 2.0.5 samt Artefakt-/Import-Migration; Hauptcode kompiliert — **erledigt**~~ | Backend | — |
| ~~D-8~~ | ~~`.claude/docs` kanonisch; `.agents/docs` ist Spiegel mit Sync-Skript — **erledigt**~~ | Doku | — |
| ~~D-9~~ | ~~Testcontainer-Test belegt Upgrade aus historischer V2-Historie nach einmaligem `Flyway.repair()` — **erledigt**~~ | Backend | — |
| D-10 | **Doing:** extern veröffentlichte JWT-, AES- und LLM-Schlüssel rotieren. AES-Key-Wechsel erst nach sicherer Neuverschlüsselung gespeicherter Secrets; Git-Historie gesondert behandeln | Sicherheit | M |
| D-11 | **teilweise geprüft:** Lokaler Demo-Login, Dashboard und Sprint-Board rendern. Read-only API-Smoke-Test: 2 Teams, 7 Textdokumente, keine Logos. Der Test fand und behob die fehlende Admin-Abmeldung. Datei-/PDF-Download und Logo-Abrufe brauchen Testdateien; Agent-Lauf braucht einen konfigurierten LLM-Zugang. | QA | S |
| D-12 | **erledigt:** Alle direkten HTTP-Aufrufe aus React-Komponenten in API-Module oder getestete Store-Actions verschoben (u. a. Setup, Profil, Pipeline-Abbruch, KI-Sprintvorschlag); URL-Basiszugriffe für Logos bleiben reine Konfiguration | Frontend | ✓ |
| D-13 | **erledigt:** Route-Level Lazy Loading inkl. Admin-, Agent-, Dokument-, Sprint- und Login-Ansichten; Markdown-/Diagramm-Abhängigkeiten werden erst über diese Routen geladen. Root-Entry sank von 1,462 KB auf 297 KB raw (−79,7 %); initiale statische JS-Chunks inkl. React/Icon-Vendor von ca. 2,090 KB auf ca. 927 KB (−55,6 %). | Frontend | ✓ |
| D-14 | **geprüft, Konsolidierung nicht empfohlen:** `agent_chat_messages` speichert Nutzer-Agent-Verläufe mit `from_agent` und optionalem Task-Bezug; `direct_messages` speichert bilaterale Nachrichten zwischen Teammitgliedern mit Sender/Empfänger. Getrennte Domänen und Zugriffsmuster rechtfertigen getrennte Tabellen. Keine DB-Migration. Bei Bedarf später eine gemeinsame UI-Inbox als Projektion bauen. | Datenmodell | — |
| ~~D-15~~ | ~~Dokumentdatei nach erfolgreicher Datenbanktransaktion entfernen; Upload-Datei- und Commit-Reihenfolge-Regressionstests ergänzt — **erledigt**~~ | Backend | — |

---

## 4. Feature-Ideen

### 4.1 Fachlich (aus den bestehenden Use Cases abgeleitet)

- **Sprint-Velocity-Verlauf** (letzte 5 Sprints als Balken) — bereits in `tasks.md` offen, hoher Nutzen fürs Dashboard.
- **Burndown-Prognose**: Linearer Trend auf Basis der letzten Tage → „Sprint wird voraussichtlich X Punkte verfehlen“.
- **Done-Definition pro Team**: Checkliste, die vor dem Übergang nach FINISH geprüft wird (Tests grün, Doku aktualisiert, PR gemerged).
- **Blocker-Markierung** auf Tasks mit Begründung + Anzeige im Sprint-Board.
- **Retro-Dokument automatisch** beim Sprint-Abschluss (Backlog-Punkt aus `tasks.md`) — Daten (Velocity, Blocker, abgeschlossene Tasks) sind schon vorhanden.
- **Agent-Kosten-Anzeige** pro Task/Sprint (Token-Verbrauch aus LLM-Antworten).
- **Kapazitätsbasierte Sprint-Vorschläge** aus Team-Abwesenheiten, Velocity, Priorität und Sprint-Ziel; Vorschläge bleiben prüfbar und werden erst nach Team-Bestätigung übernommen.
- **Definition of Done pro Team** mit konfigurierbarer Checkliste; offene Punkte verhindern versehentlichen Sprint-Abschluss, können aber begründet übersteuert werden.
- **Task-Abhängigkeiten und Blocker** mit Auswirkung auf kritischen Pfad, Sprint-Burndown und automatischer Risikoanzeige.
- **Wiederverwendbare Task-Templates und Intake-Formulare** für Support, Bugs und technische Schulden; externe Importe erkennen Duplikate.
- **Agent-Run-Kontrollen:** erlaubte Tools pro Team, Freigabe für Schreibzugriffe, Kostenlimit, Abbruch/Fortsetzung und unveränderliche Ausführungshistorie.

### 4.2 Technisch

- **Echtzeit-Updates** (STOMP, Sprint 2, noch offen) — Board-Konflikte bei parallelen Nutzern.
- **Automatisierte E2E-Tests** (Playwright gegen die Electron-App) — schließt F-7 dauerhaft.
- **OpenAPI-Client-Generierung** für das Frontend aus der bereits vorhandenen springdoc-Doku (Typen synchron halten, verhindert Lücken wie 1.3).
- **Health-Dashboard** (Sprint 3 Backlog) auf Basis der Actuator-Endpunkte.
- **Feature-Flags** für unfertige Bereiche (DM-Kanal), damit halbe Features nicht sichtbar sind.
- **Automatisierte Electron-E2E-Tests** für Setup/Login, Teamwechsel, Kanban, Berechtigungen und Datei-Downloads.
- **Abhängigkeits- und Secret-Checks in CI** mit Lockfile-Install, Audit, Test, Typecheck und Build als Merge-Gates.

### 4.3 UX (Non-Technical)

- Leere Zustände mit konkreten Handlungsvorschlägen (z. B. „Noch kein Sprint — jetzt Sprint anlegen“).
- Tastaturkürzel für Board-Navigation und Task-Suche (Command-Palette).
- Dark/Light-Umschaltung über Tailwind-Theme-Tokens (`index.css @theme`) — Grundlage ist vorhanden.

---

## 5. Dokumentations- und Testlage

### D-14 Datenmodell-Prüfung

Die ähnlichen Nachrichtentabellen sind keine Duplikate. `AgentChatMessage` wird in `AgentChatService` als Nutzer-Agent-Dialog gespeichert und trägt `fromAgent` sowie einen optionalen `referencedTaskId`. `DirectMessage` modelliert eine bilaterale Team-Konversation mit getrennten `sender`- und `receiver`-Beziehungen; der Service prüft die Team-Mitgliedschaft des Empfängers. Ein gemeinsames Schema würde unterschiedliche Teilnehmer- und Autorisierungsregeln in polymorphe Spalten verschieben und eine Datenmigration ohne fachlichen Nutzen erzwingen. D-14 ist daher geschlossen, solange kein Produktbedarf für eine gemeinsame Inbox besteht.

### Bundle- und CSP-Prüfung

Im gebauten Electron-Renderer sind Einstiegsskripte ca. 186 KB gzip (Entry 70,6 KB, React-Vendor 104,4 KB, Icon-Vendor 10,8 KB, Laufzeit 0,6 KB; CSS kommt separat). Der Google-Fonts-Link war durch die restriktive Renderer-CSP blockiert. Die externe Abhängigkeit wurde entfernt; die Oberfläche verwendet jetzt eine native System-Font-Stack und erweitert die CSP nicht.

- Diese Datei, `tasks.md` und `CHANGELOG.md` dokumentieren den Abschlussstand der Runde; `.agents/docs` wird per `scripts/sync-agent-docs.ps1` gespiegelt.
- Tests (2026-10-25): Frontend **55/55** (Vitest; einschließlich IPC-Token-Header- und Retry-Tests), TypeScript-7-Typecheck, Vite-8-Produktionsbuild und vollständiges `npm audit` grün (0 Advisories); letzter Backend-Lauf 140 Tests ohne Fehler (`mvn -B verify -Pdocker`) nach Flyway-13- und Jackson-2.22-Upgrade und Dateilöschungs-Regressionstests.
- Lücken: Frontend hat nur wenige Komponenten-Tests (Sprint-Validierung, TicketCard, Labels). Vorschlag: Tests für Store-Actions (`useAppStore`) und den Rollen-Guard in `Documentation.tsx`.

## 6. Versionsquellen (Stand 2026-10-25)

- [Node.js 24 LTS](https://nodejs.org/en/download/)
- [TypeScript 7.0.2 Release-Hinweis](https://github.com/microsoft/typescript-go/releases/tag/typescript%2Fv7.0.2)
- [Vite 8 Migrationshinweise zu Rolldown und `codeSplitting`](https://vite.dev/guide/migration)
- [Spring Boot Releases](https://github.com/spring-projects/spring-boot/releases) — 4.2.0-RC1 ist Vorabversion; stabil bleibt 4.1.2.
- [Flyway 13.11.1 Release Notes](https://documentation.red-gate.com/fd/release-notes-for-flyway-engine-179732572.html)
- [Jackson 2.22.4 Security Advisory für CVE-2026-110879](https://github.com/FasterXML/jackson-databind/security/advisories/GHSA-m8xf-2cr7-77ph)
- [springdoc-openapi 3.2.0 und Spring Boot 4 Kompatibilität](https://github.com/springdoc/springdoc-openapi)
- [OkHttp 5.5.1 Changelog](https://github.com/square/okhttp/blob/master/CHANGELOG.md)
- [org.json 20260814 Release](https://github.com/stleary/JSON-java/releases/tag/20260814)
