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
    "amban": ("din_djarin/rifle", 6.5, 13.4),
}


def model(identifier):
    namespace, name = identifier.split(":")
    return json.loads((ASSETS / namespace / "models" / (name + ".json")).read_text())


def transform(point, pose, left=False):
    x, y, z = [(v - 8) * s for v, s in zip(point, pose["scale"])]
    a, b, c = map(math.radians, pose["rotation"])
    dx, dy, dz = pose["translation"]
    if left:
        b, c, dx = -b, -c, -dx
    x, y = x * math.cos(c) - y * math.sin(c), x * math.sin(c) + y * math.cos(c)
    x, z = x * math.cos(b) + z * math.sin(b), -x * math.sin(b) + z * math.cos(b)
    y, z = y * math.cos(a) - z * math.sin(a), y * math.sin(a) + z * math.cos(a)
    return [v + d for v, d in zip((x, y, z), (dx, dy, dz))]


class BreakoutWeaponPoses(unittest.TestCase):
    def test_vibroblade_matches_a_sword_in_first_person_and_points_forward_in_third_person(self):
        item = json.loads((ASSETS / "mandomc/items/melee/vibroblade.json").read_text())
        blade = model(item["model"]["model"])
        self.assertEqual(blade["parent"], "modelengine:din_djarin/vibroblade")
        parts = model(blade["parent"])["elements"]
        handle = max(parts, key=lambda part: part["to"][2])
        grip = [(a + b) / 2 for a, b in zip(handle["from"], handle["to"])]
        tip = [grip[0], grip[1], min(part["from"][2] for part in parts)]
        for left in (False, True):
            hand = "lefthand" if left else "righthand"
            for context in ("firstperson", "thirdperson"):
                with self.subTest(hand=hand, context=context):
                    first = context == "firstperson"
                    # Minecraft 26.3 item/handheld, sampled at the diamond sword's grip and tip pixel centers.
                    side = -1 if left else 1
                    vanilla = {
                        "rotation": [0, -90 * side, (25 if first else 55) * side],
                        "translation": [1.13, 3.2, 1.13] if first else [0, 4.0, 0.5],
                        "scale": [0.68 if first else 0.85] * 3,
                    }
                    pose = blade["display"][context + "_" + hand]
                    origin = transform(grip, pose, left)
                    point = transform(tip, pose, left)
                    self.assertLess(math.dist(origin, transform([3.5, 3.5, 8], vanilla, left)), 0.01)
                    if first:
                        self.assertLess(math.dist(point, transform([15.5, 15.5, 8], vanilla, left)), 0.01)
                    else:
                        # The held-item layer maps display +Y forward, perpendicular to the forearm.
                        self.assertAlmostEqual(point[0], origin[0], places=3)
                        self.assertAlmostEqual(point[2], origin[2], places=3)
                        self.assertAlmostEqual(point[1] - origin[1], (grip[2] - tip[2]) * 1.1, places=3)
                    # The wide face must stay in the sword plane even when both endpoints line up.
                    face = transform([grip[0] + 1, grip[1], grip[2]], pose, left)
                    self.assertAlmostEqual(face[1], origin[1], places=3)
                    self.assertAlmostEqual(face[2], origin[2], places=3)

    def test_compact_blasters_mirror_their_silhouettes_and_stay_in_the_palm(self):
        poses = (
            ("se14c_sprint", (8.5, 5.35, 8.3), (0, 0, -1)),
            ("galaar15_sprint", (7.925, 7.5, 12.5), (0, 0, -1)),
            ("e11", (2.2, 3.3, 1), (1, 0, 0)),
            ("e11_sprint", (2.2, 3.3, 1), (1, 0, 0)),
        )
        for name, grip, axis in poses:
            for hand in HANDS:
                with self.subTest(pose=name, hand=hand):
                    left = hand == "firstperson_lefthand"
                    side = -1 if left else 1
                    prefix = "mandomc:item/blasters/"
                    weapon = model(prefix + name)["display"][hand]
                    palm = model(prefix + ("grips/left/" if left else "grips/") + name)["display"][hand]
                    handle = transform(grip, weapon, left)
                    wrist = transform((7 if left else 9, -1, 8), palm, left)
                    self.assertLess(math.dist(handle, wrist), 0.25)
                    tip = transform([g + a for g, a in zip(grip, axis)], weapon, left)
                    dx, dy, dz = [(t - h) / weapon["scale"][0] for t, h in zip(tip, handle)]
                    if name in {"se14c_sprint", "galaar15_sprint"}:
                        self.assertGreater(dy, 0.60)
                    else:
                        self.assertLess(side * dx, -0.2 if name == "e11" else -0.60)
                    self.assertLess(dz, 0)

    def test_support_wrist_meets_each_foreend_and_cuff_extends_below_view(self):
        contacts = {
            "galaar15": (7.925, 9, 7.1), "cycler": (8.5, 7, 6.8),
            "a280": (8, 8, 3), "jawa_ionization": (7.5, 7.5, 4.2),
            "ee3": (7.75, 8, 1.8), "relbyv10": (8, 7.65, .85), "amban": (7.925, 7.5, 4.1),
        }
        prefix = "mandomc:item/blasters/"
        for name, contact in contacts.items():
            for left, side in ((False, "right"), (True, "left")):
                with self.subTest(gun=name, hand=side):
                    hand = "firstperson_" + side + "hand"
                    gun = model(prefix + name + "_sprint")["display"][hand]
                    arm = model(prefix + "support/" + name + "/" + side)["display"][hand]
                    if name != "galaar15":
                        width, length, depth = arm["scale"]
                        self.assertEqual(width, depth)
                        self.assertGreaterEqual(width, 0.95)
                        self.assertLessEqual(length / width, 2.0)
                    # The fore-end must touch the glove. Its center sits lower on a broader hand.
                    palm = (9 if left else 7, -1, 8)
                    center = transform(palm, arm, left)
                    offset = [a - b for a, b in zip(transform(contact, gun, left), center)]
                    for axis, half_extent in enumerate((2, 1, 2)):
                        point = list(palm)
                        point[axis] += 1
                        basis = [a - b for a, b in zip(transform(point, arm, left), center)]
                        component = sum(a*b for a, b in zip(offset, basis)) / sum(b*b for b in basis)
                        self.assertLessEqual(abs(component), half_extent)
                    # Every corner of the cuff extends past the lower plane of a 90-degree hand view.
                    for x in ((7, 11) if left else (5, 9)):
                        for z in (6, 10):
                            _, y, depth = transform((x, 10, z), arm, left)
                            self.assertLess(y / 16 - 0.52, depth / 16 - 0.72)

    def test_cycler_sprint_matches_amban_at_the_grip_in_each_hand(self):
        prefix = "mandomc:item/blasters/"
        amban = model(prefix + "amban_sprint")["display"]
        cycler = model(prefix + "cycler_sprint")["display"]
        for hand in HANDS:
            with self.subTest(hand=hand):
                left = hand == "firstperson_lefthand"
                self.assertEqual(amban[hand]["rotation"], cycler[hand]["rotation"])
                self.assertEqual(model(prefix + "cycler")["display"][hand]["scale"], cycler[hand]["scale"])
                reference_grip = transform((7.925, 6.5, 13.4), amban[hand], left)
                cycler_grip = transform((8.5, 6.25, 14.5), cycler[hand], left)
                self.assertLess(math.dist(reference_grip, cycler_grip), 0.001)
                arm = prefix + ("grips/left/" if left else "grips/")
                self.assertEqual(model(arm + "cycler_sprint"), {"parent": arm + "amban_sprint"})

    def test_weapons_keep_their_source_model_and_hand_contact(self):
        for name, (bone, grip_y, grip_z) in GUNS.items():
            base = "mandomc:item/blasters/" + name
            self.assertEqual(model(base)["parent"], "modelengine:" + bone)
            for suffix in ("", "_scope", "_sprint"):
                with self.subTest(gun=name, state=suffix):
                    path = ASSETS / "mandomc/items/blasters" / (name + suffix + ".json")
                    item = json.loads(path.read_text())["model"]
                    self.assertEqual(item["property"], "minecraft:display_context")
                    self.assertEqual({case["when"] for case in item["cases"]}, set(HANDS))
                    for case in item["cases"]:
                        hand = case["when"]
                        left = hand == "firstperson_lefthand"
                        gun, gauntlet = case["model"]["models"]
                        self.assertEqual(item["fallback"], gun)
                        weapon = model(gun["model"])
                        if suffix:
                            self.assertEqual(weapon["parent"], base)
                            self.assertNotIn("gui", weapon["display"])
                        arm = model(gauntlet["model"])
                        self.assertEqual(arm["parent"], "modelengine:din_djarin/" + ("left" if left else "right") + "_arm")
                        grip_x = 7.975 if name == "westar35" else 7.925
                        grip = (grip_x, grip_y, grip_z)
                        wrist = transform((7 if left else 9, -1, 8), arm["display"][hand], left)
                        anchor = transform(grip, weapon["display"][hand], left)
                        self.assertLess(math.dist(wrist, anchor), 0.65 if name == "amban" else 0.01)
                        third = model(base)["display"][hand.replace("first", "third")]
                        self.assertLess(math.dist(transform(grip, third, left), (0, -2, 1)), 0.01)
                        muzzle = transform((grip_x,grip_y,grip_z-8), third, left)
                        direction = [a-b for a,b in zip(muzzle, (0,-2,1))]
                        angle = math.degrees(math.acos(-direction[2] / math.hypot(*direction)))
                        self.assertGreater(direction[1], 0, "muzzle cants forward of the arm")
                        if name == "amban":
                            self.assertAlmostEqual(angle, 35, places=2, msg="full-length prongs clear the ground")
                        else:
                            self.assertTrue(12 <= angle <= 18, "barrel follows the forearm")

class GallerySightLines(unittest.TestCase):
    def test_front_and_rear_sights_in_both_hands(self):
        points = {
            "cycler": ((8.5, 9, -5.8), (8.5, 9, 6)),
            "jawa_ionization": ((7.5, 11.5, 1.25), (7.5, 11.25, 9)),
        }
        for gun, (front, rear) in points.items():
            for hand in HANDS:
                with self.subTest(gun=gun, hand=hand):
                    left = hand == "firstperson_lefthand"
                    pose = model("mandomc:item/blasters/" + gun + "_scope")["display"][hand]
                    # Vanilla offsets the held item 0.56 blocks to the side and 0.52 below the eye.
                    center_x = 8.96 if left else -8.96
                    tip = transform(front, pose, left)
                    back = transform(rear, pose, left)
                    self.assertAlmostEqual(tip[0], center_x, places=2)
                    self.assertLess(abs(back[0] - center_x), 0.15)
                    self.assertTrue(7.95 < tip[1] < 8.32)
                    self.assertLess(back[1], tip[1])
                    self.assertGreater(back[2], tip[2])
