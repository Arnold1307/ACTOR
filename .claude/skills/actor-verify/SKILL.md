---
name: actor-verify
description: Verifikations-Leiter für ACTOR — welche Build-/Test-Befehle nach Backend-, Frontend-, Migrations- oder CI-Änderungen laufen müssen und wie ihr Ergebnis gelesen wird. Nutzen vor jedem Commit, vor jeder "fertig"-Meldung und wenn ein Test rot ist.
---

# ACTOR verifizieren

Eine Änderung ist erst fertig, wenn die passende Stufe der Leiter in **diesem** Arbeitsschritt frisch gelaufen ist und ihre Ausgabe als Beleg vorliegt.

## Leiter

Wähle die höchste Stufe, die deine Änderung berührt; die Stufen darunter laufen mit.

| Geändert | Befehl (Arbeitsverzeichnis) | Grün heißt |
|---|---|---|
| Frontend `src/renderer`, `src/main`, `src/preload` | `npx tsc --noEmit` und `npm test` (`frontend/`) | 0 `error TS`, `Tests  N passed` |
| Frontend vor Commit/Release | zusätzlich `npm run build` (`frontend/`) | Exit 0 |
| Backend Java (Unit) | `mvn -o verify` (`backend/`) | `Tests run: N, Failures: 0, Errors: 0` + `BUILD SUCCESS` |
| Backend Controller, Security, Repository, Migration, Config | `mvn -o verify -Pdocker` (`backend/`, Docker muss laufen) | wie oben, inkl. aller `*IntegrationTest` |
| `.github/workflows/ci.yml` | Workflow-Datei gegen die Befehle oben abgleichen; CI-Lauf nach Push prüfen | Job grün |

`-o` (offline) nur, solange alle Dependencies im lokalen m2 liegen; nach Pom-Änderungen ohne `-o`.

## Ergebnis lesen

- Leite Erfolg aus der **BUILD-Zeile und den Zählern** ab, nie aus dem Exit-Code einer Pipeline (`| tail`, `; echo`): Ausgabe in eine Logdatei schreiben, dann `grep -E "Tests run:|BUILD|error TS|passed|failed"`.
- Einzelner Testlauf: `mvn -o test -Dtest=KlassenName` (für ITs zusätzlich `-Pdocker`) — `mvn surefire:test` kompiliert nicht neu und testet veraltete Klassen.
- Zähle mit: sinkt die Testanzahl gegenüber dem letzten Lauf, ist eine Testklasse aus dem Lauf gefallen (Compile-Fehler, Tag-Filter). Das ist rot.
- `FactorySpecImportContractTest` trägt `@Tag("contracts")` und braucht `-Pcontracts` sowie die Fixtures aus `sdlc-contracts`.
- ITs tragen `@Tag("docker")` und laufen nur mit `-Pdocker`; ein grüner Default-Lauf sagt über sie nichts aus.

## Bekannte Fallen (Spring Boot 4)

- Context startet nicht / Flyway läuft nicht: Boot 4 auto-konfiguriert Integrationen nur über eigene Module (`spring-boot-flyway`, `spring-boot-restclient`). Eine Bibliothek allein ist inert.
- Jackson: Boot 4 nutzt Jackson 3 (`tools.jackson`). Properties heißen anders (`spring.jackson.datatype.datetime.*`); Services mit `com.fasterxml…ObjectMapper` brauchen die Bean aus `WebConfig`.
- IT hängt 30 s mit `Connection refused`: Container wurde pro Klasse gestoppt, Spring nutzt den gecachten Context weiter. Der Container in `AbstractIntegrationTest` lebt pro JVM — so lassen.
- Mockito `STRICT_STUBS`: jeder Stub muss benutzt werden; Codepfade, die einen Aufruf überspringen, bekommen ihren eigenen minimalen Stub.

## Abschluss

Melde: Befehl, Testanzahl, Fehleranzahl, BUILD-Zeile — pro gelaufener Stufe. Rote Tests, auch fremde, nennst du namentlich.
