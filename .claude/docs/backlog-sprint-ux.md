# Backlog & Sprint UX — Feature Description

## Screen: Backlog (`/backlog`)

### Layout (top → bottom)

1. **Header** — Titel, Task-Anzahl, Filter (Priorität), Buttons "Sprint erstellen" / "Task erstellen"
2. **Sprint-Timeline** — Horizontale Balken-Ansicht aller Sprints; klickbar → öffnet Sprint-Detailseite
3. **Sprint-Karten (Drop-Zones)** — Alle Sprints als klickbare Karten; Tasks per Drag & Drop zuordnen
4. **Backlog-Tabelle** — Nicht zugeordnete Tasks; Zeilen per Drag & Drop in Sprint-Karten verschieben

### Sprint-Timeline

- Zeigt alle Sprints chronologisch als proportionale Balken
- Farbe: Grün = AKTIV, Grau = ABGESCHLOSSEN, Lila = GEPLANT
- Klick auf Balken → navigiert zu `/sprints/:sprintId`

### Sprint-Karten

- Jede Karte ist klickbar → öffnet Sprint-Detailseite
- Status-Badge (AKTIV / GEPLANT / ABGESCHL.)
- Task-Vorschau (max. 5 Chips)
- Drag & Drop: Backlog-Task auf Karte ablegen → Task wird Sprint zugeordnet

### Sprint erstellen (Modal)

Felder:
- **Name** — Pflichtfeld
- **Startdatum** — Datumsauswahl, Standardwert: heute (änderbar!)
- **Dauer** — Schieberegler 1–90 Tage; Enddatum wird berechnet angezeigt

### Backlog-Task erstellen (Modal)

Felder:
- **Beschreibung** — Pflichtfeld; Titel wird automatisch aus den ersten 60 Zeichen generiert
- **Dokument referenzieren** — Optionaler Dropdown aus Team-Dokumenten (nur sichtbar wenn Dokumente vorhanden)

Kein Titelfeld, kein Kommentarfeld im Erstellungs-Dialog.

---

## Screen: Sprint-Detail (`/sprints/:sprintId`)

### Aufbau

- **Header** — Zurück-Button, Sprint-Name, Status-Label, Ziel (optional), Datumsspanne, Task-Anzahl
- **Aktivieren-Button** — Sichtbar wenn Status = GEPLANT; führt `PATCH /sprints/:id/status` aus; mit Fehlerbehandlung
- **Sprint abschließen-Button** — Sichtbar wenn Status = AKTIV + User ist SCRUM_MASTER/ADMIN; navigiert nach Abschluss zu `/sprint-planning/:id`
- **Task-Tabelle** — Alle Sprint-Tasks mit Spalten: Titel, Priorität, Kanban-Spalte, Zugewiesen, Aktion

### "Zurück zum Backlog" Aktion

- Pro Task-Zeile gibt es einen Button "Backlog" mit `CornerUpLeft`-Icon
- Ruft `DELETE /api/v1/teams/:teamId/sprints/:sprintId/tasks/:taskId` auf
- Task wird aus dem Sprint entfernt und dem Team-Backlog hinzugefügt
- Zustandsaktualisierung: optimistisch in Zustand, dann API-Call

---

## Backend-Änderungen

### Neuer Endpunkt

`DELETE /api/v1/teams/{teamId}/sprints/{sprintId}/tasks/{taskId}`
- Verschiebt Task aus Sprint → Backlog
- Permission: `@teamSecurity.isMember`
- Response: `TaskDto` (mit backlogId gesetzt, sprintId null)

### Geänderter Endpunkt

`POST /api/v1/teams/{teamId}/backlog/tasks`
- **`title`** ist jetzt optional; wird aus den ersten 60 Zeichen der `description` generiert
- **`description`** ist jetzt Pflichtfeld
- **`documentId`** (UUID, optional) verknüpft ein Team-Dokument mit dem Task
- `priority` und `column` sind optional (Standardwerte: MEDIUM / REQUIREMENT_ENGINEER)

### Datenbankänderung

`V13__add_task_document_reference.sql`:
```sql
ALTER TABLE tasks
    ADD COLUMN document_id UUID REFERENCES documents(id) ON DELETE SET NULL;
```

### TaskDto-Erweiterung

Neue Felder: `documentId` (UUID), `documentTitle` (String)

---

## Bekannte Einschränkungen

- Timeline skaliert linear zwischen ältestem Startdatum und spätestem Enddatum aller Sprints
- Sprint-Karten zeigen max. 5 Task-Chips in der Vorschau
- Dokument-Dropdown im Task-Modal nur sichtbar, wenn Team bereits Dokumente hat
