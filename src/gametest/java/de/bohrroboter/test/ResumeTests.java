package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Tests fuer den Fix "Weiterfahren nach behobener Ursache" (Fund beim Test von PR 12). */
public class ResumeTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/**
	 * Fuehrt die Aktion aus, sobald der Roboter mit dem erwarteten Grund steht. Wartet auf den Zustand statt auf
	 * eine feste Tickzahl, denn gleichzeitig laufende Tests teilen die globale Config (Abbautempo schwankt).
	 */
	private static void afterStopped(GameTestHelper helper, DrillRobotEntity robot, StopReason reason, Runnable action) {
		java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
		helper.onEachTick(() -> {
			if (!done.get() && robot.getController().getState() == RobotState.STOPPED
					&& robot.getController().getStopReason() == reason) {
				done.set(true);
				action.run();
			}
		});
	}

	private static void fill(GameTestHelper helper, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
		for (int x = x1; x <= x2; x++) {
			for (int y = y1; y <= y2; y++) {
				for (int z = z1; z <= z2; z++) {
					helper.setBlock(new BlockPos(x, y, z), block);
				}
			}
		}
	}

	private static DrillRobotEntity setup(GameTestHelper helper, ItemStack... supply) {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		config.retryTicks = 2;
		BohrConfig.set(config);
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 4, 2, 2, 4, Blocks.AIR);
		fill(helper, 4, 2, 3, 4, 4, 5, Blocks.BEDROCK); // Ende nach einer Lage
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setFuelTicks(1_000_000, 1_000_000);
		return robot;
	}

	/** Ertragskiste voll: Stopp. Wird sie geleert, bohrt er ohne Start-Knopf weiter. */
	@GameTest(maxTicks = 200)
	public void resumesAfterYieldEmptied(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, new ItemStack(Items.IRON_PICKAXE));
		for (int i = 0; i < robot.getInventories().yield().getContainerSize(); i++) {
			robot.getInventories().yield().setItem(i, new ItemStack(Items.DIAMOND, 64));
		}
		robot.getController().start();
		afterStopped(helper, robot, StopReason.YIELD_FULL, () -> {
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
			robot.getInventories().yield().clearContent();
			helper.succeedWhen(() -> {
				TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4));
				check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Endgrund " + robot.getController().getStopReason());
			});
		});
	}

	/** Spitzhacke zu schwach fuer das Erz: Eine passende Spitzhacke nachlegen genuegt. */
	@GameTest(maxTicks = 200)
	public void resumesAfterSuitablePickaxeAdded(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, new ItemStack(Items.STONE_PICKAXE));
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.DIAMOND_ORE);
		robot.getController().start();
		afterStopped(helper, robot, StopReason.NO_SUITABLE_TOOL, () -> {
			robot.getInventories().supply().setItem(1, new ItemStack(Items.IRON_PICKAXE));
			helper.succeedWhen(() -> {
				TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4));
				check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Endgrund " + robot.getController().getStopReason());
			});
		});
	}

	/** Kein Brennstoff: Kohle nachlegen genuegt. */
	@GameTest(maxTicks = 200)
	public void resumesAfterFuelAdded(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setFuelTicks(0, 0);
		robot.getController().start();
		afterStopped(helper, robot, StopReason.NO_FUEL, () -> {
			robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL));
			helper.succeedWhen(() -> TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4)));
		});
	}

	/** Ohne Aenderung bleibt er stehen (kein Dauer-Versuch), und ein Stopp per Knopf bleibt aus. */
	@GameTest(maxTicks = 100)
	public void staysStoppedWithoutChangeAndAfterManualStop(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper);
		robot.getController().start();
		afterStopped(helper, robot, StopReason.NO_PICKAXE, () -> {
			helper.runAfterDelay(30, () -> {
				check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
				robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
				robot.getController().stop(); // Spieler schaltet aus
				helper.runAfterDelay(30, () -> {
					check(helper, robot.getController().getState() == RobotState.OFF, "Zustand " + robot.getController().getState());
					helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
					helper.succeed();
				});
			});
		});
	}

	/** Fehlende Baublöcke (Brücke): Nachlegen genügt. */
	@GameTest(maxTicks = 300)
	public void resumesAfterBuildBlocksAdded(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, new ItemStack(Items.IRON_PICKAXE));
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR); // Abgrund unter der ersten Lage
		robot.getController().start();
		afterStopped(helper, robot, StopReason.NO_BUILD_BLOCK, () -> {
			robot.getInventories().supply().setItem(1, new ItemStack(Items.COBBLESTONE, 8));
			helper.succeedWhen(() -> {
				helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 1, 4));
				TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4));
			});
		});
	}
}
