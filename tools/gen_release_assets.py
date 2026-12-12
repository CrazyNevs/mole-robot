#!/usr/bin/env python3
"""Erzeugt Banner (1280x640) und Icon (512x512) für die Release-Seiten.

Eigene Grafik, keine Mojang-Assets: Das Icon nutzt die Item-Textur der Mod (src/main/resources/assets/bohrroboter/textures/item/
drill_robot.png, eigene Pixelgrafik), der Banner einen Screenshot aus dem Spiel (docs/images/release/release_bridge.png,
vom ReleaseScreenshotsTest). Schrift: DejaVu Sans Bold (freie Lizenz, Bitstream Vera/DejaVu).

Aufruf: python3 tools/gen_release_assets.py
Ergebnis: docs/images/release/banner.png, icon.png und src/main/resources/assets/bohrroboter/icon.png
"""
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "images", "release")
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
FONT_REG = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
ITEM = os.path.join(ROOT, "src/main/resources/assets/bohrroboter/textures/item/drill_robot.png")


def vgradient(size, top, bottom):
    w, h = size
    img = Image.new("RGB", size)
    px = img.load()
    for y in range(h):
        t = y / (h - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        for x in range(w):
            px[x, y] = c
    return img


def icon():
    size = 512
    bg = vgradient((size, size), (62, 66, 74), (22, 24, 28)).convert("RGBA")
    d = ImageDraw.Draw(bg)
    # Tunnelwand aus groben Steinquadern
    for row in range(0, size, 64):
        for col in range(-(row // 64 % 2) * 32, size, 64):
            d.rectangle([col + 2, row + 2, col + 62, row + 62], outline=(74, 79, 87, 120), width=2)
    # warmer Lichtschein hinter dem Roboter
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    gd.ellipse([40, 90, 472, 460], fill=(255, 179, 71, 120))
    glow = glow.filter(ImageFilter.GaussianBlur(60))
    bg = Image.alpha_composite(bg, glow)
    d = ImageDraw.Draw(bg)
    d.rectangle([0, 424, size, size], fill=(107, 74, 43, 255))
    d.rectangle([0, 416, size, 424], fill=(138, 143, 152, 255))
    item = Image.open(ITEM).convert("RGBA").resize((384, 384), Image.NEAREST)
    shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).ellipse([70, 396, 450, 440], fill=(0, 0, 0, 140))
    bg = Image.alpha_composite(bg, shadow.filter(ImageFilter.GaussianBlur(8)))
    bg.alpha_composite(item, (64, 48))
    return bg.convert("RGB")


def banner(icon_img):
    w, h = 1280, 640
    shot = os.path.join(OUT, "release_bridge.png")
    if os.path.exists(shot):
        bg = Image.open(shot).convert("RGB")
        scale = max(w / bg.width, h / bg.height)
        bg = bg.resize((int(bg.width * scale), int(bg.height * scale)), Image.LANCZOS)
        bg = bg.crop(((bg.width - w) // 2, (bg.height - h) // 2, (bg.width - w) // 2 + w, (bg.height - h) // 2 + h))
    else:
        bg = vgradient((w, h), (58, 63, 71), (28, 31, 36))
    # Verlauf von links dunkel (Text) nach rechts transparent
    shade = Image.new("RGBA", (w, h))
    px = shade.load()
    for x in range(w):
        a = int(235 * max(0.0, 1 - x / (w * 0.95)) ** 0.8)
        for y in range(h):
            px[x, y] = (12, 14, 18, a)
    img = bg.convert("RGBA")
    img.alpha_composite(shade)
    d = ImageDraw.Draw(img)
    title = ImageFont.truetype(FONT, 120)
    sub = ImageFont.truetype(FONT, 44)
    small = ImageFont.truetype(FONT_REG, 28)
    d.text((70, 150), "MAULWURF", font=title, fill=(244, 241, 234), stroke_width=3, stroke_fill=(20, 22, 26))
    d.rectangle([74, 300, 74 + 540, 308], fill=(241, 194, 74))
    d.text((74, 326), "Tunnel Boring Robot", font=sub, fill=(241, 194, 74))
    d.text((76, 400), "Digs. Bridges. Seals lava and water.", font=small, fill=(201, 206, 214))
    d.text((76, 440), "Lays rails and torches behind itself.", font=small, fill=(201, 206, 214))
    d.text((76, 560), "Fabric  ·  Minecraft 26.4", font=small, fill=(160, 166, 175))
    small_icon = icon_img.resize((150, 150), Image.NEAREST)
    img.alpha_composite(small_icon.convert("RGBA"), (1080, 440))
    return img.convert("RGB")


if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    ic = icon()
    ic.save(os.path.join(OUT, "icon.png"), optimize=True)
    ic.save(os.path.join(ROOT, "src/main/resources/assets/bohrroboter/icon.png"), optimize=True)
    banner(ic).save(os.path.join(OUT, "banner.png"), optimize=True)
    print("fertig")
