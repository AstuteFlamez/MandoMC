import hashlib
import json
from pathlib import Path
import unittest
import base64
from io import BytesIO
import importlib.util
import uuid
import tempfile
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]


class HerdAssetsTests(unittest.TestCase):
    def test_saddles_preserve_all_original_geometry_uvs_and_keyframes(self):
        expected = {
            'bantha': '446d2db4799c19e0c5677a14d061d031934470c6d3c6e6c6820dbb7323841609',
            'dewback': '4723dd134e31b7b1b4ab5d9ad6c0dd069246ee1b9b2217646d3b76a9d3e9e217',
        }
        for name, digest in expected.items():
            with self.subTest(species=name):
                data = json.loads((ROOT / f'server/config/common/modelengine/blueprints/{name}.bbmodel').read_text())
                # The user-requested collision edit changes only the hidden Dewback hitbox.
                if name == 'dewback':
                    group = next(g for g in data['outliner'] if g.get('name') == 'hitbox')
                    cube = next(c for c in data['elements'] if c['uuid'] == group['children'][0])
                    self.assertEqual((cube['from'], cube['to']), ([-13, 0, -34], [13, 36, 22]))
                    cube['from'], cube['to'] = [-13, 12.25, -60], [13, 34.25, -34]
                original = {'elements': [cube for cube in data['elements'] if not cube['name'].startswith('saddle_')],
                            'animations': data['animations'], 'texture': data['textures'][0]}
                actual = hashlib.sha256(json.dumps(original, sort_keys=True, separators=(',', ':')).encode()).hexdigest()
                self.assertEqual(digest, actual)

    def test_each_body_has_one_saddle_and_an_empty_driver_locator(self):
        for name in ['bantha', 'dewback']:
            with self.subTest(species=name):
                data = json.loads((ROOT / f'server/config/common/modelengine/blueprints/{name}.bbmodel').read_text())
                groups = {group['uuid']: group for group in data.get('groups', [])}
                def children(nodes):
                    result = []
                    for node in nodes:
                        if isinstance(node, dict):
                            group = groups.get(node['uuid'], node)
                            result.append((group['name'], node.get('children', [])))
                            result.extend(children(node.get('children', [])))
                    return result
                nodes = dict(children(data['outliner']))
                all_groups = list(groups.values())
                def collect(nodes):
                    for node in nodes:
                        if isinstance(node, dict):
                            if 'name' in node: all_groups.append(node)
                            collect(node.get('children', []))
                collect(data['outliner'])
                for bone in ['saddle', 'mount']:
                    group = next(g for g in all_groups if g['name'] == bone)
                    self.assertEqual(str(uuid.uuid5(uuid.NAMESPACE_URL, f'mandomc:herd:{name}:{bone}')), group['uuid'])
                    self.assertEqual([-1,43,8] if name == 'bantha' else [0,37,-10], group['origin'])
                self.assertEqual(9, len(nodes['saddle']))
                self.assertEqual([], nodes['mount'])
                self.assertEqual(name + '_saddle.png', data['textures'][1]['name'])
                self.assertTrue(all(cube['faces']['north']['texture'] == 1 for cube in data['elements']
                                    if cube['name'].startswith('saddle_')))

    def test_native_density_and_unique_proportional_uv_islands(self):
        for name in ['bantha', 'dewback']:
            data = json.loads((ROOT / f'server/config/common/modelengine/blueprints/{name}.bbmodel').read_text())
            atlas = Image.open(BytesIO(base64.b64decode(data['textures'][1]['source'].split(',')[1])))
            self.assertEqual((256, 256), atlas.size)
            self.assertLessEqual(len(atlas.convert('RGB').getcolors(65536)), 15)
            islands = []
            for cube in data['elements']:
                if not cube['name'].startswith('saddle_'):
                    continue
                x, y, z = [b-a for a, b in zip(cube['from'], cube['to'])]
                sizes = {'north': (x,y), 'south': (x,y), 'west': (z,y), 'east': (z,y), 'up': (x,z), 'down': (x,z)}
                for face, values in cube['faces'].items():
                    u, v, U, V = values['uv']
                    self.assertEqual((U-u, V-v), tuple(n*2 for n in sizes[face]))
                    self.assertEqual((255,255), atlas.crop((u,v,U,V)).getchannel('A').getextrema())
                    self.assertTrue(all(U <= a or u >= A or V <= b or v >= B for a,b,A,B in islands))
                    islands.append((u,v,U,V))

    def test_rerun_replaces_existing_saddles_and_reproduces_shipped_bytes(self):
        spec = importlib.util.spec_from_file_location('saddles', ROOT/'scripts/add-herd-saddles.py')
        module = importlib.util.module_from_spec(spec); spec.loader.exec_module(module)
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            for name in ['bantha', 'dewback']:
                source = ROOT / f'server/config/common/modelengine/blueprints/{name}.bbmodel'
                target = root / source.relative_to(ROOT); target.parent.mkdir(parents=True, exist_ok=True)
                data = json.loads(source.read_text())
                next(c for c in data['elements'] if c['name'] == 'saddle_seat')['from'][0] -= 1
                data['textures'][1]['source'] = 'obsolete artwork'
                target.write_text(json.dumps(data))
                atlas = Path(f'resource-pack/src/assets/modelengine/textures/entity/models/{name}_saddle.png')
                # Verify generation independently of the platform's PNG encoder.
                module.rebuild(name, root)
                with Image.open(ROOT/atlas) as expected, Image.open(root/atlas) as actual:
                    self.assertEqual(expected.size, actual.size)
                    self.assertEqual(expected.convert('RGBA').tobytes(), actual.convert('RGBA').tobytes())
                (root/atlas).write_bytes((ROOT/atlas).read_bytes())
                module.rebuild(name, root)
                self.assertEqual(source.read_bytes(), target.read_bytes())
                self.assertEqual((ROOT/atlas).read_bytes(), (root/atlas).read_bytes())
