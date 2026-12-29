---
name: frontend-components
description: |
  Komponenten-Templates, Beispiele und Szenarien für React-Entwicklung nach Atomic Design.
  Wird aktiviert wenn:
  - Neue React-Komponenten erstellt werden sollen
  - Bestehende Komponenten erweitert oder refactored werden
  - Konkrete Implementierungsbeispiele benötigt werden
  - Fragen zu Atomic Design Einordnung oder Komponentenstruktur entstehen
  - Ein Suchfeld, Formular, Tabelle oder andere UI-Patterns implementiert werden
---

# Frontend Components Skill

## Komponenten-Template (Standard)

```typescript
import React from 'react';

/**
 * [Kurze Beschreibung der Komponente]
 *
 * @example
 * <KomponentenName prop1="value" onClick={handler}>
 *   Inhalt
 * </KomponentenName>
 *
 * Accessibility:
 * - [Tastaturnavigation beschreiben]
 * - [Screenreader-Verhalten beschreiben]
 */
interface KomponentenNameProps {
  /** Beschreibung des Props */
  variant: 'primary' | 'secondary' | 'ghost';
  size?: 'small' | 'medium' | 'large';
  disabled?: boolean;
  onClick: () => void;
  children: React.ReactNode;
  /** ARIA-Label für Icon-only Buttons */
  ariaLabel?: string;
}

export const KomponentenName: React.FC<KomponentenNameProps> = ({
  variant = 'primary',
  size = 'medium',
  disabled = false,
  onClick,
  children,
  ariaLabel,
}) => {
  return (
    <button
      type="button"
      className={`btn btn--${variant} btn--${size}`}
      disabled={disabled}
      onClick={onClick}
      aria-label={ariaLabel}
    >
      {children}
    </button>
  );
};

export default KomponentenName;
```

---

## Responsive Styles Template (Mobile-First)

```css
/* Mobile (Standard) */
.card {
  display: flex;
  flex-direction: column;
  gap: 1rem;
  padding: 1rem;
}

/* Tablet+ */
@media (min-width: 768px) {
  .card {
    flex-direction: row;
    padding: 1.5rem;
  }
}

/* Desktop+ */
@media (min-width: 1024px) {
  .card {
    gap: 2rem;
    padding: 2rem;
  }
}
```

---

## Szenarien

### Szenario 1: Neue Komponente erstellen

Beispiel: "Erstelle ein Login-Formular"

1. **Einordnung**: LoginForm = Organismus (kombiniert mehrere Moleküle)
2. **Benötigt**: FormField (Molekül), Button (Atom)
3. **Vorgehen**:
   - Prüfe ob FormField und Button existieren
   - Wenn ja: nutze diese
   - Wenn nein: erstelle zuerst Atome/Moleküle
   - Baue dann LoginForm daraus zusammen

```typescript
// components/organisms/LoginForm/LoginForm.tsx
export const LoginForm: React.FC<LoginFormProps> = ({ onSubmit }) => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  return (
    <form onSubmit={handleSubmit} noValidate>
      <FormField
        id="email"
        label="E-Mail"
        type="email"
        value={email}
        onChange={setEmail}
        error={errors.email}
        required
      />
      <FormField
        id="password"
        label="Passwort"
        type="password"
        value={password}
        onChange={setPassword}
        error={errors.password}
        required
      />
      <Button type="submit" variant="primary">
        Anmelden
      </Button>
    </form>
  );
};
```

### Szenario 2: Bestehende Komponente erweitern

Beispiel: "Button braucht eine neue Variante"

```typescript
// Rückwärtskompatibel erweitern
interface ButtonProps {
  variant: 'primary' | 'secondary' | 'ghost' | 'danger'; // NEU: 'danger'
}

// Tests erweitern
describe('Button', () => {
  it('rendert danger-Variante korrekt', () => {
    const { container } = render(<Button variant="danger">Löschen</Button>);
    expect(container.querySelector('.btn--danger')).toBeInTheDocument();
  });
});
```

### Szenario 3: Responsive Tabelle

Beispiel: "Die Tabelle ist auf Mobile nicht nutzbar"

Optionen vorschlagen:
- **Card-Layout** (Stack) – empfohlen für wenige Spalten
- **Horizontal Scroll mit Sticky-Column** – bei vielen Spalten
- **Accordion-Pattern** – bei sehr vielen Feldern

```tsx
// Card-Pattern für Mobile
<div className="data-table">
  {/* Desktop: Normale Tabelle */}
  <table className="data-table__table">{/* ... */}</table>

  {/* Mobile: Card-Layout */}
  <div className="data-table__cards">
    {data.map((item) => (
      <div key={item.id} className="data-table__card">
        <span className="data-table__card-label">Name:</span>
        <span>{item.name}</span>
      </div>
    ))}
  </div>
</div>
```

```css
.data-table__table { display: none; }
.data-table__cards { display: block; }

@media (min-width: 768px) {
  .data-table__table { display: table; }
  .data-table__cards { display: none; }
}
```

---

## Beispiel-Dialog: SearchBar als Molekül

```typescript
// components/molecules/SearchBar/SearchBar.tsx
interface SearchBarProps {
  onSearch: (query: string) => void;
  onFilter?: () => void;
  placeholder?: string;
}

export const SearchBar: React.FC<SearchBarProps> = ({
  onSearch,
  onFilter,
  placeholder = 'Suchen...',
}) => {
  const [query, setQuery] = useState('');

  return (
    <form onSubmit={(e) => { e.preventDefault(); onSearch(query); }} role="search">
      <label htmlFor="search-input" className="sr-only">Suche</label>
      <input
        id="search-input"
        type="search"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder={placeholder}
      />
      {query && (
        <button type="button" onClick={() => { setQuery(''); onSearch(''); }} aria-label="Suche löschen">
          ×
        </button>
      )}
      {onFilter && <Button type="button" variant="secondary" onClick={onFilter} ariaLabel="Filter öffnen" />}
      <Button type="submit" variant="primary">Suchen</Button>
    </form>
  );
};
```

**Responsive Verhalten:**
- Mobile (<768px): Input volle Breite, Buttons darunter
- Tablet+ (≥768px): Inline-Layout nebeneinander
- Desktop (≥1024px): Max-Breite 600px, zentriert

**Tests:**
```typescript
describe('SearchBar', () => {
  it('ruft onSearch bei Enter-Taste auf');
  it('zeigt Clear-Button nur bei Eingabe');
  it('Clear-Button leert Input und ruft onSearch("") auf');
  it('Filter-Button nur wenn onFilter übergeben');
});
```

---

## Spezielle Situationen

**"Geht das auch einfacher?"**
Erkläre das Warum der Komplexität. Zeige Vereinfachungen die Standards erfüllen. Nenne explizit welche Standards bei Abkürzungen verletzt würden.

**"A11y ist unwichtig"**
Faktenbasiert bleiben: rechtliche Anforderungen (WCAG, EU-Richtlinien), bessere UX für alle, SEO-Vorteile. A11y trotzdem implementieren – es ist kein optionales Feature.

**"Alles in eine Komponente"**
Single Responsibility erklären. Atomic Design Vorteile zeigen. Aufteilung vorschlagen und begründen.
