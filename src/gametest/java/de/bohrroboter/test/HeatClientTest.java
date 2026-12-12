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
import net.minecraft.world.phys.AABB;

/** Versuch: Gluehende Bohrspitze (heiss, nachgluehend, kalt) als Screenshots. Nur ./gradlew runClientGameTest. */
public class HeatClientTest implements FabricClientGameTest {
	private static DrillRobotEntity robot(TestSingleplayerContext world) {
		DrillRobotEntity[] out = new DrillRobotEntity[1];
		world.getServer().runOnServer(server ->
				out[0] = server.overworld().getEntitiesOfClass(DrillRobotEntity.class, new AABB(-80, 150, -80, 80, 250, 80)).getFirst());
		return out[0];
	}

	/** Stellt den Spieler schraeg vor den Bohrkopf und blickt auf ihn. */
	private static void look(TestSingleplayerContext world) {
		DrillRobotEntity r = robot(world);
		double x = r.getX() - 0.5;
		double z = r.getZ() + 1.7;
		world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f 222 58", x, r.getY() + 2.4, z));
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("time set 14000");
			world.getServer().runCommand("fill 0 199 -10 40 199 10 smooth_stone");
			world.getServer().runCommand("fill 0 200 -10 40 210 10 air");
			world.getServer().runCommand("fill 17 200 -1 38 202 1 stone");
			world.getServer().runCommand("tp @p 5 200 3 90 0");
			context.waitTicks(20);
			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				BohrConfig heatConfig = new BohrConfig();
				heatConfig.coolDownSeconds = 600.0; // Hitze haelt fuer die Fotos
				heatConfig.miningSpeedFactor = 0.001;
				BohrConfig.set(heatConfig);
				DrillRobotEntity robot = DrillRobotItem.place(level, new BlockPos(7, 200, 0), Direction.EAST, new ItemStack(ModItems.DRILL_ROBOT));
				robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
				robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL, 8));
				robot.getController().setFuelTicks(1000, 1600);
			});
			context.waitTicks(10);
			look(world);
			context.waitTicks(5);
			context.takeScreenshot("heat_0_kalt");
			String[] names = { "heat_1_50", "heat_2_70", "heat_3_85", "heat_4_ueberhitzt" };
			float[] heats = { 0.5F, 0.7F, 0.85F, 1.0F };
			for (int i = 0; i < names.length; i++) {
				final float h = heats[i];
				world.getServer().runOnServer(server -> robot(world).getController().setHeatForTest(h, h >= 1.0F));
				context.waitTicks(40); // Anzeige gleitet auf den Serverwert
				look(world);
				context.waitTicks(5);
				context.takeScreenshot(names[i]);
			}
			// Menue "Steuerung" im Zustand Ueberhitzt
			world.getServer().runOnServer(server -> {
				DrillRobotEntity r = robot(world);
				r.getController().start();
				var player = server.getPlayerList().getPlayers().getFirst();
				player.openMenu(r);
			});
			context.waitForScreen(de.bohrroboter.client.screen.DrillRobotScreen.class);
			context.clickScreenButton("gui.bohrroboter.tab.control");
			context.waitTicks(10);
			context.takeScreenshot("heat_5_gui_ueberhitzt");
		}
	}
}
