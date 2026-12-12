package de.bohrroboter.logic;

/**
 * Test-/Debug-Modus (F-033). Nur ueber den Operator-Befehl "/bohrroboter debug" schaltbar.
 * Gilt serverweit, wird nie gespeichert und ist beim Serverstart immer aus. Ausserhalb des
 * Debug-Modus sind beide Faktoren wirkungslos (immer 1).
 */
public final class DebugMode {
	public static final int MAX_FACTOR = 100;
	private static boolean enabled;
	private static int fuelFactor = 1;
	private static int wearFactor = 1;

	private DebugMode() {
	}

	public static boolean isEnabled() {
		return enabled;
	}

	public static void setEnabled(boolean on) {
		enabled = on;
		if (!on) {
			fuelFactor = 1;
			wearFactor = 1;
		}
	}

	public static int fuelFactor() {
		return enabled ? fuelFactor : 1;
	}

	public static int wearFactor() {
		return enabled ? wearFactor : 1;
	}

	public static void setFuelFactor(int factor) {
		fuelFactor = Math.max(1, Math.min(MAX_FACTOR, factor));
	}

	public static void setWearFactor(int factor) {
		wearFactor = Math.max(1, Math.min(MAX_FACTOR, factor));
	}

	/** Server stoppt/startet: alles zuruecksetzen. */
	public static void reset() {
		setEnabled(false);
	}
}
