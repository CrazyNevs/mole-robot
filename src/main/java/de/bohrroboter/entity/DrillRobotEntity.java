package de.bohrroboter.entity;

import de.bohrroboter.logic.DrillController;
import de.bohrroboter.logic.RobotSettings;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.menu.DrillRobotMenu;
import de.bohrroboter.registry.ModComponents;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import de.bohrroboter.item.RobotContents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Der Bohrroboter.
 *
 * Grundgeruest (Phase 1/2): Blickrichtung, 2x1x1-Hitbox, Kisten, Speichern.
 * Phase 3: Bohr-Zustandsmaschine ({@link DrillController}); der Zustand wird als Anzeigedaten zum Client synchronisiert.
 *
 * Lage in der Welt: Die Entity-Position ist die MITTE der beiden belegten Bloecke.
 * Der Roboter belegt also zwei Bloecke hintereinander (vorne der Bohrkopf, hinten die Kisten).
 */
public class DrillRobotEntity extends Entity implements ExtendedMenuProvider<Integer>, net.minecraft.world.WorldlyContainer {
	/** Blickrichtung (nur NORTH/SOUTH/EAST/WEST). Wird automatisch an den Client uebertragen. */
	private static final EntityDataAccessor<Direction> DATA_FACING =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.DIRECTION);

	/** Anzeigename ("Maulwurf", "Maulwurf #3" oder eigener Name) fuer Namensschild und Menuetitel; leer = Standardname. */
	private static final EntityDataAccessor<java.util.Optional<Component>> DATA_LABEL =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.OPTIONAL_COMPONENT);

	/** Anzeigedaten fuer den Client: Zustand ({@link RobotState#ordinal()}), Stoppgrund, Bohrkopf dreht. */
	private static final EntityDataAccessor<Integer> DATA_STATE =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_STOP_REASON =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_DRIVING =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_DRILLING =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.BOOLEAN);

	/** Anzeige Verbrauch: Brennzeit-Puffer, zuletzt eingelegte Brennzeit (Balken), Platz der aktiven Spitzhacke (-1 keine). */
	private static final EntityDataAccessor<Integer> DATA_FUEL =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_FUEL_MAX =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> DATA_TOOL_SLOT =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);

	/** Hitze des Bohrkopfs in Promille (0..1000) und Ueberhitzt-Flag fuer Anzeige und Glimmen. */
	private static final EntityDataAccessor<Integer> DATA_HEAT =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);
	/** Kuehlvorrat (geladenes Kuehlmittel) als Anteil des geladenen Items in Promille, fuer den blauen Balken. */
	private static final EntityDataAccessor<Integer> DATA_COOL =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> DATA_OVERHEATED =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.BOOLEAN);

	/** Einstellungen aus der GUI als ein Int (siehe {@link RobotSettings#pack()}). */
	private static final EntityDataAccessor<Integer> DATA_SETTINGS =
			SynchedEntityData.defineId(DrillRobotEntity.class, EntityDataSerializers.INT);

	/** Laenge des Roboters in Bloecken (Phase 5 rechnet mit diesem Parameter; ein laengerer Typ kommt mit E1). */
	private static final int LENGTH = 2;

	/** Ertrags- und Versorgungskiste. Achtung (F-003): erst nach dem Konstruktor von Entity nutzbar. */
	private final RobotInventories inventories = new RobotInventories();

	/** Bohr-Zustandsmaschine (nur auf dem Server benutzt). */
	private final DrillController controller = new DrillController(this);

	/** Sounds, Partikel und Statustext (nur Server). */
	private final de.bohrroboter.logic.RobotEffects effects = new de.bohrroboter.logic.RobotEffects();

	/** Feld des mitwandernden Lichtblocks (nur Server), siehe {@link de.bohrroboter.logic.LightService}. */
	private net.minecraft.core.@Nullable BlockPos lightPos;

	/** Drehwinkel des Bohrkopfs (nur Client, Grad). */
	private float drillAngle;
	private float drillAnglePrev;
	/** Nur Client: Hitze der Bohrspitze 0..1 (steigt beim Bohren, glimmt danach langsam ab). */
	private float heat;
	private float heatPrev;

	public DrillRobotEntity(EntityType<? extends DrillRobotEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true; // wir bewegen uns spaeter selbst im Blockraster, keine Physik noetig
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(DATA_FACING, Direction.NORTH);
		builder.define(DATA_LABEL, java.util.Optional.empty());
		builder.define(DATA_STATE, RobotState.OFF.ordinal());
		builder.define(DATA_STOP_REASON, StopReason.NONE.ordinal());
		builder.define(DATA_DRILLING, false);
		builder.define(DATA_DRIVING, false);
		builder.define(DATA_FUEL, 0);
		builder.define(DATA_FUEL_MAX, 0);
		builder.define(DATA_TOOL_SLOT, -1);
		builder.define(DATA_SETTINGS, new RobotSettings().pack());
		builder.define(DATA_HEAT, 0);
		builder.define(DATA_OVERHEATED, false);
		builder.define(DATA_COOL, 0);
	}

	/** Eigener Name (Namensschild oder umbenanntes Item) und automatische Nummer; ohne beides gilt der Typname. */
	private @Nullable Component ownName;
	private int number;
	/** Spieler, der den Roboter gesetzt hat (Empfaenger der Chat-Meldungen im Modus "Besitzer"); kann fehlen. */
	private java.util.@Nullable UUID ownerId;

	public void setOwnerId(java.util.@Nullable UUID ownerId) {
		this.ownerId = ownerId;
	}

	/** Hat der Roboter noch keinen Besitzer (z. B. vor Einfuehrung der Chat-Meldungen aufgestellt), wird es, wer das Menue zuerst oeffnet. */
	public void claimIfUnowned(Player player) {
		if (this.ownerId == null && !this.level().isClientSide()) {
			this.ownerId = player.getUUID();
		}
	}

	public java.util.@Nullable UUID getOwnerId() {
		return this.ownerId;
	}

	/** Setzt Namen und Nummer (Server) und aktualisiert die Anzeige. */
	public void setIdentity(@Nullable Component ownName, int number) {
		this.ownName = ownName;
		this.number = number;
		Component label = ownName != null ? ownName
				: number > 0 ? Component.translatable("entity.bohrroboter.drill_robot.numbered", number) : null;
		this.entityData.set(DATA_LABEL, java.util.Optional.ofNullable(label));
	}

	public @Nullable Component getOwnName() {
		return this.ownName;
	}

	public int getNumber() {
		return this.number;
	}

	/** Anzeigename: eigener Name, sonst "Maulwurf #N", sonst "Maulwurf". */
	public Component getLabel() {
		return this.entityData.get(DATA_LABEL).orElseGet(() -> Component.translatable("entity.bohrroboter.drill_robot"));
	}

	/** Vom Controller aufgerufen: Brennzeit-Puffer fuer die Anzeige. */
	public void syncFuel(int ticks, int max) {
		this.entityData.set(DATA_FUEL, ticks);
		this.entityData.set(DATA_FUEL_MAX, max);
	}

	/** Vom Controller aufgerufen: Platz der aktiven Spitzhacke in der Versorgungskiste. */
	public void syncToolSlot(int slot) {
		this.entityData.set(DATA_TOOL_SLOT, slot);
	}

	/** Vom Controller aufgerufen: Hitze (0..1) und Ueberhitzt-Zustand fuer die Anzeige. */
	public void syncHeat(float heat, boolean overheated, float coolReserve) {
		this.entityData.set(DATA_COOL, Math.round(Math.max(0.0F, Math.min(1.0F, coolReserve)) * 1000.0F));
		this.entityData.set(DATA_HEAT, Math.round(Math.max(0.0F, Math.min(1.0F, heat)) * 1000.0F));
		this.entityData.set(DATA_OVERHEATED, overheated);
	}

	/** Hitze 0..1 laut Server (grob, fuer die GUI). */
	public float getHeatValue() {
		return this.entityData.get(DATA_HEAT) / 1000.0F;
	}

	/** Kuehlvorrat 0..1 (Anteil des zuletzt geladenen Kuehlmittels, das noch uebrig ist). */
	public float getCoolReserve() {
		return this.entityData.get(DATA_COOL) / 1000.0F;
	}

	public boolean isOverheated() {
		return this.entityData.get(DATA_OVERHEATED);
	}

	/** Vom Controller aufgerufen: Einstellungen fuer die Anzeige. */
	public void syncSettings(int packed) {
		this.entityData.set(DATA_SETTINGS, packed);
	}

	/** Einstellungen, wie sie der Client kennt. */
	public RobotSettings getSettings() {
		return RobotSettings.unpack(this.entityData.get(DATA_SETTINGS));
	}

	/** Laenge des Roboters in Bloecken. Darf nicht von Instanzfeldern abhaengen (siehe F-003). */
	public int length() {
		return LENGTH;
	}

	public int getFuelTicks() {
		return this.entityData.get(DATA_FUEL);
	}

	public int getFuelMax() {
		return this.entityData.get(DATA_FUEL_MAX);
	}

	public int getToolSlot() {
		return this.entityData.get(DATA_TOOL_SLOT);
	}

	// ---- Zustand und Anzeigedaten ----

	public DrillController getController() {
		return this.controller;
	}

	/** Vom Controller aufgerufen: schreibt den Zustand in die synchronisierten Daten. */
	public void syncStatus(RobotState state, StopReason reason) {
		this.entityData.set(DATA_STATE, state.ordinal());
		this.entityData.set(DATA_STOP_REASON, reason.ordinal());
		updateMotionFlags();
	}

	/**
	 * Bohrkopf und Bohrton laufen nur, wenn der Roboter arbeitet und bohrt; das Motorgeraeusch laeuft immer, solange
	 * er arbeitet (beim reinen Fahren steht der Bohrkopf still).
	 */
	private void updateMotionFlags() {
		boolean active = de.bohrroboter.logic.RobotEffects.isActive(this.getRobotState());
		boolean driveOnly = this.controller.isDriveOnly();
		this.entityData.set(DATA_DRILLING, active && !driveOnly);
		this.entityData.set(DATA_DRIVING, active); // Motorgeraeusch laeuft immer, auch beim Bohren
	}

	/** true, solange der Roboter arbeitet (Motorgeraeusch, laeuft auch beim Bohren). */
	public boolean isDriving() {
		return this.entityData.get(DATA_DRIVING);
	}

	/** Zustand, wie ihn auch der Client kennt. */
	public RobotState getRobotState() {
		return RobotState.byId(this.entityData.get(DATA_STATE));
	}

	public StopReason getStopReason() {
		return StopReason.byId(this.entityData.get(DATA_STOP_REASON));
	}

	public boolean isDrilling() {
		return this.entityData.get(DATA_DRILLING);
	}

	/** Hitze der Bohrspitze 0..1 fuer die Anzeige, weich zwischen zwei Ticks (nur Client). */
	public float getHeat(float partialTicks) {
		return this.heatPrev + (this.heat - this.heatPrev) * partialTicks;
	}

	/** Drehwinkel des Bohrkopfs in Grad, weich zwischen zwei Ticks. */
	public float getDrillAngle(float partialTicks) {
		return this.drillAnglePrev + (this.drillAngle - this.drillAnglePrev) * partialTicks;
	}

	@Override
	public void tick() {
		super.tick();
		if (this.level() instanceof ServerLevel serverLevel) {
			for (ItemStack drop : this.inventories.takePendingDrops()) {
				spawnAtLocation(serverLevel, drop);
			}
			this.controller.tick(serverLevel);
			updateMotionFlags();
			this.effects.tick(serverLevel, this);
			if (this.tickCount % 4 == 0) {
				boolean active = de.bohrroboter.logic.RobotEffects.isActive(this.getRobotState());
				// Beim Arbeiten volles Licht; brennt nur noch die Brennkammer (aus/Nachbrennen), schwaches Restlicht
				boolean glowing = !active && this.controller.getFuelTicks() > 0;
				this.lightPos = de.bohrroboter.logic.LightService.update(serverLevel, this.lightPos,
						active || glowing ? de.bohrroboter.logic.LightService.cellsFor(this.getX(), this.getY(), this.getZ(), this.getFacing()) : java.util.List.of(),
						active ? this.controller.config().lightLevel : this.controller.config().glowLightLevel);
			}
		} else {
			this.drillAnglePrev = this.drillAngle;
			this.heatPrev = this.heat;
			// Hitze kommt vom Server (Aufheizen nur beim Bohren, siehe DrillController); hier nur glaetten
			float target = getHeatValue();
			this.heat += (target - this.heat) * 0.2F;
			if (Math.abs(target - this.heat) < 0.002F) {
				this.heat = target;
			}
			if (this.isDrilling()) {
				this.drillAngle = (this.drillAngle + 36.0F) % 360.0F;
			}
		}
	}

	/** Beim endgueltigen Entfernen (Einsammeln, /kill) den Lichtblock mitnehmen; beim Entladen bleibt er bis zum Laden stehen. */
	@Override
	public void remove(Entity.RemovalReason reason) {
		if (reason.shouldDestroy() && this.level() instanceof ServerLevel serverLevel && this.lightPos != null) {
			de.bohrroboter.logic.LightService.remove(serverLevel, this.lightPos);
			this.lightPos = null;
		}
		super.remove(reason);
	}

	/** Feld des Lichtblocks (nur Server, fuer Tests). */
	public net.minecraft.core.@Nullable BlockPos getLightPos() {
		return this.lightPos;
	}

	public Direction getFacing() {
		return this.entityData.get(DATA_FACING);
	}

	public void setFacing(Direction facing) {
		if (facing.getAxis().isVertical()) {
			return; // der Roboter faehrt nur waagerecht
		}
		this.entityData.set(DATA_FACING, facing);
		this.setYRot(facing.toYRot());
		this.setBoundingBox(this.makeBoundingBox());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);
		if (DATA_FACING.equals(accessor)) {
			// Beim Client die Hitbox nachziehen, sobald die neue Richtung ankommt.
			this.setBoundingBox(this.makeBoundingBox());
		}
	}

	/** Hitbox: {@link #length()} Bloecke lang in Fahrtrichtung, 1 breit, 1 hoch. */
	@Override
	protected AABB makeBoundingBox(Vec3 pos) {
		return boxFor(pos, this.getFacing());
	}

	private AABB boxFor(Vec3 pos, Direction facing) {
		boolean alongX = facing.getAxis() == Direction.Axis.X;
		double halfLong = this.length() / 2.0;
		double halfX = alongX ? halfLong : 0.5;
		double halfZ = alongX ? 0.5 : halfLong;
		return new AABB(pos.x - halfX, pos.y, pos.z - halfZ, pos.x + halfX, pos.y + 1.0, pos.z + halfZ);
	}

	/** Hitbox des Roboters, wenn seine Mitte bei {@code pos} laege (fuer die Pruefung vor dem Fahren). */
	public AABB boxAt(Vec3 pos) {
		return this.makeBoundingBox(pos);
	}

	/** Wie {@link #boxAt(Vec3)}, aber mit anderer Blickrichtung (fuer den Umsprung beim Abbiegen). */
	public AABB boxAt(Vec3 pos, Direction facing) {
		return boxFor(pos, facing);
	}

	// ---- Verhalten als Objekt in der Welt ----

	/**
	 * Feste Kollision wie bei Boot und Shulker: Man kann nicht hindurchlaufen, aber da der Roboter nur
	 * einen Block hoch ist, kann man hinaufspringen. Zum Wegraeumen gibt es Shift + Rechtsklick.
	 */
	@Override
	public boolean canBeCollidedWith(@Nullable Entity other) {
		return true;
	}

	/** Spieler koennen den Roboter anvisieren (Rechtsklick, Spitzhacken-Schlag etc.). */
	@Override
	public boolean isPickable() {
		return true;
	}

	/** Schaden wird ignoriert: Der Roboter ist unverwundbar (Einsammeln nur per Interaktion). */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
		return false;
	}

	@Override
	public boolean isInvulnerable() {
		return true;
	}

	public RobotInventories getInventories() {
		return this.inventories;
	}

	/** true, wenn der Roboter steht (aus oder angehalten) und eingesammelt werden darf. */
	public boolean isIdle() {
		return this.getRobotState().isIdle();
	}

	// ---- Interaktion: Menue oeffnen / einsammeln ----

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (this.level().isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (player.isSecondaryUseActive() && player.getItemInHand(hand).isEmpty()) {
			if (!this.isIdle()) {
				player.sendOverlayMessage(Component.translatable("message.bohrroboter.not_idle"));
				return InteractionResult.SUCCESS;
			}
			this.pickUp(player);
			return InteractionResult.SUCCESS;
		}
		ItemStack held = player.getItemInHand(hand);
		if (held.is(net.minecraft.world.item.Items.NAME_TAG) && held.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) {
			// Namensschild: gibt dem Roboter einen eigenen Namen (bleibt beim Einsammeln im Item erhalten)
			setIdentity(held.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME), 0);
			if (!player.hasInfiniteMaterials()) {
				held.shrink(1);
			}
			return InteractionResult.SUCCESS;
		}
		player.openMenu(this);
		return InteractionResult.SUCCESS;
	}

	/**
	 * Wandelt den Roboter samt Inhalt in ein Item um und gibt es dem Spieler (oder wirft es vor seine Fuesse,
	 * wenn das Inventar voll ist). Der Roboter wird ZUERST entfernt und seine Kisten geleert, damit nichts
	 * doppelt existiert, auch wenn noch ein Menue offen ist.
	 */
	public void pickUp(Player player) {
		ItemStack stack = this.removeAsItem();
		if (!player.getInventory().add(stack)) {
			player.spawnAtLocation((ServerLevel) this.level(), stack);
		}
		this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 1.0F);
	}

	/** Entfernt den Roboter und liefert das Item mit dem gesamten Inhalt. Nur auf dem Server aufrufen. */
	public ItemStack removeAsItem() {
		ItemStack stack = new ItemStack(ModItems.DRILL_ROBOT);
		RobotContents contents = this.inventories.toContents();
		// Einstellungen bleiben im Item erhalten (ohne Richtung, Abbiegen und Handlauf, die gelten nur fuer den laufenden Betrieb)
		de.bohrroboter.logic.RobotSettings settings = de.bohrroboter.logic.RobotSettings.unpack(this.controller.getSettings().pack());
		settings.backward = false;
		settings.turn = de.bohrroboter.logic.RobotSettings.Turn.NONE;
		settings.manual = false;
		if (this.ownName != null) {
			stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, this.ownName);
		} else if (this.number > 0) {
			stack.set(ModComponents.ROBOT_NUMBER, this.number);
		}
		this.discard();
		this.inventories.clear();
		if (!contents.isEmpty()) {
			stack.set(ModComponents.ROBOT_CONTENTS, contents);
		}
		if (settings.pack() != new de.bohrroboter.logic.RobotSettings().pack()) {
			stack.set(ModComponents.ROBOT_SETTINGS, settings.pack()); // Standardwerte brauchen keine Komponente (Items bleiben stapelgleich)
		}
		return stack;
	}

	// ---- Trichter: nur die Ertragskiste ist von aussen auslesbar ----
	// Vanilla-Trichter ziehen aus lebenden Entities, die Container sind (wie bei Kistenloren). Nach aussen gibt es nur die
	// Ertragskiste (Plaetze 0 bis 53); Versorgungskiste, Brennkammer und Filter bleiben unsichtbar, eingelegt wird nichts.

	@Override
	public int getContainerSize() {
		return RobotInventories.YIELD_SIZE;
	}

	@Override
	public boolean isEmpty() {
		return this.inventories.yield().isEmpty();
	}

	@Override
	public ItemStack getItem(int slot) {
		return this.inventories.yield().getItem(slot);
	}

	@Override
	public ItemStack removeItem(int slot, int count) {
		return this.inventories.yield().removeItem(slot, count);
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		return this.inventories.yield().removeItemNoUpdate(slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		this.inventories.yield().setItem(slot, stack);
	}

	@Override
	public void setChanged() {
		this.inventories.yield().setChanged();
	}

	@Override
	public boolean stillValid(Player player) {
		return false; // kein Menue ueber diesen Weg
	}

	@Override
	public void clearContent() {
		this.inventories.yield().clearContent();
	}

	@Override
	public int[] getSlotsForFace(Direction direction) {
		int[] slots = new int[RobotInventories.YIELD_SIZE];
		for (int i = 0; i < slots.length; i++) {
			slots[i] = i;
		}
		return slots;
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
		return false; // Trichter fuellen den Roboter nicht
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return false;
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
		return true;
	}

	// ---- Menue ----

	@Override
	public Component getDisplayName() {
		return getLabel();
	}

	@Override
	public @Nullable AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
		claimIfUnowned(player);
		return new DrillRobotMenu(containerId, inventory, this);
	}

	@Override
	public Integer getScreenOpeningData(ServerPlayer player) {
		return this.getId();
	}

	// ---- Speichern / Laden ----

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.putString("Facing", this.getFacing().getName());
		this.inventories.save(output);
		this.controller.save(output);
		if (this.ownName != null) {
			output.store("RobotName", net.minecraft.network.chat.ComponentSerialization.CODEC, this.ownName);
		}
		output.putInt("RobotNumber", this.number);
		if (this.ownerId != null) {
			output.putString("OwnerId", this.ownerId.toString());
		}
		if (this.lightPos != null) {
			output.putIntArray("LightPos", new int[] { this.lightPos.getX(), this.lightPos.getY(), this.lightPos.getZ() });
		}
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		Direction facing = Direction.byName(input.getStringOr("Facing", "north"));
		this.setFacing(facing == null ? Direction.NORTH : facing);
		this.inventories.load(input);
		this.controller.load(input);
		this.ownerId = input.getString("OwnerId").map(id -> {
			try {
				return java.util.UUID.fromString(id);
			} catch (IllegalArgumentException e) {
				return null;
			}
		}).orElse(null);
		setIdentity(input.read("RobotName", net.minecraft.network.chat.ComponentSerialization.CODEC).orElse(null), input.getIntOr("RobotNumber", 0));
		this.lightPos = input.getIntArray("LightPos").filter(a -> a.length == 3)
				.map(a -> new net.minecraft.core.BlockPos(a[0], a[1], a[2])).orElse(null);
	}
}
