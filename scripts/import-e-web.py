#!/usr/bin/env python3
"""Export the E-Web display models, route its packed inventory sprite and build both holograms."""
import base64
import json
from pathlib import Path
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'resource-pack/art-sources/e-web/cannon.bbmodel'
ASSETS = ROOT / 'resource-pack/src/assets/mandomc'
PIVOT = (0, 8.5, 4.5)
SCALE = 1.152  # 0.072 blocks per source unit, with a centered hinge on the 2×2 pad.

# The supplied free-format model has no outliner groups. These are the barrel,
# receiver, sight and rear grips. The pedestal, generator and its cable stay fixed.
HEAD = {
    '097acd26-ee14-15dc-4b49-f3c18ebf7bd0', 'f9ec9aaa-e1be-cd1c-ddf7-1995318d8adc',
    '11adb4a6-b5ab-9f19-d17b-74bb5565d582', '05730f38-f66d-99cf-1ad7-23f00b46ebbe',
    '4e6a5161-a51d-ff18-57bb-b8226094d0f7', '90bf4e6f-182e-1197-5752-c9bebbad4ed2',
    'cc22130c-b897-a262-4752-6114cb3329ca', '9fecc96b-666c-51d8-74e6-9fdad6985c01',
    '38e571d3-8807-49ab-2430-2e0f1069c090', 'ca26ae43-75ca-9ccd-7af0-33139f7cfa4b',
    '49370e9e-7142-ad94-996c-8097fff037d6',
}
POWER_BANK = {
    '51761975-8cdc-9871-4ba8-08fcc0382421', '705f75df-266d-9d1a-e2ae-a1514fd5f9e0',
    'b40f60c6-d104-7bff-01da-9fb42ef7e0e4', '5b287971-46d4-e6e1-2680-ac59081a7aed',
    'f87ea67a-9171-dc25-14a9-7c8342940462', 'f48694cf-d423-3e48-29e0-44209883b2b7',
}
POWER_CABLE = 'feecead5-8eaf-a4b7-7536-f690b8f0872a'


def point(coords, head):
    # NONE item display renders the center of the Java model at (8,8,8).
    # Base/full spawn half a block above ground, head spawns on the hinge.
    center_y = PIVOT[1] if head else 8 / SCALE
    return [round(8 + (n - c) * SCALE, 6) for n, c in zip(coords, (PIVOT[0], center_y, PIVOT[2]))]


def cube(element, texture, head=False):
    result = {key: point(element[key], head) for key in ('from', 'to')}
    # Move the supply 0.09 blocks closer to the mount so it fits the four cells.
    # The straight ground cable is the only segment whose length changes.
    if element['uuid'] in POWER_BANK:
        for coords in result.values():
            coords[0] = round(coords[0] - 1.25 * SCALE, 6)
    if element['uuid'] == POWER_CABLE:
        result['to'][0] = round(result['to'][0] - 1.25 * SCALE, 6)
    angles = element.get('rotation')
    if angles and any(angles):
        result['rotation'] = {'origin': point(element['origin'], head), **dict(zip('xyz', angles))}
    faces = {}
    for direction, face in element['faces'].items():
        if face.get('texture') is None:
            continue
        if face['texture'] != 0:
            raise ValueError(f'Unexpected texture slot on {element["uuid"]}')
        uv_size = [texture['uv_width'], texture['uv_height']] * 2
        faces[direction] = {'uv': [v * 16 / size for v, size in zip(face['uv'], uv_size)], 'texture': '#0'}
        if face.get('rotation'):
            faces[direction]['rotation'] = face['rotation']
    return {**result, 'faces': faces}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n')


def export():
    source = json.loads(SOURCE.read_text())
    texture, = source['textures']
    texture_path = ASSETS / 'textures/item/cannon/e_web.png'
    texture_path.parent.mkdir(parents=True, exist_ok=True)
    texture_path.write_bytes(base64.b64decode(texture['source'].split(',', 1)[1], validate=True))

    elements = [e for e in source['elements'] if e.get('export', True)]
    if not HEAD.issubset(e['uuid'] for e in elements):
        raise ValueError('Missing E-Web head cubes; check the source grouping')
    parts = {
        'e_web': elements,
        'e_web_base': [e for e in elements if e['uuid'] not in HEAD],
        'e_web_head': [e for e in elements if e['uuid'] in HEAD],
    }
    for name, part in parts.items():
        model_name = 'item/cannon/' + name
        model = {
            'textures': {'0': 'mandomc:item/cannon/e_web', 'particle': '#0'},
            'elements': [cube(e, texture, head=name == 'e_web_head') for e in part],
        }
        if name == 'e_web':
            model['display'] = {
                'gui': {'rotation': [24, 137, 0], 'translation': [0, -0.5, 0], 'scale': [0.56] * 3},
                'ground': {'translation': [0, 2, 0], 'scale': [0.25] * 3},
                'fixed': {'scale': [0.4] * 3},
                'thirdperson_righthand': {'rotation': [0, 90, 0], 'scale': [0.35] * 3},
                'thirdperson_lefthand': {'rotation': [0, 90, 0], 'scale': [0.35] * 3},
                'firstperson_righthand': {'rotation': [0, 25, 0], 'scale': [0.33] * 3},
                'firstperson_lefthand': {'rotation': [0, 25, 0], 'scale': [0.33] * 3},
            }
        write_json(ASSETS / 'models' / (model_name + '.json'), model)
        route = {'type': 'minecraft:model', 'model': 'mandomc:' + model_name}
        if name == 'e_web':
            packed = 'item/cannon/e_web_packed'
            write_json(ASSETS / 'models' / (packed + '.json'), {
                'parent': 'minecraft:item/generated',
                'textures': {'layer0': 'mandomc:' + packed},
            })
            route = {
                'type': 'minecraft:select',
                'property': 'minecraft:display_context',
                'cases': [{'when': 'gui', 'model': {'type': 'minecraft:model', 'model': 'mandomc:' + packed}}],
                'fallback': route,
            }
        write_json(ASSETS / 'items/cannon' / (name + '.json'), {'model': route})
    subprocess.run([sys.executable, ROOT / 'scripts/build-placement-preview-assets.py', 'mandomc:cannon/e_web'],
                   check=True)


if __name__ == '__main__':
    export()
