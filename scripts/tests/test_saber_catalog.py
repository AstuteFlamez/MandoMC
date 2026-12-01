"""Validate complete catalog coverage and official-pack reference ownership."""
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SaberCatalogTests(unittest.TestCase):
    def test_all_named_variants_have_held_hilt_and_blocking_references(self):
        manifest = json.loads((ROOT / 'resource-pack/sabers.json').read_text())['sabers']
        dependencies = json.loads((ROOT / 'resource-pack/dependencies.json').read_text())['packs'][0]
        self.assertEqual(len(manifest), 78)
        self.assertEqual(len({s['held'] for s in manifest}), 78)
        expected = {s[key] for s in manifest for key in ('held', 'hilt', 'blocking')}
        self.assertEqual(expected, set(dependencies['models']))
        for saber in manifest:
            wrapper = json.loads((ROOT / 'resource-pack/src/assets/mandomc/items/sabers'
                                  / (saber['id'] + '.json')).read_text())['model']
            self.assertEqual(wrapper['cases'][0]['model']['model'], saber['hilt'])
            self.assertEqual(wrapper['fallback']['on_true']['model'], saber['blocking'])
            self.assertEqual(wrapper['fallback']['on_false']['model'], saber['held'])
        self.assertFalse((ROOT / 'resource-pack/src/assets/workshop').exists())

    def test_rarity_badges_exist_and_vader_remains_stable(self):
        manifest = json.loads((ROOT / 'resource-pack/sabers.json').read_text())['sabers']
        vader = next(s for s in manifest if s['id'] == 'vader')
        self.assertEqual(vader['rarity'], 'legendary')
        self.assertEqual(vader['bladeCenter'], [.00625, 1.34375, -.09375])
        font = json.loads((ROOT / 'resource-pack/src/assets/minecraft/font/default.json').read_text())
        labels = {p['file'].rsplit('/', 1)[-1][:-4] for p in font['providers'] if 'file' in p}
        self.assertTrue({s['rarity'] for s in manifest} <= labels)

    def test_hilts_use_flat_legacy_style_sprites_and_sabers_use_the_original_catalog(self):
        assets = ROOT / 'resource-pack/src/assets/mandomc'
        item_dir = assets / 'items/sabers'
        self.assertFalse(list(item_dir.glob('standard_*_lightsaber.json')))
        for material in ('straight', 'double', 'crossguard'):
            file = assets / f'models/item/materials/{material}_hilt.json'
            model = json.loads(file.read_text())
            self.assertIn(model['parent'], ('item/generated', 'minecraft:item/generated'))
            sprite = model['textures']['layer0'].removeprefix('mandomc:')
            self.assertTrue((assets / f'textures/{sprite}.png').is_file())
            identifier = 'single' if material == 'straight' else material
            self.assertEqual(f'mandomc:item/materials/{material}_hilt',
                             json.loads((item_dir / f'{identifier}_hilt.json').read_text())['model']['model'])

    def test_console_glyphs_fit_the_six_row_chest_canvas(self):
        from PIL import Image
        assets = ROOT / 'resource-pack/src/assets/mandomc'
        providers = json.loads((assets / 'font/gui/saber_workbench.json').read_text())['providers']
        self.assertEqual(-8, providers[0]['advances']['\ue000'])
        for row in providers[1:]:
            self.assertEqual((222, 13), (row['height'], row['ascent']))
            ref = row['file'].removeprefix('mandomc:')
            with Image.open(assets / 'textures' / ref) as image:
                self.assertEqual((176, 222), image.size)
                self.assertEqual(0, image.getpixel((0, 0))[3])
                self.assertEqual(255, image.getpixel((10, 10))[3])
