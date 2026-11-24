import json
import math
from pathlib import Path
import unittest

ASSETS = Path(__file__).resolve().parents[2] / "resource-pack/src/assets"
MODELS = ASSETS / "mandomc/models/item/blasters"
# Length along the mesh's barrel axis after its independent F5 scale is applied.
GUNS = {
    "e11": (None, 10.1), "se14c": ("quarren_guard/blaster", 8.4),
    "a280": ("twilek_guard/rifle", 17.0), "ee3": ("boba_fett/rifle", 15.5),
    "relbyv10": ("bossk/rifle", 17.8), "cycler": ("ranged_raider/rifle", 15.1),
    "jawa_ionization": ("jawa_brown/blaster", 8.9), "westar35": ("mandalorian_j/right_blaster", 8.4),
    "galaar15": ("mandalorian_c/blaster", 10.5), "ib94": ("din_djarin/blaster", 8.2),
    "amban": ("din_djarin/rifle", 13.1),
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
                    item = json.loads((ASSETS / "mandomc/items/blasters" / (name + ".json")).read_text())["model"]
                    self.assertEqual("mandomc:item/blasters/" + name, item["fallback"]["model"])
                    self.assertEqual({"firstperson_righthand", "firstperson_lefthand"},
                                     {case["when"] for case in item["cases"]})
                    if suffix:
                        variant = json.loads((MODELS / (name + ".json")).read_text())
                        self.assertEqual("mandomc:item/blasters/" + gun, variant["parent"])
                        self.assertEqual({"firstperson_righthand", "firstperson_lefthand"}, set(variant["display"]))
