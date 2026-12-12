package de.bohrroboter;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.net.RobotCommandPayload;
import de.bohrroboter.registry.ModComponents;
import de.bohrroboter.registry.ModEntities;
import de.bohrroboter.registry.ModItems;
import de.bohrroboter.registry.ModMenus;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Einstiegspunkt der Mod. Wird auf Client UND Server geladen.
 * Hier werden nur Registrierungen gemacht; die Spiellogik liegt im Paket "logic".
 */
public class BohrroboterMod implements ModInitializer {
	public static final String MOD_ID = "bohrroboter";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// Reihenfolge ist wichtig: erst die Entity, dann Items, die darauf verweisen.
		BohrConfig.load();
		ModComponents.register();
		ModEntities.register();
		ModItems.register();
		ModMenus.register();
		de.bohrroboter.registry.ModSounds.register();
		RobotCommandPayload.register();
		de.bohrroboter.command.DebugCommands.register();
		LOGGER.info("Maulwurf (Bohrroboter) geladen");
	}

	/** Erzeugt eine Kennung im Namensraum dieser Mod, z. B. "bohrroboter:drill_robot". */
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
