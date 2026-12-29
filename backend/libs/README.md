# Vendored Maven-Artefakte

Enthält fertige Artefakte, die **nicht** öffentlich verfügbar sind, sondern aus
privaten Quell-Repos stammen. `backend/pom.xml` bindet dieses Verzeichnis als
Maven-Repository ein (`${project.baseUri}libs/maven-repo`), deshalb brauchen
Docker-Image-Build, CI und frische Klone **keinerlei Zugangsdaten**.

## Inhalt

| Artefakt | Version | Quelle | SHA-256 (Jar) |
| --- | --- | --- | --- |
| `de.sdlc:sdlc-contracts` | 2.2.0 | Tag `v2.2.0` in `Arnold1307/sdlc-contracts` | `5446ef5d140eecdcd8fc31f615c5fd93989e19f901adaf15255c8cd7c0f36b0d` |

Errichtet mit Maven 3.9.11 und JDK 25.0.5 (Temurin) durch
`mvn -f java/pom.xml package -DskipTests`; übernommen sind Jar, Pom und die
dazugehörigen `.sha1`-Prüfsummen. Die SHA-256 ist eine Momentaufnahme: Jar-Dateien
sind nicht byte-reproduzierbar (Eintrag-Zeitstempel im Zip), ein erneutes Bauen des
Tags liefert einen anderen Hash. Verlässlich gepinnt ist der **Tag**; die `.sha1`-
Dateien gehören zu den Dateien hier und werden von der CI gegen sie geprüft.

## Nach einem Versionswechsel neu einspielen

```powershell
.\scripts\vendor-contracts.ps1 -Version 2.2.0
```

Das Skript holt den Tag `v<Version>` (Clone oder aus einem vorhandenen Checkout),
baut das Artefakt, legt Jar und Pom hier ab, schreibt die `.sha1`-Dateien und
entfernt alte Versionen. Danach in `backend/pom.xml` die Version anheben und
`CHANGELOG.md` pflegen.

Die CI prüft in jedem Lauf, ob das gepinnte Artefakt hier vollständig und
unverändert liegt (`.github/scripts/check-contracts-vendored.sh`).

## Warum kein Zugang beim Image-Build?

`de.sdlc:sdlc-contracts` liegt in einem privaten Repo und wird nicht veröffentlicht.
Alle Zugangs-Varianten (GitHub Packages mit Token, Quell-Checkout als Build-Kit-
Kontext wie bis 7. Dezember) erzwingen ein Secret oder einen zusätzlichen Checkout
bei jedem Image-Build — auch auf jeder Entwicklermaschine und auf einem
Deployment-Host. Das Artefakt ist 50 KB und an einen Tag gepinnt; der Preis ist
eine Binärdatei im Git, der Gewinn ist ein Build ohne Zugang (`docker build backend`,
`docker compose up -d`, CI — jeweils identisch).
