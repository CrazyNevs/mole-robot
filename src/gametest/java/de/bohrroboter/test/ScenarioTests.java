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
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Szenario-Tests für den Release: lange, realistische Abläufe mit Standardwerten für Licht, Fackeln, Schienen,
 * Brücken und Flüssigkeiten (nur Abbau- und Fahrtempo sind beschleunigt). Sie sollen Wechselwirkungen aufdecken,
 * die einzelne Funktionstests nicht sehen (zum Beispiel das eigene Licht des Roboters gegen die Fackelsuche).
 *
 * Aufbau: Roboter bei x=1/2, y=2, z=4 nach Osten, Querschnitt 3x3 (z 3..5, y 2..4), Boden y=1.
 * Die Tests sind länger als die 8x8x8-Standardstruktur und halten deshalb Abstand zu anderen Tests.
 */
public class ScenarioTests {
	/** Leere Teststruktur 50x8x9, damit lange Tunnel nicht in andere Tests hineinragen. */
	private static final String LONG = "bohrroboter-test:long_empty";
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Realistische Werte (Licht 12, Fackeln, Intervalle wie Standard), nur schneller bohren und fahren. */
	private static BohrConfig config() {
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

	private static DrillRobotEntity robot(GameTestHelper helper, BohrConfig config, ItemStack... supply) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setFuelTicks(1_000_000, 1_000_000);
		robot.getController().setConfigOverride(config);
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

	private static int world(GameTestHelper helper, int x1, int x2, int y1, int y2, int z1, int z2, Block... blocks) {
		int n = 0;
		for (int x = x1; x <= x2; x++) {
			for (int y = y1; y <= y2; y++) {
				for (int z = z1; z <= z2; z++) {
					for (Block block : blocks) {
						if (helper.getBlockState(new BlockPos(x, y, z)).is(block)) {
							n++;
						}
					}
				}
			}
		}
		return n;
	}

	private static boolean fluid(GameTestHelper helper, BlockPos pos) {
		return !helper.getBlockState(pos).getFluidState().isEmpty();
	}

	private static boolean solid(GameTestHelper helper, BlockPos pos) {
		var state = helper.getBlockState(pos);
		return state.getFluidState().isEmpty() && !state.isAir();
	}

	/**
	 * Ein ganzer Tunnel durch Stein, eine Schlucht (Brücke), einen Lavasee und einen Wassersee, mit Schienen,
	 * Antriebsschienen und Fackeln. Danach muss alles stimmen: lückenlose Gleise mit Unterbau, trockener und
	 * gesicherter Tunnel, Fackeln im Tunnel, und kein Gegenstand wurde vervielfältigt oder ging verloren.
	 */
	@GameTest(maxTicks = 6000, structure = LONG)
	public void fullTunnelWithEverything(GameTestHelper helper) {
		BohrConfig config = config();
		config.poweredRailInterval = 6;
		fill(helper, 0, 0, 0, 25, 7, 8, Blocks.STONE);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR); // Startkammer
		fill(helper, 7, 0, 0, 10, 1, 8, Blocks.AIR); // Schlucht: Boden fehlt über 4 Felder (x 7..10)
		fill(helper, 7, 2, 0, 10, 4, 8, Blocks.AIR);  // und offene Luft darüber
		fill(helper, 14, 2, 3, 16, 4, 5, Blocks.LAVA); // Lavasee im Querschnitt
		fill(helper, 14, 1, 2, 16, 1, 6, Blocks.LAVA);
		fill(helper, 20, 2, 3, 22, 4, 5, Blocks.WATER); // Wassersee im Querschnitt
		fill(helper, 20, 1, 2, 22, 5, 6, Blocks.WATER);
		fill(helper, 25, 0, 0, 25, 7, 8, Blocks.BEDROCK); // Ende
		int rails = 40, powered = 8, redstone = 8, torches = 24, cobble = 64 * 6;
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE),
				new ItemStack(Items.RAIL, rails), new ItemStack(Items.POWERED_RAIL, powered),
				new ItemStack(Items.REDSTONE_BLOCK, redstone), new ItemStack(Items.TORCH, torches),
				new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64),
				new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE,
					"Grund " + robot.getController().getStopReason());
			double relX = robot.getX() - helper.absolutePos(BASE).getX() + BASE.getX();
			check(helper, relX > 22, "Roboter kam nur bis x=" + relX);

			// Tunnel trocken: im ganzen Querschnitt und in der Hülle keine Flüssigkeit
			for (int x = 3; x <= 23; x++) {
				for (int y = 1; y <= 5; y++) {
					for (int z = 2; z <= 6; z++) {
						check(helper, !fluid(helper, new BlockPos(x, y, z)), "Flüssigkeit bei " + x + "," + y + "," + z);
					}
				}
			}
			// Gesicherter Tunnel: Boden und beide Wände sind durchgehend fest (auch über Schlucht und Seen)
			for (int x = 3; x <= 23; x++) {
				check(helper, solid(helper, new BlockPos(x, 1, 4)), "Boden fehlt bei x=" + x);
				int wallTop = (x >= 7 && x <= 10) ? 2 : 3; // über der Schlucht baut die Brücke nur die eingestellte Wandhöhe (1)
				for (int y = 2; y <= wallTop; y++) {
					check(helper, solid(helper, new BlockPos(x, y, 2)), "Wand links fehlt x=" + x + " y=" + y);
					check(helper, solid(helper, new BlockPos(x, y, 6)), "Wand rechts fehlt x=" + x + " y=" + y);
				}
			}
			// Gleise lückenlos vom Start bis zum Heck, jede Schiene mit festem Unterbau
			int tail = (int) Math.floor(relX) - 2;
			int railCount = 0;
			int poweredCount = 0;
			for (int x = 1; x <= tail; x++) {
				BlockPos pos = new BlockPos(x, 2, 4);
				boolean plain = helper.getBlockState(pos).is(Blocks.RAIL);
				boolean pwr = helper.getBlockState(pos).is(Blocks.POWERED_RAIL);
				check(helper, plain || pwr, "Schiene fehlt bei x=" + x + ": " + helper.getBlockState(pos));
				check(helper, solid(helper, pos.below()), "Schiene ohne Unterbau bei x=" + x);
				railCount += plain ? 1 : 0;
				poweredCount += pwr ? 1 : 0;
			}
			check(helper, poweredCount >= 3, "zu wenige Antriebsschienen: " + poweredCount);
			// Fackeln: im Tunnel vorhanden, keine in Flüssigkeit, Licht an jeder Stelle des Gleises mindestens 1
			assertTorchCoverage(helper, tail);
			// Nichts vervielfältigt oder verloren: verbaut + übrig = Anfangsbestand
			int usedRails = world(helper, 0, 24, 0, 6, 0, 8, Blocks.RAIL);
			int usedPowered = world(helper, 0, 24, 0, 6, 0, 8, Blocks.POWERED_RAIL);
			check(helper, usedRails + count(robot.getInventories().supply(), Items.RAIL) == rails,
					"Schienen: verbaut " + usedRails + ", übrig " + count(robot.getInventories().supply(), Items.RAIL));
			check(helper, usedPowered + count(robot.getInventories().supply(), Items.POWERED_RAIL) == powered,
					"Antriebsschienen: verbaut " + usedPowered + ", übrig " + count(robot.getInventories().supply(), Items.POWERED_RAIL));
			int usedTorches = world(helper, 0, 24, 0, 7, 0, 8, Blocks.WALL_TORCH, Blocks.TORCH);
			check(helper, usedTorches + count(robot.getInventories().supply(), Items.TORCH) == torches,
					"Fackeln: verbaut " + usedTorches + ", übrig " + count(robot.getInventories().supply(), Items.TORCH));
			int usedRedstone = world(helper, 0, 24, 0, 7, 0, 8, Blocks.REDSTONE_BLOCK);
			check(helper, usedRedstone + count(robot.getInventories().supply(), Items.REDSTONE_BLOCK) == redstone,
					"Redstone-Blöcke: verbaut " + usedRedstone + ", übrig " + count(robot.getInventories().supply(), Items.REDSTONE_BLOCK));
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) < cobble, "Brücke und Dichtung ohne Bruchstein?");
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) > 0, "Bruchstein verbraucht, Test zu knapp");
		});
	}

	/**
	 * Fackeln trotz eigenem Licht: Mit Standard-Licht (Roboter leuchtet) müssen auf einer langen Strecke dennoch
	 * Fackeln gesetzt werden, damit der Tunnel nach dem Abholen des Roboters nicht dunkel bleibt.
	 */
	@GameTest(maxTicks = 3000, structure = LONG)
	public void torchesAreSetDespiteOwnLight(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 0, 29, 7, 8, Blocks.STONE);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 29, 0, 0, 29, 7, 8, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE),
				new ItemStack(Items.RAIL, 32), new ItemStack(Items.TORCH, 16));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			assertTorchCoverage(helper, 26);
		});
	}

	/**
	 * Jede Gleisstelle von x=1 bis {@code last} liegt höchstens den halben Fackelabstand (laut Planer) von einer Fackel
	 * entfernt, also nirgends im Dunkeln. Das ist die Eigenschaft, die für Spieler zählt.
	 */
	private static void assertTorchCoverage(GameTestHelper helper, int last) {
		java.util.List<Integer> xs = new java.util.ArrayList<>();
		StringBuilder where = new StringBuilder();
		for (int x = 0; x <= 29; x++) {
			for (int y = 1; y <= 6; y++) {
				for (int z = 1; z <= 7; z++) {
					if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.WALL_TORCH)) {
						xs.add(x);
						where.append(' ').append(x).append(',').append(y).append(',').append(z);
					}
				}
			}
		}
		int maxDist = de.bohrroboter.logic.TorchPlanner.spacing(3, 2) / 2;
		for (int x = 1; x <= last; x++) {
			int cx = x;
			boolean lit = xs.stream().anyMatch(t -> Math.abs(t - cx) <= maxDist);
			check(helper, lit, "Gleis bei x=" + x + " im Dunkeln, Fackeln bei" + where);
		}
	}

	/**
	 * Roboter anhalten, einsammeln und woanders wieder aufstellen: Inhalt und Einstellungen bleiben, nichts wird
	 * verdoppelt, und er arbeitet nach dem Start weiter.
	 */
	@GameTest(maxTicks = 1500, structure = LONG)
	public void pickUpMidTunnelAndContinue(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 7, 2, 3, 7, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.RAIL, 8));
		robot.getController().start();
		boolean[] picked = {false};
		DrillRobotEntity[] current = {robot};
		int[] cobbleBefore = {-1};
		helper.onEachTick(() -> {
			DrillRobotEntity r = current[0];
			if (!picked[0] && r.getX() - helper.absolutePos(BASE).getX() > 2.5) {
				r.getController().stop();
			}
			if (!picked[0] && r.getController().getState() == RobotState.OFF && r.getX() - helper.absolutePos(BASE).getX() > 2.5) {
				picked[0] = true;
				cobbleBefore[0] = count(r.getInventories().yield(), Items.COBBLESTONE);
				BlockPos base = BlockPos.containing(r.getX() - 1.0, r.getY(), r.getZ());
				ItemStack item = r.removeAsItem();
				check(helper, r.getInventories().isEmpty(), "Kisten nach dem Einsammeln nicht leer (Duplikationsgefahr)");
				DrillRobotEntity again = DrillRobotItem.place(helper.getLevel(), base, Direction.EAST, item);
				check(helper, again != null, "Wieder-Setzen scheiterte");
				again.getController().setFuelTicks(1_000_000, 1_000_000);
				again.getController().setConfigOverride(config);
				current[0] = again;
				again.getController().start();
			}
		});
		helper.succeedWhen(() -> {
			check(helper, picked[0], "wurde nie eingesammelt");
			DrillRobotEntity r = current[0];
			check(helper, r.getController().getState() == RobotState.STOPPED && r.getController().getStopReason() == StopReason.UNBREAKABLE,
					"Zustand " + r.getController().getState() + " / " + r.getController().getStopReason());
			check(helper, count(r.getInventories().yield(), Items.COBBLESTONE) > cobbleBefore[0],
					"Ertrag nach Fortsetzen nicht gewachsen: " + count(r.getInventories().yield(), Items.COBBLESTONE));
			check(helper, count(r.getInventories().supply(), Items.IRON_PICKAXE) == 1, "Spitzhacke nach dem Umsetzen weg oder doppelt");
		});
	}

	/**
	 * Volle Ertragskiste: Der Roboter stoppt, schluckt nichts weg und vernichtet nichts. Nach dem Leeren (wie ein
	 * Trichter es täte) arbeitet er selbständig weiter. Filter aktiv: Aussortiertes füllt die Kiste nicht.
	 */
	@GameTest(maxTicks = 1500, structure = LONG)
	public void fullYieldStopsLosesNothingAndResumes(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 7, 2, 3, 7, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		var yield = robot.getInventories().yield();
		Item[] filler = {Items.DIRT, Items.SAND, Items.GRAVEL, Items.CLAY_BALL, Items.BRICK, Items.STICK, Items.BOWL, Items.STRING,
				Items.FEATHER, Items.BONE, Items.FLINT, Items.PAPER, Items.SUGAR, Items.EGG, Items.SNOWBALL, Items.LEATHER,
				Items.COAL, Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.DIAMOND, Items.EMERALD, Items.LAPIS_LAZULI,
				Items.REDSTONE, Items.QUARTZ, Items.AMETHYST_SHARD, Items.SLIME_BALL, Items.GUNPOWDER, Items.GLOWSTONE_DUST,
				Items.BLAZE_ROD, Items.ENDER_PEARL, Items.NETHER_BRICK, Items.PRISMARINE_SHARD, Items.INK_SAC, Items.WHEAT,
				Items.SEAGRASS, Items.KELP, Items.CACTUS, Items.VINE, Items.LILY_PAD, Items.OAK_LOG, Items.BIRCH_LOG,
				Items.SPRUCE_LOG, Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.GRANITE, Items.DIORITE, Items.ANDESITE,
				Items.TUFF, Items.CALCITE, Items.NETHERRACK, Items.END_STONE, Items.OBSIDIAN};
		for (int i = 0; i < filler.length && i < yield.getContainerSize(); i++) {
			yield.setItem(i, new ItemStack(filler[i], 1));
		}
		yield.setItem(53, new ItemStack(Items.COBBLESTONE, 63)); // ein Bruchstein passt noch, dann ist voll
		robot.getController().start();
		boolean[] emptied = {false};
		helper.onEachTick(() -> {
			if (!emptied[0] && robot.getController().getState() == RobotState.STOPPED
					&& robot.getController().getStopReason() == StopReason.YIELD_FULL) {
				// nichts darf auf den Boden gefallen oder verschwunden sein
				check(helper, count(yield, Items.COBBLESTONE) == 64, "Bruchstein in der Kiste: " + count(yield, Items.COBBLESTONE));
				check(helper, helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
						new net.minecraft.world.phys.AABB(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(0, 0, 0))), net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(8, 8, 8))))).isEmpty(),
						"Drops liegen auf dem Boden statt in der Kiste");
				emptied[0] = true;
				yield.clearContent(); // wie ein Trichter, der die Kiste leert
			}
		});
		helper.succeedWhen(() -> {
			check(helper, emptied[0], "Kiste wurde nie voll");
			check(helper, robot.getController().getState() == RobotState.STOPPED
					&& robot.getController().getStopReason() == StopReason.UNBREAKABLE,
					"Zustand " + robot.getController().getState() + " / " + robot.getController().getStopReason());
			check(helper, count(yield, Items.COBBLESTONE) > 10, "Nach dem Leeren nicht weitergebohrt");
		});
	}

	/**
	 * Wasser läuft hinter dem Roboter in den Tunnel nach (Quelle in der Startkammer, wie im Screenshot der Rückmeldung):
	 * Der Roboter dichtet nicht ab und meldet „Wassereinbruch“ statt „Nachrieseln endet nicht“.
	 */
	@GameTest(maxTicks = 1500, structure = LONG)
	public void flowingWaterReportsWaterIngress(GameTestHelper helper) {
		inflowTest(helper, Blocks.WATER, StopReason.WATER_INFLOW);
	}

	/** Dasselbe mit Lava (fließt langsamer, daher längere Wartezeit). */
	@GameTest(maxTicks = 2400, structure = LONG)
	public void flowingLavaReportsLavaIngress(GameTestHelper helper) {
		inflowTest(helper, Blocks.LAVA, StopReason.LAVA_INFLOW);
	}

	private static void inflowTest(GameTestHelper helper, Block fluid, StopReason expected) {
		BohrConfig config = config();
		config.settleTicks = 60; // nach dem Abbau lange warten: die Flüssigkeit erreicht die frische Lage, bevor der Roboter weiterfährt
		fill(helper, 0, 0, 0, 29, 7, 8, Blocks.STONE);
		fill(helper, 29, 0, 0, 29, 7, 8, Blocks.BEDROCK); // Ende
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR); // Startkammer
		helper.setBlock(new BlockPos(2, 2, 4), fluid); // Quelle in der Kammer neben der ersten Lage
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE),
				new ItemStack(Items.COBBLESTONE, 64));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, robot.getController().getStopReason() == expected, "Grund " + robot.getController().getStopReason());
		});
	}

	/**
	 * Eishöhle: Schnee auf Stein, Schneeblöcke, Pulverschnee, Eis und Packeis im Weg. Die Spitzhacke baut alles ab
	 * (Schnee ohne Drop), der Roboter meldet kein „Spitzhacke zu schwach“.
	 */
	@GameTest(maxTicks = 1500, structure = LONG)
	public void iceCaveWithSnowIsMined(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 0, 29, 7, 8, Blocks.STONE);
		fill(helper, 29, 0, 0, 29, 7, 8, Blocks.BEDROCK);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 4, 2, 3, 4, 2, 5, Blocks.SNOW_BLOCK);
		fill(helper, 6, 2, 3, 6, 3, 5, Blocks.POWDER_SNOW);
		fill(helper, 8, 2, 3, 8, 4, 5, Blocks.ICE);
		fill(helper, 10, 2, 3, 10, 4, 5, Blocks.PACKED_ICE);
		fill(helper, 12, 2, 3, 12, 4, 5, Blocks.AIR);
		fill(helper, 12, 1, 3, 12, 1, 5, Blocks.STONE);
		fill(helper, 12, 2, 3, 12, 2, 5, Blocks.SNOW); // Schneedecke auf dem Stein
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE),
				new ItemStack(Items.COBBLESTONE, 64));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE,
					"Grund " + robot.getController().getStopReason());
			double relX = robot.getX() - helper.absolutePos(BASE).getX() + BASE.getX();
			check(helper, relX > 25, "Roboter kam nur bis x=" + relX);
		});
	}

	/**
	 * Fackeln auf Brücken: Über einer Schlucht fehlt die Wand zum Anhängen. Die Fackel steht dann oben auf der
	 * niedrigen Brückenwand, sparsam im Planabstand (nicht auf jedem Feld).
	 */
	@GameTest(maxTicks = 3000, structure = LONG)
	public void torchesStandOnBridgeWalls(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 0, 29, 7, 8, Blocks.STONE);
		fill(helper, 29, 0, 0, 29, 7, 8, Blocks.BEDROCK);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 5, 0, 0, 24, 7, 8, Blocks.AIR); // lange Schlucht, kein Boden, keine Wände
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE),
				new ItemStack(Items.TORCH, 40), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64),
				new ItemStack(Items.COBBLESTONE, 64));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, robot.getController().getStopReason() == StopReason.UNBREAKABLE, "Grund " + robot.getController().getStopReason());
			int standing = world(helper, 5, 24, 3, 3, 1, 7, Blocks.TORCH);
			check(helper, standing >= 1, "Auf der Brücke stehen nur " + standing + " Fackeln");
			check(helper, standing <= 10, "Zu viele Fackeln auf der Brücke: " + standing);
			for (int x = 5; x <= 24; x++) {
				boolean lit = false;
				for (int dx = -17; dx <= 17 && !lit; dx++) {
					lit = world(helper, x + dx, x + dx, 3, 3, 1, 7, Blocks.TORCH) > 0;
				}
				check(helper, lit, "Brücke ohne Fackel im Planabstand bei x=" + x);
			}
		});
	}

	/**
	 * Wasserfall direkt vor der Bohrfront: fließendes Wasser wird nicht zugemauert, der Roboter bleibt davor stehen und
	 * meldet „Wassereinbruch“, ohne Baublöcke zu verbrauchen.
	 */
	@GameTest(maxTicks = 600, structure = LONG)
	public void waterfallAheadReportsWaterIngressWithoutWalling(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 0, 29, 7, 8, Blocks.STONE);
		fill(helper, 29, 0, 0, 29, 7, 8, Blocks.BEDROCK);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		fill(helper, 8, 2, 4, 8, 6, 4, Blocks.AIR); // Schacht von oben
		helper.setBlock(new BlockPos(8, 7, 4), Blocks.AIR);
		helper.setBlock(new BlockPos(8, 6, 4), Blocks.WATER); // Quelle oben, das Wasser fällt durch den Schacht in den Tunnelquerschnitt
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE),
				new ItemStack(Items.COBBLESTONE, 64));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, robot.getController().getStopReason() == StopReason.WATER_INFLOW, "Grund " + robot.getController().getStopReason());
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) == 64, "Es wurde zugemauert: " + count(robot.getInventories().supply(), Items.COBBLESTONE));
			double relX = robot.getX() - helper.absolutePos(BASE).getX() + BASE.getX();
			check(helper, relX < 8, "Roboter fuhr in den Wasserfall: x=" + relX);
		});
	}

	/**
	 * Chat-Meldung bei Stopp: Name des Roboters, Grund und Position, einmal je Stopp; mit Einstellung "aus" kommt nichts.
	 */
	@GameTest(maxTicks = 400, structure = LONG)
	public void stopIsReportedInChatOnce(GameTestHelper helper) {
		BohrConfig config = config();
		fill(helper, 0, 0, 0, 29, 7, 8, Blocks.STONE);
		fill(helper, 1, 2, 3, 2, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE)); // keine Schienen, Stein: bohrt bis zum Ende des Bauwerks
		java.util.List<String> messages = new java.util.ArrayList<>();
		robot.getController().setChatSinkForTest(c -> messages.add(c.getString()));
		robot.getController().setFuelTicks(0, 1000); // kein Brennstoff: Stopp
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
			check(helper, messages.size() == 1, "Meldungen: " + messages);
			String m = messages.getFirst();
			check(helper, m.startsWith(robot.getLabel().getString() + ": "), "Text " + m);
			check(helper, m.contains(Component.translatable(StopReason.NO_FUEL.translationKey()).getString()), "Grund fehlt: " + m);
		});
	}
}
