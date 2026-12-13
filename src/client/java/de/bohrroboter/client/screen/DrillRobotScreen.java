package de.bohrroboter.client.screen;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.logic.RobotSettings;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.menu.DrillRobotMenu;
import de.bohrroboter.net.RobotCommandPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Oberflaeche des Maulwurfs mit vier Tabs (Reiter als Symbole oben im Fenster).
 * Tab "Ertrag"/"Vorrat": Kisten und Spielerinventar.
 * Tab "Steuerung": Start, Stopp, Steuerkreuz (Abbiegen links/rechts, Vorwaerts/Rueckwaerts gedrueckt halten),
 * Brennkammer, Spitzhacke und Status. Aktive Zustaende sind farbig (gruen = aktiv, gelb = Abbiegen vorgemerkt).
 * Tab "Optionen": Breite und Hoehe sowie Schalter fuer Modus, Sicherung, Schienen und Fackeln.
 *
 * Gezeichnet wird ohne eigene Textur im Vanilla-Stil (helles Fenster, dunkle Slots); Entwurf "Variante A".
 * Die Fensterhoehe richtet sich nach dem Tab, damit keine grossen leeren Flaechen entstehen.
 */
public class DrillRobotScreen extends AbstractContainerScreen<DrillRobotMenu> {
	private static final int WIDTH = 176;
	private static final int HEIGHT = 240; // Inventar-Tabs; passt bei GUI-Skalierung 3 auf 720p (F-041)
	/** Oberkante des Fensterrahmens; darueber ragen die Reiter hinaus (Entwurf A). */
	private static final int FRAME_TOP = 22;
	private static final int CONTROL_HEIGHT = 164;
	private static final int OPTIONS_HEIGHT = 216;
	private static final int TEXT = 0xFF303030;
	/** Infotext je Tab, in der Reihenfolge der TAB_*-Konstanten des Menues. */
	private static final String[] INFO_KEYS = new String[4];
	static {
		INFO_KEYS[DrillRobotMenu.TAB_YIELD] = "gui.bohrroboter.info.yield";
		INFO_KEYS[DrillRobotMenu.TAB_SUPPLY] = "gui.bohrroboter.info.supply";
		INFO_KEYS[DrillRobotMenu.TAB_CONTROL] = "gui.bohrroboter.info.control";
		INFO_KEYS[DrillRobotMenu.TAB_OPTIONS] = "gui.bohrroboter.info.options";
	}
	private static final int LEFT = 8;
	private static final int RIGHT = 90;
	private static final int HALF = 78;

	private final List<RobotButton> tabButtons = new ArrayList<>();
	private final List<Button> controlButtons = new ArrayList<>();
	private final List<Button> optionButtons = new ArrayList<>();

	private RobotButton infoButton;
	private RobotButton modeButton;
	private RobotButton forwardButton;
	private RobotButton backwardButton;
	private RobotButton coolButton;
	private RobotButton chatButton;
	/** Gehaltene Vorwaerts/Rueckwaerts-Taste: wird jeden Tick neu gesendet, solange die Maustaste gedrueckt ist. */
	private RobotCommandPayload.Action heldAction;
	/** Maustaste wurde ausserhalb des Fensters gedrueckt: Mausbewegung dreht die Kamera. */
	private boolean looking;
	private RobotButton skipHardButton;
	private RobotButton bridgesButton;
	private RobotButton fluidsButton;
	private RobotButton glassButton;
	private RobotButton railsButton;
	private RobotButton tracksButton;
	private RobotButton torchesButton;
	private RobotButton filterButton;
	private RobotButton startButton;
	private RobotButton stopButton;
	private RobotButton turnLeftButton;
	private RobotButton turnRightButton;
	private RobotButton widthDec;
	private RobotButton widthInc;
	private RobotButton heightDec;
	private RobotButton heightInc;

	public DrillRobotScreen(DrillRobotMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, WIDTH, HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		this.tabButtons.clear();
		this.controlButtons.clear();
		this.optionButtons.clear();
		tab("gui.bohrroboter.tab.yield", DrillRobotMenu.TAB_YIELD, 4, GuiIcons.TAB_YIELD, null);
		tab("gui.bohrroboter.tab.supply", DrillRobotMenu.TAB_SUPPLY, 42, GuiIcons.TAB_SUPPLY, null);
		tab("gui.bohrroboter.tab.control", DrillRobotMenu.TAB_CONTROL, 80, GuiIcons.TAB_CONTROL, null);
		tab("gui.bohrroboter.tab.options", DrillRobotMenu.TAB_OPTIONS, 118, GuiIcons.TAB_OPTIONS, null);

		// Infofeld rechts neben den Reitern; der Text haengt vom gewaehlten Tab ab
		this.infoButton = this.addRenderableWidget(RobotButton.of(this.leftPos + 158, this.topPos + 6, 14, 14,
				text("gui.bohrroboter.info"), GuiIcons.INFO, null, b -> { }));

		// Tab "Steuerung"
		this.startButton = control(RobotButton.of(0, 0, HALF, 20, text("gui.bohrroboter.button.start"), GuiIcons.PLAY,
				text("gui.bohrroboter.button.start"), b -> send(RobotCommandPayload.Action.START)), LEFT, 30);
		this.stopButton = control(RobotButton.of(0, 0, HALF, 20, text("gui.bohrroboter.button.stop"), GuiIcons.STOP,
				text("gui.bohrroboter.button.stop"), b -> send(RobotCommandPayload.Action.STOP)), RIGHT, 30);
		this.forwardButton = control(icon("gui.bohrroboter.direction.forward", GuiIcons.arrow('u'), RobotCommandPayload.Action.MOVE_FORWARD), 30, 54);
		this.turnLeftButton = control(icon("gui.bohrroboter.button.turn_left", GuiIcons.arrow('l'), RobotCommandPayload.Action.TURN_LEFT), 8, 76);
		this.turnRightButton = control(icon("gui.bohrroboter.button.turn_right", GuiIcons.arrow('r'), RobotCommandPayload.Action.TURN_RIGHT), 52, 76);
		this.backwardButton = control(icon("gui.bohrroboter.direction.backward", GuiIcons.arrow('d'), RobotCommandPayload.Action.MOVE_BACKWARD), 30, 98);
		this.coolButton = control(RobotButton.of(0, 0, 22, 20, text("gui.bohrroboter.cool"), GuiIcons.SNOWFLAKE, null,
				b -> send(RobotCommandPayload.Action.TOGGLE_AUTO_COOL)), 8, 98);
		this.chatButton = control(RobotButton.of(0, 0, 22, 20, text("gui.bohrroboter.chat"), GuiIcons.CHAT_OWNER, null,
				b -> send(RobotCommandPayload.Action.TOGGLE_CHAT)), 52, 98);
		this.startButton.setTip(text("gui.bohrroboter.tip.start"));
		this.stopButton.setTip(text("gui.bohrroboter.tip.stop"));
		this.forwardButton.setTip(text("gui.bohrroboter.tip.forward"));
		this.backwardButton.setTip(text("gui.bohrroboter.tip.backward"));
		this.turnLeftButton.setTip(text("gui.bohrroboter.tip.turn_left"));
		this.turnRightButton.setTip(text("gui.bohrroboter.tip.turn_right"));

		// Tab "Optionen": Breite und Hoehe als Stepper, rechtsbuendig direkt neben dem Wert
		this.widthDec = option(step("gui.bohrroboter.button.prev", 'l', RobotCommandPayload.Action.WIDTH_DEC), 46, 28);
		this.widthDec.setTip(text("gui.bohrroboter.tip.width_dec"));
		this.widthInc = option(step("gui.bohrroboter.button.next", 'r', RobotCommandPayload.Action.WIDTH_INC), 98, 28);
		this.widthInc.setTip(text("gui.bohrroboter.tip.width_inc"));
		this.heightDec = option(step("gui.bohrroboter.button.prev", 'l', RobotCommandPayload.Action.HEIGHT_DEC), 46, 50);
		this.heightDec.setTip(text("gui.bohrroboter.tip.height_dec"));
		this.heightInc = option(step("gui.bohrroboter.button.next", 'r', RobotCommandPayload.Action.HEIGHT_INC), 98, 50);
		this.heightInc.setTip(text("gui.bohrroboter.tip.height_inc"));
		this.modeButton = option(toggle(GuiIcons.DRILL, RobotCommandPayload.Action.TOGGLE_MODE), LEFT, 74);
		this.skipHardButton = option(toggle(GuiIcons.DRIVE, RobotCommandPayload.Action.TOGGLE_SKIP_HARD), RIGHT, 74);
		this.bridgesButton = option(toggle(GuiIcons.BRIDGE, RobotCommandPayload.Action.TOGGLE_BRIDGES), LEFT, 96);
		this.fluidsButton = option(toggle(GuiIcons.FLUID, RobotCommandPayload.Action.TOGGLE_FLUIDS), RIGHT, 96);
		this.glassButton = option(toggle(GuiIcons.GLASS, RobotCommandPayload.Action.TOGGLE_GLASS), LEFT, 118);
		this.railsButton = option(toggle(GuiIcons.RAIL, RobotCommandPayload.Action.TOGGLE_RAILS), RIGHT, 118);
		this.tracksButton = option(toggle(GuiIcons.TRACKS, RobotCommandPayload.Action.TOGGLE_TRACKS), LEFT, 140);
		this.torchesButton = option(toggle(GuiIcons.TORCH, RobotCommandPayload.Action.TOGGLE_TORCHES), RIGHT, 140);
		this.filterButton = option(RobotButton.of(0, 0, 160, 20, Component.empty(), GuiIcons.BIN, Component.empty(),
				b -> send(RobotCommandPayload.Action.TOGGLE_FILTER)), LEFT, 164);
		selectTab(this.menu.getTab());
	}

	private static Component text(String key) {
		return Component.translatable(key);
	}

	private void tab(String key, int index, int x, GuiIcons.Icon icon, ItemStack item) {
		RobotButton b = RobotButton.tab(this.leftPos + x, this.topPos, 36, 22, text(key), icon, item, btn -> selectTab(index));
		if (index == DrillRobotMenu.TAB_OPTIONS) {
			b.setTooltip(Tooltip.create(text(key + ".tooltip"))); // Beschriftung ist nur das Zahnrad
		}
		this.addRenderableWidget(b);
		this.tabButtons.add(b);
	}

	private <T extends Button> T control(T b, int x, int y) {
		b.setPosition(this.leftPos + x, this.topPos + y);
		this.addRenderableWidget(b);
		this.controlButtons.add(b);
		return b;
	}

	private <T extends Button> T option(T b, int x, int y) {
		b.setPosition(this.leftPos + x, this.topPos + y);
		this.addRenderableWidget(b);
		this.optionButtons.add(b);
		return b;
	}

	private RobotButton icon(String key, GuiIcons.Icon icon, RobotCommandPayload.Action action) {
		return RobotButton.of(0, 0, 22, 20, text(key), icon, null, b -> send(action));
	}

	private RobotButton step(String key, char dir, RobotCommandPayload.Action action) {
		return RobotButton.of(0, 0, 18, 18, text(key), GuiIcons.arrow(dir), null, b -> send(action));
	}

	private RobotButton toggle(GuiIcons.Icon icon, RobotCommandPayload.Action action) {
		return RobotButton.of(0, 0, HALF, 20, Component.empty(), icon, Component.empty(), b -> send(action));
	}

	/**
	 * Eigene Knoepfe haben Vorrang. Der Grund: {@code ContainerEventHandler.mouseClicked} reicht den Klick nur an das
	 * ERSTE Kind weiter, dessen Flaeche getroffen ist. Die Slot-Gruppen (in 26.4 eigene Widgets) wurden vor unseren
	 * Knoepfen angelegt und decken auch ausserhalb des Tabs "Inventar" mit ihrer ganzen Flaeche die Knoepfe ab,
	 * obwohl alle ihre Slots dort inaktiv sind. Ohne diese Methode kommt der Klick nie beim Knopf an.
	 */
	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		List<Button> all = new ArrayList<>(this.tabButtons);
		all.add(this.infoButton);
		all.addAll(this.controlButtons);
		all.addAll(this.optionButtons);
		for (Button button : all) {
			if (button.isVisible() && button.isMouseOver(event.x(), event.y()) && button.mouseClicked(event, doubleClick)) {
				if (button == this.forwardButton) {
					pressMove(RobotCommandPayload.Action.MOVE_FORWARD);
				} else if (button == this.backwardButton) {
					pressMove(RobotCommandPayload.Action.MOVE_BACKWARD);
				}
				return true;
			}
		}
		if (event.isRightMouse() && (isOutsideFrame(event.x(), event.y()) || getHoveredSlot() == null)) {
			// Rechte Maustaste gedrueckt halten und die Maus bewegen: Umsehen, auch waehrend links ein Knopf gehalten wird
			this.looking = true;
			return true;
		}
		if (isOutsideFrame(event.x(), event.y())) {
			return true; // Klick in den ausgegrauten Bereich: nichts tun (und nichts fallen lassen, was am Cursor haengt)
		}
		return super.mouseClicked(event, doubleClick);
	}

	/** Gemeinsamer Weg fuer Maus-Knopf und Pfeiltaste: Vorwaerts/Rueckwaerts gedrueckt, der Befehl wird jeden Tick wiederholt. */
	private void pressMove(RobotCommandPayload.Action action) {
		this.heldAction = action;
	}

	/** Gemeinsamer Weg fuer Maus-Knopf und Pfeiltaste: losgelassen, der Server stoppt sofort. */
	private void releaseMove() {
		this.heldAction = null;
	}

	/** true, wenn der Punkt ausserhalb des Fensterrahmens liegt (die Tabs ueber dem Rahmen sind Knoepfe und werden vorher behandelt). */
	private boolean isOutsideFrame(double mx, double my) {
		return mx < this.leftPos || mx >= this.leftPos + WIDTH
				|| my < this.topPos + FRAME_TOP || my >= this.topPos + windowHeight();
	}

	/** Umsehen bei offenem Menue: Mausbewegung mit gedrueckter Taste dreht die Kamera wie im Spiel (Empfindlichkeit aus den Optionen). */
	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (this.looking && this.minecraft != null && this.minecraft.player != null) {
			double scale = this.minecraft.getWindow().getGuiScale();
			double ss = this.minecraft.options.sensitivity().get() * 0.6F + 0.2F;
			double sens = ss * ss * ss * 8.0;
			double xo = dx * scale * sens;
			double yo = dy * scale * sens;
			this.minecraft.player.turn(this.minecraft.options.invertMouseX().get() ? -xo : xo,
					this.minecraft.options.invertMouseY().get() ? -yo : yo);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (event.isRightMouse() && this.looking) {
			this.looking = false;
			return true; // gehaltenes Vor/Zurueck (linke Taste) bleibt unberuehrt
		}
		if (event.isLeftMouse()) {
			releaseMove();
		}
		return super.mouseReleased(event);
	}

	/** Pfeiltasten im Tab Steuerung wie das Kreuz: hoch/runter von Hand fahren (gehalten), links/rechts Abbiegen vormerken. */
	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (this.menu.getTab() == DrillRobotMenu.TAB_CONTROL && !event.repeat()) {
			switch (event.key()) {
				case com.mojang.blaze3d.platform.InputConstants.KEY_UP -> {
					pressMove(RobotCommandPayload.Action.MOVE_FORWARD);
					return true;
				}
				case com.mojang.blaze3d.platform.InputConstants.KEY_DOWN -> {
					pressMove(RobotCommandPayload.Action.MOVE_BACKWARD);
					return true;
				}
				case com.mojang.blaze3d.platform.InputConstants.KEY_LEFT -> {
					if (this.turnLeftButton.active) {
						send(RobotCommandPayload.Action.TURN_LEFT);
					}
					return true;
				}
				case com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT -> {
					if (this.turnRightButton.active) {
						send(RobotCommandPayload.Action.TURN_RIGHT);
					}
					return true;
				}
				default -> {
				}
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
		int key = event.key();
		if (key == com.mojang.blaze3d.platform.InputConstants.KEY_UP && this.heldAction == RobotCommandPayload.Action.MOVE_FORWARD
				|| key == com.mojang.blaze3d.platform.InputConstants.KEY_DOWN && this.heldAction == RobotCommandPayload.Action.MOVE_BACKWARD) {
			releaseMove();
			return true;
		}
		return super.keyReleased(event);
	}

	/** Solange Vorwaerts/Rueckwaerts gehalten wird, den Befehl jeden Tick wiederholen (der Server haelt ihn 6 Ticks). */
	@Override
	protected void containerTick() {
		super.containerTick();
		if (this.heldAction != null) {
			send(this.heldAction);
		}
	}

	private void send(RobotCommandPayload.Action action) {
		ClientPlayNetworking.send(new RobotCommandPayload(this.menu.getRobotId(), action));
	}

	/** Der Roboter, soweit der Client ihn kennt (der Menue-Konstruktor kann ihn beim Oeffnen noch verpassen). */
	private DrillRobotEntity robot() {
		return this.minecraft != null && this.minecraft.level != null
				&& this.minecraft.level.getEntity(this.menu.getRobotId()) instanceof DrillRobotEntity r ? r : null;
	}

	/** Meldungen unter dem Status: Stoppgrund bzw. Warnung (leer, wenn nichts anliegt). */
	private Component noticeText(DrillRobotEntity robot) {
		if (robot.getStopReason() == de.bohrroboter.logic.StopReason.NONE) {
			return Component.empty();
		}
		return Component.translatable(robot.getStopReason().translationKey());
	}

	private int noticeLines(DrillRobotEntity robot) {
		Component notice = robot == null ? Component.empty() : noticeText(robot);
		return notice.getString().isEmpty() ? 0 : this.font.split(notice, WIDTH - 16).size();
	}

	/** Fensterhoehe je Tab. */
	private int windowHeight() {
		int tab = this.menu.getTab();
		if (tab == DrillRobotMenu.TAB_OPTIONS) {
			return OPTIONS_HEIGHT;
		}
		if (tab == DrillRobotMenu.TAB_CONTROL) {
			int lines = noticeLines(robot());
			return CONTROL_HEIGHT + (lines > 0 ? lines * this.font.lineHeight + 4 : 0);
		}
		return HEIGHT;
	}

	/** Aktive Spitzhacke laut Server, sonst die erste Spitzhacke der Versorgungskiste (z. B. solange der Roboter steht). */
	private ItemStack activeTool(DrillRobotEntity robot) {
		int slot = robot.getToolSlot();
		if (slot >= 0 && slot < DrillRobotMenu.SLOTS_PER_CHEST) {
			ItemStack stack = this.menu.slots.get(DrillRobotMenu.SUPPLY_START + slot).getItem();
			if (stack.is(ItemTags.PICKAXES)) {
				return stack;
			}
		}
		for (int i = 0; i < DrillRobotMenu.SLOTS_PER_CHEST; i++) {
			ItemStack stack = this.menu.slots.get(DrillRobotMenu.SUPPLY_START + i).getItem();
			if (stack.is(ItemTags.PICKAXES)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private void selectTab(int tab) {
		this.menu.setTab(tab);
		// Der Server muss den Tab kennen, sonst verschiebt Umschalt + Klick in die falsche Kiste.
		ClientPlayNetworking.send(new RobotCommandPayload(this.menu.getRobotId(),
				RobotCommandPayload.Action.values()[RobotCommandPayload.Action.SHOW_TAB_YIELD.ordinal() + tab]));
		for (int i = 0; i < this.tabButtons.size(); i++) {
			this.tabButtons.get(i).setSelectedTab(i == tab);
		}
		this.infoButton.setTip(text(INFO_KEYS[tab]));
		for (Button b : this.controlButtons) {
			b.setVisible(tab == DrillRobotMenu.TAB_CONTROL);
		}
		for (Button b : this.optionButtons) {
			b.setVisible(tab == DrillRobotMenu.TAB_OPTIONS);
		}
	}

	private static void toggleLabel(RobotButton b, boolean on, String key, Component tip) {
		b.setLabel(Component.translatable(key));
		b.setMessage(Component.translatable(key)); // Name fuer Vorlesen und Tests
		b.setStyle(on ? RobotButton.Style.ON : RobotButton.Style.NORMAL);
		b.setTip(tip);
	}

	/** Beschriftungen, Farben und Aktivierung der Knoepfe nach den Einstellungen des Roboters. */
	private void updateButtons() {
		DrillRobotEntity robot = robot();
		if (robot == null) {
			return;
		}
		RobotSettings s = robot.getSettings();
		toggleLabel(this.modeButton, s.mode == RobotSettings.Mode.DRILL,
				s.mode == RobotSettings.Mode.DRILL ? "gui.bohrroboter.opt.drill" : "gui.bohrroboter.opt.drive",
				text(s.mode == RobotSettings.Mode.DRILL ? "gui.bohrroboter.tip.mode.drill" : "gui.bohrroboter.tip.mode.drive"));
		toggleLabel(this.skipHardButton, s.skipHard, s.skipHard ? "gui.bohrroboter.opt.hard.skip" : "gui.bohrroboter.opt.hard.stop",
				text(s.skipHard ? "gui.bohrroboter.tip.hard.skip" : "gui.bohrroboter.tip.hard.stop"));
		toggleLabel(this.bridgesButton, s.bridges, "gui.bohrroboter.opt.bridges", text(s.bridges ? "gui.bohrroboter.tip.bridges.on" : "gui.bohrroboter.tip.bridges.off"));
		toggleLabel(this.fluidsButton, s.fluids, "gui.bohrroboter.opt.fluids", text(s.fluids ? "gui.bohrroboter.tip.fluids.on" : "gui.bohrroboter.tip.fluids.off"));
		toggleLabel(this.glassButton, s.glass, "gui.bohrroboter.opt.glass", text(s.glass ? "gui.bohrroboter.tip.glass.on" : "gui.bohrroboter.tip.glass.off"));
		toggleLabel(this.railsButton, s.rails, "gui.bohrroboter.opt.rails", text(s.rails ? "gui.bohrroboter.tip.rails.on" : "gui.bohrroboter.tip.rails.off"));
		String tracks = s.tracks() == 2 ? "gui.bohrroboter.tracks.2" : "gui.bohrroboter.tracks.1";
		toggleLabel(this.tracksButton, false, tracks, text(tracks.replace("gui.bohrroboter.tracks", "gui.bohrroboter.tip.tracks")));
		this.tracksButton.active = s.rails && s.width() >= 5;
		String torches = "gui.bohrroboter.torches." + s.torchSide.name().toLowerCase(java.util.Locale.ROOT);
		toggleLabel(this.torchesButton, s.torchSide != RobotSettings.TorchSide.OFF, "gui.bohrroboter.opt.torches." + s.torchSide.name().toLowerCase(java.util.Locale.ROOT), text(torches.replace("gui.bohrroboter.torches", "gui.bohrroboter.tip.torches")));
		toggleLabel(this.filterButton, s.filter, "gui.bohrroboter.opt.filter", text(s.filter ? "gui.bohrroboter.tip.filter.on" : "gui.bohrroboter.tip.filter.off"));
		this.widthDec.active = s.width() > 1;
		this.widthInc.active = s.width() < BohrConfig.get().maxTunnelWidth;
		this.heightDec.active = s.height() > RobotSettings.MIN_HEIGHT;
		this.heightInc.active = s.height() < BohrConfig.get().maxTunnelHeight;

		// Laeuft er gerade in eine Richtung, ist deren Taste gruen und gesperrt; Abbiegen gibt es nur vorwaerts.
		RobotState state = robot.getRobotState();
		boolean running = state != RobotState.OFF && state != RobotState.STOPPED;
		// Ein vorgemerkter Richtungswechsel zaehlt sofort (der Schritt wird nur noch zu Ende gefahren).
		boolean backwardNow = s.pendingBackward != null ? s.pendingBackward : s.backward;
		boolean goingForward = running && !backwardNow;
		boolean goingBackward = running && backwardNow;
		this.forwardButton.active = !goingForward;
		this.forwardButton.setStyle(goingForward ? RobotButton.Style.ON : RobotButton.Style.NORMAL);
		this.backwardButton.active = !goingBackward;
		this.backwardButton.setStyle(goingBackward ? RobotButton.Style.ON : RobotButton.Style.NORMAL);
		this.turnLeftButton.active = !goingBackward;
		this.turnRightButton.active = !goingBackward;
		this.turnLeftButton.setStyle(s.turn == RobotSettings.Turn.LEFT ? RobotButton.Style.PENDING : RobotButton.Style.NORMAL);
		this.turnRightButton.setStyle(s.turn == RobotSettings.Turn.RIGHT ? RobotButton.Style.PENDING : RobotButton.Style.NORMAL);
		this.coolButton.setTip(text(s.autoCool ? "gui.bohrroboter.tip.cool.on" : "gui.bohrroboter.tip.cool.off"));
		this.coolButton.setStyle(s.autoCool ? RobotButton.Style.ON : RobotButton.Style.NORMAL);
		String chatKey = s.chatMode.name().toLowerCase(java.util.Locale.ROOT);
		this.chatButton.setIcon(s.chatMode == RobotSettings.ChatMode.ALL ? GuiIcons.CHAT_ALL
				: s.chatMode == RobotSettings.ChatMode.OFF ? GuiIcons.CHAT_OFF : GuiIcons.CHAT_OWNER);
		this.chatButton.setTip(text("gui.bohrroboter.tip.chat." + chatKey));
		this.chatButton.setStyle(s.chatMode == RobotSettings.ChatMode.OFF ? RobotButton.Style.NORMAL : RobotButton.Style.ON);
		this.startButton.setStyle(running && !s.manual ? RobotButton.Style.ON : RobotButton.Style.NORMAL);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		super.extractBackground(graphics);
		updateButtons();
		int x = this.leftPos;
		int y = this.topPos;
		int h = windowHeight();
		// Fensterfeld (die Reiter ragen ueber die Oberkante hinaus)
		RobotButton.bevel(graphics, x, y + FRAME_TOP, WIDTH, h - FRAME_TOP, 0xFF000000, 0xFFC6C6C6, 0xFFFFFFFF, 0xFF555555);
		// Slot-Hintergruende (nur fuer aktive Slots)
		for (Slot slot : this.menu.slots) {
			if (slot.isActive()) {
				boolean build = slot.index >= 0 && slot.container == this.menu.slots.get(DrillRobotMenu.BUILD_START).container;
				slotBackground(graphics, x + slot.x - 1, y + slot.y - 1, build ? 0xFFB59B6A : 0xFF8B8B8B);
			}
		}
	}

	/** Eingelassenes 18er-Feld wie im Vanilla-Inventar. */
	private static void slotBackground(GuiGraphicsExtractor graphics, int sx, int sy) {
		slotBackground(graphics, sx, sy, 0xFF8B8B8B);
	}

	private static void slotBackground(GuiGraphicsExtractor graphics, int sx, int sy, int fill) {
		graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF373737);
		graphics.fill(sx + 1, sy + 1, sx + 18, sy + 18, 0xFFFFFFFF);
		graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, fill);
	}

	/** Dunkle Leiste (Balkenhintergrund). */
	/** Summe der Kuehlleistung (in Prozent Hitze) aller Kuehlmittel in der Versorgungskiste, nach der Config. */
	private int coolantStock() {
		int total = 0;
		var supply = this.menu.getSupply();
		for (int i = 0; i < supply.getContainerSize(); i++) {
			ItemStack stack = supply.getItem(i);
			if (!stack.isEmpty()) {
				Integer percent = BohrConfig.get().coolants.get(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
				if (percent != null) {
					total += percent * stack.getCount();
				}
			}
		}
		return total;
	}

	/** Stetiger Farbverlauf Gelb (bis 50 %) nach Orange (ab 85 %), damit die Farbe an keiner Schwelle springt. */
	private static int heatColor(float heat) {
		float t = Math.max(0.0F, Math.min(1.0F, (heat - 0.5F) / 0.35F));
		int r = Math.round(0xD9 + (0xF0 - 0xD9) * t);
		int g = Math.round(0xA4 + (0x8C - 0xA4) * t);
		int b = Math.round(0x41 + (0x1E - 0x41) * t);
		return 0xFF000000 | r << 16 | g << 8 | b;
	}

	private static void bar(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int fillW, int color) {
		graphics.fill(x, y, x + w, y + h, 0xFF373737);
		graphics.fill(x + 1, y + 1, x + 1 + Math.max(0, Math.min(w - 2, fillW)), y + h - 1, color);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics) {
		// Name des Roboters ("Maulwurf #3" oder eigener Name) unter dem Fenster, damit man mehrere unterscheiden kann
		DrillRobotEntity named = robot();
		Component label = named != null ? named.getLabel() : this.title;
		graphics.text(this.font, label, (WIDTH - this.font.width(label)) / 2, windowHeight() + 4, 0xFFFFFFFF, true);
		int tab = this.menu.getTab();
		if (tab == DrillRobotMenu.TAB_YIELD || tab == DrillRobotMenu.TAB_SUPPLY) {
			graphics.text(this.font, this.playerInventoryTitle, 8, DrillRobotMenu.INVENTORY_Y - 10, TEXT, false);
			if (tab == DrillRobotMenu.TAB_SUPPLY) {
				graphics.text(this.font, text("gui.bohrroboter.build_chest"), 8, DrillRobotMenu.BUILD_LABEL_Y, TEXT, false);
				// Trennlinie (Vanilla-Stil: dunkel, darunter hell) zwischen Baukiste und Spielerinventar
				graphics.fill(8, DrillRobotMenu.SEPARATOR_Y, WIDTH - 8, DrillRobotMenu.SEPARATOR_Y + 1, 0xFF8B8B8B);
				graphics.fill(8, DrillRobotMenu.SEPARATOR_Y + 1, WIDTH - 8, DrillRobotMenu.SEPARATOR_Y + 2, 0xFFFFFFFF);
			}
			return;
		}
		DrillRobotEntity robot = robot();
		if (robot == null) {
			return;
		}
		if (tab == DrillRobotMenu.TAB_OPTIONS) {
			RobotSettings s = robot.getSettings();
			optionRow(graphics, 28, "gui.bohrroboter.opt.width", s.width());
			optionRow(graphics, 50, "gui.bohrroboter.opt.height", s.height());
			tunnelPreview(graphics, s.width(), s.height());
			return;
		}
		// Tab "Steuerung"
		RobotState state = robot.getRobotState();
		// Brennstoff: Flamme (fuellt sich von unten) und Balken; Zahl daneben. Brennkammer-Slots folgen darunter.
		int max = Math.max(1, robot.getFuelMax());
		float fraction = Math.min(1.0F, (float) robot.getFuelTicks() / max);
		GuiIcons.flame(graphics, 82, 54, fraction);
		bar(graphics, 98, 57, 34, 8, Math.round(32 * fraction), 0xFFF08C1E);
		graphics.text(this.font, Integer.toString(robot.getFuelTicks()), 136, 57, TEXT, false);
		// Spitzhacke: Item, Haltbarkeit als Zahl und Balken (Farbe wie bei Vanilla-Werkzeug: gruen bis rot)
		ItemStack tool = activeTool(robot);
		slotBackground(graphics, 82, 96);
		if (tool.isEmpty()) {
			// Kurzer Text, bei Bedarf zweizeilig umgebrochen, damit er nicht aus dem Fenster laeuft (auch auf Englisch)
			int ty = 98;
			for (var line : this.font.split(Component.translatable("gui.bohrroboter.tool.none"), WIDTH - 8 - 104)) {
				graphics.text(this.font, line, 104, ty, 0xFFAA0000, false);
				ty += this.font.lineHeight;
			}
		} else {
			graphics.item(tool, 83, 97);
			int left = tool.getMaxDamage() - tool.getDamageValue();
			float ratio = tool.getMaxDamage() > 0 ? (float) left / tool.getMaxDamage() : 1.0F;
			String numbers = left + "/" + tool.getMaxDamage();
			graphics.text(this.font, numbers, 168 - this.font.width(numbers), 97, TEXT, false);
			bar(graphics, 104, 108, 64, 7, Math.max(1, Math.round(62 * ratio)), 0xFF000000 | net.minecraft.util.Mth.hsvToRgb(ratio / 3.0F, 1.0F, 1.0F));
		}
		// Hitze des Bohrkopfs: Balken mit Prozentwert (ab der Glueh-Schwelle orange, ueberhitzt rot)
		float heat = robot.getHeatValue();
		int heatW = WIDTH - 16;
		bar(graphics, 8, 122, heatW, 12, Math.round((heatW - 2) * heat),
				robot.isOverheated() ? 0xFFD62828 : heatColor(heat));
		String heatText = Component.translatable("gui.bohrroboter.heat").getString() + " " + Math.round(heat * 100.0F) + " %";
		int textArea = heatW - 13; // rechts bleibt Platz fuer die Schneeflocke
		graphics.text(this.font, heatText, 8 + (textArea - this.font.width(heatText)) / 2, 124, 0xFFFFFFFF, true);
		// Kuehlung: Schneeflocke am rechten Ende des Balkens (farbig = Kuehlmittel da oder geladen und Automatik an, grau sonst) und
		// darunter der Kuehlvorrat: der blaue Streifen zeigt, wie viel vom geladenen Kuehlmittel noch uebrig ist; er sinkt beim Kuehlen,
		// ist er leer, wird das naechste Item geladen.
		float reserve = robot.getCoolReserve();
		boolean autoCool = robot.getSettings().autoCool;
		boolean hasCoolant = reserve > 0.0F || coolantStock() > 0;
		GuiIcons.SNOWFLAKE_SMALL.draw(graphics, 8 + heatW - 12, 124, hasCoolant && autoCool, 0xFFFFFFFF);
		int stockColor = autoCool ? 0xFF4A9FD0 : 0xFF7A7A7A; // gleichbleibende Farbe, kein Aufblitzen beim Laden/Kuehlen
		bar(graphics, 8, 135, heatW, 4, Math.round((heatW - 2) * reserve), stockColor);
		// Status: farbiger Punkt, Text, rechts der Querschnitt
		boolean hot = robot.isOverheated() && state != RobotState.OFF && state != RobotState.STOPPED;
		int color = hot ? 0xFFD62828 : statusColor(state);
		panelRow(graphics, 140, 16, WIDTH - 16);
		graphics.fill(13, 144, 21, 152, 0xFF000000);
		graphics.fill(14, 145, 20, 151, color);
		Component stateText = Component.translatable(hot ? "state.bohrroboter.overheated" : "state.bohrroboter." + state.name().toLowerCase(java.util.Locale.ROOT));
		// Zu langer Statustext (je nach Sprache) wird am Feldrand abgeschnitten statt aus dem Fenster zu laufen
		var stateLine = this.font.split(stateText, 138);
		graphics.text(this.font, stateLine.isEmpty() ? net.minecraft.util.FormattedCharSequence.EMPTY : stateLine.getFirst(), 26, 144, hot ? 0xFFAA0000 : color == 0xFF55A630 ? 0xFF1F5C0B : (state == RobotState.STOPPED ? 0xFFAA0000 : TEXT), false);
		String size = robot.getSettings().width() + " × " + robot.getSettings().height();
		// Der Querschnitt steht nur, wenn er neben dem Zustandstext noch Platz hat (z. B. "Wartet auf Nachrieseln" ist lang).
		if (26 + this.font.width(stateText) + 6 < 164 - this.font.width(size)) {
			graphics.text(this.font, size, 164 - this.font.width(size), 144, TEXT, false);
		}
		// Meldung (Stoppgrund oder Warnung) darunter
		Component notice = noticeText(robot);
		if (!notice.getString().isEmpty()) {
			int ny = 162;
			int ncolor = state == RobotState.STOPPED ? 0xFFAA0000 : 0xFFB86B00;
			for (var line : this.font.split(notice, WIDTH - 16)) {
				graphics.text(this.font, line, 8, ny, ncolor, false);
				ny += this.font.lineHeight;
			}
		}
	}

	/** Zeile mit Beschriftung links und dem Wert zwischen den Pfeilen (eingelassenes Feld, x = 65..98). */
	private void optionRow(GuiGraphicsExtractor graphics, int y, String key, int value) {
		graphics.text(this.font, Component.translatable(key), 10, y + 5, TEXT, false);
		int fx = 65;
		panelRow(graphics, y, 18, 33, fx);
		String v = Integer.toString(value);
		graphics.text(this.font, v, fx + (33 - this.font.width(v)) / 2, y + 5, 0xFF202020, false);
	}

	/** Querschnitt des Tunnels (Felder = Bloecke) im Feld rechts neben den Pfeilen, skaliert auf das Feld. */
	private static void tunnelPreview(GuiGraphicsExtractor graphics, int width, int height) {
		int left = 122;
		int top = 29;
		int boxW = 46;
		int boxH = 40;
		panelRow(graphics, top, boxH, boxW, left);
		graphics.fill(left + 1, top + 1, left + boxW - 1, top + boxH - 1, 0xFF6B6B70);
		int cell = Math.max(1, Math.min((boxW - 8) / Math.max(1, width), (boxH - 8) / Math.max(1, height)));
		int w = Math.min(cell * width, boxW - 2);
		int h = Math.min(cell * height, boxH - 2);
		int x0 = left + (boxW - w) / 2;
		int y0 = top + (boxH - h) / 2;
		graphics.fill(x0, y0, x0 + w, y0 + h, 0xFF16161C);
		if (cell >= 3) {
			for (int i = 1; i < width; i++) {
				graphics.fill(x0 + i * cell, y0, x0 + i * cell + 1, y0 + h, 0xFF282830);
			}
			for (int j = 1; j < height; j++) {
				graphics.fill(x0, y0 + j * cell, x0 + w, y0 + j * cell + 1, 0xFF282830);
			}
		}
	}

	/** Dunkle, eingelassene Zeile als Hintergrund. */
	private static void panelRow(GuiGraphicsExtractor graphics, int y, int height, int width) {
		panelRow(graphics, y, height, width, 8);
	}

	private static void panelRow(GuiGraphicsExtractor graphics, int y, int height, int width, int left) {
		int right = left + width;
		graphics.fill(left, y, right, y + height, 0xFF8B8B8B);
		graphics.fill(left, y, right, y + 1, 0xFF373737);
		graphics.fill(left, y, left + 1, y + height, 0xFF373737);
		graphics.fill(left, y + height - 1, right, y + height, 0xFFFFFFFF);
		graphics.fill(right - 1, y, right, y + height, 0xFFFFFFFF);
	}

	private static int statusColor(RobotState state) {
		return switch (state) {
			case STOPPED -> 0xFFD62828;
			case OFF -> 0xFF6E6E6E;
			case SETTLE, PRECHECK -> 0xFFE0B020;
			default -> 0xFF55A630;
		};
	}
}
