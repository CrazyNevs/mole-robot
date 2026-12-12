package de.bohrroboter.registry;

import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.menu.DrillRobotMenu;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;

/** Registrierung der Menues. Das Roboter-Menue bekommt die Entity-ID beim Oeffnen mitgeschickt. */
public final class ModMenus {
	private ModMenus() {
	}

	public static final ExtendedMenuType<DrillRobotMenu, Integer> DRILL_ROBOT = Registry.register(
			BuiltInRegistries.MENU,
			BohrroboterMod.id("drill_robot"),
			new ExtendedMenuType<>(DrillRobotMenu::new, ByteBufCodecs.VAR_INT));

	public static void register() {
	}
}
