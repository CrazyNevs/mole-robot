package de.bohrroboter.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Kleine Pixel-Symbole fuer das Maulwurf-Menue, alle ohne Textur direkt mit {@code fill} gezeichnet.
 * Einfarbige Symbole (Pfeile, Start, Stopp) nehmen die Farbe des Knopfes, bunte Symbole bleiben bunt
 * und werden bei gesperrtem Knopf grau.
 */
final class GuiIcons {
	/** Standardgroesse der Symbole in Knoepfen. */
	static final int SIZE = 12;

	@FunctionalInterface
	interface Icon {
		/** Zeichnet das Symbol mit der linken oberen Ecke bei (x, y); {@code tint} ist die Knopf-Textfarbe. */
		void draw(GuiGraphicsExtractor g, int x, int y, boolean enabled, int tint);
	}

	private GuiIcons() {
	}

	/** Ausgefuelltes Dreieck; {@code dir}: 'l', 'r', 'u' oder 'd' (Richtung der Spitze). */
	static void triangle(GuiGraphicsExtractor g, int x, int y, int w, int h, char dir, int color) {
		switch (dir) {
			case 'r' -> {
				for (int i = 0; i < w; i++) {
					int len = Math.max(1, Math.round(h * (w - i) / (float) w));
					int top = y + (h - len) / 2;
					g.fill(x + i, top, x + i + 1, top + len, color);
				}
			}
			case 'l' -> {
				for (int i = 0; i < w; i++) {
					int len = Math.max(1, Math.round(h * (i + 1) / (float) w));
					int top = y + (h - len) / 2;
					g.fill(x + i, top, x + i + 1, top + len, color);
				}
			}
			case 'u' -> {
				for (int j = 0; j < h; j++) {
					int len = Math.max(1, Math.round(w * (j + 1) / (float) h));
					int left = x + (w - len) / 2;
					g.fill(left, y + j, left + len, y + j + 1, color);
				}
			}
			default -> {
				for (int j = 0; j < h; j++) {
					int len = Math.max(1, Math.round(w * (h - j) / (float) h));
					int left = x + (w - len) / 2;
					g.fill(left, y + j, left + len, y + j + 1, color);
				}
			}
		}
	}

	private static void rect(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		g.fill(x, y, x + w, y + h, color);
	}

	private static int gray(boolean enabled, int color) {
		return enabled ? color : 0xFF7C7C7C;
	}

	/** Zeichnet eine Pixelgrafik; {@code palette} ordnet Zeichen Farben zu ('.' = leer). */
	private static void bitmap(GuiGraphicsExtractor g, int x, int y, String[] rows, String keys, int[] colors, boolean enabled) {
		for (int j = 0; j < rows.length; j++) {
			for (int i = 0; i < rows[j].length(); i++) {
				int k = keys.indexOf(rows[j].charAt(i));
				if (k >= 0) {
					rect(g, x + i, y + j, 1, 1, gray(enabled, colors[k]));
				}
			}
		}
	}

	static Icon arrow(char dir) {
		return (g, x, y, enabled, tint) -> triangle(g, x + 1, y + 1, 10, 10, dir, tint);
	}

	static final Icon PLAY = (g, x, y, enabled, tint) -> triangle(g, x + 2, y + 1, 9, 10, 'r', tint);
	static final Icon STOP = (g, x, y, enabled, tint) -> rect(g, x + 2, y + 2, 8, 8, enabled ? 0xFFB02020 : 0xFF7C7C7C);

	static final Icon DRILL = (g, x, y, enabled, tint) -> {
		triangle(g, x, y, 12, 12, 'r', gray(enabled, 0xFF787880));
		triangle(g, x + 2, y + 3, 6, 6, 'r', gray(enabled, 0xFF3C3C44));
	};

	static final Icon DRIVE = (g, x, y, enabled, tint) -> {
		triangle(g, x, y + 2, 6, 8, 'r', gray(enabled, 0xFF4A4A52));
		triangle(g, x + 6, y + 2, 6, 8, 'r', gray(enabled, 0xFF4A4A52));
	};

	static final Icon BRIDGE = (g, x, y, enabled, tint) -> {
		rect(g, x, y + 3, 12, 4, gray(enabled, 0xFF8C8C8C));
		rect(g, x, y + 3, 12, 1, gray(enabled, 0xFFC4C4C4));
		rect(g, x + 1, y + 7, 2, 5, gray(enabled, 0xFF5C5C5C));
		rect(g, x + 9, y + 7, 2, 5, gray(enabled, 0xFF5C5C5C));
	};

	private static final String[] DROP = {
			"....b....", "....b....", "...bbb...", "...bbb...", "..bbbbb..", "..bbbbb..",
			".bbbbbbb.", "bbbhbbbbb", "bbhhbbbbb", "bbbbbbbbb", ".bbbbbbb.", "..bbbbb..",
	};
	static final Icon FLUID = (g, x, y, enabled, tint) ->
			bitmap(g, x + 1, y, DROP, "bh", new int[] {0xFF3C78E6, 0xFFAAD2FF}, enabled);

	static final Icon GLASS = (g, x, y, enabled, tint) -> {
		rect(g, x, y, 12, 12, gray(enabled, 0xFF1E1E1E));
		rect(g, x + 1, y + 1, 10, 10, gray(enabled, 0xFFB9E6F0));
		rect(g, x + 2, y + 2, 2, 2, gray(enabled, 0xFFFFFFFF));
		rect(g, x + 4, y + 4, 2, 2, gray(enabled, 0xFFFFFFFF));
	};

	static final Icon RAIL = (g, x, y, enabled, tint) -> {
		for (int i = 0; i < 12; i += 3) {
			rect(g, x, y + i + 1, 12, 2, gray(enabled, 0xFF785530));
		}
		rect(g, x + 2, y, 2, 12, gray(enabled, 0xFF9A9AA0));
		rect(g, x + 8, y, 2, 12, gray(enabled, 0xFF9A9AA0));
	};

	static final Icon TRACKS = RAIL;

	/** Papierkorb (Filter "Wertloses aussortieren"). */
	static final Icon BIN = (g, x, y, enabled, tint) -> {
		int lid = gray(enabled, 0xFF9A9AA2);
		int body = gray(enabled, 0xFF6E6E78);
		rect(g, x + 4, y, 4, 1, lid);
		rect(g, x + 1, y + 1, 10, 2, lid);
		rect(g, x + 2, y + 3, 8, 8, body);
		rect(g, x + 4, y + 4, 1, 6, gray(enabled, 0xFF3C3C44));
		rect(g, x + 7, y + 4, 1, 6, gray(enabled, 0xFF3C3C44));
	};

	/** Kleine Schneeflocke (9 x 9) fuer die Kuehlanzeige im Temperaturbalken, damit sie vollstaendig im Balken bleibt. */
	static final Icon SNOWFLAKE_SMALL = (g, x, y, enabled, tint) -> {
		int c = gray(enabled, 0xFF9FD8F5);
		rect(g, x + 4, y, 1, 9, c);
		rect(g, x, y + 4, 9, 1, c);
		for (int i = 1; i < 4; i++) {
			rect(g, x + 4 - i, y + 4 - i, 1, 1, c);
			rect(g, x + 4 + i, y + 4 - i, 1, 1, c);
			rect(g, x + 4 - i, y + 4 + i, 1, 1, c);
			rect(g, x + 4 + i, y + 4 + i, 1, 1, c);
		}
	};

	/** Schneeflocke (Schalter "Automatisch kuehlen"). */
	static final Icon SNOWFLAKE = (g, x, y, enabled, tint) -> {
		int c = gray(enabled, 0xFF9FD8F5);
		rect(g, x + 5, y, 2, 12, c);
		rect(g, x, y + 5, 12, 2, c);
		for (int i = 1; i < 5; i++) {
			rect(g, x + i + 1, y + i + 1, 1, 1, c);
			rect(g, x + 10 - i, y + i + 1, 1, 1, c);
			rect(g, x + i + 1, y + 10 - i, 1, 1, c);
			rect(g, x + 10 - i, y + 10 - i, 1, 1, c);
		}
	};
	/** Sprechblase fuer die Chat-Meldungen; {@code dots} Punkte darin: 1 = nur Besitzer, 3 = alle, 0 = aus (durchgestrichen). */
	static Icon chat(int dots) {
		return (g, x, y, enabled, tint) -> {
			int body = gray(enabled, dots == 0 ? 0xFF8A8A90 : 0xFFE8E8F0);
			rect(g, x + 1, y + 1, 10, 7, body);
			rect(g, x + 2, y + 8, 3, 2, body);
			rect(g, x + 2, y + 10, 1, 1, body);
			int dot = gray(enabled, 0xFF3C3C44);
			if (dots == 1) {
				rect(g, x + 5, y + 4, 2, 2, dot);
			} else if (dots == 3) {
				rect(g, x + 3, y + 4, 2, 2, dot);
				rect(g, x + 5, y + 4, 2, 2, dot);
				rect(g, x + 7, y + 4, 2, 2, dot);
			} else {
				for (int i = 0; i < 10; i++) {
					rect(g, x + 1 + i, y + 9 - i, 2, 1, gray(enabled, 0xFFB02020));
				}
			}
		};
	}

	static final Icon CHAT_OWNER = chat(1);
	static final Icon CHAT_ALL = chat(3);
	static final Icon CHAT_OFF = chat(0);

	static final Icon TORCH = (g, x, y, enabled, tint) -> {
		rect(g, x + 4, y + 4, 3, 8, gray(enabled, 0xFF82592D));
		rect(g, x + 3, y, 5, 5, gray(enabled, 0xFFFFC832));
		rect(g, x + 4, y + 1, 3, 2, gray(enabled, 0xFFFFF596));
	};

	/** Palette der 16 x 16 grossen Reiter-Symbole (Zeichen -> Farbe), passend zu den Farben des Roboters. */
	private static final String TAB_KEYS = "kNnmBbdGgoSstrRyfw";
	private static final int[] TAB_COLORS = {
			0xFF1E1A16, 0xFFB0B0B4, 0xFF808084, 0xFF525258, 0xFFAA7430, 0xFF7A4E24, 0xFF482C14, 0xFFFFD860, 0xFFE0A020,
			0xFF966810, 0xFFC8CCD4, 0xFF8C9098, 0xFF4E525C, 0xFFC03028, 0xFFF46858, 0xFFFFE860, 0xFFF08020, 0xFF8A5A2B,
	};

	private static final String[] TAB_ERTRAG = {
			"................",
			"................",
			"......kkkk......",
			"....kkNNnnkk....",
			"...kNNnNNnnmk...",
			"..kkNnNmkNnnmkk.",
			".kkkkkkkkkkkkkk.",
			".kBBBBBBBBBBBBk.",
			".kBbbbbbbbbbbbk.",
			".kddddddddddddk.",
			".kkkkkkGGkkkkkk.",
			".kbbbbgobbbbbbk.",
			".kbbbbbbbbbbbbk.",
			".kbbbbbbbbbbbbk.",
			".kddddddddddddk.",
			".kkkkkkkkkkkkkk.",
	};
	private static final String[] TAB_VORRAT = {
			"...........kSkSk",
			"..kk..kkkkkkSwSk",
			".kyykkNNNNNkSkSk",
			".kffkkNnnnmkSwSk",
			".kwwkkNnnnmkSkSk",
			".kwwkkNnnnmkSwSk",
			".kwwkkNnnnmkSkSk",
			".kwwkkNnnnmkSwSk",
			".kkkkkkkkkkkkkkk",
			".kGGGGGGGGGGGGk.",
			".kdddBBBBBBBBdk.",
			".kBBBdddBBBddBk.",
			".kBBBBBBdddBBBk.",
			".kBBBdddBBBddBk.",
			".kbbbbbbbbbbbbk.",
			".kkkkkkkkkkkkkk.",
	};
	private static final String[] TAB_STEUERUNG = {
			"................",
			"................",
			"......kkkkk.....",
			".....kRRrrrk....",
			".....kRrrrrk....",
			".....krrrrrk....",
			"......kkkkk.....",
			".......kSk......",
			".......kSk......",
			".......kSk......",
			".......kst......",
			"..kkkkkkkkkkkk..",
			".kSSSSSSSSSSSSk.",
			".kttttgggtttttk.",
			".kttttttttttttk.",
			".kkkkkkkkkkkkkk.",
	};
	private static final String[] TAB_OPTIONEN = {
			"..kkkkk.........",
			".kkGggkkkkkkkkk.",
			".skGggktttttttt.",
			".kkGggkkkkkkkkk.",
			"..kkkkk.........",
			"........kkkkk...",
			".kkkkkkkkGggkkk.",
			".ssssssskGggktt.",
			".kkkkkkkkGggkkk.",
			"........kkkkk...",
			"....kkkkk.......",
			".kkkkGggkkkkkkk.",
			".ssskGggktttttt.",
			".kkkkGggkkkkkkk.",
			"....kkkkk.......",
			"................",
	};

	/** Zeichnet ein 16 x 16 Reiter-Symbol in der 12er-Box des Knopfes; {@code dy} gleicht aus, dass die Bilder unterschiedlich hoch im Raster sitzen (Mitte aller Symbole auf Zeile 9). */
	private static Icon tabIcon(String[] rows, int dy) {
		return (g, x, y, enabled, tint) -> bitmap(g, x - 2, y - 2 + dy, rows, TAB_KEYS, TAB_COLORS, true);
	}

	static final Icon TAB_YIELD = tabIcon(TAB_ERTRAG, 0);
	static final Icon TAB_SUPPLY = tabIcon(TAB_VORRAT, 1);
	static final Icon TAB_CONTROL = tabIcon(TAB_STEUERUNG, 0);
	static final Icon TAB_OPTIONS = tabIcon(TAB_OPTIONEN, 2);

	/** Kleines „i“ fuer das Infofeld. */
	static final Icon INFO = (g, x, y, enabled, tint) -> {
		rect(g, x + 5, y, 2, 2, tint);
		rect(g, x + 3, y + 3, 3, 1, tint);
		rect(g, x + 5, y + 3, 2, 7, tint);
		rect(g, x + 3, y + 10, 6, 1, tint);
	};

	/** Haken (7 x 6), fuer eingeschaltete Schalter. */
	static void check(GuiGraphicsExtractor g, int x, int y, int color) {
		rect(g, x, y + 3, 2, 2, color);
		rect(g, x + 1, y + 4, 2, 2, color);
		rect(g, x + 2, y + 3, 2, 2, color);
		rect(g, x + 3, y + 2, 2, 2, color);
		rect(g, x + 4, y + 1, 2, 2, color);
		rect(g, x + 5, y, 2, 2, color);
	}

	/** Flammen-Symbol (wie im Ofen); '#' = Flamme, 'o' = heller Kern. */
	private static final String[] FLAME = {
			".....#.......",
			".....##...#..",
			".#...###..##.",
			".##.####..##.",
			".###.#####.#.",
			".####.#o#####",
			"..###.ooo###.",
			"..###ooooo##.",
			"..##ooooooo#.",
			"..##ooooooo#.",
			"..#ooooooooo.",
			"...#ooooooo#.",
			"....#######..",
	};
	static final int FLAME_W = 13;
	static final int FLAME_H = FLAME.length;

	/** Zeichnet die Flamme; {@code fraction} (0..1) bestimmt, wie viel von unten gefuellt (orange) statt grau ist. */
	static void flame(GuiGraphicsExtractor g, int x, int y, float fraction) {
		int litRows = Math.round(FLAME_H * fraction);
		if (fraction > 0.0F && litRows == 0) {
			litRows = 1;
		}
		for (int row = 0; row < FLAME_H; row++) {
			boolean lit = row >= FLAME_H - litRows;
			String line = FLAME[row];
			for (int col = 0; col < FLAME_W; col++) {
				char c = line.charAt(col);
				if (c == '.') {
					continue;
				}
				int color = lit ? (c == 'o' ? 0xFFFFD23C : 0xFFE8761A) : (c == 'o' ? 0xFF6E6E6E : 0xFF555555);
				rect(g, x + col, y + row, 1, 1, color);
			}
		}
	}
}
