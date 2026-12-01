#!/usr/bin/env python3
"""Put Sabine Wren's paint on the existing TIE fighter surfaces."""

import json
from math import floor
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / 'resource-pack/src/assets'
ENGINE = ASSETS / 'modelengine'
MANDO = ASSETS / 'mandomc'
SKIN = 'sabine_wren'
TEXTURE = f'item/vehicles/skins/{SKIN}'
INNER_FACES = {'left_wing': 'east', 'right_wing': 'west'}
STOCK_PANEL = (90, 0, 181, 126)
PAINTED_PANEL = (288, 0)
ORANGE, RED, GOLD = '#ee942b', '#b84b24', '#f7cb4d'
LIGHT, BLACK, OLIVE = '#dfded0', '#2c282a', '#72975c'


def shaded(pixel, base, midpoint):
    relief = round((pixel[0] - midpoint) * 0.6)
    return tuple(max(0, min(255, channel + relief)) for channel in base) + (pixel[3],)


def paint_region(art, box, design, midpoint=156, maximum=None):
    region = art.crop(box)
    color = Image.new('RGB', region.size)
    design(ImageDraw.Draw(color), color.size)
    source = region.load()
    overlay = color.load()
    for y in range(region.height):
        for x in range(region.width):
            pixel, base = source[x, y], overlay[x, y]
            if pixel[3] and base != (0, 0, 0) and (maximum is None or pixel[0] < maximum):
                source[x, y] = shaded(pixel, base, midpoint)
    return region


def inside_panel(draw, _):
    draw.polygon([(0, 0), (90, 0), (90, 36), (55, 36), (55, 62), (69, 62), (69, 70),
                  (90, 70), (90, 95), (62, 95), (62, 108), (72, 108), (72, 125), (0, 125)], fill=ORANGE)
    draw.polygon([(0, 29), (48, 29), (48, 40), (28, 40), (28, 49), (0, 49)], fill=RED)
    draw.polygon([(0, 84), (49, 84), (49, 90), (34, 90), (34, 104), (0, 104)], fill=RED)
    for band in ((0, 8, 65, 12), (18, 17, 60, 19), (37, 24, 41, 28), (0, 31, 28, 34),
                 (0, 49, 37, 56), (0, 61, 57, 64), (0, 72, 73, 75), (11, 80, 82, 82),
                 (0, 97, 43, 101), (48, 95, 58, 104), (0, 114, 55, 117), (10, 121, 60, 123)):
        draw.rectangle(band, fill=GOLD)


def hull_trim(x, y, z):
    phase = (2 * (25 - y) + 1.15 * abs(x - 4.5) + 0.75 * abs(z - 10) + 0.3 * (z - 10)) % 17
    if phase < 3.5:
        return RED
    if phase < 5.5 or 12 <= phase < 13.25:
        return GOLD
    return ORANGE


def paint_surface(art, part, direction, pattern, emblem=None):
    left, bottom, front = part['from']
    right, top, back = part['to']
    # The unrotated face corners correspond to the model's first U and V.
    origin, across, down = {
        'north': ((right, top, front), (left, top, front), (right, bottom, front)),
        'south': ((left, top, back), (right, top, back), (left, bottom, back)),
        'east': ((right, top, back), (right, top, front), (right, bottom, back)),
        'west': ((left, top, front), (left, top, back), (left, bottom, front)),
        'up': ((left, top, front), (right, top, front), (left, top, back)),
        'down': ((left, bottom, back), (right, bottom, back), (left, bottom, front)),
    }[direction]
    u0, v0, u1, v1 = (round(value * 32) for value in part['faces'][direction]['uv'])
    bounds = (min(u0, u1), min(v0, v1), max(u0, u1), max(v0, v1))

    def design(draw, size):
        width, height = size
        for row in range(height):
            v = (row if v0 < v1 else height - 1 - row) / max(1, height - 1)
            for column in range(width):
                u = (column if u0 < u1 else width - 1 - column) / max(1, width - 1)
                point = (round(a + (b - a) * u + (c - a) * v, 6) for a, b, c in zip(origin, across, down))
                draw.point((column, row), fill=pattern(*point))
        if emblem is not None:
            emblem(draw)

    art.paste(paint_region(art, bounds, design), bounds[:2])


def crown(draw):
    draw.rectangle((1, 1, 22, 22), fill=RED)
    draw.rounded_rectangle((4, 1, 19, 22), radius=4, fill=GOLD, outline=ORANGE, width=2)
    for x in (7, 11, 15):
        draw.rectangle((x, 9, x + 1, 18), fill=BLACK)
    draw.rectangle((10, 4, 13, 7), fill=LIGHT)


def starbird(draw):
    draw.rectangle((1, 1, 22, 22), fill=RED)
    draw.polygon([(5, 4), (2, 8), (2, 14), (4, 18), (8, 21), (11, 22), (15, 21), (19, 18),
                  (21, 14), (21, 8), (18, 4), (18, 10), (16, 12), (14, 12), (14, 9), (11, 4),
                  (8, 9), (8, 12), (6, 12), (5, 10)], fill=GOLD)


def engine_ring(draw):
    draw.rectangle((1, 1, 22, 22), fill=RED)
    draw.polygon([(6, 1), (17, 1), (22, 6), (22, 17), (17, 22), (6, 22), (1, 17), (1, 6)], fill=GOLD)
    draw.polygon([(8, 5), (15, 5), (18, 8), (18, 15), (15, 18), (8, 18), (5, 15), (5, 8)], fill=(0, 0, 0))


def cockpit_window(draw):
    draw.rectangle((2, 2, 21, 21), fill=(0, 0, 0))


def checks(x, y, z):
    cell = sum(floor((value + 0.13) / 0.8) for value in (x, y, z))
    return LIGHT if cell % 2 else BLACK


def stripes(draw, size):
    for x in (3, 6, 9):
        draw.line((x, 1, x + 1, size[1] - 2), fill=OLIVE)


def soften_inner_hub_edges(art):
    # Both wings share the inward hub face and one column of each two-texel edge.
    inward_hub = ((182, 0, 206, 42), (157, 230, 158, 272), (160, 230, 161, 272),
                 (37, 236, 38, 260), (146, 236, 147, 260))
    pixels = art.load()
    for left, top, right, bottom in inward_hub:
        for y in range(top, bottom):
            for x in range(left, right):
                red, green, blue, alpha = pixels[x, y]
                if alpha and max(red, green, blue) < 55:
                    pixels[x, y] = (red + 70, green + 70, blue + 70, alpha)


def paint_atlas():
    with Image.open(ENGINE / 'textures/entity/models/tiefighter.png') as source:
        art = source.convert('RGBA')
    inward = paint_region(art, STOCK_PANEL, inside_panel, midpoint=40, maximum=90)
    art.paste(inward, PAINTED_PANEL)

    models = ENGINE / 'models/tiefighter'
    cockpit = read_json(models / 'cockpit.json')['elements']
    for index, face in ((3, 'down'), (13, 'east'), (16, 'up'), (22, 'south'), (26, 'west'), (27, 'north')):
        paint_surface(art, cockpit[index], face, hull_trim)

    for index, marked_face, design in ((1, 'down', starbird), (9, 'south', engine_ring),
                                       (20, 'up', crown), (25, 'north', cockpit_window)):
        panel = cockpit[index]
        for face in panel['faces']:
            paint_surface(art, panel, face, hull_trim, design if face == marked_face else None)

    # The left and right pylon models use the same reflected UV slots.
    left_wing = read_json(models / 'left_wing.json')['elements']
    for index in (1, 18):
        cuff = left_wing[index]
        for face in cuff['faces']:
            paint_surface(art, cuff, face, checks)

    for box in ((220, 0, 240, 6), (218, 183, 238, 189)):
        art.paste(paint_region(art, box, stripes), box[:2])
    soften_inner_hub_edges(art)
    art.save(MANDO / f'textures/{TEXTURE}.png', optimize=True)


def redirect_inner_panel(elements, wing):
    panel, = (element for element in elements if element['from'][0] == element['to'][0])
    face = panel['faces'][INNER_FACES[wing]]
    # Both faces share the factory atlas. Move only the inward UV to the painted copy.
    delta = (PAINTED_PANEL[0] - STOCK_PANEL[0]) / 32
    face['uv'][0] += delta
    face['uv'][2] += delta


def read_json(path):
    return json.loads(path.read_text())


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    elements = data.pop('elements', None)
    if elements is None:
        path.write_text(json.dumps(data, indent=2) + '\n')
        return
    header = json.dumps(data, indent=2).removesuffix('\n}')
    rows = ',\n'.join('    ' + json.dumps(element, separators=(',', ':')) for element in elements)
    path.write_text(f'{header},\n  "elements": [\n{rows}\n  ]\n}}\n')


def build_routes():
    textures = {'0': f'mandomc:{TEXTURE}'}
    for stock in sorted((ENGINE / 'items/tiefighter').glob('*.json')):
        dispatch = read_json(stock)
        model = {'parent': dispatch['model']['model'], 'textures': textures}
        route = f'vehicle_skins/{SKIN}/{stock.stem}'
        dispatch['model']['model'] = f'mandomc:{route}'
        if stock.stem in INNER_FACES:
            model['elements'] = read_json(ENGINE / f'models/tiefighter/{stock.name}')['elements']
            redirect_inner_panel(model['elements'], stock.stem)
        write_json(MANDO / f'items/{route}.json', dispatch)
        write_json(MANDO / f'models/{route}.json', model)

    stock = read_json(MANDO / 'models/item/vehicles/tiefighter.json')
    for group in stock['groups'][0]['children']:
        if group['name'] in INNER_FACES:
            redirect_inner_panel([stock['elements'][index] for index in group['children']], group['name'])
    write_json(MANDO / f'models/{TEXTURE}.json',
               {'parent': 'mandomc:item/vehicles/tiefighter', 'textures': textures, 'elements': stock['elements']})
    write_json(MANDO / f'items/vehicles/skins/{SKIN}.json',
               {'model': {'type': 'minecraft:model', 'model': f'mandomc:{TEXTURE}'}})


if __name__ == '__main__':
    paint_atlas()
    build_routes()
