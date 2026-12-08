#!/usr/bin/env python3
"""Repaint the stock X-wing and U-wing atlases for Saw Gerrera's Partisans."""

import json
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / 'resource-pack/src/assets'
FACTORY = ASSETS / 'modelengine'
CUSTOM = ASSETS / 'mandomc'

# Shared paint ramps preserve the source's pixel shading, panel seams and wear.
HULL = {
    (239, 235, 225): (49, 51, 54),
    (212, 205, 192): (36, 38, 42),
    (184, 171, 156): (24, 26, 29),
}
OFF_WHITE = ((235, 233, 225), (201, 199, 190), (157, 158, 154))
XWING_RED = ((202, 88, 79), (174, 75, 67), (143, 62, 56))
UWING_BLUE = ((53, 86, 165), (44, 72, 140), (32, 57, 116))
DECALS = {
    'xwing': {**dict(zip(XWING_RED, OFF_WHITE)),
              (150, 61, 54): (174, 174, 168), (198, 62, 62): (207, 205, 197),
              (218, 194, 119): (110, 109, 104), (204, 174, 105): (86, 85, 82), (178, 145, 90): (65, 65, 64)},
    'uwing': {**dict(zip(UWING_BLUE, HULL.values())),
              (218, 194, 119): (129, 130, 128), (204, 174, 105): (102, 102, 100), (178, 145, 90): (77, 79, 80)},
}
UWING_MARKINGS = (
    # Wing-edge stripes, canopy roof, nose panel, and mirrored fuselage chevrons.
    ((98, 174), (105, 174), (105, 242), (98, 242)),
    ((270, 142), (307, 142), (307, 167), (270, 167)),
    ((280, 281), (317, 281), (317, 291), (280, 291)),
    ((145, 145), (155, 159), (148, 173), (157, 187), (150, 187), (140, 173), (148, 159), (139, 145)),
)


def json_asset(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n')


def build_skin(vehicle, decals):
    skin = f'partisan_{vehicle}'
    item = f'item/vehicles/skins/{skin}'
    texture = {'0': f'mandomc:{item}'}
    png = CUSTOM / f'textures/{item}.png'
    png.parent.mkdir(parents=True, exist_ok=True)
    with Image.open(FACTORY / f'textures/entity/models/{vehicle}.png') as source:
        paint = {**HULL, **decals}
        art = source.convert('RGBA')
        markings = Image.new('1', art.size)
        if vehicle == 'uwing':
            stencil = ImageDraw.Draw(markings)
            for outline in UWING_MARKINGS:
                stencil.polygon(outline, fill=1)
        light_paint = {**paint, **dict(zip(HULL, OFF_WHITE)), **dict(zip(UWING_BLUE, OFF_WHITE))}
        bounds = art.getbbox()
        pixels = art.load()
        mask = markings.load()
        for y in range(bounds[1], bounds[3]):
            for x in range(bounds[0], bounds[2]):
                r, g, b, alpha = pixels[x, y]
                palette = light_paint if mask[x, y] else paint
                color = palette.get((r, g, b))
                if color is not None and alpha:
                    pixels[x, y] = (*color, alpha)
        art.save(png, optimize=True)

    for original in sorted((FACTORY / f'items/{vehicle}').glob('*.json')):
        route = json.loads(original.read_text())
        parent = route['model']['model']
        path = f'vehicle_skins/{skin}/{original.stem}'
        route['model']['model'] = f'mandomc:{path}'
        json_asset(CUSTOM / f'items/{path}.json', route)
        json_asset(CUSTOM / f'models/{path}.json', {'parent': parent, 'textures': texture})

    json_asset(CUSTOM / f'items/vehicles/skins/{skin}.json',
               {'model': {'type': 'minecraft:model', 'model': f'mandomc:{item}'}})
    json_asset(CUSTOM / f'models/{item}.json',
               {'parent': f'mandomc:item/vehicles/{vehicle}', 'textures': texture})


if __name__ == '__main__':
    for vehicle, decals in DECALS.items():
        build_skin(vehicle, decals)
