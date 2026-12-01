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
FRONT_EDGE = (296, 152, 299, 157)
REAR_EDGE = (304, 152, 307, 157)
CAP = (312, 152, 318, 157)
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


def panel_rows():
    height = 0.5
    for row in range(round((TOP - BOTTOM) / height)):
        high = TOP - row * height
        low = high - height
        inset = 1 - abs((low + high) / 2 - MIDDLE) / (TOP - MIDDLE)
        front = FRONT_TIP + inset * (FRONT_NOTCH - FRONT_TIP)
        rear = REAR_TIP + inset * (REAR_CENTER - REAR_TIP)
        yield low, high, round(front * PIXELS_PER_UNIT), round(rear * PIXELS_PER_UNIT)


def paint_panel(art, offset, outside):
    left, top = offset
    width = round((REAR_CENTER - FRONT_TIP) * PIXELS_PER_UNIT)
    height = round((TOP - BOTTOM) * PIXELS_PER_UNIT)
    panel = Image.new('RGBA', (width, height), '#29292d')
    draw = ImageDraw.Draw(panel)
    for row in range(0, height, 7):
        draw.line((0, row, width - 1, row), fill='#191a1d')
        draw.line((0, row + 1, width - 1, row + 1), fill='#333439')
    for column in range(0, width, 9):
        draw.line((column, 0, column, height - 1), fill='#202126')

    # Paint one rib surface so intersections never put two faces at the same depth.
    center_v = height // 2
    hub_u = round((9 - FRONT_TIP) * PIXELS_PER_UNIT)
    rear_u = round((REAR_TIP - FRONT_TIP) * PIXELS_PER_UNIT) - 1
    for end_v in (0, height - 1):
        draw.line((hub_u, center_v, rear_u, end_v), fill='#8a661f', width=4)
        draw.line((hub_u, center_v, rear_u, end_v), fill='#c29530', width=2)
    draw.rectangle((0, center_v - 1, width - 1, center_v + 2), fill='#a27326')
    draw.line((0, center_v, width - 1, center_v), fill='#e2b33e')

    for low, high, front, rear in panel_rows():
        start = front - round(FRONT_TIP * PIXELS_PER_UNIT)
        end = rear - round(FRONT_TIP * PIXELS_PER_UNIT) - 1
        for v in range(round((TOP - high) * PIXELS_PER_UNIT), round((TOP - low) * PIXELS_PER_UNIT)):
            if v < 3 or v >= height - 3:
                draw.line((start, v, end, v), fill='#e3b644' if v in (0, height - 3) else '#a97b29')
                continue
            draw.line((start, v, start + 2, v), fill='#c19439')
            draw.line((start + 1, v, start + 1, v), fill='#ecc456')
            draw.line((end - 2, v, end, v), fill='#a97b29')
            draw.line((end - 1, v, end - 1, v), fill='#ddad40')

    # A compact, bevel-shaded attachment plate blends into the rails.
    def hub(points, color):
        draw.polygon([(hub_u + u, center_v + v) for u, v in points], fill=color)

    hub([(-9, -4), (-4, -8), (4, -8), (9, -4), (9, 4), (4, 8), (-4, 8), (-9, 4)], '#201e1b')
    hub([(-8, -4), (-4, -7), (4, -7), (8, -4), (8, 4), (4, 7), (-4, 7), (-8, 4)], '#66676a')
    hub([(-8, -4), (-4, -7), (4, -7), (8, -4), (5, -4), (3, -5), (-3, -5), (-5, -3)], '#929393')
    hub([(-5, -3), (-3, -5), (3, -5), (5, -3), (5, 3), (3, 5), (-3, 5), (-5, 3)], '#47494d')
    draw.rectangle((hub_u - 2, center_v - 2, hub_u + 2, center_v + 2), fill='#747579')
    draw.line((hub_u - 2, center_v - 2, hub_u + 2, center_v - 2), fill='#999a98')
    for u in (-6, 6):
        draw.point((hub_u + u, center_v), fill='#cfaa55')

    if outside:
        # Bilateral shield. Its top shares the same horizontal axis as the panel ribs.
        def badge(points, color):
            draw.polygon([(hub_u + u, 15 + v) for u, v in points], fill=color)

        badge([(-11, 0), (11, 0), (11, 12), (8, 18), (0, 23), (-8, 18), (-11, 12)], '#e4b742')
        badge([(-9, 2), (9, 2), (9, 12), (6, 17), (0, 21), (-6, 17), (-9, 12)], '#29292d')
        badge([(-7, 6), (-4, 9), (-1, 5), (1, 5), (4, 9), (7, 6), (7, 12), (4, 16),
               (0, 19), (-4, 16), (-7, 12)], '#d1a130')
        draw.ellipse((hub_u - 3, 24, hub_u + 3, 31), fill='#29292d')
        for column in range(11, 51, 7):
            draw.polygon([(column, 122), (column + 3, 122), (column + 8, 115), (column + 5, 115)], fill='#ca9c31')
    art.paste(panel, (left, top))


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
    # Weathered safety bands on the forward faces of both support arms.
    for y in range(110, 120):
        for x in range(184, 194):
            if (x + y) % 6 < 2:
                pixels[x, y] = (49, 46, 40, 255)
    paint_panel(art, OUTER, outside=True)
    paint_panel(art, INNER, outside=False)
    draw = ImageDraw.Draw(art)
    for (x0, y0, x1, y1), base, light in ((FRONT_EDGE, '#9c7025', '#c49838'),
                                          (REAR_EDGE, '#8b6224', '#b38432'),
                                          (CAP, '#ac8031', '#d5a943')):
        draw.rectangle((x0, y0, x1 - 1, y1 - 1), fill=base)
        draw.line((x0 + 1, y0, x0 + 1, y1 - 1), fill=light)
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
    rows = list(panel_rows())
    for index, (low, high, start, end) in enumerate(rows):
        front = start / PIXELS_PER_UNIT + z_offset
        rear = end / PIXELS_PER_UNIT + z_offset
        faces = {'north': face(FRONT_EDGE, tint), 'south': face(REAR_EDGE, tint)}
        for name in ('east', 'west'):
            u, v = OUTER if name == outward else INNER
            start_u = u + start - FRONT_TIP * PIXELS_PER_UNIT
            end_u = u + end - FRONT_TIP * PIXELS_PER_UNIT
            first_u, last_u = (end_u, start_u) if name == 'east' else (start_u, end_u)
            faces[name] = face((first_u, v + (TOP - high) * PIXELS_PER_UNIT,
                                last_u, v + (TOP - low) * PIXELS_PER_UNIT), tint)
        if index == 0:
            faces['up'] = face(CAP, tint)
        if index == len(rows) - 1:
            faces['down'] = face(CAP, tint)
        yield {'from': [x - 0.3, low + y_offset, front],
               'to': [x + 0.3, high + y_offset, rear], 'faces': faces}

        # Close only the exposed ledges at each seam, leaving the shared interior faceless.
        if index == len(rows) - 1:
            continue
        _, _, next_start, next_end = rows[index + 1]
        for edge, adjacent, current_extends in ((start, next_start, start < next_start),
                                                (end, next_end, end > next_end)):
            if edge != adjacent:
                first, last = sorted((edge, adjacent))
                direction = 'down' if current_extends else 'up'
                y = low + y_offset
                yield {'from': [x - 0.3, y, first / PIXELS_PER_UNIT + z_offset],
                       'to': [x + 0.3, y, last / PIXELS_PER_UNIT + z_offset],
                       'faces': {direction: face(CAP, tint)}}


def is_support_arm(element, x):
    left, right = element['from'][0], element['to'][0]
    return abs((left + right) / 2 - x) > 0.5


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
            elements = [element for element in factory['elements'] if is_support_arm(element, x)]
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
            if is_support_arm(element, item_x):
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
