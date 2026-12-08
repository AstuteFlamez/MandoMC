#!/usr/bin/env python3
"""Build approved Twi'lek atlas recolors and aliases of the existing guard geometry."""

import json
from collections import Counter
from pathlib import Path

from PIL import Image, ImageColor

PACK = Path(__file__).resolve().parents[1] / 'resource-pack'
ASSETS = PACK / 'src/assets'
MODEL = 'twilek_guard'
PARTS = ('head', 'torso', 'left_arm', 'right_arm')


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n')


def build():
    manifest = json.loads((PACK / 'twilek-palettes.json').read_text())
    modelengine = ASSETS / 'modelengine'
    mandomc = ASSETS / 'mandomc'
    source = Image.open(modelengine / f'textures/entity/models/{MODEL}.png').convert('RGBA')
    pixels = list(source.get_flattened_data())
    originals = manifest['source-skin'] + manifest['source-markings']
    color_counts = Counter(pixels)
    if [color_counts[(*ImageColor.getrgb(color), 255)] for color in originals] != [127, 145, 362, 152, 20, 52, 42]:
        raise ValueError("The Twi'lek atlas has changed. Review the skin and marking pixel masks.")

    for palette, shades in manifest['palettes'].items():
        paint = {
            (*ImageColor.getrgb(old), 255): (*ImageColor.getrgb(new), 255)
            for old, new in zip(originals, shades['skin'] + shades['markings'], strict=True)
        }
        texture = f'item/mob_variants/{MODEL}/{palette}'
        target = mandomc / f'textures/{texture}.png'
        target.parent.mkdir(parents=True, exist_ok=True)
        atlas = Image.new('RGBA', source.size)
        atlas.putdata([paint.get(pixel, pixel) for pixel in pixels])
        atlas.save(target, optimize=True)

        textures = {'0': f'mandomc:{texture}'}
        for part in PARTS:
            original = f'{MODEL}/{part}'
            alias = f'mob_variants/{MODEL}/{palette}/{part}'
            route = json.loads((modelengine / f'items/{original}.json').read_text())
            parent = route['model']['model']
            route['model']['model'] = f'mandomc:{alias}'
            write_json(mandomc / f'models/{alias}.json', {'parent': parent, 'textures': textures})
            write_json(mandomc / f'items/{alias}.json', route)

        portrait = f'tactical/{MODEL}/{palette}'
        write_json(mandomc / f'models/{portrait}.json', {
            'parent': f'mandomc:tactical/{MODEL}',
            'textures': textures,
        })
        write_json(mandomc / f'items/{portrait}.json', {
            'model': {'type': 'minecraft:model', 'model': f'mandomc:{portrait}'},
        })

    print(f"Built {len(manifest['palettes'])} Twi'lek guard palettes and Tactical Guide portraits")


if __name__ == '__main__':
    build()
