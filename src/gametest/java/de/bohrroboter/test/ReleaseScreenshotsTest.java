package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Bilder für die Release-Seiten (README, Modrinth, CurseForge): ein echter Client in einer normalen Welt (Standard-
 * Weltgenerator, fester Seed), Szene an der Oberfläche, der Roboter bohrt, baut eine Brücke über Lava und legt Schienen
 * und Fackeln wirklich selbst. Nicht Teil der CI. Start:
 * {@code SDL_VIDEODRIVER=offscreen LIBGL_ALWAYS_SOFTWARE=1 ./gradlew runClientGameTest}, Ergebnis in
 * {@code build/run/clientGameTest/screenshots} (Dateien {@code release_*}).
 */
public class ReleaseScreenshotsTest implements FabricClientGameTest {
	/** Mitte der Szene (Tunnelachse in x-Richtung, Eingang an der Felswand bei x = X0). */
	private static final int X0 = 40;
	private static final int Z0 = 40;

	/** Vanilla-fill ist auf 32768 Blöcke begrenzt: in Scheiben zu je 6 Spalten in x-Richtung zerlegen. */
	private static void fill(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, String args) {
		String[] t = args.split(" ", 7);
		int x1 = Integer.parseInt(t[0]);
		int x2 = Integer.parseInt(t[3]);
		for (int x = x1; x <= x2; x += 6) {
			server.runCommand("fill " + x + " " + t[1] + " " + t[2] + " " + Math.min(x + 5, x2) + " " + t[4] + " " + t[5] + " " + t[6]);
		}
	}

	private static double robotX;

	/** Chatzeilen und Hinweis-Einblendungen (Rezept freigeschaltet, Fortschritt) vor dem Foto entfernen. */
	private static void clean(ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.gui.toastManager().clear();
		});
		context.waitTicks(2);
	}

	/** Kamera relativ zum Roboter (Offsets in Blöcken); Spectator, damit keine Hand und kein Einsammeln stört. */
	private static void camera(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,
			int y, double dx, double dz, double dy, float yaw, float pitch) {
		server.runOnServer(s -> {
			var robots = s.overworld().getEntitiesOfClass(DrillRobotEntity.class, new AABB(X0 - 30, y - 20, Z0 - 30, X0 + 60, y + 30, Z0 + 30));
			if (!robots.isEmpty()) {
				robotX = robots.getFirst().getX();
			}
		});
		server.runCommand("kill @e[type=item]");
		server.runCommand("tp @p " + (robotX + dx) + " " + (y + dy) + " " + (Z0 + 0.5 + dz) + " " + yaw + " " + pitch);
		context.waitTicks(15);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1920, 1080);
		context.runOnClient(client -> {
			client.options.languageCode = "en_us";
			client.getLanguageManager().setSelected("en_us");
			client.reloadResourcePacks();
			client.options.pauseOnLostFocus = false;
		});
		context.waitTicks(100);
		try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(creator -> creator.setSeed("4711")).create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule announce_advancements false");
			server.runCommand("gamemode spectator @a"); // Spectator: keine Hand, keine Leiste, kein Einsammeln
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule spawn_monsters false");
			server.runCommand("time set 6000");
			server.runCommand("weather clear");
			server.runCommand("forceload add 0 0 100 100");
			context.waitTicks(40);

			int[] groundY = {0};
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				groundY[0] = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, X0, Z0);
			});
			int y = groundY[0];
			// Felsmassiv mit Grasdecke, davor eine ebene Fläche; Tunnel (3x3) auf Höhe y, Boden y-1
			fill(server, (X0 - 24) + " " + (y - 12) + " " + (Z0 - 14) + " " + (X0 + 40) + " " + (y + 24) + " " + (Z0 + 14) + " air");
			fill(server, (X0 - 24) + " " + (y - 12) + " " + (Z0 - 14) + " " + (X0 + 40) + " " + (y - 2) + " " + (Z0 + 14) + " dirt");
			fill(server, (X0 - 24) + " " + (y - 1) + " " + (Z0 - 14) + " " + (X0 - 1) + " " + (y - 1) + " " + (Z0 + 14) + " grass_block");
			fill(server, X0 + " " + (y - 12) + " " + (Z0 - 14) + " " + (X0 + 40) + " " + (y + 9) + " " + (Z0 + 14) + " stone");
			fill(server, X0 + " " + (y + 10) + " " + (Z0 - 14) + " " + (X0 + 40) + " " + (y + 10) + " " + (Z0 + 14) + " grass_block");
			fill(server, X0 + " " + (y + 5) + " " + (Z0 - 14) + " " + (X0 + 40) + " " + (y + 9) + " " + (Z0 + 14) + " andesite replace stone");
			// Erze für die Optik
			for (int i = 0; i < 24; i++) {
				int ox = X0 + 3 + (i * 7) % 33, oy = y - 8 + (i * 5) % 14, oz = Z0 - 12 + (i * 11) % 25;
				if (Math.abs(oz - Z0) <= 2 && oy >= y - 1 && oy <= y + 3) {
					continue;
				}
				String ore = i % 4 == 0 ? "iron_ore" : i % 4 == 1 ? "coal_ore" : i % 4 == 2 ? "copper_ore" : "gold_ore";
				server.runCommand("setblock " + ox + " " + oy + " " + oz + " " + ore);
			}
			// Fertiger Tunnelabschnitt: 12 Felder mit Gleis, Fackeln; Eingang bei X0
			fill(server, X0 + " " + y + " " + (Z0 - 1) + " " + (X0 + 13) + " " + (y + 2) + " " + (Z0 + 1) + " air");
			fill(server, X0 + " " + (y - 1) + " " + Z0 + " " + (X0 + 13) + " " + (y - 1) + " " + Z0 + " gravel");
			for (int x = X0; x <= X0 + 13; x++) {
				server.runCommand("setblock " + x + " " + y + " " + Z0 + (x % 6 == 0 ? " powered_rail[powered=true,shape=east_west]" : " rail[shape=east_west]"));
			}
			server.runCommand("setblock " + (X0 + 2) + " " + (y + 1) + " " + (Z0 + 1) + " wall_torch[facing=north]");
			server.runCommand("setblock " + (X0 + 8) + " " + (y + 1) + " " + (Z0 + 1) + " wall_torch[facing=north]");
			// Schlucht mit Lava (Tunnel weiter bei X0+14 .. X0+19): Boden fehlt
			fill(server, (X0 + 14) + " " + (y - 8) + " " + (Z0 - 1) + " " + (X0 + 19) + " " + (y + 2) + " " + (Z0 + 1) + " air");
			fill(server, (X0 + 14) + " " + (y - 8) + " " + (Z0 - 1) + " " + (X0 + 19) + " " + (y - 6) + " " + (Z0 + 1) + " lava");
			fill(server, (X0 + 13) + " " + (y - 8) + " " + (Z0 - 2) + " " + (X0 + 20) + " " + (y - 5) + " " + (Z0 + 2) + " air replace stone");
			fill(server, (X0 + 14) + " " + (y - 8) + " " + (Z0 - 1) + " " + (X0 + 19) + " " + (y - 6) + " " + (Z0 + 1) + " lava");
			context.waitTicks(10);

			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				BohrConfig config = new BohrConfig();
				config.miningSpeedFactor = 3.0;
				BohrConfig.set(config);
				DrillRobotEntity robot = DrillRobotItem.place(level, new BlockPos(X0 + 11, y, Z0), Direction.EAST, new ItemStack(ModItems.DRILL_ROBOT));
				var supply = robot.getInventories().supply();
				supply.setItem(0, new ItemStack(Items.IRON_PICKAXE));
				supply.setItem(1, new ItemStack(Items.RAIL, 48));
				supply.setItem(2, new ItemStack(Items.POWERED_RAIL, 8));
				supply.setItem(3, new ItemStack(Items.REDSTONE_BLOCK, 8));
				supply.setItem(4, new ItemStack(Items.TORCH, 24));
				supply.setItem(5, new ItemStack(Items.COBBLESTONE, 64));
				supply.setItem(6, new ItemStack(Items.COBBLESTONE, 64));
				supply.setItem(7, new ItemStack(Items.GRAVEL, 32));
				robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL, 16));
				robot.getInventories().yield().setItem(0, new ItemStack(Items.COBBLESTONE, 40));
				robot.getInventories().yield().setItem(1, new ItemStack(Items.IRON_ORE, 6));
				robot.getInventories().yield().setItem(2, new ItemStack(Items.COAL, 9));
				robot.getController().setFuelTicks(4000, 6400);
			});
			// 1. Eingang von außen, Roboter steht noch
			server.runCommand("kill @e[type=item]");
			server.runCommand("tp @p " + (X0 - 7) + " " + (y + 0.6) + " " + (Z0 + 3.5) + " -115 8");
			context.waitTicks(40);
			clean(context);
			context.takeScreenshot("release_entrance");
			// Start: der Roboter bohrt, legt Gleise, Fackeln, baut die Brücke
			server.runOnServer(s -> {
				for (var e : s.overworld().getEntitiesOfClass(DrillRobotEntity.class, new AABB(X0 - 30, y - 20, Z0 - 30, X0 + 60, y + 30, Z0 + 30))) {
					e.getController().start();
				}
			});
			context.waitTicks(50);
			camera(context, server, y, -4.5, 0.2, 0.6, -90, 6);
			clean(context);
			context.takeScreenshot("release_working_front");
			context.waitTicks(120);
			camera(context, server, y, -3.5, 0.9, 0.9, -90, 28); // seitlich in der Röhre, Blick nach vorn unten: keine Sicht aus dem Fels
			clean(context);
			context.takeScreenshot("release_bridge");
			context.waitTicks(260);
			camera(context, server, y, -5.5, 0.0, 0.6, -90, 4);
			clean(context);
			context.takeScreenshot("release_tunnel_inside");
			// Nacht: der Tunnel mit Fackeln und Scheinwerfern
			server.runCommand("time set midnight");
			context.waitTicks(30);
			camera(context, server, y, -4.0, -0.5, 0.6, -78, 8);
			clean(context);
			context.takeScreenshot("release_night");

			// Rezept: Werkbank mit eingelegten Zutaten
			server.runCommand("time set 6000");
			server.runCommand("gamemode creative @a");
			server.runCommand("setblock " + (X0 - 4) + " " + y + " " + Z0 + " crafting_table");
			server.runCommand("tp @p " + (X0 - 5) + " " + y + " " + Z0 + " -90 0");
			context.waitTicks(10);
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				player.openMenu(new SimpleMenuProvider((id, inv, p) -> new CraftingMenu(id, inv, ContainerLevelAccess.create(s.overworld(), new BlockPos(X0 - 4, y, Z0))),
						Component.translatable("container.crafting")));
				var menu = player.containerMenu;
				ItemStack[] grid = {new ItemStack(Items.CHEST), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.CHEST),
						new ItemStack(Items.FURNACE), new ItemStack(Items.IRON_BLOCK), new ItemStack(Items.PISTON),
						new ItemStack(Items.IRON_CHAIN), new ItemStack(Items.IRON_CHAIN), new ItemStack(Items.IRON_CHAIN)};
				for (int i = 0; i < 9; i++) {
					menu.getSlot(1 + i).set(grid[i]);
				}
			});
			context.waitTicks(15);
			clean(context);
			context.takeScreenshot("release_recipe");
			context.runOnClient(client -> client.setScreenAndShow(null));
			server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().closeContainer());
			context.waitTicks(10);

			camera(context, server, y, -2.0, 0.0, 0.0, -90, 0); // neben den Roboter, damit das Menü in Reichweite ist
			// GUI (Englisch), 1280x720 wie bei den Phasentests
			context.getInput().resizeWindow(1280, 720);
			server.runOnServer(s -> {
				var player = s.getPlayerList().getPlayers().getFirst();
				var robot = s.overworld().getEntitiesOfClass(DrillRobotEntity.class, new AABB(X0 - 30, y - 20, Z0 - 30, X0 + 60, y + 30, Z0 + 30)).getFirst();
				player.openMenu(robot);
			});
			context.waitForScreen(de.bohrroboter.client.screen.DrillRobotScreen.class);
			context.waitTicks(5);
			clean(context);
			context.takeScreenshot("release_gui_yield");
			context.clickScreenButton("gui.bohrroboter.tab.supply");
			context.waitTicks(5);
			clean(context);
			context.takeScreenshot("release_gui_supply");
			context.clickScreenButton("gui.bohrroboter.tab.control");
			context.waitTicks(5);
			clean(context);
			context.takeScreenshot("release_gui_control");
			context.clickScreenButton("gui.bohrroboter.tab.options");
			context.getInput().setCursorPos(100, 600);
			context.waitTicks(10);
			clean(context);
			context.takeScreenshot("release_gui_options");
		}
	}
}
