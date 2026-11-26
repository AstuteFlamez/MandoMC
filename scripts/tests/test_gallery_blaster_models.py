import json
import math
from pathlib import Path
import unittest

ASSETS = Path(__file__).resolve().parents[2] / "resource-pack/src/assets"
MODELS = ASSETS / "mandomc/models/item/blasters"
# Length along the mesh's barrel axis after its independent F5 scale is applied.
GUNS = {
    "e11": (None, 10.1), "se14c": ("quarren_guard/blaster", 11.3),
    "a280": ("twilek_guard/rifle", 24.7), "ee3": ("boba_fett/rifle", 18.0),
    "relbyv10": ("bossk/rifle", 25.7), "cycler": ("ranged_raider/rifle", 25.0),
    "jawa_ionization": ("jawa_brown/blaster", 10.8), "westar35": ("mandalorian_j/right_blaster", 10.0),
    "galaar15": ("mandalorian_c/blaster", 12.5), "ib94": ("din_djarin/blaster", 8.2),
    "amban": ("din_djarin/rifle", 28.5),
}


class GalleryBlasterModels(unittest.TestCase):
    def test_rigs_hand_scale_and_shared_inventory_silhouettes(self):
        for gun, (rig, length) in GUNS.items():
            with self.subTest(gun=gun):
                model = json.loads((MODELS / (gun + ".json")).read_text())
                if rig:
                    self.assertEqual("modelengine:" + rig, model["parent"])
                    mesh = json.loads((ASSETS / "modelengine/models" / (rig + ".json")).read_text())
                else:
                    mesh = model
                    self.assertEqual("mandomc:item/blasters/e11", mesh["textures"]["0"])
                axis = 2 if rig else 0
                extent = max(e["to"][axis] for e in mesh["elements"]) - min(e["from"][axis] for e in mesh["elements"])
                for side in ("lefthand", "righthand"):
                    scale = model["display"]["thirdperson_" + side]["scale"]
                    self.assertEqual(len(set(scale)), 1)
                    self.assertTrue(math.isclose(extent * scale[0], length, abs_tol=.001))
                self.assertEqual(len(set(model["display"]["gui"]["scale"])), 1)
                for suffix in ("", "_scope", "_sprint"):
                    name = gun + suffix
                    definition = json.loads((ASSETS / "mandomc/items/blasters" / (name + ".json")).read_text())
                    self.assertEqual(0.0, definition["swap_animation_scale"])
                    item = definition["model"]
                    self.assertEqual("mandomc:item/blasters/" + name, item["fallback"]["model"])
                    self.assertEqual({"firstperson_righthand", "firstperson_lefthand"},
                                     {case["when"] for case in item["cases"]})
                    if suffix:
                        variant = json.loads((MODELS / (name + ".json")).read_text())
                        self.assertEqual("mandomc:item/blasters/" + gun, variant["parent"])
                        self.assertEqual({"firstperson_righthand", "firstperson_lefthand"}, set(variant["display"]))

    def test_motion_frames_keep_geometry_and_follow_the_short_rotation(self):
        import importlib.util
        script = Path(__file__).resolve().parents[1] / "blaster_poses.py"
        spec = importlib.util.spec_from_file_location("blaster_poses", script)
        poses = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(poses)
        source = ASSETS.parent
        for gun in GUNS:
            generated = dict(poses.frames(source, gun))
            for name, data in generated.items():
                with self.subTest(resource=name):
                    if "/items/" in name:
                        self.assertEqual(0, data["swap_animation_scale"])
                        skin = Path(name).parent.name
                        definition = json.loads((ASSETS / f"mandomc/items/blasters/{skin}.json").read_text())
                        self.assertEqual(definition["model"]["fallback"], data["model"]["fallback"])
                        for case in data["model"]["cases"]:
                            for layer in case["model"]["models"]:
                                key = layer["model"].split(":", 1)[1]
                                path = f"assets/mandomc/models/{key}.json"
                                self.assertTrue(path in generated or (source / path).is_file())
                        continue
                    self.assertEqual({"parent", "display"}, set(data))
                    for side, view in data["display"].items():
                        self.assertTrue(side.startswith("firstperson_"))
                        self.assertTrue(all(math.isfinite(x) for v in view.values() for x in v))
        for start, end in (([5, 89, 5], [175, 85, -175]), ([10, 90, 45], [10, 90, 45]),
                           ([179, 0, 0], [-179, 0, 0]), ([32, -90, 15], [32, -90, 15])):
            q = poses.quaternion(start)
            for frame in range(1, 6):
                r = poses.quaternion(poses.rotation_between(start, end, frame / 5))
                self.assertGreater(abs(sum(a*b for a, b in zip(q, r))), 0.98)
                q = r
            self.assertAlmostEqual(abs(sum(a*b for a, b in zip(q, poses.quaternion(end)))), 1.0, places=6)
