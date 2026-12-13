package de.bohrroboter.logic;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Baublöcke aus der Versorgungskiste setzen (Bruecken, Abdichten, Loecher). Jeder gesetzte Block kostet genau
 * ein Item aus der Kiste, es entsteht nichts aus dem Nichts.
 */
public final class BuildService {
	public static final TagKey<Item> BUILDING_BLOCKS =
			TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("bohrroboter", "building_blocks"));
	/** Vollblöcke, die nie als Baumaterial dienen: Erze, Wertvolles (Metall-/Edelsteinblöcke), Spezialblöcke. */
	public static final TagKey<Item> NEVER_BUILDING_BLOCKS =
			TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("bohrroboter", "never_building_blocks"));
	public static final TagKey<Item> GLASS_BLOCKS =
			TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("bohrroboter", "glass_blocks"));

	/** Billige Steine, die der Roboter als Notbehelf aus der Ertragskiste verbauen darf (nie Erze, Kuehlmittel oder Wertvolles). */
	public static final TagKey<Item> CHEAP_FILL_BLOCKS =
			TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("bohrroboter", "cheap_fill_blocks"));

	private BuildService() {
	}

	private static boolean isGlass(ItemStack stack) {
		return stack.getItem() instanceof BlockItem && stack.is(GLASS_BLOCKS);
	}

	/**
	 * Erlaubter Baublock: im Tag {@code bohrroboter:building_blocks} oder in der Config-Liste {@code extraBuildBlocks}.
	 * Nie verbaut werden fallende Bloecke (Sand, Kies), Bloecke mit Blockentity (Kisten, Spawner) und Bloecke ohne
	 * voll tragende Form; Erze und Wertvolles stehen in keiner der Listen.
	 */
	/** Nur fuer Tests (die Pruefung selbst ist paketintern). */
	public static boolean isBuildingForTest(ItemStack stack) {
		return isBuilding(stack);
	}

	static boolean isBuilding(ItemStack stack) {
		return isBuilding(stack, de.bohrroboter.config.BohrConfig.get());
	}

	static boolean isBuilding(ItemStack stack, de.bohrroboter.config.BohrConfig config) {
		if (!(stack.getItem() instanceof BlockItem blockItem)) {
			return false;
		}
		// Kuehlmittel (Eis, Packeis, Blaueis, Schneeblock) wird nie verbaut, auch nicht ueber extraBuildBlocks.
		if (config.coolants.containsKey(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())) {
			return false;
		}
		Block block = blockItem.getBlock();
		if (block instanceof net.minecraft.world.level.block.FallingBlock || block.defaultBlockState().hasBlockEntity()
				|| !block.defaultBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) {
			return false;
		}
		// Jeder normale Vollblock (auch Holzbretter fuer Holzbruecken, glatter Stein usw.), ausser Glas und der Sperrliste.
		// Die Config-Liste extraBuildBlocks hebt die Sperrliste auf (nicht die Regeln oben: kein Fallen, kein Behaelter).
		return config.extraBuildBlocks.contains(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
				|| !isGlass(stack) && !stack.is(NEVER_BUILDING_BLOCKS);
	}

	/** Gleichwertige Items beim "passenden Material": Stein kommt als Bruchstein aus dem Abbau, Tiefenschiefer als Bruch-Tiefenschiefer usw. */
	private static boolean matches(ItemStack stack, @Nullable Item preferred) {
		if (preferred == null) {
			return true;
		}
		if (stack.is(preferred)) {
			return true;
		}
		Item alt = EQUIVALENT.get(preferred);
		return alt != null && stack.is(alt);
	}

	private static final Map<Item, Item> EQUIVALENT = new HashMap<>();
	static {
		pair(net.minecraft.world.item.Items.STONE, net.minecraft.world.item.Items.COBBLESTONE);
		pair(net.minecraft.world.item.Items.DEEPSLATE, net.minecraft.world.item.Items.COBBLED_DEEPSLATE);
		pair(net.minecraft.world.item.Items.STONE_BRICKS, net.minecraft.world.item.Items.STONE);
		pair(net.minecraft.world.item.Items.GRASS_BLOCK, net.minecraft.world.item.Items.DIRT);
	}

	private static void pair(Item a, Item b) {
		EQUIVALENT.put(a, b);
		EQUIVALENT.putIfAbsent(b, a);
	}

	/**
	 * Platz des Baublocks, den der Roboter nimmt, oder -1. Reihenfolge: ein gewuenschtes Item (Material der Umgebung),
	 * dann Glas (wenn bevorzugt), dann normale Baublöcke, dann Glas.
	 */
	public static int findSlot(Container supply, boolean preferGlass, @Nullable Item preferred) {
		if (preferred != null) {
			for (int i = 0; i < supply.getContainerSize(); i++) {
				ItemStack stack = supply.getItem(i);
				if (!stack.isEmpty() && stack.is(preferred) && isBuilding(stack)) {
					return i;
				}
			}
		}
		for (int pass = 0; pass < 2; pass++) {
			boolean glassPass = preferGlass ? pass == 0 : pass == 1;
			for (int i = 0; i < supply.getContainerSize(); i++) {
				ItemStack stack = supply.getItem(i);
				if (!stack.isEmpty() && (glassPass ? isGlass(stack) : isBuilding(stack))) {
					return i;
				}
			}
		}
		return -1;
	}

	/**
	 * Setzt einen Block gegen eine Fluessigkeit (Ring um Wasser oder Lava). Mit "Glastunnel" zuerst Glas aus der
	 * Versorgungskiste (man sieht, was dahinter ist), sonst normale Baublocke, Glas nur als letzte Moeglichkeit.
	 */
	public static boolean placeSeal(ServerLevel level, Container supply, BlockPos pos, boolean glassTunnel) {
		return place(level, supply, pos, glassTunnel, null);
	}

	/**
	 * Setzt einen normalen Baublock (nie Glas) fuer Bruecken und Loecher in Wand, Decke und Boden. Er soll zur Umgebung
	 * passen ({@code preferred}, meist der haeufigste Nachbarblock). Reihenfolge: zuerst die Baukiste {@code build}; dann bei {@code yieldFirst} (Loecher
	 * schliessen) zuerst ein passender Block aus der Ertragskiste, dann die Versorgungskiste (passend, dann beliebig);
	 * sonst (Bruecken) zuerst die Versorgungskiste, danach ein billiger Stein aus der Ertragskiste. Aus der Ertragskiste
	 * werden nur Bloecke des Tags {@code bohrroboter:cheap_fill_blocks} genommen; Kuehlmittel nie.
	 * Liefert false, wenn nichts da ist: der Roboter muss dann anhalten.
	 */
	public static boolean placeBuild(ServerLevel level, @Nullable Container build, Container supply, @Nullable Container yield, BlockPos pos,
			@Nullable Item preferred, boolean yieldFirst, de.bohrroboter.config.BohrConfig config) {
		// Baukiste zuerst: die Bloecke, die der Spieler bewusst als Baumaterial hineingelegt hat.
		if (build != null && placeFrom(level, build, pos, preferred, false, false, config)) {
			return true;
		}
		boolean useYield = yield != null && config.buildFromYield;
		// Ertragskiste: nur billige Steine (Tag cheap_fill_blocks), passendes Material zuerst, dann beliebiger billiger Stein.
		if (useYield && yieldFirst && placeFrom(level, yield, pos, preferred, true, true, config)) {
			return true;
		}
		if (placeFrom(level, supply, pos, preferred, false, false, config)) {
			return true;
		}
		return useYield && (placeFrom(level, yield, pos, preferred, true, true, config)
				|| placeFrom(level, yield, pos, null, false, true, config));
	}

	/** Setzt einen erlaubten Baublock aus {@code from}; {@code strict}: nur passendes Material, sonst erst passendes, dann beliebiges. */
	private static boolean placeFrom(ServerLevel level, Container from, BlockPos pos, @Nullable Item preferred, boolean strict,
			boolean cheapOnly, de.bohrroboter.config.BohrConfig config) {
		int slot = -1;
		for (int pass = 0; pass < 2 && slot < 0; pass++) {
			if (pass == 1 && (strict || preferred == null)) {
				break;
			}
			for (int i = 0; i < from.getContainerSize(); i++) {
				ItemStack stack = from.getItem(i);
				if (!stack.isEmpty() && isBuilding(stack, config) && (!cheapOnly || stack.is(CHEAP_FILL_BLOCKS)) && (pass == 1 || matches(stack, preferred) && preferred != null || preferred == null)) {
					slot = i;
					break;
				}
			}
		}
		if (slot < 0) {
			return false;
		}
		ItemStack stack = from.getItem(slot);
		level.setBlock(pos, ((BlockItem) stack.getItem()).getBlock().defaultBlockState(), Block.UPDATE_ALL);
		stack.shrink(1);
		from.setChanged();
		return true;
	}

	/**
	 * Setzt einen normalen Baublock (nie Glas) aus der Versorgungskiste auf {@code pos}, wenn das Feld frei ist.
	 * Liefert false, wenn das Feld belegt ist oder kein Baublock in der Kiste liegt.
	 */
	public static boolean placePlain(ServerLevel level, Container supply, BlockPos pos) {
		BlockState there = level.getBlockState(pos);
		if (!(there.isAir() || there.canBeReplaced()) || there.getBlock() instanceof LiquidBlock || !there.getFluidState().isEmpty()) {
			return false;
		}
		for (int i = 0; i < supply.getContainerSize(); i++) {
			ItemStack stack = supply.getItem(i);
			if (!stack.isEmpty() && isBuilding(stack)) {
				level.setBlock(pos, ((BlockItem) stack.getItem()).getBlock().defaultBlockState(), Block.UPDATE_ALL);
				stack.shrink(1);
				supply.setChanged();
				return true;
			}
		}
		return false;
	}

	/** Nimmt einen Baublock aus der Kiste, ohne ihn zu setzen (z. B. "Block setzen und wieder abbauen"). */
	public static boolean consume(Container supply, boolean preferGlass) {
		int slot = findSlot(supply, preferGlass, null);
		if (slot < 0) {
			return false;
		}
		supply.getItem(slot).shrink(1);
		supply.setChanged();
		return true;
	}

	/** Setzt einen Baublock an {@code pos}. Liefert false, wenn kein Baublock in der Kiste ist. */
	public static boolean place(ServerLevel level, Container supply, BlockPos pos, boolean preferGlass, @Nullable Item preferred) {
		int slot = findSlot(supply, preferGlass, preferred);
		if (slot < 0) {
			return false;
		}
		ItemStack stack = supply.getItem(slot);
		Block block = ((BlockItem) stack.getItem()).getBlock();
		level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
		stack.shrink(1);
		supply.setChanged();
		return true;
	}

	/** Das Item des Blocks, der die meisten festen Nachbarn von {@code pos} stellt (oder null). */
	public static @Nullable Item neighborMaterial(ServerLevel level, BlockPos pos) {
		Map<Item, Integer> counts = new HashMap<>();
		for (Direction d : Direction.values()) {
			BlockPos n = pos.relative(d);
			BlockState state = level.getBlockState(n);
			if (state.isAir() || state.getBlock() instanceof LiquidBlock || !state.isCollisionShapeFullBlock(level, n)) {
				continue;
			}
			counts.merge(state.getBlock().asItem(), 1, Integer::sum);
		}
		Item best = null;
		int bestCount = 0;
		for (Map.Entry<Item, Integer> e : counts.entrySet()) {
			if (e.getValue() > bestCount) {
				best = e.getKey();
				bestCount = e.getValue();
			}
		}
		return best;
	}
}
