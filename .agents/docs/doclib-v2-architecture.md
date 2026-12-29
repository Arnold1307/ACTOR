# DocLib v2 — Solution Architecture

## Vision

Obsidian/Moraya-ähnliche Dokumentations-Umgebung innerhalb ACTOR:
- **Markdown-first**: Alle Inhalte werden als Markdown gespeichert und editiert
- **Wiki-Links**: `[[Dokumentname]]` verknüpft Dokumente untereinander, clickable in der Vorschau
- **Split-View-Editor**: Links CodeMirror-Editor, rechts Live-Vorschau
- **Konvertierung**: PDF, DOCX, TXT → Markdown beim Upload
- **Scoped File-Tree**: Alle Dateien nach Scope (Team / Gruppe / Persönlich) hierarchisch angezeigt
- **Task-Referenzen**: Dokumente können Tasks zugewiesen werden
- **Agent-Kontext**: Ausgewählte Dokumente werden dem Agenten mitgegeben

---

## 1. Domain Model — Erweiterungen

### 1.1 `Document` Entity (enhance)

Neue Felder zusätzlich zu den bestehenden (`id`, `title`, `scope`, `groupName`, `content`, `sourceType`, `fileUrl`, `team`, `createdBy`, `createdAt`):

```
markdownContent  TEXT      — kanonischer Markdown-Inhalt (ersetzt "content" für TEXT-Docs)
folderPath       VARCHAR   — z.B. "Backend/API" für Ordnerstruktur (nullable = root)
originalFormat   ENUM      — MD | PDF | DOCX | TXT | DOC
wikiLinks        TEXT[]    — geparste [[Link-Namen]] aus markdownContent
```

**Migrationsregel:** Bestehende `content`-Werte → `markdownContent` kopieren, `originalFormat` = MD.

### 1.2 `DocumentLink` Entity (new)

Explizite Kanten im Wissens-Graph:

```sql
CREATE TABLE document_links (
  source_doc_id UUID REFERENCES documents(id) ON DELETE CASCADE,
  target_doc_id UUID REFERENCES documents(id) ON DELETE CASCADE,
  PRIMARY KEY (source_doc_id, target_doc_id)
);
CREATE INDEX idx_document_links_target ON document_links(target_doc_id);
```

### 1.3 `TaskDocument` Join-Table (new)

M:N zwischen Tasks und Dokumenten (aktuell nur N:1 im Domainmodell):

```sql
CREATE TABLE task_documents (
  task_id      UUID REFERENCES tasks(id)     ON DELETE CASCADE,
  document_id  UUID REFERENCES documents(id) ON DELETE CASCADE,
  PRIMARY KEY (task_id, document_id)
);
```

---

## 2. Backend — Neue Services

### 2.1 `MarkdownConversionService`

**Package:** `com.actor.collaboration.document`

```java
public interface MarkdownConversionService {
    String toMarkdown(InputStream stream, OriginalFormat format);
}
```

**Implementierung:**

| Format | Bibliothek               | Strategie                                   |
|--------|--------------------------|---------------------------------------------|
| PDF    | Apache PDFBox 3.x        | `PDDocument.load()` → `PDFTextStripper` → Abschnitte als MD-Paragraphen |
| DOCX   | Apache POI 5.x (poi-ooxml) | `XWPFDocument` → Paragraphe traversieren, Überschriften → `##`, Listen → `- ` |
| DOC    | Apache POI (HWPF)        | `HWPFDocument` → `WordExtractor`            |
| TXT    | —                        | 1:1 weitergeben                             |
| MD     | —                        | 1:1 weitergeben                             |

**Maven-Dependencies:**
```xml
<dependency>
    <groupId>org.apache.pdfbox</groupId>
    <artifactId>pdfbox</artifactId>
    <version>3.0.2</version>
</dependency>
<dependency>
    <groupId>org.apache.poi</groupId>
    <artifactId>poi-ooxml</artifactId>
    <version>5.3.0</version>
</dependency>
```

**Wichtig:** Keine externen Dienste — Konvertierung läuft lokal und offline im Backend.

### 2.2 `WikiLinkService`

**Package:** `com.actor.collaboration.document`

```java
public class WikiLinkService {
    private static final Pattern WIKI_LINK = Pattern.compile("\\[\\[([^\\]]+)\\]\\]");

    public List<String> extractLinkNames(String markdown);
    public void rebuildLinks(Document source, UUID teamId);  // Löscht alte Links, baut neu
    public Optional<Document> resolveByName(String name, UUID teamId, DocumentScope scope);
}
```

`rebuildLinks` wird nach jedem `DocumentService.save()` aufgerufen (synchron, kein Event).

### 2.3 `DocumentGraphService`

```java
public class DocumentGraphService {
    List<DocumentDto> getForwardLinks(UUID docId);   // Dokumente, auf die dieses verweist
    List<DocumentDto> getBacklinks(UUID docId);      // Dokumente, die auf dieses verweisen
}
```

---

## 3. REST API — Neue/Geänderte Endpoints

Basis: `GET /api/v1/teams/{teamId}/documents` (bereits vorhanden)

### Neue Endpoints

```
GET  /teams/{teamId}/documents/tree
     → DocumentTreeNode[] (Ordnerstruktur, gruppiert nach scope + folderPath)

GET  /teams/{teamId}/documents/{id}
     → DocumentDto (jetzt mit markdownContent + wikiLinks)

PUT  /teams/{teamId}/documents/{id}
     Body: { title, markdownContent, folderPath }
     → Speichert, re-parst Wiki-Links, re-indexiert RAG

GET  /teams/{teamId}/documents/{id}/links
     → { forward: DocumentDto[], backlinks: DocumentDto[] }

GET  /teams/{teamId}/documents/resolve?name=APIDesign&scope=TEAM
     → DocumentDto | 404  (für Wiki-Link-Navigation aus dem Frontend)

POST /teams/{teamId}/documents (multipart — bestehend, enhanced)
     → Erkennt Format automatisch, konvertiert zu Markdown

PATCH /tasks/{taskId}/documents
     Body: { documentIds: string[] }
     → Setzt die angehängten Dokumente (ersetzt vorherige Liste)

GET  /tasks/{taskId}/documents
     → DocumentDto[]
```

### Geändertes `POST /tasks/{taskId}/agent-message`

```json
{
  "userMessage": "Analysiere die Architektur",
  "documentIds": ["uuid1", "uuid2"]   ← NEU, optional
}
```

---

## 4. Agent-Kontext-Injektion

Im `PromptBuilder` (Phase 3.3) wird nach dem RAG-Kontext ein zweiter Block eingefügt:

```
[System Prompt]
{agent.systemPrompt}

[RAG Context]
Relevanter Kontext:
[Quelle: Task #42] ...

[Attached Documents]           ← NEU
### API Design Guide
{doc1.markdownContent}

### Security Konzept
{doc2.markdownContent}

[User Message]
{task.title} ...
```

**Token-Budget:** Jedes angehängte Dokument wird auf max. 2000 Zeichen gekürzt (mit Hinweis), um `max_tokens` nicht zu sprengen. Kürzung am letzten vollständigen Satz vor dem Limit.

---

## 5. Frontend — Komponentenarchitektur

### 5.1 Neues Layout der DocLib-Page

```
┌─────────────────────────────────────────────────────────────┐
│  DocLib                                              [+ Neu] │
│                                                              │
│ ┌──────────────────┐ ┌──────────────────────────────────┐  │
│ │ FILE TREE        │ │ EDITOR / VIEWER                  │  │
│ │                  │ │                                  │  │
│ │ ▼ Team           │ │ ┌──── EDITOR ────┬── PREVIEW ─┐ │  │
│ │   └ Backend/     │ │ │ # API Design   │ API Design  │ │  │
│ │       API Design │ │ │                │             │ │  │
│ │       Security   │ │ │ [[Security]]   │ [[Security]]│ │  │
│ │   └ Frontend/    │ │ │ wird zu...     │ (clickable) │ │  │
│ │ ▼ Gruppe         │ │ └────────────────┴─────────────┘ │  │
│ │ ▼ Persönlich     │ │                                  │  │
│ │                  │ │ BACKLINKS                        │  │
│ │ [Upload]         │ │  ← verknüpft von: Security.md   │  │
│ └──────────────────┘ └──────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

### 5.2 Neue Komponenten

```
collaboration/
├── Documentation.tsx          ← ERSETZEN: neues Shell-Layout (3-Spalten)
├── DocFileTree.tsx            ← NEU: Ordner/Datei-Baum mit Scope-Tabs
├── DocEditor.tsx              ← NEU: Split-View CodeMirror / react-markdown
├── DocGraphPanel.tsx          ← NEU: Backlinks + Forwardlinks
├── WikiLinkRenderer.tsx       ← NEU: custom Link-Renderer für react-markdown
├── DocUploadModal.tsx         ← NEU: Modal für Upload + Scope-Auswahl
└── documents.ts               ← ERWEITERN: neue API-Funktionen
```

### 5.3 `DocFileTree.tsx`

```tsx
// Gruppiert Dokumente: scope → folderPath → Dateiname
// Klick auf Datei → selectedDocId in lokalem State setzen
// Drag-to-folder (optional Phase 2)
// Scope-Tabs oben: Team | Gruppe | Persönlich
```

### 5.4 `DocEditor.tsx`

**Libraries:**

```json
{
  "@codemirror/state": "^6",
  "@codemirror/view": "^6",
  "@codemirror/lang-markdown": "^6",
  "@codemirror/theme-one-dark": "^6",
  "react-markdown": "^9",
  "remark-gfm": "^4",
  "rehype-highlight": "^7"
}
```

**Layout:** `flex-row` — linke Hälfte Editor, rechte Hälfte Vorschau. Toggle-Button oben rechts für: `Split | Editor | Vorschau`.

**Auto-Save:** Debounce 1500ms → `PUT /documents/{id}` bei Änderung. Kein manuelles Speichern nötig.

**Wiki-Link-Autocomplete:** CodeMirror-Extension, die bei `[[` eine Dropdown-Liste der Dokumente des Teams anzeigt (via bereits geladene `documents`-Liste aus dem Store).

### 5.5 `WikiLinkRenderer.tsx`

```tsx
// Wird als custom `a`-Renderer in react-markdown übergeben
// Erkennt: href="[[Dokumentname]]"
// Klick → GET /documents/resolve?name=...&scope=... → navigate to doc
// Style: lila/blau underline wie Obsidian, unterschiedlich von normalen Links
```

### 5.6 `DocGraphPanel.tsx`

```tsx
// Unterhalb des Editors, eingeklappt/ausgeklappt
// Zeigt: "Verlinkungen (3)" → aufklappen → Liste der ForwardLinks
// Zeigt: "Wird referenziert von (2)" → aufklappen → Liste der Backlinks
// Jeder Eintrag = klickbare Datei → öffnet das Dokument
```

### 5.7 Task-Dokument-Picker (in `TaskDetail.tsx`)

```
┌─ Anhänge ──────────────────────────────────────┐
│  [🔍 Dokument suchen...]                       │
│                                                 │
│  ● API Design Guide      [×]                   │
│  ● Security Konzept      [×]                   │
│                                                 │
│  → Diese Dokumente werden dem Agenten mitgegeben│
└─────────────────────────────────────────────────┘
```

Suche innerhalb der bereits geladenen Team-Dokumente (kein Extra-Request). Chips mit `[×]` zum Entfernen.

---

## 6. Daten-Flow: Dokument öffnen via Wiki-Link

```
User klickt [[Security Konzept]] in der Vorschau
        │
        ▼
WikiLinkRenderer.onClick(linkName)
        │
        ▼
GET /teams/{teamId}/documents/resolve?name=Security+Konzept&scope=TEAM
        │
        ├── 200 → document.id gefunden
        │          DocLib-State: selectedDocId = document.id
        │          → DocEditor lädt Inhalt
        │
        └── 404 → Toast "Dokument nicht gefunden — erstellen?"
                   Klick → DocUploadModal mit vorausgefülltem Titel
```

---

## 7. Daten-Flow: Datei hochladen + konvertieren

```
User wählt "API_Design.pdf" + Scope "Team"
        │
        ▼
POST /teams/{teamId}/documents  (multipart)
  - file: API_Design.pdf
  - title: "API Design Guide"
  - scope: TEAM
        │
        ▼
DocumentController.upload()
  → MarkdownConversionService.toMarkdown(stream, PDF)
  → Document { markdownContent: "...", originalFormat: PDF }
  → WikiLinkService.rebuildLinks(doc, teamId)
  → EmbeddingService.embed(markdownContent) → pgvector
  → return DocumentDto
        │
        ▼
Frontend: Datei erscheint sofort im FileTree
          Editor öffnet sich mit dem konvertierten Markdown
          User kann nachbearbeiten
```

---

## 8. Flyway-Migrationen

### `V12__doclib_v2.sql`

```sql
-- Typ-Enum erweitern
ALTER TYPE original_format ADD VALUE IF NOT EXISTS 'MD';
ALTER TYPE original_format ADD VALUE IF NOT EXISTS 'PDF';
ALTER TYPE original_format ADD VALUE IF NOT EXISTS 'DOCX';
ALTER TYPE original_format ADD VALUE IF NOT EXISTS 'DOC';
ALTER TYPE original_format ADD VALUE IF NOT EXISTS 'TXT';

-- Document-Felder erweitern
ALTER TABLE documents
  ADD COLUMN IF NOT EXISTS markdown_content TEXT,
  ADD COLUMN IF NOT EXISTS folder_path VARCHAR(500),
  ADD COLUMN IF NOT EXISTS original_format VARCHAR(20) DEFAULT 'MD',
  ADD COLUMN IF NOT EXISTS wiki_links TEXT[] DEFAULT '{}';

-- Bestehende TEXT-Dokumente migrieren
UPDATE documents
  SET markdown_content = content,
      original_format = 'MD'
  WHERE source_type = 'TEXT';

-- Wiki-Link-Graph
CREATE TABLE IF NOT EXISTS document_links (
  source_doc_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
  target_doc_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
  PRIMARY KEY (source_doc_id, target_doc_id)
);
CREATE INDEX IF NOT EXISTS idx_document_links_target ON document_links(target_doc_id);
CREATE INDEX IF NOT EXISTS idx_documents_scope_team ON documents(team_id, scope);
CREATE INDEX IF NOT EXISTS idx_documents_folder ON documents(folder_path) WHERE folder_path IS NOT NULL;
```

### `V13__task_documents.sql`

```sql
CREATE TABLE IF NOT EXISTS task_documents (
  task_id     UUID NOT NULL REFERENCES tasks(id)     ON DELETE CASCADE,
  document_id UUID NOT NULL REFERENCES documents(id) ON DELETE CASCADE,
  PRIMARY KEY (task_id, document_id)
);
CREATE INDEX IF NOT EXISTS idx_task_documents_task ON task_documents(task_id);
```

---

## 9. Implementierungsreihenfolge

### Phase A — Backend Foundation (1–2 Tage)
1. `V12__doclib_v2.sql` + `V13__task_documents.sql` Migrationen
2. `MarkdownConversionService` (PDF + DOCX + TXT)
3. `WikiLinkService` (Extraktion + `rebuildLinks`)
4. `DocumentService` erweitern: `save()` ruft `rebuildLinks`, RAG re-index
5. `DocumentController` neue Endpoints (`/tree`, `/resolve`, `/links`)
6. `AgentMessageService`: `documentIds` im Request auswerten, in Prompt injizieren

### Phase B — Frontend Core (2–3 Tage)
7. `documents.ts` API-Funktionen erweitern
8. `DocFileTree.tsx` (Scope-Tabs + Ordnerbaum)
9. `DocEditor.tsx` (CodeMirror + react-markdown Split-View + Auto-Save)
10. `WikiLinkRenderer.tsx` (custom link handler)
11. `Documentation.tsx` komplett neu aufbauen (Shell mit FileTree + DocEditor)

### Phase C — Advanced Features (1–2 Tage)
12. `DocGraphPanel.tsx` (Backlinks + Forwardlinks)
13. Wiki-Link-Autocomplete in CodeMirror (`[[` → Dropdown)
14. `DocUploadModal.tsx` (Upload mit Scope-Auswahl + Titel)
15. Task-Dokument-Picker in `TaskDetail.tsx`
16. `PATCH /tasks/{taskId}/documents` Endpoint

---

## 10. Permissions (unverändert vom bestehenden Modell)

| Scope     | Lesen          | Schreiben             |
|-----------|----------------|-----------------------|
| COMPANY   | alle Mitglieder | alle Mitglieder       |
| TEAM      | alle Mitglieder | TEAM_ADMIN            |
| GROUP     | alle Mitglieder | alle Mitglieder       |
| PERSONAL  | nur Eigentümer  | nur Eigentümer        |

---

## 11. Key Design Decisions (ADRs)

### ADR-1: Markdown als kanonisches Format
**Entscheidung:** Alle Inhalte werden intern als Markdown gespeichert. PDF/DOCX werden beim Upload konvertiert, das Original bleibt zusätzlich als Datei erhalten.
**Grund:** Einheitliches Editier-/RAG-/Export-Format. Keine Rendering-Komplexität zur Laufzeit.

### ADR-2: Wiki-Links über Namen, nicht UUIDs
**Entscheidung:** `[[Dokumentname]]` nicht `[[uuid]]`.
**Grund:** Lesbarkeit für den Autor, Konsistenz mit Obsidian-Konvention. Beim Rename → Links bleiben auf altem Namen (expliziter Hinweis im UI: "2 Links zeigen auf diesen Namen — umbenennen?").

### ADR-3: Auto-Save mit Debounce, kein explizites Speichern
**Entscheidung:** 1500ms Debounce nach letzter Tastatureingabe → automatisches PUT.
**Grund:** UX analog Obsidian/Notion — kein "Speichern vergessen".
**Risiko:** Verlust beim sofortigen Schließen → "Speicherindikator" (Punkt oben im Editor).

### ADR-4: Lokale Konvertierung (kein externer Service)
**Entscheidung:** PDFBox + POI laufen im Spring Boot Prozess.
**Grund:** ACTOR ist ein Desktop-Tool, Datenschutz ist zentral. Keine Daten an externe Konvertierungs-APIs.

### ADR-5: CodeMirror 6, nicht Monaco
**Entscheidung:** CodeMirror 6 für den Markdown-Editor.
**Grund:** Monaco ist für Code-Editing optimiert, sehr groß (Bundle-Size). CodeMirror ist leichtgewichtig, hat exzellente Markdown-Extension, gut erweiterbar für `[[` Autocomplete.
