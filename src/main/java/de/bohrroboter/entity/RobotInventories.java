package de.bohrroboter.entity;

import de.bohrroboter.item.RobotContents;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;

/**
 * Die beiden Kisten des Roboters: Ertragskiste (Abbauergebnis) und Versorgungskiste (Brennstoff,
 * Schienen, Fackeln, Ersatzwerkzeug ...). Die Ertragskiste hat 54 Plaetze (Doppelkiste), die Versorgungskiste ebenfalls 54 (Menue-Rework: beide Tabs gleich hoch, keine Luecke).
 */
public class RobotInventories {
	/**
	 * Versorgungskiste: 27 Plaetze (halbe Kiste; Version 1.0 hatte 54). Beim Laden eines Roboters aus der Version 1.0 wandern
	 * Items aus den Plaetzen 28 bis 54 in die Ertragskiste, was dort nicht mehr passt, wird beim naechsten Tick abgeworfen.
	 */
	public static final int SIZE = 27;
	/** Groesse der Versorgungskiste in Version 1.0, nur zum Einlesen alter Staende. */
	public static final int LEGACY_SIZE = 54;
	/** Ertragskiste: 54 Plaetze wie eine Doppelkiste (F-059). */
	public static final int YIELD_SIZE = 54;
	/** Brennkammer: je zwei Plaetze pro Kammer (links und rechts), nur Brennstoff. */
	public static final int FUEL_SIZE = 4;
	/** Filterplaetze (Geister-Plaetze, nur Muster, nichts liegt wirklich dort). */
	public static final int FILTER_SIZE = 9;
	/** Baukiste: bevorzugte Baublocke fuer Bruecken und Loecher. */
	public static final int BUILD_SIZE = 9;

	private final SimpleContainer yield = new SimpleContainer(YIELD_SIZE);
	private final SimpleContainer supply = new SimpleContainer(SIZE);
	private final SimpleContainer fuel = new SimpleContainer(FUEL_SIZE);
	private final SimpleContainer filter = new SimpleContainer(FILTER_SIZE);
	private final SimpleContainer build = new SimpleContainer(BUILD_SIZE);
	/** Items, die beim Umbau der Versorgungskiste weder dort noch in der Ertragskiste Platz fanden. */
	private final List<ItemStack> pendingDrops = new ArrayList<>();

	/** Uebrig gebliebene Items aus der Umstellung auf die halbe Versorgungskiste; die Liste ist danach leer. */
	public List<ItemStack> takePendingDrops() {
		List<ItemStack> out = new ArrayList<>(this.pendingDrops);
		this.pendingDrops.clear();
		return out;
	}

	/** Items ab Platz {@link #SIZE} einer alten Versorgungskiste in die Ertragskiste, Rest in die Abwurfliste. */
	private void moveOverflow(List<ItemStack> legacy) {
		for (int i = SIZE; i < legacy.size(); i++) {
			ItemStack rest = legacy.get(i).isEmpty() ? ItemStack.EMPTY : this.yield.addItem(legacy.get(i).copy());
			if (!rest.isEmpty()) {
				this.pendingDrops.add(rest);
			}
		}
	}

	public SimpleContainer yield() {
		return this.yield;
	}

	public SimpleContainer supply() {
		return this.supply;
	}

	/** Brennkammer (Phase 8): daraus verbrennt der Roboter seinen Brennstoff. */
	public SimpleContainer fuel() {
		return this.fuel;
	}

	/** Filter "Wertloses aussortieren": Beispiel-Items; was dazu passt, wird beim Abbau vernichtet. */
	public SimpleContainer filter() {
		return this.filter;
	}

	/** Baukiste: diese Bloecke verbaut der Roboter bei Bruecken und Loechern zuerst. */
	public SimpleContainer build() {
		return this.build;
	}

	public boolean isEmpty() {
		return this.yield.isEmpty() && this.supply.isEmpty() && this.fuel.isEmpty() && this.build.isEmpty();
	}

	/** Leert beide Kisten (nach dem Einsammeln, damit nichts doppelt existiert). */
	public void clear() {
		this.yield.clearContent();
		this.supply.clearContent();
		this.fuel.clearContent();
		this.filter.clearContent();
		this.build.clearContent();
	}

	// ---- Speichern / Laden in der Welt (Platzbezug bleibt erhalten) ----

	public void save(ValueOutput output) {
		ContainerHelper.saveAllItems(output.child("Yield"), this.yield.getItems());
		ContainerHelper.saveAllItems(output.child("Supply"), this.supply.getItems());
		ContainerHelper.saveAllItems(output.child("Fuel"), this.fuel.getItems());
		ContainerHelper.saveAllItems(output.child("Filter"), this.filter.getItems());
		ContainerHelper.saveAllItems(output.child("Build"), this.build.getItems());
	}

	public void load(ValueInput input) {
		this.clear();
		ContainerHelper.loadAllItems(input.childOrEmpty("Yield"), this.yield.getItems());
		net.minecraft.core.NonNullList<ItemStack> legacy = net.minecraft.core.NonNullList.withSize(LEGACY_SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input.childOrEmpty("Supply"), legacy);
		for (int i = 0; i < SIZE; i++) {
			this.supply.setItem(i, legacy.get(i));
		}
		moveOverflow(legacy);
		ContainerHelper.loadAllItems(input.childOrEmpty("Fuel"), this.fuel.getItems());
		ContainerHelper.loadAllItems(input.childOrEmpty("Filter"), this.filter.getItems());
		ContainerHelper.loadAllItems(input.childOrEmpty("Build"), this.build.getItems());
	}

	// ---- Umwandlung in die Data Component des Items ----

	/** Kopiert den Inhalt in eine unveraenderliche Momentaufnahme (Item-Component). */
	public RobotContents toContents() {
		return new RobotContents(copyOf(this.yield), copyOf(this.supply), copyOf(this.fuel), copyOf(this.filter), copyOf(this.build));
	}

	/** Uebernimmt einen Inhalt aus dem Item. Vorheriger Inhalt wird verworfen. */
	public void fromContents(RobotContents contents) {
		this.clear();
		fill(this.yield, contents.yield());
		fill(this.supply, contents.supply());
		moveOverflow(contents.supply());
		fill(this.fuel, contents.fuel());
		fill(this.filter, contents.filter());
		fill(this.build, contents.build());
	}

	private static List<ItemStack> copyOf(SimpleContainer container) {
		List<ItemStack> list = new ArrayList<>(container.getContainerSize());
		for (int i = 0; i < container.getContainerSize(); i++) {
			list.add(container.getItem(i).copy());
		}
		return list;
	}

	private static void fill(SimpleContainer container, List<ItemStack> stacks) {
		for (int i = 0; i < container.getContainerSize() && i < stacks.size(); i++) {
			container.setItem(i, stacks.get(i).copy());
		}
	}
}
