package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.RobotSettings;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.registry.ModEntities;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Tests fuer Phase 5: Querschnitt-Presets, Modus, Richtung, Abbiegen, Einzelschritt, Ueberspringen.
 *
 * Aufbau wie in {@link DrillTests}: Roboter bei x=1/2 (y=2, z=4) nach Osten, massiver Stein x=0..7, y=0..7, z=1..7.
 */
public class SettingsTests {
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
		config.driveOnlyTicksPerBlock = 2;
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

	private static void solidStone(GameTestHelper helper) {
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
		return robot;
	}

	private static int count(DrillRobotEntity robot, Item item) {
		int total = 0;
		for (ItemStack stack : robot.getInventories().yield().getItems()) {
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void expectStopped(GameTestHelper helper, DrillRobotEntity robot, StopReason reason) {
		check(helper, robot.getController().getState() == RobotState.STOPPED, "Zustand " + robot.getController().getState());
		check(helper, robot.getController().getStopReason() == reason, "Grund " + robot.getController().getStopReason() + ", erwartet " + reason);
	}

	private static void selectPreset(DrillRobotEntity robot, String name) {
		String[] p = name.split("x");
		robot.getController().setSize(Integer.parseInt(p[0]), Integer.parseInt(p[1]));
	}

	/** Presets 1x2 und 5x5: Es wird genau der gewaehlte Querschnitt abgebaut. */
	@GameTest(maxTicks = 300)
	public void presetsChangeCrossSection(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 4, 2, 3, 4, 4, 5, Blocks.BEDROCK); // naechste Lage komplett gesperrt
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		selectPreset(robot, "1x2");
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot, Items.COBBLESTONE) == 2, "1x2: " + count(robot, Items.COBBLESTONE) + " Bruchstein statt 2");
			TestSupport.assertAirOrLight(helper, new BlockPos(3, 3, 4));
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 4, 4));
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 2, 3));
		});
	}

	/** Fund (Test PR 20): Breite und Hoehe sind getrennt einstellbar, z. B. 5x3 und 3x5. */
	@GameTest(maxTicks = 400)
	public void fiveByThreeMinesFifteen(GameTestHelper helper) {
		mineExact(helper, 5, 3);
	}

	@GameTest(maxTicks = 400)
	public void threeByFiveMinesFifteen(GameTestHelper helper) {
		mineExact(helper, 3, 5);
	}

	private void mineExact(GameTestHelper helper, int w, int h) {
		fastConfig();
		solidStone(helper);
		fill(helper, 4, 0, 1, 4, 7, 7, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE));
		robot.getController().setSize(w, h);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot, Items.COBBLESTONE) == w * h, w + "x" + h + ": " + count(robot, Items.COBBLESTONE) + " Bruchstein statt " + w * h);
		});
	}

	@GameTest(maxTicks = 400)
	public void fiveByFiveMinesTwentyFive(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 4, 0, 1, 4, 7, 7, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE));
		selectPreset(robot, "5x5");
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, count(robot, Items.COBBLESTONE) == 25, "5x5: " + count(robot, Items.COBBLESTONE) + " Bruchstein statt 25");
		});
	}

	/** Nur fahren: Der Roboter faehrt durch freien Tunnel, baut nichts ab und bleibt vor Stein stehen. */
	@GameTest(maxTicks = 200)
	public void driveOnlyStopsAtWall(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 3, 2, 3, 4, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		double startX = robot.getX();
		robot.getController().toggleMode();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.PATH_BLOCKED);
			check(helper, Math.abs(robot.getX() - (startX + 2.0)) < 1e-6, "Roboter steht bei " + (robot.getX() - startX));
			check(helper, count(robot, Items.COBBLESTONE) == 0, "Es wurde etwas abgebaut");
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(5, 3, 4));
		});
	}

	/** Fahren ohne Bohren ist schneller als Bohrtempo: 4 Bloecke bei 30 Ticks/Block waeren 120 Ticks, es bleiben 90. */
	@GameTest(maxTicks = 90)
	public void driveOnlyIsFasterThanDrilling(GameTestHelper helper) {
		fastConfig();
		BohrConfig config = BohrConfig.get();
		config.driveTicksPerBlock = 30;
		config.driveOnlyTicksPerBlock = 3;
		solidStone(helper);
		fill(helper, 3, 2, 3, 6, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setConfigOverride(config);
		robot.getController().toggleMode();
		robot.getController().start();
		helper.succeedWhen(() -> expectStopped(helper, robot, StopReason.PATH_BLOCKED));
	}

	/** Rueckwaerts: faehrt einen Block zurueck durch freien Tunnel und stoppt vor der Wand. */
	@GameTest(maxTicks = 200)
	public void driveBackwards(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 0, 2, 3, 0, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper);
		double startX = robot.getX();
		robot.getController().toggleMode();
		helper.onEachTick(() -> {
			// Taste halten, bis ein Block geschafft ist, dann loslassen (manuell wirkt nur gehalten)
			if (Math.abs(robot.getX() - startX) < 1.0 - 1e-6) {
				robot.getController().move(true);
			}
		});
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState().isIdle(), "Zustand " + robot.getController().getState());
			check(helper, Math.abs(robot.getX() - (startX - 1.0)) < 1e-6, "Roboter steht bei " + (robot.getX() - startX));
			check(helper, robot.getFacing() == Direction.EAST, "Blickrichtung hat sich geaendert");
		});
	}

	/** Richtungswechsel im laufenden Betrieb: Rueckwaerts-Druck waehrend der Fahrt vorwaerts kehrt um, ohne Stopp. */
	@GameTest(maxTicks = 300)
	public void switchesDirectionWhileRunning(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 0, 2, 3, 6, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper);
		robot.getController().toggleMode();
		robot.getController().start();
		double[] maxX = { robot.getX() };
		helper.runAfterDelay(8, () -> robot.getController().move(true));
		helper.succeedWhen(() -> {
			maxX[0] = Math.max(maxX[0], robot.getX());
			check(helper, robot.getController().getSettings().backward, "Richtung nicht umgeschaltet");
			check(helper, robot.getX() < maxX[0] - 0.9, "Roboter fuhr nicht zurueck");
		});
	}

	/** Bohrkopf/Bohrton nur beim Bohren, Fahrgeraeusch nur beim Fahren ohne Bohren (Modus "Nur fahren" und rueckwaerts). */
	@GameTest(maxTicks = 100)
	public void drillFlagsFollowDrivingMode(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 0, 2, 3, 6, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper);
		robot.getController().toggleMode();
		robot.getController().start();
		boolean[] seenDriveOnly = { false };
		helper.succeedWhen(() -> {
			if (robot.getRobotState() != de.bohrroboter.logic.RobotState.OFF) {
				check(helper, robot.isDriving(), "Motorgeraeusch fehlt");
				if (robot.isDriving()) {
					seenDriveOnly[0] = true;
				}
				check(helper, !robot.isDrilling(), "Bohrkopf dreht im Modus Nur fahren");
			}
			check(helper, seenDriveOnly[0], "Fahrgeraeusch-Flag nie gesetzt");
		});
	}

	/** Glas im Weg geht nicht verloren: Es kommt unversehrt in die Ertragskiste (wie mit Behutsamkeit). */
	@GameTest(maxTicks = 200)
	public void minedGlassComesBackIntact(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.GLASS);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			int glass = 0;
			var yield = robot.getInventories().yield();
			for (int i = 0; i < yield.getContainerSize(); i++) {
				if (yield.getItem(i).is(Items.GLASS)) {
					glass += yield.getItem(i).getCount();
				}
			}
			check(helper, glass == 1, "Glas in der Ertragskiste: " + glass);
		});
	}

	/** Notfall-Rueckzug: Rueckwaerts-Druck waehrend des Bohrens bricht die Lage ab und faehrt sofort zurueck (nichts nach hinten abgebaut). */
	@GameTest(maxTicks = 300)
	public void emergencyReverseWhileMining(GameTestHelper helper) {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 0.05; // langsames Bohren, damit die Lage lange laeuft
		config.driveTicksPerBlock = 2;
		config.driveOnlyTicksPerBlock = 2;
		config.settleTicks = 3;
		solidStone(helper);
		fill(helper, 0, 2, 3, 2, 4, 5, Blocks.AIR); // Platz hinter dem Roboter
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setConfigOverride(config);
		robot.getController().start();
		double startX = robot.getX();
		helper.runAfterDelay(15, () -> {
			check(helper, robot.getController().getState() == RobotState.MINE, "Roboter bohrt noch nicht: " + robot.getController().getState());
			robot.getController().move(true);
			check(helper, robot.getController().getSettings().backward, "Richtung nicht sofort umgeschaltet");
		});
		helper.succeedWhen(() -> {
			check(helper, robot.getX() < startX - 0.4, "Roboter fuhr nicht zurueck: " + (robot.getX() - startX));
			check(helper, robot.getController().getSettings().backward, "Richtung");
		});
	}

	/** Der Bohrkopf trifft ein Lebewesen davor wiederholt (nicht nur einmal), Schaden nach Spitzhacke. */
	@GameTest(maxTicks = 120)
	public void drillHurtsRepeatedly(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 3, 2, 3, 3, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		var golem = helper.spawn(net.minecraft.world.entity.EntityTypes.IRON_GOLEM, new BlockPos(3, 2, 4));
		golem.setNoAi(true);
		robot.getController().start();
		helper.succeedWhen(() -> check(helper, golem.getHealth() <= golem.getMaxHealth() - 8.0F, "Zu wenig Treffer: " + golem.getHealth()));
	}

	/** Einstellungsregeln: Bohren nur vorwaerts, Abbiegen nur vorwaerts, Abbiegen per zweitem Druck zurueckgenommen. */
	@GameTest(maxTicks = 20)
	public void settingsRules(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper);
		var c = robot.getController();
		c.requestTurn(RobotSettings.Turn.LEFT);
		check(helper, c.getSettings().turn == RobotSettings.Turn.LEFT, "Abbiegen nicht vorgemerkt");
		check(helper, robot.getSettings().turn == RobotSettings.Turn.LEFT, "Abbiegen nicht synchronisiert");
		c.requestTurn(RobotSettings.Turn.LEFT);
		check(helper, c.getSettings().turn == RobotSettings.Turn.NONE, "Abbiegen nicht zurueckgenommen");
		c.requestTurn(RobotSettings.Turn.RIGHT);
		c.move(true);
		check(helper, c.getSettings().backward && c.getSettings().mode == RobotSettings.Mode.DRILL, "Rueckwaerts darf den Modus nicht aendern");
		check(helper, c.getSettings().turn == RobotSettings.Turn.NONE, "Rueckwaerts muss das Abbiegen loeschen");
		c.requestTurn(RobotSettings.Turn.RIGHT);
		check(helper, c.getSettings().turn == RobotSettings.Turn.NONE, "Waehrend Rueckwaerts darf kein Abbiegen vorgemerkt werden");
		c.setSize(5, 3);
		check(helper, c.getSettings().width() == 5 && c.getSettings().height() == 3, "5x3 nicht einstellbar");
		c.changeWidth(1000);
		c.changeHeight(1000);
		check(helper, c.getSettings().width() == BohrConfig.get().maxTunnelWidth && c.getSettings().height() == BohrConfig.get().maxTunnelHeight, "Obergrenze");
		c.changeWidth(-1000);
		c.changeHeight(-1000);
		check(helper, c.getSettings().width() == 1 && c.getSettings().height() == RobotSettings.MIN_HEIGHT, "Untergrenze");
		check(helper, RobotSettings.unpack(robot.getSettings().pack()).width() == 1, "Synchronisation");
		helper.succeed();
	}

	/** Abbiegen nach rechts: Der Roboter bohrt die Lage in der neuen Richtung, springt um und bohrt dort weiter. */
	@GameTest(maxTicks = 400)
	public void turnsRightAndKeepsDrilling(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 0, 0, 6, 7, 7, 6, Blocks.BEDROCK); // Ende in der neuen Richtung: Wand aus Grundgestein
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE));
		robot.getController().requestTurn(RobotSettings.Turn.RIGHT);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			check(helper, robot.getFacing() == Direction.SOUTH, "Blickrichtung " + robot.getFacing());
			// Heck auf dem alten Frontblock (2,2,4), Front bei (2,2,5): Mitte bei (2.5, 5.0)
			check(helper, Math.abs(robot.getX() - helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 5.0)).x) < 1e-6
					&& Math.abs(robot.getZ() - helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 5.0)).z) < 1e-6,
					"Position " + robot.position());
			for (int x = 1; x <= 3; x++) {
				for (int y = 2; y <= 4; y++) {
					TestSupport.assertAirOrLight(helper, new BlockPos(x, y, 5));
				}
			}
			check(helper, robot.getSettings().turn == RobotSettings.Turn.NONE, "Vorgemerktes Abbiegen blieb stehen");
		});
	}

	/** Vorwaerts halten, bis ein Block geschafft ist, dann loslassen: Roboter steht, die erste Lage ist abgebaut. */
	@GameTest(maxTicks = 200)
	public void holdForwardOneBlockThenRelease(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		double startX = robot.getX();
		helper.onEachTick(() -> {
			if (Math.abs(robot.getX() - startX) < 1.0 - 1e-6) {
				robot.getController().move(false);
			}
		});
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.OFF, "Zustand " + robot.getController().getState());
			check(helper, robot.getX() - startX >= 1.0 - 1e-6 && robot.getX() - startX < 2.0, "Roboter steht bei " + (robot.getX() - startX));
			check(helper, count(robot, Items.COBBLESTONE) >= 9, "Bruchstein " + count(robot, Items.COBBLESTONE));
		});
	}

	/** Start ist "automatisch", Vorwaerts/Rueckwaerts "manuell": Die Anzeige markiert nur das laufende Start. */
	@GameTest(maxTicks = 300)
	public void manualFlagOnlyForMoveButtons(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		var c = robot.getController();
		c.move(false);
		check(helper, c.getSettings().manual && robot.getSettings().manual, "Manuell nicht markiert");
		helper.runAfterDelay(60, () -> {
			check(helper, c.getState() == RobotState.OFF, "Zustand " + c.getState());
			check(helper, !c.getSettings().manual && !robot.getSettings().manual, "Manuell nach dem Lauf nicht zurueckgesetzt");
			c.start();
			check(helper, !c.getSettings().manual, "Start darf nicht manuell sein");
			c.stop();
			helper.succeed();
		});
	}

	/** Die Abbiege-Vormerkung bleibt bis zum Umsprung bestehen (Taste bleibt markiert) und ist danach weg. */
	@GameTest(maxTicks = 400)
	public void pendingTurnStaysUntilTurned(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 0, 0, 7, 7, 7, 7, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE));
		var c = robot.getController();
		c.requestTurn(RobotSettings.Turn.RIGHT);
		c.start();
		java.util.concurrent.atomic.AtomicBoolean sawPendingWhileTurning = new java.util.concurrent.atomic.AtomicBoolean();
		helper.onEachTick(() -> {
			if (robot.getFacing() == Direction.EAST && robot.getSettings().turn == RobotSettings.Turn.RIGHT && c.getState() == RobotState.MINE) {
				sawPendingWhileTurning.set(true);
			}
		});
		helper.succeedWhen(() -> {
			check(helper, robot.getFacing() == Direction.SOUTH, "noch nicht abgebogen");
			check(helper, robot.getSettings().turn == RobotSettings.Turn.NONE, "Vormerkung nach dem Abbiegen noch da");
			check(helper, sawPendingWhileTurning.get(), "Vormerkung war waehrend des Bohrens nicht sichtbar");
		});
	}

	/** Vorwaerts gehalten (Befehl jeden Tick): mehrere Lagen, nach dem Loslassen bleibt er nach der laufenden Lage stehen. */
	@GameTest(maxTicks = 300)
	public void holdForwardKeepsGoingUntilReleased(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		double startX = robot.getX();
		java.util.concurrent.atomic.AtomicBoolean held = new java.util.concurrent.atomic.AtomicBoolean(true);
		helper.onEachTick(() -> {
			if (held.get()) {
				robot.getController().move(false);
			}
		});
		helper.runAfterDelay(60, () -> held.set(false));
		helper.succeedWhen(() -> {
			check(helper, helper.getTick() > 90, "zu frueh");
			check(helper, robot.getController().getState() == RobotState.OFF, "Zustand " + robot.getController().getState());
			check(helper, robot.getX() - startX >= 3.0, "Nur " + (robot.getX() - startX) + " Bloecke gefahren");
		});
	}

	/** Manuell: Ein kurzer Tipp bohrt keine ganze Lage fertig, nach dem Loslassen ist sofort Schluss (Abbaufortschritt verworfen). */
	@GameTest(maxTicks = 200)
	public void releasingKeyStopsImmediately(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		double startX = robot.getX();
		java.util.concurrent.atomic.AtomicBoolean held = new java.util.concurrent.atomic.AtomicBoolean(true);
		helper.onEachTick(() -> {
			if (held.get()) {
				robot.getController().move(false);
			}
		});
		helper.runAfterDelay(2, () -> held.set(false));
		helper.succeedWhen(() -> {
			check(helper, helper.getTick() > 60, "zu frueh");
			check(helper, robot.getController().getState() == RobotState.OFF, "Zustand " + robot.getController().getState());
			check(helper, Math.abs(robot.getX() - startX) < 1.01, "Roboter ist zu weit gefahren");
			check(helper, count(robot, Items.COBBLESTONE) < 9, "Lage wurde fertig abgebaut: " + count(robot, Items.COBBLESTONE));
		});
	}

	/** Filter "Wertloses aussortieren": Was zum Muster passt, wird beim Abbau vernichtet, der Rest kommt in die Ertragskiste. */
	@GameTest(maxTicks = 300)
	public void filterDiscardsMatchingDrops(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getInventories().filter().setItem(0, new ItemStack(Items.COBBLESTONE));
		robot.getController().toggleFilter();
		check(helper, robot.getSettings().filter, "Schalter nicht gesetzt");
		double startX = robot.getX();
		helper.onEachTick(() -> {
			if (Math.abs(robot.getX() - startX) < 1.0 - 1e-6) {
				robot.getController().move(false);
			}
		});
		helper.succeedWhen(() -> {
			check(helper, robot.getX() - startX >= 1.0 - 1e-6, "Roboter ist nicht gefahren");
			check(helper, count(robot, Items.COBBLESTONE) == 0, "Bruchstein in der Kiste: " + count(robot, Items.COBBLESTONE));
			check(helper, robot.getController().getStopReason() != StopReason.YIELD_FULL, "Kiste voll gemeldet");
		});
	}

	/** Fund (Test PR 15): Rueckwaerts wird auch im Bohrmodus nie abgebaut, der Roboter bleibt vor Fels stehen. */
	@GameTest(maxTicks = 100)
	public void backwardDoesNotDrillInDrillMode(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		double startX = robot.getX();
		robot.getController().move(true);
		helper.succeedWhen(() -> {
			check(helper, robot.getController().getState() == RobotState.STOPPED
					&& robot.getController().getStopReason() == StopReason.PATH_BLOCKED, "Zustand " + robot.getController().getState());
			check(helper, Math.abs(robot.getX() - startX) < 1e-6, "Roboter ist gefahren");
			check(helper, count(robot, Items.COBBLESTONE) == 0, "Es wurde abgebaut");
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(0, 3, 4));
		});
	}

	/** Fund (PR 13): Nach "Nur fahren" und Zurueck auf Bohren muss Start wieder bohren. */
	@GameTest(maxTicks = 300)
	public void drillsAgainAfterDriveOnly(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		var c = robot.getController();
		c.toggleMode();
		c.start();
		helper.runAfterDelay(20, () -> {
			check(helper, c.getState() == RobotState.STOPPED && c.getStopReason() == StopReason.PATH_BLOCKED, "Zustand " + c.getState());
			c.toggleMode();
			c.start();
		});
		helper.succeedWhen(() -> {
			check(helper, helper.getTick() > 30, "zu frueh");
			check(helper, count(robot, Items.COBBLESTONE) > 0, "Es wurde nichts gebohrt");
		});
	}

	/** Abbiegen raeumt die Ecke ganz aus: kein stehengebliebener Block (Kante) im Eckquadrat. */
	@GameTest(maxTicks = 300)
	public void turnClearsWholeCorner(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 0, 2, 3, 2, 4, 5, Blocks.AIR); // Startbereich schon offen
		fill(helper, 0, 0, 7, 7, 7, 7, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.DIAMOND_PICKAXE));
		robot.getController().requestTurn(RobotSettings.Turn.RIGHT);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int x = 1; x <= 3; x++) {
				for (int y = 2; y <= 4; y++) {
					for (int z = 3; z <= 6; z++) {
						TestSupport.assertAirOrLight(helper, new BlockPos(x, y, z));
					}
				}
			}
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 3, 4)); // Aussenwand bleibt
		});
	}

	/** Ein Lebewesen im Arbeitsbereich: Status "im Weg", und der laufende Bohrkopf verletzt es. */
	@GameTest(maxTicks = 200)
	public void drillHurtsMobInWorkZone(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 3, 2, 3, 3, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		net.minecraft.world.entity.animal.cow.Cow cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(3, 2, 4));
		cow.setNoAi(true);
		robot.getController().start();
		helper.runAfterDelay(10, () -> check(helper, robot.getStopReason() == StopReason.MOB_IN_WAY, "Kein Hinweis, Grund " + robot.getStopReason()));
		helper.succeedWhen(() -> check(helper, !cow.isAlive() || cow.getHealth() < cow.getMaxHealth(), "Kuh unverletzt"));
	}

	/** Steht der Roboter (aus), verursacht er keinen Schaden. */
	@GameTest(maxTicks = 60)
	public void stoppedRobotDoesNoDamage(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 3, 2, 3, 3, 4, 5, Blocks.AIR);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		net.minecraft.world.entity.animal.cow.Cow cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(3, 2, 4));
		cow.setNoAi(true);
		helper.runAfterDelay(40, () -> {
			check(helper, cow.getHealth() == cow.getMaxHealth(), "Ausgeschalteter Roboter hat Schaden gemacht");
			check(helper, robot.getController().getState() == RobotState.OFF, "Zustand");
			helper.succeed();
		});
	}

	/** Zu harter Block im Rand: wird uebersprungen, der Rest abgebaut, der Roboter faehrt weiter. */
	@GameTest(maxTicks = 300)
	public void skipsHardBlockAtEdge(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		helper.setBlock(new BlockPos(3, 4, 4), Blocks.DIAMOND_ORE);
		fill(helper, 4, 2, 3, 4, 4, 5, Blocks.BEDROCK);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.STONE_PICKAXE));
		robot.getController().toggleSkipHard();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			helper.assertBlockPresent(Blocks.DIAMOND_ORE, new BlockPos(3, 4, 4));
			check(helper, robot.getX() > helper.absoluteVec(new net.minecraft.world.phys.Vec3(2.9, 2, 4)).x, "Roboter fuhr nicht weiter");
		});
	}

	/** Steht der harte Block genau auf dem Weg des Roboters, hilft Ueberspringen nicht: Stopp. */
	@GameTest(maxTicks = 200)
	public void skipDoesNotHelpWhenBlockOnPath(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		helper.setBlock(new BlockPos(3, 2, 4), Blocks.DIAMOND_ORE);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.STONE_PICKAXE));
		robot.getController().toggleSkipHard();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_SUITABLE_TOOL);
			helper.assertBlockPresent(Blocks.DIAMOND_ORE, new BlockPos(3, 2, 4));
		});
	}

	/** Einstellungen uebernimmt der Client ueber die synchronisierten Daten und sie ueberstehen Speichern und Laden. */
	@GameTest(maxTicks = 20)
	public void settingsSurviveSaveAndLoad(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper);
		var c = robot.getController();
		selectPreset(robot, "5x5");
		c.toggleSkipHard();
		c.requestTurn(RobotSettings.Turn.LEFT);
		c.setSize(5, 5); // synchronisiert
		var level = helper.getLevel();
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		robot.saveWithoutId(out);
		DrillRobotEntity loaded = ModEntities.DRILL_ROBOT.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
		check(helper, loaded != null, "Entity konnte nicht erzeugt werden");
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
		RobotSettings s = loaded.getController().getSettings();
		check(helper, s.width() == 5 && s.height() == 5, "Querschnitt " + s.width() + "x" + s.height());
		check(helper, s.skipHard && s.turn == RobotSettings.Turn.LEFT, "Schalter nicht erhalten");
		RobotSettings synced = loaded.getSettings();
		check(helper, synced.pack() == s.pack(), "Synchronisierte Einstellungen " + synced.pack() + " statt " + s.pack());
		helper.succeed();
	}
}
