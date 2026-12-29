# ACTOR — Ganzheitliche Stabilisierung (Bottom-Up)

**Date:** 2026-06-07  
**Approach:** Bottom-Up Stabilisierung — Fundament reparieren, dann aufbauen  
**Scope:** Code-Qualität, Test-Abdeckung, Architektur-Verbesserung, Doku-Drift, Sicherheits-Konsistenz  
**Estimated effort:** 14–21 Stunden

---

## Motivation

ACTOR hat eine umfassende Feature-Set (Sprint 1 + 2 + 2.1 komplett), aber die Code-Qualität hinkt hinterher:

- **3 Frontend-Files über 600 Zeilen** — mischen Responsibilities, schwer zu warten
- **16 Backend-Testfiles** für den gesamten Service-Layer (kritische Pfade ungesichert)
- **0 Frontend-Tests** — kein Test-Infrastruktur
- **Doku-Drift** — 8 Known Issues als "Open" die längst gelöst sind
- **localStorage-Verstöße** — 3 Dateien ignorieren ADR-002
- **Keine API-Dokumentation** — SpringDoc/OpenAPI fehlt

Die nächsten Roadmap-Features (WebSocket, MCP Tool Use, Agent Memory) berühren genau diese kritischen Pfade. Stabilisierung vorher reduziert Risiko und beschleunigt Implementation.

---

## Step 1: Doku-Drift Cleanup

### Problem

Die `.claude/docs/` sind inkonsistent mit dem tatsächlichen Code-Zustand:

- `others.md`: 8 Known Issues als "Open" die in Sprint 1 gelöst wurden (KI-1, KI-2, KI-3, KI-4, KI-7, KI-8, KI-12, KI-13)
- `roadmap.md`: Phase-1-Checkboxen noch als `[ ]` obwohl erledigt; U-1 bis U-6 als offen
- `next-steps.md`: P1-Liste sagt "Alle erledigt" aber Bug-Tabelle listet sie noch als Open
- `tasks.md`: Sprint 1 Items sind checked, aber Discovered Issues section ist veraltet

### Lösung

Einmaliger Reconcile aller betroffenen Dateien:

| Datei | Aktion |
|-------|--------|
| `others.md` | KI-1/KI-2/KI-3/KI-4/KI-7/KI-8/KI-12/KI-13 → Status "Closed" + Fix-Referenz hinzufügen |
| `roadmap.md` | Phase-1-Checkboxen `[x]` markieren; U-1/U-3/U-4/U-5/U-6 als gelöst markieren |
| `next-steps.md` | P1-Bug-Tabelle entfernen (erledigt); Tech-Debt-Tabelle aktualisieren |
| `tasks.md` | Discovered Issues aktualisieren; Duplikate entfernen |

**Aufwand:** 1–2h  
**Code-Changes:** Keine — nur Dokumentation

---

## Step 2: Store-Slice-Architektur

### Problem

`useAppStore.ts` (814 Zeilen) ist ein monolithischer Zustand-Store. Alle Domains (identity, team, work, collaboration, integration) in einem `create()`-Aufruf. Das macht:
- Einzelne Slices schwer testbar
- Änderungen an collaboration riskieren work-Breakage
- Store-Subscriptions ineffizient (jeder consumer re-rendert bei jedem State-Change)

### Lösung: Domain-Slices

```
shared/store/
├── useAppStore.ts             → compose() aus Slices (~50 Zeilen, Entry-Point)
├── slices/
│   ├── identitySlice.ts       → user, auth, login/logout/register
│   ├── teamSlice.ts           → teams, currentTeam, selectTeam, invitations
│   ├── workSlice.ts           → tasks, sprints, backlog, agents, pipeline
│   ├── collaborationSlice.ts  → messages, documents, directMessages, docLib
│   └── integrationSlice.ts    → vcsConnections, mcpConnections, connectivity
└── shared/
    ├── apiClient.ts            → axios client (bestehend, unverändert)
    └── types.ts                → Store-spezifische Types
```

**Implementation-Detail:**
- Zustand 5 hat kein offizielles `combine()` API. Slice-Komposition erfolgt manuell: jeder Slice exportiert `State & Actions`, der Haupt-Store merged sie per Object-Spread in einem `create()`-Aufruf.
- Jeder Slice ist eigenständiges `create()` mit eigener State-Shape + Actions
- `useAppStore` re-exportiert als Composition für Backward-Kompatibilität
- Components nutzen Selectors: `useAppStore(s => s.tasks)` — bleibt gleich
- Cross-Slice-Zugriff via `useAppStore.getState().otherSlice.field`

**Aufwand:** 2–3h  
**Verhaltensänderung:** Keine — reine Struktur-Refaktorierung

---

## Step 3: Backlog-Komponenten-Hierarchie

### Problem

`Backlog.tsx` (880 Zeilen) mischt: Data-Fetching, Drag-Drop-Handling, Sprint-Zones, Create-Modal, Task-List-Rendering, Filter-Logik, Error-Handling.

### Lösung: Component-Hierarchy

```
work/
├── Backlog.tsx               → Container: fetch + Layout (~100 Zeilen)
├── BacklogTaskList.tsx       → Task-Liste + Drag-Source + Filter (~200 Zeilen)
├── BacklogSprintZones.tsx    → Sprint-Drop-Zones + Kalender-View (~250 Zeilen)
├── CreateTaskModal.tsx       → Form-Modal für neue Tasks (~180 Zeilen)
└── BacklogFilters.tsx        → Priorität/Assignee/Column-Filter (~80 Zeilen)
```

**Implementation-Detail:**
- `Backlog.tsx` behält den Data-Fetch + State und reicht Props weiter
- Drag-Drop-Context bleibt in `Backlog.tsx` (Container-Responsibility)
- `BacklogTaskList` und `BacklogSprintZones` sind Drag-Sources/Drops
- `CreateTaskModal` extrahiert das Inline-Formular als eigenständige Komponente

**Aufwand:** 2–3h  
**Verhaltensänderung:** Keine

---

## Step 4: Connectivity-Section-Extraktion

### Problem

`Connectivity.tsx` (691 Zeilen) enthält VCS-Listen, MCP-Listen, Test-Buttons, Delete-Dialogs, SystemStatusPanel — mehrere unabhängige Sections in einem File.

### Lösung: Section-Components

```
integration/
├── Connectivity.tsx          → Container + Tab-Switch (~80 Zeilen)
├── VcsConnections.tsx        → VCS-Liste + Add/Test/Delete + VcsTokenWizard (~250 Zeilen)
├── McpConnections.tsx        → MCP-Liste + Add/Test/Delete (~250 Zeilen)
└── SystemStatusPanel.tsx     → Health-Status-Ampeln (bestehend, extrahiert)
```

**Aufwand:** 1–2h  
**Verhaltensänderung:** Keine

---

## Step 5: Backend Unit-Tests

### Problem

Nur 16 Testfiles decken den gesamten Backend ab. Kritische Business-Logik (Sprint-Overlap, Pipeline-Kaskade, JWT-Blocklist) ist ungesichert.

### Lösung: Fokussierte Unit-Tests

| Service | Test-Klasse | Was testen | Neue Tests |
|---------|------------|-----------|-----------|
| `SprintService` | `SprintServiceTest` | Overlap-Validierung, Auto-Aktivierung, Carry-Over, COMPLETED-Guard | 8–10 |
| `PipelineService` | `PipelineServiceTest` | Spalten-Iteration, Kontext-Kaskade, stopBefore, Agent-Skipping | 6–8 |
| `AuthService` | `AuthServiceTest` | JWT-Issuance, Token-Blocklist, Expired-Token-Reject | 4–5 (bestehend erweitern) |
| `TaskService` | `TaskServiceTest` | moveTask-FINISH-Guard, Watcher-Logic, Assignee-Updates | 6–8 |
| `VcsClientFactory` | `VcsClientFactoryTest` | GitHub vs GitLab-Erstellung, Unknown-Provider-Throw | 3 |

**Pattern:** `@ExtendWith(MockitoExtension.class)` + `@Mock` / `@InjectMocks`. Kein Spring Context. Quick execution (<5s total).

**Aufwand:** 3–4h

---

## Step 6: Frontend Test-Infrastruktur

### Problem

0 Frontend-Tests, keine Test-Infrastruktur installiert.

### Lösung: Vitest + React Testing Library Setup

**Dependencies (devDeps):**
- `vitest` + `jsdom`
- `@testing-library/react` + `@testing-library/user-event` + `@testing-library/jest-dom`
- `msw` (Mock Service Worker) für API-Mocking

**Config:**
- `vitest.config.ts`: `test.environment: 'jsdom'`, `setupFiles: ['./src/test/setup.ts']`
- `src/test/setup.ts`: jest-dom matchers + MSW server lifecycle

**Smoke-Tests (5–8):**
| Test | Was |
|------|-----|
| `identitySlice.test.ts` | login/logout updates state correctly |
| `workSlice.test.ts` | moveTask optimistic update + revert |
| `TicketCard.test.tsx` | renders title + velocity badge |
| `KanbanBoard.test.tsx` | renders columns from data |
| `apiClient.test.ts` | retry-logic fires on network error |

**Aufwand:** 2–3h

---

## Step 7: localStorage → electron-store Migration

### Problem

3 Dateien nutzen `localStorage` statt `electron-store` via IPC — verstößt gegen ADR-002.

| Datei | Nutzung |
|-------|---------|
| `useAppStore.ts` | `notes` State persistiert in localStorage |
| `main/index.ts` | localStorage als Fallback |
| `preload/index.ts` | Expose localStorage-related APIs |

### Lösung

1. **Neue IPC-Channels:** `getNotes` / `setNotes` / `clearNotes` in `main/index.ts`
2. **Preload-Expose:** `window.electron.getNotes()`, `.setNotes()`, `.clearNotes()`
3. **Store-Migration:** `useAppStore.ts` notes-Persistenz umstellen auf IPC
4. **One-Time Migration Hook:** Beim ersten Start alte localStorage-Werte nach electron-store kopieren, dann löschen
5. **Type-Extension:** `env.d.ts` Typerweiterung für neue Window.electron-Methoden

**Aufwand:** 1–2h  
**Sicherheits-Verbesserung:** Notes nicht mehr im Renderer-Prozess lesbar

---

## Step 8: SpringDoc/OpenAPI + Error-Format

### Problem

Keine automatische API-Dokumentation. Error-Response-Format inkonsistent zwischen Controllern.

### Lösung

**8a: SpringDoc/OpenAPI**
- Dependency: `springdoc-openapi-starter-webmvc-ui` (Spring Boot 4 kompatibel)
- Auto-generiert unter `/swagger-ui.html` (dev-Profile only)
- Security-Schemes: JWT Bearer
- Grouped by domain: identity, team, work, collaboration, integration

**8b: Error-Response-Vereinheitlichung**
- `GlobalExceptionHandler` erweitert: alle Exceptions → einheitliches DTO:
  ```json
  {
    "error": "RESOURCE_NOT_FOUND",
    "message": "Task with id abc not found",
    "status": 404,
    "timestamp": "2026-06-07T10:00:00Z"
  }
  ```
- Prüfung aller Controller: werfen strukturierte Exceptions statt generische

**Aufwand:** 2h

---

## Gesamt-Übersicht

| Schritt | Was | Aufwand | Risiko |
|---------|-----|---------|--------|
| 1 | Doku-Drift Cleanup | 1–2h | Kein Code-Change |
| 2 | Store-Slices | 2–3h | Niedrig (Backward-kompatibel) |
| 3 | Backlog-Refactor | 2–3h | Niedrig (Behavior unverändert) |
| 4 | Connectivity-Refactor | 1–2h | Niedrig (Behavior unverändert) |
| 5 | Backend Unit-Tests | 3–4h | Kein Code-Change |
| 6 | Frontend Test-Setup | 2–3h | Kein Code-Change |
| 7 | localStorage→electron-store | 1–2h | Mittel (IPC-Changes) |
| 8 | SpringDoc/OpenAPI | 2h | Niedrig (neue Dependency) |
| | **Gesamt** | **14–21h** | |

## Nach der Stabilisierung — Feature-Roadmap

Die stabilisierte Codebase ist bereit für (in Prioritäts-Reihenfolge):

1. **WebSocket/Real-Time** (Roadmap Phase 2.3) — profitiert von Store-Slices
2. **MCP Tool Use** (Roadmap Phase 3.1) — profitiert von Tests
3. **Agent Memory** (Roadmap Phase 4.1) — profitiert von API-Doku + Error-Format

---

## Erfolgskriterien

- [ ] Alle 8 Known Issues in `others.md` haben Status "Closed"
- [ ] `useAppStore.ts` ist <100 Zeilen (Entry-Point nur)
- [ ] Die 3 explizit refactorten Files sind <500 Zeilen: `useAppStore.ts`, `Backlog.tsx`, `Connectivity.tsx` (andere Files wie `Personal.tsx` oder `TicketDetail.tsx` sind >500 aber nicht in diesem Scope)
- [ ] Backend Unit-Tests: ≥25 neue Tests, alle grün
- [ ] Frontend: Vitest installiert, ≥5 Smoke-Tests grün
- [ ] Kein `localStorage`-Aufruf mehr in Frontend-Code
- [ ] `/swagger-ui.html` erreichbar und zeigt alle Endpoints
- [ ] Alle Controller werfen strukturierte Exceptions
