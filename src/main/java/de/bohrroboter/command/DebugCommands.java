package de.bohrroboter.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.IntegerArgument;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.logic.DebugMode;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Operator-Befehl "/bohrroboter debug ..." (F-033). Der Debug-Modus ist serverweit, nie gespeichert und
 * beim Start immer aus.
 */
public final class DebugCommands {
	private static final double ROBOT_RADIUS = 10.0;

	private DebugCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> registerTo(dispatcher));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> DebugMode.reset());
	}

	static void registerTo(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("bohrroboter")
			.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
			.then(Commands.literal("debug")
				.then(Commands.literal("on").executes(c -> {
					DebugMode.setEnabled(true);
					c.getSource().sendSuccess(() -> Component.translatable("bohrroboter.debug.on"), true);
					return 1;
				}))
				.then(Commands.literal("off").executes(c -> {
					DebugMode.setEnabled(false);
					c.getSource().sendSuccess(() -> Component.translatable("bohrroboter.debug.off"), true);
					return 1;
				}))
				.then(Commands.literal("status").executes(c -> {
					c.getSource().sendSuccess(() -> Component.translatable("bohrroboter.debug.status",
						Component.translatable(DebugMode.isEnabled() ? "bohrroboter.debug.state_on" : "bohrroboter.debug.state_off"),
						DebugMode.fuelFactor(), DebugMode.wearFactor()), false);
					return 1;
				}))
				.then(Commands.literal("fuel").then(Commands.argument("faktor", IntegerArgument.integer(1, DebugMode.MAX_FACTOR))
					.executes(c -> setFactor(c.getSource(), true, IntegerArgument.getInteger(c, "faktor")))))
				.then(Commands.literal("wear").then(Commands.argument("faktor", IntegerArgument.integer(1, DebugMode.MAX_FACTOR))
					.executes(c -> setFactor(c.getSource(), false, IntegerArgument.getInteger(c, "faktor")))))
				.then(Commands.literal("testcase").then(Commands.literal("pickaxe_nearly_broken").executes(c -> {
					CommandSourceStack source = c.getSource();
					if (!DebugMode.isEnabled()) {
						source.sendFailure(Component.translatable("bohrroboter.debug.needs_on"));
						return 0;
					}
					AABB area = new AABB(source.getPosition(), source.getPosition()).inflate(ROBOT_RADIUS);
					DrillRobotEntity robot = source.getLevel().getEntitiesOfClass(DrillRobotEntity.class, area).stream().findFirst().orElse(null);
					if (robot == null || !nearlyBreakPickaxe(robot)) {
						source.sendFailure(Component.translatable("bohrroboter.debug.no_target"));
						return 0;
					}
					source.sendSuccess(() -> Component.translatable("bohrroboter.debug.pickaxe_done"), true);
					return 1;
				})))));
	}

	private static int setFactor(CommandSourceStack source, boolean fuel, int factor) {
		if (!DebugMode.isEnabled()) {
			source.sendFailure(Component.translatable("bohrroboter.debug.needs_on"));
			return 0;
		}
		if (fuel) {
			DebugMode.setFuelFactor(factor);
		} else {
			DebugMode.setWearFactor(factor);
		}
		source.sendSuccess(() -> Component.translatable("bohrroboter.debug.status",
			Component.translatable("bohrroboter.debug.state_on"), DebugMode.fuelFactor(), DebugMode.wearFactor()), true);
		return 1;
	}

	/** Testfall: die erste Spitzhacke in der Versorgungskiste hat nur noch 1 Haltbarkeitspunkt. */
	public static boolean nearlyBreakPickaxe(DrillRobotEntity robot) {
		Container supply = robot.getInventories().supply();
		for (int i = 0; i < supply.getContainerSize(); i++) {
			ItemStack stack = supply.getItem(i);
			if (stack.isDamageableItem() && stack.is(net.minecraft.tags.ItemTags.PICKAXES)) {
				stack.setDamageValue(stack.getMaxDamage() - 1);
				supply.setChanged();
				return true;
			}
		}
		return false;
	}
}
