import base64
import json
from itertools import product
import math
import unittest
from pathlib import Path

from PIL import Image


PACK = Path(__file__).resolve().parents[2] / 'resource-pack'
ASSETS = PACK / 'src/assets/mandomc'


def model(key, context='none'):
    route = json.loads((ASSETS / 'items' / (key + '.json')).read_text())['model']
    if route['type'] == 'minecraft:select':
        assert route['property'] == 'minecraft:display_context'
        route = next((case['model'] for case in route['cases'] if case['when'] == context), route['fallback'])
    reference = route['model'].removeprefix('mandomc:')
    return json.loads((ASSETS / 'models' / (reference + '.json')).read_text())


def corners(cube):
    """Baked Java-model vertices in blocks relative to the display center."""
    rotation = cube.get('rotation', {})
    origin = rotation.get('origin', [8, 8, 8])
    for coords in product(*zip(cube['from'], cube['to'])):
        v = [n - center for n, center in zip(coords, origin)]
        for axis, name in enumerate('xyz'):
            theta = math.radians(rotation.get(name, 0))
            a, b = (axis + 1) % 3, (axis + 2) % 3
            v[a], v[b] = (v[a] * math.cos(theta) - v[b] * math.sin(theta),
                          v[a] * math.sin(theta) + v[b] * math.cos(theta))
        yield [(n + center - 8) / 16 for n, center in zip(v, origin)]


class EWebModelTest(unittest.TestCase):
    def test_equipment_case_is_inventory_only(self):
        kit = 'cannon/e_web'
        packed = model(kit, 'gui')
        self.assertEqual('minecraft:item/generated', packed['parent'])
        texture = packed['textures']['layer0'].removeprefix('mandomc:')
        with Image.open(ASSETS / 'textures' / (texture + '.png')) as sprite:
            self.assertEqual(('RGBA', (32, 32)), (sprite.mode, sprite.size))
            self.assertEqual((0, 255), sprite.getchannel('A').getextrema())
        full = model(kit)
        self.assertEqual(43, len(full['elements']))
        for context in ('firstperson_righthand', 'firstperson_lefthand', 'thirdperson_righthand',
                        'thirdperson_lefthand', 'ground', 'fixed'):
            with self.subTest(context=context):
                self.assertEqual(full, model(kit, context))

    def test_flight_display_uses_the_e11_red_bolt(self):
        key = 'projectiles/e_web_bolt'
        route = json.loads((ASSETS / 'items' / (key + '.json')).read_text())['model']
        self.assertEqual({'type': 'minecraft:model', 'model': 'mandomc:item/projectiles/redbolt'}, route)
        self.assertEqual(model('projectiles/redlaser', 'head'), model(key, 'none'))

    def test_idle_head_and_base_reassemble_every_cube_of_the_preview(self):
        whole = model('cannon/e_web')['elements']
        base = model('cannon/e_web_base')['elements']
        head = model('cannon/e_web_head')['elements']
        self.assertEqual((43, 32, 11), (len(whole), len(base), len(head)))
        for cube in head:
            coords = [cube['from'], cube['to']]
            if 'rotation' in cube:
                coords.append(cube['rotation']['origin'])
            for position in coords:
                # ItemDisplay centers are .50 (base/full) and .612 (head).
                position[1] = round(position[1] + (.612 - .50) * 16, 6)
        encoded = lambda cubes: [json.dumps(c, sort_keys=True) for c in cubes]
        self.assertCountEqual(encoded(whole), encoded(base + head))

    def test_pivot_and_muzzle_offsets_match_the_barrel(self):
        barrel = model('cannon/e_web_head')['elements'][0]
        muzzle = [(barrel['from'][0] + barrel['to'][0]) / 2,
                  (barrel['from'][1] + barrel['to'][1]) / 2, barrel['from'][2]]
        # NONE item display rotates model -Z to world +Z at yaw zero.
        self.assertEqual([0, .144, -.972], [round((n - 8) / 16, 6) for n in muzzle])

    def test_full_pad_and_head_sweep_fit_reserved_cells(self):
        full = [p for cube in model('cannon/e_web')['elements'] for p in corners(cube)]
        self.assertAlmostEqual(0, min(y + .5 for _, y, _ in full))
        self.assertLess(max(y + .5 for _, y, _ in full), 2)
        # All four cardinal base orientations share the same square.
        self.assertLessEqual(max(max(abs(x), abs(z)) for x, _, z in full), 1)

        lower, upper = map(math.radians, [-35, 25])
        for cube in model('cannon/e_web_head')['elements']:
            for x, y, z in corners(cube):
                # A sphere of radius 1 fits within the horizontal pad at every yaw and pitch.
                self.assertLess(math.sqrt(x*x + y*y + z*z), 1)
                # Check vertical extrema over the full allowed pitch interval.
                peak = math.atan2(z, y)
                angles = [lower, upper] + [t for t in (peak-math.pi, peak, peak+math.pi) if lower < t < upper]
                heights = [.612 + y*math.cos(t) + z*math.sin(t) for t in angles]
                self.assertGreaterEqual(min(heights), 0)
                self.assertLess(max(heights), 2)

    def test_original_texture_and_both_hologram_routes(self):
        source = json.loads((PACK / 'art-sources/e-web/cannon.bbmodel').read_text())
        embedded = source['textures'][0]['source'].split(',', 1)[1]
        self.assertEqual(base64.b64decode(embedded), (ASSETS / 'textures/item/cannon/e_web.png').read_bytes())
        for color in ('blue', 'red'):
            with self.subTest(color=color):
                key = f'placement/{color}/cannon/e_web'
                hologram = model(key)
                self.assertEqual('mandomc:item/cannon/e_web', hologram['parent'])
                self.assertEqual({'sprite': 'mandomc:item/' + key, 'force_translucent': True},
                                 hologram['textures']['0'])
                self.assertTrue((ASSETS / 'textures/item' / (key + '.png')).is_file())
