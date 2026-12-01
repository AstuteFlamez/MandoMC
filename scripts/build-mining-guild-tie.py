#!/usr/bin/env python3
"""Build the Mining Guild TIE skin from the stock UVs and the authored stabilizer profile."""

from copy import deepcopy
import json
import math
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / 'resource-pack/src/assets'
ENGINE = ASSETS / 'modelengine'
MANDO = ASSETS / 'mandomc'
SKIN = 'mining_guild'
TEXTURE = f'item/vehicles/skins/{SKIN}'
ATLAS_SIZE = 512
PIXELS_PER_UNIT = 4
BOTTOM, MIDDLE, TOP = -12, 3.75, 19.5
FRONT_TIP, FRONT_NOTCH = -0.5, 6
REAR_TIP, REAR_CENTER = 14.25, 20.5
OUTER, INNER = (296, 8), (392, 8)
RAIL, EDGE = (296, 152, 320, 156), (328, 152, 336, 156)
WINGS = {'left_wing': (-6.5, -0.5), 'right_wing': (22.5, 0.5)}
GOLD_PALETTE = {
    (84, 84, 89): (91, 69, 26),
    (107, 108, 113): (126, 94, 29),
    (128, 129, 132): (158, 117, 33),
    (147, 147, 149): (185, 139, 38),
    (163, 163, 163): (216, 169, 48),
    (175, 182, 182): (243, 202, 68),
}


def read_json(path):
    return json.loads(path.read_text())


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    # Keep each cuboid readable without expanding every coordinate onto its own line.
    elements = data.pop('elements', None)
    if elements is None:
        path.write_text(json.dumps(data, indent=2) + '\n')
        return
    fields = json.dumps(data, indent=2).removesuffix('\n}')
    geometry = ',\n'.join('    ' + json.dumps(element, separators=(',', ':')) for element in elements)
    path.write_text(f'{fields},\n  "elements": [\n{geometry}\n  ]\n}}\n')


def paint_texture():
    source = Image.open(ENGINE / 'textures/entity/models/tiefighter.png').convert('RGBA')
    art = source.copy()
    pixels = art.load()
    left, top, right, bottom = source.getbbox()
    for y in range(top, bottom):
        for x in range(left, right):
            pixel = pixels[x, y]
            paint = GOLD_PALETTE.get(pixel[:3])
            if paint is not None:
                pixels[x, y] = (*paint, pixel[3])
    # Leave the exposed faces of the wing hubs in the stock gray metal.
    art.paste(source.crop((182, 0, 206, 84)), (182, 0))
    # Weathered safety bands on the forward faces of both support arms.
    for y in range(110, 120):
        for x in range(184, 194):
            if (x + y) % 6 < 2:
                pixels[x, y] = (49, 46, 40, 255)
    draw = ImageDraw.Draw(art)
    for x, y in (OUTER, INNER):
        width = round((REAR_CENTER - FRONT_TIP) * PIXELS_PER_UNIT)
        height = round((TOP - BOTTOM) * PIXELS_PER_UNIT)
        draw.rectangle((x, y, x + width - 1, y + height - 1), fill='#29292d')
        for row in range(0, height, 7):
            draw.line((x, y + row, x + width - 1, y + row), fill='#161719')
            draw.line((x, y + row + 1, x + width - 1, y + row + 1), fill='#34353a')
        for column in range(0, width, 9):
            draw.line((x + column, y, x + column, y + height - 1), fill='#1d1e21')
    x, y = OUTER
    badge_x = x - 10
    # The shield and curved Mining Guild symbol sit on the upper outside panels.
    shield = [(33, 16), (54, 16), (54, 29), (51, 35), (44, 40), (37, 37), (33, 31), (33, 16)]
    draw.line([(badge_x+dx, y+dy) for dx, dy in shield], fill='#e4b742', width=2)
    crest = [(37, 22), (40, 25), (43, 21), (45, 21), (48, 25), (51, 22), (50, 31),
             (47, 35), (44, 37), (40, 35), (37, 31)]
    draw.polygon([(badge_x+dx, y+dy) for dx, dy in crest], fill='#d1a130')
    draw.ellipse((badge_x+41, y+25, badge_x+47, y+34), fill='#29292d')
    for column in range(11, 51, 7):
        draw.polygon([(x+column, y+123), (x+column+3, y+123),
                      (x+column+8, y+115), (x+column+5, y+115)], fill='#ca9c31')
    rx0, ry0, rx1, ry1 = RAIL
    for row, color in enumerate(('#f2cb57', '#dbab39', '#c38f28', '#956722')):
        draw.line((rx0, ry0 + row, rx1 - 1, ry0 + row), fill=color)
    for column in (rx0 + 5, rx0 + 12):
        draw.point((column, ry0 + 2), fill='#b58526')
    ex0, ey0, ex1, ey1 = EDGE
    draw.rectangle((ex0, ey0, ex1 - 1, ey1 - 1), fill='#44382a')
    draw.line((ex0, ey0 + 1, ex1 - 1, ey0 + 1), fill='#6f562d')
    target = MANDO / f'textures/{TEXTURE}.png'
    target.parent.mkdir(parents=True, exist_ok=True)
    art.save(target, optimize=True)


def model_uv(points):
    return [round(point * 16 / ATLAS_SIZE, 6) for point in points]


def face(points, tint):
    result = {'uv': model_uv(points), 'texture': '#0'}
    if tint:
        result['tintindex'] = 0
    return result


def wing_panel(x, y_offset, z_offset, outward, tint):
    def outline(y):
        inset = 1 - abs(y - MIDDLE) / (TOP - MIDDLE)
        return (FRONT_TIP + inset * (FRONT_NOTCH - FRONT_TIP),
                REAR_TIP + inset * (REAR_CENTER - REAR_TIP))

    rows = round((TOP - BOTTOM) / 0.75)
    for row in range(rows):
        low, high = BOTTOM + row * 0.75, BOTTOM + (row + 1) * 0.75
        start, end = outline((low + high) / 2)
        start, end = (round(z * PIXELS_PER_UNIT) / PIXELS_PER_UNIT for z in (start, end))
        # Each row stops at the cut. Both faces share the same world-aligned texture coordinates.
        faces = {}
        for name in ('east', 'west'):
            u, v = OUTER if name == outward else INNER
            start_u = u + (start - FRONT_TIP) * PIXELS_PER_UNIT
            end_u = u + (end - FRONT_TIP) * PIXELS_PER_UNIT
            first_u, last_u = (end_u, start_u) if name == 'east' else (start_u, end_u)
            faces[name] = face((first_u, v + (TOP - high) * PIXELS_PER_UNIT,
                                last_u, v + (TOP - low) * PIXELS_PER_UNIT), tint)
        yield {'from': [x - 0.14, low + y_offset, start + z_offset],
               'to': [x + 0.14, high + y_offset, end + z_offset], 'faces': faces}

    perimeter = [
        (BOTTOM, FRONT_TIP), (BOTTOM, REAR_TIP), (MIDDLE, REAR_CENTER),
        (TOP, REAR_TIP), (TOP, FRONT_TIP), (MIDDLE, FRONT_NOTCH),
    ]
    for first, second in zip(perimeter, perimeter[1:] + perimeter[:1]):
        yield wing_rail(x, y_offset, z_offset, first, second, tint)
    yield wing_rail(x, y_offset, z_offset, (MIDDLE, FRONT_NOTCH), (MIDDLE, REAR_CENTER), tint)
    for tip in (BOTTOM, TOP):
        yield wing_rail(x, y_offset, z_offset, (MIDDLE, 9), (tip, REAR_TIP), tint, half_width=0.25)


def wing_rail(x, y_offset, z_offset, first, second, tint, half_width=0.42):
    (y0, z0), (y1, z1) = sorted((first, second))
    if y0 == y1:
        element = {'from': [x - 0.35, y0 + y_offset - half_width, z0 + z_offset],
                   'to': [x + 0.35, y0 + y_offset + half_width, z1 + z_offset]}
    else:
        length = math.hypot(y1 - y0, z1 - z0)
        angle = math.degrees(math.atan2(z1 - z0, y1 - y0))
        origin = [x, (y0 + y1) / 2 + y_offset, (z0 + z1) / 2 + z_offset]
        element = {'from': [x - 0.35, round(origin[1] - length / 2, 5), origin[2] - half_width],
                   'to': [x + 0.35, round(origin[1] + length / 2, 5), origin[2] + half_width],
                   'rotation': {'origin': origin, 'axis': 'x', 'angle': round(angle, 5)}}
    element['faces'] = {name: face(RAIL if name in ('east', 'west') else EDGE, tint)
                        for name in ('east', 'south', 'north', 'west', 'up', 'down')}
    return element


def is_attachment(element, x):
    left, right = element['from'][0], element['to'][0]
    height = element['to'][1] - element['from'][1]
    return abs((left + right) / 2 - x) > 0.5 or math.isclose(height, 10.5)


def build_models():
    for item in sorted((ENGINE / 'items/tiefighter').glob('*.json')):
        part = item.stem
        dispatch = read_json(item)
        key = f'vehicle_skins/{SKIN}/{part}'
        parent = dispatch['model']['model']
        dispatch['model']['model'] = f'mandomc:{key}'
        write_json(MANDO / f'items/{key}.json', dispatch)
        textures = {'0': f'mandomc:{TEXTURE}'}
        if part in WINGS:
            x, _ = WINGS[part]
            factory = read_json(ENGINE / f'models/tiefighter/{part}.json')
            outside = 'west' if x < 8 else 'east'
            elements = [element for element in factory['elements'] if is_attachment(element, x)]
            elements.extend(wing_panel(x, 0, 0, outside, tint=True))
            model = {'parent': parent, 'textures': textures, 'elements': elements}
        else:
            model = {'parent': parent, 'textures': textures}
        write_json(MANDO / f'models/{key}.json', model)

    factory = read_json(MANDO / 'models/item/vehicles/tiefighter.json')
    groups = {group['name']: group for group in factory['groups'][0]['children']}
    wing_elements = [index for part in WINGS for index in groups[part]['children']]
    elements = [element for index, element in enumerate(factory['elements']) if index not in wing_elements]
    for part, (x, item_x_offset) in WINGS.items():
        item_x = x + item_x_offset
        for index in groups[part]['children']:
            element = factory['elements'][index]
            if is_attachment(element, item_x):
                elements.append(element)
        outside = 'west' if x < 8 else 'east'
        elements.extend(wing_panel(item_x, 11.5, -1, outside, tint=False))
    display = deepcopy(factory['display'])
    display['gui']['rotation'] = [16, -146, 8]
    write_json(MANDO / f'models/{TEXTURE}.json',
               {'textures': {'0': f'mandomc:{TEXTURE}', 'particle': '#0'}, 'display': display, 'elements': elements})
    write_json(MANDO / f'items/vehicles/skins/{SKIN}.json',
               {'model': {'type': 'minecraft:model', 'model': f'mandomc:{TEXTURE}'}})


if __name__ == '__main__':
    paint_texture()
    build_models()
