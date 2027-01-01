# Admin Onboarding & System Setup

## Überblick

Der Admin ist ein privilegierter System-Akteur, der außerhalb aller Teams agiert.
Er richtet Teams ein, verwaltet Agenten-Definitionen und konfiguriert LLM-Einstellungen pro Benutzer.
**Der Admin ist in keinem Team Mitglied, erscheint in keiner Zuweisung und kann nicht als Assignee gewählt werden.**

---

## Akteure

| Akteur          | Beschreibung                                                           |
|-----------------|------------------------------------------------------------------------|
| System          | ACTOR-Backend + Electron App (kein menschlicher Akteur)                |
| Admin           | Erster und einziger ADMIN-Benutzer, richtet das System ein             |
| Product Owner   | Wird per E-Mail eingeladen, registriert sich über Einladungslink       |
| Team Member     | Jeder weitere eingeladene Benutzer (Scrum Master, Developer, BA, etc.) |

---

## UC-A0: Erster Start — Welcome & Admin-Setup

**Auslöser:** App startet und kein Admin-User existiert in der Datenbank.

**Vorbedingung:** DB enthält keine Zeile in `users` mit `role = 'ADMIN'` (Produktiv-Deployment ohne Seed-Daten, oder DB frisch aufgesetzt).

### Ablauf

1. App startet → `SetupScreen.tsx` prüft via `window.electron.checkDependencies()` ob Abhängigkeiten verfügbar sind.
2. Falls ja → Frontend ruft `GET /system/setup-status` (public, kein JWT) → `{ adminExists: false }`
3. App-State → `first-run` → zeigt `WelcomeScreen.tsx`
4. **WelcomeScreen — 3-stufiger Wizard:**

**Schritt 1 — Admin-Konto** (`step = 0`):
- Formular: Anzeigename (min. 2 Zeichen) + E-Mail + Passwort (min. 8 Zeichen) + Passwort-Bestätigung
- Klick „Weiter" → `POST /system/setup` mit `{ username, email, password }`
- Backend erstellt `User` mit `role = ADMIN`, speichert JWT
- Token wird in `axios.defaults.headers.common` injiziert für Folge-Schritte (vor dem Speichern im electron-store)

**Schritt 2 — LLM-Einstellungen** (`step = 1`, überspringbar):
- Anthropic API Key + Modellauswahl (claude-opus-4-7 / claude-sonnet-4-6 / claude-haiku / custom)
- `PUT /users/me/llm-settings` mit `{ apiKey, model, baseUrl }`
- Kann mit „Überspringen" überbrückt werden

**Schritt 3 — Erstes Team** (`step = 2`, überspringbar):
- Teamname-Eingabe → `POST /teams`
- Kann mit „Überspringen" überbrückt werden

5. Nach Abschluss: `onSetupDone(token, adminUser)` → Token in electron-store → App-State `app`

**Fehlerpfade:**
- Admin bereits vorhanden → 409 Conflict → Fehlermeldung im Wizard
- Schwaches Passwort (< 8 Zeichen) → Client-Validierung, kein API-Call
- Name zu kurz (< 2 Zeichen) → Client-Validierung, kein API-Call
- E-Mail bereits vergeben → 409 Conflict → Fehlermeldung

**Sicherheit:**
- `POST /system/setup` ist nach der ersten Nutzung dauerhaft gesperrt (`authService.setupAdmin()` prüft `existsByRole(ADMIN)`)
- Kein zweiter Admin kann über diesen Endpunkt erstellt werden
- Endpunkt ist in `SecurityConfig` als `permitAll()` konfiguriert (kein JWT nötig)

---

## UC-A1: Admin Login & Navigation

**Ablauf:**

1. Admin öffnet App → `GET /system/setup-status` → `{ adminExists: true }` → Login-Seite
2. Gibt E-Mail + Passwort ein → `POST /auth/login`
3. Backend prüft Credentials → gibt JWT zurück
4. Frontend erkennt `role = ADMIN` → zeigt Admin-Sidebar (kein Team-Switcher am unteren Rand)

**Admin-Sidebar-Einträge (bei `role === 'ADMIN'`):**

| Icon          | Label      | Route          | Beschreibung                          |
|---------------|------------|----------------|---------------------------------------|
| Building2     | Teams      | /admin-teams   | Alle Teams anlegen und einsehen       |
| Bot           | Agenten    | /admin-agents  | Agenten-Definitionen verwalten        |
| Users         | Benutzer   | /admin-users   | Benutzerprofile und LLM-Settings      |
| Settings      | Settings   | /settings      | Backend-URL konfigurieren             |
| Info          | Info       | /info          | App-Info                              |

**Regel:** Die normale Nav (Dashboard, Sprint, Backlog, etc.) wird für ADMIN **nicht** angezeigt.
Admin hat keinen aktiven Team-Context.

---

## UC-A2: Team anlegen mit PO-Einladung

**Akteur:** Admin
**Vorbedingung:** Admin ist eingeloggt, befindet sich auf `/admin-teams`

### Ablauf

1. Admin sieht leere Teams-Liste → klickt „Neues Team"
2. Modal öffnet sich mit Formular:
   - **Teamname** (required)
   - **E-Mail des Product Owners** (required, valid email)
   - **Name des Product Owners** (required)
3. Admin klickt „Team erstellen & einladen"
4. Frontend → `POST /api/v1/admin/teams` mit `{ teamName, poEmail, poName }`
5. Backend:
   - Erstellt `Team`-Entity (+ Auto-Backlog in derselben Transaktion)
   - Erstellt `TeamInvitation` mit UUID-Token, Ablaufzeit 7 Tage, `teamRole = PRODUCT_OWNER`
   - Sendet E-Mail an `poEmail` mit Deep-Link: `actor://invite/<token>`
6. Frontend zeigt Erfolgsmeldung: „Team „XY" erstellt — Einladung an po@example.com gesendet."
7. Team erscheint in der Liste

**Fehlerbehandlung:**
- Offene Einladung für diese E-Mail existiert bereits → 409, Fehlermeldung im Modal
- E-Mail-Versand schlägt fehl → Team wird trotzdem erstellt (fail-soft, Warning im Log)

**Einladungslink-Format:**
```
actor://invite/<uuid-token>
```
Electron registriert `actor://` als Custom Protocol und leitet den Token an die App weiter.

---

## UC-A3: PO akzeptiert Einladung (Registrierung)

**Akteur:** Product Owner (erhält E-Mail)

### Ablauf

1. PO öffnet ACTOR App (oder klickt den Deep-Link)
2. App startet → empfängt Deep-Link-Token via `window.electron.getPendingInviteToken()`
   → App-State wechselt zu `accept-invitation`
3. `AcceptInvitation.tsx` lädt Einladungsdaten: `GET /api/v1/invitations/<token>`
   → zeigt: Einlader-Name, Team-Name, zugewiesene Rolle (PRODUCT_OWNER), E-Mail-Adresse
4. Falls Token abgelaufen → Fehlermeldung „Einladungslink abgelaufen"
5. PO gibt Passwort + Passwort-Bestätigung ein (min. 8 Zeichen)
6. Klickt „Konto erstellen & beitreten"
7. Frontend → `POST /api/v1/invitations/<token>/accept` mit `{ password }`
8. Backend:
   - Prüft Token-Gültigkeit (nicht abgelaufen, nicht bereits verwendet)
   - Erstellt User mit `role = USER`, `username = poName`
   - Fügt User zu Team hinzu, setzt `team_role = PRODUCT_OWNER`
   - Markiert Einladung als verwendet (`accepted_at = now()`)
   - Gibt JWT zurück
9. Frontend speichert Token → App navigiert zur App-Ansicht des Teams

**Fehlerpfade:**
- Passwörter stimmen nicht überein → Client-Validation, kein API-Call
- Token ungültig → `GET /invitations/<token>` gibt 404 → Fehlermeldung
- Zur E-Mail gibt es schon ein Konto (`accountExists = true`) → Die Maske fragt nach dem Passwort dieses Kontos, ohne Bestätigungsfeld. Stimmt es, tritt das Konto dem Team bei. Ein falsches Passwort ergibt 401; der Link allein meldet niemanden in einem bestehenden Konto an.

---

## UC-A4: Agenten verwalten (Admin)

**Akteur:** Admin
**Route:** `/admin-agents`

### Ablauf

1. Admin navigiert zu „Agenten" in der Sidebar
2. Sieht alle Agenten (geseedet via Flyway V2, oder manuell angelegt) in einer Liste
3. Klickt einen Agenten → öffnet Bearbeitungsformular
4. Kann bearbeiten:
   - **Name** (readonly: der AgentRole-Name)
   - **System-Prompt** (Textarea, Markdown-fähig)
   - **User-Prompt-Template** (Textarea)
   - **MCP-Verbindungen** (Mehrfachauswahl aus vorhandenen McpConnections)
5. Speichert → `PUT /api/v1/agents/{id}` (nur ADMIN)
6. Admin kann neue Agenten erstellen: `POST /api/v1/agents`
7. Admin kann Agenten löschen: `DELETE /api/v1/agents/{id}` (geseedete Agenten sollten nicht gelöscht werden können)

**Sicherheit:**
- Alle schreibenden Agent-Endpoints: `@PreAuthorize("hasRole('ADMIN')")`
- Lesen: alle authentifizierten Benutzer dürfen Agenten lesen (`GET /agents`, `GET /agents/{id}`)

---

## UC-A5: LLM-Einstellungen pro Benutzer verwalten (Admin)

**Akteur:** Admin
**Route:** `/admin-users`

### Ablauf Admin-Seite

1. Admin navigiert zu „Benutzer" in der Sidebar
2. Sieht alle Benutzer (außer sich selbst) in einer Liste:
   - Avatar, Name, E-Mail, Team-Zugehörigkeiten, LLM-Status-Badge (✓ konfiguriert / – fehlt)
3. Admin klickt auf einen Benutzer → öffnet Benutzer-Detail-Panel
4. Panel zeigt:
   - Benutzerprofil (Name, E-Mail, Rolle, Teams)
   - **LLM-Einstellungen-Sektion:**
     - API-URL (z.B. `https://openrouter.ai/api/v1`)
     - API-Key (Eingabefeld, Klartext beim Setzen — wird verschlüsselt gespeichert)
     - Modell (z.B. `anthropic/claude-sonnet-4-6`)
5. Admin klickt „Einstellungen speichern" → `PUT /api/v1/admin/users/{userId}/llm-settings`
6. Backend verschlüsselt API-Key mit AES-256, speichert in `users` Tabelle

**Backend-Endpunkte (alle `@PreAuthorize("hasRole('ADMIN')")`):**

| Method | Path                              | Beschreibung                         |
|--------|-----------------------------------|--------------------------------------|
| GET    | /admin/users                      | Alle Benutzer (ohne ADMIN selbst)    |
| GET    | /admin/users/{userId}             | Benutzer-Detail mit LLM-Status       |
| PUT    | /admin/users/{userId}/llm-settings| API-URL, Key, Modell setzen          |

### Benutzerprofil-Ansicht (User selbst sieht eigene LLM-Settings)

1. User öffnet `/personal` (Profil-Seite)
2. Sektion „LLM-Einstellungen" (nur lesend, nicht editierbar):
   - API-URL: `https://openrouter.ai/api/v1` (Klartext)
   - API-Key: `●●●●●●●●●●●●abcd` (zensiert: alle außer letzten 4 Zeichen)
   - Modell: `anthropic/claude-sonnet-4-6`
3. Falls kein Key gesetzt: Sektion zeigt „Noch nicht konfiguriert — wende dich an den Admin."

**Zensierungsregel:** `key.length > 4 ? '●'.repeat(key.length - 4) + key.slice(-4) : '●●●●'`

**Sicherheitsregel:**
- `GET /users/me` gibt niemals den rohen API-Key zurück
- `hasLlmKey: boolean` signalisiert ob ein Key vorhanden ist
- Der zensierte Key wird nur im Frontend aus dem `openrouterApiKey` (nach Entschlüsselung) berechnet — nicht in der DB gespeichert
- Laut aktuellem Modell: `GET /users/me` gibt `llmModel`, `llmBaseUrl`, `hasLlmKey` zurück (kein Key)
- Ein separater Endpoint `GET /users/me/llm-preview` gibt die zensierten Felder zurück

---

## UC-A6: Admin-Unsichtbarkeit (Querschnittlich)

**Regel:** Der Admin-Account (`role = ADMIN`) ist in keinem Team-Kontext sichtbar oder auswählbar.

### Betroffene Stellen

| Stelle                               | Verhalten                                              |
|--------------------------------------|--------------------------------------------------------|
| `GET /teams/{teamId}/members`        | Filtert User mit `role = ADMIN` heraus                 |
| Assignee-Dropdown (TicketDetail)     | Lädt Team-Mitglieder ohne ADMIN                        |
| Team-Mitglieder-Liste (Personal.tsx) | Kein ADMIN in der Anzeige                              |
| `POST /teams/{teamId}/members`       | Lehnt ab, wenn userId = ADMIN-User                     |
| Sprint-Planning Teilnehmer-Liste     | Kein ADMIN in Auswahl                                  |
| Coder-Agent Assignee-Feld            | Kein ADMIN als möglicher Assignee                      |

**Backend-Implementierung:**
```java
// In TeamService.getMembers() und allen Member-Queries:
members.stream()
    .filter(u -> u.getRole() != UserRole.ADMIN)
    .toList()
```

**Frontend-Implementierung:**
```typescript
// Filterregel überall, wo Benutzer zur Auswahl stehen:
members.filter(m => m.role !== 'ADMIN')
```

---

## Datenbank

Alle Tabellen sind im konsolidierten `V1__init_schema.sql` enthalten — kein separates ALTER TABLE nötig.

### Tabelle: `team_invitations` (in V1)

```sql
CREATE TABLE team_invitations (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id       UUID         NOT NULL REFERENCES teams(id)  ON DELETE CASCADE,
    invited_by_id UUID         REFERENCES users(id) ON DELETE SET NULL,
    email         VARCHAR(255) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    team_role     VARCHAR(30)  NOT NULL DEFAULT 'MEMBER',
    token         UUID         NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    expires_at    TIMESTAMPTZ  NOT NULL,
    accepted_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
```

### Spalten: `users` — LLM-Konfiguration (in V1)

```sql
-- Bereits in V1__init_schema.sql enthalten (kein ALTER TABLE nötig):
openrouter_api_key  TEXT,        -- AES-256 encrypted
llm_model           VARCHAR(100),
llm_base_url        VARCHAR(500)
```

### Flyway-Migrationen (aktuell)

| Migration           | Inhalt                                                                            |
|---------------------|-----------------------------------------------------------------------------------|
| `V1__init_schema.sql` | Vollständiges Schema: alle Tabellen, Indexes, Constraints — kein ALTER TABLE     |
| `V2__seed_data.sql`   | Demo-Daten: 10 Agenten, 13 User, 3 Teams, 9 Sprints, 40+ Tasks (nur für Dev/Demo) |

**Produktiv-Deployment:** Nur V1 ausführen. Admin wird über `WelcomeScreen` (`POST /system/setup`) angelegt. V2 ist optional und enthält Demo-Daten.

---

## API-Contracts (Neu / Geändert)

### System

```
GET  /system/setup-status   (public)
→ { "adminExists": boolean }

POST /system/setup           (public, nur einmalig nutzbar)
Body: { "username": "Max Muster", "email": "admin@example.com", "password": "secret123" }
→ AuthResponse (JWT + UserDto mit role=ADMIN)
```

### Admin — Teams

```
GET  /admin/teams            (ADMIN)
→ TeamDto[]

POST /admin/teams            (ADMIN)
Body: { "teamName": "Backend Team", "poEmail": "po@example.com", "poName": "Max Muster" }
→ TeamDto
```

### Admin — Benutzer & LLM

```
GET  /admin/users            (ADMIN)
→ AdminUserDto[]             (id, email, username, teams[], hasLlmKey, llmModel, llmBaseUrl)

GET  /admin/users/{userId}   (ADMIN)
→ AdminUserDto

PUT  /admin/users/{userId}/llm-settings  (ADMIN)
Body: { "llmBaseUrl": "...", "apiKey": "sk-...", "llmModel": "..." }
→ 204 No Content
```

### Einladungen (bereits implementiert)

```
GET  /invitations/{token}            (public)
→ InvitationDto (teamName, inviterName, email, teamRole, expired, expiresAt, accountExists)

POST /invitations/{token}/accept     (public)
Body: { "password": "secret123" }   (bestehendes Konto: dessen Passwort, sonst 401)
→ AuthResponse

POST /teams/{teamId}/invitations     (TEAM_ADMIN oder ADMIN)
Body: { "email": "...", "name": "...", "teamRole": "SCRUM_MASTER" }
→ InvitationDto
```

### Benutzer — eigenes LLM-Preview

```
GET  /users/me/llm-preview           (authenticated)
→ { "llmBaseUrl": "https://...", "apiKeyMasked": "●●●●abcd", "llmModel": "..." }
→ null falls kein Key konfiguriert
```

---

## Electron: Deep-Link Registrierung

```typescript
// main/index.ts
app.setAsDefaultProtocolClient('actor')

app.on('open-url', (event, url) => {
  event.preventDefault()
  const token = url.replace('actor://invite/', '')
  mainWindow?.webContents.send('invitation-received', token)
})
```

IPC-Expose im Preload:
```typescript
onInvitation: (cb: (token: string) => void) =>
  ipcRenderer.on('invitation-received', (_e, token) => cb(token)),
getPendingInviteToken: () => ipcRenderer.invoke('get-pending-invite-token'),
```

---

## Implementierungsreihenfolge

1. **DB** — Schema bereits vollständig in V1 (inkl. invitations + LLM-Spalten). Keine neuen Migrationen nötig.
2. **Backend** — `GET /system/setup-status` + `POST /auth/setup`
3. **Backend** — `GET /admin/users`, `PUT /admin/users/{id}/llm-settings`
4. **Backend** — Admin-Filter in `TeamService.getMembers()`
5. **Frontend** — `WelcomeScreen.tsx` (first-run admin setup)
6. **Frontend** — App-State `first-run` in `App.tsx`
7. **Frontend** — Admin-Sidebar: Agenten + Benutzer-Einträge
8. **Frontend** — `AdminAgents.tsx` (Agent CRUD)
9. **Frontend** — `AdminUsers.tsx` (User-Liste + LLM-Settings)
10. ~~**Frontend** — `Personal.tsx`: LLM-Preview-Sektion~~ (entfernt — LLM-Settings nur im Admin-Bereich)
11. **Frontend** — Assignee/Member-Picker: `role !== 'ADMIN'` Filter
12. **Electron** — Custom Protocol `actor://` registrieren
