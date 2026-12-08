#!/usr/bin/env python3
"""Rebuild both equipped saddles and their native-pixel atlases without touching the animal rigs.

Two texels per Blockbench unit on every face. The authored pixel marks below are drawn
at the final size: no enlarged source, resampling, stochastic noise or shared square UV.
Requires Pillow (the project's art tooling environment).
"""
import argparse
import base64
import copy
from io import BytesIO
import json
from pathlib import Path
import uuid
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
DENSITY = 2
ATLAS_SIZE = 256
# Shared saddle materials: warm leather, dusty oxblood cloth and worn brass.
PALETTE = {
    'ink': '#35261f', 'leather_shadow': '#4b3026', 'leather': '#744932',
    'leather_mid': '#87583b', 'leather_light': '#a6754a', 'edge': '#bd915e',
    'stitch': '#d2b98b', 'cloth_shadow': '#60362f', 'cloth': '#884c40',
    'cloth_light': '#a36350', 'cloth_edge': '#b89766', 'brass_shadow': '#67543b',
    'brass': '#a48a56', 'brass_light': '#d7c18c',
}
SPECS = {
    'bantha': {
        'body': 'body', 'seat': [-1, 43, 8],
        'pieces': [
            ('blanket', 'cloth', [-15, 39, -5], [13, 40.5, 19]),
            ('seat', 'seat', [-11, 40.5, -1], [9, 42.5, 15]),
            ('left_bolster', 'leather', [-13, 42.5, -1], [-10, 45, 15]),
            ('right_bolster', 'leather', [8, 42.5, -1], [11, 45, 15]),
            ('back_roll', 'leather', [-10, 42.5, 15], [8, 45.5, 18]),
            ('left_drape', 'cloth', [-15, 33.5, -4], [-13, 40, 18]),
            ('right_drape', 'cloth', [11, 33.5, -4], [13, 40, 18]),
            ('left_strap', 'strap', [-16, 24.5, 4], [-14, 40.5, 7]),
            ('right_strap', 'strap', [12, 24.5, 4], [14, 40.5, 7]),
        ],
    },
    'dewback': {
        'body': 'Body', 'seat': [0, 37, -10],
        'pieces': [
            ('blanket', 'cloth', [-10.5, 33.5, -22], [10.5, 34.5, 3]),
            ('seat', 'seat', [-8, 34.5, -19], [8, 36.5, 0]),
            ('left_bolster', 'leather', [-9, 36.5, -19], [-7, 38.5, 0]),
            ('right_bolster', 'leather', [7, 36.5, -19], [9, 38.5, 0]),
            ('back_roll', 'leather', [-7, 36.5, 0], [7, 39, 2]),
            ('left_drape', 'cloth', [-10.5, 28.5, -21], [-9.5, 34, 2]),
            ('right_drape', 'cloth', [9.5, 28.5, -21], [10.5, 34, 2]),
            ('left_strap', 'strap', [-11.5, 18.5, -12], [-9.5, 34.5, -9]),
            ('right_strap', 'strap', [9.5, 18.5, -12], [11.5, 34.5, -9]),
        ],
    },
}


def identity(species, name):
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f'mandomc:herd:{species}:{name}'))


def panel(width, height, material, face):
    """Author face-local seams and wear in native integer pixels, including long buckle straps."""
    p = PALETTE
    cloth = material == 'cloth'
    base = p['cloth'] if cloth else p['leather']
    shadow = p['cloth_shadow'] if cloth else p['leather_shadow']
    light = p['cloth_light'] if cloth else p['leather_light']
    if face == 'down':
        base = shadow
    image = Image.new('RGBA', (width, height), base)
    ink = ImageDraw.Draw(image)
    ink.rectangle((0, 0, width-1, height-1), outline=shadow)
    if width >= 4 and height >= 4:
        ink.line((1, 1, width-2, 1), fill=light)
        ink.line((1, 1, 1, height-2), fill=light)
        ink.line((1, height-2, width-2, height-2), fill=p['ink'] if not cloth else shadow)
        ink.line((width-2, 1, width-2, height-2), fill=shadow)
    if cloth and min(width, height) >= 8:
        # Woven, bound edge: continuous cloth field, a narrow ochre hem, sparse paired stitches.
        ink.rectangle((2, 2, width-3, height-3), outline=p['cloth_edge'])
        for x in range(4, width-4, 5):
            ink.line((x, 3, x+1, 3), fill=p['stitch'])
            ink.line((x, height-4, x+1, height-4), fill=p['cloth_shadow'])
        for y in range(5, height-5, 6):
            ink.line((3, y, 3, y+1), fill=p['stitch'])
            ink.line((width-4, y, width-4, y+1), fill=p['cloth_shadow'])
        if width >= 24 and height >= 12:
            # The seam is a material mark, not a raised micro-cube.
            x = width//2
            ink.line((x, 5, x, height-6), fill=p['cloth_shadow'])
            ink.line((x-1, 5, x-1, height-6), fill=p['cloth_light'])
    if not cloth and width >= 8 and height >= 6:
        ink.line((2, 2, width-3, 2), fill=p['edge'])
        for x in range(4, width-4, 5):
            ink.point((x, height-3), fill=p['stitch'])
        # Deliberate stepped clusters at edges and seams; the middle remains quiet leather.
        for x, y in [(3, 4), (width-8, height-7), (width//2-2, 4)]:
            if 1 <= x < width-5 and 2 <= y < height-3:
                ink.line((x, y, x+3, y), fill=p['leather_mid'])
                ink.line((x+1, y+1, x+4, y+1), fill=p['leather_mid'])
                ink.point((x, y-1), fill=light)
    if material == 'seat' and face in ('up', 'down'):
        inset = 4
        ink.rectangle((inset, inset, width-inset-1, height-inset-1), outline=p['leather_shadow'])
        ink.line((inset+1, inset+1, width-inset-2, inset+1), fill=p['leather_mid'])
        # Two upholstered panels with a recessed center seam and short hand stitches.
        mid = width//2
        ink.line((mid, inset+2, mid, height-inset-3), fill=p['leather_shadow'])
        ink.line((mid-1, inset+2, mid-1, height-inset-3), fill=p['leather_mid'])
        for y in range(inset+4, height-inset-3, 5):
            ink.point((inset+1, y), fill=p['stitch'])
            ink.point((width-inset-2, y), fill=p['stitch'])
    if material == 'strap' and height >= 16:
        # UV height follows the physical strap, so buckle and punched holes stay square.
        ink.line((0, 1, 0, height-2), fill=p['edge'])
        ink.line((width-1, 1, width-1, height-2), fill=p['leather_shadow'])
        middle = width//2
        for y in range(4, height-11, 4):
            ink.point((middle, y), fill=p['ink'])
        y = height-10
        ink.rectangle((1, y, width-2, y+6), fill=p['brass_shadow'])
        if width >= 5:
            ink.rectangle((2, y+1, width-3, y+5), fill=p['leather_shadow'])
        ink.line((1, y, width-2, y), fill=p['brass_light'])
        ink.line((1, y, 1, y+5), fill=p['brass'])
        ink.line((1, y+3, width-2, y+3), fill=p['brass'])
        ink.point((width-2, y+1), fill=p['stitch'])
    return image


def face_sizes(start, end):
    x, y, z = [round((b-a)*DENSITY) for a, b in zip(start, end)]
    return {'north': (x, y), 'south': (x, y), 'east': (z, y), 'west': (z, y),
            'up': (x, z), 'down': (x, z)}


def texture_and_faces(spec):
    rectangles = []
    for name, material, start, end in spec['pieces']:
        for face, (w, h) in face_sizes(start, end).items():
            rectangles.append((name, material, face, w, h))
    # Unique proportional islands with transparent gutters; stable packing on every run.
    atlas = Image.new('RGBA', (ATLAS_SIZE, ATLAS_SIZE))
    faces = {}
    x = y = 1
    row_height = 0
    for name, material, face, w, h in sorted(rectangles, key=lambda r: (-r[4], -r[3], r[0], r[2])):
        if x+w+1 > ATLAS_SIZE:
            x = 1; y += row_height+2; row_height = 0
        if y+h+1 > ATLAS_SIZE:
            raise ValueError('Saddle atlas exceeds the native 256px layout')
        atlas.paste(panel(w, h, material, face), (x, y))
        faces.setdefault(name, {})[face] = dict(uv=[x, y, x+w, y+h])
        x += w+2; row_height = max(row_height, h)
    return atlas, faces


def rebuild(species, root=ROOT):
    spec = SPECS[species]
    path = root / f'server/config/common/modelengine/blueprints/{species}.bbmodel'
    data = json.loads(path.read_text())
    groups = {g['uuid']: g for g in data.get('groups', [])}
    def find(name, nodes):
        for node in nodes:
            if isinstance(node, dict):
                group = groups.get(node['uuid'], node)
                if group.get('name') == name:
                    return node, group
                value = find(name, node.get('children', []))
                if value:
                    return value
    body, _ = find(spec['body'], data['outliner'])
    saddle = find('saddle', body['children'])
    if saddle is None:
        group = dict(name='saddle', uuid=identity(species, 'saddle'), origin=spec['seat'], rotation=[0, 0, 0],
                     export=True, visibility=True, children=[], color=0, mirror_uv=False, autouv=0)
        if groups:
            data['groups'].append({**group, 'children': []})
            node = dict(uuid=group['uuid'], children=[], isOpen=True)
        else:
            node = group
        body['children'].append(node)
        saddle = node, group
    node, group = saddle
    old = set(node.get('children', []))
    data['elements'] = [e for e in data['elements'] if e['uuid'] not in old and not e['name'].startswith('saddle_')]
    atlas, face_map = texture_and_faces(spec)
    texture_name = species+'_saddle.png'
    destination = root / 'resource-pack/src/assets/modelengine/textures/entity/models' / texture_name
    # Retain the shipped PNG encoding when the regenerated artwork is identical.
    png = None
    if destination.is_file():
        with Image.open(destination) as previous:
            if previous.size == atlas.size and previous.convert('RGBA').tobytes() == atlas.convert('RGBA').tobytes():
                png = destination.read_bytes()
    if png is None:
        encoded = BytesIO()
        atlas.save(encoded, format='PNG', optimize=False)
        png = encoded.getvalue()
    texture = next((t for t in data['textures'] if t.get('name') in ('herd_saddle.png', texture_name)), None)
    if texture is None:
        texture = copy.deepcopy(data['textures'][0]); data['textures'].append(texture)
    index = data['textures'].index(texture)
    texture.update(name=texture_name, id=str(index), uuid=identity(species, 'texture'),
                   width=ATLAS_SIZE, height=ATLAS_SIZE, uv_width=ATLAS_SIZE, uv_height=ATLAS_SIZE,
                   namespace='modelengine', folder='entity/models',
                   source='data:image/png;base64,'+base64.b64encode(png).decode())
    texture.pop('path', None)
    node['children'] = []
    for name, material, start, end in spec['pieces']:
        faces = {face: {**values, 'texture': index} for face, values in face_map[name].items()}
        cube = dict(name='saddle_'+name, type='cube', uuid=identity(species, 'piece-'+name), box_uv=False,
                    to=end, origin=spec['seat'], autouv=0, color=0, faces=faces)
        cube['from'] = start
        data['elements'].append(cube); node['children'].append(cube['uuid'])
    # Existing mount node/UUID/origin are intentionally never rewritten.
    if find('mount', body['children']) is None:
        mount = dict(name='mount', uuid=identity(species, 'mount'), origin=spec['seat'], rotation=[0, 0, 0],
                     export=True, visibility=True, children=[], color=0, mirror_uv=False, autouv=0)
        if groups:
            data['groups'].append({**mount, 'children': []}); body['children'].append(dict(uuid=mount['uuid'], children=[], isOpen=True))
        else:
            body['children'].append(mount)
    path.write_text(json.dumps(data, separators=(',', ':'))+'\n')
    destination.parent.mkdir(parents=True, exist_ok=True); destination.write_bytes(png)
    return path, destination


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__); p.add_argument('--root', type=Path, default=ROOT); args = p.parse_args()
    for species in SPECS:
        print(*rebuild(species, args.root), sep='\n')
