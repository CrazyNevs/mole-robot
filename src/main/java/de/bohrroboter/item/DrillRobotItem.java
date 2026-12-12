package de.bohrroboter.item;

import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.registry.ModComponents;
import de.bohrroboter.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Das Roboter-Item. Rechtsklick auf einen Block setzt den Roboter; Blickrichtung des Spielers
 * bestimmt die Fahrtrichtung. Der Inhalt beider Kisten steckt in der Data Component
 * {@link ModComponents#ROBOT_CONTENTS}.
 */
public class DrillRobotItem extends Item {
	public DrillRobotItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos clicked = context.getClickedPos();
		BlockState clickedState = level.getBlockState(clicked);
		// Auf eine Schiene gesetzt steht der Roboter in der Schienenzelle auf dem Boden darunter, er schwebt nicht darueber.
		boolean onRail = clickedState.is(BlockTags.RAILS) && context.getClickedFace() == Direction.UP;
		BlockPos base = clickedState.canBeReplaced() || onRail ? clicked : clicked.relative(context.getClickedFace());
		ItemStack stack = context.getItemInHand();
		DrillRobotEntity robot = place(serverLevel, base, context.getHorizontalDirection(), stack);
		if (robot == null) {
			return InteractionResult.FAIL;
		}
		if (context.getPlayer() != null) {
			robot.setOwnerId(context.getPlayer().getUUID());
		}
		stack.consume(1, context.getPlayer());
		return InteractionResult.SUCCESS;
	}

	/**
	 * Setzt einen Roboter in die Welt. {@code base} ist der hintere der beiden Bloecke, der vordere liegt
	 * eine Position weiter in Blickrichtung {@code facing}.
	 *
	 * @return der neue Roboter, oder {@code null}, wenn der Platz (2x1x1) nicht frei ist
	 */
	public static @Nullable DrillRobotEntity place(ServerLevel level, BlockPos base, Direction facing, ItemStack stack) {
		DrillRobotEntity robot = ModEntities.DRILL_ROBOT.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (robot == null) {
			return null;
		}
		// Entity-Position = Mitte der beiden Bloecke
		robot.setFacing(facing);
		robot.snapTo(base.getX() + 0.5 + facing.getStepX() * 0.5, base.getY(), base.getZ() + 0.5 + facing.getStepZ() * 0.5,
				facing.toYRot(), 0.0F);
		AABB box = robot.getBoundingBox();
		if (!level.noCollision(box)) {
			return null;
		}
		RobotContents contents = stack.get(ModComponents.ROBOT_CONTENTS);
		if (contents != null) {
			robot.getInventories().fromContents(contents);
		}
		Integer packed = stack.get(ModComponents.ROBOT_SETTINGS);
		if (packed != null) {
			robot.getController().setSettings(de.bohrroboter.logic.RobotSettings.unpack(packed));
		}
		// Name: eigener Name (Amboss/Namensschild) vor Nummer; ohne beides bekommt der Roboter die naechste Nummer der Welt
		Component ownName = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
		Integer number = stack.get(ModComponents.ROBOT_NUMBER);
		robot.setIdentity(ownName, ownName != null ? 0 : number != null ? number : de.bohrroboter.logic.RobotCounter.next(level));
		level.addFreshEntity(robot);
		level.playSound(null, robot.getX(), robot.getY(), robot.getZ(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 1.0F, 1.0F);
		level.gameEvent(null, GameEvent.ENTITY_PLACE, base);
		return robot;
	}

	@Override
	@SuppressWarnings("deprecation")
	public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
			Consumer<Component> builder, TooltipFlag flag) {
		RobotContents contents = stack.get(ModComponents.ROBOT_CONTENTS);
		if (contents != null && !contents.isEmpty()) {
			builder.accept(Component.translatable("item.bohrroboter.drill_robot.tooltip.yield",
					RobotContents.countStacks(contents.yield())).withStyle(ChatFormatting.GRAY));
			builder.accept(Component.translatable("item.bohrroboter.drill_robot.tooltip.supply",
					RobotContents.countStacks(contents.supply())).withStyle(ChatFormatting.GRAY));
		}
	}
}
