# Entwicklung (Bauen, Testen, Projektaufbau)

Diese Seite richtet sich an Mitwirkende. Für Spielende siehe die [README](../README.de.md) (deutsch) oder [README (English)](../README.md).

## Versionen

| Komponente | Version |
|---|---|
| Minecraft Java | 26.4 |
| Java (JDK) | **25** (z. B. Temurin 25) |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.3+26.4 |
| Fabric Loom | 1.20.1 |
| Gradle | 9.9.4 (über den mitgelieferten Wrapper) |

Die Mod läuft nur mit genau dieser Minecraft-Version.

## Selbst bauen

Voraussetzung: ein installiertes **JDK 25** (`java -version` muss 25 anzeigen). Gradle muss nicht
installiert sein, der Wrapper (`gradlew`) lädt es selbst.

```bash
./gradlew build          # baut die Mod; Ergebnis: build/libs/bohrroboter-<version>.jar
./gradlew runGameTest    # automatische Spieltests auf einem Server ohne Oberfläche
./gradlew runClient      # startet Minecraft mit der Mod zum Ausprobieren
```

Unter Windows heißt der Aufruf `gradlew.bat build` bzw. `.\gradlew build`.
Die Datei **ohne** `-sources` im Namen ist die fertige Mod.

## Testversion eines Pull Requests

Vor dem Merge baut GitHub Actions jede Änderung und stellt die fertige Mod bereit:

1. Pull Request öffnen, Reiter **Checks**, links den Workflow **Build** wählen.
2. Auf der Übersichtsseite ganz unten unter **Artifacts** `bohrroboter-jar-<branch>` (Schrägstrich im Branch-Namen wird zu `-`) herunterladen
   (ZIP, 30 Tage verfügbar) und entpacken.
3. Die enthaltene `bohrroboter-<version>.jar` zusammen mit der Fabric API in den `mods`-Ordner legen
   (siehe Installation) und das Profil „fabric-loader-26.4“ starten.

PR-Builds sind im Dateinamen als Test erkennbar, z. B. `bohrroboter-0.3.0-test+pr6.jar`: Die Versionsnummer ist die, die der
Tag nach dem Merge bekäme (`feature/*` hebt die Minor-, `fix/*` die Patch-Version, jeweils ausgehend vom letzten Tag), dazu
`-test` und die PR-Nummer. Bei anderen Branch-Präfixen (`docs/…`, `claude/…`) bleibt es bei der aktuellen Version mit
`-test`-Zusatz. Die `.jar` im Release trägt exakt die Tag-Version, z. B. `bohrroboter-0.3.0.jar`.

## Projektaufbau

| Ordner | Inhalt |
|---|---|
| `src/main` | Code, der auf Client **und** Server läuft (Entity, Logik, Registrierungen) |
| `src/client` | Nur Client: Modell, Renderer, GUI, Sounds |
| `src/gametest` | Automatische Spieltests |
| `src/main/resources` | `fabric.mod.json`, Texturen, Sprachdateien (de/en), Rezepte |

## Tests

- `./gradlew runGameTest`: Server-GameTests (Funktionstests je Baustein und Szenario-Tests in `ScenarioTests` mit langen,
  realistischen Abläufen: Tunnel mit Schienen, Fackeln, Brücke, Lava und Wasser, Umsetzen, volle Ertragskiste).
  Eigene Teststruktur für lange Tunnel: `src/gametest/resources/data/bohrroboter-test/gametest/structure/long_empty.snbt`.
- `./gradlew runClientGameTest`: echter Client mit Screenshots (`VisualClientTest`, `ReleaseScreenshotsTest`),
  nicht Teil der CI. Ohne Bildschirm: `SDL_VIDEODRIVER=offscreen LIBGL_ALWAYS_SOFTWARE=1` und installiertes Mesa (`libegl1`).
  Ergebnis in `build/run/clientGameTest/screenshots`.
- `.github/scripts/test-version.sh`: prüft die Versionslogik (RC und Stable) in einem Wegwerf-Repository.

## Versionen und Releases (RC und Stable)

Tags: Stable `vX.Y.Z`, Release Candidate `vX.Y.Z-rc.N` (SemVer 2.0.0: `rc.2 < rc.11 < Stable`).
Quelle: <https://semver.org/lang/de/>. Die Logik steht nur in `.github/scripts/version.sh`.

| Auslöser | Ergebnis |
|---|---|
| Merge `feature/*` oder `fix/*` vor 1.0.0 (kein RC offen) | Stable-Tag, Minor bzw. Patch (wie bisher) |
| Merge `feature/*` oder `fix/*`, sobald ein RC offen ist oder Major ≥ 1 | RC-Tag (`rc.N+1` des offenen RC oder `rc.1` der nächsten Version), GitHub „Pre-release“, nicht „Latest“ |
| Actions → „Auto-Tag und Release“ → `bump = major`, `channel = rc` | erster RC der neuen Major-Version, z. B. `v1.0.0-rc.1` |
| Actions → „Auto-Tag und Release“ → `channel = stable` | Stable `vX.Y.Z`, **nur** wenn HEAD genau der Commit des höchsten RC-Tags ist (keine Änderung seit dem RC), Release „Latest“ |

Ablauf eines Releases: Stand auf `main` bringen, RC taggen, testen (Freunde, Server), bei Fehlern `fix/`-PR und nächster RC,
erst ohne Änderung seit dem RC und nach Freigabe das Stable auf demselben Commit setzen.
