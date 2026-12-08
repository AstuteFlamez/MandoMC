#!/usr/bin/env python3
"""Put Sabine Wren's paint on the existing TIE fighter surfaces."""

import json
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


def paint_region(art, box, design, midpoint=156, maximum=None, orientation=None):
    region = art.crop(box)
    color = Image.new('RGB', region.size)
    design(ImageDraw.Draw(color), color.size)
    if orientation is not None:
        color = color.transpose(orientation)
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


def hull_trim(draw, size):
    width, height = size
    draw.rectangle((0, 0, width - 1, height - 1), fill=RED)
    draw.polygon([(0, 0), (width - 1, 0), (width - 1, 6), (12, 6), (6, 13), (0, 13)], fill=ORANGE)
    draw.line([(0, 7), (5, 7), (11, 2), (width - 1, 2)], fill=GOLD, width=2)
    draw.polygon([(0, 19), (11, 19), (17, 12), (width - 1, 12), (width - 1, 18),
                  (19, 18), (13, 25), (0, 25)], fill=ORANGE)
    draw.line([(0, 24), (11, 24), (18, 16), (width - 1, 16)], fill=GOLD, width=2)
    draw.polygon([(0, height - 5), (18, height - 5), (23, height - 10), (width - 1, height - 10),
                  (width - 1, height - 1), (0, height - 1)], fill=ORANGE)


def hull_cover(draw, size):
    hull_trim(draw, size)
    # The vertical faces already finish with an orange top and bottom row.
    draw.rectangle((0, 0, size[0] - 1, size[1] - 1), outline=ORANGE)


def crown(draw, _):
    draw.rectangle((0, 0, 23, 23), fill=RED)
    draw.rounded_rectangle((4, 1, 19, 22), radius=4, fill=GOLD, outline=ORANGE, width=2)
    for x in (7, 11, 15):
        draw.rectangle((x, 9, x + 1, 18), fill=BLACK)
    draw.rectangle((10, 4, 13, 7), fill=LIGHT)


def starbird(draw, _):
    draw.rectangle((0, 0, 23, 23), fill=RED)
    draw.line([(0, 2), (4, 2), (7, 0), (17, 0), (20, 2), (23, 2)], fill=ORANGE, width=2)
    draw.polygon([(5, 4), (2, 8), (2, 14), (4, 18), (8, 21), (11, 22), (15, 21), (19, 18),
                  (21, 14), (21, 8), (18, 4), (18, 10), (16, 12), (14, 12), (14, 9), (11, 4),
                  (8, 9), (8, 12), (6, 12), (5, 10)], fill=GOLD)


def paint_plate_rim(art, emblem, boxes, seam_row):
    motif = Image.new('RGB', (24, 24))
    emblem(ImageDraw.Draw(motif), motif.size)
    # The four sides sample the existing emblem colors in their UV direction.
    edges = ([(x, 23) for x in range(24)], [(0, y) for y in range(24)],
             [(x, 0) for x in reversed(range(24))], [(23, y) for y in reversed(range(24))])
    for box, points in zip(boxes, edges):
        def rim(draw, size):
            draw.rectangle((0, 0, size[0] - 1, size[1] - 1), fill=ORANGE)
            draw.line((0, 1, size[0] - 1, 1), fill=GOLD)
            for x, point in enumerate(points):
                draw.point((x, seam_row), fill=motif.getpixel(point))

        art.paste(paint_region(art, box, rim), box[:2])


def engine_ring(draw, size):
    width, height = size
    draw.rectangle((0, 0, width - 1, height - 1), fill=RED)
    draw.polygon([(6, 1), (17, 1), (22, 6), (22, 17), (17, 22), (6, 22), (1, 17), (1, 6)], fill=GOLD)
    draw.polygon([(8, 5), (15, 5), (18, 8), (18, 15), (15, 18), (8, 18), (5, 15), (5, 8)], fill=(0, 0, 0))


def engine_frame_edge(draw, size):
    draw.rectangle((0, 0, size[0] - 1, size[1] - 1), fill=RED)


def checks(draw, size):
    width, height = size
    for y in range(0, height, 3):
        for x in range(0, width, 3):
            draw.rectangle((x, y, x + 2, y + 2), fill=LIGHT if (x // 3 + y // 3) % 2 else BLACK)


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

    surfaces = (
        ((0, 126, 34, 160), hull_trim), ((68, 160, 102, 194), hull_trim),
        ((0, 160, 34, 194), hull_trim), ((170, 126, 204, 160), hull_trim),
        ((68, 126, 102, 160), hull_cover), ((136, 160, 170, 194), hull_cover),
        ((182, 84, 206, 108), crown), ((96, 194, 120, 218), starbird),
        ((144, 194, 168, 218), engine_ring),
        ((70, 227, 74, 251), engine_frame_edge), ((74, 227, 78, 251), engine_frame_edge),
        ((225, 169, 249, 173), engine_frame_edge), ((225, 173, 249, 177), engine_frame_edge),
        ((206, 0, 220, 24), checks), ((204, 156, 218, 180), checks),
        ((228, 148, 242, 154), checks), ((230, 224, 244, 230), checks),
        ((182, 108, 196, 122), checks), ((204, 180, 218, 194), checks),
        ((220, 0, 240, 6), stripes), ((218, 183, 238, 189), stripes),
    )
    orientations = {
        (0, 126, 34, 160): Image.Transpose.FLIP_LEFT_RIGHT,
        (68, 160, 102, 194): Image.Transpose.FLIP_LEFT_RIGHT,
        (206, 0, 220, 24): Image.Transpose.ROTATE_180,
        (228, 148, 242, 154): Image.Transpose.FLIP_TOP_BOTTOM,
    }
    for box, design in surfaces:
        art.paste(paint_region(art, box, design, orientation=orientations.get(box)), box[:2])
    paint_plate_rim(art, crown, ((220, 62, 244, 66), (222, 209, 246, 213),
                                (222, 213, 246, 217), (224, 66, 248, 70)), seam_row=0)
    paint_plate_rim(art, starbird, ((224, 70, 248, 74), (224, 74, 248, 78),
                                   (224, 78, 248, 82), (225, 165, 249, 169)), seam_row=3)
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
