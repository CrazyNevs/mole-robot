package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.MiningService;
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
 * Überhitzung des Bohrkopfs (RC 2): Aufheizen nur beim Bohren, halbe Abbaugeschwindigkeit ab 100 %, Zustand endet erst bei 0 %,
 * automatisches Kühlen mit Kühlmitteln aus der Versorgungskiste (Eimer kommen leer zurück). Die Tests setzen ihre Werte
 * per {@code setConfigOverride}, weil die globale Config von parallel laufenden Tests überschrieben wird.
 *
 * Aufbau: Roboter bei x=1/2, y=2, z=4 nach Osten, massiver Stein, Lage 1 bei x=3.
 */
public class HeatTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static BohrConfig config() {
		BohrConfig config = new BohrConfig();
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		config.retryTicks = 2;
		return config;
	}

	private static void stone(GameTestHelper helper) {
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
		for (int y = 0; y <= 7; y++) {
			for (int z = 1; z <= 7; z++) {
				helper.setBlock(new BlockPos(5, y, z), Blocks.BEDROCK); // Ende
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

	/** Beim Bohren steigt die Hitze; bei 100 % ist der Bohrkopf überhitzt. */
	@GameTest(maxTicks = 400)
	public void drillingHeatsUpToOverheated(GameTestHelper helper) {
		BohrConfig config = config();
		config.blockHeat = 0.25; // vier Blöcke bis 100 %
		config.miningSpeedFactor = 0.5;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, robot.getController().isOverheated(), "Nicht überhitzt, Hitze " + robot.getController().getHeat());
			check(helper, robot.isOverheated() && robot.getHeatValue() > 0.99F, "Client-Daten: " + robot.getHeatValue());
		});
	}

	/** Ohne Bohren (Roboter steht) kühlt er ab; „Überhitzt“ endet erst 20 Prozentpunkte unter 100 % (Hysterese), nicht schon nach einem Hauch Abkühlung. */
	@GameTest(maxTicks = 200)
	public void overheatedEndsBelowRecoverThreshold(GameTestHelper helper) {
		BohrConfig config = config();
		config.coolDownSeconds = 4.0; // 80 Ticks von 100 auf 0 %, 80 % nach 16 Ticks
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setHeatForTest(1.0F, true);
		helper.runAfterDelay(8, () -> {
			check(helper, robot.getController().isOverheated(), "Überhitzt endete schon bei " + robot.getController().getHeat());
			check(helper, robot.getController().getHeat() > 0.85F, "Hitze " + robot.getController().getHeat());
		});
		helper.runAfterDelay(30, () -> {
			check(helper, !robot.getController().isOverheated(), "noch überhitzt, Hitze " + robot.getController().getHeat());
			check(helper, robot.getController().getHeat() > 0.3F, "Hitze fiel bis ganz herunter: " + robot.getController().getHeat());
			helper.succeed();
		});
	}

	/** Pause vor der Überhitzung: kühlt anteilig ab, keine Strafe. */
	@GameTest(maxTicks = 100)
	public void partialCoolingWithoutPenalty(GameTestHelper helper) {
		BohrConfig config = config();
		config.coolDownSeconds = 4.0;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setHeatForTest(0.6F, false);
		helper.runAfterDelay(40, () -> {
			float heat = robot.getController().getHeat();
			check(helper, heat > 0.05F && heat < 0.15F && !robot.getController().isOverheated(), "Hitze " + heat);
			helper.succeed();
		});
	}

	/** Überhitzt bohrt er mit halber Geschwindigkeit (gemessen am ersten abgebauten Block gegen die berechnete Normalzeit). */
	@GameTest(maxTicks = 600)
	public void overheatedMinesAtHalfSpeed(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.3;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		var player = MiningService.preparePlayer(helper.getLevel(), new ItemStack(Items.IRON_PICKAXE), 0, 0, 0);
		double perTick = Blocks.STONE.defaultBlockState().getDestroyProgress(player, helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 4))) * 0.3;
		int normal = (int) Math.ceil(1.0 / perTick);
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().setSettings(withAutoCoolOff(robot));
		long start = helper.getLevel().getGameTime();
		robot.getController().start();
		helper.succeedWhen(() -> {
			boolean any = false;
			for (int y = 2; y <= 4; y++) {
				for (int z = 3; z <= 5; z++) {
					any |= helper.getBlockState(new BlockPos(3, y, z)).isAir();
				}
			}
			check(helper, any, "noch kein Block abgebaut");
			long ticks = helper.getLevel().getGameTime() - start;
			check(helper, ticks >= 2L * normal - 1, "zu schnell: " + ticks + " Ticks bei Normalzeit " + normal);
			check(helper, ticks <= 2L * normal + 15, "zu langsam: " + ticks + " Ticks bei Normalzeit " + normal);
		});
	}

	private static de.bohrroboter.logic.RobotSettings withAutoCoolOff(DrillRobotEntity robot) {
		de.bohrroboter.logic.RobotSettings s = de.bohrroboter.logic.RobotSettings.unpack(robot.getSettings().pack());
		s.autoCool = false;
		return s;
	}

	/** Gekühlt (nicht überhitzt) bohrt er normal schnell, nicht schneller. */
	@GameTest(maxTicks = 600)
	public void coolMinesAtNormalSpeed(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.3;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		var player = MiningService.preparePlayer(helper.getLevel(), new ItemStack(Items.IRON_PICKAXE), 0, 0, 0);
		double perTick = Blocks.STONE.defaultBlockState().getDestroyProgress(player, helper.getLevel(), helper.absolutePos(new BlockPos(3, 2, 4))) * 0.3;
		int normal = (int) Math.ceil(1.0 / perTick);
		long start = helper.getLevel().getGameTime();
		robot.getController().start();
		helper.succeedWhen(() -> {
			boolean any = false;
			for (int y = 2; y <= 4; y++) {
				for (int z = 3; z <= 5; z++) {
					any |= helper.getBlockState(new BlockPos(3, y, z)).isAir();
				}
			}
			check(helper, any, "noch kein Block abgebaut");
			long ticks = helper.getLevel().getGameTime() - start;
			check(helper, ticks >= normal - 1 && ticks <= normal + 15, "Dauer " + ticks + " bei Normalzeit " + normal);
		});
	}

	/** Packeis wird in den Kühlvorrat geladen und kühlt stetig: keine Sprünge, die Hitze sinkt höchstens mit der Kühlrate je Tick. */
	@GameTest(maxTicks = 200)
	public void packedIceCoolsSmoothly(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01; // soll kaum bohren, nur kühlen
		config.blockHeat = 0.0001;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.PACKED_ICE, 3));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		float[] last = { 1.0F };
		float[] maxDrop = { 0.0F };
		for (int t = 1; t <= 120; t++) {
			helper.runAfterDelay(t, () -> {
				float h = robot.getController().getHeat();
				maxDrop[0] = Math.max(maxDrop[0], last[0] - h);
				last[0] = h;
			});
		}
		helper.runAfterDelay(125, () -> {
			// 15 %/s = 0,75 % je Tick; mit Rundung höchstens 0,95 %
			check(helper, maxDrop[0] <= 0.0095F, "Hitze sprang um " + maxDrop[0] + " in einem Tick");
			check(helper, maxDrop[0] > 0.004F, "keine Kühlung gesehen: " + maxDrop[0]);
			check(helper, !robot.getController().isOverheated(), "noch überhitzt, Hitze " + robot.getController().getHeat());
			check(helper, robot.getController().getHeat() < 0.3F, "Hitze sank nicht stetig ab: " + robot.getController().getHeat());
			check(helper, count(robot.getInventories().supply(), Items.PACKED_ICE) == 2, "Packeis: " + count(robot.getInventories().supply(), Items.PACKED_ICE));
			helper.succeed();
		});
	}

	/** Eimer kühlen und kommen leer zurück (Pulverschnee 60 %). */
	@GameTest(maxTicks = 300)
	public void bucketsReturnEmpty(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.POWDER_SNOW_BUCKET));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, !robot.getController().isOverheated(), "noch überhitzt, Hitze " + robot.getController().getHeat());
			Container supply = robot.getInventories().supply();
			check(helper, count(supply, Items.POWDER_SNOW_BUCKET) == 0, "Eimer nicht benutzt");
			check(helper, count(supply, Items.BUCKET) == 1, "Leere Eimer: " + count(supply, Items.BUCKET));
		});
	}

	/** Das kleinste Mittel wird zuerst in den Vorrat geladen (Schneebälle vor Eimern), die Eimer bleiben unberührt. */
	@GameTest(maxTicks = 300)
	public void smallestCoolantIsLoadedFirst(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		config.blockHeat = 0.0001;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.POWDER_SNOW_BUCKET),
				new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.SNOWBALL, 5));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		helper.succeedWhen(() -> {
			check(helper, !robot.getController().isOverheated(), "noch überhitzt, Hitze " + robot.getController().getHeat());
			Container supply = robot.getInventories().supply();
			check(helper, count(supply, Items.WATER_BUCKET) == 1 && count(supply, Items.POWDER_SNOW_BUCKET) == 1, "Eimer benutzt");
			check(helper, count(supply, Items.SNOWBALL) < 5, "Schneebälle nicht benutzt");
		});
	}

	/** Ohne „Automatisch kühlen“ bleiben die Kühlmittel liegen; er kühlt nur passiv. */
	@GameTest(maxTicks = 120)
	public void noCoolantWhenAutoCoolOff(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.PACKED_ICE, 3));
		robot.getController().setSettings(withAutoCoolOff(robot));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		helper.runAfterDelay(80, () -> {
			check(helper, robot.getController().isOverheated(), "kein Bohren, aber überhitzt endete: " + robot.getController().getHeat());
			check(helper, count(robot.getInventories().supply(), Items.PACKED_ICE) == 3, "Kühlmittel trotz Schalter verbraucht");
			helper.succeed();
		});
	}

	/** Ist der Bohrer kalt, wird nichts verschwendet: kein Kühlmittel bei 0 % Hitze. */
	@GameTest(maxTicks = 120)
	public void noCoolantBelowStartThreshold(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		config.blockHeat = 0.0001;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.PACKED_ICE, 3));
		robot.getController().setHeatForTest(0.0F, false);
		robot.getController().start();
		helper.runAfterDelay(60, () -> {
			check(helper, count(robot.getInventories().supply(), Items.PACKED_ICE) == 3, "Kühlmittel bei 0 % verbraucht");
			helper.succeed();
		});
	}

	/** Die Automatik kühlt von Anfang an: schon bei 30 % Hitze wird geladen und die Hitze sinkt stetig. */
	@GameTest(maxTicks = 120)
	public void coolsFromTheStart(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		config.blockHeat = 0.0001;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.ICE, 3));
		robot.getController().setHeatForTest(0.3F, false);
		robot.getController().start();
		helper.runAfterDelay(30, () -> {
			check(helper, count(robot.getInventories().supply(), Items.ICE) == 2, "Eis: " + count(robot.getInventories().supply(), Items.ICE));
			check(helper, robot.getController().getHeat() < 0.2F, "Hitze sank nicht: " + robot.getController().getHeat());
			helper.succeed();
		});
	}

	/** Bei hoher Hitze (90 %) kühlt die Automatik vor „Überhitzt“ (im Bohrbetrieb), mit dem kleinsten passenden Mittel (Eis 50 %, nicht Packeis). */
	@GameTest(maxTicks = 120)
	public void coolsBeforeOverheated(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		config.blockHeat = 0.0001;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.PACKED_ICE, 3), new ItemStack(Items.ICE, 3));
		robot.getController().setHeatForTest(0.9F, false);
		robot.getController().start();
		helper.runAfterDelay(60, () -> {
			check(helper, !robot.getController().isOverheated(), "wurde überhitzt");
			check(helper, count(robot.getInventories().supply(), Items.ICE) == 2, "Eis: " + count(robot.getInventories().supply(), Items.ICE));
			check(helper, count(robot.getInventories().supply(), Items.PACKED_ICE) == 3, "Packeis unnötig verbraucht");
			helper.succeed();
		});
	}

	/**
	 * Mit Kühlmittel und Automatik wird der Bohrer nie überhitzt, auch nicht mit der schnellsten Hacke (Netherit, Effizienz V):
	 * Dauerbetrieb bis zum Tunnelende mit Wassereimern. Gibt den Verbrauch aus (für die README-Tabelle).
	 */
	@GameTest(maxTicks = 2400, structure = "bohrroboter-test:long_empty")
	public void neverOverheatsWithCoolant(GameTestHelper helper) {
		BohrConfig config = new BohrConfig();
		for (int x = 0; x <= 44; x++) {
			for (int y = 0; y <= 7; y++) {
				for (int z = 0; z <= 8; z++) {
					helper.setBlock(new BlockPos(x, y, z), x == 44 ? Blocks.BEDROCK : Blocks.STONE);
				}
			}
		}
		for (int x = 1; x <= 2; x++) {
			helper.setBlock(new BlockPos(x, 2, 4), Blocks.AIR);
		}
		ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
		tool.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 5);
		ItemStack[] supply = new ItemStack[26];
		supply[0] = tool;
		for (int i = 1; i < supply.length; i++) {
			supply[i] = new ItemStack(Items.WATER_BUCKET);
		}
		DrillRobotEntity robot = robot(helper, config, supply);
		robot.getController().start();
		boolean[] everHot = { false };
		float[] last = { 0.0F };
		float[] maxDrop = { 0.0F };
		float[] maxHeat = { 0.0F };
		int[] stopTick = { -1 };
		for (int t = 1; t <= 2300; t++) {
			final int tick = t;
			helper.runAfterDelay(t, () -> {
				robot.getInventories().supply().getItem(0).setDamageValue(0);
				float h = robot.getController().getHeat();
				if (robot.getController().isOverheated() || h >= 1.0F) {
					everHot[0] = true;
				}
				maxDrop[0] = Math.max(maxDrop[0], last[0] - h);
				maxHeat[0] = Math.max(maxHeat[0], h);
				last[0] = h;
				if (stopTick[0] < 0 && robot.getController().getState().isIdle()) {
					stopTick[0] = tick;
				}
			});
		}
		helper.runAfterDelay(2300, () -> {
			int used = 25 - count(robot.getInventories().supply(), Items.WATER_BUCKET);
			int ticks = stopTick[0] < 0 ? 2300 : stopTick[0];
			System.out.println("COOLUSE netherite E5 water buckets: " + used + " in " + ticks + " ticks, per minute " + (used * 1200.0 / ticks));
			System.out.println("COOLUSE max heat " + maxHeat[0] + " max drop per tick " + maxDrop[0]);
			check(helper, !everHot[0], "wurde trotz Kühlmittel überhitzt");
			check(helper, maxDrop[0] <= 0.0095F, "Hitze sprang um " + maxDrop[0] + " in einem Tick");
			check(helper, used >= 2, "kaum Kühlmittel benutzt: " + used);
			helper.succeed();
		});
	}

	/** Nicht erlaubte Items (z. B. Wasser in der Umgebung, normale Blöcke) kühlen nicht. */
	@GameTest(maxTicks = 120)
	public void unlistedItemsDoNotCool(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		stone(helper);
		helper.setBlock(new BlockPos(3, 2, 4), Blocks.WATER); // Wasser im Weg kühlt nicht
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 8));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		helper.runAfterDelay(60, () -> {
			check(helper, robot.getController().isOverheated(), "kühlte ohne Kühlmittel");
			check(helper, count(robot.getInventories().supply(), Items.COBBLESTONE) >= 7, "Baublöcke verbraucht");
			helper.succeed();
		});
	}

	/** Überhitzt und arbeitend: Statustext über dem Roboter; nach dem Abkühlen verschwindet er wieder. */
	@GameTest(maxTicks = 200)
	public void overheatShowsStatusText(GameTestHelper helper) {
		BohrConfig config = config();
		config.miningSpeedFactor = 0.01;
		config.coolDownSeconds = 2.0;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		helper.runAfterDelay(10, () -> {
			check(helper, robot.isCustomNameVisible() && robot.getCustomName() != null
					&& robot.getCustomName().getString().contains(Component.translatable("state.bohrroboter.overheated").getString()),
					"kein Hitze-Text: " + robot.getCustomName());
			robot.getController().stop();
		});
		helper.succeedWhen(() -> check(helper, !robot.isCustomNameVisible() || robot.getCustomName() == null
				|| !robot.isOverheated() && robot.getRobotState() == de.bohrroboter.logic.RobotState.OFF, "Text bleibt"));
	}

	/** Beim Eintritt in die Überhitzung genau eine Chat-Meldung, nicht bei jedem Tick. */
	@GameTest(maxTicks = 200)
	public void overheatIsReportedInChatOnce(GameTestHelper helper) {
		BohrConfig config = config();
		config.blockHeat = 0.5;
		stone(helper);
		DrillRobotEntity robot = robot(helper, config, new ItemStack(Items.IRON_PICKAXE));
		java.util.List<Component> messages = new java.util.ArrayList<>();
		robot.getController().setChatSinkForTest(messages::add);
		robot.getController().start();
		helper.runAfterDelay(100, () -> {
			check(helper, robot.getController().isOverheated(), "nicht überhitzt");
			check(helper, messages.size() == 1, "Meldungen: " + messages.size());
			check(helper, messages.get(0).getString().contains(Component.translatable("state.bohrroboter.overheated").getString()), messages.get(0).getString());
			helper.succeed();
		});
	}

	/** Standard-Config im Spiel: Dauerbetrieb im 3x3-Stollen, Hitze nach 200 Ticks (10 s) je Hacke; Nachrücken kühlt mit der Stillstandsrate. */

	/** Standard-Config im Spiel: Dauerbetrieb im 3x3-Stollen, Hitze nach 200 Ticks (10 s) je Hacke. */
	private void heatByPickaxe(GameTestHelper helper, ItemStack tool, float min, float max) {
		BohrConfig config = new BohrConfig(); // Standardwerte für Aufheizen, Abkühlen und Fahrzeiten, wie im Spiel
		for (int x = 0; x <= 44; x++) {
			for (int y = 0; y <= 7; y++) {
				for (int z = 0; z <= 8; z++) {
					helper.setBlock(new BlockPos(x, y, z), x == 44 ? Blocks.BEDROCK : Blocks.STONE);
				}
			}
		}
		for (int x = 1; x <= 2; x++) {
			helper.setBlock(new BlockPos(x, 2, 4), Blocks.AIR);
		}
		DrillRobotEntity robot = robot(helper, config, tool);
		robot.getController().start();
		helper.runAfterDelay(200, () -> {
			float heat = robot.getController().getHeat();
			check(helper, !robot.getController().getState().isIdle(), "Roboter stand schon: " + robot.getController().getState());
			check(helper, heat >= min && heat <= max, tool.getItem() + ": Hitze nach 10 s " + heat + ", erwartet " + min + " bis " + max);
			helper.succeed();
		});
	}

	/** Gemessen (Dauerbetrieb, ohne Kühlung) bis 100 %: Holz 21 s, Stein 37 s, Gold 30 s, Eisen 58 s, Diamant 52 s, Netherit 42 s, mit Effizienz V 9 bis 10 s (Tabelle in der README). */
	@GameTest(maxTicks = 500, structure = "bohrroboter-test:long_empty")
	public void heatBuildsUpWithStonePickaxe(GameTestHelper helper) {
		heatByPickaxe(helper, new ItemStack(Items.STONE_PICKAXE), 0.15F, 0.3F);
	}

	@GameTest(maxTicks = 500, structure = "bohrroboter-test:long_empty")
	public void heatBuildsUpWithIronPickaxe(GameTestHelper helper) {
		heatByPickaxe(helper, new ItemStack(Items.IRON_PICKAXE), 0.12F, 0.25F);
	}

	/** Schnellere Hacke heizt schneller auf (Netherit gegenüber Stein, vorher blieb Netherit bei wenigen Prozent). */
	@GameTest(maxTicks = 500, structure = "bohrroboter-test:long_empty")
	public void heatBuildsUpWithNetheritePickaxe(GameTestHelper helper) {
		heatByPickaxe(helper, new ItemStack(Items.NETHERITE_PICKAXE), 0.18F, 0.32F);
	}

	/** Effizienz V überhitzt am schnellsten, nach ca. 10 s. */
	@GameTest(maxTicks = 500, structure = "bohrroboter-test:long_empty")
	public void heatBuildsUpWithEfficiencyFive(GameTestHelper helper) {
		ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
		tool.enchant(helper.getLevel().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
				.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY), 5);
		heatByPickaxe(helper, tool, 0.8F, 1.0F);
	}

	/** Der Kühlvorrat (bis 3,0 bei Wasser) bleibt beim Speichern und Laden erhalten, wird nicht auf 1,0 gekappt. */
	@GameTest(maxTicks = 40)
	public void coolReserveSurvivesSaveAndLoad(GameTestHelper helper) {
		stone(helper);
		DrillRobotEntity robot = robot(helper, config(), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.WATER_BUCKET));
		robot.getController().setHeatForTest(1.0F, true);
		robot.getController().start();
		helper.runAfterDelay(5, () -> {
			var level = helper.getLevel();
			var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
			robot.saveWithoutId(out);
			DrillRobotEntity loaded = de.bohrroboter.registry.ModEntities.DRILL_ROBOT.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
			check(helper, loaded != null, "Entity konnte nicht erzeugt werden");
			loaded.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
			float before = robot.getController().coolReserveForTest();
			check(helper, before > 1.5F, "Kein Kühlvorrat geladen: " + before);
			check(helper, Math.abs(loaded.getController().coolReserveForTest() - before) < 0.001F,
					"Vorrat nach Laden " + loaded.getController().coolReserveForTest() + " statt " + before);
			helper.succeed();
		});
	}
}
