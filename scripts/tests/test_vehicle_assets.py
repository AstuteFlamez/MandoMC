import json
from itertools import combinations
import math
from pathlib import Path
import struct
import unittest

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / 'resource-pack/src'


class VehicleAssetsTests(unittest.TestCase):
    def test_every_generated_vehicle_texture_is_present(self):
        for vehicle in ('speederbike', 'xwing', 'tiefighter', 'uwing'):
            models = list((PACK / f'assets/modelengine/models/{vehicle}').glob('*.json'))
            self.assertTrue(models, vehicle)
            for model in models:
                for reference in json.loads(model.read_text()).get('textures', {}).values():
                    if reference.startswith('#'):
                        continue
                    namespace, path = reference.split(':', 1) if ':' in reference else ('minecraft', reference)
                    self.assertTrue((PACK / f'assets/{namespace}/textures/{path}.png').is_file(), (model, reference))

    def test_legacy_blueprints_have_fixed_identity_and_embedded_textures(self):
        for vehicle in ('speederbike', 'xwing', 'tiefighter', 'uwing'):
            model = json.loads((ROOT / f'server/config/common/modelengine/blueprints/{vehicle}.bbmodel').read_text())
            self.assertEqual(vehicle, model['model_identifier'])
            for texture in model['textures']:
                self.assertEqual('modelengine', texture['namespace'])
                self.assertIsInstance(texture['folder'], str)
                self.assertTrue(texture['source'].startswith('data:image/png;base64,'))
                self.assertNotIn('path', texture)
                self.assertNotIn('relative_path', texture)

    def test_skin_routes_cover_each_render_item_and_the_gui_preview(self):
        assets = PACK / 'assets'
        original = assets / 'modelengine'
        custom = assets / 'mandomc'
        for vehicle, skin in (('speederbike', 'scout_white'), ('xwing', 'blue_squadron')):
            texture = f'item/vehicles/skins/{skin}'
            source_png = (original / f'textures/entity/models/{vehicle}.png').read_bytes()
            skin_png = (custom / f'textures/{texture}.png').read_bytes()
            self.assertEqual(struct.unpack_from('>II', source_png, 16), struct.unpack_from('>II', skin_png, 16))
            self.assertNotEqual(source_png, skin_png)
            for part in (original / f'items/{vehicle}').glob('*.json'):
                with self.subTest(skin=skin, part=part.stem):
                    dispatch = json.loads(part.read_text())['model']
                    variant = f'vehicle_skins/{skin}/{part.stem}'
                    self.assertEqual(
                        {**dispatch, 'model': f'mandomc:{variant}'},
                        json.loads((custom / f'items/{variant}.json').read_text())['model'],
                    )
                    self.assertEqual(
                        {'parent': dispatch['model'], 'textures': {'0': f'mandomc:{texture}'}},
                        json.loads((custom / f'models/{variant}.json').read_text()),
                    )
            preview = json.loads((custom / f'items/vehicles/skins/{skin}.json').read_text())['model']['model']
            self.assertEqual(f'mandomc:{texture}', preview)
            self.assertEqual(
                {'parent': f'mandomc:item/vehicles/{vehicle}', 'textures': {'0': f'mandomc:{texture}'}},
                json.loads((custom / f'models/{texture}.json').read_text()),
            )

    def test_catalog_icons_and_engine_sounds_are_shipped(self):
        sounds = json.loads((PACK / 'assets/mandomc/sounds.json').read_text())
        for vehicle in ('speederbike', 'xwing', 'tiefighter', 'uwing'):
            self.assertTrue((PACK / f'assets/mandomc/items/vehicles/{vehicle}.json').is_file())
            self.assertTrue((PACK / f'assets/mandomc/textures/item/vehicles/{vehicle}.png').is_file())
        for sound in ('speederbike_drive', 'xwing_fly', 'tie_fighter_fly'):
            self.assertIn(f'vehicles.{sound}', sounds)
            self.assertTrue((PACK / f'assets/mandomc/sounds/vehicles/{sound}.ogg').is_file())

    def test_mining_guild_has_physical_notches_on_both_models(self):
        asset = PACK / 'assets/mandomc'
        variant = 'vehicle_skins/mining_guild'
        texture = 'item/vehicles/skins/mining_guild'
        for part in ('cockpit', 'seat', 'left_wing', 'right_wing'):
            data = json.loads((asset / f'items/{variant}/{part}.json').read_text())['model']
            self.assertEqual(f'mandomc:{variant}/{part}', data['model'])
            self.assertEqual(0, data['tints'][0]['index'])
        icon = json.loads((asset / 'items/vehicles/skins/mining_guild.json').read_text())['model']
        self.assertEqual(f'mandomc:{texture}', icon['model'])
        self.assertTrue((asset / f'textures/{texture}.png').is_file())

        def occupied(elements, x, y, z):
            for element in elements:
                py, pz = y, z
                rotation = element.get('rotation', {})
                if rotation.get('axis') == 'x':
                    _, oy, oz = rotation['origin']
                    angle = math.radians(rotation['angle'])
                    py = oy + (y - oy) * math.cos(angle) + (z - oz) * math.sin(angle)
                    pz = oz - (y - oy) * math.sin(angle) + (z - oz) * math.cos(angle)
                if all(min(a, b) <= point <= max(a, b)
                       for point, a, b in zip((x, py, pz), element['from'], element['to'])):
                    return True
            return False

        preview = json.loads((asset / f'models/{texture}.json').read_text())
        for part, wing_x, icon_x in (('left_wing', -6.5, -7), ('right_wing', 22.5, 23)):
            with self.subTest(part=part):
                wing = json.loads((asset / f'models/{variant}/{part}.json').read_text())
                self.assertEqual(f'mandomc:{texture}', wing['textures']['0'])
                for elements, x, y_offset, z_offset in ((wing['elements'], wing_x, 0, 0),
                                                       (preview['elements'], icon_x, 11.5, -1)):
                    self.assertFalse(occupied(elements, x, 3.75 + y_offset, 1 + z_offset))
                    self.assertTrue(occupied(elements, x, 18.5 + y_offset, 1 + z_offset))
                    self.assertTrue(occupied(elements, x, -11 + y_offset, 1 + z_offset))
                    self.assertTrue(occupied(elements, x, 3.75 + y_offset, 17 + z_offset))

    def test_mining_guild_panel_faces_do_not_overlap_at_the_same_depth(self):
        asset = PACK / 'assets/mandomc/models'
        preview = json.loads((asset / 'item/vehicles/skins/mining_guild.json').read_text())
        for part, wing_x, icon_x in (('left_wing', -6.5, -7), ('right_wing', 22.5, 23)):
            wing = json.loads((asset / f'vehicle_skins/mining_guild/{part}.json').read_text())
            for model, middle in ((wing, wing_x), (preview, icon_x)):
                with self.subTest(part=part, panel=middle):
                    planes = {}
                    for element in model['elements']:
                        lower, upper = element['from'], element['to']
                        if not math.isclose((lower[0] + upper[0]) / 2, middle):
                            continue
                        self.assertNotIn('rotation', element)
                        for axis, directions in enumerate((('west', 'east'), ('down', 'up'), ('north', 'south'))):
                            for bounds, direction in zip((lower, upper), directions):
                                if direction in element['faces']:
                                    key = axis, bounds[axis]
                                    rectangle = tuple((lower[i], upper[i]) for i in range(3) if i != axis)
                                    planes.setdefault(key, []).append(rectangle)
                    self.assertTrue(planes)
                    for plane, rectangles in planes.items():
                        for first, second in combinations(rectangles, 2):
                            self.assertFalse(all(min(b, d) > max(a, c) for (a, b), (c, d) in zip(first, second)),
                                             (plane, first, second))

    def test_uwing_cabin_seats_use_existing_mount_convention(self):
        blueprint = ROOT / 'server/config/common/modelengine/blueprints/uwing.bbmodel'
        model = json.loads(blueprint.read_text())
        groups = {group['name']: group for group in model['groups']}
        body = next(node for node in model['outliner'] if node['uuid'] == groups['body']['uuid'])
        empty_children = {node['uuid'] for node in body['children']
                          if isinstance(node, dict) and not node['children']}
        seats = [f'passenger_{index}' for index in range(1, 7)]
        for config in ('plugin/src/main/resources', 'server/config/common/mandomc'):
            row = next(line for line in (ROOT / config / 'vehicles/uwing.yml').read_text().splitlines()
                       if line.startswith('passenger-seats:'))
            self.assertEqual(seats, row.partition('[')[2].rstrip(']').split(', '))
        targets = [groups[f'p_{seat}'] for seat in seats]
        self.assertEqual({(-6, 14, -14), (-6, 14, 0), (-6, 14, 14),
                          (6, 14, -14), (6, 14, 0), (6, 14, 14)},
                         {tuple(target['origin']) for target in targets})
        for group in [groups['mount'], groups['p_seatone'], *targets]:
            self.assertIn(group['uuid'], empty_children)
            self.assertTrue(group['export'])
