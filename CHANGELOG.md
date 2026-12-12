# Changelog

All notable changes. Format after [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versions after
[Semantic Versioning](https://semver.org/). Release candidates are tagged `vX.Y.Z-rc.N`, the stable release has the same code.
Deutsche Zusammenfassung jeweils darunter.

## [1.0.0-rc.1] – unreleased

First release candidate of **Maulwurf** (mod ID `bohrroboter`, in game "Mole Robot") for Minecraft Java 26.4 with Fabric.

### Added
- Self-driving mining robot (entity, 2×1×1 blocks) with a menu of four tabs: Yield, Supply, Control, Options.
- Drilling of adjustable cross-sections (1×2 up to 9×7) with player-like mining: time, drops, Fortune, Silk Touch and tool wear.
  Automatic pickaxe choice and switch when one breaks.
- Fuel chamber, fuel and wear consumption, stop reasons shown in the menu and above the robot, automatic resume once the cause is fixed.
- Settings: width and height, drill or drive-only, backward, queued left and right turns, skip too-hard blocks.
- Safety: bridges over drops, sealing of lava and water (optional glass), closing holes after falling gravel, waiting for creatures,
  spawners and containers are never mined.
- Rails and powered rails with optional gravel bed and a second track, power from redstone blocks or torches.
- Torches on the left or right wall, planned from the real light values so that no spot stays dark.
- Junk filter: sample items on nine ghost slots discard matching drops.
- Manual control from the menu (arrow keys), pick up with Shift + right-click, contents and settings stay with the item.
- Lights, sounds, particles, glowing drill head, English and German texts, tooltips for every switch.
- Configuration file `config/bohrroboter.json`.
- Release pipeline: release candidates (`-rc.N`, GitHub pre-release) and stable releases only on the commit of the last candidate.

### Quality
- 130+ automatic game tests including long scenario tests: a complete tunnel with bridge, lava, water, rails, powered rails and torches,
  picking the robot up and placing it again, full yield chest. Item conservation is checked (nothing duplicated, nothing lost).

### Deutsch
Erster Release Candidate von **Maulwurf** (Mod-ID `bohrroboter`, im Spiel „Maulwurf“ bzw. „Mole Robot“) für Minecraft Java 26.4 mit Fabric:
selbstfahrender Bohrroboter mit einstellbarem Querschnitt, Abbau wie beim Spieler, Brücken, Abdichten von Lava und Wasser, Schienen, Antriebsschienen,
Fackeln, Filter für Wertloses, Handsteuerung, Einsammeln mit Inhalt, Konfiguration, Texte auf Deutsch und Englisch, Szenario-Tests.
