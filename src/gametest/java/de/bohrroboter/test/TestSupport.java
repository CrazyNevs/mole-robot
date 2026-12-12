package de.bohrroboter.test;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;

/** Gemeinsame Test-Hilfen. */
final class TestSupport {
	private TestSupport() {
	}

	/** Wie "Luft", aber der mitwandernde Lichtblock des Roboters (Restlicht beim Nachbrennen) zaehlt als leer. */
	static void assertAirOrLight(GameTestHelper helper, BlockPos relative) {
		var state = helper.getBlockState(relative);
		if (!state.isAir() && !state.is(Blocks.LIGHT)) {
			throw helper.assertionException(relative, Component.literal("Erwartet Luft, gefunden " + state.getBlock()));
		}
	}
}
