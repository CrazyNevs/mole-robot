package de.bohrroboter.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Schienen, Antriebsschienen und Fackeln. Jedes gesetzte Teil kostet genau ein Item aus der Versorgungskiste.
 * Kurven entstehen durch die Vanilla-Verbindungslogik der Schienen ({@code onPlace}), nicht durch eigene Formeln.
 */
public final class RailService {
	/** Was an einer Stelle passiert ist. */
	public enum Result {
		/** Nichts gesetzt (kein Material, Stelle belegt, kein Halt). */
		NONE,
		/** Es lag schon eine Schiene dort oder eine normale wurde gesetzt. */
		NORMAL,
		/** Eine Antriebsschiene mit Stromquelle wurde gesetzt. */
		POWERED
	}

	private RailService() {
	}

	private static int slotOf(Container supply, Item item) {
		for (int i = 0; i < supply.getContainerSize(); i++) {
			ItemStack stack = supply.getItem(i);
			if (!stack.isEmpty() && stack.is(item)) {
				return i;
			}
		}
		return -1;
	}

	private static void take(Container supply, int slot) {
		supply.getItem(slot).shrink(1);
		supply.setChanged();
	}

	/** true, wenn fuer die naechste Stelle ein Teil vorhanden ist: eine normale Schiene oder (wenn faellig) eine Antriebsschiene. */
	public static boolean hasMaterial(Container supply, boolean powered) {
		return slotOf(supply, Items.RAIL) >= 0 || powered && slotOf(supply, Items.POWERED_RAIL) >= 0;
	}

	/**
	 * Legt eine Schiene auf {@code cell}, das Feld, das das Heck gerade verlassen hat.
	 *
	 * @param moveDir  Fahrtrichtung beim Verlassen (bestimmt die Ausrichtung der ersten Schiene)
	 * @param powered  eine Antriebsschiene ist faellig (nicht an einer Kurve)
	 * @param sideCell Feld neben der Schiene fuer eine Redstone-Fackel, oder null (Tunnel nur 1 breit)
	 * @param powerSource "REDSTONE_BLOCK" oder "REDSTONE_TORCH" (siehe Config)
	 */
	public static Result place(ServerLevel level, Container supply, Container yield, BlockPos cell, Direction moveDir,
			boolean powered, @Nullable BlockPos sideCell, String powerSource, boolean gravelBed) {
		BlockState existing = level.getBlockState(cell);
		if (existing.is(BlockTags.RAILS)) {
			return Result.NORMAL; // liegt schon (z. B. beim Fahren durch einen fertigen Tunnel)
		}
		if (!existing.isAir() && !existing.canBeReplaced()) {
			return Result.NONE;
		}
		RailShape shape = moveDir.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
		if (powered && placePowered(level, supply, yield, cell, shape, sideCell, powerSource, gravelBed)) {
			return Result.POWERED;
		}
		int slot = slotOf(supply, Items.RAIL);
		BlockState rail = Blocks.RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE, shape);
		if (slot < 0 || !rail.canSurvive(level, cell)) {
			return Result.NONE;
		}
		if (gravelBed) {
			placeGravelBed(level, supply, yield, cell);
		}
		level.setBlock(cell, rail, Block.UPDATE_ALL);
		take(supply, slot);
		return Result.NORMAL;
	}

	private static boolean placePowered(ServerLevel level, Container supply, Container yield, BlockPos cell, RailShape shape,
			@Nullable BlockPos sideCell, String powerSource, boolean gravelBed) {
		int railSlot = slotOf(supply, Items.POWERED_RAIL);
		BlockState rail = Blocks.POWERED_RAIL.defaultBlockState().setValue(BlockStateProperties.RAIL_SHAPE_STRAIGHT, shape);
		if (railSlot < 0 || !rail.canSurvive(level, cell)) {
			return false;
		}
		boolean torchMode = "REDSTONE_TORCH".equalsIgnoreCase(powerSource);
		if (torchMode) {
			int torchSlot = slotOf(supply, Items.REDSTONE_TORCH);
			if (torchSlot < 0 || sideCell == null) {
				return false;
			}
			BlockState torch = Blocks.REDSTONE_TORCH.defaultBlockState();
			BlockState sideState = level.getBlockState(sideCell);
			if (!(sideState.isAir() || sideState.canBeReplaced()) || !torch.canSurvive(level, sideCell)) {
				return false;
			}
			level.setBlock(sideCell, torch, Block.UPDATE_ALL);
			take(supply, torchSlot);
			if (gravelBed) {
				placeGravelBed(level, supply, yield, cell);
			}
		} else {
			int blockSlot = slotOf(supply, Items.REDSTONE_BLOCK);
			BlockPos floor = cell.below();
			BlockState floorState = level.getBlockState(floor);
			if (blockSlot < 0 || floorState.hasBlockEntity() || floorState.getDestroySpeed(level, floor) < 0.0F
					|| floorState.is(Blocks.REDSTONE_BLOCK)) {
				return false;
			}
			// Der urspruengliche Bodenblock wandert in die Ertragskiste (nichts geht verloren, nichts entsteht).
			BlockEntity be = null;
			List<ItemStack> drops = Block.getDrops(floorState, level, floor, be, null, ItemStack.EMPTY);
			if (!MiningService.fits(yield, drops)) {
				return false;
			}
			level.setBlock(floor, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
			MiningService.insert((net.minecraft.world.SimpleContainer) yield, drops);
			take(supply, blockSlot);
		}
		level.setBlock(cell, rail, Block.UPDATE_ALL);
		take(supply, railSlot);
		return true;
	}

	/**
	 * Schotter: Der Bodenblock unter der Schiene wird durch Kies aus der Versorgungskiste ersetzt (nur wenn Kies da ist).
	 * Der alte Bodenblock wandert in die Ertragskiste. Kein Austausch bei Bloecken mit Inhalt, unzerstoerbaren Bloecken,
	 * vorhandenem Kies/Redstone-Block oder wenn darunter nichts traegt (Kies wuerde fallen).
	 */
	static boolean placeGravelBed(ServerLevel level, Container supply, Container yield, BlockPos railCell) {
		int slot = slotOf(supply, Items.GRAVEL);
		BlockPos floor = railCell.below();
		BlockState floorState = level.getBlockState(floor);
		if (slot < 0 || floorState.is(Blocks.GRAVEL) || floorState.is(Blocks.REDSTONE_BLOCK) || floorState.isAir()
				|| floorState.hasBlockEntity() || floorState.getDestroySpeed(level, floor) < 0.0F
				|| !level.getBlockState(floor.below()).isFaceSturdy(level, floor.below(), Direction.UP)) {
			return false;
		}
		List<ItemStack> drops = Block.getDrops(floorState, level, floor, null, null, ItemStack.EMPTY);
		if (!MiningService.fits(yield, drops)) {
			return false;
		}
		level.setBlock(floor, Blocks.GRAVEL.defaultBlockState(), Block.UPDATE_ALL);
		MiningService.insert((net.minecraft.world.SimpleContainer) yield, drops);
		take(supply, slot);
		return true;
	}

	/** true, wenn mindestens eine Fackel in der Versorgungskiste liegt. */
	public static boolean hasTorch(Container supply) {
		return slotOf(supply, Items.TORCH) >= 0;
	}

	/** Setzt eine Fackel an die Wand von {@code pos} (Luftfeld im Tunnel). {@code wallDir} zeigt von der Wand weg. */
	public static boolean placeTorch(ServerLevel level, Container supply, BlockPos pos, Direction wallDir) {
		int slot = slotOf(supply, Items.TORCH);
		BlockState torch = Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, wallDir);
		BlockState state = level.getBlockState(pos);
		if (slot < 0 || !(state.isAir() || state.canBeReplaced()) || !torch.canSurvive(level, pos)) {
			return false;
		}
		level.setBlock(pos, torch, Block.UPDATE_ALL);
		take(supply, slot);
		return true;
	}

	/** Setzt eine stehende Fackel auf {@code pos} (Luftfeld), z. B. oben auf eine niedrige Bruecken-Seitenwand. */
	public static boolean placeStandingTorch(ServerLevel level, Container supply, BlockPos pos) {
		int slot = slotOf(supply, Items.TORCH);
		BlockState torch = Blocks.TORCH.defaultBlockState();
		BlockState state = level.getBlockState(pos);
		if (slot < 0 || !(state.isAir() || state.canBeReplaced()) || !torch.canSurvive(level, pos)) {
			return false;
		}
		level.setBlock(pos, torch, Block.UPDATE_ALL);
		take(supply, slot);
		return true;
	}
}
