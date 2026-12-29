# New Electron View

Erstelle eine neue Seite/View im Electron Frontend für: $ARGUMENTS

## Schritte

1. **Page-Komponente** anlegen in `frontend/src/renderer/pages/{Name}.tsx`
2. **Route** registrieren im Router
3. **Sidebar-Eintrag** hinzufügen falls es ein Hauptbereich ist (`components/Sidebar.tsx`)
4. **API-Anbindung** — axios-Call in `renderer/api/` definieren
5. **IPC** falls Main-Prozess-Zugriff nötig — Channel in `preload/index.ts` exponieren

## Regeln

- TypeScript strict — keine `any`
- Kein direkter `window.require` oder Node.js-Zugriff im Renderer
- API-Calls immer über `renderer/api/`-Modul, nicht direkt mit axios
- Tailwind CSS für Styling
- Lade- und Fehlerzustände immer behandeln
- Orientiere dich an der UI-Struktur in `/frontend/CLAUDE.md`
