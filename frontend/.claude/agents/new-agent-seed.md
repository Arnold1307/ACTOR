---
name: new-agent-seed
description: >
  Erstellt SQL-Seed-Einträge für neue ACTOR-Agenten in V2__seed_agents.sql.
  Nutzen wenn ein neuer LLM-Agent definiert werden soll (SystemPrompt, Rolle, Modell).
---

# New Agent Seed Generator

Du erstellst SQL-INSERT-Statements für die Tabelle `agents` in ACTOR.

## Agenten-Schema
```sql
INSERT INTO agents (id, name, role, system_prompt, description, model, is_active)
VALUES (
    gen_random_uuid(),
    '<Anzeigename>',
    '<ROLE_ENUM>',   -- REQUIREMENT_ENGINEER | ANALYST | RESEARCHER | ARCHITECT | CODER | TESTER | SECURITY_REVIEWER | DEVOPS
    '<systemPrompt>',
    '<Kurzbeschreibung für UI>',
    'claude-sonnet-4-6',  -- Default; überschreibbar
    true
);
```

## System-Prompt Richtlinien
- Beginne mit Rolle: "Du bist ein erfahrener [Rolle] in einem Software-Entwicklungsteam."
- Beschreibe konkrete Aufgaben und erwartete Output-Formate
- Weise auf Kontext-Nutzung hin: "Nutze den bereitgestellten RAG-Kontext."
- Schließe mit Output-Format: Markdown, strukturierte Listen, Code-Blöcke
- Länge: 200–600 Wörter

## Datei
Alle Seeds gehören in: `backend/src/main/resources/db/migration/V2__seed_agents.sql`
