package de.bohrroboter.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * Rechnet den Tunnelquerschnitt in Weltkoordinaten um. Die Lage wird durch den Block unten in der Mitte
 * ({@code bottomCenter}) und die Fahrtrichtung beschrieben. Bei gerader Breite liegt die Mitte in der
 * linken der beiden mittleren Spalten (aus Sicht der Fahrtrichtung).
 */
public final class TunnelGeometry {
	private TunnelGeometry() {
	}

	private static int firstOffset(int width) {
		return -((width - 1) / 2);
	}

	/** Querschnitt der Lage, von oben nach unten und von links nach rechts. */
	public static List<BlockPos> crossSection(BlockPos bottomCenter, Direction facing, int width, int height) {
		return cells(bottomCenter, facing, firstOffset(width), firstOffset(width) + width - 1, 0, height - 1, false, width, height);
	}

	/** Alle Felder 1 Block um den Querschnitt (Boden, Decke, Waende), ohne den Querschnitt selbst. */
	public static List<BlockPos> ring(BlockPos bottomCenter, Direction facing, int width, int height) {
		int from = firstOffset(width);
		return cells(bottomCenter, facing, from - 1, from + width, -1, height, true, width, height);
	}

	private static List<BlockPos> cells(BlockPos base, Direction facing, int fromSide, int toSide, int fromY, int toY,
			boolean onlyOutside, int width, int height) {
		Direction right = facing.getClockWise();
		int innerFrom = firstOffset(width);
		List<BlockPos> result = new ArrayList<>();
		for (int y = toY; y >= fromY; y--) {
			for (int side = fromSide; side <= toSide; side++) {
				boolean inside = side >= innerFrom && side < innerFrom + width && y >= 0 && y < height;
				if (onlyOutside && inside) {
					continue;
				}
				result.add(base.above(y).relative(right, side));
			}
		}
		return result;
	}

	/** Bodenreihe unter dem Querschnitt (y-1), nur die Breite des Tunnels. */
	public static List<BlockPos> floor(BlockPos bottomCenter, Direction facing, int width) {
		Direction right = facing.getClockWise();
		int from = firstOffset(width);
		List<BlockPos> result = new ArrayList<>();
		for (int side = from; side < from + width; side++) {
			result.add(bottomCenter.below().relative(right, side));
		}
		return result;
	}

	/** Seitenwaende links und rechts des Querschnitts, von unten bis {@code wallHeight} Bloecke hoch. */
	public static List<BlockPos> walls(BlockPos bottomCenter, Direction facing, int width, int wallHeight) {
		Direction right = facing.getClockWise();
		int from = firstOffset(width);
		List<BlockPos> result = new ArrayList<>();
		for (int y = 0; y < wallHeight; y++) {
			result.add(bottomCenter.above(y).relative(right, from - 1));
			result.add(bottomCenter.above(y).relative(right, from + width));
		}
		return result;
	}

	/** Deckenreihe ueber dem Querschnitt, nur die Breite des Tunnels. */
	public static List<BlockPos> ceiling(BlockPos bottomCenter, Direction facing, int width, int height) {
		Direction right = facing.getClockWise();
		int from = firstOffset(width);
		List<BlockPos> result = new ArrayList<>();
		for (int side = from; side < from + width; side++) {
			result.add(bottomCenter.above(height).relative(right, side));
		}
		return result;
	}
}
