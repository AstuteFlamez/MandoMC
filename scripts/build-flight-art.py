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

# A globe for the close approach. The chart icon depicts buildings that would be enormous from orbit.
def desert_globe():
    size = 256
    radius = 124
    source = random.Random(5941)
    # Sample seeded low-frequency geography on spherical coordinates to curve markings around the limb.
    geography = Image.new('F', (512, 256))
    for grid, weight in ((6, .48), (15, .32), (38, .15), (90, .05)):
        octave = Image.new('F', (grid*2, grid))
        octave.putdata([source.uniform(-1, 1) for _ in range(grid*grid*2)])
        octave = octave.resize(geography.size, Image.Resampling.BICUBIC)
        geography.putdata([a + weight*b for a,b in zip(geography.getdata(), octave.getdata())])
    disc = Image.new('RGBA', (size, size))
    for y in range(size):
        for x in range(size):
            nx, ny = (x+.5-size/2)/radius, (size/2-y-.5)/radius
            r = math.hypot(nx, ny)
            if r >= 1:
                continue
            nz = math.sqrt(1-r*r)
            lat, lon = math.asin(ny), math.atan2(nx, nz)
            u = (lon/math.tau + .5)*511
            v = (.5-lat/math.pi)*255
            field = geography.getpixel((int(u), int(v)))
            dust = .5 + .5*math.sin(12*lat + 3*lon + 3.3*field)
            sun = max(0, -.58*nx + .46*ny + .67*nz)
            light = .29 + .69*sun**.72
            rim = (1-nz)**3 * (.25 + .75*sun)
            tone = 34*field + 13*dust
            rgb = [round(min(255,(base+tone)*light + rim*glow)) for base,glow in
                   ((229,68),(164,79),(103,97))]
            disc.putpixel((x,y), (*rgb,round(255*min(1,(1-r)*radius))))
    return preserve_width(disc)

desert_globe().save(DEST/'tatooine.png')
# A soft, horizonless layer covers the orbital set while the destination sky and terrain are revealed.
haze = Image.new('RGB',(256,256))
for y in range(haze.height):
    t = y/(haze.height-1)
    haze.paste(tuple(round(top + (bottom-top)*t) for top,bottom in
                    ((231,185),(195,145),(151,103))), (0,y,haze.width,y+1))
haze.save(DEST/'desert_haze.png')

im = Image.open(ROOT/'artwork/planets/mandalore-generated.png').convert('RGBA')
clean = im.getchannel('A').point(lambda a: 255 if a > 48 else 0).getbbox()
im = im.crop(clean)
im.thumbnail((250,250), Image.Resampling.LANCZOS)
disc = Image.new('RGBA',(256,256))
disc.paste(im, ((256-im.width)//2,(256-im.height)//2))
preserve_width(disc).save(DEST/'mandalore.png')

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
entries = [(0xe002,'tatooine'),(0xe003,'mandalore'),(0xe030,'desert_haze')]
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
