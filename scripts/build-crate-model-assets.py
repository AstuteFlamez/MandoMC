#!/usr/bin/env python3
"""Export hinge-centered crate parts from the editable Blockbench rigs."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / 'resource-pack'
ASSETS = ROOT / 'src/assets/mandomc'
PARTS = {
    'camtono_crate': {'body': ('body', 'cap'), 'front_flap': ('front_flap',),
                      'left_flap': ('left_flap',), 'right_flap': ('right_flap',)},
    'imperial_crate': {name: (name,) for name in ('body', 'lid', 'left_latch', 'right_latch')},
}


def write(path, payload):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, indent=2) + '\n')


def export(crate, parts):
    project = json.loads((ROOT / f'artwork/crates/{crate}.bbmodel').read_text())
    closed = json.loads((ASSETS / f'models/item/crates/{crate}.json').read_text())
    groups = {group['uuid']: group for group in project['groups']}
    roots = project['outliner'][0]['children']
    by_name = {groups[node['uuid']]['name']: node for node in roots}
    source = {}
    for cube, element in zip(project['elements'], closed['elements'], strict=True):
        if any(cube[key] != element[key] for key in ('name', 'from', 'to')):
            raise ValueError(f'{crate}: closed export and Blockbench rig diverged')
        source[cube['uuid']] = element
    for part, names in parts.items():
        origin = [8, 8, 8] if part == 'body' else groups[by_name[part]['uuid']]['origin']
        elements = []
        for name in names:
            for child in by_name[name]['children']:
                original = source[child]
                if 'rotation' in original:
                    raise ValueError(f'{crate}: articulated export expects axis-aligned cubes')
                element = dict(original)
                for key in ('from', 'to'):
                    element[key] = [v - p + 8 for v, p in zip(original[key], origin)]
                elements.append(element)
        route = f'crates/{crate}/{part}'
        write(ASSETS / f'models/item/{route}.json', {'textures': closed['textures'], 'elements': elements})
        write(ASSETS / f'items/{route}.json', {'model': {'type': 'minecraft:model', 'model': f'mandomc:item/{route}'}})


if __name__ == '__main__':
    for name, parts in PARTS.items():
        export(name, parts)
