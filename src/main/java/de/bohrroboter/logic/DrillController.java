package de.bohrroboter.logic;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Zustandsmaschine des Roboters (nur Server). Verteilt die Arbeit auf viele Ticks, hoechstens ein
 * Block wird pro Tick abgebaut.
 *
 * Ablauf einer Lage: PRECHECK -> MINE -> (SETTLE -> MINE)* -> ADVANCE -> PRECHECK ...
 * Phase 3 (MVP): fester Querschnitt 3x3, keine Bruecken.
 * Phase 5: Einstellungen (Querschnitt, Modus, Richtung, Abbiegen, Einzelschritt), siehe {@link RobotSettings}.
 * Phase 4: Brennstoff (Brennzeit-Puffer, siehe {@link FuelService}), Abnutzung der Spitzhacke, Wechsel auf die
 * naechste passende Spitzhacke.
 */
public class DrillController {
	private final DrillRobotEntity robot;
	private RobotState state = RobotState.OFF;
	private StopReason stopReason = StopReason.NONE;

	private int timer;
	private int settleRounds;
	/** Durchlaeufe pro Lage, in denen Fluessigkeit im Querschnitt entfernt wurde (laeuft sie immer wieder nach: Einbruch). */
	private int fluidRounds;
	private boolean fluidRemovedThisRound;
	private boolean lastFluidLava;
	private boolean minedThisRound;
	private @Nullable BlockPos miningPos;
	private float progress;
	private int advanceTicks;
	private @Nullable Vec3 advanceFrom;
	private @Nullable Vec3 advanceTo;
	private boolean stopRequested;
	private int stopSignature;
	private int resumeTimer;

	private RobotSettings settings = new RobotSettings();
	/** Querschnitt der laufenden Lage (wird im PRECHECK aus den Einstellungen uebernommen). */
	private int curWidth = 3;
	private int curHeight = 3;
	/** Abbiegen laeuft: Richtung und Nummer der Lage in der neuen Richtung (1 bis Laenge-1). */
	private @Nullable Direction turnDir;
	private int turnLayer;
	/** Vor dem Abbiegen: noch fehlende gerade Lagen, damit die Ecke ganz ausgeraeumt ist (Nummer der laufenden Lage, Anzahl). */
	private boolean preActive;
	private int preK;
	private int preMax;
	/** Ziel-Blickrichtung am Ende einer Drehfahrt (nur gesetzt, solange der Sprung laeuft). */
	private @Nullable Direction advanceFacing;
	/** Genau ein Schritt, danach aus (Einzelschritt oder Knopf "1 Schritt"). */
	private boolean singleRun;
	/** Feste Bloecke im Ring zu Beginn der Lage; was davon spaeter Luft ist, ist ein Loch (z. B. nach Kies). */
	private final java.util.Set<BlockPos> ringSolid = new java.util.HashSet<>();
	/** Normale Schienen seit der letzten Antriebsschiene (Abstand = Intervall; zu Beginn faellig, damit der Start einen Antrieb hat) und Fackelzaehler. */
	private int railsSincePowered = Integer.MAX_VALUE / 2;
	/** Feld, das das Heck beim laufenden Schritt verlaesst, und Fahrtrichtung dabei (null = keine Schiene legen). */
	private @Nullable BlockPos railCell;
	private @Nullable Direction railMoveDir;
	/** Fahrtrichtung beim Verlassen des vorigen Schienenfelds (zur Kurvenerkennung). */
	private @Nullable Direction prevRailDir;
	/** Zu harte Bloecke dieser Lage, die uebersprungen werden. */
	private final java.util.Set<BlockPos> skipped = new java.util.HashSet<>();

	/** Rest der verbrannten Brennzeit in Ticks (Puffer, wie die Brennzeit eines Ofens). */
	private int fuelTicks;
	/** Brennzeit des zuletzt eingelegten Brennstoffs, nur fuer die Balkenanzeige. */
	private int fuelMax;
	/** Platz der aktiven Spitzhacke in der Versorgungskiste, -1 wenn keine gewaehlt ist. */
	private int activeToolSlot = -1;

	public DrillController(DrillRobotEntity robot) {
		this.robot = robot;
	}

	public RobotState getState() {
		return this.state;
	}

	public StopReason getStopReason() {
		return this.stopReason;
	}

	public int getFuelTicks() {
		return this.fuelTicks;
	}

	/** Setzt den Brennzeit-Puffer (fuer Tests und Laden). */
	public void setFuelTicks(int ticks, int max) {
		this.fuelTicks = Math.max(0, ticks);
		this.fuelMax = Math.max(this.fuelTicks, max);
		this.robot.syncFuel(this.fuelTicks, this.fuelMax);
	}

	/**
	 * Stellt sicher, dass mindestens {@code needed} Brennzeit im Puffer ist. Fehlt sie, wird Brennstoff aus der
	 * Brennkammer verbrannt. Liefert false, wenn der Brennstoff nicht reicht.
	 */
	private boolean ensureFuel(ServerLevel level, int needed) {
		needed *= fuelFactor();
		while (this.fuelTicks < needed) {
			int burned = FuelService.burnNext(level, this.robot, this.robot.getInventories().fuel());
			if (burned <= 0) {
				return false;
			}
			this.fuelTicks += burned;
			this.fuelMax = burned;
		}
		this.robot.syncFuel(this.fuelTicks, this.fuelMax);
		return true;
	}

	private void consumeFuel(int amount) {
		this.fuelTicks = Math.max(0, this.fuelTicks - amount * fuelFactor());
		this.robot.syncFuel(this.fuelTicks, this.fuelMax);
	}

	private void setActiveToolSlot(int slot) {
		this.activeToolSlot = slot;
		this.robot.syncToolSlot(slot);
	}

	// ---- Befehle ----

	/** Nur fuer Tests: eigene Config fuer diesen Roboter (die globale Config ist zwischen gleichzeitigen Tests geteilt). */
	private @Nullable BohrConfig configOverride;

	/** Nur fuer Tests: feste Debug-Faktoren fuer diesen Roboter (der globale Modus ist zwischen gleichzeitigen Tests geteilt). */
	private int testFuelFactor;
	private int testWearFactor;

	public void setDebugFactorsForTest(int fuel, int wear) {
		this.testFuelFactor = fuel;
		this.testWearFactor = wear;
	}

	private int fuelFactor() {
		return this.testFuelFactor > 0 ? this.testFuelFactor : DebugMode.fuelFactor();
	}

	private int wearFactor() {
		return this.testWearFactor > 0 ? this.testWearFactor : DebugMode.wearFactor();
	}

	public void setConfigOverride(@Nullable BohrConfig config) {
		this.configOverride = config;
	}

	/** Wirksame Config (Test-Ueberschreibung oder globale). */
	public BohrConfig config() {
		return cfg();
	}

	private BohrConfig cfg() {
		return this.configOverride != null ? this.configOverride : BohrConfig.get();
	}

	public RobotSettings getSettings() {
		return this.settings;
	}

	private void syncSettings() {
		this.settings.pendingBackward = this.pendingBackward;
		this.robot.syncSettings(this.settings.pack());
	}

	/** Uebernimmt Einstellungen (Laden, Tests). */
	public void setSettings(RobotSettings settings) {
		this.settings = settings;
		syncSettings();
	}

	/** Breite des Querschnitts um {@code delta} aendern (mit Grenzen). Wirkt ab der naechsten Lage. */
	public void changeWidth(int delta) {
		setSize(this.settings.width() + delta, this.settings.height());
	}

	/** Hoehe des Querschnitts um {@code delta} aendern (mit Grenzen). Wirkt ab der naechsten Lage. */
	public void changeHeight(int delta) {
		setSize(this.settings.width(), this.settings.height() + delta);
	}

	public void setSize(int width, int height) {
		this.settings.setSize(width, height);
		syncSettings();
	}

	/** Bohren an / nur fahren. Beides geht vorwaerts und rueckwaerts. */
	public void toggleMode() {
		this.settings.mode = this.settings.mode == RobotSettings.Mode.DRILL ? RobotSettings.Mode.DRIVE : RobotSettings.Mode.DRILL;
		syncSettings();
		resumeAfterSettingChange();
	}

	/**
	 * Ein Stopp, den die Umstellung beheben kann (z. B. "Fluessigkeit voraus" und dann "Fluessigkeit sichern" an):
	 * Der Roboter macht mit der neuen Einstellung selbst weiter. Wer ihn per Knopf ausgeschaltet hat, bleibt aus.
	 */
	private void resumeAfterSettingChange() {
		if (this.state == RobotState.STOPPED && this.stopReason.isFixedBySettings()) {
			startRun(this.singleRun);
		}
	}

	public void toggleSkipHard() {
		this.settings.skipHard = !this.settings.skipHard;
		syncSettings();
		resumeAfterSettingChange();
	}

	public void toggleBridges() {
		this.settings.bridges = !this.settings.bridges;
		syncSettings();
		resumeAfterSettingChange();
	}

	public void toggleFluids() {
		this.settings.fluids = !this.settings.fluids;
		syncSettings();
		resumeAfterSettingChange();
	}

	public void toggleRails() {
		this.settings.rails = !this.settings.rails;
		syncSettings();
		resumeAfterSettingChange();
	}

	/** Automatisches Kuehlen mit Kuehlmitteln ein oder aus. */
	public void toggleAutoCool() {
		this.settings.autoCool = !this.settings.autoCool;
		syncSettings();
	}

	/** Chat-Meldungen durchschalten: nur Besitzer, alle, aus. */
	public void toggleChat() {
		RobotSettings.ChatMode[] modes = RobotSettings.ChatMode.values();
		this.settings.chatMode = modes[(this.settings.chatMode.ordinal() + 1) % modes.length];
		syncSettings();
	}

	/** Schaltet "Wertloses aussortieren" ein oder aus. */
	public void toggleFilter() {
		this.settings.filter = !this.settings.filter;
		syncSettings();
	}

	/** Fackelseite durchschalten: rechts, links, aus. */

	public void toggleTorches() {
		RobotSettings.TorchSide[] sides = RobotSettings.TorchSide.values();
		this.settings.torchSide = sides[(this.settings.torchSide.ordinal() + 1) % sides.length];
		syncSettings();
	}

	public void toggleTracks() {
		this.settings.twoTracks = !this.settings.twoTracks;
		syncSettings();
	}

	public void toggleGlass() {
		this.settings.glass = !this.settings.glass;
		syncSettings();
	}

	/** Merkt ein Abbiegen fuer den naechsten Schritt vor; derselbe Knopf nochmal nimmt es zurueck. Nur vorwaerts. */
	public void requestTurn(RobotSettings.Turn turn) {
		if ((this.settings.backward && !this.state.isIdle()) || this.turnDir != null) {
			return;
		}
		this.settings.backward = false;
		this.settings.turn = this.settings.turn == turn ? RobotSettings.Turn.NONE : turn;
		syncSettings();
	}

	/** Ticks, die ein Tastendruck auf Vorwaerts/Rueckwaerts nachwirkt (der Client wiederholt ihn jeden Tick, solange die Taste gehalten wird; danach stoppt der Roboter). */
	private static final int HOLD_TICKS = 6;
	private int holdTimer;

	/**
	 * Startet oder setzt fort, immer vorwaerts und fortlaufend. Wirkt nur im Zustand OFF oder STOPPED.
	 */
	public void start() {
		if (this.state.isIdle() && this.settings.backward) {
			this.settings.backward = false;
			syncSettings();
		}
		if (this.state == RobotState.OFF) {
			this.railsLaid = false; // neuer Tunnel: fehlende Schienen stoppen erst, wenn schon welche verlegt wurden
		}
		startRun(false);
	}

	/**
	 * Vorwaerts/Rueckwaerts-Taste (manuell): wirkt nur, solange sie gehalten wird (der Client wiederholt den Befehl jeden Tick).
	 * Beim Loslassen stoppt der Roboter sofort, der Abbaufortschritt wird verworfen; nur ein begonnener Schritt zwischen
	 * zwei Bloecken wird noch beendet. Bohrt oder faehrt je nach Modus.
	 */
	public void move(boolean backward) {
		boolean held = this.holdTimer > 0;
		this.holdTimer = HOLD_TICKS;
		if (!this.state.isIdle()) {
			if (this.singleRun) {
				this.stopRequested = false; // Taste wieder gedrueckt, bevor der laufende Schritt zu Ende war
			}
			if (this.settings.backward != backward) {
				if (this.state == RobotState.ADVANCE) {
					// Mitten im Schritt zwischen zwei Bloecken: den Schritt noch zu Ende fahren (hoechstens ein paar Ticks),
					// dann wechselt die Richtung (siehe applyPendingDirection).
					this.pendingBackward = backward;
					syncSettings();
				} else {
					switchDirectionNow(backward); // Notfall-Rueckzug: sofort, die angefangene Lage wird abgebrochen
				}
			} else if (this.pendingBackward != null) {
				this.pendingBackward = null;
				syncSettings();
			}
			return;
		}
		if (held && this.state == RobotState.STOPPED) {
			return; // gehaltene Taste vor einem Hindernis: nicht jeden Tick neu versuchen
		}
		if (this.settings.backward != backward) {
			this.settings.backward = backward;
			if (backward) {
				this.settings.turn = RobotSettings.Turn.NONE;
			}
			syncSettings();
		}
		startRun(true);
	}

	/** Vorgemerkter Richtungswechsel (true = rueckwaerts), wird zwischen zwei Lagen uebernommen. */
	private @Nullable Boolean pendingBackward;

	/** Bricht die laufende Lage ab (auch ein begonnenes Abbiegen) und arbeitet sofort in die Gegenrichtung weiter. */
	private void switchDirectionNow(boolean backward) {
		clearCrack();
		this.turnDir = null;
		this.turnLayer = 0;
		this.preActive = false;
		this.skipped.clear();
		this.settleRounds = 0;
		this.minedThisRound = false;
		this.bridgeActive = false;
		this.pendingBackward = null;
		this.settings.backward = backward;
		if (backward) {
			this.settings.turn = RobotSettings.Turn.NONE;
		}
		syncSettings();
		this.timer = 0;
		announce(StopReason.NONE);
		setState(RobotState.PRECHECK);
	}

	/** Uebernimmt einen vorgemerkten Richtungswechsel, aber nur zwischen zwei Lagen und nicht mitten in einer Kurve. */
	private void applyPendingDirection() {
		if (this.pendingBackward == null || this.turnDir != null || this.preActive) {
			return;
		}
		boolean backward = this.pendingBackward;
		this.pendingBackward = null;
		if (this.settings.backward != backward) {
			this.settings.backward = backward;
			if (backward) {
				this.settings.turn = RobotSettings.Turn.NONE;
			}
		}
		syncSettings();
	}

	private void startRun(boolean single) {
		if (!this.state.isIdle()) {
			return;
		}
		if (this.pendingBackward != null) {
			this.pendingBackward = null;
			syncSettings();
		}
		this.singleRun = single;
		if (this.settings.manual != single) {
			this.settings.manual = single;
			syncSettings();
		}
		this.preActive = false;
		this.stopReason = StopReason.NONE;
		this.timer = 0;
		this.settleRounds = 0;
		this.minedThisRound = false;
		this.stopRequested = false;
		setState(RobotState.PRECHECK);
	}

	/** Haelt an. Eine laufende Fahrt wird noch zu Ende gefahren, damit der Roboter im Raster bleibt. */
	public void stop() {
		if (this.state == RobotState.ADVANCE) {
			this.stopRequested = true;
			return;
		}
		clearCrack();
		this.singleRun = false;
		this.stopReason = StopReason.NONE;
		setState(RobotState.OFF);
	}

	/** Zuletzt im Chat gemeldeter Stoppgrund (verhindert Wiederholungen, solange der Roboter nicht wieder gearbeitet hat). */
	private StopReason lastChatReason = StopReason.NONE;

	/**
	 * Meldet einen Stopp zusaetzlich im Chat, mit Roboternamen und Position: je nach Einstellung nur an den Besitzer
	 * (wenn online) oder an alle Spieler. Je Grund einmal, bis der Roboter wieder einen Schritt geschafft hat.
	 */
	/** Nur fuer Tests: faengt die Chat-Meldung ab, statt sie an Spieler zu senden. */
	private java.util.function.@Nullable Consumer<net.minecraft.network.chat.Component> chatSinkForTest;

	public void setChatSinkForTest(java.util.function.@Nullable Consumer<net.minecraft.network.chat.Component> sink) {
		this.chatSinkForTest = sink;
	}

	private void chatReport(StopReason reason) {
		if (reason == StopReason.NONE || reason == this.lastChatReason || this.settings.chatMode == RobotSettings.ChatMode.OFF
				|| !(this.robot.level() instanceof ServerLevel level)) {
			return;
		}
		this.lastChatReason = reason;
		sendChat(net.minecraft.network.chat.Component.translatable(reason.translationKey()));
	}

	/** Sendet eine Meldung mit Roboternamen und Position nach der Chat-Einstellung (nur Besitzer / alle / aus). */
	private void sendChat(net.minecraft.network.chat.Component text) {
		if (this.settings.chatMode == RobotSettings.ChatMode.OFF || !(this.robot.level() instanceof ServerLevel level)) {
			return;
		}
		net.minecraft.core.BlockPos at = this.robot.blockPosition();
		net.minecraft.network.chat.Component message = net.minecraft.network.chat.Component.empty()
				.append(this.robot.getLabel()).append(": ").append(text)
				.append(net.minecraft.network.chat.Component.literal(" (" + at.getX() + " " + at.getY() + " " + at.getZ() + ")")
						.withStyle(net.minecraft.ChatFormatting.GRAY));
		if (this.chatSinkForTest != null) {
			this.chatSinkForTest.accept(message);
			return;
		}
		var players = level.getServer().getPlayerList();
		if (this.settings.chatMode == RobotSettings.ChatMode.ALL) {
			players.getPlayers().forEach(p -> p.sendSystemMessage(message));
		} else if (this.robot.getOwnerId() != null) {
			var owner = players.getPlayer(this.robot.getOwnerId());
			if (owner != null) {
				owner.sendSystemMessage(message);
			}
		}
	}

	private void stopWith(StopReason reason) {
		chatReport(reason);
		clearCrack();
		this.stopReason = reason;
		this.stopSignature = inventorySignature();
		this.resumeTimer = 0;
		setState(RobotState.STOPPED);
	}

	/** Grobe Pruefsumme beider Kisten, um zu merken, dass der Spieler etwas geleert oder nachgelegt hat. */
	private int inventorySignature() {
		int sig = 1;
		for (net.minecraft.world.Container c : new net.minecraft.world.Container[] {
				this.robot.getInventories().yield(), this.robot.getInventories().supply(), this.robot.getInventories().fuel() }) {
			for (int i = 0; i < c.getContainerSize(); i++) {
				ItemStack stack = c.getItem(i);
				sig = sig * 31 + (stack.isEmpty() ? 0 : stack.getItem().hashCode() * 17 + stack.getCount() * 7 + stack.getDamageValue());
			}
		}
		return sig;
	}

	/**
	 * Behebbare Stopps (Kiste voll, Spitzhacke, Brennstoff ...): Sobald sich der Kisteninhalt aendert (oder der Chunk
	 * geladen ist), macht der Roboter allein weiter. Ein Stopp per Knopf (Aus) bleibt aus.
	 */
	private void tryResume(ServerLevel level) {
		if (this.state != RobotState.STOPPED || !this.stopReason.isRecoverable() || ++this.resumeTimer < 10) {
			return;
		}
		this.resumeTimer = 0;
		boolean changed = inventorySignature() != this.stopSignature;
		if (!changed && this.stopReason == StopReason.CHUNK_NOT_LOADED) {
			changed = level.isLoaded(nextLayer());
		}
		if (changed) {
			startRun(this.singleRun);
		}
	}

	private void setState(RobotState newState) {
		this.state = newState;
		if (newState.isIdle() && this.settings.manual) {
			this.settings.manual = false;
			syncSettings();
		}
		this.robot.syncStatus(newState, this.stopReason);
	}

	// ---- Tick ----

	public void tick(ServerLevel level) {
		if (this.holdTimer > 0) {
			this.holdTimer--;
		}
		if (this.singleRun && this.holdTimer == 0 && !this.state.isIdle()) {
			// Manuell: Taste losgelassen, sofort aufhoeren (mitten im Schritt zwischen zwei Bloecken nur diesen Schritt beenden)
			stop();
		}
		this.heatedThisTick = false;
		if (this.fuelTicks > 0 && (this.state == RobotState.OFF || this.state == RobotState.STOPPED)) {
			// Wie beim Ofen: Das angefangene Brennstoff-Item brennt nach dem Ausschalten zu Ende (Flamme sinkt auf 0, Qualm bleibt
			// so lange), es wird kein neues nachgelegt.
			this.fuelTicks--;
			this.robot.syncFuel(this.fuelTicks, this.fuelMax);
		}
		switch (this.state) {
			case PRECHECK -> precheck(level);
			case SECURE -> secure(level);
			case MINE -> mine(level);
			case SETTLE -> settle(level);
			case ADVANCE -> advance(level);
			case STOPPED -> tryResume(level);
			default -> {
			}
		}
		updateHeat();
	}

	// ---- Ueberhitzung ----

	/** Hitze des Bohrkopfs 0..1; steigt nur beim Bohren, sinkt sonst. */
	private float heat;
	/** Ueberhitzt: gilt ab 100 % bis die Hitze auf 100 % minus overheatRecoverPercent (Standard 80 %) gefallen ist (halbe Abbaugeschwindigkeit). */
	private boolean overheated;
	private boolean heatedThisTick;

	public float getHeat() {
		return this.heat;
	}

	public boolean isOverheated() {
		return this.overheated;
	}

	/** Nur fuer Tests und Debug: Hitze setzen. */
	public void setHeatForTest(float heat, boolean overheated) {
		this.heat = Math.max(0.0F, Math.min(1.0F, heat));
		this.overheated = overheated;
		this.robot.syncHeat(this.heat, this.overheated, coolFraction());
	}

	/** Pro Tick: abkuehlen (nicht waehrend des Hammerns; das Aufheizen passiert je Block), Ueberhitzt-Zustand fuehren, ggf. Kuehlmittel einwerfen. */
	private void updateHeat() {
		BohrConfig config = cfg();
		// Die Hitze steigt je abgebautem Block (addBlockHeat), waehrend des Hammerns bleibt sie. Pausen zwischen zwei Lagen (Nachruecken, Absichern,
		// Nachrieseln) kuehlen nur schwach (workCoolFactor), ein echter Stillstand oder reines Fahren voll.
		boolean working = !this.settings.manual && (this.state == RobotState.MINE || this.state == RobotState.SETTLE
				|| this.state == RobotState.ADVANCE || this.state == RobotState.SECURE);
		if (!this.heatedThisTick) {
			double factor = working ? config.workCoolFactor : 1.0;
			this.heat = Math.max(0.0F, this.heat - (float) (factor / (config.coolDownSeconds * 20.0)));
		}
		this.heatedThisTick = false;
		// Kuehlvorrat: Ein Kuehlmittel wird in den Vorrat geladen (wenn er leer ist und die Hitze autoCoolStartPercent erreicht oder
		// "Ueberhitzt" gilt) und gibt dann stetig Kuehlleistung ab, solange die Hitze ueber autoCoolTargetPercent liegt. So sinkt
		// die Temperatur langsam statt zu springen, der Vorrat nimmt dabei ab, ist er leer, kommt das naechste Item.
		if (this.settings.autoCool && this.state != RobotState.OFF && (working || this.overheated)) {
			if (this.coolReserve <= 0.0F && (this.overheated || this.heat >= config.autoCoolStartPercent / 100.0)) {
				loadCoolant(config);
			}
			if (this.coolReserve > 0.0F && this.heat > config.autoCoolTargetPercent / 100.0) {
				float dose = (float) Math.min(Math.min(this.coolReserve, config.coolantRatePercentPerSecond / 100.0 / 20.0),
						this.heat - config.autoCoolTargetPercent / 100.0); // nur so viel, wie Hitze da ist: Verbrauch folgt dem Bedarf
				this.coolReserve -= dose;
				this.heat = Math.max(0.0F, this.heat - dose);
			}
		}
		if (this.heat >= 1.0F) {
			if (!this.overheated) {
				// einmal je Ueberhitzung im Chat melden (Zustand endet erst deutlich unter 100 %, also kein Spam)
				sendChat(net.minecraft.network.chat.Component.translatable("state.bohrroboter.overheated"));
			}
			this.overheated = true;
		}
		float recoverAt = recoverThreshold(config);
		if (this.overheated && this.heat <= recoverAt) {
			this.overheated = false; // Hysterese: erst wenn er spuerbar abgekuehlt ist, nicht schon beim Nachruecken
		}
		this.robot.syncHeat(this.heat, this.overheated, coolFraction());
	}

	/** Hitze (0..1), bei der oder unter der "Ueberhitzt" endet. */
	private static float recoverThreshold(BohrConfig config) {
		return (float) (1.0 - config.overheatRecoverPercent / 100.0);
	}

	/** Geladenes Kuehlmittel in Prozent Hitze (0..1) und Rest davon, fuer den blauen Balken. */
	private float coolReserve;
	private float coolReserveMax;

	/** Kuehlvorrat in Hitze-Anteilen (kann ueber 1,0 liegen), nur fuer Tests. */
	public float coolReserveForTest() {
		return this.coolReserve;
	}

	private float coolFraction() {
		return this.coolReserveMax > 0.0F ? this.coolReserve / this.coolReserveMax : 0.0F;
	}

	/**
	 * Laedt das kleinste verfuegbare Kuehlmittel aus der Versorgungskiste in den Kuehlvorrat (Eimer kommen leer zurueck).
	 * Wasser in der Umgebung kuehlt nicht (Exploit-Schutz).
	 */
	private void loadCoolant(BohrConfig config) {
		Container supply = this.robot.getInventories().supply();
		int bestSlot = -1;
		int bestPercent = 0;
		for (int i = 0; i < supply.getContainerSize(); i++) {
			ItemStack stack = supply.getItem(i);
			if (stack.isEmpty()) {
				continue;
			}
			Integer percent = config.coolants.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
			if (percent == null || percent <= 0 || (isBucket(stack) && !emptyBucketFits(supply, stack))) {
				continue;
			}
			if (bestSlot < 0 || percent < bestPercent) {
				bestSlot = i;
				bestPercent = percent;
			}
		}
		if (bestSlot < 0) {
			return;
		}
		ItemStack stack = supply.getItem(bestSlot);
		boolean bucket = isBucket(stack);
		stack.shrink(1);
		if (bucket) {
			ItemStack empty = new ItemStack(net.minecraft.world.item.Items.BUCKET);
			if (stack.isEmpty()) {
				supply.setItem(bestSlot, empty);
			} else {
				supply.setItem(bestSlot, stack);
				((net.minecraft.world.SimpleContainer) supply).addItem(empty);
			}
		}
		supply.setChanged();
		this.coolReserve = (float) (bestPercent * config.heatPerCoolUnit / 100.0);
		this.coolReserveMax = this.coolReserve;
	}

	/** Eimer mit Inhalt (Wasser, Pulverschnee, Lava ...): kommen nach dem Gebrauch leer zurueck. */
	private static boolean isBucket(ItemStack stack) {
		return stack.getItem() instanceof net.minecraft.world.item.BucketItem || stack.getItem() instanceof net.minecraft.world.item.SolidBucketItem;
	}

	/** Der leere Eimer muss zurueck in die Kiste passen (an die Stelle des Eimers oder in einen freien Platz). */
	private static boolean emptyBucketFits(Container supply, ItemStack bucketStack) {
		return bucketStack.getCount() == 1 || MiningService.fits(supply, List.of(new ItemStack(net.minecraft.world.item.Items.BUCKET)));
	}

	private Direction facing() {
		return this.robot.getFacing();
	}

	/** Richtung, in der der Querschnitt der aktuellen Lage ausgerichtet ist (beim Abbiegen die neue Richtung). */
	private Direction orient() {
		return this.turnDir != null ? this.turnDir : facing();
	}

	/** Mitte des vordersten (Bohrkopf-)Blocks beziehungsweise des hintersten Blocks, je nach Vorzeichen. */
	private BlockPos endBlock(int sign) {
		Direction f = facing();
		double off = sign * (this.robot.length() - 1) / 2.0;
		Vec3 p = this.robot.position();
		return BlockPos.containing(p.x + f.getStepX() * off, p.y + 0.01, p.z + f.getStepZ() * off);
	}

	/** Block unten in der Mitte der Lage, die gerade bearbeitet wird. */
	private BlockPos nextLayer() {
		if (this.preActive) {
			return endBlock(1).relative(facing(), this.preK);
		}
		if (this.turnDir != null) {
			return endBlock(1).relative(this.turnDir, this.turnLayer);
		}
		if (this.settings.backward) {
			return endBlock(-1).relative(facing().getOpposite());
		}
		return endBlock(1).relative(facing());
	}

	/** Nur fahren, ohne Bohren: im Modus "Nur fahren" und immer beim Rueckwaerts (nach hinten wird nichts abgebaut oder gebaut). */
	private boolean driving() {
		return isDriveOnly();
	}

	/** Wie {@link #driving()}, fuer Anzeige und Ton (Bohrkopf dreht nur beim Bohren). */
	public boolean isDriveOnly() {
		return this.settings.mode == RobotSettings.Mode.DRIVE || this.settings.backward;
	}

	/** true, wenn ein Block nicht im Weg ist (keine Kollisionsform, z. B. Luft, Schienen, Fackeln). */
	private static boolean passable(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private void precheck(ServerLevel level) {
		if (this.timer > 0) {
			this.timer--;
			return;
		}
		applyPendingDirection();
		// Neuer Schritt mit vorgemerktem Abbiegen: erst in der neuen Richtung vorarbeiten, dann umspringen.
		if (this.turnDir == null && this.settings.turn != RobotSettings.Turn.NONE && !this.settings.backward && !this.preActive) {
			Direction newDir = this.settings.turn == RobotSettings.Turn.LEFT
					? facing().getCounterClockWise() : facing().getClockWise();
			int extra = driving() ? 0 : cornerExtraLayers(newDir);
			if (extra > 0) {
				// Erst die Ecke ausraeumen: gerade weiter bohren, ohne zu fahren (sonst bleibt eine Kante stehen).
				this.preActive = true;
				this.preK = 1;
				this.preMax = extra;
			} else {
				beginTurn(newDir);
			}
		}
		this.curWidth = this.settings.width();
		this.curHeight = this.settings.height();
		this.skipped.clear();
		BlockPos layer = nextLayer();
		Direction o = orient();
		List<BlockPos> section = TunnelGeometry.crossSection(layer, o, this.curWidth, this.curHeight);
		List<List<BlockPos>> checked;
		if (driving()) {
			checked = List.of(section);
		} else {
			List<BlockPos> ring = TunnelGeometry.ring(layer, o, this.curWidth, this.curHeight);
			List<BlockPos> beyond = TunnelGeometry.crossSection(layer.relative(o), o, this.curWidth, this.curHeight);
			checked = List.of(section, ring, beyond);
		}

		for (List<BlockPos> cells : checked) {
			for (BlockPos pos : cells) {
				if (!level.isLoaded(pos)) {
					stopWith(StopReason.CHUNK_NOT_LOADED);
					return;
				}
			}
		}
		// Ohne den Schalter "Fluessigkeiten absichern" (und beim Fahren) gilt: im Zweifel anhalten.
		if (driving() || !this.settings.fluids) {
			for (List<BlockPos> cells : checked) {
				for (BlockPos pos : cells) {
					if (!level.getFluidState(pos).isEmpty()) {
						stopWith(StopReason.FLUID_AHEAD);
						return;
					}
				}
			}
		}
		if (driving()) {
			// Nur fahren: Der Tunnel muss frei sein, sonst bleibt er davor stehen.
			for (BlockPos pos : section) {
				if (!passable(level, pos)) {
					stopWith(StopReason.PATH_BLOCKED);
					return;
				}
			}
		}
		// Kein Schweben: Ohne Bruecken (oder beim Fahren) muss unter dem naechsten Feld ein tragender Boden sein.
		if ((driving() || !this.settings.bridges) && this.turnDir == null && !this.preActive) {
			BlockPos below = layer.below();
			if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
				stopWith(StopReason.NO_FLOOR);
				return;
			}
		}
		// Ohne Brennstoff fuer wenigstens einen Schritt gar nicht erst anfangen.
		if (!ensureFuel(level, cfg().fuelPerStep)) {
			stopWith(StopReason.NO_FUEL);
			return;
		}
		// Lebewesen im Weg: warten und es spaeter erneut versuchen.
		AABB box = new AABB(section.getFirst()).minmax(new AABB(section.getLast()));
		List<LivingEntity> inWay = level.getEntitiesOfClass(LivingEntity.class, box, e -> !(e instanceof FakePlayer));
		if (!inWay.isEmpty()) {
			// Nicht stillschweigend warten: Status zeigen, und der laufende Bohrkopf verletzt, was davor steht.
			announce(StopReason.MOB_IN_WAY);
			if (!driving()) {
				hurtDrillZone(level, inWay);
			}
			this.timer = Math.min(cfg().retryTicks, Math.max(1, cfg().drillDamageInterval));
			return;
		}
		announce(StopReason.NONE);
		this.settleRounds = 0;
		this.fluidRounds = 0;
		this.fluidRemovedThisRound = false;
		this.minedThisRound = false;
		if (driving()) {
			layerDone(level, layer);
		} else {
			this.bridgeActive = false;
			setState(RobotState.SECURE);
		}
	}

	/** In dieser Lage wurde Bodenbedarf erkannt: Seitenwaende (und Decke) gehoeren zur Bruecke dazu. */
	private boolean bridgeActive;

	private static boolean isLiquid(ServerLevel level, BlockPos pos) {
		return level.getBlockState(pos).getBlock() instanceof LiquidBlock;
	}

	/** Dichtet eine Zelle gegen Wasser oder Lava ab; mit "Glastunnel" bevorzugt aus Glas. */
	private boolean seal(ServerLevel level, BlockPos pos) {
		return BuildService.placeSeal(level, this.robot.getInventories().supply(), pos, this.settings.glass);
	}

	/** Baut Brueckenteile und schliesst Loecher mit normalem Baumaterial (nie Glas) passend zur Umgebung. */
	private boolean build(ServerLevel level, BlockPos pos, boolean yieldFirst) {
		return BuildService.placeBuild(level, this.robot.getInventories().build(), this.robot.getInventories().supply(), this.robot.getInventories().yield(), pos,
				BuildService.neighborMaterial(level, pos), yieldFirst, cfg());
	}

	/** Fester Block (voller Kollisionsblock, keine Fluessigkeit) an dieser Stelle? */
	private static boolean solid(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return !(state.getBlock() instanceof LiquidBlock) && state.isCollisionShapeFullBlock(level, pos);
	}

	/**
	 * Sichert die Lage, ein Bauvorgang pro Tick: erst Fluessigkeiten im Ring und in der Front abdichten, dann bei
	 * fehlendem Boden eine Bruecke (Boden, Seitenwaende, optional Decke) bauen.
	 */
	private void secure(ServerLevel level) {
		BlockPos layer = nextLayer();
		Direction o = orient();
		int w = this.curWidth;
		int h = this.curHeight;
		BohrConfig config = cfg();
		if (this.settings.fluids) {
			List<BlockPos> cells = new java.util.ArrayList<>(TunnelGeometry.ring(layer, o, w, h));
			List<BlockPos> front = TunnelGeometry.crossSection(layer.relative(o), o, w, h);
			cells.addAll(front);
			for (BlockPos pos : cells) {
				if (isLiquid(level, pos) && !level.getFluidState(pos).isSource()) {
					// Fliessendes Wasser/Lava (Wasserfall, Zulauf) wird nicht zugemauert: Der Roboter bleibt stehen und meldet es.
					stopWith(level.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA) ? StopReason.LAVA_INFLOW : StopReason.WATER_INFLOW);
					return;
				}
			}
			for (BlockPos pos : cells) {
				if (isLiquid(level, pos)) {
					// Abdichtung in der Front wird gleich wieder abgebaut: kein Glas, sondern das billige Material der Umgebung.
					boolean temporary = front.contains(pos);
					boolean ok = temporary
							? BuildService.placeBuild(level, this.robot.getInventories().build(), this.robot.getInventories().supply(), null, pos, BuildService.neighborMaterial(level, pos), false, cfg())
							: seal(level, pos);
					if (!ok) {
						stopWith(StopReason.NO_BUILD_BLOCK);
					}
					return;
				}
			}
		}
		if (this.settings.bridges) {
			List<BlockPos> floor = TunnelGeometry.floor(layer, o, w);
			boolean needed = false;
			for (BlockPos pos : floor) {
				BlockState state = level.getBlockState(pos);
				if (state.getBlock() instanceof LiquidBlock || !state.isFaceSturdy(level, pos, Direction.UP)) {
					needed = true;
					break;
				}
			}
			// Merken, dass diese Lage eine Bruecke braucht: Ist der Boden gelegt, muessen noch die Seitenwaende folgen.
			if (needed) {
				this.bridgeActive = true;
			}
			if (this.bridgeActive) {
				List<BlockPos> cells = new java.util.ArrayList<>(floor);
				cells.addAll(TunnelGeometry.walls(layer, o, w, config.bridgeWallHeight));
				if (config.bridgeCloseCeiling) {
					cells.addAll(TunnelGeometry.ceiling(layer, o, w, h));
				}
				for (BlockPos pos : cells) {
					if (!solid(level, pos) && !(floor.contains(pos) && level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)
							&& !isLiquid(level, pos))) {
						if (!build(level, pos, false)) {
							stopWith(StopReason.NO_BUILD_BLOCK);
						}
						return;
					}
				}
			}
		}
		// Lage ist gesichert: feste Ringblöcke merken, um spaeter Loecher zu erkennen.
		this.ringSolid.clear();
		for (BlockPos pos : TunnelGeometry.ring(layer, o, w, h)) {
			if (solid(level, pos)) {
				this.ringSolid.add(pos);
			}
		}
		setState(RobotState.MINE);
	}

	/** Schliesst ein Loch im Ring (ein Block pro Tick). Liefert true, wenn in diesem Tick gearbeitet wurde. */
	private boolean closeNextHole(ServerLevel level) {
		if (!cfg().closeHoles || this.ringSolid.isEmpty()) {
				return false;
		}
		for (BlockPos pos : this.ringSolid) {
			BlockState state = level.getBlockState(pos);
			if (state.isAir() || state.getBlock() instanceof LiquidBlock) {
				if (!build(level, pos, true)) {
					stopWith(StopReason.NO_BUILD_BLOCK);
				}
				this.ringSolid.remove(pos);
				return true;
			}
		}
		this.ringSolid.clear();
		return false;
	}

	/** Entfernt Fluessigkeit im Querschnitt: Quellen kosten einen Baublock (wie Setzen und Wiederabbauen), ohne Drop. */
	private void removeFluid(ServerLevel level, BlockPos pos, BlockState state) {
		if (!this.settings.fluids) {
			stopWith(StopReason.FLUID_AHEAD);
			return;
		}
		if (state.getFluidState().isSource() && cfg().fluidSourceCostsBlock
				&& !BuildService.consume(this.robot.getInventories().supply(), false)) { // wird sofort wieder abgebaut: kein Glas
			stopWith(StopReason.NO_BUILD_BLOCK);
			return;
		}
		this.lastFluidLava = state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		this.fluidRemovedThisRound = true;
	}

	/** Zeigt einen Hinweis in der Statusanzeige, ohne den Zustand zu aendern (z. B. "Lebewesen im Weg"). */
	private void announce(StopReason reason) {
		if (this.stopReason != reason && this.state != RobotState.STOPPED) {
			this.stopReason = reason;
			this.robot.syncStatus(this.state, reason);
		}
	}

	/** Spielzeit, ab der der Bohrkopf wieder Schaden austeilen darf (zaehlt in Ticks, nicht in Aufrufen). */
	private long nextHurtTime;

	/**
	 * Bohrkopf an: Lebewesen im Arbeitsbereich bekommen Schaden in Hoehe der Spitzhacke (Angriffsschaden des
	 * eingelegten Werkzeugs), sonst der Config-Wert {@code drillDamage}. {@code drillDamage = 0} schaltet den Schaden aus.
	 */
	private void hurtDrillZone(ServerLevel level, List<LivingEntity> entities) {
		BohrConfig config = cfg();
		long now = level.getGameTime();
		if (config.drillDamage <= 0.0F || now < this.nextHurtTime) {
			return;
		}
		this.nextHurtTime = now + Math.max(1, config.drillDamageInterval);
		float damage = pickaxeDamage(config);
		for (LivingEntity entity : entities) {
			entity.hurtServer(level, level.damageSources().generic(), damage);
		}
	}

	/** Angriffsschaden der aktiven (sonst ersten) Spitzhacke im Vorrat: 1 plus Waffenwerte des Werkzeugs. */
	private float pickaxeDamage(BohrConfig config) {
		Container supply = this.robot.getInventories().supply();
		ItemStack pick = ItemStack.EMPTY;
		if (this.activeToolSlot >= 0 && this.activeToolSlot < supply.getContainerSize()) {
			pick = supply.getItem(this.activeToolSlot);
		}
		if (pick.isEmpty() || !pick.is(net.minecraft.tags.ItemTags.PICKAXES)) {
			pick = ItemStack.EMPTY;
			for (int i = 0; i < supply.getContainerSize(); i++) {
				if (supply.getItem(i).is(net.minecraft.tags.ItemTags.PICKAXES)) {
					pick = supply.getItem(i);
					break;
				}
			}
		}
		if (pick.isEmpty()) {
			return config.drillDamage;
		}
		double[] sum = { 1.0 };
		pick.forEachModifier(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)
					&& modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
				sum[0] += modifier.amount();
			}
		});
		return (float) Math.max(1.0, sum[0]);
	}

	/** Wie weit der neue Querschnitt (in Richtung {@code newDir}) ueber den letzten geraden Block hinaus nach vorne reicht. */
	private int cornerExtraLayers(Direction newDir) {
		BlockPos b = endBlock(1);
		Direction f = facing();
		int extra = 0;
		for (BlockPos cell : TunnelGeometry.crossSection(b.relative(newDir), newDir, this.settings.width(), this.settings.height())) {
			extra = Math.max(extra, (cell.getX() - b.getX()) * f.getStepX() + (cell.getZ() - b.getZ()) * f.getStepZ());
		}
		return extra;
	}

	private void beginTurn(Direction newDir) {
		this.turnDir = newDir;
		this.turnLayer = 1;
		this.preActive = false;
		// Die Vormerkung bleibt (und die Taste markiert), bis der Roboter wirklich abgebogen ist.
	}

	/** Die Lage ist frei: beim Abbiegen naechste Lage oder Umsprung, sonst ein Schritt vor (oder zurueck). */
	private void layerDone(ServerLevel level, BlockPos layer) {
		if (this.preActive && this.settings.turn == RobotSettings.Turn.NONE) {
			this.preActive = false; // Abbiegen wurde zurueckgenommen: ganz normal weiter
		}
		if (this.preActive) {
			if (this.preK < this.preMax) {
				this.preK++;
			} else {
				beginTurn(this.settings.turn == RobotSettings.Turn.LEFT
						? facing().getCounterClockWise() : facing().getClockWise());
			}
			this.timer = 0;
			setState(RobotState.PRECHECK);
			return;
		}
		if (this.turnDir != null && this.turnLayer < this.robot.length() - 1) {
			this.turnLayer++;
			this.timer = 0;
			setState(RobotState.PRECHECK);
			return;
		}
		startAdvance(level);
	}

	private void mine(ServerLevel level) {
		BlockPos layer = nextLayer();
		{
			List<BlockPos> zone = TunnelGeometry.crossSection(layer, orient(), this.curWidth, this.curHeight);
			AABB zoneBox = new AABB(zone.getFirst()).minmax(new AABB(zone.getLast()));
			List<LivingEntity> inZone = level.getEntitiesOfClass(LivingEntity.class, zoneBox, e -> !(e instanceof FakePlayer));
			if (!inZone.isEmpty()) {
				hurtDrillZone(level, inZone);
			}
		}
		BlockPos target = null;
		BlockState targetState = null;
		for (BlockPos pos : TunnelGeometry.crossSection(layer, orient(), this.curWidth, this.curHeight)) {
			BlockState bs = level.getBlockState(pos);
			if (!bs.isAir() && !bs.is(Blocks.LIGHT) && !bs.is(BlockTags.RAILS) && !this.skipped.contains(pos)) { // vorhandene Schienen bleiben liegen
				target = pos;
				targetState = bs;
				break;
			}
		}
		if (target == null) {
			clearCrack();
			if (this.fluidRemovedThisRound) {
				// Nur Fluessigkeit entfernt: kein Nachrieseln. Fuellt sie den Querschnitt immer wieder auf, laeuft von aussen
				// Wasser oder Lava nach (Einbruch); der Roboter dichtet nicht ab, sondern meldet es und bleibt stehen.
				this.fluidRemovedThisRound = false;
				this.fluidRounds++;
				if (this.fluidRounds > cfg().maxFluidRounds) {
					stopWith(this.lastFluidLava ? StopReason.LAVA_INFLOW : StopReason.WATER_INFLOW);
					return;
				}
				this.timer = this.lastFluidLava ? cfg().lavaSettleTicks : cfg().waterSettleTicks;
				setState(RobotState.SETTLE);
				return;
			}
			if (this.minedThisRound) {
				// Es wurde etwas abgebaut: kurz warten, ob Kies oder Sand nachrutscht.
				this.minedThisRound = false;
				this.settleRounds++;
				if (this.settleRounds > cfg().maxSettleRounds) {
					stopWith(StopReason.SETTLE_LIMIT);
					return;
				}
				this.timer = cfg().settleTicks;
				setState(RobotState.SETTLE);
			} else {
				if (closeNextHole(level)) {
					return;
				}
				if (!this.skipped.isEmpty() && !level.getBlockState(layer).isAir()) {
					// Der uebersprungene Block steht genau auf dem Weg des Roboters: weiter geht es nicht.
					stopWith(StopReason.NO_SUITABLE_TOOL);
					return;
				}
				collectItems(level, layer);
				layerDone(level, layer);
			}
			return;
		}

		if (targetState.getBlock() instanceof LiquidBlock) {
			clearCrack();
			removeFluid(level, target, targetState);
			return;
		}
		StopReason obstacle = MiningService.obstacle(level, target, targetState);
		if (obstacle != null) {
			stopWith(obstacle);
			return;
		}
		Container supply = this.robot.getInventories().supply();
		int toolSlot = MiningService.selectTool(supply, targetState, this.activeToolSlot);
		if (toolSlot < 0) {
			setActiveToolSlot(-1);
			if (this.settings.skipHard && MiningService.hasPickaxe(supply)) {
				clearCrack();
				this.skipped.add(target);
				return;
			}
			stopWith(MiningService.hasPickaxe(supply) ? StopReason.NO_SUITABLE_TOOL : StopReason.NO_PICKAXE);
			return;
		}
		if (toolSlot != this.activeToolSlot) {
			setActiveToolSlot(toolSlot);
			clearCrack(); // anderes Werkzeug, anderes Tempo: Abbau beginnt neu
		}
		ItemStack tool = supply.getItem(toolSlot);

		if (!target.equals(this.miningPos)) {
			if (!ensureFuel(level, cfg().fuelPerBlock)) {
				stopWith(StopReason.NO_FUEL);
				return;
			}
			clearCrack();
			this.miningPos = target;
			this.progress = 0.0F;
		}
		FakePlayer player = MiningService.preparePlayer(level, tool,
				this.robot.getX(), this.robot.getY(), this.robot.getZ());
		this.heatedThisTick = true; // Bohren heizt den Bohrkopf auf
		this.progress += (float) (targetState.getDestroyProgress(player, level, target) * cfg().miningSpeedFactor
				* (this.overheated ? cfg().overheatSpeedFactor : 1.0));
		if (this.progress < 1.0F) {
			level.destroyBlockProgress(this.robot.getId(), target, (int) (this.progress * 10.0F));
			return;
		}

		List<ItemStack> drops = MiningService.drops(level, target, targetState, player, tool);
		if (this.settings.filter) {
			drops = MiningService.withoutFiltered(drops, this.robot.getInventories().filter());
		}
		if (!MiningService.fits(this.robot.getInventories().yield(), drops)) {
			stopWith(StopReason.YIELD_FULL);
			return;
		}
		clearCrack();
		addBlockHeat(level, tool);
		level.destroyBlock(target, false, player);
		MiningService.insert(this.robot.getInventories().yield(), drops);
		consumeFuel(cfg().fuelPerBlock);
		// Abnutzung wie beim Spieler (1 Punkt pro Block, Haltbarkeit wirkt); eine zerbrochene Spitzhacke verschwindet.
		tool.mineBlock(level, targetState, target, player);
		// Debug-Modus: zusaetzliche Abnutzung (Faktor 1 = aus)
		for (int extra = 1; extra < wearFactor() && !tool.isEmpty(); extra++) {
			tool.mineBlock(level, targetState, target, player);
		}
		supply.setChanged();
		this.minedThisRound = true;
		this.miningPos = null;
		this.progress = 0.0F;
	}

	/**
	 * Jeder abgebaute Block gibt {@code blockHeat} an Waerme ab. Damit heizt ein schnellerer Bohrer (bessere Hacke, Effizienz)
	 * pro Sekunde staerker auf, waehrend das Nachruecken zwischen den Lagen nur schwach kuehlt.
	 */
	private void addBlockHeat(ServerLevel level, ItemStack tool) {
		BohrConfig config = cfg();
		double factor = config.pickaxeHeatFactors.getOrDefault(
				net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(tool.getItem()).toString(), 1.0);
		int efficiency = net.minecraft.world.item.enchantment.EnchantmentHelper.getItemEnchantmentLevel(
				level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
						.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), tool);
		factor *= 1.0 + efficiency * config.efficiencyHeatPerLevel;
		this.heat = Math.min(1.0F, this.heat + (float) (config.blockHeat * factor));
	}

	private void settle(ServerLevel level) {
		if (--this.timer > 0) {
			return;
		}
		// Solange noch ein fallender Block ueber oder in der Lage unterwegs ist, weiter warten.
		List<BlockPos> section = TunnelGeometry.crossSection(nextLayer(), orient(), this.curWidth, this.curHeight);
		AABB column = new AABB(section.getFirst()).minmax(new AABB(section.getLast())).inflate(1.0, 0.0, 1.0).expandTowards(0.0, 16.0, 0.0);
		if (!level.getEntitiesOfClass(FallingBlockEntity.class, column).isEmpty()) {
			this.timer = 1;
			return;
		}
		setState(RobotState.MINE);
	}

	/** Sammelt Items ein, die im Querschnitt herumliegen (z. B. nachgerutschte Drops). */
	private void collectItems(ServerLevel level, BlockPos layer) {
		List<BlockPos> section = TunnelGeometry.crossSection(layer, orient(), this.curWidth, this.curHeight);
		AABB box = new AABB(section.getFirst()).minmax(new AABB(section.getLast()));
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box)) {
			if (this.settings.filter && MiningService.withoutFiltered(List.of(item.getItem()), this.robot.getInventories().filter()).isEmpty()) {
				item.discard(); // Aussortiertes, das nachtraeglich im Tunnel liegt (z. B. Kies), wird ebenfalls vernichtet
				continue;
			}
			ItemStack remainder = this.robot.getInventories().yield().addItem(item.getItem().copy());
			if (remainder.isEmpty()) {
				item.discard();
			} else {
				item.setItem(remainder);
			}
		}
	}

	private void startAdvance(ServerLevel level) {
		if (!ensureFuel(level, cfg().fuelPerStep)) {
			stopWith(StopReason.NO_FUEL);
			return;
		}
		Direction f = facing();
		boolean forward = !this.settings.backward;
		if (forward && this.settings.rails && this.railsLaid) {
			// Schienen sind an und es wurden schon welche verlegt: Fehlt die naechste, wird angehalten, statt eine Luecke zu lassen.
			BlockPos cell = endBlock(-1);
			BlockState there = level.getBlockState(cell);
			if (!there.is(BlockTags.RAILS) && (there.isAir() || there.canBeReplaced())
					&& !RailService.hasMaterial(this.robot.getInventories().supply(), railDue(f))) {
				stopWith(StopReason.NO_RAILS);
				return;
			}
		}
		consumeFuel(cfg().fuelPerStep);
		this.railCell = forward && (this.settings.rails || torchesWanted()) ? endBlock(-1) : null;
		this.railMoveDir = f;
		this.advanceFrom = this.robot.position();
		this.advanceFacing = null;
		if (this.turnDir != null) {
			// Umsprung: Das Heck steht danach auf dem alten Frontblock, der Roboter schaut in die neue Richtung.
			BlockPos b = endBlock(1);
			double half = (this.robot.length() - 1) / 2.0;
			this.advanceTo = new Vec3(b.getX() + 0.5 + this.turnDir.getStepX() * half, this.robot.getY(),
					b.getZ() + 0.5 + this.turnDir.getStepZ() * half);
			this.advanceFacing = this.turnDir;
		} else {
			int sign = this.settings.backward ? -1 : 1;
			this.advanceTo = this.advanceFrom.add(f.getStepX() * sign, 0, f.getStepZ() * sign);
		}
		this.advanceTicks = 0;
		setState(RobotState.ADVANCE);
	}

	private void advance(ServerLevel level) {
		if (this.advanceFrom == null || this.advanceTo == null) {
			// Zustand ohne Ziel (z. B. nach dem Laden): neu pruefen.
			setState(RobotState.PRECHECK);
			return;
		}
		int total = driving() ? cfg().driveOnlyTicksPerBlock : cfg().driveTicksPerBlock;
		double t = Math.min(1.0, (double) (this.advanceTicks + 1) / total);
		Vec3 pos = this.advanceFacing != null ? this.advanceFrom : this.advanceFrom.lerp(this.advanceTo, t);
		// Der Roboter ist fest (Kollision). Damit er niemanden einklemmt oder in Bloecke schiebt, faehrt er
		// nur, solange im neu belegten Bereich kein Lebewesen steht; sonst wartet er und versucht es im naechsten Tick.
		AABB current = this.robot.getBoundingBox();
		boolean last = t >= 1.0;
		AABB next = this.advanceFacing != null
				? (last ? this.robot.boxAt(this.advanceTo, this.advanceFacing) : current)
				: this.robot.boxAt(pos);
		if (!level.getEntitiesOfClass(LivingEntity.class, next,
				e -> !(e instanceof FakePlayer) && !e.getBoundingBox().intersects(current)).isEmpty()) {
			announce(StopReason.MOB_IN_WAY);
			return;
		}
		announce(StopReason.NONE);
		this.advanceTicks++;
		if (this.advanceFacing == null) {
			this.robot.setPos(pos.x, pos.y, pos.z);
		}
		if (last) {
			if (this.advanceFacing != null) {
				this.robot.setFacing(this.advanceFacing);
				this.robot.setPos(this.advanceTo.x, this.advanceTo.y, this.advanceTo.z);
				this.turnDir = null;
				this.turnLayer = 0;
				this.advanceFacing = null;
				this.settings.turn = RobotSettings.Turn.NONE;
				syncSettings();
			}
			this.advanceFrom = null;
			this.advanceTo = null;
			this.timer = 0;
			this.lastChatReason = StopReason.NONE; // wieder einen Schritt geschafft: ein neuer Stopp wird wieder gemeldet
			layRail(level);
			if (this.singleRun && this.holdTimer > 0 && !this.stopRequested) {
				setState(RobotState.PRECHECK); // Taste noch gehalten: naechste Lage
			} else if (this.stopRequested || this.singleRun) {
				this.stopRequested = false;
				this.singleRun = false;
				this.stopReason = StopReason.NONE;
				setState(RobotState.OFF);
			} else {
				setState(RobotState.PRECHECK);
			}
		}
	}

	/** Ist an dieser Stelle eine Antriebsschiene faellig? (Nicht an einer Kurve, dort kann sie nicht liegen.) */
	private boolean railDue(Direction moveDir) {
		boolean curve = this.prevRailDir != null && this.prevRailDir != moveDir;
		return this.railsSincePowered >= cfg().poweredRailInterval - 1 && !curve;
	}

	/** Schon in diesem Tunnel verlegt (nicht gespeichert-relevant fuer Laufzeit, aber mit gespeichert): ab dann stoppt fehlendes Material. */
	private boolean railsLaid;

	/** Legt nach einem Schritt Schiene (falls an) und Fackeln (falls gewuenscht, auch ohne Schienen) auf das Feld, das das Heck verlassen hat. */
	private void layRail(ServerLevel level) {
		BlockPos cell = this.railCell;
		Direction moveDir = this.railMoveDir;
		this.railCell = null;
		if (cell == null || moveDir == null) {
			return;
		}
		BohrConfig config = cfg();
		// Antriebsschienen koennen keine Kurven: An einer Kurve bleibt sie faellig und kommt aufs naechste Feld.
		boolean due = railDue(moveDir);
		Direction right = moveDir.getClockWise();
		// Gleise: eins in der Mitte, bei zwei Gleisen (ab Breite 5) je eins links und rechts der Mitte, ein Block Abstand.
		int[] offsets = this.settings.tracks() == 2 ? new int[] { -1, 1 } : new int[] { 0 };
		RailService.Result result = RailService.Result.NONE;
		for (int offset : this.settings.rails ? offsets : new int[0]) {
			BlockPos trackCell = cell.relative(right, offset);
			BlockPos side = this.curWidth >= 2 ? trackCell.relative(right) : null;
			RailService.Result r = RailService.place(level, this.robot.getInventories().supply(),
					this.robot.getInventories().yield(), trackCell, moveDir, due, side, config.railPowerSource, config.railGravelBed);
			if (r == RailService.Result.POWERED || (r == RailService.Result.NORMAL && result == RailService.Result.NONE)) {
				result = r;
			}
		}
		if (result == RailService.Result.POWERED) {
			this.railsSincePowered = 0;
		} else if (result == RailService.Result.NORMAL) {
			this.railsSincePowered = Math.min(this.railsSincePowered + 1, Integer.MAX_VALUE / 2);
		}
		if (result != RailService.Result.NONE) {
			if (!this.railsLaid && config.startBumper) {
				// Streckenanfang: Prellbock in Verlaengerung der Schienen direkt hinter der ersten Schiene (nur Baumaterial der Versorgungskiste).
				BuildService.placePlain(level, this.robot.getInventories().supply(), cell.relative(moveDir.getOpposite()));
			}
			this.prevRailDir = moveDir;
			this.railsLaid = true;
		}
		// Fackeln haengen nicht an den Schienen: Auch ohne Schienen (Schalter aus, Vorrat leer) wird der Tunnel beleuchtet.
		if (torchesWanted()) {
			placeTorchesIfDark(level, cell, moveDir, this.settings.torchSide, config);
		}
	}

	/** true, wenn Wandfackeln gewuenscht sind: Schalter an, Config erlaubt sie, Tunnel mindestens zwei Felder hoch. */
	private boolean torchesWanted() {
		return this.settings.torchSide != RobotSettings.TorchSide.OFF && cfg().torchInterval > 0 && this.settings.height() >= 2;
	}

	/**
	 * Setzt nur dann Wandfackeln, wenn im eigenen Tunnel (Querschnitt, vor und hinter dem Feld, nicht durch Waende) keine
	 * Lichtquelle in Reichweite ist. Der Abstand folgt aus den Lichtwerten ({@link TorchPlanner}); bei breiten Tunneln
	 * kommt je eine Fackel an beide Waende. So entstehen keine doppelten Fackeln, auch nach mehreren Starts.
	 */
	private void placeTorchesIfDark(ServerLevel level, BlockPos cell, Direction moveDir, RobotSettings.TorchSide torchSide, BohrConfig config) {
		if (!RailService.hasTorch(this.robot.getInventories().supply())) {
			return; // keine Fackeln im Vorrat: nichts zu planen (spart die Suche)
		}
		int w = this.settings.width();
		int spacing = TorchPlanner.spacing(w, config.torchMinLight);
		Direction right = moveDir.getClockWise();
		int first = -((w - 1) / 2);
		if (TorchPlanner.lightNearby(level, cell, moveDir, right, first, w, this.settings.height(), spacing)) {
			return;
		}
		boolean primaryRight = torchSide == RobotSettings.TorchSide.RIGHT;
		java.util.List<Boolean> sides = TorchPlanner.bothWalls(w) ? java.util.List.of(primaryRight, !primaryRight) : java.util.List.of(primaryRight);
		for (boolean onRight : sides) {
			// Wandfackel in der Aussenspalte; sie zeigt von der Wand weg in den Tunnel.
			BlockPos wallSide = cell.above().relative(right, onRight ? first + w - 1 : first);
			Direction away = onRight ? right.getOpposite() : right;
			if (!RailService.placeTorch(level, this.robot.getInventories().supply(), wallSide, away)) {
				// Keine Wand zum Anhaengen (z. B. Bruecke mit niedriger Seitenwand): stehend oben auf die Wand setzen.
				BlockPos wall = cell.relative(right, onRight ? first + w : first - 1);
				RailService.placeStandingTorch(level, this.robot.getInventories().supply(), wall.above());
			}
		}
	}

	private void clearCrack() {
		if (this.miningPos != null && this.robot.level() instanceof ServerLevel level) {
			level.destroyBlockProgress(this.robot.getId(), this.miningPos, -1);
		}
		this.miningPos = null;
		this.progress = 0.0F;
	}

	// ---- Speichern / Laden ----

	public void save(ValueOutput output) {
		output.putString("State", this.state.name());
		output.putString("StopReason", this.stopReason.name());
		output.putBoolean("StopRequested", this.stopRequested);
		this.settings.save(output.child("Settings"));
		output.putBoolean("SingleRun", this.singleRun);
		if (this.turnDir != null) {
			output.putString("TurnDir", this.turnDir.getName());
			output.putInt("TurnLayer", this.turnLayer);
		}
		if (this.advanceFacing != null) {
			output.putString("AdvanceFacing", this.advanceFacing.getName());
		}
		output.putInt("RailsSincePowered", this.railsSincePowered);
		output.putFloat("Heat", this.heat);
		output.putFloat("CoolReserve", this.coolReserve);
		output.putFloat("CoolReserveMax", this.coolReserveMax);
		output.putBoolean("Overheated", this.overheated);
		output.putBoolean("RailsLaid", this.railsLaid);
		output.putInt("FuelTicks", this.fuelTicks);
		output.putInt("FuelMax", this.fuelMax);
		if (this.advanceTo != null) {
			output.putDouble("AdvanceX", this.advanceTo.x);
			output.putDouble("AdvanceY", this.advanceTo.y);
			output.putDouble("AdvanceZ", this.advanceTo.z);
		}
	}

	public void load(ValueInput input) {
		this.state = parse(RobotState.class, input.getStringOr("State", "OFF"), RobotState.OFF);
		this.stopReason = parse(StopReason.class, input.getStringOr("StopReason", "NONE"), StopReason.NONE);
		this.stopRequested = input.getBooleanOr("StopRequested", false);
		this.settings = RobotSettings.load(input.childOrEmpty("Settings"));
		syncSettings();
		this.singleRun = input.getBooleanOr("SingleRun", false);
		if (this.singleRun && this.state != RobotState.ADVANCE && !this.state.isIdle()) {
			this.state = RobotState.OFF; // Tipp-/Halte-Lauf (Richtung wird nicht gespeichert): nach dem Laden nicht in falsche Richtung weiter
			this.singleRun = false;
		}
		Direction savedTurn = Direction.byName(input.getStringOr("TurnDir", ""));
		this.turnDir = savedTurn != null && savedTurn.getAxis().isHorizontal() ? savedTurn : null;
		this.turnLayer = this.turnDir != null ? Math.max(1, input.getIntOr("TurnLayer", 1)) : 0;
		Direction savedAdvance = Direction.byName(input.getStringOr("AdvanceFacing", ""));
		this.advanceFacing = savedAdvance != null && savedAdvance.getAxis().isHorizontal() ? savedAdvance : null;
		this.railsSincePowered = input.getIntOr("RailsSincePowered", Integer.MAX_VALUE / 2);
		this.heat = Math.max(0.0F, Math.min(1.0F, input.getFloatOr("Heat", 0.0F)));
		this.coolReserveMax = Math.max(0.0F, Math.min(100.0F, input.getFloatOr("CoolReserveMax", 0.0F)));
		this.coolReserve = Math.max(0.0F, Math.min(this.coolReserveMax, input.getFloatOr("CoolReserve", 0.0F)));
		this.overheated = input.getBooleanOr("Overheated", false) && this.heat > recoverThreshold(cfg());
		this.robot.syncHeat(this.heat, this.overheated, coolFraction());
		this.railsLaid = input.getBooleanOr("RailsLaid", false);
		this.prevRailDir = null;
		this.fuelTicks = Math.max(0, input.getIntOr("FuelTicks", 0));
		this.fuelMax = Math.max(this.fuelTicks, input.getIntOr("FuelMax", 0));
		this.activeToolSlot = -1;
		this.robot.syncFuel(this.fuelTicks, this.fuelMax);
		this.robot.syncToolSlot(-1);
		this.advanceTo = null;
		this.advanceFrom = null;
		if (this.state == RobotState.ADVANCE && this.advanceFacing == null && this.turnDir != null) {
			this.state = RobotState.PRECHECK; // ohne Sprungziel kann die Drehfahrt nicht fortgesetzt werden
		}
		if (this.state == RobotState.ADVANCE) {
			this.advanceTo = new Vec3(input.getDoubleOr("AdvanceX", this.robot.getX()),
					input.getDoubleOr("AdvanceY", this.robot.getY()), input.getDoubleOr("AdvanceZ", this.robot.getZ()));
			this.advanceFrom = this.robot.position();
			this.advanceTicks = 0;
		}
		// Abbaufortschritt wird nicht gespeichert; MINE/SETTLE beginnen nach dem Laden mit einer frischen Pruefung.
		if (this.state == RobotState.MINE || this.state == RobotState.SETTLE) {
			this.state = RobotState.PRECHECK;
		}
		this.timer = 0;
		this.stopSignature = inventorySignature();
		this.robot.syncStatus(this.state, this.stopReason);
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
		try {
			return Enum.valueOf(type, name);
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}
}
