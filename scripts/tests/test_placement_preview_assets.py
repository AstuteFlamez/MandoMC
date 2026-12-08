import json
from pathlib import Path
import unittest

from PIL import Image


class PlacementAppearanceTests(unittest.TestCase):
    def test_neuranium_storage_uses_the_native_full_block_state(self):
        assets = Path(__file__).resolve().parents[2] / 'resource-pack/src/assets'
        states = json.loads((assets / 'minecraft/blockstates/petrified_oak_slab.json').read_text())['variants']
        held = json.loads((assets / 'mandomc/items/fuel/neuranium_block.json').read_text())['model']
        self.assertEqual(states['type=double']['model'], held['model'])
        self.assertEqual(states['type=bottom']['model'], 'minecraft:block/petrified_oak_slab')
        self.assertEqual(states['type=top']['model'], 'minecraft:block/petrified_oak_slab_top')

    def test_red_reservoir_rises_on_front_and_side_at_32_pixels_per_block(self):
        textures = Path(__file__).resolve().parents[2] / 'resource-pack/src/assets/mandomc/textures/item/legacy/fuels'
        stages = ('empty', 'quarter_filled', 'half_filled', 'three_quarters_filled', 'full')
        rows = (46, 38, 25, 14)  # Sample the four reservoir bands from bottom to top.
        panels = []
        for stage in stages:
            with Image.open(textures / f'rhydonium_{stage}_barrel.png') as image:
                self.assertEqual(image.size, (128, 128))
                panels.append(image.convert('RGB'))
        for x in (10, 35):  # Side and front UV islands of the two-block model.
            for band, y in enumerate(rows):
                off = panels[0].getpixel((x, y))
                on = panels[-1].getpixel((x, y))
                self.assertGreater(on[0] - off[0], 30)
                for level, panel in enumerate(panels):
                    with self.subTest(face=x, band=band, stage=stages[level]):
                        self.assertEqual(panel.getpixel((x, y)), on if level > band else off)

    def test_all_ten_variants_use_placed_geometry_and_partial_alpha(self):
        assets = Path(__file__).resolve().parents[2] / 'resource-pack/src/assets/mandomc'

        def resource(folder, name, suffix):
            return assets / folder / (name.removeprefix('mandomc:') + suffix)

        def read(folder, name):
            return json.loads(resource(folder, name, '.json').read_text())

        for stage in ('block', 'quarter', 'half', 'three', 'full'):
            route = 'legacy/rhydonium_barrel_' + stage
            placed = read('items', route)['model']['model']
            for color in ('blue', 'red'):
                with self.subTest(stage=stage, color=color):
                    key = read('items', f'placement/{color}/{route}')['model']['model']
                    preview = read('models', key)
                    self.assertEqual(set(preview), {'parent', 'textures'})
                    self.assertEqual(preview['parent'], placed)
                    texture = preview['textures']['0']
                    self.assertTrue(texture['force_translucent'])
                    original = read('models', placed)['textures']['0']
                    with Image.open(resource('textures', original, '.png')) as original_image:
                        source = original_image.convert('RGBA')
                    with Image.open(resource('textures', texture['sprite'], '.png')) as image:
                        self.assertEqual(image.size, source.size)
                        tinted = list(image.convert('RGBA').get_flattened_data())
                    for (_, _, _, original_alpha), (r, g, b, alpha) in zip(source.get_flattened_data(), tinted):
                        self.assertEqual(alpha, round(original_alpha * .48))
                        self.assertTrue(b > g > r if color == 'blue' else r > max(g, b))
