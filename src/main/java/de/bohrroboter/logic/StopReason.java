package de.bohrroboter.logic;

/** Gruende, warum der Roboter selbst anhaelt. Der Schluessel verweist auf die Sprachdateien. */
public enum StopReason {
	NONE("none"),
	NO_PICKAXE("no_pickaxe"),
	NO_SUITABLE_TOOL("no_suitable_tool"),
	YIELD_FULL("yield_full"),
	UNBREAKABLE("unbreakable"),
	CONTAINER_OBSTACLE("container_obstacle"),
	FLUID_AHEAD("fluid_ahead"),
	CHUNK_NOT_LOADED("chunk_not_loaded"),
	SETTLE_LIMIT("settle_limit"),
	NO_FUEL("no_fuel"),
	PATH_BLOCKED("path_blocked"),
	NO_BUILD_BLOCK("no_build_block"),
	/** Nur Hinweis (kein Stopp): Ein Lebewesen steht im Arbeitsbereich, der Roboter wartet. */
	MOB_IN_WAY("mob_in_way"),
	/** Kein tragender Boden unter dem naechsten Feld (Bruecken aus oder Nur fahren): Der Roboter schwebt nicht. */
	NO_FLOOR("no_floor"),
	/** Schienen sind eingeschaltet und schon verlegt, aber die passende Schiene fehlt in der Versorgungskiste. */
	NO_RAILS("no_rails"),
	/** Wasser laeuft immer wieder in den Querschnitt nach (z. B. Wasserfall): Der Roboter dichtet nicht ab, der Spieler muss kommen. */
	WATER_INFLOW("water_inflow"),
	/** Wie {@link #WATER_INFLOW}, mit Lava. */
	LAVA_INFLOW("lava_inflow");

	private static final StopReason[] VALUES = values();
	private final String key;

	StopReason(String key) {
		this.key = key;
	}

	/** Uebersetzungsschluessel, z. B. {@code stop.bohrroboter.yield_full}. */
	public String translationKey() {
		return "stop.bohrroboter." + this.key;
	}

	/** true, wenn sich die Ursache von selbst oder durch Nachlegen beheben laesst (der Roboter macht dann allein weiter). */
	public boolean isRecoverable() {
		return this == NO_PICKAXE || this == NO_SUITABLE_TOOL || this == YIELD_FULL || this == NO_FUEL
				|| this == CHUNK_NOT_LOADED || this == NO_BUILD_BLOCK || this == NO_RAILS;
	}

	/** true, wenn ein Umschalten einer Einstellung (Fluessigkeit, Ueberspringen, Bruecken, Modus) den Stopp aufheben kann. */
	public boolean isFixedBySettings() {
		return this == FLUID_AHEAD || this == NO_SUITABLE_TOOL || this == NO_FLOOR || this == PATH_BLOCKED
				|| this == NO_RAILS;
	}

	public static StopReason byId(int id) {
		return id >= 0 && id < VALUES.length ? VALUES[id] : NONE;
	}
}
