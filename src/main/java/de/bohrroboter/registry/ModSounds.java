package de.bohrroboter.registry;

import de.bohrroboter.BohrroboterMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/**
 * Eigene Sounds des Bohrroboters. Die Audiodateien (assets/bohrroboter/sounds/*.ogg) werden von
 * tools/gen_sounds.py selbst erzeugt, es steckt kein fremdes Material darin.
 */
public final class ModSounds {
	/** Ruhiges, tiefes Bohrgeraeusch (kurzer Abschnitt, wird waehrend des Bohrens wiederholt). */
	public static final SoundEvent DRILL = register("entity.drill_robot.drill");
	/** Motorgeraeusch beim Fahren ohne Bohren (Endlosschleife auf dem Client). */
	public static final SoundEvent DRIVE = register("entity.drill_robot.drive");
	/** Anfahren (Motor springt an). */
	public static final SoundEvent START = register("entity.drill_robot.start");
	/** Anhalten (Motor laeuft aus). */
	public static final SoundEvent STOP = register("entity.drill_robot.stop");

	private ModSounds() {
	}

	private static SoundEvent register(String path) {
		var id = BohrroboterMod.id(path);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Laedt die Klasse, damit die Sounds registriert werden. */
	public static void register() {
	}
}
