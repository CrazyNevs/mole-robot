<p align="center">
  <img src="docs/images/release/banner_en.png" alt="Mole Robot – Tunnel Boring Robot" width="100%">
</p>

<p align="center">
  <img alt="Minecraft 26.4" src="https://img.shields.io/badge/Minecraft-26.4-62b47a">
  <img alt="Fabric" src="https://img.shields.io/badge/Loader-Fabric-dbd0b4">
  <img alt="Java 25" src="https://img.shields.io/badge/Java-25-e76f00">
  <img alt="License All Rights Reserved" src="https://img.shields.io/badge/License-All%20Rights%20Reserved-red">
</p>

🇬🇧 **English** · [🇩🇪 Deutsch](#deutsch)

<a id="english"></a>

# Maulwurf – Tunnel Boring Robot

*A self-driving mining robot for Minecraft (Fabric, Java Edition 26.4). It digs tunnels of the size you choose, collects
everything it mines, bridges gaps, seals lava and water, and lays rails and torches behind it.*

Place the Mole (in game: **Mole Robot**), put a pickaxe and some fuel inside, press **Start**, and watch it dig. It mines like
a player would, including enchantments and tool wear, so there are no shortcuts and no item duplication.

![The Mole at a tunnel entrance](docs/images/release/release_entrance.png)

## Features

- **Digs tunnels by itself.** Cross-section from 1×2 up to 9×7 (limits configurable), straight ahead, turns left and right,
  forward and backward, or just driving through finished tunnels.
- **Mines like a player.** Mining time, drops, Fortune, Silk Touch and tool wear use the normal Minecraft rules for the pickaxe in
  its supply chest. It picks a suitable pickaxe per block and switches when one breaks.
- **Yield chest and supply chest** with 54 slots each, plus a fuel chamber (coal, charcoal and other fuels burn for steps and blocks).
- **Safe tunnels.** Bridges over gaps and drops, seals lava and water with building blocks (glass with the "Glass tunnel" switch), closes holes after falling
  gravel, waits for creatures in its way, and stops with a readable reason instead of doing something dangerous.
  Spawners and containers are never mined.
- **Rails and powered rails** behind it, optional gravel bed, one or two tracks (from width 5), power from redstone blocks or torches.
- **Torches** on the left or right wall, spaced by the actual light math so no spot stays dark.
- **Discard junk filter:** put sample items into nine ghost slots and the robot throws matching drops away instead of filling its chest.
- **Manual control** from the same menu: hold the arrow keys to drive or drill, queue turns, or switch to drive-only mode.
- **Pick it up** with Shift + right-click (empty hand, only while it is idle). Contents and settings stay with the item.
- Lights, sounds, smoke and dust, a glowing drill head and a status text above the robot when it stops.

|  |  |
|---|---|
| ![Working in a tunnel](docs/images/release/release_working_front.png) | ![Drilling, dust and rails](docs/images/release/release_bridge.png) |
| ![Rails and torches](docs/images/release/release_tunnel_inside.png) | ![At night](docs/images/release/release_night.png) |

## Crafting

![Crafting recipe](docs/images/release/release_recipe.png)

Shaped recipe: chest, iron pickaxe, chest / furnace, iron block, piston / iron chain ×3. In Creative mode the robot is in the
Tools tab, the spawn egg in the Spawn Eggs tab.

## Using it

1. **Place** it with a right-click on a block. It occupies 2×1×1 blocks, drill head in front, chests behind, facing the way you look.
2. **Right-click** the robot to open the menu. Tabs: **Yield**, **Supply**, **Control**, **Options** (⚙).
3. Put a **pickaxe** into the supply chest and **fuel** into the fuel chamber (Control tab; Shift + click moves fuel there).
   Building blocks, glass, rails, powered rails, redstone blocks or torches, torches and gravel go into the supply chest depending on what you switch on.
4. Choose width and height and the switches in **Options**, then press **Start** in **Control**.

![Control tab](docs/images/release/release_gui_control.png)

| Supply | Options |
|---|---|
| ![Supply tab](docs/images/release/release_gui_supply.png) | ![Options tab](docs/images/release/release_gui_options.png) |

Hover over any button for an explanation. The robot stops with a reason (no pickaxe, pickaxe too weak, no fuel, yield chest full,
unbreakable block, fluid ahead, no building blocks, no rails, …) and continues on its own as soon as you fix it, for example after you empty the yield chest.

### Overheating

The drill head heats up with every block it breaks. The heat per block depends on the pickaxe (wood heats most, iron and diamond least) and on Efficiency (+25 % per level). At 100 % it is **overheated**: it works at half speed until the heat has dropped by 20 points (to 80 %), which moving up between two layers alone does not achieve: it has to stand still for a moment.
It cools down by 100 → 0 % in 10 s when standing still, but only at a fifth of that rate while it moves up between two layers.
Time until 100 % without coolant (measured in the default config, 3×3 tunnel in stone), by pickaxe and Efficiency level:

| Pickaxe | Efficiency 0 | I | II | III | IV | V |
|---|---|---|---|---|---|---|
| Wooden | 21 s | 10 s | 5 s | 3 s | 1 s | 1 s |
| Stone | 37 s | 21 s | 12 s | 9 s | 6 s | 4 s |
| Golden | 30 s | 22 s | 15 s | 13 s | 9 s | 7 s |
| Iron | 58 s | 36 s | 25 s | 15 s | 10 s | 9 s |
| Diamond | 52 s | 35 s | 24 s | 16 s | 11 s | 10 s |
| Netherite | 42 s | 31 s | 21 s | 15 s | 10 s | 9 s |

With **Auto cooling** on (snowflake button), the robot uses coolants from the supply chest from the start (while drilling and as soon as there is any heat): it loads the smallest coolant into a cooling reserve (blue bar under the temperature), which cools continuously, by at most 15 points per second and only as much as there is heat, so the reserve runs down in step with the demand; when it is empty, the next item is loaded. The temperature stays low and rises only briefly in bursts. With coolants in the chest an iron, diamond, golden or netherite pickaxe practically never overheats; wooden and stone pickaxes with high Efficiency can still touch 100 % for a moment because the cooling rate is limited. Faster pickaxes use more coolant.
Coolants (value x 6 heat points each): snowball 10, snow block 40, ice 50, water bucket 50, powder snow bucket 60 (buckets come back empty), packed ice 100, blue ice 100. A water bucket thus removes 300 heat points, packed ice or blue ice 600.
Water around the robot does not cool. How long one coolant lasts in continuous drilling (measured in the default config, 3×3 tunnel in stone):

**One water bucket (50) lasts:**

| Pickaxe | Efficiency 0 | I | II | III | IV | V |
|---|---|---|---|---|---|---|
| Wooden | 1.0 min | 0.5 min | 0.3 min | 0.3 min | 0.3 min | 0.3 min |
| Stone | 1.7 min | 1.0 min | 0.6 min | 0.4 min | 0.3 min | 0.3 min |
| Golden | 1.2 min | 1.0 min | 0.7 min | 0.6 min | 0.4 min | 0.4 min |
| Iron | 2.2 min | 1.5 min | 1.1 min | 0.7 min | 0.5 min | 0.4 min |
| Diamond | 2.0 min | 1.4 min | 1.0 min | 0.7 min | 0.5 min | 0.5 min |
| Netherite | 1.6 min | 1.3 min | 0.9 min | 0.7 min | 0.5 min | 0.4 min |

**One packed ice or blue ice (100) lasts:**

| Pickaxe | Efficiency 0 | I | II | III | IV | V |
|---|---|---|---|---|---|---|
| Wooden | 2.0 min | 0.9 min | 0.7 min | 0.7 min | 0.7 min | 0.7 min |
| Stone | 3.4 min | 2.0 min | 1.2 min | 0.9 min | 0.7 min | 0.7 min |
| Golden | 2.4 min | 1.9 min | 1.4 min | 1.2 min | 0.9 min | 0.8 min |
| Iron | 4.5 min | 2.9 min | 2.1 min | 1.3 min | 1.0 min | 0.9 min |
| Diamond | 3.9 min | 2.8 min | 2.0 min | 1.5 min | 1.1 min | 1.0 min |
| Netherite | 3.2 min | 2.6 min | 1.9 min | 1.3 min | 1.0 min | 0.9 min |

Other coolants scale with their value (snowball = one fifth of a water bucket, ice = one water bucket, snow block = 0.8 water buckets, powder snow bucket = 1.2 water buckets).
If no coolant is left, the drill heats up and overheats as in the first table.
The snowflake in the temperature bar is coloured when coolants are available. Values in the config: `blockHeat`, `pickaxeHeatFactors` (per pickaxe, unknown pickaxes count 1.0), `efficiencyHeatPerLevel`, `coolDownSeconds`, `workCoolFactor`, `overheatRecoverPercent`, `autoCoolStartPercent`, `autoCoolTargetPercent`, `coolantRatePercentPerSecond`, `heatPerCoolUnit`, `overheatSpeedFactor`, `coolants`. An old config file gets the new heat and cooling defaults once when loading (`configVersion` 4).

## Installation

1. Install the **Fabric Loader** for Minecraft **26.4** ([fabricmc.net/use/installer](https://fabricmc.net/use/installer/)).
2. Download **Fabric API** `0.169.3+26.4` or newer for 26.4 ([modrinth.com/mod/fabric-api](https://modrinth.com/mod/fabric-api/versions)).
3. Download `bohrroboter-<version>.jar` from the [Releases](../../releases) page.
4. Put both `.jar` files into your `mods` folder (`%appdata%\.minecraft\mods` on Windows) and start the Fabric profile.

Requires **Java 25** (the current launcher brings it). **Client and server both need the mod**; installing it on a server works like on a
single player world. Only Minecraft 26.4 is supported. Bedrock Edition is not supported.

## Configuration

`config/bohrroboter.json` is created on first start. Every robot also has its own switches in the menu.

| Key | Default | Meaning |
|---|---|---|
| `miningSpeedFactor` | `1.0` | Mining progress per tick (1.0 = like a player with the same pickaxe) |
| `driveTicksPerBlock` / `driveOnlyTicksPerBlock` | `8` / `6` | Ticks per block while drilling / while only driving |
| `fuelPerStep` / `fuelPerBlock` | `10` / `5` | Burn ticks per step and per mined block |
| `maxTunnelWidth` / `maxTunnelHeight` | `9` / `7` | Largest cross-section |
| `bridgeWallHeight`, `bridgeCloseCeiling` | `1`, `false` | Bridge walls and optional roof |
| `poweredRailInterval`, `railPowerSource`, `railGravelBed` | `34`, `REDSTONE_BLOCK`, `true` | Powered rails every N blocks, power source, gravel bed |
| `torchInterval`, `torchMinLight` | `8`, `2` | Torches on (0 = off) and the lowest block light they must guarantee |
| `drillDamage`, `drillDamageInterval` | `3.0`, `10` | Damage of the running drill head to creatures in the work zone (0 = off) |
| `lightLevel` | `12` | Light of the robot (0 to 15, 0 = off) |
| `sounds`, `soundVolume`, `particles`, `statusText` | `true`, `1.0`, `true`, `true` | Effects and the stop text above the robot |
| `blacklist` | `[]` | Extra block IDs the robot never mines |

## Known limits

- The robot works in straight lines and 90° turns, horizontally. It does not dig up or down yet.
- It only works in loaded chunks and stops with *Chunk not loaded* otherwise.
- Obsidian and other very hard blocks need a suitable pickaxe or can be skipped with *Hard: skip*; unbreakable blocks always stop it.
- Spawners and chests in the way are never mined, the robot stops and reports them.

## Contributing, license

Bug reports and ideas: [Issues](../../issues). Build and test instructions: [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md),
see also [CONTRIBUTING.md](CONTRIBUTING.md). 

**License: All Rights Reserved, © 2026 Sonaxx** (code and textures, see [LICENSE](LICENSE)). Allowed without asking: playing the mod, including on servers, and using the unmodified release in modpacks with credit and a link to the official download page. Redistribution elsewhere, forks, modified versions and selling need the author's permission. Pull requests are welcome.

*Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.*

---

<a id="deutsch"></a>

<p align="center">
  <img src="docs/images/release/banner_de.png" alt="Maulwurf – Tunnelbohrroboter" width="100%">
</p>

[🇬🇧 English](#english) · 🇩🇪 **Deutsch**

# Maulwurf – Tunnelbohrroboter (Deutsch)

*Ein selbstfahrender Bohrroboter für Minecraft (Fabric, Java Edition 26.4). Er gräbt Tunnel in der gewünschten Größe, sammelt alles
ein, überbrückt Abgründe, dichtet Lava und Wasser ab und verlegt hinter sich Schienen und Fackeln.*

Maulwurf (im Spiel: **Maulwurf**, englisch „Mole Robot“) setzen, Spitzhacke und Brennstoff hineinlegen, **Start** drücken und zusehen.
Er baut ab wie ein Spieler, mit Verzauberungen und Werkzeugabnutzung, ohne Abkürzungen und ohne Item-Duplikation.

## Funktionen

- **Gräbt selbstständig Tunnel:** Querschnitt von 1×2 bis 9×7 (Grenzen einstellbar), geradeaus, Kurven links und rechts, vorwärts und
  rückwärts oder nur Fahren durch fertige Tunnel.
- **Abbau wie beim Spieler:** Abbauzeit, Drops, Glück, Behutsamkeit und Abnutzung laufen über die normalen Minecraft-Regeln der Spitzhacke
  in der Versorgungskiste. Er wählt je Block die passende Spitzhacke und wechselt, wenn eine bricht.
- **Ertragskiste und Versorgungskiste** mit je 54 Plätzen, dazu eine Brennkammer.
- **Sichere Tunnel:** Brücken über Abgründe, Lava und Wasser werden mit Baublöcken (mit dem Schalter „Glastunnel“ aus Glas) abgedichtet, Löcher nach herabfallendem
  Kies geschlossen, Lebewesen im Weg abgewartet, bei Problemen hält er mit lesbarem Grund an. Spawner und Behälter baut er nie ab.
- **Schienen und Antriebsschienen** hinter ihm, auf Wunsch mit Schotterbett, ein oder zwei Gleise (ab Breite 5), Strom aus Redstone-Blöcken oder Fackeln.
- **Fackeln** links oder rechts, im Abstand nach den echten Lichtwerten, damit keine dunkle Stelle bleibt.
- **Filter „Wertloses aussortieren“:** Beispiel-Items auf neun Muster-Plätze legen, passende Drops werden verworfen.
- **Handsteuerung** im Menü: Pfeiltasten gedrückt halten zum Fahren oder Bohren, Abbiegen vormerken oder nur fahren.
- **Einsammeln** mit Umschalt + Rechtsklick (leere Hand, nur im Stillstand). Inhalt und Einstellungen bleiben am Item.
- Licht, Sounds, Rauch und Staub, glühender Bohrkopf und Statustext über dem Roboter beim Stopp.

## Rezept

Geformtes Rezept: Kiste, Eisenspitzhacke, Kiste / Ofen, Eisenblock, Kolben / Eisenkette ×3. Im Kreativmodus liegt der Roboter im Reiter
„Werkzeuge“, das Spawn-Ei im Reiter „Spawn-Eier“.

## Bedienung

1. **Setzen:** Rechtsklick auf einen Block. Er belegt 2×1×1 Blöcke (vorne der Bohrkopf, hinten die Kisten) und blickt wie du.
2. **Rechtsklick auf den Roboter** öffnet das Menü mit den Tabs **Ertrag**, **Vorrat**, **Steuerung** und **Optionen** (⚙).
3. **Spitzhacke** in die Versorgungskiste, **Brennstoff** in die Brennkammer (Tab Steuerung, Umschalt + Klick legt ihn dort ab).
   Baublöcke, Glas, Schienen, Antriebsschienen, Redstone-Blöcke oder -Fackeln, Fackeln und Kies kommen je nach Schaltern in die Versorgungskiste.
4. Breite, Höhe und Schalter unter **Optionen** wählen, dann in **Steuerung** auf **Start** klicken.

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

1. **Fabric Loader** für Minecraft **26.4** installieren ([fabricmc.net/use/installer](https://fabricmc.net/use/installer/)).
2. **Fabric API** `0.169.3+26.4` oder neuer für 26.4 laden ([modrinth.com/mod/fabric-api](https://modrinth.com/mod/fabric-api/versions)).
3. `bohrroboter-<Version>.jar` von der Seite [Releases](../../releases) laden.
4. Beide `.jar`-Dateien in den Ordner `mods` legen (Windows: `%appdata%\.minecraft\mods`) und das Fabric-Profil starten.

Benötigt **Java 25** (bringt der aktuelle Launcher mit). **Client und Server brauchen die Mod.** Nur Minecraft 26.4, keine Bedrock Edition.

## Konfiguration

`config/bohrroboter.json` wird beim ersten Start angelegt (Schlüssel siehe englische Tabelle oben). Zusätzlich hat jeder Roboter eigene
Schalter im Menü.

## Bekannte Einschränkungen

- Der Roboter arbeitet waagerecht in geraden Strecken und 90°-Kurven, aufwärts und abwärts gräbt er noch nicht.
- Er arbeitet nur in geladenen Chunks und hält sonst mit „Chunk nicht geladen“ an.
- Obsidian und andere sehr harte Blöcke brauchen die passende Spitzhacke oder werden mit „Hart: Weiter“ übersprungen, unzerstörbare Blöcke halten ihn immer an.
- Spawner und Kisten im Weg baut er nie ab, er hält an und meldet sie.

## Mitwirken, Lizenz

Fehler und Ideen: [Issues](../../issues). Bauen und Testen: [docs/ENTWICKLUNG.md](docs/ENTWICKLUNG.md), außerdem [CONTRIBUTING.md](CONTRIBUTING.md).

**Lizenz: Alle Rechte vorbehalten, © 2026 Sonaxx** (Code und Texturen, siehe [LICENSE](LICENSE)). Ohne Nachfrage erlaubt: Spielen, auch auf Servern, und die unveränderte Release-Datei in Modpacks mit Nennung des Autors und Link zur offiziellen Download-Seite. Weiterverbreitung an anderer Stelle, Forks, geänderte Versionen und Verkauf nur mit Erlaubnis des Autors. Pull Requests sind willkommen.

*Kein offizielles Minecraft-Produkt. Nicht von Mojang oder Microsoft genehmigt oder mit ihnen verbunden.*
