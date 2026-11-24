import json
import math
from pathlib import Path
import unittest


ASSETS = Path(__file__).resolve().parents[2] / "resource-pack/src/assets"
HANDS = ("firstperson_righthand", "firstperson_lefthand")
# Grip centers and scale in the original ModelEngine weapon bones, in model units.
GUNS = {
    "westar35": ("mandalorian_j/right_blaster", 7.0, 8.3),
    "galaar15": ("mandalorian_c/blaster", 7.5, 12.5),
    "ib94": ("din_djarin/blaster", 7.5, 12.0),
    "amban": ("din_djarin/rifle", 6.7, 14.0),
}


def model(identifier):
    namespace, name = identifier.split(":")
    return json.loads((ASSETS / namespace / "models" / (name + ".json")).read_text())


def transform(point, pose):
    x, y, z = [(v - 8) * s for v, s in zip(point, pose["scale"])]
    a, b, c = map(math.radians, pose["rotation"])
    x, y = x * math.cos(c) - y * math.sin(c), x * math.sin(c) + y * math.cos(c)
    x, z = x * math.cos(b) + z * math.sin(b), -x * math.sin(b) + z * math.cos(b)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    return [v + d for v, d in zip((x, y, z), pose["translation"])]


class BreakoutWeaponPoses(unittest.TestCase):
    def test_weapons_keep_their_source_model_and_hand_contact(self):
        for name, (bone, grip_y, grip_z) in GUNS.items():
            base = "mandomc:item/blasters/" + name
            self.assertEqual(model(base)["parent"], "modelengine:" + bone)
            for suffix in ("", "_scope", "_sprint"):
                with self.subTest(gun=name, state=suffix):
                    path = ASSETS / "mandomc/items/blasters" / (name + suffix + ".json")
                    item = json.loads(path.read_text())["model"]
                    self.assertEqual(item["property"], "minecraft:display_context")
                    self.assertEqual(len(item["cases"]), 1)
                    case = item["cases"][0]
                    self.assertEqual(set(case["when"]), set(HANDS))
                    gun, gauntlet = case["model"]["models"]
                    self.assertEqual(item["fallback"], gun)
                    weapon = model(gun["model"])
                    if suffix:
                        self.assertEqual(weapon["parent"], base)
                        self.assertNotIn("gui", weapon["display"])
                    arm = model(gauntlet["model"])
                    self.assertEqual(arm["parent"], "modelengine:din_djarin/right_arm")
                    for hand in HANDS:
                        wrist = transform((9, -1, 8), arm["display"][hand])
                        grip = transform((8, grip_y, grip_z), weapon["display"][hand])
                        self.assertLess(math.dist(wrist, grip), 0.4)

