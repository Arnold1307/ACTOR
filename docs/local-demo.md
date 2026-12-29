# ACTOR: lokale Demo

Architektur, Dokumentationsquellen und Entwicklungsregeln: [Engineering-Leitfaden](engineering-guide.md).

Das Dev-Profil fuehrt die Flyway-Migration `V2__seed_data.sql` aus. Sie legt
synthetische Benutzer, Teams, Teammitgliedschaften, Sprints, Backlogs und
Tasks an. Fuer alle Seed-Benutzer gilt lokal dasselbe Passwort:

| Benutzer | Rolle | Passwort |
|---|---|---|
| `admin@actor.dev` | Admin | `Test1234!` |
| `alice@actor.dev` | Scrum Master | `Test1234!` |
| `bob@actor.dev` | Developer | `Test1234!` |

Der Seed enthaelt weitere Teammitglieder; die vollstaendige Liste steht in
[`V2__seed_data.sql`](../backend/src/main/resources/db/seed-dev/V2__seed_data.sql).
Diese Konten sind ausschliesslich fuer lokale Entwicklung gedacht. Nicht mit
Produktionsdatenbanken verwenden.

Mit der Schnellstartanleitung in [README](../README.md#schnellstart) starten.
Das Backend muss `SPRING_PROFILES_ACTIVE=dev` verwenden; anschliessend ACTOR
oeffnen und mit einem der obigen Konten anmelden.

![Angemeldetes ACTOR-Dashboard mit lokalem Demo-Sprint und Backlog](screenshots/ui.png)

Der isolierte Screenshot-Stack ist inzwischen gestoppt; seine benannten
Docker-Volumes mit den lokalen Seed-Daten bleiben erhalten. `docker compose
down -v` wuerde diese Daten loeschen.

## Health-Status im lokalen Stack

`/actuator/health` meldet lokal `DOWN`, solange `COMPANY_MCP_EVENTS_URL` nicht gesetzt
ist. Der Indikator `sdlcEvents` führt die fehlenden Einstellungen als Detail. Die
Readiness-Probe (`/actuator/health/readiness`) bleibt `UP`, und die Anmeldung funktioniert.
Für den Demo-Betrieb ist das erwartet.
