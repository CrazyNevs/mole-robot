package de.bohrroboter.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.LightService;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.registry.ModItems;
import de.bohrroboter.registry.ModSounds;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Tests fuer Phase 8: Licht am Roboter, Statustext, Sounds und Sprachdateien. */
public class EffectsTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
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

	private static int countLights(GameTestHelper helper) {
		int n = 0;
		for (int x = 0; x <= 7; x++) {
			for (int y = 0; y <= 7; y++) {
				for (int z = 1; z <= 7; z++) {
					if (helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.LIGHT)) {
						n++;
					}
				}
			}
		}
		return n;
	}

	private static DrillRobotEntity setup(GameTestHelper helper, int lightLevel, ItemStack... supply) {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 10;
		config.settleTicks = 3;
		config.retryTicks = 2;
		config.lightLevel = lightLevel;
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 4, 2, 2, 4, Blocks.AIR);
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setConfigOverride(config); // Tests laufen nebeneinander, die globale Config gehoert allen
		robot.getController().setFuelTicks(1_000_000, 1_000_000);
		return robot;
	}

	/** Beim Arbeiten steht genau ein Lichtblock mit dem eingestellten Pegel neben dem Roboter; beim Einsammeln ist er weg. */
	@GameTest(maxTicks = 300)
	public void lightFollowsRobotAndVanishesOnPickup(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, 12, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.runAfterDelay(100, () -> {
			check(helper, countLights(helper) == 1, "Lichtbloecke: " + countLights(helper) + " Zustand " + robot.getRobotState() + " Grund " + robot.getStopReason() + " pos " + robot.position() + " lightPos " + robot.getLightPos() + " cells " + LightService.cellsFor(robot.getX(), robot.getY(), robot.getZ(), robot.getFacing()) + " state " + helper.getLevel().getBlockState(LightService.cellsFor(robot.getX(), robot.getY(), robot.getZ(), robot.getFacing()).getFirst()));
			check(helper, robot.getRobotState() != RobotState.OFF, "Roboter arbeitet nicht");
			BlockPos near = LightService.cellsFor(robot.getX(), robot.getY(), robot.getZ(), robot.getFacing()).getFirst();
			boolean close = false;
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					var state = helper.getLevel().getBlockState(near.offset(dx, 0, dz));
					close |= state.is(Blocks.LIGHT) && state.getValue(net.minecraft.world.level.block.LightBlock.LEVEL) == 12;
				}
			}
			check(helper, close, "Kein Lichtblock mit Pegel 12 in der Naehe des Roboters");
			robot.removeAsItem();
			check(helper, countLights(helper) == 0, "Lichtblock blieb nach dem Einsammeln stehen");
			helper.succeed();
		});
	}

	/** Ausgeschaltet, aber mit brennender Brennkammer, gibt der Roboter schwaches Licht; danach ist es dunkel. */
	@GameTest(maxTicks = 200)
	public void dimGlowWhileFuelStillBurns(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, 12, new ItemStack(Items.IRON_PICKAXE));
		fill(helper, 1, 3, 4, 2, 3, 4, Blocks.AIR); // Luft ueber dem Roboter fuer den Lichtblock
		robot.getController().setFuelTicks(80, 1600);
		helper.runAfterDelay(20, () -> {
			check(helper, robot.getRobotState() == RobotState.OFF, "Roboter sollte aus sein");
			check(helper, countLights(helper) == 1, "Kein Restlicht beim Nachbrennen: " + countLights(helper));
			BlockPos near = LightService.cellsFor(robot.getX(), robot.getY(), robot.getZ(), robot.getFacing()).getFirst();
			int level = -1;
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -2; dz <= 2; dz++) {
					var state = helper.getLevel().getBlockState(near.offset(dx, 0, dz));
					if (state.is(Blocks.LIGHT)) {
						level = state.getValue(net.minecraft.world.level.block.LightBlock.LEVEL);
					}
				}
			}
			check(helper, level == robot.getController().config().glowLightLevel && level < 12, "Restlicht-Pegel " + level);
		});
		helper.runAfterDelay(120, () -> {
			check(helper, countLights(helper) == 0, "Licht blieb nach dem Ausbrennen: " + countLights(helper));
			helper.succeed();
		});
	}

	/** Pegel 0 in der Config schaltet das Licht ab. */
	@GameTest(maxTicks = 100)
	public void noLightWhenDisabled(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, 0, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.runAfterDelay(30, () -> {
			check(helper, countLights(helper) == 0, "Lichtbloecke trotz Pegel 0: " + countLights(helper));
			helper.succeed();
		});
	}

	/** Das Licht ersetzt nie einen festen Block und raeumt nur eigene Lichtbloecke ab. */
	@GameTest
	public void lightServiceLeavesForeignBlocksAlone(GameTestHelper helper) {
		BlockPos stone = helper.absolutePos(new BlockPos(1, 2, 1));
		BlockPos air = helper.absolutePos(new BlockPos(2, 2, 1));
		helper.setBlock(new BlockPos(1, 2, 1), Blocks.STONE);
		BlockPos placed = LightService.update(helper.getLevel(), null, java.util.List.of(stone), 10);
		check(helper, placed == null, "Licht auf festem Block gesetzt");
		check(helper, helper.getLevel().getBlockState(stone).is(Blocks.STONE), "Stein wurde ersetzt");
		placed = LightService.update(helper.getLevel(), null, java.util.List.of(air), 10);
		check(helper, air.equals(placed) && helper.getLevel().getBlockState(air).is(Blocks.LIGHT), "Licht nicht gesetzt");
		// Fremder Block an der gemerkten Stelle: wird nicht entfernt
		helper.setBlock(new BlockPos(2, 2, 1), Blocks.DIRT);
		LightService.remove(helper.getLevel(), air);
		check(helper, helper.getLevel().getBlockState(air).is(Blocks.DIRT), "Fremder Block wurde entfernt");
		helper.succeed();
	}

	/** Beim Stopp steht der Grund als Namensschild ueber dem Roboter; nach dem Weiterfahren ist er weg. */
	@GameTest(maxTicks = 200)
	public void statusTextShowsStopReason(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, 0); // keine Spitzhacke
		robot.getController().start();
		helper.runAfterDelay(15, () -> {
			check(helper, robot.getController().getStopReason() == StopReason.NO_PICKAXE, "Grund " + robot.getController().getStopReason());
			check(helper, robot.hasCustomName() && robot.isCustomNameVisible(), "Statustext fehlt");
			robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
			helper.succeedWhen(() -> check(helper, !robot.hasCustomName() || robot.getRobotState() == RobotState.STOPPED,
					"Statustext blieb trotz Weiterfahrt"));
		});
	}

	/** Alle vier Sounds sind registriert, in sounds.json eingetragen und als Datei vorhanden. */
	@GameTest
	public void soundsAreRegisteredAndPresent(GameTestHelper helper) throws Exception {
		check(helper, ModSounds.DRILL != null && ModSounds.START != null && ModSounds.STOP != null, "Sound fehlt");
		JsonObject json;
		try (InputStream in = BohrroboterMod.class.getResourceAsStream("/assets/bohrroboter/sounds.json")) {
			check(helper, in != null, "sounds.json fehlt");
			json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
		for (String key : new String[] { "drill", "start", "stop" }) {
			String event = "entity.drill_robot." + key;
			check(helper, json.has(event), "sounds.json ohne " + event);
			String file = json.getAsJsonObject(event).getAsJsonArray("sounds").get(0).getAsString();
			String path = "/assets/bohrroboter/sounds/" + file.substring(file.indexOf(':') + 1) + ".ogg";
			try (InputStream in = BohrroboterMod.class.getResourceAsStream(path)) {
				check(helper, in != null && in.available() > 1000, "Audiodatei fehlt oder leer: " + path);
			}
		}
		helper.succeed();
	}

	/** Die Brennkammer nimmt nur Brennstoff an; Umschalt + Klick legt Kohle dort ein und nicht in die Versorgungskiste. */
	@GameTest
	public void fuelChamberAcceptsOnlyFuel(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, 0);
		var player = helper.makeMockServerPlayerInLevel();
		var menu = new de.bohrroboter.menu.DrillRobotMenu(1, player.getInventory(), robot);
		var slot = menu.slots.get(de.bohrroboter.menu.DrillRobotMenu.FUEL_START);
		check(helper, slot.mayPlace(new ItemStack(Items.COAL)), "Kohle nicht erlaubt");
		check(helper, !slot.mayPlace(new ItemStack(Items.COBBLESTONE)), "Bruchstein erlaubt");
		int coalSlot = de.bohrroboter.menu.DrillRobotMenu.PLAYER_START;
		menu.slots.get(coalSlot).set(new ItemStack(Items.COAL, 5));
		menu.quickMoveStack(player, coalSlot);
		check(helper, robot.getInventories().fuel().getItem(0).getCount() == 5, "Kohle nicht in der Brennkammer");
		check(helper, robot.getInventories().supply().isEmpty(), "Kohle landete in der Versorgungskiste");
		helper.succeed();
	}

	/** Umschalt + Klick: Brennstoff zuerst in die Brennkammer, alles andere (und der Rest) in die Kiste des offenen Tabs. */
	@GameTest
	public void shiftClickGoesToOpenTabChest(GameTestHelper helper) {
		DrillRobotEntity robot = setup(helper, 0);
		var player = helper.makeMockServerPlayerInLevel();
		var menu = new de.bohrroboter.menu.DrillRobotMenu(1, player.getInventory(), robot);
		int src = de.bohrroboter.menu.DrillRobotMenu.PLAYER_START;
		menu.setTab(de.bohrroboter.menu.DrillRobotMenu.TAB_SUPPLY);
		menu.slots.get(src).set(new ItemStack(Items.COBBLESTONE, 10));
		menu.quickMoveStack(player, src);
		check(helper, robot.getInventories().supply().getItem(0).is(Items.COBBLESTONE), "Bruchstein nicht im Vorrat");
		menu.slots.get(src).set(new ItemStack(Items.COAL, 3));
		menu.quickMoveStack(player, src);
		check(helper, robot.getInventories().fuel().getItem(0).getCount() == 3, "Kohle im Tab Vorrat nicht in der Brennkammer");
		check(helper, !robot.getInventories().supply().getItem(1).is(Items.COAL), "Kohle landete zusaetzlich im Vorrat");
		// Brennkammer voll: der Rest geht in die Kiste des offenen Tabs
		for (int i = 0; i < 4; i++) {
			robot.getInventories().fuel().setItem(i, new ItemStack(Items.COAL, 64));
		}
		menu.slots.get(src).set(new ItemStack(Items.COAL, 5));
		menu.quickMoveStack(player, src);
		check(helper, robot.getInventories().supply().getItem(1).is(Items.COAL), "Kohle bei voller Brennkammer nicht im Vorrat");
		menu.setTab(de.bohrroboter.menu.DrillRobotMenu.TAB_YIELD);
		menu.slots.get(src).set(new ItemStack(Items.DIRT, 4));
		menu.quickMoveStack(player, src);
		check(helper, robot.getInventories().yield().getItem(0).is(Items.DIRT), "Erde nicht in der Ertragskiste");
		menu.setTab(de.bohrroboter.menu.DrillRobotMenu.TAB_CONTROL);
		menu.slots.get(src).set(new ItemStack(Items.COBBLESTONE, 1));
		menu.quickMoveStack(player, src);
		check(helper, menu.slots.get(src).hasItem(), "Bruchstein im Tab Steuerung verschoben");
		helper.succeed();
	}

	/** en_us.json und de_de.json haben genau dieselben Schluessel (F-020). */
	@GameTest
	public void languageFilesHaveSameKeys(GameTestHelper helper) throws Exception {
		JsonObject de = lang("de_de");
		JsonObject en = lang("en_us");
		for (String key : de.keySet()) {
			check(helper, en.has(key), "en_us.json ohne Schluessel " + key);
		}
		for (String key : en.keySet()) {
			check(helper, de.has(key), "de_de.json ohne Schluessel " + key);
		}
		helper.succeed();
	}

	private static JsonObject lang(String name) throws Exception {
		try (InputStream in = BohrroboterMod.class.getResourceAsStream("/assets/bohrroboter/lang/" + name + ".json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}
}
