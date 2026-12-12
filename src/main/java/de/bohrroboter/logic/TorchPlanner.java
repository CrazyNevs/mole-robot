package de.bohrroboter.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Plant sparsame Fackeln. Seit Minecraft 1.18 spawnen feindliche Mobs im Overworld nur noch bei Blocklicht 0
 * (Minecraft Wiki, "Light" und "Spawn"); es genuegt also, dass im Tunnel nirgends Blocklicht 0 herrscht. Eine Fackel
 * leuchtet mit 14 und verliert pro Block Weg (Summe der Schritte in alle Richtungen, nicht durch Waende) eine Stufe.
 * Daraus ergibt sich der groesste sinnvolle Abstand je Tunnelbreite.
 */
public final class TorchPlanner {
	/** Lichtstufe einer Fackel. */
	private static final int TORCH_LIGHT = 14;
	/** Ab dieser Lichtstufe zaehlt ein Block als Lichtquelle (Fackel 14, Laterne 15, Glowstone 15; Redstone-Fackel 7 zaehlt nicht; Lava und Feuer zaehlen nicht, sie verschwinden wieder). */
	private static final int SOURCE_EMISSION = 10;
	/** Ab dieser Breite kommen Fackeln an beide Waende, damit die Mitte nicht dunkel wird. */
	private static final int BOTH_WALLS_FROM = 6;

	private TorchPlanner() {
	}

	public static boolean bothWalls(int width) {
		return width >= BOTH_WALLS_FROM;
	}

	/**
	 * Groesster Abstand zweier Fackelstellen entlang des Tunnels in Bloecken, bei dem auf dem Boden ueberall mindestens
	 * Blocklicht {@code minLight} herrscht. Der dunkelste Punkt liegt in der Mitte zwischen zwei Fackeln an der
	 * gegenueberliegenden Wand.
	 */
	public static int spacing(int width, int minLight) {
		int lateral = bothWalls(width) ? width / 2 : width - 1;
		int half = TORCH_LIGHT - Math.max(1, minLight) - 1 - lateral; // 1 = Hoehe der Fackel ueber dem Boden
		return Math.max(4, 2 * half);
	}

	/**
	 * true, wenn im Querschnitt des Tunnels (Breite ab {@code first} Spalten rechts der Mitte, Hoehe) bis zu
	 * {@code spacing - 1} Felder vor oder hinter {@code cell} eine Lichtquelle liegt. Der Lichtblock des Roboters zaehlt nicht.
	 */
	public static boolean lightNearby(ServerLevel level, BlockPos cell, Direction moveDir, Direction right, int first, int width, int height, int spacing) {
		if (sliceHasLight(level, cell, right, first, width, height)) {
			return true;
		}
		// In beide Richtungen scheibenweise, solange der Tunnel (begehbares Feld mit Boden) weitergeht; Fels und Abgruende beenden die Suche.
		for (Direction dir : new Direction[] { moveDir, moveDir.getOpposite() }) {
			for (int a = 1; a < spacing; a++) {
				BlockPos along = cell.relative(dir, a);
				if (!sliceOpen(level, along, right, first, width)) {
					break;
				}
				if (sliceHasLight(level, along, right, first, width, height)) {
					return true;
				}
			}
		}
		return false;
	}

	/** true, wenn die Scheibe quer zum Tunnel mindestens ein begehbares Feld mit festem Boden darunter hat (der Tunnel geht dort weiter). */
	private static boolean sliceOpen(ServerLevel level, BlockPos along, Direction right, int first, int width) {
		for (int l = first; l < first + width; l++) {
			BlockPos pos = along.relative(right, l);
			if (!level.isLoaded(pos)) {
				return false;
			}
			if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
					&& level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
				return true;
			}
		}
		return false;
	}

	private static boolean sliceHasLight(ServerLevel level, BlockPos along, Direction right, int first, int width, int height) {
		// Eine Spalte mehr je Seite: Auf Bruecken steht die Fackel oben auf der Seitenwand, ausserhalb des Querschnitts.
		for (int l = first - 1; l <= first + width; l++) {
			for (int y = 0; y < height; y++) {
				BlockPos pos = along.relative(right, l).above(y);
				if (!level.isLoaded(pos)) {
					continue;
				}
				BlockState state = level.getBlockState(pos);
				if (state.getLightEmission() >= SOURCE_EMISSION && state.getFluidState().isEmpty()
						&& !state.is(Blocks.LIGHT) && !state.is(net.minecraft.tags.BlockTags.FIRE)) {
					return true;
				}
			}
		}
		return false;
	}
}
