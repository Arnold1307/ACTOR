---
name: typescript-patterns
description: |
  TypeScript Design Patterns für strikte Typsicherheit: Discriminated Unions, Zod-Schemas,
  Type Guards und typsichere State-Handler.
  Wird aktiviert wenn:
  - Datenmodelle mit bedingten oder abhängigen Feldern definiert werden
  - Zod-Validierungsschemas erstellt oder erweitert werden
  - TypeScript-Fehler durch optionale Felder oder any-Types auftreten
  - Formulardaten mit variablen Strukturen modelliert werden
  - Type Guards oder Narrowing-Logik implementiert wird
  - Interfaces mit boolean-Flags die andere Felder steuern vorkommen
---

# TypeScript Patterns Skill

## Grundregel: Discriminated Unions bei bedingten Feldern

**PFLICHT**: Wenn ein Boolean-Flag oder Enum die Existenz anderer Felder bestimmt,
immer Discriminated Unions statt optionaler Felder verwenden.

**Wann anwenden:**
- Ein Boolean kontrolliert ob andere Felder existieren
- Ein Enum/String-Literal bestimmt unterschiedliche Datenformen
- Optionale Felder haben implizite Abhängigkeiten zueinander

---

## ❌ FALSCH: Optionale Felder mit impliziter Abhängigkeit

```typescript
// Compiler weiß nicht, dass anschlussadresse nur bei true existiert
interface StandortData {
  standort: Location;
  hasAbweichendeAnschlussadresse: boolean;
  anschlussadresse?: { coordinates?: { lat: number; lng: number } };
  entfernungBestaetigt?: boolean;
}

// Führt zu unnötigem Optional Chaining
if (data.hasAbweichendeAnschlussadresse && data.anschlussadresse?.coordinates) {
  // Compiler weiß nicht, dass dies sicher ist
}
```

---

## ✅ RICHTIG: Discriminated Union

```typescript
// Gemeinsame Felder in Basis-Interface
interface StandortBase {
  standort: Location;
}

// Variante OHNE abweichende Anschlussadresse
interface StandortOhneAnschluss extends StandortBase {
  hasAbweichendeAnschlussadresse: false;
}

// Variante MIT abweichender Anschlussadresse
interface StandortMitAnschluss extends StandortBase {
  hasAbweichendeAnschlussadresse: true;
  anschlussadresse: {
    coordinates?: { lat: number; lng: number };
  };
  entfernungBestaetigt: boolean;
}

// Discriminated Union
export type StandortData = StandortOhneAnschluss | StandortMitAnschluss;
```

---

## Type Guards

```typescript
// Type Guard für sauberes Narrowing
export const hasAnschlussadresse = (
  data: StandortData
): data is StandortMitAnschluss =>
  data.hasAbweichendeAnschlussadresse === true;

export const hasNoAnschlussadresse = (
  data: StandortData
): data is StandortOhneAnschluss =>
  data.hasAbweichendeAnschlussadresse === false;

// Verwendung
function processData(data: StandortData) {
  // Variante 1: Direktes Narrowing
  if (data.hasAbweichendeAnschlussadresse === true) {
    console.log(data.anschlussadresse);      // ✅ Typsicher
    console.log(data.entfernungBestaetigt);  // ✅ boolean, nicht undefined
  }

  // Variante 2: Type Guard
  if (hasAnschlussadresse(data)) {
    console.log(data.anschlussadresse.coordinates); // ✅ Typsicher
  }
}
```

---

## Zod-Schema für Discriminated Unions

```typescript
import { z } from 'zod';

const StandortOhneAnschlussSchema = z.object({
  standort: StandortSchema,
  hasAbweichendeAnschlussadresse: z.literal(false),
});

const StandortMitAnschlussSchema = z.object({
  standort: StandortSchema,
  hasAbweichendeAnschlussadresse: z.literal(true),
  anschlussadresse: z.object({
    coordinates: z
      .object({ lat: z.number(), lng: z.number() })
      .optional(),
  }),
  entfernungBestaetigt: z.boolean(),
}).superRefine((data, ctx) => {
  // Validierungslogik nur für diese Variante
  if (data.entfernungBestaetigt === false && data.anschlussadresse.coordinates) {
    ctx.addIssue({
      code: z.ZodIssueCode.custom,
      message: 'Entfernung muss bestätigt werden wenn Koordinaten angegeben',
      path: ['entfernungBestaetigt'],
    });
  }
});

// Discriminated Union Schema
export const StandortSchema = z.discriminatedUnion(
  'hasAbweichendeAnschlussadresse',
  [StandortOhneAnschlussSchema, StandortMitAnschlussSchema]
);

export type StandortData = z.infer<typeof StandortSchema>;
```

---

## Typsicherer State-Handler bei Variantenwechsel

```typescript
const handleCheckboxChange = (checked: boolean) => {
  if (checked) {
    // Wechsel zu Variante MIT Anschluss – alle Felder explizit setzen
    const newData: StandortMitAnschluss = {
      standort: data.standort,
      hasAbweichendeAnschlussadresse: true,
      anschlussadresse: { coordinates: undefined },
      entfernungBestaetigt: false,
    };
    onChange(newData);
  } else {
    // Wechsel zu Variante OHNE Anschluss – überflüssige Felder entfernen
    const newData: StandortOhneAnschluss = {
      standort: data.standort,
      hasAbweichendeAnschlussadresse: false,
    };
    onChange(newData);
  }
};
```

---

## Weitere nützliche Patterns

### Exhaustive Check (alle Varianten abgedeckt)
```typescript
function getLabel(status: NetzanschlussStatus): string {
  switch (status) {
    case 'BEANTRAGT': return 'Beantragt';
    case 'IN_PRUEFUNG': return 'In Prüfung';
    case 'IN_BETRIEB': return 'In Betrieb';
    // ...
    default:
      // Compiler-Fehler wenn ein Case fehlt
      const _exhaustive: never = status;
      throw new Error(`Unbekannter Status: ${_exhaustive}`);
  }
}
```

### Branded Types für IDs
```typescript
// Verhindert Verwechslung von IDs verschiedener Entitäten
type MaLoId = string & { readonly __brand: 'MaLoId' };
type MeLoId = string & { readonly __brand: 'MeLoId' };

const createMaLoId = (id: string): MaLoId => id as MaLoId;

// Compiler-Fehler bei Verwechslung:
function getMessung(meloId: MeLoId) { ... }
getMessung(maLoId); // ❌ Type Error!
```

### Readonly für unveränderliche Daten
```typescript
interface Config {
  readonly apiUrl: string;
  readonly maxRetries: number;
}

// Tiefes Readonly für komplexe Objekte
type DeepReadonly<T> = {
  readonly [P in keyof T]: T[P] extends object ? DeepReadonly<T[P]> : T[P];
};
```

---

## Qualitätschecks Discriminated Unions

- [ ] Diskriminator-Feld identifiziert (boolean, enum, literal)
- [ ] Alle Varianten als eigene Interfaces definiert
- [ ] Type Guards für häufig verwendete Narrowings vorhanden
- [ ] Zod-Schema mit `z.discriminatedUnion()` synchron gehalten
- [ ] State-Handler erzeugen korrekte Varianten (kein Spread mit optionalen Feldern)
- [ ] Kein Optional Chaining `?.` bei bekanntem Zustand nach Narrowing
