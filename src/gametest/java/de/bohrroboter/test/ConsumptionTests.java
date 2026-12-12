package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.MiningService;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Tests fuer Phase 4: Brennstoff, Abnutzung, Werkzeugwahl, Tempo.
 *
 * Aufbau wie in {@link DrillTests}: Roboter bei x=1/2 (y=2, z=4) nach Osten, Lage 1 bei x=3, danach Grundgestein
 * bei x=4 als Ende der Strecke.
 */
public class ConsumptionTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static void fastConfig() {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		config.retryTicks = 2;
		BohrConfig.set(config);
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

	/** Massiver Stein, eine Lage (x=3) abbaubar, danach Grundgestein als Ende. */
	private static void oneLayer(GameTestHelper helper) {
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 4, 2, 2, 4, Blocks.AIR);
		fill(helper, 4, 2, 3, 4, 4, 5, Blocks.BEDROCK);
	}

	/** Ohne Brennstoff wird nichts gebohrt, der Grund wird gemeldet. */
	@GameTest(maxTicks = 60)
	public void stopsWithoutFuel(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 0, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, robot.getController().getStopReason() == StopReason.NO_FUEL, "Grund " + robot.getController().getStopReason());
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
		});
	}

	/** Eine Kohle (1600) wird verbrannt; eine 3x3-Lage kostet 9 x 5 + 10 = 55 Ticks, der Rest bleibt im Puffer. */
	@GameTest(maxTicks = 200)
	public void consumesFuelPerBlockAndStep(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 0, new ItemStack(Items.IRON_PICKAXE));
		robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Grund " + robot.getController().getStopReason());
			check(helper, robot.getInventories().fuel().getItem(0).isEmpty(), "Kohle wurde nicht verbrannt");
			check(helper, robot.getController().getFuelTicks() == 1600 - 55, "Puffer " + robot.getController().getFuelTicks() + " statt 1545");
			check(helper, robot.getFuelTicks() == 1545, "Anzeigewert (synchronisiert) " + robot.getFuelTicks());
		});
	}

	/** Brennwerte kommen von Minecraft: Lavaeimer brennt (20000), der leere Eimer kommt in die Versorgungskiste zurueck. */
	@GameTest(maxTicks = 100)
	public void lavaBucketLeavesEmptyBucket(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 0, new ItemStack(Items.IRON_PICKAXE));
		robot.getInventories().fuel().setItem(0, new ItemStack(Items.LAVA_BUCKET));
		robot.getController().start();
		helper.runAfterDelay(3, () -> {
			check(helper, robot.getInventories().fuel().getItem(0).is(Items.BUCKET), "Erwartet leeren Eimer, gefunden " + robot.getInventories().fuel().getItem(0));
			check(helper, robot.getController().getFuelTicks() > 19000, "Puffer " + robot.getController().getFuelTicks());
			helper.succeed();
		});
	}

	/** Kein Brennstoff, was nicht brennt: Stein im Versorgungsfach ergibt keinen Puffer. */
	@GameTest(maxTicks = 60)
	public void nonFuelIsNotBurned(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 0, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 8));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.NO_FUEL, "Grund " + robot.getController().getStopReason());
			check(helper, robot.getInventories().supply().getItem(1).getCount() == 8, "Bruchstein wurde verbraucht");
		});
	}

	/** Brennstoff in der Versorgungskiste zaehlt nicht: nur die Brennkammer wird verbrannt (Phase 8, Breaking Change). */
	@GameTest(maxTicks = 60)
	public void coalInSupplyChestIsNotBurned(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 0, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COAL, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.NO_FUEL, "Grund " + robot.getController().getStopReason());
			check(helper, robot.getInventories().supply().getItem(1).getCount() == 4, "Kohle aus der Versorgungskiste wurde verbrannt");
		});
	}

	/** Abnutzung wie beim Spieler: 9 Punkte fuer eine 3x3-Lage. */
	@GameTest(maxTicks = 200)
	public void wearsPickaxeNinePerLayer(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 100_000, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Grund " + robot.getController().getStopReason());
			int damage = robot.getInventories().supply().getItem(0).getDamageValue();
			check(helper, damage == 9, "Abnutzung " + damage + " statt 9");
		});
	}

	/** Eine zerbrochene Spitzhacke verschwindet, der Roboter nimmt die naechste. */
	@GameTest(maxTicks = 200)
	public void switchesToNextPickaxeWhenBroken(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		ItemStack nearlyBroken = new ItemStack(Items.IRON_PICKAXE);
		nearlyBroken.setDamageValue(nearlyBroken.getMaxDamage() - 1);
		DrillRobotEntity robot = robot(helper, 100_000, nearlyBroken, new ItemStack(Items.DIAMOND_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Grund " + robot.getController().getStopReason());
			check(helper, robot.getInventories().supply().getItem(0).isEmpty(), "Zerbrochene Spitzhacke liegt noch in der Kiste");
			int damage = robot.getInventories().supply().getItem(1).getDamageValue();
			check(helper, damage == 8, "Diamantspitzhacke: Abnutzung " + damage + " statt 8");
			TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4));
		});
	}

	/** Ist die letzte Spitzhacke zerbrochen, stoppt er mit der Meldung "keine Spitzhacke". */
	@GameTest(maxTicks = 100)
	public void stopsWhenLastPickaxeBreaks(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		ItemStack nearlyBroken = new ItemStack(Items.IRON_PICKAXE);
		nearlyBroken.setDamageValue(nearlyBroken.getMaxDamage() - 1);
		DrillRobotEntity robot = robot(helper, 100_000, nearlyBroken);
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.NO_PICKAXE, "Grund " + robot.getController().getStopReason());
		});
	}

	/** Tierpruefung: Diamanterz bekommt automatisch die Eisenspitzhacke, auch wenn die Steinspitzhacke zuerst liegt. */
	@GameTest(maxTicks = 200)
	public void picksSuitablePickaxeForOre(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.DIAMOND_ORE);
		DrillRobotEntity robot = robot(helper, 100_000, new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Grund " + robot.getController().getStopReason());
			int diamonds = 0;
			for (ItemStack stack : robot.getInventories().yield().getItems()) {
				if (stack.is(Items.DIAMOND)) {
					diamonds += stack.getCount();
				}
			}
			check(helper, diamonds >= 1, "Kein Diamant im Ertrag");
			int total = robot.getInventories().supply().getItem(0).getDamageValue() + robot.getInventories().supply().getItem(1).getDamageValue();
			check(helper, total == 9, "Gesamtabnutzung " + total + " statt 9");
			check(helper, robot.getInventories().supply().getItem(1).getDamageValue() >= 1, "Eisenspitzhacke wurde nicht benutzt");
		});
	}

	/** Brennstoffpuffer und Zustand bleiben beim Speichern und Laden erhalten. */
	@GameTest(maxTicks = 20)
	public void fuelSurvivesSaveAndLoad(GameTestHelper helper) {
		fastConfig();
		oneLayer(helper);
		DrillRobotEntity robot = robot(helper, 777, new ItemStack(Items.IRON_PICKAXE));
		var level = helper.getLevel();
		var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
		robot.saveWithoutId(out);
		DrillRobotEntity loaded = de.bohrroboter.registry.ModEntities.DRILL_ROBOT.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
		check(helper, loaded != null, "Entity konnte nicht erzeugt werden");
		loaded.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
		check(helper, loaded.getController().getFuelTicks() == 777, "Puffer " + loaded.getController().getFuelTicks());
		check(helper, loaded.getFuelTicks() == 777, "synchronisierter Puffer " + loaded.getFuelTicks());
		helper.succeed();
	}

	/** Tempo haengt vom Material ab: Holz < Stein < Eisen < Diamant < Netherit, jeweils am gleichen Block. */
	@GameTest(maxTicks = 20)
	public void miningSpeedDependsOnMaterial(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 4));
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.STONE);
		Item[] picks = { Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE };
		float previous = 0.0F;
		for (Item pick : picks) {
			float progress = progress(helper, new ItemStack(pick), pos);
			check(helper, progress > previous, pick + ": Fortschritt " + progress + " nicht groesser als " + previous);
			previous = progress;
		}
		helper.succeed();
	}

	/** Effizienz beschleunigt den Roboter wie den Spieler. */
	@GameTest(maxTicks = 20)
	public void efficiencyMakesDrillFaster(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(new BlockPos(3, 3, 4));
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.STONE);
		ItemStack plain = new ItemStack(Items.IRON_PICKAXE);
		ItemStack enchanted = new ItemStack(Items.IRON_PICKAXE);
		enchanted.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 5);
		float slow = progress(helper, plain, pos);
		float fast = progress(helper, enchanted, pos);
		check(helper, fast > slow * 1.5F, "Effizienz V: " + fast + " gegen " + slow);
		helper.succeed();
	}

	/** Abbaufortschritt pro Tick fuer ein Werkzeug, genau so wie ihn der Roboter berechnet. */
	private static float progress(GameTestHelper helper, ItemStack tool, BlockPos pos) {
		FakePlayer player = MiningService.preparePlayer(helper.getLevel(), tool, pos.getX(), pos.getY(), pos.getZ());
		return helper.getLevel().getBlockState(pos).getDestroyProgress(player, helper.getLevel(), pos);
	}

	private static DrillRobotEntity robot(GameTestHelper helper, int fuel, ItemStack... supply) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setFuelTicks(fuel, fuel);
		return robot;
	}

	/** Holzwerkzeuge brennen im Ofen, sind für den Roboter aber nie Brennstoff (gehören in die Versorgungskiste). */
	@GameTest
	public void woodenToolsAreNoFuel(GameTestHelper helper) {
		ItemStack pick = new ItemStack(Items.WOODEN_PICKAXE);
		boolean vanillaFuel = pick.has(net.minecraft.core.component.DataComponents.COOKING_FUEL);
		if (!vanillaFuel) {
			throw helper.assertionException(Component.literal("Annahme falsch: Holzspitzhacke hat keinen Brennwert"));
		}
		if (de.bohrroboter.logic.FuelService.isFuel(pick) || de.bohrroboter.logic.FuelService.burnTime(helper.getLevel(), pick) != 0) {
			throw helper.assertionException(Component.literal("Holzspitzhacke gilt als Brennstoff"));
		}
		if (!de.bohrroboter.logic.FuelService.isFuel(new ItemStack(Items.COAL))
				|| !de.bohrroboter.logic.FuelService.isFuel(new ItemStack(Items.OAK_PLANKS))) {
			throw helper.assertionException(Component.literal("Kohle oder Bretter nicht mehr Brennstoff"));
		}
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 4)), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		robot.getInventories().fuel().setItem(0, ItemStack.EMPTY);
		robot.getInventories().supply().setItem(0, pick.copy());
		if (de.bohrroboter.logic.FuelService.burnNext(helper.getLevel(), robot, robot.getInventories().fuel()) != 0) {
			throw helper.assertionException(Component.literal("Holzspitzhacke wurde verbrannt"));
		}
		helper.succeed();
	}

	/** Ein Roboter ohne gespeicherten Besitzer gehört dem, der das Menü zuerst öffnet; ein späterer Spieler übernimmt ihn nicht. */
	@GameTest
	public void firstMenuOpenerBecomesOwner(GameTestHelper helper) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 4)), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		robot.setOwnerId(null);
		net.minecraft.world.entity.player.Player first = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		net.minecraft.world.entity.player.Player second = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		robot.createMenu(1, first.getInventory(), first);
		robot.createMenu(2, second.getInventory(), second);
		if (!first.getUUID().equals(robot.getOwnerId())) {
			throw helper.assertionException(Component.literal("Erster Öffner ist nicht Besitzer: " + robot.getOwnerId()));
		}
		helper.succeed();
	}

	/** Automatisch (Umschalt + Klick) in die Brennkammer nur echte Brennstoffe; Holz und Bretter nicht, sie brennen aber von Hand eingelegt. */
	@GameTest
	public void onlyRealFuelsAreSortedAutomatically(GameTestHelper helper) {
		Item[] auto = { Items.COAL, Items.CHARCOAL, Items.COAL_BLOCK, Items.LAVA_BUCKET, Items.BLAZE_ROD };
		Item[] manual = { Items.OAK_PLANKS, Items.OAK_LOG, Items.STICK, Items.WOODEN_PICKAXE };
		for (Item item : auto) {
			if (!de.bohrroboter.logic.FuelService.isAutoFuel(new ItemStack(item))) {
				throw helper.assertionException(Component.literal(item + " muss automatisch Brennstoff sein"));
			}
		}
		for (Item item : manual) {
			if (de.bohrroboter.logic.FuelService.isAutoFuel(new ItemStack(item))) {
				throw helper.assertionException(Component.literal(item + " darf nicht automatisch Brennstoff sein"));
			}
		}
		if (!de.bohrroboter.logic.FuelService.isFuel(new ItemStack(Items.OAK_PLANKS))) {
			throw helper.assertionException(Component.literal("Bretter müssen von Hand brennbar bleiben"));
		}
		helper.succeed();
	}

	/** Nach dem Ausschalten brennt das angefangene Brennstoff-Item zu Ende (Flamme sinkt auf 0), ohne ein neues nachzulegen. */
	@GameTest(maxTicks = 200)
	public void fuelBurnsOutAfterSwitchOff(GameTestHelper helper) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(new BlockPos(1, 2, 4)), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL, 4));
		robot.getController().setFuelTicks(100, 1600);
		helper.runAfterDelay(40, () -> {
			int left = robot.getFuelTicks();
			if (left < 50 || left > 65) {
				throw helper.assertionException(Component.literal("Nach 40 Ticks Nachbrennen: " + left + " (erwartet ca. 60)"));
			}
		});
		helper.runAfterDelay(150, () -> {
			if (robot.getFuelTicks() != 0) {
				throw helper.assertionException(Component.literal("Brennzeit nicht aufgebraucht: " + robot.getFuelTicks()));
			}
			if (robot.getInventories().fuel().getItem(0).getCount() != 4) {
				throw helper.assertionException(Component.literal("Es wurde Brennstoff nachgelegt"));
			}
			helper.succeed();
		});
	}
}
