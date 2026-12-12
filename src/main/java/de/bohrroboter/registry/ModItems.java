package de.bohrroboter.registry;

import de.bohrroboter.BohrroboterMod;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import de.bohrroboter.item.DrillRobotItem;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

/** Registrierung der Items: das Roboter-Item und das Spawn-Ei (Kreativ-Testhilfe). */
public final class ModItems {
	private ModItems() {
	}

	private static final ResourceKey<Item> DRILL_ROBOT_KEY =
			ResourceKey.create(Registries.ITEM, BohrroboterMod.id("drill_robot"));

	/** Der Bohrroboter als Item. Stapelgroesse 1, weil der Inhalt der Kisten mitreist. */
	public static final Item DRILL_ROBOT = Registry.register(
			BuiltInRegistries.ITEM,
			DRILL_ROBOT_KEY,
			new DrillRobotItem(new Item.Properties().setId(DRILL_ROBOT_KEY).stacksTo(1)));

	private static final ResourceKey<Item> SPAWN_EGG_KEY =
			ResourceKey.create(Registries.ITEM, BohrroboterMod.id("drill_robot_spawn_egg"));

	/** Kreativ-Testhilfe (Entscheidung im Projekt): setzt einen leeren Roboter. */
	public static final Item DRILL_ROBOT_SPAWN_EGG = Registry.register(
			BuiltInRegistries.ITEM,
			SPAWN_EGG_KEY,
			new SpawnEggItem(new Item.Properties()
					.setId(SPAWN_EGG_KEY)
					.spawns(ModEntities.DRILL_ROBOT)));

	public static void register() {
		// Roboter im Kreativ-Reiter "Werkzeuge"
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
				.register(output -> output.accept(DRILL_ROBOT));
		// Spawn-Ei im Kreativ-Reiter "Spawn-Eier" anzeigen
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS)
				.register(output -> output.accept(DRILL_ROBOT_SPAWN_EGG));
	}
}
