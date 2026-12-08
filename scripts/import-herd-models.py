#!/usr/bin/env python3
"""Import only revised saddle bones and their authored atlases from the ModelEngine bake."""
from pathlib import Path
import argparse
import hashlib
import json
from PIL import Image

root = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument('generated', type=Path)
a = p.parse_args()
source = a.generated / 'assets/modelengine'
target = root / 'resource-pack/src/assets/modelengine'
owned = set()
for species in ['bantha', 'dewback']:
    for kind in ['items', 'models']:
        path = Path(kind) / species / 'saddle.json'
        data = (source/path).read_bytes().replace(b'\r\n', b'\n')
        parsed = json.loads(data)
        if kind == 'models':
            assert len(parsed['elements']) == 9, 'Expected nine deliberately authored saddle solids'
            assert f'modelengine:entity/models/{species}_saddle' in parsed['textures'].values()
        (target/path).write_bytes(data)
        owned.add('assets/modelengine/'+path.as_posix())
    path = Path(f'textures/entity/models/{species}_saddle.png')
    with Image.open(source/path) as baked, Image.open(target/path) as authored:
        assert baked.size == authored.size and baked.convert('RGBA').tobytes() == authored.convert('RGBA').tobytes(), 'Bake must retain every authored native texel'
    # Keep the author's deterministic PNG encoding; ImageIO re-encodes the same pixels.
    owned.add('assets/modelengine/'+path.as_posix())
obsolete = 'assets/modelengine/textures/entity/models/herd_saddle.png'
# Remove only the superseded saddle atlas when no shipped resource still names it.
assert not any('modelengine:entity/models/herd_saddle' in f.read_text()
               for f in (root/'resource-pack/src').rglob('*.json'))
(root/'resource-pack/src'/obsolete).unlink(missing_ok=True)
manifest = root/'resource-pack/mob-models.json'
data = json.loads(manifest.read_text())
files = {entry['path']:entry for entry in data['files'] if entry['path'] != obsolete}
for path in owned:
    files[path] = {'path':path, 'sha256':hashlib.sha256((root/'resource-pack/src'/path).read_bytes()).hexdigest()}
data['files'] = [files[path] for path in sorted(files)]
manifest.write_text(json.dumps(data, indent=2)+'\n')
print('Imported only two saddle bones/items and two native-pixel atlases; all other model assets preserved.')
