package de.bohrroboter.registry;

import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.entity.DrillRobotEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Registrierung der Entity-Typen dieser Mod. */
public final class ModEntities {
	private ModEntities() {
	}

	public static final ResourceKey<EntityType<?>> DRILL_ROBOT_KEY =
			ResourceKey.create(Registries.ENTITY_TYPE, BohrroboterMod.id("drill_robot"));

	/**
	 * Der Bohrroboter. Die "sized"-Angabe ist nur die Grundgroesse (1x1);
	 * die echte 2x1x1-Hitbox berechnet DrillRobotEntity selbst (siehe makeBoundingBox).
	 */
	public static final EntityType<DrillRobotEntity> DRILL_ROBOT = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			DRILL_ROBOT_KEY,
			EntityType.Builder.of(DrillRobotEntity::new, MobCategory.MISC)
					.sized(1.0F, 1.0F)
					.fireImmune()               // Lava und Feuer schaden ihm nicht
					.clientTrackingRange(10)    // ab 10 Chunks Entfernung nicht mehr an den Client senden
					.updateInterval(1)          // Position jeden Tick synchronisieren (sanfte Fahrt)
					.build(DRILL_ROBOT_KEY));

	/** Wird aus onInitialize aufgerufen; erzwingt, dass diese Klasse geladen wird. */
	public static void register() {
	}
}
