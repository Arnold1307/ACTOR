# New API Endpoint

Erstelle einen neuen REST-Endpunkt im Spring Boot Backend für: $ARGUMENTS

## Schritte

1. **DTO definieren** — `dto/{Name}Request.java` und `{Name}Response.java`
2. **Entity prüfen/erstellen** — in `domain/` falls noch nicht vorhanden
3. **Repository** — Interface in `repository/` mit Spring Data JPA
4. **Service** — Business-Logik in `service/{Name}Service.java` mit `@Transactional`
5. **Controller** — schlanker REST Controller in `controller/{Name}Controller.java`
6. **Flyway Migration** — falls neue DB-Spalten oder Tabellen nötig sind

## Regeln

- DTOs immer für Request/Response — niemals Entities direkt zurückgeben
- Logger: `LoggerFactory.getLogger(...)` — kein `System.out.println`
- Fehlerbehandlung: Exception werfen, die von `@ControllerAdvice` abgefangen wird
- Endpunkt unter `/api/v1/` anlegen
- Orientiere dich an der API-Übersicht in `/backend/CLAUDE.md`
