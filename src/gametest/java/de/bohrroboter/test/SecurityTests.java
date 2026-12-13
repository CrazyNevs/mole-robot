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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Tests fuer Phase 6: Bruecken, Fluessigkeiten abdichten, Loecher schliessen (Kies, F-017/F-018).
 *
 * Aufbau wie in {@link DrillTests}: Roboter bei x=1/2 (y=2, z=4) nach Osten, massiver Stein x=0..7, y=0..7, z=1..7,
 * Lage 1 bei x=3. Die zweite Lage (x=4) ist meist Grundgestein und beendet die Strecke.
 */
public class SecurityTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static BohrConfig fastConfig() {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		config.retryTicks = 2;
		BohrConfig.set(config);
		return config;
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

	/** Stein, Roboter-Platz frei, zweite Lage Grundgestein (Ende). */
	private static void layerOne(GameTestHelper helper) {
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 4, 2, 2, 4, Blocks.AIR);
		fill(helper, 4, 2, 3, 4, 4, 5, Blocks.BEDROCK);
	}

	private static DrillRobotEntity robot(GameTestHelper helper, ItemStack... supply) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setFuelTicks(1_000_000, 1_000_000);
		return robot;
	}

	private static int count(net.minecraft.world.Container container, Item item) {
		int total = 0;
		for (int i = 0; i < container.getContainerSize(); i++) {
			if (container.getItem(i).is(item)) {
				total += container.getItem(i).getCount();
			}
		}
		return total;
	}

	private static void expectStopped(GameTestHelper helper, DrillRobotEntity robot, StopReason reason) {
		check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
		check(helper, robot.getController().getStopReason() == reason, "Grund " + robot.getController().getStopReason() + ", erwartet " + reason);
	}

	/** Die Bau-Tags sind geladen und enthalten das, was der Plan nennt. */
	@GameTest(maxTicks = 5)
	public void buildTagsAreLoaded(GameTestHelper helper) {
		check(helper, new ItemStack(Items.COBBLESTONE).is(de.bohrroboter.logic.BuildService.BUILDING_BLOCKS), "Bruchstein nicht im Tag building_blocks");
		check(helper, new ItemStack(Items.GLASS).is(de.bohrroboter.logic.BuildService.GLASS_BLOCKS), "Glas nicht im Tag glass_blocks");
		check(helper, !new ItemStack(Items.GRAVEL).is(de.bohrroboter.logic.BuildService.BUILDING_BLOCKS), "Kies darf kein Baublock sein");
		helper.succeed();
	}

	/** Fehlt der Boden, baut er ihn (3 Bloecke), die Seitenwaende stehen schon. Das Material kommt aus der Versorgungskiste. */
	@GameTest(maxTicks = 300)
	public void buildsBridgeOverGap(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR); // Abgrund unter der ersten Lage
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int z = 3; z <= 5; z++) {
				helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 1, z));
			}
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) == 13, "Baublöcke übrig: "
					+ count(robot.getInventories().supply(), Items.COBBLESTONE) + " statt 13");
		});
	}

	/** Fehlen Baublöcke, baut er nichts ab und meldet es, bevor er schwebend weiterfährt. */
	@GameTest(maxTicks = 100)
	public void stopsWithoutBuildBlocks(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_BUILD_BLOCK);
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
		});
	}

	/** Ohne Bruecken schwebt der Roboter nicht: Fehlt der Boden voraus, bleibt er stehen und baut nichts. */
	@GameTest(maxTicks = 300)
	public void withoutBridgesStopsAtMissingFloor(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16));
		robot.getController().toggleBridges();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_FLOOR);
			TestSupport.assertAirOrLight(helper, new BlockPos(3, 1, 4));
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) == 16, "Es wurde trotz Schalter gebaut");
		});
	}

	/** Bruecken wieder einschalten hebt den Stopp auf: Der Roboter macht mit der neuen Einstellung weiter. */
	@GameTest(maxTicks = 400)
	public void switchingBridgesOnResumes(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16));
		robot.getController().toggleBridges();
		robot.getController().start();
		java.util.concurrent.atomic.AtomicBoolean toggled = new java.util.concurrent.atomic.AtomicBoolean();
		helper.onEachTick(() -> {
			if (!toggled.get() && robot.getController().getStopReason() == StopReason.NO_FLOOR) {
				toggled.set(true);
				robot.getController().toggleBridges();
			}
		});
		helper.succeedWhen(() -> {
			check(helper, toggled.get(), "noch nicht angehalten");
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 1, 4));
		});
	}

	/** Bruecke: Nach dem Boden folgen die Seitenwaende (Fund aus dem Test: nur der Boden wurde gebaut). */
	@GameTest(maxTicks = 300)
	public void bridgeAlsoBuildsSideWalls(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		helper.setBlock(new BlockPos(3, 2, 2), Blocks.AIR);
		helper.setBlock(new BlockPos(3, 2, 6), Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 32));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int z = 3; z <= 5; z++) {
				helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 1, z));
			}
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 2, 2));
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 2, 6));
		});
	}

	/** Lava voraus ohne "Fluessigkeit sichern": Stopp; Schalter an hebt den Stopp auf. */
	@GameTest(maxTicks = 400)
	public void switchingFluidsOnResumes(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.LAVA);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16));
		robot.getController().toggleFluids(); // aus
		robot.getController().start();
		java.util.concurrent.atomic.AtomicBoolean toggled = new java.util.concurrent.atomic.AtomicBoolean();
		helper.onEachTick(() -> {
			if (!toggled.get() && robot.getController().getStopReason() == StopReason.FLUID_AHEAD) {
				toggled.set(true);
				robot.getController().toggleFluids();
			}
		});
		helper.succeedWhen(() -> {
			check(helper, toggled.get(), "noch nicht angehalten");
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, !helper.getBlockState(new BlockPos(3, 3, 4)).is(Blocks.LAVA), "Lava steht noch");
		});
	}

	/** Ein Behaelter im Weg wird nicht weggebohrt, auch wenn er leer ist: Stopp und Meldung. */
	@GameTest(maxTicks = 100)
	public void emptyChestStopsToo(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		helper.setBlock(new BlockPos(3, 2, 4), Blocks.CHEST);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.CONTAINER_OBSTACLE);
			helper.assertBlockPresent(Blocks.CHEST, new BlockPos(3, 2, 4));
		});
	}

	/** "Glastunnel" an: Brücken bekommen trotzdem nie Glas, sondern Baublöcke (Glas nur gegen Flüssigkeiten). */
	@GameTest(maxTicks = 300)
	public void bridgeNeverUsesGlass(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16), new ItemStack(Items.GLASS, 16));
		robot.getController().toggleGlass();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 1, 4));
			check(helper, count(robot.getInventories().supply(), Items.GLASS) == 16, "Glas übrig: " + count(robot.getInventories().supply(), Items.GLASS));
		});
	}

	/** Glas bevorzugt: Der Ring (bleibt stehen) wird mit Glas gedichtet, die Flaeche direkt vor dem Bohrkopf (wird gleich abgebaut) nicht. */
	@GameTest(maxTicks = 300)
	public void glassOnlyInRingNotInFront(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		helper.setBlock(new BlockPos(3, 5, 4), Blocks.LAVA); // Ring der ersten Lage
		helper.setBlock(new BlockPos(4, 3, 4), Blocks.LAVA); // Flaeche vor dem Bohrkopf (naechste Lage)
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16), new ItemStack(Items.GLASS, 16));
		robot.getController().toggleGlass();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.GLASS, new BlockPos(3, 5, 4));
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(4, 3, 4));
		});
	}

	/** Lava im Ring wird durch einen Baublock ersetzt (kostet einen Block, es entsteht nichts). */
	@GameTest(maxTicks = 300)
	public void sealsLavaInRing(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		helper.setBlock(new BlockPos(3, 5, 4), Blocks.LAVA); // Decke der ersten Lage
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 5, 4));
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) == 15, "Baublöcke übrig: " + count(robot.getInventories().supply(), Items.COBBLESTONE));
			check(helper, count(robot.getInventories().yield(), Items.LAVA_BUCKET) == 0, "Lava darf nicht eingesammelt werden");
		});
	}

	/** Eine Wasserquelle im Querschnitt wird entfernt: kostet einen Baublock, gibt keinen Drop und keinen Eimer. */
	@GameTest(maxTicks = 300)
	public void removesWaterSourceInSection(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.WATER);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4));
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) == 15, "Baublöcke übrig: " + count(robot.getInventories().supply(), Items.COBBLESTONE));
			check(helper, count(robot.getInventories().yield(), Items.WATER_BUCKET) == 0, "Wasser darf nicht eingesammelt werden");
			check(helper, count(robot.getInventories().yield(), Items.COBBLESTONE) == 8, "Bruchstein im Ertrag " + count(robot.getInventories().yield(), Items.COBBLESTONE));
		});
	}

	/** Fund aus dem Test: Ein Tunnel durch einen See (Wasser) oder Lavasee wird rundum abgedichtet und bleibt trocken. */
	@GameTest(maxTicks = 900)
	public void tunnelThroughWaterLakeIsEnclosed(GameTestHelper helper) {
		throughLake(helper, Blocks.WATER);
	}

	@GameTest(maxTicks = 900)
	public void tunnelThroughLavaLakeIsEnclosed(GameTestHelper helper) {
		throughLake(helper, Blocks.LAVA);
	}

	private void throughLake(GameTestHelper helper, net.minecraft.world.level.block.Block fluid) {
		fastConfig();
		fill(helper, 0, 0, 1, 3, 7, 7, Blocks.STONE);
		fill(helper, 0, 2, 3, 2, 4, 5, Blocks.AIR); // Startkammer fuer den Roboter, davor eine Lage Stein
		fill(helper, 4, 0, 1, 7, 7, 7, fluid); // Der See (beginnt nicht an der Kammer, sonst flutet er sie ungesichert)
		fill(helper, 8, 0, 1, 8, 7, 7, Blocks.BEDROCK); // Ende
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 64),
				new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64),
				new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int x = 4; x <= 7; x++) {
				for (int y = 2; y <= 4; y++) {
					for (int z = 3; z <= 5; z++) {
						TestSupport.assertAirOrLight(helper, new BlockPos(x, y, z)); // Querschnitt trocken
					}
				}
				for (int z = 2; z <= 6; z++) { // Boden und Decke
					check(helper, solid(helper, new BlockPos(x, 1, z)) || z == 2 || z == 6, "Boden x=" + x + " z=" + z + " offen");
					check(helper, solid(helper, new BlockPos(x, 5, z)) || z == 2 || z == 6, "Decke x=" + x + " z=" + z + " offen");
				}
				for (int y = 1; y <= 5; y++) { // Seitenwaende
					check(helper, solid(helper, new BlockPos(x, y, 2)), "Wand links x=" + x + " y=" + y + " offen");
					check(helper, solid(helper, new BlockPos(x, y, 6)), "Wand rechts x=" + x + " y=" + y + " offen");
				}
			}
		});
	}

	private static boolean solid(GameTestHelper helper, BlockPos pos) {
		var state = helper.getBlockState(pos);
		return state.getFluidState().isEmpty() && !state.isAir();
	}

	/** Ohne Baublock lässt sich eine Quelle im Querschnitt nicht entfernen: Stopp mit Grund. */
	@GameTest(maxTicks = 200)
	public void waterSourceWithoutBlocksStops(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.WATER);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> expectStopped(helper, robot, StopReason.NO_BUILD_BLOCK));
	}

	/**
	 * F-017/F-018: Kies über der Decke rutscht nach, das Loch im Ring wird mit einem Block geschlossen (bevorzugt im
	 * Material der Umgebung: hier Stein, obwohl Bruchstein weiter vorn in der Kiste liegt). Der Roboter selbst
	 * bleibt frei von Kies.
	 */
	@GameTest(maxTicks = 400)
	public void closesHoleAfterGravelFell(GameTestHelper helper) {
		fastConfig();
		layerOne(helper);
		fill(helper, 3, 5, 4, 3, 6, 4, Blocks.GRAVEL); // zwei Kies in und ueber der Decke
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 8), new ItemStack(Items.STONE, 8));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			int gravel = count(robot.getInventories().yield(), Items.GRAVEL) + count(robot.getInventories().yield(), Items.FLINT);
			check(helper, gravel == 2, "Kies/Feuerstein " + gravel + " statt 2");
			// Loch geschlossen, im Material der Umgebung (Stein oder Bruchstein), zuerst aus der Ertragskiste
			check(helper, helper.getBlockState(new BlockPos(3, 5, 4)).is(Blocks.STONE) || helper.getBlockState(new BlockPos(3, 5, 4)).is(Blocks.COBBLESTONE), "Loch nicht mit Umgebungsmaterial geschlossen: " + helper.getBlockState(new BlockPos(3, 5, 4)));
			for (int y = 2; y <= 4; y++) {
				TestSupport.assertAirOrLight(helper, new BlockPos(3, y, 4));
			}
			TestSupport.assertAirOrLight(helper, new BlockPos(1, 2, 4));
			TestSupport.assertAirOrLight(helper, new BlockPos(2, 2, 4));
			check(helper, count(robot.getInventories().supply(), Items.STONE) == 8, "Versorgungskiste unberührt, Stein übrig: " + count(robot.getInventories().supply(), Items.STONE));
		});
	}

	/** Kuehlmittel (Eis, Packeis, Blaueis) im Vorrat wird nie verbaut, auch nicht ueber extraBuildBlocks: Stopp statt Eisbruecke. */
	@GameTest(maxTicks = 400)
	public void coolantIsNeverBuildMaterial(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		config.buildFromYield = false;
		config.extraBuildBlocks.add("minecraft:ice");
		layerOne(helper);
		fill(helper, 3, 5, 4, 3, 6, 4, Blocks.GRAVEL);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.ICE, 8), new ItemStack(Items.PACKED_ICE, 8), new ItemStack(Items.BLUE_ICE, 8));
		robot.getController().setConfigOverride(config);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_BUILD_BLOCK);
			// Kuehlen darf Eis verbrauchen, aber im Loch darf kein Eisblock stehen
			var hole = helper.getBlockState(new BlockPos(3, 5, 4));
			check(helper, !hole.is(Blocks.ICE) && !hole.is(Blocks.PACKED_ICE) && !hole.is(Blocks.BLUE_ICE), "Kuehlmittel wurde verbaut: " + hole);
		});
	}

	/** Ertragskiste als Notbehelf: nur billige Steine, nie Erze, Erde oder Kuehlmittel. */
	@GameTest
	public void yieldFallbackOnlyCheapStones(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		net.minecraft.world.SimpleContainer supply = new net.minecraft.world.SimpleContainer(9);
		net.minecraft.world.SimpleContainer yield = new net.minecraft.world.SimpleContainer(9);
		yield.addItem(new ItemStack(Items.ICE, 4));
		yield.addItem(new ItemStack(Items.IRON_ORE, 4));
		yield.addItem(new ItemStack(Items.DIRT, 4));
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		check(helper, !de.bohrroboter.logic.BuildService.placeBuild(helper.getLevel(), null, supply, yield, pos, Items.DIRT, false, config), "Nicht-Stein aus Ertragskiste verbaut");
		yield.addItem(new ItemStack(Items.COBBLESTONE, 2));
		check(helper, de.bohrroboter.logic.BuildService.placeBuild(helper.getLevel(), null, supply, yield, pos, Items.DIRT, false, config), "Bruchstein nicht verbaut");
		check(helper, helper.getLevel().getBlockState(pos).is(Blocks.COBBLESTONE), "Kein Bruchstein gesetzt");
		check(helper, count(yield, Items.ICE) == 4 && count(yield, Items.IRON_ORE) == 4 && count(yield, Items.DIRT) == 4, "Falsches Material entnommen");
		helper.succeed();
	}

	/** Die Baukiste hat Vorrang vor der Versorgungskiste; leer faellt der Roboter auf die Versorgungskiste zurueck. */
	@GameTest
	public void buildChestHasPriority(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		net.minecraft.world.SimpleContainer build = new net.minecraft.world.SimpleContainer(9);
		net.minecraft.world.SimpleContainer supply = new net.minecraft.world.SimpleContainer(9);
		build.addItem(new ItemStack(Items.ANDESITE, 1));
		build.addItem(new ItemStack(Items.ICE, 4));
		supply.addItem(new ItemStack(Items.COBBLESTONE, 4));
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		check(helper, de.bohrroboter.logic.BuildService.placeBuild(helper.getLevel(), build, supply, null, pos, null, false, config), "Nichts verbaut");
		check(helper, helper.getLevel().getBlockState(pos).is(Blocks.ANDESITE), "Baukiste nicht zuerst: " + helper.getLevel().getBlockState(pos));
		BlockPos pos2 = helper.absolutePos(new BlockPos(1, 1, 2));
		check(helper, de.bohrroboter.logic.BuildService.placeBuild(helper.getLevel(), build, supply, null, pos2, null, false, config), "Kein Fallback");
		check(helper, helper.getLevel().getBlockState(pos2).is(Blocks.COBBLESTONE), "Kuehlmittel aus der Baukiste verbaut: " + helper.getLevel().getBlockState(pos2));
		helper.succeed();
	}

	/** Ohne Baublock bleibt das Loch offen und der Roboter meldet es, statt unbemerkt weiterzumachen. */
	@GameTest(maxTicks = 400)
	public void holeWithoutBlocksStops(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		config.buildFromYield = false;
		layerOne(helper);
		fill(helper, 3, 5, 4, 3, 6, 4, Blocks.GRAVEL);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setConfigOverride(config);
		robot.getController().start();
		helper.succeedWhen(() -> expectStopped(helper, robot, StopReason.NO_BUILD_BLOCK));
	}

	/** Löcher werden nie mit Glas gestopft, auch nicht mit "Glastunnel": nur Glas im Vorrat heißt Stopp. */
	@GameTest(maxTicks = 400)
	public void holeNeverGetsGlass(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		config.buildFromYield = false;
		layerOne(helper);
		fill(helper, 3, 5, 4, 3, 6, 4, Blocks.GRAVEL);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.GLASS, 8));
		robot.getController().setConfigOverride(config);
		robot.getController().toggleGlass();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_BUILD_BLOCK);
			check(helper, count(robot.getInventories().supply(), Items.GLASS) == 8, "Glas wurde verbaut");
		});
	}

	/** Fallende Blöcke (Sand, Kies) werden nie verbaut, auch wenn sie in der Config-Liste stehen. */
	@GameTest(maxTicks = 400)
	public void fallingBlocksAreNeverBuildMaterial(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		config.buildFromYield = false;
		config.extraBuildBlocks.add("minecraft:sand");
		config.extraBuildBlocks.add("minecraft:gravel");
		layerOne(helper);
		fill(helper, 3, 5, 4, 3, 6, 4, Blocks.GRAVEL);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.SAND, 8), new ItemStack(Items.GRAVEL, 8));
		robot.getController().setConfigOverride(config);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_BUILD_BLOCK);
			check(helper, count(robot.getInventories().supply(), Items.SAND) == 8, "Sand wurde verbaut");
		});
	}

	/** Ein Block aus der Config-Liste darf als Baumaterial dienen (hier Lehmziegel). */
	@GameTest(maxTicks = 300)
	public void configListedBlockIsBuildMaterial(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		config.extraBuildBlocks.add("minecraft:amethyst_block");
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.AMETHYST_BLOCK, 8));
		robot.getController().setConfigOverride(config);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.AMETHYST_BLOCK, new BlockPos(3, 1, 4));
		});
	}

	/** Brücken: Die Versorgungskiste hat Vorrang. Ist sie leer, dient passendes Material (Stein/Bruchstein) aus der Ertragskiste als Ersatz. */
	@GameTest(maxTicks = 300)
	public void bridgeFallsBackToMatchingYield(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setConfigOverride(config);
		robot.getInventories().yield().setItem(0, new ItemStack(Items.COBBLESTONE, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(3, 1, 4));
		});
	}

	/** Mit Vorrat und passendem Ertrag nimmt die Brücke zuerst die Versorgungskiste (Ertrag bleibt unberührt). */
	@GameTest(maxTicks = 300)
	public void bridgePrefersSupplyOverYield(GameTestHelper helper) {
		BohrConfig config = fastConfig();
		layerOne(helper);
		fill(helper, 3, 0, 2, 3, 1, 6, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.BRICKS, 8));
		robot.getController().setConfigOverride(config);
		robot.getInventories().yield().setItem(0, new ItemStack(Items.COBBLESTONE, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.BRICKS, new BlockPos(3, 1, 4));
		});
	}

	/** Jeder normale Vollblock ist Baumaterial (glatter Stein, Bretter für Holzbrücken); Erze, Wertvolles, Glas und fallende Blöcke nicht. */
	@GameTest
	public void everyNormalFullBlockIsBuildMaterial(GameTestHelper helper) {
		Item[] yes = { Items.SMOOTH_STONE, Items.OAK_PLANKS, Items.SPRUCE_PLANKS, Items.POLISHED_ANDESITE, Items.STONE_BRICKS,
				Items.CRIMSON_PLANKS, Items.TERRACOTTA, Items.PURPUR_BLOCK, Items.DIRT };
		Item[] no = { Items.IRON_ORE, Items.DIAMOND_ORE, Items.DEEPSLATE_GOLD_ORE, Items.DIAMOND_BLOCK, Items.GOLD_BLOCK, Items.RAW_IRON_BLOCK,
				Items.ANCIENT_DEBRIS, Items.GLASS, Items.SAND, Items.GRAVEL, Items.CHEST, Items.OAK_SLAB, Items.TNT, Items.BEDROCK };
		for (Item item : yes) {
			check(helper, de.bohrroboter.logic.BuildService.isBuildingForTest(new ItemStack(item)), item + " muss Baumaterial sein");
		}
		for (Item item : no) {
			check(helper, !de.bohrroboter.logic.BuildService.isBuildingForTest(new ItemStack(item)), item + " darf kein Baumaterial sein");
		}
		helper.succeed();
	}
}
