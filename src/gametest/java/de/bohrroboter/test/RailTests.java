package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.RobotSettings;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;

/**
 * Tests fuer Phase 7: Schienen, Antriebsschienen, Stromquelle, Kurven, Fackeln.
 *
 * Aufbau wie in {@link DrillTests}: Roboter bei x=1/2 (y=2, z=4) nach Osten, massiver Stein x=0..7, y=0..7, z=1..7.
 * Das Heck verlaesst nacheinander die Felder x=1, 2, 3 ...; dort liegen danach die Schienen.
 */
public class RailTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Gleichzeitig laufende Tests teilen die globale Config; deshalb tragen die Rail-Tests ihre Werte pro Roboter. */
	private static BohrConfig current;

	private static void config(int poweredInterval, String source, int torchInterval) {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		config.retryTicks = 2;
		BohrConfig.set(config); // gleiche schnelle Werte wie in allen Tests
		BohrConfig own = new BohrConfig();
		own.miningSpeedFactor = 100.0;
		own.driveTicksPerBlock = 2;
		own.settleTicks = 3;
		own.retryTicks = 2;
		own.poweredRailInterval = poweredInterval;
		own.railPowerSource = source;
		own.torchInterval = torchInterval;
		current = own;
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

	private static void stone(GameTestHelper helper) {
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 4, 2, 2, 4, Blocks.AIR);
	}

	private static DrillRobotEntity robot(GameTestHelper helper, ItemStack... supply) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setFuelTicks(1_000_000, 1_000_000);
		robot.getController().setConfigOverride(current);
		return robot;
	}

	private static int count(Container container, Item item) {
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

	private static RailShape shape(GameTestHelper helper, BlockPos pos) {
		BlockState state = helper.getBlockState(pos);
		if (state.is(Blocks.POWERED_RAIL)) {
			return state.getValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT);
		}
		check(helper, state.is(Blocks.RAIL), "An " + pos + " liegt " + state + " statt Schiene");
		return state.getValue(BlockStateProperties.RAIL_SHAPE);
	}

	/** Gerader Tunnel: erste Schiene ist eine Antriebsschiene (Start), danach normale, Ausrichtung in Fahrtrichtung. */
	@GameTest(maxTicks = 400)
	public void laysStraightRailsWithPoweredStart(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK); // Ende nach drei Lagen (x=3,4,5)
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 16),
				new ItemStack(Items.POWERED_RAIL, 4), new ItemStack(Items.REDSTONE_BLOCK, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.POWERED_RAIL, new BlockPos(1, 2, 4));
			check(helper, shape(helper, new BlockPos(1, 2, 4)) == RailShape.EAST_WEST, "Antriebsschiene Form " + shape(helper, new BlockPos(1, 2, 4)));
			check(helper, helper.getBlockState(new BlockPos(1, 2, 4)).getValue(BlockStateProperties.POWERED), "Antriebsschiene ohne Strom");
			helper.assertBlockPresent(Blocks.REDSTONE_BLOCK, new BlockPos(1, 1, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(2, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(3, 2, 4));
			check(helper, shape(helper, new BlockPos(3, 2, 4)) == RailShape.EAST_WEST, "Form " + shape(helper, new BlockPos(3, 2, 4)));
			check(helper, count(robot.getInventories().supply(), Items.RAIL) == 14, "Schienen übrig " + count(robot.getInventories().supply(), Items.RAIL));
			check(helper, count(robot.getInventories().supply(), Items.POWERED_RAIL) == 3, "Antriebsschienen übrig");
			check(helper, count(robot.getInventories().supply(), Items.REDSTONE_BLOCK) == 3, "Redstone-Blöcke übrig");
			// Der ersetzte Bodenblock (Stein, Drop Bruchstein) liegt in der Ertragskiste
			check(helper, count(robot.getInventories().yield(), Items.COBBLESTONE) == 27 + 1, "Bruchstein im Ertrag " + count(robot.getInventories().yield(), Items.COBBLESTONE));
		});
	}

	/** Abstand der Antriebsschienen: bei Intervall 3 liegen sie drei Felder auseinander (Antrieb, 2 normale, Antrieb). */
	@GameTest(maxTicks = 500)
	public void poweredRailsFollowTheInterval(GameTestHelper helper) {
		config(3, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 7, 2, 3, 7, 4, 5, Blocks.BEDROCK); // vier Lagen (x=3..6)
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 16),
				new ItemStack(Items.POWERED_RAIL, 4), new ItemStack(Items.REDSTONE_BLOCK, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			// Felder x=1..4 sind belegt: Antrieb bei 1 und 4 (Abstand 3)
			helper.assertBlockPresent(Blocks.POWERED_RAIL, new BlockPos(1, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(2, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(3, 2, 4));
			helper.assertBlockPresent(Blocks.POWERED_RAIL, new BlockPos(4, 2, 4));
		});
	}

	/** Ohne Schienen in der Kiste und mit ausgeschaltetem Schalter wird nichts verlegt. */
	@GameTest(maxTicks = 300)
	public void noRailsWithoutItemsOrWhenSwitchedOff(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 5, 2, 3, 5, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8));
		robot.getController().toggleRails();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			TestSupport.assertAirOrLight(helper, new BlockPos(1, 2, 4));
			TestSupport.assertAirOrLight(helper, new BlockPos(2, 2, 4));
			check(helper, count(robot.getInventories().supply(), Items.RAIL) == 8, "Schienen wurden trotz Schalter verbraucht");
		});
	}

	/** Ohne Antriebsschienen in der Kiste legt er normale Schienen und behaelt die Antriebsschiene als faellig. */
	@GameTest(maxTicks = 300)
	public void fallsBackToNormalRails(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 5, 2, 3, 5, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(1, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(2, 2, 4));
		});
	}

	/** Stromquelle Redstone-Fackel: sie steht neben der Antriebsschiene, die dadurch Strom hat. */
	@GameTest(maxTicks = 300)
	public void torchPowersRail(GameTestHelper helper) {
		config(34, "REDSTONE_TORCH", 0);
		stone(helper);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR); // Platz neben dem Startfeld fuer die Fackel
		fill(helper, 4, 2, 3, 4, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8),
				new ItemStack(Items.POWERED_RAIL, 2), new ItemStack(Items.REDSTONE_TORCH, 2));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.POWERED_RAIL, new BlockPos(1, 2, 4));
			helper.assertBlockPresent(Blocks.REDSTONE_TORCH, new BlockPos(1, 2, 5)); // rechts der Fahrtrichtung (Osten) = Sueden
			check(helper, helper.getBlockState(new BlockPos(1, 2, 4)).getValue(BlockStateProperties.POWERED), "Antriebsschiene ohne Strom");
			check(helper, count(robot.getInventories().supply(), Items.REDSTONE_TORCH) == 1, "Fackeln übrig");
		});
	}

	/** Wandfackeln im eingestellten Abstand, standardmaessig rechts (aus Sicht der Fahrtrichtung Osten = Sueden). */
	@GameTest(maxTicks = 400)
	public void placesWallTorchesOnTheRight(GameTestHelper helper) {
		torchRun(helper, 0, new BlockPos(1, 3, 5), new BlockPos(1, 3, 3), 3);
	}

	/** Die Seite ist einstellbar: einmal weiterschalten = links. */
	@GameTest(maxTicks = 400)
	public void placesWallTorchesOnTheLeft(GameTestHelper helper) {
		torchRun(helper, 1, new BlockPos(1, 3, 3), new BlockPos(1, 3, 5), 3);
	}

	/** Zweimal weiterschalten = aus: keine Fackel, keine verbraucht. */
	@GameTest(maxTicks = 400)
	public void noTorchesWhenOff(GameTestHelper helper) {
		torchRun(helper, 2, new BlockPos(1, 3, 3), new BlockPos(1, 3, 5), 4);
	}

	private void torchRun(GameTestHelper helper, int toggles, BlockPos expected, BlockPos other, int torchesLeft) {
		config(34, "REDSTONE_BLOCK", 2);
		stone(helper);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR); // die ersten Felder liegen schon im freien Raum
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8), new ItemStack(Items.TORCH, 4));
		for (int i = 0; i < toggles; i++) {
			robot.getController().toggleTorches();
		}
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			// Schienen bei x=1,2,3; Fackel gleich an der ersten Schiene (x=1, y=3), danach liegt Licht in Reichweite
			if (torchesLeft < 4) {
				helper.assertBlockPresent(Blocks.WALL_TORCH, expected);
			} else {
				helper.assertBlockNotPresent(Blocks.WALL_TORCH, expected);
			}
			helper.assertBlockNotPresent(Blocks.WALL_TORCH, other);
			check(helper, count(robot.getInventories().supply(), Items.TORCH) == torchesLeft, "Fackeln übrig " + count(robot.getInventories().supply(), Items.TORCH));
		});
	}

	/** Liegt im eigenen Tunnel schon eine Fackel in Reichweite (z. B. von einem frueheren Start), setzt der Roboter keine weitere. */
	@GameTest(maxTicks = 400)
	public void noDuplicateTorchWhenOneIsNear(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 2);
		stone(helper);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		helper.setBlock(new BlockPos(2, 3, 5), Blocks.WALL_TORCH.defaultBlockState()
				.setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.NORTH));
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8), new ItemStack(Items.TORCH, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot.getInventories().supply(), Items.TORCH) == 4, "Fackeln uebrig " + count(robot.getInventories().supply(), Items.TORCH));
		});
	}

	/** Im schmalen Tunnel liegt die Fackel im Feld ueber dem Roboter: Das mitwandernde eigene Licht darf sie weder verhindern noch ueberschreiben. */
	@GameTest(maxTicks = 400)
	public void torchIsPlacedAndKeptWithOwnLight(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 2);
		stone(helper);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8), new ItemStack(Items.TORCH, 4));
		check(helper, current.lightLevel > 0, "Eigenes Licht muss an sein");
		// Zusaetzlich liegen Lichtbloecke voll hell (15) im freien Tunnel, wie das eigene Licht des Roboters.
		fill(helper, 1, 2, 4, 5, 3, 4, Blocks.AIR);
		helper.setBlock(new BlockPos(4, 3, 4), Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 15));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			int torches = 0;
			for (int x = 0; x < 6; x++) {
				for (int z = 3; z <= 5; z++) {
					if (helper.getBlockState(new BlockPos(x, 3, z)).is(Blocks.WALL_TORCH)) {
						torches++;
					}
				}
			}
			check(helper, torches == 1, "Fackeln im Tunnel: " + torches);
			check(helper, count(robot.getInventories().supply(), Items.TORCH) == 3, "Fackeln uebrig " + count(robot.getInventories().supply(), Items.TORCH));
		});
	}

	/** Der Fackelabstand folgt aus den Lichtwerten: schmal 22, Breite 3 etwa 18, breite Tunnel (beide Waende) enger, nie unter 4. */
	@GameTest
	public void torchSpacingFollowsLightValues(GameTestHelper helper) {
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(1, 2) == 22, "Breite 1: " + de.bohrroboter.logic.TorchPlanner.spacing(1, 2));
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(3, 2) == 18, "Breite 3: " + de.bohrroboter.logic.TorchPlanner.spacing(3, 2));
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(9, 8) == 4, "Mindestabstand: " + de.bohrroboter.logic.TorchPlanner.spacing(9, 8));
		helper.succeed();
	}

	/** Ohne Schienen (Schalter aus) werden trotzdem Fackeln gesetzt. */
	@GameTest(maxTicks = 400)
	public void torchesWithoutRails(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 2);
		stone(helper);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.TORCH, 4));
		robot.getController().toggleRails();
		check(helper, !robot.getController().getSettings().rails, "Schienen muessen aus sein");
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot.getInventories().supply(), Items.TORCH) < 4, "Keine Fackel gesetzt");
			for (int x = 0; x < 6; x++) {
				check(helper, !helper.getBlockState(new BlockPos(x, 2, 4)).is(Blocks.RAIL), "Schiene bei x=" + x);
			}
		});
	}

	/** Eine Fackel hinter einer Felswand (anderer Tunnel in gleicher Flucht) zaehlt nicht. */
	@GameTest(maxTicks = 400)
	public void torchBehindRockWallDoesNotCount(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 2);
		stone(helper);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		helper.setBlock(new BlockPos(7, 3, 5), Blocks.WALL_TORCH.defaultBlockState()
				.setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.NORTH));
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8), new ItemStack(Items.TORCH, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot.getInventories().supply(), Items.TORCH) == 3, "Fackeln uebrig " + count(robot.getInventories().supply(), Items.TORCH));
		});
	}

	/** Breite Tunnel bekommen an beiden Waenden eine Fackel, schmale nur an der gewaehlten Seite. */
	@GameTest(maxTicks = 400)
	public void wideTunnelGetsTorchesOnBothWalls(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 2);
		fill(helper, 0, 0, 0, 7, 7, 8, Blocks.STONE); // Waende bei z=0 und z=8
		fill(helper, 1, 2, 1, 2, 4, 7, Blocks.AIR);
		fill(helper, 6, 2, 1, 6, 4, 7, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8), new ItemStack(Items.TORCH, 4));
		robot.getController().setSize(7, 3);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot.getInventories().supply(), Items.TORCH) == 2, "Fackeln uebrig " + count(robot.getInventories().supply(), Items.TORCH));
			boolean right = false;
			boolean left = false;
			for (int x = 0; x < 6; x++) {
				right |= helper.getBlockState(new BlockPos(x, 3, 7)).is(Blocks.WALL_TORCH);
				left |= helper.getBlockState(new BlockPos(x, 3, 1)).is(Blocks.WALL_TORCH);
			}
			check(helper, right && left, "Fackeln rechts " + right + ", links " + left);
		});
	}

	/** Der Fackelabstand folgt den Lichtwerten: schmal weit, breit enger, nie unter 4. */
	@GameTest
	public void torchSpacingFollowsLightMath(GameTestHelper helper) {
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(1, 2) == 22, "Breite 1: " + de.bohrroboter.logic.TorchPlanner.spacing(1, 2));
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(3, 2) == 18, "Breite 3: " + de.bohrroboter.logic.TorchPlanner.spacing(3, 2));
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(7, 2) < de.bohrroboter.logic.TorchPlanner.spacing(3, 2), "breit nicht enger");
		check(helper, de.bohrroboter.logic.TorchPlanner.spacing(15, 8) >= 4, "Mindestabstand");
		helper.succeed();
	}

	/** Sind Schienen an und schon verlegt, aber keine mehr da, stoppt der Roboter, statt eine Luecke zu lassen. */
	@GameTest(maxTicks = 400)
	public void stopsWhenRailsRunOut(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 2));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_RAILS);
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(1, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(2, 2, 4));
			helper.assertBlockNotPresent(Blocks.RAIL, new BlockPos(3, 2, 4));
		});
	}

	/** Ohne Schienen in der Kiste von Anfang an bohrt er trotz eingeschaltetem Schalter einfach weiter. */
	@GameTest(maxTicks = 400)
	public void drillsOnWhenNeverHadRails(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> expectStopped(helper, robot, StopReason.UNBREAKABLE));
	}

	/** Vorhandene Schienen im Tunnel bleiben liegen: nicht abgebaut, nicht doppelt verlegt. */
	@GameTest(maxTicks = 400)
	public void existingRailsStayUntouched(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		for (int x = 3; x <= 5; x++) {
			helper.setBlock(new BlockPos(x, 2, 4), Blocks.RAIL);
		}
		fill(helper, 6, 2, 3, 6, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int x = 3; x <= 5; x++) {
				helper.assertBlockPresent(Blocks.RAIL, new BlockPos(x, 2, 4));
			}
			check(helper, count(robot.getInventories().yield(), Items.RAIL) == 0, "Schienen wurden abgebaut");
		});
	}

	/** Rueckwaerts (auch mit Bohrer an) wird nichts abgebaut: Die Schiene hinten bleibt, der Roboter bleibt stehen. */
	@GameTest(maxTicks = 100)
	public void backwardNeverMines(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		helper.setBlock(new BlockPos(0, 2, 4), Blocks.RAIL);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8));
		robot.getController().move(true);
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.PATH_BLOCKED);
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(0, 2, 4));
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(0, 3, 4));
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(0, 2, 3));
		});
	}

	/**
	 * Nach dem Abbiegen bilden die Schienen eine Kurve (Vanilla-Verbindungslogik); an der Kurve liegt keine
	 * Antriebsschiene, sie kommt auf das naechste gerade Feld.
	 */
	@GameTest(maxTicks = 600)
	public void curveAfterTurnAndPoweredRailMovesOn(GameTestHelper helper) {
		config(1, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 2, 2, 8, 4, 4, 8, Blocks.BEDROCK); // Ende in der neuen Richtung (Sueden)
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.RAIL, 16),
				new ItemStack(Items.POWERED_RAIL, 8), new ItemStack(Items.REDSTONE_BLOCK, 8));
		double holdStartX = robot.getX();
		helper.onEachTick(() -> {
			// Taste halten, bis ein Block geschafft ist, dann loslassen (manuell wirkt nur gehalten)
			if (Math.abs(robot.getX() - holdStartX) < 1.0 - 1e-6) {
				robot.getController().move(false);
			}
		});
		helper.runAfterDelay(30, () -> {
			robot.getController().requestTurn(RobotSettings.Turn.RIGHT);
			robot.getController().start(); // Abbiegen und weiter nach Sueden
			helper.succeedWhen(() -> {
				expectStopped(helper, robot, StopReason.UNBREAKABLE);
				check(helper, robot.getFacing() == Direction.SOUTH, "Blickrichtung " + robot.getFacing());
				BlockPos corner = new BlockPos(3, 2, 4);
				check(helper, helper.getBlockState(corner).is(Blocks.RAIL), "Kurvenfeld ist keine normale Schiene: " + helper.getBlockState(corner));
				RailShape cornerShape = shape(helper, corner);
				check(helper, cornerShape == RailShape.SOUTH_WEST, "Kurvenform " + cornerShape);
				helper.assertBlockPresent(Blocks.POWERED_RAIL, new BlockPos(3, 2, 5)); // naechstes gerades Feld
				check(helper, shape(helper, new BlockPos(3, 2, 5)) == RailShape.NORTH_SOUTH, "Form hinter der Kurve " + shape(helper, new BlockPos(3, 2, 5)));
			});
		});
	}

	/** Beim Fahren durch einen fertigen Tunnel mit Schienen werden vorhandene Schienen nicht doppelt gesetzt. */
	@GameTest(maxTicks = 200)
	public void existingRailsAreKept(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		fill(helper, 3, 2, 3, 4, 4, 5, Blocks.AIR);
		helper.setBlock(new BlockPos(1, 2, 4), Blocks.RAIL);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 4));
		robot.getController().toggleMode(); // nur fahren
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.PATH_BLOCKED);
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(1, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(2, 2, 4));
			check(helper, count(robot.getInventories().supply(), Items.RAIL) == 3, "Schienen übrig " + count(robot.getInventories().supply(), Items.RAIL));
		});
	}

	private static void walls(GameTestHelper helper) {
		fill(helper, 6, 0, 1, 7, 7, 7, Blocks.BEDROCK); // Ende nach wenigen Lagen
	}

	/** Schotter: Mit Kies in der Versorgungskiste liegt unter jeder Schiene Kies, der alte Boden wandert in die Ertragskiste. */
	@GameTest(maxTicks = 400)
	public void gravelBedUnderRails(GameTestHelper helper) {
		config(1000, "REDSTONE_BLOCK", 0);
		stone(helper);
		walls(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.RAIL, 16), new ItemStack(Items.GRAVEL, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int x = 1; x <= 3; x++) {
				check(helper, helper.getBlockState(new BlockPos(x, 2, 4)).is(Blocks.RAIL), "Keine Schiene bei x=" + x);
				helper.assertBlockPresent(Blocks.GRAVEL, new BlockPos(x, 1, 4));
			}
			check(helper, count(robot.getInventories().supply(), Items.GRAVEL) == 16 - 3 - gravelUsedBeyond(helper), "Kies nicht verbraucht");
		});
	}

	private static int gravelUsedBeyond(GameTestHelper helper) {
		int n = 0;
		for (int x = 4; x <= 5; x++) {
			if (helper.getBlockState(new BlockPos(x, 1, 4)).is(Blocks.GRAVEL)) {
				n++;
			}
		}
		return n;
	}

	/** Ohne Kies in der Versorgungskiste bleibt der Boden unveraendert. */
	@GameTest(maxTicks = 400)
	public void noGravelWithoutGravelItem(GameTestHelper helper) {
		config(1000, "REDSTONE_BLOCK", 0);
		stone(helper);
		walls(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.RAIL, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, helper.getBlockState(new BlockPos(2, 2, 4)).is(Blocks.RAIL), "Keine Schiene");
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(2, 1, 4));
		});
	}

	/** Unter einer Antriebsschiene mit Redstone-Block liegt kein Kies. */
	@GameTest(maxTicks = 400)
	public void noGravelUnderPoweredRailWithRedstoneBlock(GameTestHelper helper) {
		config(1, "REDSTONE_BLOCK", 0);
		stone(helper);
		walls(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.POWERED_RAIL, 16),
				new ItemStack(Items.REDSTONE_BLOCK, 16), new ItemStack(Items.GRAVEL, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.POWERED_RAIL, new BlockPos(1, 2, 4));
			helper.assertBlockPresent(Blocks.REDSTONE_BLOCK, new BlockPos(1, 1, 4));
			check(helper, count(robot.getInventories().supply(), Items.GRAVEL) == 16, "Kies unter Redstone-Block verbraucht");
		});
	}

	/** Zwei Gleise bei Breite 5: je eins links und rechts der Mitte, die Mitte bleibt frei (ein Block Abstand). */
	@GameTest(maxTicks = 600)
	public void twoTracksAtWidthFive(GameTestHelper helper) {
		config(1000, "REDSTONE_BLOCK", 0);
		stone(helper);
		walls(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.RAIL, 32));
		var c = robot.getController();
		c.setSize(5, 3);
		c.toggleTracks();
		check(helper, c.getSettings().tracks() == 2, "Zwei Gleise nicht aktiv");
		c.start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int x = 3; x <= 3; x++) { // das Heck hat bis x=3 verlassen, die Felder davor lagen noch im Startbereich
				helper.assertBlockPresent(Blocks.RAIL, new BlockPos(x, 2, 3));
				helper.assertBlockPresent(Blocks.RAIL, new BlockPos(x, 2, 5));
				helper.assertBlockNotPresent(Blocks.RAIL, new BlockPos(x, 2, 4));
				helper.assertBlockNotPresent(Blocks.RAIL, new BlockPos(x, 2, 2));
				helper.assertBlockNotPresent(Blocks.RAIL, new BlockPos(x, 2, 6));
			}
		});
	}

	/** Bei Breite 3 gibt es immer nur ein Gleis in der Mitte, auch wenn zwei gewaehlt sind. */
	@GameTest(maxTicks = 20)
	public void twoTracksNeedWidthFive(GameTestHelper helper) {
		config(1000, "REDSTONE_BLOCK", 0);
		stone(helper);
		DrillRobotEntity robot = robot(helper);
		var c = robot.getController();
		c.setSize(3, 3);
		c.toggleTracks();
		check(helper, c.getSettings().twoTracks && c.getSettings().tracks() == 1, "Bei Breite 3 muss es ein Gleis bleiben");
		c.setSize(5, 3);
		check(helper, c.getSettings().tracks() == 2, "Bei Breite 5 muss die Wahl wirken");
		helper.succeed();
	}

	/** Prellbock: Hinter der ersten Schiene steht ein normaler Block aus der Versorgungskiste (nie Glas, nie Umgebung/Ertrag). */
	@GameTest(maxTicks = 300)
	public void bumperBehindFirstRail(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		helper.setBlock(new BlockPos(0, 2, 4), Blocks.AIR); // Platz hinter dem Startfeld
		fill(helper, 5, 2, 3, 5, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8),
				new ItemStack(Items.GLASS, 4), new ItemStack(Items.COBBLESTONE, 4));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(0, 2, 4));
			helper.assertBlockPresent(Blocks.RAIL, new BlockPos(1, 2, 4));
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) == 3, "Prellbock kostet genau einen Block aus der Kiste");
			check(helper, count(robot.getInventories().supply(), Items.GLASS) == 4, "Glas darf kein Prellbock sein");
		});
	}

	/** Ohne Baublock in der Versorgungskiste gibt es keinen Prellbock (kein Stopp, der Block aus dem Ertrag zaehlt nicht). */
	@GameTest(maxTicks = 300)
	public void noBumperWithoutBuildingBlock(GameTestHelper helper) {
		config(34, "REDSTONE_BLOCK", 0);
		stone(helper);
		helper.setBlock(new BlockPos(0, 2, 4), Blocks.AIR);
		fill(helper, 5, 2, 3, 5, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			TestSupport.assertAirOrLight(helper, new BlockPos(0, 2, 4));
		});
	}
}
