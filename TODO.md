# TODO – ACTOR

Quelle: `C:\Develop\SDLC\Projektuebersicht.docx`, Kapitel 8 und 9. Die Nummern entsprechen der Reihenfolge aus Abschnitt 9.3 (1 = zuerst). Die Einordnung ist eine Einschätzung.

## Vorrang aus Kapitel 8

- [x] Anbindung an SpecLab: Übergabepaket importieren. Voraussetzung ist der factory-spec/v1-Export aus SpecLab (`POST /api/v1/work/specs/import`, `FactorySpecParser`, `FactorySpecImportService`).
  - [x] Strukturierten Ticket-Plan aus `## Ticket-Plan` (factory-spec/v1) als Kind-Aufgaben mit `parent_id` und Position anlegen (WS-15). Blocker stehen in der Beschreibung als TP-IDs.
- [x] Kontext-Anbindung: Wissen aus company-brain und Skills über company-mcp einbinden (`McpProvider.COMPANY_MCP`, `McpProvider.COMPANY_BRAIN` mit `brain_search`, `brain_resolve_wiki_ref`, `brain_read_document`, `brain_list_projects`; Tool-Definitionen & Dispatching im `McpToolExecutor`). Migration `V8` stellt Alt-Verbindungen des früheren Code-Wikis auf company-brain um.
- [x] Prüfstand Review-Feedback-Receiver: Annahme von `agent-handoff.json` (`POST /api/v1/work/agent-handoff`, Zuordnung von Befunden via TaskComment, TaskAgentResult und Benachrichtigung, idempotente Quittung in `agent_handoff_receipts` mit Ablehnung einzelner Befunde). Beide Schreibwege werden ohne gesetztes `ACTOR_HANDOFF_TOKEN` abgelehnt.

## 5. Architektur- und Design-Stufe

- [x] ADRs des Architect-Agenten in ein projektübergreifendes ADR-Register überführen (`AdrExportService`, `AdrController` für Export nach `docs/adrs/ADR-xxx.md`).
- [x] Design-Stufe vor der Umsetzung einführen, damit Architektur geklärt ist, bevor der Coder-Agent startet (Design-Freigabe-Gate `isDesignApproved` / `AgentRole.ARCHITECT` in `CoderAgentService`, `TaskService.move`, `PipelineService` und Freigabe-Endpunkt `POST /api/v1/tasks/{taskId}/approve-design`).

- [x] Spec-Import-Quittung mit idempotenter Wiederholung pro Team und SHA-256 (V4-Receipt-Ledger und V6-Received-Event-Ledger nach `sdlc-receipt/v1`, Rückgabe bestehender Task-/Dokument-IDs mit `status: duplicate`).

## Offen (Stand 29.12.2026)

- [ ] **GitHub-Actions-Billing / privates Repo:** CI-Jobs auf `main` (`52492954431`, `52492954498`) starten derzeit nicht (`recent account payments have failed or your spending limit needs to be increased`). Lokal am 29.12.: Backend `mvn verify` 316/316 grün, Frontend Vitest 97/97 + Build grün.
- [ ] **Schlüsselrotation & Public-Schaltung:** Alte Zugangsdaten aus der früheren Historie rotieren und gecachte GitHub-`refs/pull/*` bereinigen, bevor `ACTOR` öffentlich geschaltet wird.
- [ ] **Commit-Trailer (`Spec-Ref:`, `Task-Ref:`, `Assisted-by:`)** in echte Push-/PR-Läufe gegen GitHub/GitLab verifizieren (lokale `V9`-Outbox und Handoff-Tests grün).
- [ ] **Live-Zustellung gegen laufenden `company-mcp`-/`SpecLab`-/`company-brain`-Stack** abnehmen (inkl. Skills aus `company-mcp` in Agenten-Prompts).
