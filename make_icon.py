#!/usr/bin/env python3
"""Generate launcher icons: blue rounded square, white invoice sheet, lines, total bar."""
import os
from PIL import Image, ImageDraw

BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "res")
SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
SS = 4  # supersample


def draw(size, round_icon=False):
    s = size * SS
    img = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Background: vertical blue gradient clipped to rounded square / circle
    bg = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bg)
    top, bottom = (37, 99, 235), (30, 58, 138)
    for y in range(s):
        t = y / s
        bd.line([(0, y), (s, y)], fill=tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,))
    mask = Image.new("L", (s, s), 0)
    md = ImageDraw.Draw(mask)
    if round_icon:
        md.ellipse([0, 0, s - 1, s - 1], fill=255)
    else:
        md.rounded_rectangle([0, 0, s - 1, s - 1], radius=int(s * 0.22), fill=255)
    img.paste(bg, (0, 0), mask)
    d = ImageDraw.Draw(img)

    # Invoice sheet
    x0, y0, x1, y1 = s * 0.30, s * 0.20, s * 0.70, s * 0.80
    d.rounded_rectangle([x0, y0, x1, y1], radius=s * 0.045, fill=(255, 255, 255, 255))
    # Header line on sheet
    d.rounded_rectangle([x0 + s * 0.06, y0 + s * 0.07, x1 - s * 0.06, y0 + s * 0.13],
                        radius=s * 0.03, fill=(29, 78, 216, 255))
    # Item lines
    for i, w in enumerate([0.28, 0.22, 0.26]):
        ly = y0 + s * (0.22 + i * 0.11)
        d.rounded_rectangle([x0 + s * 0.06, ly, x0 + s * 0.06 + s * w, ly + s * 0.045],
                            radius=s * 0.022, fill=(203, 213, 225, 255))
    # Total bar (green)
    d.rounded_rectangle([x0 + s * 0.06, y1 - s * 0.13, x1 - s * 0.06, y1 - s * 0.055],
                        radius=s * 0.03, fill=(4, 120, 87, 255))
    return img.resize((size, size), Image.LANCZOS)


for density, size in SIZES.items():
    folder = os.path.join(BASE, f"mipmap-{density}")
    os.makedirs(folder, exist_ok=True)
    draw(size, False).save(os.path.join(folder, "ic_launcher.png"))
    draw(size, True).save(os.path.join(folder, "ic_launcher_round.png"))
    print(density, size)
print("icons done")
