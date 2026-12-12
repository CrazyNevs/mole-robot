package de.bohrroboter.test;

import de.bohrroboter.command.DebugCommands;
import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.DebugMode;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

/**
 * Tests fuer den Debug-Modus (F-033). Der Modus ist global; jeder Test schaltet ihn am Ende wieder aus
 * und prueft nur Werte, die sich aus dem eigenen Lauf ergeben (Tests laufen teils gleichzeitig, daher
 * bleibt der Modus nur kurz an und die Faktoren werden direkt am Controller geprueft).
 */
public class DebugTests {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	@GameTest
	public void factorsAreOneWhenDisabled(GameTestHelper helper) {
		DebugMode.setEnabled(false);
		DebugMode.setFuelFactor(10);
		DebugMode.setWearFactor(4);
		check(helper, DebugMode.fuelFactor() == 1 && DebugMode.wearFactor() == 1, "Faktoren muessen ohne Debug-Modus 1 sein");
		DebugMode.setEnabled(true);
		check(helper, DebugMode.fuelFactor() == 10 && DebugMode.wearFactor() == 4, "Faktoren muessen im Debug-Modus wirken");
		DebugMode.setEnabled(false);
		check(helper, DebugMode.fuelFactor() == 1, "Ausschalten setzt Faktoren zurueck");
		DebugMode.setEnabled(true);
		check(helper, DebugMode.fuelFactor() == 1 && DebugMode.wearFactor() == 1, "Nach erneutem Einschalten wieder Faktor 1");
		DebugMode.setFuelFactor(1000);
		check(helper, DebugMode.fuelFactor() == DebugMode.MAX_FACTOR, "Faktor ist begrenzt");
		DebugMode.setEnabled(false);
		helper.succeed();
	}

	@GameTest
	public void nearlyBrokenPickaxeTestcase(GameTestHelper helper) {
		DrillRobotEntity robot = helper.spawn(de.bohrroboter.registry.ModEntities.DRILL_ROBOT, new BlockPos(1, 2, 4));
		check(helper, !DebugCommands.nearlyBreakPickaxe(robot), "Ohne Spitzhacke kein Ziel");
		robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
		check(helper, DebugCommands.nearlyBreakPickaxe(robot), "Spitzhacke muss gefunden werden");
		ItemStack pick = robot.getInventories().supply().getItem(0);
		check(helper, pick.getMaxDamage() - pick.getDamageValue() == 1, "Nur noch 1 Punkt uebrig");
		helper.succeed();
	}

	private static DrillRobotEntity drillSetup(GameTestHelper helper, int fuel, int wear) {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		BohrConfig.set(config);
		for (int x = 0; x <= 7; x++) {
			for (int y = 0; y <= 7; y++) {
				for (int z = 1; z <= 7; z++) {
					helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
				}
			}
		}
		for (int x = 1; x <= 2; x++) {
			helper.setBlock(new BlockPos(x, 2, 4), Blocks.AIR);
		}
		for (int y = 2; y <= 4; y++) {
			for (int z = 3; z <= 5; z++) {
				helper.setBlock(new BlockPos(5, y, z), Blocks.BEDROCK);
			}
		}
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 4)), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setFuelTicks(1_000_000, 1_000_000);
		robot.getController().setDebugFactorsForTest(fuel, wear);
		return robot;
	}

	/** Abnutzung = abgebaute Bloecke x Faktor; Brennstoff = (5 je Block + 10 je Schritt) x Faktor. */
	private static void runAndCompare(GameTestHelper helper, int fuel, int wear) {
		DrillRobotEntity robot = drillSetup(helper, fuel, wear);
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Noch nicht fertig");
			int mined = 0;
			for (int x = 0; x <= 7; x++) {
				for (int y = 0; y <= 7; y++) {
					for (int z = 1; z <= 7; z++) {
						var cell = helper.getBlockState(new BlockPos(x, y, z));
						if (cell.isAir() || cell.is(Blocks.LIGHT)) {
							mined++;
						}
					}
				}
			}
			mined -= 2; // Startgang war schon Luft
			check(helper, mined > 0, "Es wurde nichts gebohrt");
			int damage = robot.getInventories().supply().getItem(0).getDamageValue();
			check(helper, damage == mined * wear, "Abnutzung " + damage + " statt " + (mined * wear));
			int used = 1_000_000 - robot.getController().getFuelTicks();
			check(helper, used > 0 && used % (5 * fuel) == 0, "Verbrauch " + used + " ist kein Vielfaches von " + (5 * fuel));
			check(helper, used >= mined * 5 * fuel, "Verbrauch " + used + " zu klein fuer " + mined + " Bloecke x " + fuel);
		});
	}

	@GameTest(maxTicks = 400)
	public void factorOneIsNormal(GameTestHelper helper) {
		runAndCompare(helper, 1, 1);
	}

	@GameTest(maxTicks = 400)
	public void wearAndFuelFactor(GameTestHelper helper) {
		runAndCompare(helper, 4, 3);
	}
}
