# New DB Migration

Erstelle eine neue Flyway-Migration für: $ARGUMENTS

## Schritte

1. Nächste freie Versionsnummer in `backend/src/main/resources/db/migration/` ermitteln
2. Datei anlegen: `V{version}__{kurze_beschreibung}.sql` (Unterstriche statt Leerzeichen)
3. SQL schreiben — PostgreSQL-Syntax
4. JPA-Entity anpassen falls nötig (`@Column`, neue Felder)

## Regeln

- Bestehende Migrationen **niemals** verändern
- `ddl-auto` bleibt auf `validate` — keine automatischen Schema-Änderungen
- Bei pgvector-Spalten: `vector({dimensionen})` als Typ, passenden Index anlegen
- NOT NULL Constraints und Foreign Keys konsequent setzen
- Migration kurz testen: `./mvnw flyway:info` gibt Übersicht über Status
