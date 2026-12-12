package de.bohrroboter.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import de.bohrroboter.BohrroboterMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Einstellungen der Mod ({@code config/bohrroboter.json}). Wird beim Start gelesen; fehlende Felder
 * bekommen die Standardwerte und werden zurueckgeschrieben. Weitere Werte kommen phasenweise dazu.
 */
public final class BohrConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static BohrConfig instance = new BohrConfig();

	/** Faktor auf den Abbaufortschritt pro Tick (1.0 = wie ein Spieler mit gleicher Spitzhacke). */
	public double miningSpeedFactor = 1.0;
	/** Ticks, die eine Fahrt um einen Block dauert. */
	public int driveTicksPerBlock = 8;
	/** Ticks je Block beim reinen Fahren ohne Bohren (etwas schneller als Bohren, Wunsch aus dem Test). */
	public int driveOnlyTicksPerBlock = 6;
	/** Wartezeit in Ticks, bis nachrutschende Bloecke (Kies, Sand) zur Ruhe gekommen sind. */
	public int settleTicks = 10;
	/** Hoechstzahl der Nachrieseln-Durchlaeufe pro Lage, danach Stopp. */
	public int maxSettleRounds = 5;
	/** Wie oft Fluessigkeit im Querschnitt pro Lage entfernt wird, bevor das Nachlaufen als Wasser-/Lavaeinbruch gilt (Stopp). */
	public int maxFluidRounds = 3;
	/** Wartezeit in Ticks nach dem Entfernen von Wasser bzw. Lava, bis geprueft wird, ob es nachlaeuft (Wasser fliesst alle 5, Lava im Overworld alle 30 Ticks). */
	public int waterSettleTicks = 15;
	public int lavaSettleTicks = 40;
	/** Wartezeit in Ticks, bevor der Roboter es erneut versucht (z. B. wenn ein Lebewesen im Weg steht). */
	public int retryTicks = 20;
	/** Schaden des laufenden Bohrkopfs an Lebewesen im Arbeitsbereich (0 = aus; Ersatzwert, wenn keine Spitzhacke im Vorrat liegt, sonst zaehlt der Angriffsschaden der Spitzhacke) und Abstand in Ticks. */
	public float drillDamage = 3.0F;
	public int drillDamageInterval = 10;
	/** Brennzeit in Ticks pro Schritt (ein Block Fahrt). Eine Kohle (1600) reicht bei 3x3 fuer etwa 29 Schritte. */
	public int fuelPerStep = 10;
	/** Brennzeit in Ticks pro abgebautem Block. */
	public int fuelPerBlock = 5;
	/** Groesste einstellbare Breite und Hoehe des Querschnitts (der Roboter baut Boden, Waende und Decke noch ein Feld darum). */
	public int maxTunnelWidth = 9;
	public int maxTunnelHeight = 7;
	/** Hoehe der Seitenwaende einer Bruecke in Bloecken. */
	public int bridgeWallHeight = 1;
	/** Bruecke auch mit Decke abschliessen. */
	public boolean bridgeCloseCeiling = false;
	/** Eine Quelle (Wasser, Lava) im Querschnitt kostet einen Baublock, so wie das Setzen und Wiederabbauen. */
	public boolean fluidSourceCostsBlock = true;
	/** Loecher im Ring (z. B. nach herabgefallenem Kies) mit einem Block schliessen. */
	public boolean closeHoles = true;
	/** Abstand der Antriebsschienen in Bloecken (Standard 34, siehe minecraft.wiki Tutorial:Minecarts). */
	public int poweredRailInterval = 34;
	/**
	 * Ueberhitzung des Bohrkopfs: Waerme je abgebautem Block (Anteil von 100 %). Je schneller er abbaut (bessere Hacke,
	 * Effizienz), desto schneller steigt die Hitze pro Sekunde. Dazu Sekunden Abkuehlen von 100 auf 0 % im Stillstand.
	 */
	public double blockHeat = 0.018;
	public double coolDownSeconds = 10.0;
	/** Faktor auf die Abkuehlrate in den kurzen Pausen zwischen zwei Lagen (Nachruecken, Absichern); bei Stillstand gilt 1,0. */
	public double workCoolFactor = 0.2;
	/** Automatisch kuehlen: ein Kuehlmittel wird geladen, sobald die Hitze diesen Wert (Prozent) erreicht (Standard 2: praktisch von Anfang an); es wird bis autoCoolTargetPercent herunter gekuehlt. */
	public double autoCoolStartPercent = 2.0;
	public double autoCoolTargetPercent = 0.0;
	/** "Ueberhitzt" endet, sobald die Hitze um so viele Prozentpunkte unter 100 % gefallen ist (Hysterese: Nachruecken allein reicht nicht, er muss kurz stehen). */
	public double overheatRecoverPercent = 20.0;
	/** Faktor auf die Abbaugeschwindigkeit, solange der Bohrkopf ueberhitzt ist (bis die Hitze unter 100 % minus overheatRecoverPercent faellt). */
	public double overheatSpeedFactor = 0.5;
	/** Ab dieser Hitze (0..1) glueht der Bohrkopf deutlich sichtbar (nur Anzeige, wird vom Client gelesen). */
	public double heatGlowThreshold = 0.7;
	/** Kuehlleistung des geladenen Kuehlmittels in Prozentpunkten Hitze je Sekunde: der Vorrat sinkt dabei langsam, die Temperatur auch. */
	public double coolantRatePercentPerSecond = 15.0;
	/** Wie viel Hitze (in Prozentpunkten je Einheit) eine Einheit Kuehlmittelwert abfuehrt: Wasser (50) x 6 = 300 Punkte, also 3 volle Bohrer. */
	public double heatPerCoolUnit = 6.0;
	/** Aufheizfaktor je Spitzhacke (Item-ID zu Faktor, 1.0 = Grundwert blockHeat). Unbekannte Spitzhacken (andere Mods) zaehlen 1.0. */
	public java.util.Map<String, Double> pickaxeHeatFactors = defaultPickaxeHeatFactors();
	/** Zusatz je Effizienz-Stufe auf den Aufheizfaktor (Faktor = 1 + Stufe x Wert). */
	public double efficiencyHeatPerLevel = 0.25;

	private static java.util.Map<String, Double> defaultPickaxeHeatFactors() {
		java.util.Map<String, Double> m = new java.util.LinkedHashMap<>();
		m.put("minecraft:wooden_pickaxe", 3.5);
		m.put("minecraft:stone_pickaxe", 1.2);
		m.put("minecraft:iron_pickaxe", 0.65);
		m.put("minecraft:diamond_pickaxe", 0.6);
		m.put("minecraft:netherite_pickaxe", 0.65);
		m.put("minecraft:golden_pickaxe", 0.75);
		return m;
	}
	/** Erlaubte Kuehlmittel aus der Versorgungskiste (Item-ID zu Prozent Hitze, die sie senken). Eimer kommen leer zurueck. */
	public java.util.Map<String, Integer> coolants = defaultCoolants();

	private static java.util.Map<String, Integer> defaultCoolants() {
		java.util.Map<String, Integer> m = new java.util.LinkedHashMap<>();
		m.put("minecraft:snowball", 10);
		m.put("minecraft:snow_block", 40);
		m.put("minecraft:ice", 50);
		m.put("minecraft:water_bucket", 50);
		m.put("minecraft:powder_snow_bucket", 60);
		m.put("minecraft:packed_ice", 100);
		m.put("minecraft:blue_ice", 100);
		return m;
	}

	/** Weitere Bloecke (Block-IDs), die der Roboter als Baumaterial verbauen darf, zusaetzlich zum Tag bohrroboter:building_blocks. Fallende Bloecke, Behaelter und Nicht-Vollbloecke werden nie verbaut. */
	public List<String> extraBuildBlocks = new ArrayList<>();
	/** Bruecken und Loecher duerfen als Ersatz passendes Material aus der Ertragskiste nehmen (Loecher zuerst von dort). */
	public boolean buildFromYield = true;
	/** Prellbock: beim ersten Gleis einen normalen Baublock aus der Versorgungskiste direkt hinter die erste Schiene setzen, damit eine Lore dort stoppt. */
	public boolean startBumper = true;
	/** Schotter (Kies) als Unterbau unter Schienen legen, wenn Kies in der Versorgungskiste liegt (nicht unter Redstone-Bloecken). */
	public boolean railGravelBed = true;
	/** Stromquelle der Antriebsschienen: "REDSTONE_BLOCK" (ersetzt den Boden darunter) oder "REDSTONE_TORCH" (neben der Schiene, ab 2 Breite). */
	public String railPowerSource = "REDSTONE_BLOCK";
	/** Wandfackeln an (Wert groesser 0) oder aus (0); der Abstand wird aus den Lichtwerten berechnet, siehe TorchPlanner. */
	public int torchInterval = 8;
	/** Kleinstes Blocklicht auf dem Tunnelboden, das die Fackelplanung sichern soll (1 reicht gegen Monster-Spawn, 2 mit Reserve). */
	public int torchMinLight = 2;
	/** Version des Dateiformats. Fehlt sie (aeltere Datei), werden veraltete Standardwerte migriert (F-056). */
	public int configVersion = 4;
	/** Helligkeit des Lichtblocks am Roboter (0 = aus, hoechstens 15). Siehe LightService. */
	public int lightLevel = 12;

	/** Schwaches Restlicht, solange nur noch die Brennkammer brennt (0 = aus, hoechstens 15). */
	public int glowLightLevel = 4;
	/** Sounds des Roboters (Bohren, Fahren, Start/Stopp). */
	public boolean sounds = true;
	/** Lautstaerke der Roboter-Sounds, 0.0 bis 1.0. */
	public double soundVolume = 1.0;
	/** Partikel (Staub beim Bohren, Rauch aus den Brennkammern). */
	public boolean particles = true;
	/** Stoppgrund als Text ueber dem Roboter anzeigen. */
	public boolean statusText = true;
	/** Zusaetzliche Bloecke, die nie abgebaut werden (Block-IDs, z. B. "minecraft:obsidian"). */
	public List<String> blacklist = new ArrayList<>();

	public static BohrConfig get() {
		return instance;
	}

	/** Ersetzt die aktive Konfiguration (fuer Tests). */
	public static void set(BohrConfig config) {
		instance = config;
	}

	/** Liest die Datei oder legt sie mit Standardwerten an. Fehler fuehren zu den Standardwerten. */
	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("bohrroboter.json");
		BohrConfig loaded = null;
		if (Files.exists(path)) {
			try (Reader reader = Files.newBufferedReader(path)) {
				com.google.gson.JsonObject json = GSON.fromJson(reader, com.google.gson.JsonObject.class);
				if (json != null) {
					loaded = GSON.fromJson(json, BohrConfig.class);
					if (loaded != null && (!json.has("configVersion") || json.get("configVersion").getAsInt() < 4)) {
						// Version 3/4: neues Hitze-/Kuehlmodell (Spitzhacken-Faktoren, Kuehlwert je Einheit). Alte Werte passen nicht mehr.
						BohrConfig d = new BohrConfig();
						loaded.blockHeat = d.blockHeat;
						loaded.coolDownSeconds = d.coolDownSeconds;
						loaded.workCoolFactor = d.workCoolFactor;
						loaded.overheatRecoverPercent = d.overheatRecoverPercent;
						loaded.overheatSpeedFactor = d.overheatSpeedFactor;
						loaded.autoCoolStartPercent = d.autoCoolStartPercent;
						loaded.autoCoolTargetPercent = d.autoCoolTargetPercent;
						loaded.coolantRatePercentPerSecond = d.coolantRatePercentPerSecond;
						loaded.coolants = d.coolants;
						loaded.configVersion = 4;
					}
					if (!json.has("configVersion") && loaded != null && loaded.torchInterval == 0) {
						// Alter Standard war 0 (keine Fackeln); der Schalter im Optionen-Tab regelt es jetzt je Roboter.
						loaded.torchInterval = 8;
					}
					if (!json.has("configVersion") && loaded != null && loaded.soundVolume == 0.6) {
						// Alter Standard 0.6 war zu leise (Test); neuer Standard 1.0.
						loaded.soundVolume = 1.0;
					}
				}
			} catch (IOException | RuntimeException e) {
				BohrroboterMod.LOGGER.error("Config {} unlesbar, Standardwerte werden benutzt", path, e);
			}
		}
		instance = loaded == null ? new BohrConfig() : loaded;
		instance.validate();
		try (Writer writer = Files.newBufferedWriter(path)) {
			GSON.toJson(instance, writer);
		} catch (IOException e) {
			BohrroboterMod.LOGGER.warn("Config {} nicht schreibbar", path, e);
		}
	}

	/** Bringt ungueltige Werte in einen sinnvollen Bereich. */
	public void validate() {
		miningSpeedFactor = Math.max(0.01, Math.min(100.0, miningSpeedFactor));
		driveTicksPerBlock = Math.max(1, Math.min(200, driveTicksPerBlock));
		driveOnlyTicksPerBlock = Math.max(1, Math.min(200, driveOnlyTicksPerBlock));
		settleTicks = Math.max(1, Math.min(200, settleTicks));
		maxSettleRounds = Math.max(1, Math.min(100, maxSettleRounds));
		maxFluidRounds = Math.max(1, Math.min(100, maxFluidRounds));
		waterSettleTicks = Math.max(1, Math.min(400, waterSettleTicks));
		lavaSettleTicks = Math.max(1, Math.min(400, lavaSettleTicks));
		retryTicks = Math.max(1, Math.min(1200, retryTicks));
		drillDamage = Math.max(0.0F, Math.min(100.0F, drillDamage));
		drillDamageInterval = Math.max(1, Math.min(200, drillDamageInterval));
		fuelPerStep = Math.max(0, Math.min(100000, fuelPerStep));
		fuelPerBlock = Math.max(0, Math.min(100000, fuelPerBlock));
		maxTunnelWidth = Math.max(1, Math.min(15, maxTunnelWidth));
		maxTunnelHeight = Math.max(2, Math.min(15, maxTunnelHeight));
		bridgeWallHeight = Math.max(0, Math.min(8, bridgeWallHeight));
		poweredRailInterval = Math.max(1, Math.min(1000, poweredRailInterval));
		torchInterval = Math.max(0, Math.min(1000, torchInterval));
		torchMinLight = Math.max(1, Math.min(8, torchMinLight));
		if (railPowerSource == null || !(railPowerSource.equalsIgnoreCase("REDSTONE_BLOCK") || railPowerSource.equalsIgnoreCase("REDSTONE_TORCH"))) {
			railPowerSource = "REDSTONE_BLOCK";
		}
		lightLevel = Math.max(0, Math.min(15, lightLevel));
		glowLightLevel = Math.max(0, Math.min(15, glowLightLevel));
		soundVolume = Math.max(0.0, Math.min(1.0, soundVolume));
		blockHeat = Math.max(0.0, Math.min(1.0, blockHeat));
		overheatRecoverPercent = Math.max(1.0, Math.min(100.0, overheatRecoverPercent));
		autoCoolStartPercent = Math.max(0.5, Math.min(99.0, autoCoolStartPercent));
		autoCoolTargetPercent = Math.max(0.0, Math.min(autoCoolStartPercent - 1.0, autoCoolTargetPercent));
		workCoolFactor = Math.max(0.0, Math.min(1.0, workCoolFactor));
		coolDownSeconds = Math.max(1.0, Math.min(3600.0, coolDownSeconds));
		overheatSpeedFactor = Math.max(0.05, Math.min(1.0, overheatSpeedFactor));
		heatGlowThreshold = Math.max(0.0, Math.min(0.99, heatGlowThreshold));
		coolantRatePercentPerSecond = Math.max(0.5, Math.min(1000.0, coolantRatePercentPerSecond));
		heatPerCoolUnit = Math.max(0.1, Math.min(100.0, heatPerCoolUnit));
		efficiencyHeatPerLevel = Math.max(0.0, Math.min(5.0, efficiencyHeatPerLevel));
		if (pickaxeHeatFactors == null) {
			pickaxeHeatFactors = defaultPickaxeHeatFactors();
		}
		pickaxeHeatFactors.replaceAll((k, v) -> v == null ? 1.0 : Math.max(0.0, Math.min(50.0, v)));
		if (coolants == null) {
			coolants = defaultCoolants();
		}
		if (extraBuildBlocks == null) {
			extraBuildBlocks = new ArrayList<>();
		}
		if (blacklist == null) {
			blacklist = new ArrayList<>();
		}
	}
}
