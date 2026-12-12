package de.bohrroboter.registry;

import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.item.RobotContents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Eigene Data Components. */
public final class ModComponents {
	private ModComponents() {
	}

	/** Inhalt beider Kisten, gespeichert im Roboter-Item. */
	public static final DataComponentType<RobotContents> ROBOT_CONTENTS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			BohrroboterMod.id("robot_contents"),
			DataComponentType.<RobotContents>builder()
					.persistent(RobotContents.CODEC)
					.networkSynchronized(RobotContents.STREAM_CODEC)
					.build());

	/** Einstellungen des Roboters (Querschnitt, Modus, Schalter) als gepackte Zahl, gespeichert im Roboter-Item. */
	public static final DataComponentType<Integer> ROBOT_SETTINGS = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			BohrroboterMod.id("robot_settings"),
			DataComponentType.<Integer>builder()
					.persistent(com.mojang.serialization.Codec.INT)
					.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
					.build());

	/** Automatische Nummer des Roboters ("Maulwurf #3"), bleibt beim Einsammeln im Item erhalten. */
	public static final DataComponentType<Integer> ROBOT_NUMBER = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE,
			BohrroboterMod.id("robot_number"),
			DataComponentType.<Integer>builder()
					.persistent(com.mojang.serialization.Codec.INT)
					.networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT)
					.build());

	public static void register() {
	}
}
