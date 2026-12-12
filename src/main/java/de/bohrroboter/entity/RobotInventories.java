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
	/** Versorgungskiste: 54 Plaetze wie eine Doppelkiste (frueher 27; aeltere Items und Welten werden aufgefuellt). */
	public static final int SIZE = 54;
	/** Ertragskiste: 54 Plaetze wie eine Doppelkiste (F-059). */
	public static final int YIELD_SIZE = 54;
	/** Brennkammer: je zwei Plaetze pro Kammer (links und rechts), nur Brennstoff. */
	public static final int FUEL_SIZE = 4;
	/** Filterplaetze (Geister-Plaetze, nur Muster, nichts liegt wirklich dort). */
	public static final int FILTER_SIZE = 9;

	private final SimpleContainer yield = new SimpleContainer(YIELD_SIZE);
	private final SimpleContainer supply = new SimpleContainer(SIZE);
	private final SimpleContainer fuel = new SimpleContainer(FUEL_SIZE);
	private final SimpleContainer filter = new SimpleContainer(FILTER_SIZE);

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

	public boolean isEmpty() {
		return this.yield.isEmpty() && this.supply.isEmpty() && this.fuel.isEmpty();
	}

	/** Leert beide Kisten (nach dem Einsammeln, damit nichts doppelt existiert). */
	public void clear() {
		this.yield.clearContent();
		this.supply.clearContent();
		this.fuel.clearContent();
		this.filter.clearContent();
	}

	// ---- Speichern / Laden in der Welt (Platzbezug bleibt erhalten) ----

	public void save(ValueOutput output) {
		ContainerHelper.saveAllItems(output.child("Yield"), this.yield.getItems());
		ContainerHelper.saveAllItems(output.child("Supply"), this.supply.getItems());
		ContainerHelper.saveAllItems(output.child("Fuel"), this.fuel.getItems());
		ContainerHelper.saveAllItems(output.child("Filter"), this.filter.getItems());
	}

	public void load(ValueInput input) {
		this.clear();
		ContainerHelper.loadAllItems(input.childOrEmpty("Yield"), this.yield.getItems());
		ContainerHelper.loadAllItems(input.childOrEmpty("Supply"), this.supply.getItems());
		ContainerHelper.loadAllItems(input.childOrEmpty("Fuel"), this.fuel.getItems());
		ContainerHelper.loadAllItems(input.childOrEmpty("Filter"), this.filter.getItems());
	}

	// ---- Umwandlung in die Data Component des Items ----

	/** Kopiert den Inhalt in eine unveraenderliche Momentaufnahme (Item-Component). */
	public RobotContents toContents() {
		return new RobotContents(copyOf(this.yield), copyOf(this.supply), copyOf(this.fuel), copyOf(this.filter));
	}

	/** Uebernimmt einen Inhalt aus dem Item. Vorheriger Inhalt wird verworfen. */
	public void fromContents(RobotContents contents) {
		this.clear();
		fill(this.yield, contents.yield());
		fill(this.supply, contents.supply());
		fill(this.fuel, contents.fuel());
		fill(this.filter, contents.filter());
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
