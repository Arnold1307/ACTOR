# New Kanban Agent

Integriere einen neuen KI-Agenten für eine Kanban-Spalte: $ARGUMENTS

## Schritte

### Backend
1. `AgentRole`-Enum erweitern (falls noch nicht vorhanden): `REQUIREMENT_ENGINEER, ANALYST, RESEARCHER, ARCHITECT, CODER, TESTER, SECURITY, DEVOPS`
2. Agenten-spezifischen Prompt-Builder in `service/agent/{RoleName}AgentService.java`
3. RAG-Kontext für diese Rolle aufbauen (welche Doku/Tickets sind relevant?)
4. Ergebnis als `TicketComment` mit `author_type = AGENT` und `agent_role` persistieren

### Frontend
1. Agent-Aktivierungs-Button in der Ticket-Detailansicht für die jeweilige Spalte
2. IPC-Call an Main-Prozess um Claude Code CLI zu starten
3. Streaming-Output in der Kommentar-Sektion anzeigen

## Kontext

- Kanban-Spalten und Rollen: `/frontend/CLAUDE.md` → Sprint / Kanban Board
- Agenten-Kommentar-Schema: `/backend/CLAUDE.md` → Domain-Modell (`TicketComment`)
- RAG-System: Agent `rag-engineer`
