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
        for kind in ('single', 'double', 'crossguard'):
            model_id = f'mandomc:item/materials/{kind}_hilt'
            base = json.loads((assets / f'models/item/materials/{kind}_hilt.json').read_text())
            self.assertEqual('minecraft:item/generated', base['parent'])
            sprite = base['textures']['layer0'].removeprefix('mandomc:')
            self.assertTrue((assets / f'textures/{sprite}.png').is_file())
            rule = json.loads((item_dir / f'{kind}_hilt.json').read_text())['model']
            self.assertEqual('minecraft:custom_model_data', rule['property'])
            self.assertEqual(0, rule['index'])
            self.assertEqual(model_id, rule['on_false']['model'])
            self.assertEqual(model_id + '_fitted', rule['on_true']['model'])
            self.assertEqual(
                {'type': 'minecraft:custom_model_data', 'index': 0, 'default': 0xffffff},
                rule['on_true']['tints'][1],
            )
            fitted = json.loads((assets / f'models/item/materials/{kind}_hilt_fitted.json').read_text())
            self.assertEqual(model_id, fitted['parent'])
            self.assertEqual('mandomc:item/materials/hilt_socket_crystal', fitted['textures']['layer1'])
        self.assertTrue((assets / 'textures/item/materials/hilt_socket_crystal.png').is_file())
