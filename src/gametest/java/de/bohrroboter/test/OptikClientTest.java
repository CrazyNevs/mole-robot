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

/** Screenshots fuer die Optik-Funde (Kisten hinten, Bohrkopf vorn). Nur ./gradlew runClientGameTest. */
public class OptikClientTest implements FabricClientGameTest {
	private static DrillRobotEntity robot(TestSingleplayerContext world) {
		DrillRobotEntity[] out = new DrillRobotEntity[1];
		world.getServer().runOnServer(server ->
				out[0] = server.overworld().getEntitiesOfClass(DrillRobotEntity.class, new AABB(-80, 150, -80, 80, 250, 80)).getFirst());
		return out[0];
	}

	private static void cam(TestSingleplayerContext world, double dx, double dy, double dz, float yaw, float pitch) {
		DrillRobotEntity r = robot(world);
		world.getServer().runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f %.1f %.1f", r.getX() + dx, r.getY() + dy, r.getZ() + dz, yaw, pitch));
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("gamemode creative @a");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("fill 0 199 -10 40 199 10 smooth_stone");
			world.getServer().runCommand("fill 0 200 -10 40 210 10 air");
			world.getServer().runCommand("fill 17 200 -1 38 202 1 stone");
			world.getServer().runCommand("tp @p 5 200 3 90 0");
			context.waitTicks(20);
			world.getServer().runOnServer(server -> {
				ServerLevel level = server.overworld();
				BohrConfig.set(new BohrConfig());
				DrillRobotEntity robot = DrillRobotItem.place(level, new BlockPos(7, 200, 0), Direction.EAST, new ItemStack(ModItems.DRILL_ROBOT));
				robot.getInventories().supply().setItem(0, new ItemStack(Items.IRON_PICKAXE));
				robot.getInventories().fuel().setItem(0, new ItemStack(Items.COAL, 16));
			});
			context.waitTicks(10);
			cam(world, 2.0, 0.9, 1.5, 143, 14);
			context.waitTicks(5);
			context.takeScreenshot("bohrer_1_sprenkel");
			cam(world, 1.9, 0.3, 0.2, 100, 6);
			context.waitTicks(5);
			context.takeScreenshot("bohrer_2_nah");
			world.getServer().runOnServer(server -> robot(world).getController().start());
			context.waitTicks(300);
			cam(world, 2.0, 0.9, 1.5, 143, 14);
			context.waitTicks(5);
			context.takeScreenshot("bohrer_3_nach_15s");
			context.waitTicks(200);
			cam(world, 2.0, 0.9, 1.5, 143, 14);
			context.waitTicks(5);
			context.takeScreenshot("bohrer_4_nach_25s");
		}
	}
}
