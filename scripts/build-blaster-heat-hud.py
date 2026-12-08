#!/usr/bin/env python3
"""Bake 32×32 pixel-art heat gauge frames and their Minecraft bitmap font."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

assets = Path(__file__).resolve().parents[1] / "resource-pack/src/assets/mandomc"
atlas = Image.new("RGBA", (32 * 15, 32 * 12))
blue = "#52cdef"
gold = "#ffd55a"

def cursor(tick):
    return 28 - round(25 * tick / 59)

for frame in range(180):
    image = Image.new("RGBA", (32, 32))
    draw = ImageDraw.Draw(image)
    draw.rectangle((1, 12, 30, 20), fill="#101920")
    draw.line([(0, 14), (0, 18)], fill="#b1bec0")
    draw.line([(31, 14), (31, 18)], fill="#b1bec0")
    draw.line([(2, 11), (29, 11)], fill="#acbabd")
    draw.line([(2, 21), (29, 21)], fill="#53656b")
    draw.rectangle((3, 14, 28, 18), fill="#303d46")
    if 30 <= frame < 90:
        tick = frame - 30
        for low, high, color in [(18, 26, blue), (39, 45, gold)]:
            draw.rectangle((cursor(high - 1), 14, cursor(low), 18), fill=color)
        x = cursor(tick)
        color = blue if 18 <= tick < 26 else gold if 39 <= tick < 45 else "#ffffff"
        draw.line((x, 12, x, 20), fill="#ffffff")
        draw.polygon([(x-2, 9), (x+2, 9), (x, 12)], fill=color)
    else:
        step = frame % 30
        fill = round(26 * step / 29)
        color = ("#c5e1e5" if step < 16 else "#ffab52" if step < 23 else "#ff6256") if frame < 30 else (
            "#f06457" if frame < 120 else gold if frame < 150 else blue)
        if fill:
            draw.rectangle((3, 14, 2 + fill, 18), fill=color)
            draw.line((3, 14, 2 + fill, 14), fill="#fff4db")
        for x in (9, 16, 22):draw.point((x, 18), fill="#28363c")
    atlas.paste(image, (frame % 15 * 32, frame // 15 * 32))
path = assets / "textures/font/heat.png"
path.parent.mkdir(exist_ok=True, parents=True)
atlas.save(path, optimize=True)
chars = ["".join(chr(0xe000 + y * 15 + x) for x in range(15)) for y in range(12)]
(assets / "font/heat.json").write_text(json.dumps({"providers":[{"type":"bitmap","file":"mandomc:font/heat.png",
    "height":32,"ascent":20,"chars":chars}]}, indent=2) + "\n")
