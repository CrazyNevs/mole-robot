package de.bohrroboter.menu;

import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.entity.RobotInventories;
import de.bohrroboter.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Menue des Bohrroboters: Ertragskiste, Versorgungskiste und Spielerinventar.
 *
 * Slot-Reihenfolge: 0-53 Ertragskiste, 54-80 Versorgungskiste, 81-116 Spielerinventar mit Hotbar,
 * 117-120 Brennkammer (nur Brennstoff, sichtbar im Tab "Steuerung").
 * Der Server baut das Menue mit den echten Kisten der Entity. Der Client baut es mit leeren
 * Platzhalter-Kisten, deren Inhalt der Server per Slot-Synchronisation nachliefert.
 */
public class DrillRobotMenu extends AbstractContainerMenu {
	public static final int SLOTS_PER_CHEST = RobotInventories.SIZE;
	public static final int YIELD_SLOTS = RobotInventories.YIELD_SIZE;
	public static final int YIELD_START = 0;
	public static final int SUPPLY_START = YIELD_SLOTS;
	public static final int PLAYER_START = YIELD_SLOTS + SLOTS_PER_CHEST;
	public static final int FUEL_SLOTS = RobotInventories.FUEL_SIZE;
	public static final int FUEL_START = PLAYER_START + 36;
	/** Filterplaetze (Geisterplaetze) im Tab Optionen, hinter der Brennkammer. */
	public static final int FILTER_SLOTS = RobotInventories.FILTER_SIZE;
	public static final int FILTER_START = FUEL_START + FUEL_SLOTS;
	/** Baukiste (Tab Vorrat, Reihe unter der Vorratskiste): bevorzugte Baubloecke. */
	public static final int BUILD_SLOTS = RobotInventories.BUILD_SIZE;
	public static final int BUILD_START = FILTER_START + FILTER_SLOTS;
	public static final int BUILD_X = 8;
	public static final int BUILD_Y = 103;
	/** Beschriftung ("Baubloecke") der Baukisten-Reihe, direkt ueber den Slots. */
	public static final int BUILD_LABEL_Y = 93;
	/** Trennlinie zwischen Baukiste und Spielerinventar im Tab Vorrat. */
	public static final int SEPARATOR_Y = 132;
	public static final int FILTER_X = 8;
	public static final int FILTER_Y = 190;
	/** Lage der Brennkammer-Plaetze im Tab "Steuerung" (unter der Brennstoff-Anzeige). */
	public static final int FUEL_X = 83;
	public static final int FUEL_Y = 73;

	/** Positionen im Menue (Pixel, relativ zur linken oberen Ecke des Fensters). */
	public static final int YIELD_Y = 28;
	public static final int SUPPLY_Y = 28;
	public static final int INVENTORY_Y = 156;

	/** Maximale Entfernung (Bloecke) zum Roboter, damit das Menue offen bleibt. */
	private static final double MAX_DISTANCE = 8.0;

	private final int robotId;
	private final @Nullable DrillRobotEntity robot;
	private final Player player;
	private final Container supplyContainer;

	/** Tabs der Oberflaeche. Nur Anzeige (Client); Standard ist "Steuerung". */
	public static final int TAB_YIELD = 0;
	public static final int TAB_SUPPLY = 1;
	public static final int TAB_CONTROL = 2;
	public static final int TAB_OPTIONS = 3;
	private int tab = TAB_CONTROL;

	/** Client-Konstruktor: wird vom Menue-Typ mit der vom Server mitgeschickten Entity-ID aufgerufen. */
	public DrillRobotMenu(int containerId, Inventory inventory, Integer robotId) {
		this(containerId, inventory, robotId,
				inventory.player.level().getEntity(robotId) instanceof DrillRobotEntity r ? r : null,
				new SimpleContainer(YIELD_SLOTS), new SimpleContainer(SLOTS_PER_CHEST), new SimpleContainer(FUEL_SLOTS), new SimpleContainer(FILTER_SLOTS), new SimpleContainer(BUILD_SLOTS));
	}

	/** Server-Konstruktor: arbeitet direkt auf den Kisten der Entity. */
	public DrillRobotMenu(int containerId, Inventory inventory, DrillRobotEntity robot) {
		this(containerId, inventory, robot.getId(), robot, robot.getInventories().yield(), robot.getInventories().supply(), robot.getInventories().fuel(), robot.getInventories().filter(), robot.getInventories().build());
	}

	private DrillRobotMenu(int containerId, Inventory inventory, int robotId, @Nullable DrillRobotEntity robot,
			Container yield, Container supply, Container fuel, Container filter, Container build) {
		super(ModMenus.DRILL_ROBOT, containerId);
		this.robotId = robotId;
		this.robot = robot;
		this.player = inventory.player;
		this.supplyContainer = supply;
		checkContainerSize(yield, YIELD_SLOTS);
		checkContainerSize(supply, SLOTS_PER_CHEST);
		checkContainerSize(fuel, FUEL_SLOTS);
		checkContainerSize(filter, FILTER_SLOTS);
		checkContainerSize(build, BUILD_SLOTS);

		addChest(yield, YIELD_Y, YIELD_SLOTS / 9, TAB_YIELD);
		addChest(supply, SUPPLY_Y, SLOTS_PER_CHEST / 9, TAB_SUPPLY);
		// Spielerinventar und Hotbar wie addStandardInventorySlots, aber nur im Tab "Inventar" aktiv.
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new TabSlot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18, Slot.Section.INVENTORY, -1));
			}
		}
		for (int col = 0; col < 9; col++) {
			this.addSlot(new TabSlot(inventory, col, 8 + col * 18, INVENTORY_Y + 58, Slot.Section.HOTBAR, -1));
		}
		for (int i = 0; i < FUEL_SLOTS; i++) {
			this.addSlot(new FuelSlot(fuel, i, FUEL_X + i * 18, FUEL_Y));
		}
		for (int i = 0; i < FILTER_SLOTS; i++) {
			this.addSlot(new FilterSlot(filter, i, FILTER_X + i * 18, FILTER_Y));
		}
		for (int i = 0; i < BUILD_SLOTS; i++) {
			this.addSlot(new BuildSlot(build, i, BUILD_X + i * 18, BUILD_Y));
		}
	}

	private void addChest(Container container, int top, int rows, int tab) {
		for (int row = 0; row < rows; row++) {
			for (int col = 0; col < 9; col++) {
				this.addSlot(new TabSlot(container, col + row * 9, 8 + col * 18, top + row * 18, Slot.Section.CONTAINER, tab));
			}
		}
	}

	/**
	 * Slot, der nur in den Tabs "Ertrag" und "Vorrat" aktiv ist (je eine Kiste, Spielerinventar und Hotbar). In den anderen Tabs ist
	 * das ganze Fenster frei fuer Bedienelemente.
	 */
	private class TabSlot extends Slot {
		/** Tab, in dem der Slot sichtbar ist; -1 = in beiden Kisten-Tabs (Spielerinventar). */
		private final int visibleIn;

		TabSlot(Container container, int slot, int x, int y, Section section, int visibleIn) {
			super(container, slot, x, y, section);
			this.visibleIn = visibleIn;
		}

		@Override
		public boolean isActive() {
			int t = DrillRobotMenu.this.tab;
			return this.visibleIn < 0 ? (t == TAB_YIELD || t == TAB_SUPPLY) : t == this.visibleIn;
		}
	}

	/** Filterplatz (Geisterplatz): zeigt nur ein Beispiel-Item, nimmt nichts an und gibt nichts her. Nur im Tab "Optionen" aktiv. */
	private class FilterSlot extends Slot {
		FilterSlot(Container container, int slot, int x, int y) {
			super(container, slot, x, y, Section.CONTAINER);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return false;
		}

		@Override
		public boolean mayPickup(Player player) {
			return false;
		}

		@Override
		public boolean isActive() {
			return DrillRobotMenu.this.tab == TAB_OPTIONS;
		}
	}

	/**
	 * Klicks auf Filterplaetze: Mit einem Item am Cursor wird ein Muster (eine Kopie, Anzahl 1) eingetragen, der Cursor behaelt
	 * sein Item. Mit leerem Cursor wird der Platz geleert. Nichts wird verbraucht oder vervielfaeltigt.
	 */
	@Override
	public void clicked(int slotIndex, int buttonNum, net.minecraft.world.inventory.ContainerInput input, Player player) {
		if (slotIndex >= FILTER_START && slotIndex < FILTER_START + FILTER_SLOTS
				&& (input == net.minecraft.world.inventory.ContainerInput.PICKUP || input == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE
						|| input == net.minecraft.world.inventory.ContainerInput.SWAP
						|| input == net.minecraft.world.inventory.ContainerInput.CLONE && player.hasInfiniteMaterials())) {
			Slot slot = this.slots.get(slotIndex);
			ItemStack carried = getCarried();
			if (input == net.minecraft.world.inventory.ContainerInput.SWAP) {
				if (buttonNum >= 0 && buttonNum < 9) {
					ItemStack hotbar = player.getInventory().getItem(buttonNum);
					slot.set(hotbar.isEmpty() ? ItemStack.EMPTY : pattern(hotbar));
				}
			} else if (carried.isEmpty() || input == net.minecraft.world.inventory.ContainerInput.QUICK_MOVE) {
				slot.set(ItemStack.EMPTY);
			} else {
				slot.set(pattern(carried));
			}
			return;
		}
		super.clicked(slotIndex, buttonNum, input, player);
	}

	/** Muster nur nach Item-Art: ein Stueck ohne Komponenten (kein Inhalt von Shulkerkisten, Buendeln usw. im Filter). */
	private static ItemStack pattern(ItemStack source) {
		return new ItemStack(source.getItem());
	}

	@Override
	public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
		return !(slot instanceof FilterSlot) && super.canTakeItemForPickAll(stack, slot);
	}

	/** Baukisten-Platz: nimmt nur erlaubte Baubloecke an (kein Kuehlmittel, kein Glas), nur im Tab "Vorrat" sichtbar. */
	private class BuildSlot extends Slot {
		BuildSlot(Container container, int slot, int x, int y) {
			super(container, slot, x, y, Section.CONTAINER);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return de.bohrroboter.logic.BuildService.isBuildingForTest(stack);
		}

		@Override
		public boolean isActive() {
			return DrillRobotMenu.this.tab == TAB_SUPPLY;
		}
	}

	/** Brennkammer-Platz: nimmt nur Brennstoff an (Item mit Brennwert), nur im Tab "Steuerung" sichtbar. */
	private class FuelSlot extends Slot {
		FuelSlot(Container container, int slot, int x, int y) {
			super(container, slot, x, y, Section.CONTAINER);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return de.bohrroboter.logic.FuelService.isFuel(stack);
		}

		@Override
		public boolean isActive() {
			return DrillRobotMenu.this.tab == TAB_CONTROL;
		}
	}

	public boolean isInventoryTab() {
		return this.tab == TAB_YIELD || this.tab == TAB_SUPPLY;
	}

	/** Versorgungskiste (auf dem Client die vom Server synchronisierten Slots), z. B. fuer die Kuehlmittel-Anzeige. */
	public Container getSupply() {
		return this.supplyContainer;
	}

	public int getTab() {
		return this.tab;
	}

	public void setTab(int tab) {
		this.tab = tab;
	}

	public int getRobotId() {
		return this.robotId;
	}

	/** Roboter, soweit der Client ihn kennt (kann kurz nach dem Oeffnen noch fehlen). */
	public @Nullable DrillRobotEntity getRobot() {
		return this.robot;
	}

	@Override
	public boolean stillValid(Player player) {
		// Server: Entity muss leben und in Reichweite sein. Client prueft nur Entity-Leben, falls bekannt.
		Entity entity = player.level().getEntity(this.robotId);
		return entity instanceof DrillRobotEntity r && r.isAlive() && player.distanceToSqr(r) <= MAX_DISTANCE * MAX_DISTANCE;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		ItemStack moved = ItemStack.EMPTY;
		if (slotIndex >= FILTER_START && slotIndex < FILTER_START + FILTER_SLOTS) {
			return ItemStack.EMPTY; // Filterplaetze sind nur Muster
		}
		Slot slot = this.slots.get(slotIndex);
		if (slot.hasItem()) {
			ItemStack stack = slot.getItem();
			moved = stack.copy();
			if (slotIndex < PLAYER_START || slotIndex >= FUEL_START) {
				// Aus einer Kiste oder der Brennkammer ins Spielerinventar
				if (!this.moveItemStackTo(stack, PLAYER_START, FUEL_START, true)) {
					return ItemStack.EMPTY;
				}
			} else {
				// Aus dem Spielerinventar: Brennstoff immer zuerst in die Brennkammer (egal welcher Tab offen ist), der Rest
				// und alles andere in die Kiste des offenen Tabs (Ertrag oder Vorrat). In den anderen Tabs bleibt es liegen.
				int before = stack.getCount();
				if (de.bohrroboter.logic.FuelService.isAutoFuel(stack)) {
					this.moveItemStackTo(stack, FUEL_START, FUEL_START + FUEL_SLOTS, false);
				}
				if (!stack.isEmpty() && this.tab == TAB_YIELD) {
					this.moveItemStackTo(stack, YIELD_START, SUPPLY_START, false);
				} else if (!stack.isEmpty() && this.tab == TAB_SUPPLY) {
					this.moveItemStackTo(stack, SUPPLY_START, PLAYER_START, false);
				}
				if (stack.getCount() == before) {
					return ItemStack.EMPTY;
				}
			}
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
		}
		return moved;
	}
}
