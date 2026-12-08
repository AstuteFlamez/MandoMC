import importlib.util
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


spec = importlib.util.spec_from_file_location("blaster_poses", Path(__file__).resolve().parents[1] / "blaster_poses.py")
poses = importlib.util.module_from_spec(spec)
spec.loader.exec_module(poses)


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

    def test_render_time_models_preserve_both_meshes_and_every_outside_view(self):
        import struct
        self.assertEqual(set(GUNS), set(poses.KICK))
        for gun in GUNS:
            generated = dict(poses.frames(ASSETS.parent, gun))
            for suffix in ("", "_scope", "_sprint"):
                skin = gun + suffix
                view = generated[f"assets/mandomc/items/blasters/motion/{skin}/live.json"]
                stock = json.loads((ASSETS / f"mandomc/items/blasters/{skin}.json").read_text())
                self.assertEqual(view["model"]["fallback"], stock["model"]["fallback"])
                self.assertEqual(view["swap_animation_scale"], 0)
                for case in view["model"]["cases"]:
                    hand = case["when"]
                    for layer in case["model"]["models"]:
                        mesh = generated["assets/mandomc/models/" + layer["model"].split(":")[1] + ".json"]
                        self.assertEqual({hand}, set(mesh["display"]))
                        self.assertTrue(all(face["tintindex"] == 0 for e in mesh["elements"] for face in e["faces"].values()))
                        for tex in mesh["textures"].values():
                            if ":" in tex:
                                png = generated["assets/mandomc/textures/" + tex.split(":")[1] + ".png"]
                                w, h = struct.unpack_from(">II", png, 16)
                                self.assertEqual(h, 2*w)
                for view_name in ("live", "bare"):
                    key = f"assets/mandomc/items/blasters/motion/{skin}/support_{view_name}.json"
                    if gun not in {"galaar15", "cycler", "a280", "jawa_ionization", "ee3", "relbyv10", "amban"}:
                        self.assertNotIn(key, generated)
                        continue
                    supported = generated[key]["model"]
                    self.assertEqual(supported["fallback"], stock["model"]["fallback"])
                    for ordinary, extra in zip(view["model"]["cases"], supported["cases"]):
                        hand = extra["when"]
                        layers = extra["model"]["models"]
                        self.assertEqual(layers[:-1], ordinary["model"]["models"])
                        self.assertEqual(layers[-1]["tints"][0]["index"], 1)
                        side = "right" if hand == "firstperson_righthand" else "left"
                        attachment = json.loads((MODELS / "support" / gun / (side + ".json")).read_text())
                        opposite = "left" if side == "right" else "right"
                        self.assertEqual(attachment["parent"], f"modelengine:din_djarin/{opposite}_arm")
                        mesh_path = layers[-1]["model"].split(":")[1]
                        self.assertEqual(generated[f"assets/mandomc/models/{mesh_path}.json"]["display"], attachment["display"])
        table = poses.shader_table(ASSETS.parent).decode()
        self.assertIn("poseRotation[132]", table)
        self.assertIn("gunKick[11]", table)

    def test_support_texture_markers_select_the_same_gun_and_hand_in_the_shader(self):
        import re

        table = poses.shader_table(ASSETS.parent).decode()
        targets = list(map(int, re.search(r"supportRig\[\d+\] = int\[\]\(([^)]+)", table)[1].split(",")))
        self.assertCountEqual(targets, [list(poses.KICK).index(gun)*12 + hand
                                        for gun in poses.SUPPORT_GUNS for hand in (2, 8)])
        for gun in poses.SUPPORT_GUNS:
            generated = dict(poses.frames(ASSETS.parent, gun))
            for side, hand_offset in (("right", 2), ("left", 8)):
                with self.subTest(gun=gun, side=side):
                    target = list(poses.KICK).index(gun)*12 + hand_offset
                    marker = len(poses.KICK)*12 + 1 + targets.index(target)
                    textures = poses.rig(ASSETS.parent, f"support/{gun}/{side}")["textures"]
                    for key, value in textures.items():
                        if ":" in value:
                            namespace, sprite = value.split(":")
                            if value == "modelengine:entity/models/din_djarin":
                                original = (ASSETS.parents[1] / "artwork/blasters/first_person_gauntlet.png").read_bytes()
                            else:
                                original = (ASSETS / namespace / "textures" / (sprite + ".png")).read_bytes()
                            name = f"assets/mandomc/textures/item/blasters/frames/{gun}/support_{side}_{key}.png"
                            self.assertEqual(generated[name], poses.marked_texture(original, marker))
