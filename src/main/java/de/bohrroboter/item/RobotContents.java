package de.bohrroboter.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Inhalt beider Kisten, wie er im Roboter-Item gespeichert wird (Data Component).
 * Beide Listen haben immer genau 54 Eintraege (aeltere Items mit 27 werden aufgefuellt) (leere Plaetze sind {@link ItemStack#EMPTY}),
 * damit die Plaetze beim erneuten Setzen an derselben Stelle liegen.
 */
public record RobotContents(List<ItemStack> yield, List<ItemStack> supply, List<ItemStack> fuel, List<ItemStack> filter, List<ItemStack> build) {
	private static final int SIZE = 27;
	/** Version 1.0 hatte 54 Plaetze in der Versorgungskiste; solche Items werden vollstaendig gelesen. */
	private static final int LEGACY_SIZE = 54;
	private static final int YIELD_SIZE = 54;
	private static final int FUEL_SIZE = 4;
	private static final int FILTER_SIZE = 9;
	private static final int BUILD_SIZE = 9;

	public static final Codec<RobotContents> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			ItemStack.OPTIONAL_CODEC.listOf().fieldOf("yield").forGetter(RobotContents::yield),
			ItemStack.OPTIONAL_CODEC.listOf().fieldOf("supply").forGetter(RobotContents::supply),
			// aeltere Items kennen die Brennkammer noch nicht: dann leer
			ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("fuel", List.of()).forGetter(RobotContents::fuel),
			ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("filter", List.of()).forGetter(RobotContents::filter),
			ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("build", List.of()).forGetter(RobotContents::build)
	).apply(instance, RobotContents::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, RobotContents> STREAM_CODEC = StreamCodec.composite(
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, RobotContents::yield,
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, RobotContents::supply,
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, RobotContents::fuel,
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, RobotContents::filter,
			ItemStack.OPTIONAL_LIST_STREAM_CODEC, RobotContents::build,
			RobotContents::new);

	/** Auf feste Laenge gebracht, Eintraege kopiert (unveraenderlich gegenueber der Quelle). */
	public RobotContents {
		yield = normalize(yield, YIELD_SIZE);
		supply = normalize(supply, supply.size() > SIZE ? LEGACY_SIZE : SIZE);
		fuel = normalize(fuel, FUEL_SIZE);
		filter = normalize(filter, FILTER_SIZE);
		build = normalize(build, BUILD_SIZE);
	}

	public RobotContents(List<ItemStack> yield, List<ItemStack> supply, List<ItemStack> fuel, List<ItemStack> filter) {
		this(yield, supply, fuel, filter, List.of());
	}

	public RobotContents(List<ItemStack> yield, List<ItemStack> supply, List<ItemStack> fuel) {
		this(yield, supply, fuel, List.of());
	}

	public RobotContents(List<ItemStack> yield, List<ItemStack> supply) {
		this(yield, supply, List.of());
	}

	private static List<ItemStack> normalize(List<ItemStack> in, int size) {
		List<ItemStack> out = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			out.add(i < in.size() ? in.get(i).copy() : ItemStack.EMPTY);
		}
		return List.copyOf(out);
	}

	public static int countStacks(List<ItemStack> stacks) {
		int n = 0;
		for (ItemStack s : stacks) {
			if (!s.isEmpty()) {
				n++;
			}
		}
		return n;
	}

	public boolean isEmpty() {
		return countStacks(this.yield) == 0 && countStacks(this.supply) == 0 && countStacks(this.fuel) == 0
				&& countStacks(this.filter) == 0 && countStacks(this.build) == 0;
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof RobotContents other
				&& ItemStack.listMatches(this.yield, other.yield)
				&& ItemStack.listMatches(this.supply, other.supply)
				&& ItemStack.listMatches(this.fuel, other.fuel)
				&& ItemStack.listMatches(this.filter, other.filter)
				&& ItemStack.listMatches(this.build, other.build);
	}

	@Override
	public int hashCode() {
		return 31 * (31 * (31 * (31 * ItemStack.hashStackList(this.yield) + ItemStack.hashStackList(this.supply)) + ItemStack.hashStackList(this.fuel)) + ItemStack.hashStackList(this.filter)) + ItemStack.hashStackList(this.build);
	}
}
