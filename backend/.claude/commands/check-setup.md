# Check Setup

Prüfe ob die Entwicklungsumgebung für ACTOR vollständig eingerichtet ist.

## Prüfpunkte

### Tools
- [ ] `java --version` → Java 25+
- [ ] `mvn --version` → Maven vorhanden
- [ ] `node --version` → Node.js vorhanden
- [ ] `npm --version` → npm vorhanden
- [ ] `git --version` → git installiert
- [ ] `claude --version` → Claude Code CLI installiert
- [ ] `psql --version` → PostgreSQL Client vorhanden

### Datenbank
- [ ] PostgreSQL läuft (`pg_isready` oder Verbindungstest)
- [ ] Datenbank `actor` existiert
- [ ] pgvector Extension aktiviert: `SELECT * FROM pg_extension WHERE extname = 'vector';`

### Konfiguration
- [ ] `backend/src/main/resources/application-dev.yml` vorhanden
- [ ] Umgebungsvariablen gesetzt: `DB_URL`, `DB_USER`, `DB_PASSWORD`

Führe alle Prüfungen aus, berichte den Status und gib konkrete Hinweise für fehlende Punkte.
