import json
from pathlib import Path
import unittest

from PIL import Image

PACK = Path(__file__).resolve().parents[2] / 'resource-pack'
ASSETS = PACK / 'src/assets/mandomc'


def read(path):
    return json.loads(path.read_text())


class CrateModelAssetsTest(unittest.TestCase):
    def test_preview_variants_share_the_closed_crate_geometry(self):
        for crate in ('camtono_crate', 'imperial_crate'):
            for color in ('blue', 'red'):
                route = f'placement/{color}/crates/{crate}'
                wrapper = read(ASSETS / f'items/{route}.json')
                model = read(ASSETS / f'models/item/{route}.json')
                self.assertEqual(wrapper['model']['model'], f'mandomc:item/{route}')
                self.assertEqual(model['parent'], f'mandomc:item/crates/{crate}')
                texture = model['textures']['crate']
                self.assertTrue(texture['force_translucent'])
                path = texture['sprite'].removeprefix('mandomc:')
                with Image.open(ASSETS / f'textures/{path}.png') as image:
                    self.assertEqual(image.getchannel('A').getextrema(), (0, 122))

    def test_animation_parts_reassemble_every_closed_cube_at_their_hinge_pivots(self):
        kits = {
            'camtono_crate': {'front_flap': [8, 2, 1], 'left_flap': [1, 2, 8], 'right_flap': [15, 2, 8]},
            'imperial_crate': {'left_latch': [-2, 7, 1], 'right_latch': [18, 7, 1], 'lid': [8, 11, 15]},
        }
        for crate, hinges in kits.items():
            project = read(PACK / f'artwork/crates/{crate}.bbmodel')
            pivots = {group['name']: group['origin'] for group in project['groups']}
            closed = read(ASSETS / f'models/item/crates/{crate}.json')
            actual = []
            for part, pivot in {'body': [8, 8, 8], **hinges}.items():
                if part != 'body':
                    self.assertEqual(pivot, pivots[part])
                route = f'crates/{crate}/{part}'
                wrapper = read(ASSETS / f'items/{route}.json')
                self.assertEqual(wrapper['model']['model'], f'mandomc:item/{route}')
                model = read(ASSETS / f'models/item/{route}.json')
                self.assertEqual(model['textures'], closed['textures'])
                for element in model['elements']:
                    for key in ('from', 'to'):
                        self.assertTrue(all(-16 <= n <= 32 for n in element[key]))
                        element[key] = [v + p - 8 for v, p in zip(element[key], pivot)]
                    actual.append(element)
            self.assertCountEqual(actual, closed['elements'])
