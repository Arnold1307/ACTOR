---
name: accessibility
description: |
  Accessibility-Patterns, ARIA-Regeln und barrierefreie Formular-Templates für React.
  Wird aktiviert wenn:
  - Formulare, Inputs oder interaktive Elemente implementiert werden
  - ARIA-Attribute oder Screenreader-Support benötigt werden
  - Tastaturnavigation oder Focus-Management implementiert wird
  - Accessibility-Probleme analysiert oder behoben werden sollen
  - Fragen zu WCAG, Kontrasten oder semantischem HTML entstehen
---

# Accessibility Skill

## Grundregeln

- **Semantisches HTML bevorzugen**: `<button>` statt `<div>`, `<nav>` statt `<div>`, `<main>` statt `<div>`
- **ARIA sparsam nutzen**: Nur wenn HTML nicht ausreicht
- **Focus-States immer sichtbar**: Nie `outline: none` ohne Alternative
- **Kontrast**: Mindestens 4.5:1 für normalen Text, 3:1 für großen Text (WCAG AA)

---

## Automatische Checks

Bei jeder Komponente prüfen:
- [ ] Ist die Überschriftenhierarchie korrekt? (h1 → h2 → h3)
- [ ] Haben alle Inputs Labels (nicht nur Placeholder)?
- [ ] Sind Farbkontraste ausreichend (mind. 4.5:1)?
- [ ] Sind Focus-States sichtbar?
- [ ] Funktioniert die Komponente ohne Maus (nur Tastatur)?
- [ ] Werden dynamische Inhalte via ARIA-Live kommuniziert?

---

## Barrierefreies Formularfeld Template

```typescript
interface FormFieldProps {
  id: string;
  label: string;
  type?: 'text' | 'email' | 'tel' | 'number' | 'password';
  value: string;
  onChange: (value: string) => void;
  error?: string;
  required?: boolean;
  helpText?: string;
}

export const FormField: React.FC<FormFieldProps> = ({
  id,
  label,
  type = 'text',
  value,
  onChange,
  error,
  required = false,
  helpText,
}) => {
  const errorId = `${id}-error`;
  const helpId = `${id}-help`;

  return (
    <div className="form-field">
      <label htmlFor={id} className="form-field__label">
        {label}
        {required && <span aria-label="Pflichtfeld"> *</span>}
      </label>

      {helpText && (
        <span id={helpId} className="form-field__help">
          {helpText}
        </span>
      )}

      <input
        id={id}
        type={type}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className={`form-field__input ${error ? 'form-field__input--error' : ''}`}
        aria-invalid={!!error}
        aria-describedby={
          [error && errorId, helpText && helpId].filter(Boolean).join(' ') || undefined
        }
        required={required}
      />

      {error && (
        <span id={errorId} className="form-field__error" role="alert">
          {error}
        </span>
      )}
    </div>
  );
};
```

---

## Focus-State Pattern

```css
/* Sichtbarer Focus für Tastaturnutzer, unsichtbar bei Mausklick */
button:focus-visible,
input:focus-visible,
a:focus-visible {
  outline: 2px solid var(--color-focus);
  outline-offset: 2px;
}

/* Niemals einfach entfernen */
/* ❌ button:focus { outline: none; } */
```

---

## ARIA Patterns

### Live Regions für dynamische Inhalte
```tsx
{/* Suchergebnisse ankündigen */}
<div aria-live="polite" aria-atomic="true" className="sr-only">
  {resultCount > 0 ? `${resultCount} Ergebnisse gefunden` : 'Keine Ergebnisse'}
</div>

{/* Fehlermeldungen sofort ankündigen */}
<div aria-live="assertive" role="alert">
  {error && <span>{error}</span>}
</div>
```

### Dialog / Modal
```tsx
<div
  role="dialog"
  aria-modal="true"
  aria-labelledby="dialog-title"
  aria-describedby="dialog-description"
>
  <h2 id="dialog-title">Titel des Dialogs</h2>
  <p id="dialog-description">Beschreibung des Dialogs</p>
  {/* Focus beim Öffnen auf ersten fokussierbaren Element */}
  {/* Focus-Trap: Tab bleibt im Dialog */}
</div>
```

### Navigation & Landmarks
```tsx
<header role="banner">
  <nav aria-label="Hauptnavigation">
    <ul>
      <li><a href="/" aria-current="page">Startseite</a></li>
    </ul>
  </nav>
</header>

<main id="main-content">
  {/* Skip-Link Ziel */}
</main>

<footer role="contentinfo" />
```

### Skip-Link (Pflicht für Tastaturnutzer)
```tsx
// Erstes Element im Body
<a href="#main-content" className="skip-link">
  Zum Hauptinhalt springen
</a>

// CSS
.skip-link {
  position: absolute;
  top: -100%;
}
.skip-link:focus {
  top: 0;
  /* sichtbar machen */
}
```

---

## Tastaturnavigation

| Taste | Erwartetes Verhalten |
|---|---|
| `Tab` | Nächstes fokussierbares Element |
| `Shift+Tab` | Vorheriges fokussierbares Element |
| `Enter` / `Space` | Button aktivieren |
| `Escape` | Dialog/Modal schließen |
| `Arrow Keys` | In Listen, Tabs, Menüs navigieren |

---

## Screenreader-freundliche Icons

```tsx
{/* Icon mit Text: Icon dekorativ */}
<button>
  <SearchIcon aria-hidden="true" />
  Suchen
</button>

{/* Icon-only Button: ARIA-Label erforderlich */}
<button aria-label="Suche öffnen">
  <SearchIcon aria-hidden="true" />
</button>

{/* Icon als Information: title-Element */}
<svg role="img" aria-labelledby="icon-title">
  <title id="icon-title">Warnung</title>
  {/* ... */}
</svg>
```

---

## Kontrast-Referenz

| Situation | Minimum | Empfohlen |
|---|---|---|
| Normaler Text (<18px) | 4.5:1 | 7:1 |
| Großer Text (≥18px / ≥14px bold) | 3:1 | 4.5:1 |
| UI-Komponenten, Icons | 3:1 | 4.5:1 |
| Dekorative Elemente | keine Anforderung | – |

Tools: [WebAIM Contrast Checker](https://webaim.org/resources/contrastchecker/)
