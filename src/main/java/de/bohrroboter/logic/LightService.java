package de.bohrroboter.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Licht am Roboter. Vanilla kennt kein dynamisches Licht fuer Entities (Lichtquellen sind immer Bloecke),
 * deshalb folgt dem Roboter ein unsichtbarer Lichtblock ({@code minecraft:light}) im Feld ueber seiner Mitte.
 * Der Block wandert mit, solange der Roboter arbeitet, und verschwindet beim Anhalten, Einsammeln und Entfernen.
 *
 * Nur ein Feld, das gerade Luft (oder schon unser Licht) ist, wird belegt; fremde Bloecke werden nie ersetzt.
 * Die Position wird im Roboter gespeichert, damit ein Rest nach dem Neuladen wieder aufgeraeumt wird.
 */
public final class LightService {
	private LightService() {
	}

	/**
	 * Felder ueber den beiden belegten Bloecken des Roboters bei {@code x, y, z} (Mitte der beiden Bloecke) in der
	 * Reihenfolge vorne, hinten. Das erste freie Feld bekommt das Licht.
	 */
	public static List<BlockPos> cellsFor(double x, double y, double z, Direction facing) {
		BlockPos front = BlockPos.containing(x + facing.getStepX() * 0.5, y + 1.0, z + facing.getStepZ() * 0.5);
		BlockPos rear = BlockPos.containing(x - facing.getStepX() * 0.5, y + 1.0, z - facing.getStepZ() * 0.5);
		return front.equals(rear) ? List.of(front) : List.of(front, rear);
	}

	/**
	 * Zieht das Licht nach. {@code current} ist das bisherige Lichtfeld (oder null), {@code candidates} die moeglichen
	 * Felder (leer fuer "aus"). Liefert das neue Lichtfeld oder null, wenn gerade keines frei ist.
	 */
	public static @Nullable BlockPos update(ServerLevel level, @Nullable BlockPos current, List<BlockPos> candidates, int lightLevel) {
		if (lightLevel <= 0) {
			candidates = List.of();
		}
		// Bleibt das bisherige Licht an einer erlaubten Stelle, wird es nur bei Bedarf im Pegel nachgezogen.
		if (current != null && candidates.contains(current) && level.isLoaded(current)) {
			BlockState state = level.getBlockState(current);
			if (state.is(Blocks.LIGHT) && state.getValue(LightBlock.LEVEL) == lightLevel) {
				return current;
			}
		}
		for (BlockPos wanted : candidates) {
			if (level.isLoaded(wanted) && (level.getBlockState(wanted).isAir() || wanted.equals(current) && level.getBlockState(wanted).is(Blocks.LIGHT))) {
				if (!wanted.equals(current)) {
					remove(level, current);
				}
				level.setBlock(wanted, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lightLevel), Block.UPDATE_CLIENTS);
				return wanted;
			}
		}
		remove(level, current);
		return null;
	}

	/** Entfernt den Lichtblock an {@code pos}, falls dort noch unserer steht (andere Bloecke bleiben unberuehrt). */
	public static void remove(ServerLevel level, @Nullable BlockPos pos) {
		if (pos != null && level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.LIGHT)) {
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
		}
	}
}
