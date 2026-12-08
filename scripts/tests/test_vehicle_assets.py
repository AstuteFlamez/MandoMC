import json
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
        for vehicle, skin in (('speederbike', 'scout_white'), ('xwing', 'blue_squadron'),
                              ('xwing', 'partisan_xwing'), ('uwing', 'partisan_uwing'), ('xwing', 'carson_teva')):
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

    def test_sabine_tie_reuses_stock_geometry_and_paints_inward_panels_only(self):
        from PIL import Image

        assets = PACK / 'assets'
        engine, custom = assets / 'modelengine', assets / 'mandomc'
        texture = 'item/vehicles/skins/sabine_wren'
        inner_faces = {'left_wing': 'east', 'right_wing': 'west'}

        def check_panels(stock, painted, panels):
            for index, face in panels:
                old = stock[index]['faces'][face]['uv']
                new = painted[index]['faces'][face]
                self.assertEqual([old[0] + 198 / 32, old[1], old[2] + 198 / 32, old[3]], new['uv'])
                new['uv'] = old
            self.assertEqual(stock, painted)

        for path in (engine / 'items/tiefighter').glob('*.json'):
            part = path.stem
            with self.subTest(part=part):
                route = f'vehicle_skins/sabine_wren/{part}'
                factory = json.loads(path.read_text())['model']
                item = json.loads((custom / f'items/{route}.json').read_text())['model']
                self.assertEqual({**factory, 'model': f'mandomc:{route}'}, item)
                model = json.loads((custom / f'models/{route}.json').read_text())
                if part in inner_faces:
                    stock = json.loads((engine / f'models/tiefighter/{part}.json').read_text())['elements']
                    index, = (i for i, e in enumerate(stock) if e['from'][0] == e['to'][0])
                    check_panels(stock, model.pop('elements'), [(index, inner_faces[part])])
                self.assertEqual({'parent': factory['model'], 'textures': {'0': f'mandomc:{texture}'}}, model)

        factory = json.loads((custom / 'models/item/vehicles/tiefighter.json').read_text())
        preview = json.loads((custom / f'models/{texture}.json').read_text())
        item = json.loads((custom / 'items/vehicles/skins/sabine_wren.json').read_text())
        self.assertEqual(f'mandomc:{texture}', item['model']['model'])
        self.assertEqual('mandomc:item/vehicles/tiefighter', preview['parent'])
        self.assertEqual({'0': f'mandomc:{texture}'}, preview['textures'])
        panels = [(i, inner_faces[group['name']]) for group in factory['groups'][0]['children']
                  if group['name'] in inner_faces for i in group['children']
                  if factory['elements'][i]['from'][0] == factory['elements'][i]['to'][0]]
        self.assertEqual(2, len(panels))
        check_panels(factory['elements'], preview['elements'], panels)
        with (Image.open(engine / 'textures/entity/models/tiefighter.png') as original,
              Image.open(custom / f'textures/{texture}.png') as painted):
            stock = original.convert('RGBA')
            self.assertEqual(stock.size, painted.size)
            inner = stock.crop((90, 0, 181, 126))
            repaint = painted.crop((288, 0, 379, 126))
            self.assertNotEqual(inner.tobytes(), repaint.tobytes())
            self.assertEqual(inner.getchannel('A').tobytes(), repaint.getchannel('A').tobytes())
            self.assertEqual(stock.crop((91, 0, 182, 126)).tobytes(), painted.crop((91, 0, 182, 126)).tobytes())
            # The engine housing protrudes from the hull and has four separate edge faces.
            for edge in ((70, 227, 74, 251), (74, 227, 78, 251), (225, 169, 249, 173), (225, 173, 249, 177)):
                colors = painted.crop(edge).getcolors()
                self.assertTrue(all(red > green >= blue for _, (red, green, blue, alpha) in colors if alpha))
                self.assertEqual(stock.crop(edge).getchannel('A').tobytes(), painted.crop(edge).getchannel('A').tobytes())
            vent = (153, 201, 159, 210)
            self.assertEqual(stock.crop(vent).tobytes(), painted.crop(vent).tobytes())

            inward_hub = ((182, 0, 206, 42), (157, 230, 158, 272), (160, 230, 161, 272),
                         (37, 236, 38, 260), (146, 236, 147, 260))
            outward_hub = ((182, 42, 206, 84), (158, 230, 159, 272), (159, 230, 160, 272),
                          (38, 236, 39, 260), (147, 236, 148, 260))
            for inner_face, outer_face in zip(inward_hub, outward_hub):
                self.assertNotEqual(stock.crop(inner_face).tobytes(), painted.crop(inner_face).tobytes())
                self.assertEqual(stock.crop(outer_face).tobytes(), painted.crop(outer_face).tobytes())
                colors = painted.crop(inner_face).getcolors()
                self.assertTrue(all(max(red, green, blue) >= 55 for _, (red, green, blue, alpha) in colors if alpha))

    def test_sabine_paint_matches_at_cockpit_and_pylon_seams(self):
        from PIL import Image

        assets = PACK / 'assets'
        planes = {'north': (170, 126), 'south': (0, 160), 'east': (0, 126),
                  'west': (68, 160), 'up': (68, 126), 'down': (136, 160)}
        palette = ((238, 148, 43), (184, 75, 36), (247, 203, 77))

        with (Image.open(assets / 'modelengine/textures/entity/models/tiefighter.png') as original,
              Image.open(assets / 'mandomc/textures/item/vehicles/skins/sabine_wren.png') as painted):
            stock = original.convert('RGBA')

            def edge(face, side):
                x, y = planes[face]
                coords = {
                    'left': ((x, y + i) for i in range(34)),
                    'right': ((x + 33, y + i) for i in range(34)),
                    'top': ((x + i, y) for i in range(34)),
                    'bottom': ((x + i, y + 33) for i in range(34)),
                }[side]
                colors = []
                for point in coords:
                    relief = round((stock.getpixel(point)[0] - 156) * 0.6)
                    shaded = [tuple(max(0, min(255, channel + relief)) for channel in base) for base in palette]
                    colors.append(shaded.index(painted.getpixel(point)[:3]))
                return colors

            for first, second in (('east', 'south'), ('south', 'west'), ('west', 'north'), ('north', 'east')):
                self.assertEqual(edge(first, 'left'), edge(second, 'right'), (first, second))

            for cover, side in (('up', 'top'), ('down', 'bottom')):
                for wall, boundary, reverse in (('east', 'left', False), ('west', 'right', True),
                                                 ('south', 'top', True), ('north', 'bottom', False)):
                    expected = edge(cover, boundary)
                    self.assertEqual(edge(wall, side), expected[::-1] if reverse else expected, (wall, cover))

            def pylon_row(x, y):
                return [sum(painted.getpixel((u, y))[:3]) > 300 for u in range(x, x + 14)]

            self.assertEqual(pylon_row(204, 156), pylon_row(228, 153))
            self.assertEqual(pylon_row(204, 179), pylon_row(230, 229))
            self.assertEqual(pylon_row(206, 0)[::-1], pylon_row(228, 148))
            self.assertEqual(pylon_row(206, 23)[::-1], pylon_row(230, 224))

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
