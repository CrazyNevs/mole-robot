#!/usr/bin/env python3
"""Erzeugt die Texturen des Bohrroboters (Phase 8): Entity 128x128, Leucht-Ebene 128x128, Item-Icon 16x16.

Aufruf aus dem Repo-Wurzelordner:  python3 tools/gen_textures.py
Benoetigt Pillow. Alles ist eigene Pixelgrafik im Minecraft-Stil, es steckt keine Mojang-Textur darin.

Die Bereiche entsprechen den texOffs-Werten in DrillRobotModel und DrillRobotGlowModel. Jeder Quader (Breite w,
Hoehe h, Tiefe d) liest aus einem Feld der Groesse (2d+2w) x (d+h) mit den Seiten
   oben (u+d, v) w*d | unten (u+d+w, v) w*d | Westen (u, v+d) d*h | Norden/vorn (u+d, v+d) w*h
   Osten (u+d+w, v+d) d*h | Sueden/hinten (u+2d+w, v+d) w*h.
"""
import random
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/bohrroboter/textures"
rnd = random.Random(42)


def shade(c, f):
    """Heller (f > 1) oder dunkler (f < 1)."""
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (255,)


def noisy(c, amp=6):
    d = rnd.randint(-amp, amp)
    return tuple(max(0, min(255, v + d)) for v in c[:3]) + (255,)


class Face:
    """Eine Seite eines Quaders als kleine Zeichenflaeche."""

    def __init__(self, w, h, base=None, amp=6):
        self.w, self.h = w, h
        self.im = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.px = self.im.load()
        if base:
            for y in range(h):
                for x in range(w):
                    self.px[x, y] = noisy(base, amp)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[x, y] = c if len(c) == 4 else c + (255,)

    def rect(self, x, y, w, h, c, noise=0):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, noisy(c, noise) if noise else c)

    def frame(self, x, y, w, h, c):
        for xx in range(x, x + w):
            self.set(xx, y, c)
            self.set(xx, y + h - 1, c)
        for yy in range(y, y + h):
            self.set(x, yy, c)
            self.set(x + w - 1, yy, c)

    def border(self, dark=0.72, light=1.12):
        """Dunkler Rand unten/rechts, heller oben/links, wie bei Vanilla-Bloecken."""
        for x in range(self.w):
            self.set(x, 0, shade(self.px[x, 0], light))
            self.set(x, self.h - 1, shade(self.px[x, self.h - 1], dark))
        for y in range(self.h):
            self.set(0, y, shade(self.px[0, y], light))
            self.set(self.w - 1, y, shade(self.px[self.w - 1, y], dark))

    def circle(self, cx, cy, r, c):
        for y in range(self.h):
            for x in range(self.w):
                if (x + 0.5 - cx) ** 2 + (y + 0.5 - cy) ** 2 <= r * r:
                    self.set(x, y, c)


def face_rects(u, v, w, h, d):
    return {
        "top": (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "west": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "east": (u + d + w, v + d, d, h),
        "south": (u + 2 * d + w, v + d, w, h),
    }


def paint_box(img, u, v, w, h, d, painter):
    """painter(face_name, breite, hoehe) -> Face oder None (dann bleibt die Seite leer)."""
    for name, (x, y, fw, fh) in face_rects(u, v, w, h, d).items():
        f = painter(name, fw, fh)
        if f is not None:
            img.paste(f.im, (x, y))


# Farben
YELLOW = (222, 168, 28)
DKYELLOW = (170, 122, 18)
STEEL = (150, 154, 162)
DKSTEEL = (84, 88, 96)
IRON = (58, 60, 66)
BLACK = (28, 28, 32)
GLASS = (96, 150, 184)
STONE = (126, 126, 126)
WOOD1 = (166, 124, 66)
WOOD2 = (112, 80, 42)
AMBER = (255, 160, 20)
FIRE = (255, 190, 40)
RED = (200, 36, 30)


# ---------------------------------------------------------------- Entity-Textur

def hull(name, w, h):
    f = Face(w, h, YELLOW, 7)
    if name == "bottom":
        return Face(w, h, DKSTEEL, 5)
    if name in ("west", "east"):
        # Warnstreifen unten, Lueftungsgitter, Nietreihe
        for x in range(w):
            for y in (h - 2, h - 1):
                f.set(x, y, BLACK if ((x + y) // 2) % 2 == 0 else YELLOW)
        for i in range(4):
            f.rect(4, 1 + i, 9, 1, DKYELLOW if i % 2 == 0 else IRON)
        f.rect(4, 1, 1, 4, IRON)
        f.rect(12, 1, 1, 4, IRON)
        f.rect(w - 6, 1, 3, 3, IRON)
        f.rect(w - 5, 2, 1, 1, STEEL)
        f.set(1, 1, DKSTEEL)
        f.set(w - 2, 1, DKSTEEL)
    elif name == "top":
        f.rect(1, 2, w - 2, 1, DKYELLOW)
        f.rect(1, h - 3, w - 2, 1, DKYELLOW)
        f.rect(2, 5, w - 4, 5, DKYELLOW)
        f.frame(2, 5, w - 4, 5, IRON)
        f.rect(2, 12, w - 4, 4, DKYELLOW)
        f.frame(2, 12, w - 4, 4, IRON)
    elif name == "north":
        f.rect(1, 1, w - 2, h - 2, DKSTEEL, 4)
        f.circle(3, 3.5, 1.4, BLACK)
        f.circle(w - 3, 3.5, 1.4, BLACK)
    elif name == "south":
        f.rect(1, 1, w - 2, 4, IRON)
        for x in range(2, w - 2, 2):
            f.rect(x, 1, 1, 4, DKSTEEL)
    f.border()
    return f


def track(frame):
    def painter(name, w, h):
        if name in ("top", "bottom"):
            f = Face(w, h, IRON, 4)
            for y in range(h):
                if (y + frame * 2) % 4 < 2:
                    f.rect(0, y, w, 1, shade(IRON, 1.55))
            f.rect(0, 0, 1, h, shade(IRON, 0.7))
            f.rect(w - 1, 0, 1, h, shade(IRON, 0.7))
            return f
        if name in ("west", "east"):
            f = Face(w, h, IRON, 4)
            # Ober- und Unterkette mit Gliedern
            for x in range(w):
                for y in (0, 1, h - 2, h - 1):
                    f.set(x, y, shade(IRON, 1.5) if (x + frame * 2) % 4 < 2 else shade(IRON, 0.85))
            f.rect(0, 2, w, h - 4, shade(DKSTEEL, 0.8), 3)
            for cx in (3.5, 9.5, 16.5, 22.5):
                f.circle(cx, 4, 1.9, STEEL)
                f.circle(cx, 4, 0.9, DKSTEEL)
            f.set(0, 1, shade(IRON, 0.7))
            f.set(w - 1, 1, shade(IRON, 0.7))
            return f
        f = Face(w, h, IRON, 4)
        f.rect(0, 0, w, 2, shade(IRON, 1.5))
        return f
    return painter


DIA = (110, 230, 235)
DIA_HI = (200, 255, 255)


def diamonds(f, pts):
    """Kleine Diamant-Bohrspitzen (Sprenkel): je ein 2x1-Fleck mit hellem Eckpixel (Wunsch aus dem Test, 11.12.)."""
    for x, y in pts:
        f.set(x, y, DIA_HI)
        f.set(x + 1, y, DIA)


def drill_base(name, w, h):
    f = Face(w, h, STEEL, 6)
    if name == "north":
        f.circle(6, 6, 5.6, shade(STEEL, 0.85))
        f.circle(6, 6, 3.2, DKSTEEL)
        for k in range(12):  # Zahnkranz am Rand: kleine dunkle Kerben
            import math
            f.set(int(6 + 5.2 * math.cos(k * math.pi / 6)), int(6 + 5.2 * math.sin(k * math.pi / 6)), IRON)
        f.rect(5, 5, 2, 2, BLACK)
        diamonds(f, [(5, 1), (9, 3), (9, 8), (5, 10), (1, 8), (1, 3), (3, 6), (7, 6)])
    elif name in ("west", "east", "top", "bottom", "south"):
        f.rect(0, 0, w, h, shade(STEEL, 0.9), 5)
        if w >= 8:
            for x in range(1, w, 4):
                f.set(x, 1, IRON)
                f.set(x, h - 2, IRON)
        if name in ("top", "bottom"):
            diamonds(f, [(2, 1), (8, 2)])
        elif name in ("west", "east"):
            diamonds(f, [(1, 2), (1, 8)])
    f.border()
    return f


def drill_mid(name, w, h):
    f = Face(w, h, shade(STEEL, 1.1), 6)
    # Spiralnut: Diagonalstreifen
    for y in range(h):
        for x in range(w):
            if (x + y) % 4 < 1:
                f.set(x, y, DKSTEEL)
    if name == "north":
        f.rect(0, 0, w, h, shade(STEEL, 1.15), 4)
        f.circle(4, 4, 2.4, DKSTEEL)
        f.circle(4, 4, 1.2, STEEL)
        diamonds(f, [(0, 1), (5, 1), (0, 6), (5, 6)])
    elif name in ("top", "bottom"):
        diamonds(f, [(1, 0)])
    elif name in ("west", "east"):
        diamonds(f, [(0, 3)])
    return f


def drill_tip(name, w, h):
    f = Face(w, h, (200, 206, 214), 5)
    for y in range(h):
        for x in range(w):
            if (x + y) % 3 == 0:
                f.set(x, y, shade((200, 206, 214), 0.7))
    if name == "north":
        f.rect(1, 1, 2, 2, (110, 230, 235))  # Diamantspitze
    return f


def drill_teeth(name, w, h):
    f = Face(w, h, DKSTEEL, 4)
    if name == "north":
        f.rect(0, 0, w, h, (110, 230, 235))
        f.set(0, 0, (200, 255, 255))
    elif name in ("west", "east"):
        f.rect(0, 0, w, h // 2 + 0, (110, 230, 235))
    return f


def cabin(name, w, h):
    f = Face(w, h, DKSTEEL, 4)
    if name in ("north", "west", "east", "south"):
        f.rect(1, 1, w - 2, h - 2, GLASS, 4)
        for i in range(0, w + h, 5):  # Spiegelung
            for k in range(2):
                f.set(2 + i - k, 1 + k, shade(GLASS, 1.35))
        if name in ("west", "east") and w >= 8:
            f.rect(w // 2, 1, 1, h - 2, DKSTEEL)  # Mittelsteg
        f.frame(0, 0, w, h, IRON)
    else:
        f.rect(0, 0, w, h, IRON, 3)
    return f


def roof(name, w, h):
    if name == "top":
        f = Face(w, h, DKSTEEL, 4)
        f.rect(0, 0, w, 2, YELLOW)
        f.rect(1, h - 3, w - 2, 1, IRON)
        f.rect(w // 2 - 1, 3, 2, 2, IRON)  # Halter fuer das Blinklicht
        f.border()
        return f
    f = Face(w, h, YELLOW, 6)
    f.rect(0, h - 1, w, 1, DKYELLOW)
    return f


def furnace(name, w, h):
    f = Face(w, h, STONE, 8)
    for y in range(2, h, 4):  # Fugen wie Bruchstein
        for x in range(w):
            f.set(x, y, shade(STONE, 0.7))
    for y in range(0, h, 4):
        for x in range((y // 4) % 2 * 2, w, 5):
            f.set(x, y + 1 if y + 1 < h else y, shade(STONE, 0.72))
    if name == "top":
        f.rect(0, 0, w, h, IRON, 3)
        f.rect(1, 1, w - 2, h - 2, DKSTEEL, 3)
    f.border(0.8, 1.08)
    return f


def door(side_face):
    def painter(name, w, h):
        f = Face(w, h, IRON, 3)
        if name == side_face:
            f.frame(0, 0, w, h, shade(IRON, 1.5))
            f.rect(1, 1, w - 2, h - 2, (18, 14, 14))
            for x in range(1, w - 1, 2):
                f.set(x, h // 2, shade(IRON, 1.6))  # Rost
        return f
    return painter


def stack(name, w, h):
    f = Face(w, h, (92, 66, 54), 5)
    if name == "top":
        f.rect(0, 0, w, h, IRON)
        f.rect(1, 1, w - 2, h - 2, BLACK)
    for y in range(1, h, 2):
        for x in range(w):
            f.set(x, y, shade((92, 66, 54), 0.78))
    return f


def housing(name, w, h):
    f = Face(w, h, DKSTEEL, 4)
    if name == "north":
        f.rect(0, 0, w, h, IRON)
        f.rect(1, 1, w - 2, h - 2, (214, 208, 170))  # Linse (aus)
        f.set(1, 1, (240, 236, 210))
    f.border(0.75, 1.1)
    return f


def lamp(color):
    def painter(name, w, h):
        f = Face(w, h, color, 5)
        f.border(0.8, 1.2)
        return f
    return painter


def tail(name, w, h):
    f = Face(w, h, shade(RED, 0.45), 4)
    f.border(0.8, 1.15)
    return f


def beacon_base(name, w, h):
    f = Face(w, h, IRON, 3)
    f.border(0.8, 1.3)
    return f


def chest(wood, band, kind):
    dark = shade(wood, 0.62)
    light = shade(wood, 1.12)

    def planks(f, w, h, horizontal=True):
        f.rect(0, 0, w, h, wood, 6)
        n = h if horizontal else w
        for i in range(1, n, 2):
            if horizontal:
                f.rect(0, i, w, 1, shade(wood, 0.86))
            else:
                f.rect(i, 0, 1, h, shade(wood, 0.86))

    def body(name, w, h):
        f = Face(w, h)
        planks(f, w, h)
        f.frame(0, 0, w, h, dark)
        if name in ("north", "south"):
            f.rect(0, 0, w, 1, light)
        if kind == "supply" and name in ("west", "east", "north", "south"):
            f.rect(w // 2 - 1 if name in ("north", "south") else 1, 0, 1 if name in ("north", "south") else 1, h, band)
        return f

    def lid(name, w, h):
        f = Face(w, h)
        planks(f, w, h, horizontal=name not in ("top", "bottom"))
        f.frame(0, 0, w, h, dark)
        if name == "top":
            f.frame(1, 1, w - 2, h - 2, shade(wood, 0.9))
        if kind == "supply" and name in ("top", "north", "south"):
            f.rect(w // 2 - 1, 0, 1, h, band)
        return f

    def latch(name, w, h):
        f = Face(w, h, band if kind == "yield" else (200, 204, 212), 3)
        f.border(0.6, 1.3)
        return f

    return body, lid, latch


def entity():
    img = Image.new("RGBA", (128, 128), (255, 0, 255, 255))
    paint_box(img, 0, 0, 10, 7, 22, hull)
    paint_box(img, 0, 29, 4, 8, 26, track(0))
    paint_box(img, 0, 63, 4, 8, 26, track(1))
    paint_box(img, 0, 97, 12, 12, 4, drill_base)
    paint_box(img, 32, 97, 8, 8, 3, drill_mid)
    paint_box(img, 32, 108, 4, 4, 3, drill_tip)
    paint_box(img, 64, 0, 8, 5, 8, cabin)
    paint_box(img, 64, 13, 10, 1, 10, roof)
    paint_box(img, 64, 24, 3, 6, 8, furnace)
    paint_box(img, 86, 24, 3, 6, 8, furnace)
    paint_box(img, 64, 38, 1, 3, 5, door("west"))
    paint_box(img, 76, 38, 1, 3, 5, door("east"))
    paint_box(img, 88, 38, 2, 4, 2, stack)
    paint_box(img, 96, 38, 3, 3, 3, housing)
    paint_box(img, 64, 46, 2, 2, 2, lamp((150, 92, 18)))
    paint_box(img, 72, 46, 2, 2, 1, tail)
    paint_box(img, 80, 46, 4, 1, 4, beacon_base)
    paint_box(img, 96, 46, 2, 2, 2, lamp((120, 24, 22)))
    for (ox, oy, kind, wood, band) in ((64, 52, "yield", WOOD1, (232, 190, 60)), (64, 64, "supply", WOOD2, (110, 130, 170))):
        body, lid, latch = chest(wood, band, kind)
        paint_box(img, ox, oy, 6, 4, 8, body)
        paint_box(img, ox + 28, oy, 6, 2, 8, lid)
        paint_box(img, ox + 56, oy, 2, 2, 1, latch)
    img.save(ROOT / "entity/drill_robot.png")


# ---------------------------------------------------------------- Leucht-Ebene

def glow_door(side_face):
    def painter(name, w, h):
        if name != side_face:
            return None
        f = Face(w, h)
        for y in range(1, h - 1):
            for x in range(1, w - 1):
                hot = (x + y) % 3 == 0
                f.set(x, y, (255, 210, 70) if hot else (240, 110, 20))
        f.set(w // 2, 1, (255, 245, 170))
        return f
    return painter


def glow_lens(name, w, h):
    if name != "north":
        return None
    f = Face(w, h)
    f.rect(1, 1, w - 2, h - 2, (255, 250, 215))
    f.set(1, 1, (255, 255, 255))
    return f


def glow_tail(name, w, h):
    if name != "south":
        return None
    return Face(w, h, (255, 50, 40), 0)


def glow_solid(color):
    def painter(name, w, h):
        return Face(w, h, color, 0)
    return painter


def glow():
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    paint_box(img, 64, 38, 1, 3, 5, glow_door("west"))
    paint_box(img, 76, 38, 1, 3, 5, glow_door("east"))
    paint_box(img, 96, 38, 3, 3, 3, glow_lens)
    paint_box(img, 72, 46, 2, 2, 1, glow_tail)
    paint_box(img, 64, 46, 2, 2, 2, glow_solid((255, 170, 30)))
    paint_box(img, 96, 46, 2, 2, 2, glow_solid((255, 40, 30)))
    img.save(ROOT / "entity/drill_robot_glow.png")


# ---------------------------------------------------------------- Gluehende Bohrspitze (Versuch)

def heat_face(base, spot):
    def painter(name, w, h):
        f = Face(w, h, base, 14)
        if name == "north":
            f.circle(w / 2, h / 2, max(1.0, w * 0.3), spot)
        return f
    return painter


def heat():
    """Rote Ebene fuer die Bohrspitze; Staerke kommt zur Laufzeit ueber den Tint. Die Bohrkopf-Textur bleibt unberuehrt."""
    img = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    paint_box(img, 0, 97, 12, 12, 4, heat_face((210, 40, 6), (235, 70, 8)))
    paint_box(img, 32, 97, 8, 8, 3, heat_face((240, 66, 8), (255, 110, 12)))
    paint_box(img, 32, 108, 4, 4, 3, heat_face((255, 120, 14), (255, 205, 70)))
    img.save(ROOT / "entity/drill_heat.png")


# ---------------------------------------------------------------- Item-Icon

def item():
    """16x16-Icon: Seitenansicht, Bohrer links, Kabine mit Blinklicht, Kisten hinten, Ketten unten."""
    pal = {
        ".": None, "Y": (222, 168, 28, 255), "y": (170, 122, 18, 255), "K": (58, 60, 66, 255), "k": (28, 28, 32, 255),
        "G": (96, 150, 184, 255), "g": (170, 210, 235, 255), "S": (150, 154, 162, 255), "s": (92, 96, 104, 255),
        "W": (210, 214, 222, 255), "D": (110, 230, 235, 255), "B": (166, 124, 66, 255), "b": (112, 80, 42, 255),
        "A": (255, 170, 30, 255), "L": (255, 250, 200, 255), "F": (255, 130, 30, 255), "C": (126, 126, 126, 255),
    }
    rows = [
        "................",
        "..........A.....",
        "........kkAkk...",
        "........kGgGk.BB",
        "..D.....kGGGkBbB",
        ".DWS...kkkkkkBBb",
        ".WSSsYYYYYYYYYYY",
        "DWSSsYyYYCFCYYYy",
        ".WSSsYYYYYCCYYYY",
        ".DWSsyyyyyyyyyyy",
        "...KKKKKKKKKKKK.",
        "..KSKSKSKSKSKSKK",
        "..KKSKKSKKSKKSKK",
        "...KKKKKKKKKKKK.",
        "................",
        "................",
    ]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, len(row))
        for x, ch in enumerate(row):
            c = pal[ch]
            if c:
                px[x, y] = c
    img.save(ROOT / "item/drill_robot.png")


if __name__ == "__main__":
    entity()
    glow()
    heat()
    item()
    print("Texturen geschrieben nach", ROOT)
