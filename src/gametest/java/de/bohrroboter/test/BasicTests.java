package de.bohrroboter.test;

import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.registry.ModEntities;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

/** Grundlegende Tests (Phase 1): Entity existiert, Hitbox ist 2x1x1 und richtet sich nach der Fahrtrichtung. */
public class BasicTests {

	@GameTest
	public void robotHitboxFollowsFacing(GameTestHelper helper) {
		DrillRobotEntity robot = helper.spawn(ModEntities.DRILL_ROBOT, new BlockPos(1, 1, 1));

		for (Direction dir : Direction.Plane.HORIZONTAL) {
			robot.setFacing(dir);
			AABB box = robot.getBoundingBox();
			double lenAlong = dir.getAxis() == Direction.Axis.X ? box.getXsize() : box.getZsize();
			double lenAcross = dir.getAxis() == Direction.Axis.X ? box.getZsize() : box.getXsize();
			if (Math.abs(lenAlong - 2.0) > 1e-6 || Math.abs(lenAcross - 1.0) > 1e-6 || Math.abs(box.getYsize() - 1.0) > 1e-6) {
				throw helper.assertionException(Component.literal(
						"Falsche Hitbox bei Richtung " + dir + ": " + box));
			}
			if (robot.getFacing() != dir) {
				throw helper.assertionException(Component.literal("Richtung nicht gesetzt: " + dir));
			}
		}
		helper.succeed();
	}
}
