package de.bohrroboter.logic;

/** Zustaende der Bohr-Zustandsmaschine (siehe Architekturdokumentation). */
public enum RobotState {
	/** Vom Spieler angehalten oder noch nie gestartet. */
	OFF,
	/** Pruefungen vor der naechsten Lage (Chunks, Fluessigkeiten, Lebewesen im Weg). */
	PRECHECK,
	/** Sichert die Lage: Fluessigkeiten im Ring abdichten, Bruecke bauen. */
	SECURE,
	/** Abbau des Querschnitts, ein Block nach dem anderen. */
	MINE,
	/** Wartet, bis nachgerutschte Bloecke zur Ruhe gekommen sind. */
	SETTLE,
	/** Faehrt einen Block vor. */
	ADVANCE,
	/** Selbst angehalten, der Grund steht in {@link StopReason}. */
	STOPPED;

	private static final RobotState[] VALUES = values();

	public static RobotState byId(int id) {
		return id >= 0 && id < VALUES.length ? VALUES[id] : OFF;
	}

	/** true, wenn der Roboter eingesammelt werden darf. */
	public boolean isIdle() {
		return this == OFF || this == STOPPED;
	}
}
