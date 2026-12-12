package de.bohrroboter.logic;

import de.bohrroboter.config.BohrConfig;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Einstellungen des Roboters (aus der GUI). Sie werden als ein einziger Int ({@link #pack()}) zum Client
 * synchronisiert und beim Speichern lesbar (Namen statt Zahlen) abgelegt.
 */
public final class RobotSettings {
	/** Bohren an (graebt und faehrt) oder nur fahren (durch bestehenden Tunnel). */
	public enum Mode {
		DRILL,
		DRIVE
	}

	/** Vorgemerktes Abbiegen um 90 Grad beim naechsten Schritt. */
	public enum Turn {
		NONE,
		LEFT,
		RIGHT
	}

	/** Kleinste Hoehe eines Querschnitts (der Roboter ist 1 Block hoch, ein Spieler braucht 2). */
	public static final int MIN_HEIGHT = 2;
	/** Breite und Hoehe des Querschnitts in Bloecken (Grenzen siehe Config). */
	private int width = 3;
	private int height = 3;
	public Mode mode = Mode.DRILL;
	public boolean backward;
	/** Vorgemerkter Richtungswechsel (nur Anzeige, wird nicht gespeichert): null = keiner, sonst true = rueckwaerts. */
	public @org.jspecify.annotations.Nullable Boolean pendingBackward;
	public Turn turn = Turn.NONE;
	/** Zu harte Bloecke (Spitzhacke zu schwach) ueberspringen statt stoppen. */
	public boolean skipHard;
	/** Bruecken bauen, wenn der Boden fehlt. */
	public boolean bridges = true;
	/** Fluessigkeiten absichern (Ring abdichten, Quellen im Querschnitt entfernen). */
	public boolean fluids = true;
	/** Glas als Baumaterial bevorzugen. */
	public boolean glass;
	/** Schienen verlegen (wenn Schienen in der Versorgungskiste liegen). */
	public boolean rails = true;
	/** Zwei Gleise (nur ab Breite 5 wirksam), sonst eins in der Mitte. */
	public boolean twoTracks;
	/** Auf welcher Seite Wandfackeln gesetzt werden (aus Sicht der Fahrtrichtung). */
	public TorchSide torchSide = TorchSide.RIGHT;
	/** Filter "Wertloses aussortieren" an: Abbau-Ergebnisse, die zu den Filterplaetzen passen, werden vernichtet statt eingelagert. */
	public boolean filter;
	/** Ueberhitzt der Bohrkopf, wirft der Roboter Kuehlmittel aus der Versorgungskiste ein (aus: nur passives Abkuehlen). */
	public boolean autoCool = true;
	/** Wer Fehler- und Stoppmeldungen zusaetzlich im Chat bekommt. */
	public ChatMode chatMode = ChatMode.OWNER;
	/** Nur Laufzeit (nicht gespeichert): Der Lauf wurde per Vorwaerts/Rueckwaerts-Taste gestartet, nicht per Start. */
	public boolean manual;

	/** Seite der Wandfackeln. Standard rechts (beim Hineingehen), so findet man links den Weg hinaus. */
	public enum TorchSide {
		RIGHT, LEFT, OFF
	}

	/** Chat-Meldungen: nur der Spieler, der den Roboter gesetzt hat, alle Spieler (globaler Chat) oder keine. */
	public enum ChatMode {
		OWNER, ALL, OFF
	}

	public int width() {
		return this.width;
	}

	/** Setzt Breite und Hoehe, begrenzt auf die Config-Grenzen. */
	public void setSize(int w, int h) {
		this.width = Math.max(1, Math.min(BohrConfig.get().maxTunnelWidth, w));
		this.height = Math.max(MIN_HEIGHT, Math.min(BohrConfig.get().maxTunnelHeight, h));
	}

	/** Wirksame Gleisanzahl: 2 nur bei gewuenschten zwei Gleisen und Breite ab 5. */
	public int tracks() {
		return this.twoTracks && width() >= 5 ? 2 : 1;
	}

	public int height() {
		return this.height;
	}

	// ---- Synchronisation ----

	public int pack() {
		int v = (this.width - 1) & 15;
		v |= ((this.height - 1) & 15) << 17;
		v |= this.mode.ordinal() << 4;
		v |= (this.backward ? 1 : 0) << 5;
		v |= this.turn.ordinal() << 7;
		v |= (this.skipHard ? 1 : 0) << 9;
		v |= (this.bridges ? 1 : 0) << 10;
		v |= (this.fluids ? 1 : 0) << 11;
		v |= (this.glass ? 1 : 0) << 12;
		v |= (this.rails ? 1 : 0) << 13;
		v |= (this.twoTracks ? 1 : 0) << 6;
		v |= (this.manual ? 1 : 0) << 14;
		v |= this.torchSide.ordinal() << 15;
		v |= (this.filter ? 1 : 0) << 23;
		v |= (this.autoCool ? 1 : 0) << 26;
		v |= this.chatMode.ordinal() << 24;
		if (this.pendingBackward != null) {
			v |= 1 << 21;
			v |= (this.pendingBackward ? 1 : 0) << 22;
		}
		return v;
	}

	public static RobotSettings unpack(int v) {
		RobotSettings s = new RobotSettings();
		s.width = (v & 15) + 1;
		s.height = ((v >> 17) & 15) + 1;
		s.mode = Mode.values()[(v >> 4) & 1];
		s.backward = ((v >> 5) & 1) != 0;
		s.turn = Turn.values()[Math.min((v >> 7) & 3, Turn.values().length - 1)];
		s.skipHard = ((v >> 9) & 1) != 0;
		s.bridges = ((v >> 10) & 1) != 0;
		s.fluids = ((v >> 11) & 1) != 0;
		s.glass = ((v >> 12) & 1) != 0;
		s.rails = ((v >> 13) & 1) != 0;
		s.twoTracks = ((v >> 6) & 1) != 0;
		s.manual = ((v >> 14) & 1) != 0;
		s.torchSide = TorchSide.values()[Math.min((v >> 15) & 3, TorchSide.values().length - 1)];
		s.filter = ((v >> 23) & 1) != 0;
		s.autoCool = ((v >> 26) & 1) != 0;
		s.chatMode = ChatMode.values()[Math.min((v >> 24) & 3, ChatMode.values().length - 1)];
		s.pendingBackward = ((v >> 21) & 1) != 0 ? Boolean.valueOf(((v >> 22) & 1) != 0) : null;
		return s;
	}

	// ---- Speichern / Laden ----

	public void save(ValueOutput output) {
		output.putInt("Width", this.width);
		output.putInt("Height", this.height);
		output.putString("Mode", this.mode.name());
		output.putString("Turn", this.turn.name());
		output.putBoolean("SkipHard", this.skipHard);
		output.putBoolean("Bridges", this.bridges);
		output.putBoolean("Fluids", this.fluids);
		output.putBoolean("Glass", this.glass);
		output.putBoolean("Rails", this.rails);
		output.putBoolean("TwoTracks", this.twoTracks);
		output.putString("TorchSide", this.torchSide.name());
		output.putBoolean("Filter", this.filter);
		output.putBoolean("AutoCool", this.autoCool);
		output.putString("ChatMode", this.chatMode.name());
	}

	public static RobotSettings load(ValueInput input) {
		RobotSettings s = new RobotSettings();
		// aeltere Staende kannten nur den Preset-Namen "BreitexHoehe"
		String[] old = input.getStringOr("Preset", "3x3").split("x");
		int oldW = 3;
		int oldH = 3;
		try {
			oldW = Integer.parseInt(old[0].trim());
			oldH = Integer.parseInt(old[1].trim());
		} catch (RuntimeException e) {
			// bleibt 3x3
		}
		s.setSize(input.getIntOr("Width", oldW), input.getIntOr("Height", oldH));
		s.mode = parse(Mode.class, input.getStringOr("Mode", "DRILL"), Mode.DRILL);
		// Die Richtung ist nur Laufzeitzustand (Vorwaerts/Rueckwaerts-Taste) und wird nicht gespeichert.
		s.turn = parse(Turn.class, input.getStringOr("Turn", "NONE"), Turn.NONE);
		s.skipHard = input.getBooleanOr("SkipHard", false);
		s.bridges = input.getBooleanOr("Bridges", true);
		s.fluids = input.getBooleanOr("Fluids", true);
		s.glass = input.getBooleanOr("Glass", false);
		s.rails = input.getBooleanOr("Rails", true);
		s.twoTracks = input.getBooleanOr("TwoTracks", false);
		s.filter = input.getBooleanOr("Filter", false);
		s.autoCool = input.getBooleanOr("AutoCool", true);
		s.chatMode = parse(ChatMode.class, input.getStringOr("ChatMode", "OWNER"), ChatMode.OWNER);
		s.torchSide = parse(TorchSide.class, input.getStringOr("TorchSide", "RIGHT"), TorchSide.RIGHT);
		return s;
	}

	private static <E extends Enum<E>> E parse(Class<E> type, String name, E fallback) {
		try {
			return Enum.valueOf(type, name);
		} catch (IllegalArgumentException e) {
			return fallback;
		}
	}
}
