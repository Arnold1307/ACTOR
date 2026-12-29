---
name: actor-ipc-bridge
description: "IPC-Kanal in ACTOR anlegen oder ändern – Electron main, preload, window.electron, Dateizugriff, externer Link, Prozessstart, Deep-Link."
---

# IPC-Brücke

Der Renderer gilt als **nicht vertrauenswürdig**: Er zeigt Texte aus Tickets, Repos und KI-Antworten. Jeder Kanal prüft deshalb im Main-Prozess.

1. Zuerst prüfen, ob das Backend die Aufgabe übernehmen kann. IPC nur für Betriebssystem, Fenster, Dateien und sicheren Speicher.
2. Drei Stellen gemeinsam ändern: Handler in `frontend/src/main/index.ts`, schmale Funktion in `frontend/src/preload/index.ts`, Typ in `frontend/src/renderer/src/env.d.ts`. `ipcRenderer` selbst bleibt im Preload.
3. Eingaben im Handler prüfen, TypeScript-Typen gelten zur Laufzeit nicht:
   - Pfad: auflösen, dann mit dem erlaubten Ordner **einschließlich Trennzeichen** vergleichen (`/projekt` erlaubt nicht `/projekt-alt`), Verknüpfungen bedenken.
   - Link nach außen: nur `https:` (und bewusst `mailto:`).
   - Prozess: `spawn` mit Argumentliste und Zeitlimit.
4. Token bleiben im Main-Prozess-Speicher; Fehlermeldungen enthalten weder Token noch vollständige Umgebungen.
5. Listener geben eine Funktion zum Abmelden zurück.

Fertig, wenn gültige, ungültige und bösartige Eingabe getestet oder von Hand geprüft und im PR genannt sind; danach Skill `actor-verify`.
