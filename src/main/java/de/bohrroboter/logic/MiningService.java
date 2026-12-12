package de.bohrroboter.logic;

import de.bohrroboter.config.BohrConfig;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SpawnerBlock;
import net.minecraft.world.level.block.TrialSpawnerBlock;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Abbau wie bei einem Spieler (Architekturregel 5): Abbaufortschritt und Drops kommen aus den
 * Vanilla-Methoden, ausgefuehrt mit einem {@link FakePlayer}, der die Spitzhacke "in der Hand" haelt.
 * Phase 4: Werkzeugwahl und Abnutzung (die Abnutzung selbst steht im {@link DrillController}).
 */
public final class MiningService {
	/** Bloecke, die nie abgebaut werden (zusaetzlich zur Config-Blacklist). */
	public static final TagKey<Block> NEVER_MINE =
			TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("bohrroboter", "never_mine"));

	private MiningService() {
	}

	/** true, wenn die Kiste irgendeine Spitzhacke enthaelt. */
	public static boolean hasPickaxe(Container supply) {
		for (int i = 0; i < supply.getContainerSize(); i++) {
			ItemStack stack = supply.getItem(i);
			if (!stack.isEmpty() && stack.is(ItemTags.PICKAXES)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Waehlt die Spitzhacke fuer einen Block (Tierpruefung): Die bisher aktive bleibt, solange sie den Block
	 * abbauen darf; sonst die erste passende in der Kiste. Liefert den Platz oder -1, wenn keine passt.
	 * Blocks ohne Werkzeugpflicht (Erde, Holz ...) baut jede Spitzhacke ab.
	 */
	public static int selectTool(Container supply, BlockState state, int preferred) {
		if (isSuitable(supply, preferred, state)) {
			return preferred;
		}
		for (int i = 0; i < supply.getContainerSize(); i++) {
			if (isSuitable(supply, i, state)) {
				return i;
			}
		}
		return -1;
	}

	private static boolean isSuitable(Container supply, int slot, BlockState state) {
		if (slot < 0 || slot >= supply.getContainerSize()) {
			return false;
		}
		ItemStack stack = supply.getItem(slot);
		return !stack.isEmpty() && stack.is(ItemTags.PICKAXES)
				&& (!state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state) || !needsPickaxe(state));
	}

	/**
	 * true, wenn der Block eine Spitzhacke braucht (Stein, Erz ...). Bloecke wie Schnee, Schneedecke oder Pulverschnee
	 * verlangen fuer Drops eine Schaufel; mit der Spitzhacke gehen sie ohne Drop weg, das ist kein "zu schwach".
	 */
	private static boolean needsPickaxe(BlockState state) {
		return state.is(BlockTags.MINEABLE_WITH_PICKAXE);
	}

	/** Bereitet den Spieler-Stellvertreter vor: Spitzhacke in der Hand, steht "am Boden" an der Roboterposition. */
	public static FakePlayer preparePlayer(ServerLevel level, ItemStack tool, double x, double y, double z) {
		FakePlayer player = FakePlayer.get(level);
		player.setPos(x, y, z);
		player.setOnGround(true);
		// Ein FakePlayer tickt nicht: Die Attribute der Spitzhacke (Effizienz = Abbautempo) muessen wir selbst setzen,
		// sonst bliebe Effizienz wirkungslos. Alte Modifikatoren der vorherigen Spitzhacke zuerst entfernen.
		applyToolModifiers(player, player.getMainHandItem(), false);
		ItemStack hand = tool.copy();
		player.setItemInHand(InteractionHand.MAIN_HAND, hand);
		applyToolModifiers(player, hand, true);
		return player;
	}

	private static void applyToolModifiers(FakePlayer player, ItemStack stack, boolean add) {
		if (stack.isEmpty()) {
			return;
		}
		stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
			AttributeInstance instance = player.getAttributes().getInstance(attribute);
			if (instance != null) {
				instance.removeModifier(modifier.id());
				if (add) {
					instance.addTransientModifier(modifier);
				}
			}
		});
	}

	/** Hindernis-Art fuer einen Block, der nie abgebaut werden darf, oder null, wenn er abbaubar ist. */
	public static @Nullable StopReason obstacle(ServerLevel level, BlockPos pos, BlockState state) {
		if (state.getDestroySpeed(level, pos) < 0.0F || state.is(NEVER_MINE)) {
			return StopReason.UNBREAKABLE;
		}
		String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
		if (BohrConfig.get().blacklist.contains(id)) {
			return StopReason.UNBREAKABLE;
		}
		Block block = state.getBlock();
		if (block instanceof SpawnerBlock || block instanceof TrialSpawnerBlock || block instanceof VaultBlock) {
			return StopReason.CONTAINER_OBSTACLE;
		}
		if (state.hasBlockEntity()) {
			BlockEntity be = level.getBlockEntity(pos);
			if (be instanceof Container) { // jeder Behaelter (auch leer): nicht wegbohren, sondern stoppen und melden
				return StopReason.CONTAINER_OBSTACLE;
			}
		}
		return null;
	}

	/** Drops des Blocks, so wie sie ein Spieler mit dieser Spitzhacke erhielte (Glueck, Behutsamkeit). */
	public static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, FakePlayer player, ItemStack tool) {
		BlockEntity be = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
		List<ItemStack> drops = Block.getDrops(state, level, pos, be, player, tool);
		// Glas gibt sonst nichts her: Es kommt wie mit Behutsamkeit unversehrt zurueck, damit gesetzte Glasbloecke nicht verloren gehen.
		ItemStack self = new ItemStack(state.getBlock().asItem());
		if (drops.isEmpty() && !self.isEmpty() && self.is(BuildService.GLASS_BLOCKS)) {
			return List.of(self);
		}
		return drops;
	}

	/** Drops ohne die Items, die zu den Filterplaetzen passen (gleiche Item-Art); der Rest kommt in die Ertragskiste. */
	public static List<ItemStack> withoutFiltered(List<ItemStack> drops, Container filter) {
		List<ItemStack> kept = new java.util.ArrayList<>();
		for (ItemStack drop : drops) {
			boolean matches = false;
			for (int i = 0; i < filter.getContainerSize() && !matches; i++) {
				ItemStack pattern = filter.getItem(i);
				matches = !pattern.isEmpty() && ItemStack.isSameItem(pattern, drop);
			}
			if (!matches) {
				kept.add(drop);
			}
		}
		return kept;
	}

	/** Prueft ohne Veraenderung, ob alle Drops in den Container passen. */
	public static boolean fits(Container container, List<ItemStack> drops) {
		SimpleContainer simulation = new SimpleContainer(container.getContainerSize());
		for (int i = 0; i < container.getContainerSize(); i++) {
			simulation.setItem(i, container.getItem(i).copy());
		}
		for (ItemStack drop : drops) {
			if (!simulation.addItem(drop.copy()).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Legt die Drops in den Container. Nur nach erfolgreicher {@link #fits}-Pruefung aufrufen. */
	public static void insert(SimpleContainer container, List<ItemStack> drops) {
		for (ItemStack drop : drops) {
			container.addItem(drop.copy());
		}
	}
}
