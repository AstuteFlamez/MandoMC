"""Bake short first-person paths from the authored gun and gauntlet endpoints."""
import copy
import json
from functools import cache
import math

STEPS = {"scope": 4, "sprint": 5}


def quaternion(rotation):
    # Vanilla ItemTransform applies JOML rotationXYZ.
    x, y, z = [math.radians(value) / 2 for value in rotation]
    cx, cy, cz = map(math.cos, (x, y, z))
    sx, sy, sz = map(math.sin, (x, y, z))
    return (sx*cy*cz + cx*sy*sz, cx*sy*cz - sx*cy*sz,
            cx*cy*sz + sx*sy*cz, cx*cy*cz - sx*sy*sz)


def rotation_between(start, end, progress):
    a, b = quaternion(start), quaternion(end)
    # Opposite signs represent the same orientation. Take the short arc across ±180 degrees.
    if sum(x*y for x, y in zip(a, b)) < 0:
        b = [-v for v in b]
    q = [x + (y-x)*progress for x, y in zip(a, b)]
    norm = math.sqrt(sum(v*v for v in q))
    x, y, z, w = [v/norm for v in q]
    sy = 2*(x*z + y*w)
    if abs(sy) >= 1 - 1e-10:
        angles = (math.atan2(2*(y*z + x*w), 1 - 2*(x*x + z*z)), math.copysign(math.pi/2, sy), 0)
    else:
        angles = (math.atan2(2*(x*w-y*z), 1-2*(x*x+y*y)), math.asin(sy),
                  math.atan2(2*(z*w-x*y), 1-2*(y*y+z*z)))
    return [round(math.degrees(v), 5) for v in angles]


def transform(start, end, t):
    return {"rotation": rotation_between(start["rotation"], end["rotation"], t),
            **{key: [round(a+(b-a)*t, 5) for a, b in zip(start[key], end[key])]
               for key in ("translation", "scale")}}


def frames(source, gun):
    assets = source / "assets/mandomc"

    @cache
    def load(folder, name):
        return json.loads((assets / folder / (name + ".json")).read_text())

    def display(name):
        model = load("models/item/blasters", name)
        while "display" not in model:
            name = model["parent"].removeprefix("mandomc:item/blasters/")
            model = load("models/item/blasters", name)
        return model["display"]

    item_folder = "items/blasters"
    model_folder = "models/item/blasters"
    prefix = "mandomc:item/blasters/"
    endpoints = {0: gun, STEPS["scope"]: gun + "_scope", -STEPS["sprint"]: gun + "_sprint"}
    names = dict(endpoints)
    for action, steps in STEPS.items():
        for i in range(1, steps):
            frame = i if action == "scope" else -i
            t = i / steps
            t = t*t*(3-2*t)
            name = f"frames/{gun}/{action}_{i}"
            names[frame] = name
            for mesh in ("", "grips/", "grips/left/"):
                start = display(mesh + gun)
                end = display(mesh + gun + "_" + action)
                transforms = {hand: transform(start[hand], pose, t) for hand, pose in end.items()}
                yield f"assets/mandomc/{model_folder}/{mesh}{name}.json", {
                    "parent": prefix + mesh + gun, "display": transforms}

    # Keep the vendor skin in the view ID so a Creative inventory echo can restore it exactly.
    for target, skin in endpoints.items():
        template = load(item_folder, skin)
        for frame, name in names.items():
            if frame == target:
                continue
            item = copy.deepcopy(template)
            for case in item["model"]["cases"]:
                for layer in case["model"]["models"]:
                    assert layer["model"].endswith("/" + skin)
                    layer["model"] = layer["model"][:-len(skin)] + name
            yield f"assets/mandomc/{item_folder}/motion/{skin}/{frame}.json", item
