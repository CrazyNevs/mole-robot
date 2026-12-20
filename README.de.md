<p align="center">
  <img src="docs/images/release/banner_de.png" alt="Maulwurf – Tunnelbohrroboter" width="100%">
</p>

<p align="center">
  <img alt="Minecraft 26.4.1" src="https://img.shields.io/badge/Minecraft-26.4.1-62b47a">
  <img alt="Fabric" src="https://img.shields.io/badge/Loader-Fabric-dbd0b4">
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-e76f00">
  <img alt="License All Rights Reserved" src="https://img.shields.io/badge/License-All%20Rights%20Reserved-red">
</p>

[🇬🇧 English](README.md) · 🇩🇪 **Deutsch**

# Maulwurf – Tunnelbohrroboter

*Ein selbstfahrender Bohrroboter für Minecraft (Fabric, Java Edition 26.4.1). Er gräbt Tunnel in der gewünschten Größe, sammelt alles
ein, überbrückt Abgründe, dichtet Lava und Wasser ab und verlegt hinter sich Schienen und Fackeln.*

Maulwurf (im Spiel: **Maulwurf**, englisch „Mole Robot“) setzen, Spitzhacke und Brennstoff hineinlegen, **Start** drücken und zusehen.
Er baut ab wie ein Spieler, mit Verzauberungen und Werkzeugabnutzung, ohne Abkürzungen und ohne Item-Duplikation.

![Der Maulwurf am Tunneleingang](docs/images/release/release_entrance.png)

## Funktionen

- **Gräbt selbstständig Tunnel:** Querschnitt von 1×2 bis 9×7 (Grenzen einstellbar), geradeaus, Kurven links und rechts, vorwärts und
  rückwärts oder nur Fahren durch fertige Tunnel.
- **Abbau wie beim Spieler:** Abbauzeit, Drops, Glück, Behutsamkeit und Abnutzung laufen über die normalen Minecraft-Regeln der Spitzhacke
  in der Versorgungskiste. Er wählt je Block die passende Spitzhacke und wechselt, wenn eine bricht.
- **Ertragskiste** (54 Plätze) und **Versorgungskiste** (27 Plätze), dazu eine **Baublock-Reihe** (9 Plätze im Tab Vorrat; daraus baut der Roboter Brücken und schließt Löcher zuerst) und eine Brennkammer.
- **Sichere Tunnel:** Brücken über Abgründe, Lava und Wasser werden mit Baublöcken (mit dem Schalter „Glastunnel“ aus Glas) abgedichtet, Löcher nach herabfallendem
  Kies geschlossen, Lebewesen im Weg abgewartet, bei Problemen hält er mit lesbarem Grund an. Spawner und Behälter baut er nie ab.
- **Schienen und Antriebsschienen** hinter ihm, auf Wunsch mit Schotterbett, ein oder zwei Gleise (ab Breite 5), Strom aus Redstone-Blöcken oder Fackeln.
- **Fackeln** links oder rechts, im Abstand nach den echten Lichtwerten, damit keine dunkle Stelle bleibt.
- **Filter „Wertloses aussortieren“:** Beispiel-Items auf neun Muster-Plätze legen, passende Drops werden verworfen.
- **Handsteuerung** im Menü: Pfeiltasten gedrückt halten zum Fahren oder Bohren, Abbiegen vormerken oder nur fahren.
- **Einsammeln** mit Umschalt + Rechtsklick (leere Hand, nur im Stillstand). Inhalt und Einstellungen bleiben am Item.
- Licht, Sounds, Rauch und Staub, glühender Bohrkopf und Statustext über dem Roboter beim Stopp.

| | |
|---|---|
| ![Arbeit im Tunnel](docs/images/release/release_working_front.png) | ![Bohren, Staub und Schienen](docs/images/release/release_bridge.png) |
| ![Schienen und Fackeln](docs/images/release/release_tunnel_inside.png) | ![Bei Nacht](docs/images/release/release_night.png) |

## Rezept

![Crafting-Rezept](docs/images/release/release_de_recipe.png)

Geformtes Rezept: Kiste, Eisenspitzhacke, Kiste / Ofen, Eisenblock, Kolben / Eisenkette ×3. Im Kreativmodus liegt der Roboter im Reiter
„Werkzeuge“, das Spawn-Ei im Reiter „Spawn-Eier“.

## Bedienung

1. **Setzen:** Rechtsklick auf einen Block. Er belegt 2×1×1 Blöcke (vorne der Bohrkopf, hinten die Kisten) und blickt wie du.
2. **Rechtsklick auf den Roboter** öffnet das Menü mit den Tabs **Ertrag**, **Vorrat**, **Steuerung** und **Optionen** (⚙).
3. **Spitzhacke** in die Versorgungskiste, **Brennstoff** in die Brennkammer (Tab Steuerung, Umschalt + Klick legt ihn dort ab).
   Baublöcke, Glas, Schienen, Antriebsschienen, Redstone-Blöcke oder -Fackeln, Fackeln und Kies kommen je nach Schaltern in die Versorgungskiste.
4. Breite, Höhe und Schalter unter **Optionen** wählen, dann in **Steuerung** auf **Start** klicken.

![Tab Steuerung](docs/images/release/release_de_gui_control.png)

| Vorrat | Optionen |
|---|---|
| ![Tab Vorrat](docs/images/release/release_de_gui_supply.png) | ![Tab Optionen](docs/images/release/release_de_gui_options.png) |

Mit der Maus über einen Knopf fahren, dann steht dort die Erklärung. Der Roboter hält mit einem Grund an (keine Spitzhacke, Spitzhacke zu schwach,
kein Brennstoff, Ertragskiste voll, nicht abbaubarer Block, Flüssigkeit voraus, keine Baublöcke, keine Schienen, …) und macht von selbst
weiter, sobald das Problem behoben ist, zum Beispiel nach dem Leeren der Ertragskiste.

### Überhitzung

Der Bohrkopf heizt sich mit jedem abgebauten Block auf. Die Hitze je Block hängt von der Spitzhacke ab (Holz heizt am meisten, Eisen und Diamant am wenigsten) und von der Effizienz (+25 % je Stufe). Bei 100 % ist er **überhitzt** und arbeitet mit halber Geschwindigkeit, bis die Hitze um 20 Prozentpunkte gefallen ist (auf 80 %). Das Nachrücken zwischen zwei Lagen allein schafft das nicht, er muss kurz stehen.
Im Stillstand kühlt er in 10 s von 100 auf 0 % ab, beim Nachrücken zwischen zwei Lagen nur mit einem Fünftel dieser Rate.
Zeit bis 100 % ohne Kühlmittel (gemessen mit der Standard-Config, 3×3-Stollen in Stein), je Spitzhacke und Effizienzstufe:

| Spitzhacke | Effizienz 0 | I | II | III | IV | V |
|---|---|---|---|---|---|---|
| Holz | 21 s | 10 s | 5 s | 3 s | 1 s | 1 s |
| Stein | 37 s | 21 s | 12 s | 9 s | 6 s | 4 s |
| Gold | 30 s | 22 s | 15 s | 13 s | 9 s | 7 s |
| Eisen | 58 s | 36 s | 25 s | 15 s | 10 s | 9 s |
| Diamant | 52 s | 35 s | 24 s | 16 s | 11 s | 10 s |
| Netherit | 42 s | 31 s | 21 s | 15 s | 10 s | 9 s |

Mit **Automatisch kühlen** (Schneeflocken-Knopf) nutzt der Roboter Kühlmittel aus der Versorgungskiste, von Anfang an (beim Bohren und sobald überhaupt Hitze da ist): Es lädt das kleinste Mittel in einen Kühlvorrat (blauer Balken unter der Temperatur), der durchgehend kühlt, höchstens mit 15 Punkten pro Sekunde und nur so viel, wie Hitze da ist, sodass der Vorrat im Takt des Bedarfs abnimmt; ist er leer, wird das nächste Item geladen. Die Temperatur bleibt niedrig und steigt nur kurz in Schüben. Mit Kühlmittel in der Kiste überhitzt eine Eisen-, Diamant-, Gold- oder Netherit-Hacke praktisch nie; Holz und Stein mit hoher Effizienz können kurz 100 % berühren, weil die Kühlrate begrenzt ist. Schnellere Hacken verbrauchen mehr Kühlmittel.
Kühlmittel (Wert × 6 Hitzepunkte): Schneeball 10, Schneeblock 40, Eis 50, Wassereimer 50, Pulverschnee-Eimer 60 (Eimer kommen leer zurück), Packeis 100, Blaueis 100. Ein Wassereimer führt also 300 Hitzepunkte ab, Packeis oder Blaueis 600.
Wasser in der Umgebung kühlt nicht. So lange hält ein Kühlmittel beim Dauerbohren (gemessen mit der Standard-Config, 3×3-Stollen in Stein):

**Ein Wassereimer (50) hält:**

| Spitzhacke | Effizienz 0 | I | II | III | IV | V |
|---|---|---|---|---|---|---|
| Holz | 1,0 min | 0,5 min | 0,3 min | 0,3 min | 0,3 min | 0,3 min |
| Stein | 1,7 min | 1,0 min | 0,6 min | 0,4 min | 0,3 min | 0,3 min |
| Gold | 1,2 min | 1,0 min | 0,7 min | 0,6 min | 0,4 min | 0,4 min |
| Eisen | 2,2 min | 1,5 min | 1,1 min | 0,7 min | 0,5 min | 0,4 min |
| Diamant | 2,0 min | 1,4 min | 1,0 min | 0,7 min | 0,5 min | 0,5 min |
| Netherit | 1,6 min | 1,3 min | 0,9 min | 0,7 min | 0,5 min | 0,4 min |

**Ein Packeis oder Blaueis (100) hält:**

| Spitzhacke | Effizienz 0 | I | II | III | IV | V |
|---|---|---|---|---|---|---|
| Holz | 2,0 min | 0,9 min | 0,7 min | 0,7 min | 0,7 min | 0,7 min |
| Stein | 3,4 min | 2,0 min | 1,2 min | 0,9 min | 0,7 min | 0,7 min |
| Gold | 2,4 min | 1,9 min | 1,4 min | 1,2 min | 0,9 min | 0,8 min |
| Eisen | 4,5 min | 2,9 min | 2,1 min | 1,3 min | 1,0 min | 0,9 min |
| Diamant | 3,9 min | 2,8 min | 2,0 min | 1,5 min | 1,1 min | 1,0 min |
| Netherit | 3,2 min | 2,6 min | 1,9 min | 1,3 min | 1,0 min | 0,9 min |

Andere Kühlmittel skalieren mit ihrem Wert (Schneeball = ein Fünftel Wassereimer, Eis = ein Wassereimer, Schneeblock = 0,8 Wassereimer, Pulverschnee-Eimer = 1,2 Wassereimer).
Ist kein Kühlmittel mehr da, heizt er auf und überhitzt wie in der ersten Tabelle.
Die Schneeflocke im Temperaturbalken ist farbig, wenn Kühlmittel da sind. Werte in der Config: `blockHeat`, `pickaxeHeatFactors` (je Spitzhacke, unbekannte zählen 1,0), `efficiencyHeatPerLevel`, `coolDownSeconds`, `workCoolFactor`, `overheatRecoverPercent`, `autoCoolStartPercent`, `autoCoolTargetPercent`, `coolantRatePercentPerSecond`, `heatPerCoolUnit`, `overheatSpeedFactor`, `coolants`. Eine alte Config-Datei bekommt beim Laden einmalig die neuen Hitze- und Kühl-Standardwerte (`configVersion` 4).

## Installation

1. **Fabric Loader** für Minecraft **26.4.1** installieren ([fabricmc.net/use/installer](https://fabricmc.net/use/installer/)).
2. **Fabric API** `0.170.0+26.4.1` oder neuer für 26.4.1 laden ([modrinth.com/mod/fabric-api](https://modrinth.com/mod/fabric-api/versions)).
3. `bohrroboter-<Version>.jar` von der Seite [Releases](../../releases) laden.
4. Beide `.jar`-Dateien in den Ordner `mods` legen (Windows: `%appdata%\.minecraft\mods`) und das Fabric-Profil starten.

Benötigt **Java 25** (bringt der aktuelle Launcher mit). **Client und Server brauchen die Mod.** Nur Minecraft 26.4.1, keine Bedrock Edition.

## Konfiguration

`config/bohrroboter.json` wird beim ersten Start angelegt. Zusätzlich hat jeder Roboter eigene Schalter im Menü.

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `miningSpeedFactor` | `1.0` | Abbaufortschritt pro Tick (1,0 = wie ein Spieler mit derselben Spitzhacke) |
| `driveTicksPerBlock` / `driveOnlyTicksPerBlock` | `8` / `6` | Ticks pro Block beim Bohren / beim reinen Fahren |
| `fuelPerStep` / `fuelPerBlock` | `10` / `5` | Brennticks pro Schritt und pro abgebautem Block |
| `maxTunnelWidth` / `maxTunnelHeight` | `9` / `7` | Größter Querschnitt |
| `bridgeWallHeight`, `bridgeCloseCeiling` | `1`, `false` | Brückenwände und optionales Dach |
| `poweredRailInterval`, `railPowerSource`, `railGravelBed` | `34`, `REDSTONE_BLOCK`, `true` | Antriebsschiene alle N Blöcke, Stromquelle, Schotterbett |
| `torchInterval`, `torchMinLight` | `8`, `2` | Fackeln an (0 = aus) und das niedrigste Blocklicht, das sie sichern müssen |
| `drillDamage`, `drillDamageInterval` | `3.0`, `10` | Schaden des laufenden Bohrkopfs an Lebewesen im Arbeitsbereich (0 = aus) |
| `lightLevel` | `12` | Licht des Roboters (0 bis 15, 0 = aus) |
| `sounds`, `soundVolume`, `particles`, `statusText` | `true`, `1.0`, `true`, `true` | Effekte und der Stopp-Text über dem Roboter |
| `blacklist` | `[]` | Zusätzliche Block-IDs, die der Roboter nie abbaut |

## Bekannte Einschränkungen

- Der Roboter arbeitet waagerecht in geraden Strecken und 90°-Kurven, aufwärts und abwärts gräbt er noch nicht.
- Er arbeitet nur in geladenen Chunks und hält sonst mit „Chunk nicht geladen“ an.
- Obsidian und andere sehr harte Blöcke brauchen die passende Spitzhacke oder werden mit „Hart: Weiter“ übersprungen, unzerstörbare Blöcke halten ihn immer an.
- Spawner und Kisten im Weg baut er nie ab, er hält an und meldet sie.

## Mitwirken, Lizenz

Fehler und Ideen: [Issues](../../issues). Bauen und Testen: [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md), außerdem [CONTRIBUTING.md](CONTRIBUTING.md).

**Lizenz: Alle Rechte vorbehalten, © 2026 Sonaxx** (Code und Texturen, siehe [LICENSE](LICENSE)). Ohne Nachfrage erlaubt: Spielen, auch auf Servern, und die unveränderte Release-Datei in Modpacks mit Nennung des Autors und Link zur offiziellen Download-Seite. Weiterverbreitung an anderer Stelle, Forks, geänderte Versionen und Verkauf nur mit Erlaubnis des Autors. Pull Requests sind willkommen.

*Kein offizielles Minecraft-Produkt. Nicht von Mojang oder Microsoft genehmigt oder mit ihnen verbunden.*
