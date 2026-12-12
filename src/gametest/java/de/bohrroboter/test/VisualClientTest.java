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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * Client-Spieltest (nur ./gradlew runClientGameTest, nicht Teil der normalen CI): startet einen echten Client, baut
 * eine Szene und macht Screenshots, damit Modell, Texturen, Leuchten und GUI ohne Handarbeit gesichtet werden koennen.
 * Faengt zugleich Fehler beim Backen des Modells und beim Laden der Texturen und Sounds ab (Absturz = Test rot).
 */
public class VisualClientTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720); // 720p mit "Auto"-Skalierung 3: Menü (240 Pixel) muss passen, F-041
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("gamerule advance_weather false");
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			// Plattform hoch ueber dem Gelaende und eine Steinwand vor dem Roboter
			world.getServer().runCommand("fill 0 199 -10 20 199 10 smooth_stone");
			world.getServer().runCommand("fill 0 200 -10 20 210 10 air");
			world.getServer().runCommand("fill 12 200 -1 14 202 1 stone");
			world.getServer().runCommand("tp @p 5 200 3 90 0");
			context.waitTicks(20);

			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				BohrConfig config = new BohrConfig();
				BohrConfig.set(config);
				DrillRobotEntity robot = DrillRobotItem.place(level, new BlockPos(7, 200, 0), Direction.EAST, new ItemStack(ModItems.DRILL_ROBOT));
				robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
				robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL, 8));
				robot.getInventories().fuel().setItem(1, new ItemStack(Items.CHARCOAL, 4));
				robot.getInventories().yield().setItem(0, new ItemStack(Items.COBBLESTONE, 16));
				robot.getController().setFuelTicks(1000, 1600);
			});
			context.waitTicks(10);
			// Schraeg von vorne links, Roboter steht noch
			world.getServer().runCommand("tp @p 10.5 201.3 2.5 129 15");
			context.waitTicks(10);
			context.takeScreenshot("robot_idle_front");
			world.getServer().runCommand("tp @p 4.5 201.3 -1.5 -56 15");
			context.waitTicks(10);
			context.takeScreenshot("robot_idle_back");
			world.getServer().runCommand("tp @p 7.5 202.5 -1.5 0 60");
			context.waitTicks(10);
			context.takeScreenshot("robot_idle_top");

			// Start: Bohren, Rauch, Staub, Licht (Nacht)
			world.getServer().runOnServer(server -> {
				for (var e : server.overworld().getEntitiesOfClass(DrillRobotEntity.class, new net.minecraft.world.phys.AABB(-50, 150, -50, 50, 250, 50))) {
					e.getController().start();
				}
			});
			world.getServer().runCommand("time set midnight");
			world.getServer().runCommand("tp @p 8 201.2 3.2 180 12");
			context.waitTicks(25);
			context.takeScreenshot("robot_working_night");
			context.waitTicks(40);
			context.takeScreenshot("robot_working_night_2");
			world.getServer().runCommand("time set noon");
			context.waitTicks(40);
			world.getServer().runCommand("tp @p 8.5 201.2 3.2 180 12");
			context.takeScreenshot("robot_working_day");

			// GUI auf Deutsch (Spielsprache der Entwickler): Sprache umstellen und Ressourcen neu laden
			context.runOnClient(client -> {
				client.options.languageCode = "de_de";
				client.getLanguageManager().setSelected("de_de");
				client.reloadResourcePacks();
			});
			context.waitTicks(120);
			// GUI: Steuerung
			world.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				var robot = server.overworld().getEntitiesOfClass(DrillRobotEntity.class, new net.minecraft.world.phys.AABB(-50, 150, -50, 50, 250, 50)).getFirst();
				// Filter fuer den Screenshot: Bruchstein und Andesit aussortieren
				robot.getInventories().filter().setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE));
				robot.getInventories().filter().setItem(1, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ANDESITE));
				robot.getController().toggleFilter();
				player.openMenu(robot);
			});
			context.waitForScreen(de.bohrroboter.client.screen.DrillRobotScreen.class);
			context.waitTicks(5);
			context.takeScreenshot("gui_inventory");
			context.clickScreenButton("gui.bohrroboter.tab.control");
			context.waitTicks(5);
			context.takeScreenshot("gui_control");
			context.clickScreenButton("gui.bohrroboter.tab.supply");
			context.waitTicks(5);
			context.takeScreenshot("gui_inventory_tab");
			// Infofeld "i": Mauszeiger darueber, Tooltip erscheint nach kurzer Zeit (Fenster 1280x720, Skalierung 3)
			context.getInput().setCursorPos(870, 39);
			context.waitTicks(40);
			context.takeScreenshot("gui_info_supply");
			context.getInput().setCursorPos(100, 600);
			context.clickScreenButton("gui.bohrroboter.tab.options");
			context.getInput().setCursorPos(100, 600);
			context.waitTicks(10);
			context.takeScreenshot("gui_options");
			context.getInput().setCursorPos(516, 318); // Schalter "Brücken"
			context.waitTicks(40);
			context.takeScreenshot("gui_tooltip_bridges");
			// Abbiegen vormerken: gelb markierter Knopf
			context.clickScreenButton("gui.bohrroboter.tab.control");
			context.clickScreenButton("gui.bohrroboter.button.turn_left");
			context.waitTicks(5);
			context.takeScreenshot("gui_control_turn");
			context.getInput().setCursorPos(870, 39);
			context.waitTicks(40);
			context.takeScreenshot("gui_info_control");
		}
	}
}
