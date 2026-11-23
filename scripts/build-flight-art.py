#!/usr/bin/env python3
"""Bake flight bitmap glyphs and the vanilla loading panorama from a common seeded night sky."""
from pathlib import Path
import json
import math
import random
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1] / 'resource-pack'
ASSETS = ROOT / 'src/assets'
DEST = ASSETS / 'mandomc/textures/font/flight'
DEST.mkdir(parents=True, exist_ok=True)
rng = random.Random(73107)
palette = [(168, 200, 255), (212, 231, 255), (255, 246, 229), (113, 184, 232)]
stars = []
for _ in range(2600):
    y = rng.uniform(-1, 1)
    angle = rng.uniform(0, math.tau)
    r = math.sqrt(1 - y*y)
    color = rng.choice(palette)
    light = rng.uniform(.45, 1)
    stars.append(((r*math.sin(angle), y, r*math.cos(angle)),
                  tuple(round(c*light) for c in color), rng.random()**4))

def sky(size, right, up, front, field, streaks=False):
    w, h = size
    im = Image.new('RGB', size, (5, 10, 25))
    draw = ImageDraw.Draw(im)
    def dot(a, b):
        return sum(i*j for i, j in zip(a,b))
    for direction, color, bright in stars:
        z = dot(direction, front)
        if z <= .02:
            continue
        x, y = dot(direction, right)/z, dot(direction, up)/z
        px, py = w/2 + x*field, h/2 - y*field
        if not (-8 < px < w+8 and -8 < py < h+8):
            continue
        radius = bright * (.85 if not streaks else 1.4)
        if streaks and bright > .22:
            draw.line((px, py, px+(px-w/2)*.055*bright, py+(py-h/2)*.055*bright), fill=color, width=1)
        draw.ellipse((px-radius, py-radius, px+radius, py+radius), fill=color)
    return im

dest_pan = ASSETS / 'minecraft/textures/gui/title/background'
dest_pan.mkdir(parents=True, exist_ok=True)
faces = [((1,0,0),(0,1,0),(0,0,1)),((0,0,-1),(0,1,0),(1,0,0)),
         ((-1,0,0),(0,1,0),(0,0,-1)),((0,0,1),(0,1,0),(-1,0,0)),
         ((1,0,0),(0,0,-1),(0,1,0)),((1,0,0),(0,0,1),(0,-1,0))]
for i, axes in enumerate(faces):
    sky((512,512), *axes, 256, True).save(dest_pan / f'panorama_{i}.png')
    sky((256,256), *axes, 128).save(DEST/f'sky_{i}.png')

def preserve_width(im):
    # Bitmap fonts measure the rightmost inked column. Keep the optical center at the image center.
    im.putpixel((im.width-1, 0), (0, 0, 0, 1))
    return im

for name in ('tatooine','mandalore'):
    im = Image.open(ROOT/f'artwork/planets/{name}-generated.png').convert('RGBA')
    clean = im.getchannel('A').point(lambda a: 255 if a > 48 else 0).getbbox()
    im = im.crop(clean)
    im.thumbnail((250,250), Image.Resampling.LANCZOS)
    disc = Image.new('RGBA',(256,256))
    disc.paste(im, ((256-im.width)//2,(256-im.height)//2))
    preserve_width(disc).save(DEST/(name+'.png'))

for layer in range(3):
    w, h = 512, 256
    im = Image.new('RGBA',(w,h))
    draw = ImageDraw.Draw(im)
    for _ in range(125):
        angle = rng.uniform(0, math.tau)
        radius = 7 + rng.random()**1.25 * 320
        x, y = radius*math.cos(angle), radius*math.sin(angle)
        length = rng.uniform(.23,.58)
        color = rng.choice([(240,249,255),(150,213,255),(98,174,255),(194,211,255)])
        width = rng.choice([1,1,2])
        for segment in range(5):
            a, b = 1 + length*segment/5, 1 + length*(segment+1)/5
            draw.line((w/2+x*a,h/2+y*a,w/2+x*b,h/2+y*b),fill=(*color,45+segment*48),width=width)
    preserve_width(im).save(DEST/f'streak_{layer}.png')

font = ASSETS / 'mandomc/font/flight.json'
font.parent.mkdir(parents=True,exist_ok=True)
providers = []
entries = [(0xe002,'tatooine'),(0xe003,'mandalore')]
entries += [(0xe004+i,f'streak_{i}') for i in range(3)]
entries += [(0xe020+i,f'sky_{i}') for i in range(6)]
for code, name in entries:
    chars = chr(code)
    if name.startswith('streak'):
        chars += chr(code+16)
        path = DEST/(name+'.png')
        im = Image.open(path).convert('RGBA')
        im.putpixel((255,0),(0,0,0,1))
        im.save(path)
    providers.append({'type':'bitmap','file':f'mandomc:font/flight/{name}.png',
                      'height':128,'ascent':64,'chars':[chars]})
providers.append({'type':'space','advances':{chr(0xe00f):-1}})
font.write_text(json.dumps({'providers':providers}, indent=2)+'\n')
