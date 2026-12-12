package de.bohrroboter.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Knopf des Maulwurf-Menues: helle Taste im Vanilla-Stil mit Symbol und kurzer Beschriftung.
 * Zustaende: normal, an (gruen), vorgemerkt (gelb), gesperrt (grau). Schrift ohne Schatten.
 * Als Tab: ausgewaehlter Reiter verschmilzt mit dem Fenster, die anderen sind dunkler und tiefer.
 */
final class RobotButton extends Button {
	enum Style { NORMAL, ON, PENDING }

	private Style style = Style.NORMAL;
	private boolean selectedTab;
	private final boolean tab;
	private GuiIcons.Icon icon;
	private final @Nullable ItemStack itemIcon;
	private @Nullable Component label;
	private @Nullable String tipKey;

	private RobotButton(int x, int y, int w, int h, Component message, OnPress onPress, boolean tab,
			GuiIcons.Icon icon, @Nullable ItemStack itemIcon, @Nullable Component label) {
		super(x, y, w, h, message, onPress, DEFAULT_NARRATION);
		this.tab = tab;
		this.icon = icon;
		this.itemIcon = itemIcon;
		this.label = label;
	}

	/** Normaler Knopf; {@code message} bleibt der Name (Tests und Vorlesen), {@code label} ist die sichtbare Kurzschrift. */
	static RobotButton of(int x, int y, int w, int h, Component message, GuiIcons.Icon icon, @Nullable Component label, OnPress onPress) {
		return new RobotButton(x, y, w, h, message, onPress, false, icon, null, label);
	}

	static RobotButton tab(int x, int y, int w, int h, Component message, GuiIcons.Icon icon, @Nullable ItemStack item, OnPress onPress) {
		RobotButton b = new RobotButton(x, y, w, h, message, onPress, true, icon, item, null);
		b.setTooltip(Tooltip.create(message));
		return b;
	}

	void setStyle(Style style) {
		this.style = style;
	}

	void setSelectedTab(boolean selected) {
		this.selectedTab = selected;
	}

	void setLabel(Component label) {
		this.label = label;
	}

	/** Setzt den Tooltip nur bei einer Aenderung (der Text wird jeden Frame angeboten). */
	void setIcon(GuiIcons.Icon icon) {
		this.icon = icon;
	}

	void setTip(Component tip) {
		String key = tip.getString();
		if (!key.equals(this.tipKey)) {
			this.tipKey = key;
			setTooltip(Tooltip.create(tip));
		}
	}

	static void bevel(GuiGraphicsExtractor g, int x, int y, int w, int h, int border, int fill, int hi, int lo) {
		g.fill(x, y, x + w, y + h, border);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
		g.fill(x + 1, y + 1, x + w - 1, y + 2, hi);
		g.fill(x + 1, y + 1, x + 2, y + h - 1, hi);
		g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, lo);
		g.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, lo);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor g) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();
		boolean enabled = this.active || this.style != Style.NORMAL;
		boolean hover = isHighlighted() && this.active;
		int textColor;
		if (this.tab) {
			if (this.selectedTab) {
				bevel(g, x, y, w, h + 2, 0xFF000000, 0xFFC6C6C6, 0xFFFFFFFF, 0xFFC6C6C6);
				g.fill(x + 1, y + h, x + w - 1, y + h + 3, 0xFFC6C6C6); // verschmilzt mit dem Fenster
			} else {
				bevel(g, x, y + 2, w, h - 2, hover ? 0xFFFFFFFF : 0xFF000000, hover ? 0xFFA0A0A0 : 0xFF8B8B8B, 0xFFB4B4B4, 0xFF646464);
			}
			textColor = 0xFF303030;
		} else {
			int fill;
			int hi;
			int lo;
			switch (this.style) {
				case ON -> {
					fill = 0xFF2F7A3A; // dunkleres Gruen: Symbole (Schneeflocke, Chat) und Text bleiben gut lesbar
					hi = 0xFF7FCB88;
					lo = 0xFF164A1F;
					textColor = 0xFFEFFFEF;
				}
				case PENDING -> {
					fill = 0xFFF5D750;
					hi = 0xFFFFF5AA;
					lo = 0xFFA07D0A;
					textColor = 0xFF4A3800;
				}
				default -> {
					if (this.active) {
						fill = hover ? 0xFFBDBDBD : 0xFFACACAC;
						hi = 0xFFF0F0F0;
						lo = 0xFF696969;
						textColor = 0xFF1E1E1E;
					} else {
						fill = 0xFF8F8F8F;
						hi = 0xFFA6A6A6;
						lo = 0xFF787878;
						textColor = 0xFF626262;
					}
				}
			}
			if (hover && this.style != Style.NORMAL) {
				fill = brighten(fill);
			}
			bevel(g, x, y, w, h, hover ? 0xFFFFFFFF : 0xFF000000, fill, hi, lo);
		}

		Font font = Minecraft.getInstance().font;
		int iconSize = GuiIcons.SIZE;
		int cy = y + (this.tab && !this.selectedTab ? 1 : 0) + (h - (this.tab && !this.selectedTab ? 2 : 0)) / 2;
		if (this.label == null) {
			int ix = x + (w - (this.itemIcon != null ? 16 : iconSize)) / 2;
			drawIcon(g, ix, cy, enabled, textColor);
		} else {
			drawIcon(g, x + 4, cy, enabled, textColor);
			g.text(font, this.label, x + 4 + iconSize + 2, cy - font.lineHeight / 2 + 1, textColor, false);
		}
	}

	private void drawIcon(GuiGraphicsExtractor g, int x, int cy, boolean enabled, int tint) {
		if (this.itemIcon != null) {
			g.item(this.itemIcon, x, cy - 8);
		} else if (this.icon != null) {
			this.icon.draw(g, x, cy - GuiIcons.SIZE / 2, enabled, tint);
		}
	}

	private static int brighten(int argb) {
		int r = Math.min(255, ((argb >> 16) & 0xFF) + 14);
		int gr = Math.min(255, ((argb >> 8) & 0xFF) + 14);
		int b = Math.min(255, (argb & 0xFF) + 14);
		return 0xFF000000 | (r << 16) | (gr << 8) | b;
	}
}
