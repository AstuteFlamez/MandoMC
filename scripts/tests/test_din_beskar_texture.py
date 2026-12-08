import json
from pathlib import Path
import unittest

from PIL import Image


ASSETS = Path(__file__).resolve().parents[2] / "resource-pack/src/assets"


class DinBeskarTextureTest(unittest.TestCase):
    def test_only_dins_armored_bones_select_the_silver_finish(self):
        armored = {"head", "torso", "left_arm", "right_arm", "left_leg", "right_leg"}
        for path in (ASSETS / "modelengine/items/din_djarin").glob("*.json"):
            bone = path.stem
            geometry = "modelengine:din_djarin/" + bone
            equipped = json.loads(path.read_text())["model"]["model"]
            if bone in armored:
                self.assertEqual(equipped, "mandomc:entity/din_djarin/" + bone)
                model = ASSETS / "mandomc/models/entity/din_djarin" / path.name
                self.assertEqual(json.loads(model.read_text()), {
                    "parent": geometry,
                    "textures": {"0": "mandomc:entity/models/din_djarin_beskar"},
                })
            else:
                self.assertEqual(equipped, geometry)
            shared = ASSETS / "modelengine/models/din_djarin" / path.name
            self.assertEqual(json.loads(shared.read_text())["textures"]["0"], "modelengine:entity/models/din_djarin")

    def test_beskar_uses_original_pixel_grid_and_preserves_transparency_and_hue(self):
        with Image.open(ASSETS / "modelengine/textures/entity/models/din_djarin.png") as source, \
             Image.open(ASSETS / "mandomc/textures/entity/models/din_djarin_beskar.png") as beskar:
            self.assertEqual(source.size, (128, 128))
            self.assertEqual(beskar.size, source.size)
            old, new = source.convert("RGBA"), beskar.convert("RGBA")
        for y in range(old.height):
            for x in range(old.width):
                a, b = old.getpixel((x, y)), new.getpixel((x, y))
                if a == b:
                    continue
                self.assertEqual(a[3], b[3])
                self.assertIn(a[:3], {(48, 48, 49), (59, 59, 60), (69, 69, 69), (89, 92, 91)})
                delta = b[0] - a[0]
                self.assertGreater(delta, 0)
                self.assertEqual((delta, delta), (b[1] - a[1], b[2] - a[2]))
        # Helmet brow, breastplate, pauldron, vambrace and thigh plate.
        for xy in ((8, 8), (4, 22), (4, 37), (60, 44), (36, 5)):
            self.assertNotEqual(old.getpixel(xy), new.getpixel(xy))
        # Visor slit, cape, gloves, bandolier, belt buckle, boots and all weapon UV islands.
        for box in ((8, 12, 16, 13), (48, 0, 76, 22), (0, 46, 16, 49), (10, 21, 11, 22),
                    (4, 30, 12, 32), (32, 12, 48, 16), (64, 58, 88, 74), (0, 71, 128, 128)):
            self.assertEqual(old.crop(box).tobytes(), new.crop(box).tobytes())

    def test_blade_is_drawn_for_melee_and_holstered_in_every_other_clip(self):
        blueprint = ASSETS.parents[2] / "server/config/common/modelengine/blueprints/din_djarin.bbmodel"
        rig = json.loads(blueprint.read_text())
        blade = next(b["uuid"] for b in rig["groups"] if b["name"] == "vibroblade")
        for clip in rig["animations"]:
            with self.subTest(clip=clip["name"]):
                keys = clip["animators"][blade]["keyframes"]
                scales = {k["time"]: tuple(float(k["data_points"][0][axis]) for axis in "xyz")
                          for k in keys if k["channel"] == "scale"}
                if clip["name"] == "melee":
                    self.assertEqual(clip["loop"], "once")
                    self.assertEqual(scales[1.05], (1, 5, 1.3))
                    self.assertEqual(scales[max(scales)], (0, 0, 0))
                else:
                    self.assertEqual(scales, {0: (0, 0, 0)})
