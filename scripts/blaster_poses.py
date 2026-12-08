"""Build the vanilla render-time first-person rigs from the authored gun and gauntlet poses."""
from copy import deepcopy
import json
import math
import struct
import zlib

# Peak muzzle rise (degrees) and rearward travel (model units).
KICK = {"e11": (3.8, 1.2), "se14c": (5.2, 1.0), "a280": (3.3, 1.1),
        "ee3": (4.6, 1.5), "westar35": (5.8, 1.2), "ib94": (7.4, 1.4),
        "galaar15": (4.2, 1.3), "relbyv10": (7.5, 2.0), "cycler": (6.8, 1.8),
        "amban": (8.2, 2.1), "jawa_ionization": (3.0, 1.0)}


SUPPORT_GUNS = ("galaar15", "cycler", "a280", "jawa_ionization", "ee3", "relbyv10", "amban")


def quaternion(rotation):
    # Vanilla ItemTransform applies JOML rotationXYZ.
    x, y, z = [math.radians(value) / 2 for value in rotation]
    cx, cy, cz = map(math.cos, (x, y, z))
    sx, sy, sz = map(math.sin, (x, y, z))
    return (sx*cy*cz + cx*sy*sz, cx*sy*cz - sx*cy*sz,
            cx*cy*sz + sx*sy*cz, cx*cy*cz - sx*sy*sz)



def rig(source, name):
    """Resolve the mesh and its texture aliases through the authored parent chain."""
    namespace, path = "mandomc", "item/blasters/" + name
    result = {}
    while True:
        model = json.loads((source / "assets" / namespace / "models" / (path + ".json")).read_text())
        for key in ("elements", "display"):
            if key not in result and key in model:
                result[key] = model[key]
        result["textures"] = model.get("textures", {}) | result.get("textures", {})
        parent = model.get("parent", "")
        if ":" not in parent:
            break
        namespace, path = parent.split(":")
    return result


def marked_texture(data, identifier):
    """Append a solid metadata tile under the original image without changing any artwork."""
    chunks, image, offset = [], bytearray(), 8
    while offset < len(data):
        length, kind = struct.unpack_from(">I4s", data, offset)
        block = data[offset+8:offset+8+length]
        offset += length + 12
        if kind == b"IHDR":
            width, height, depth, mode, _, _, interlace = struct.unpack(">IIBBBBB", block)
            if width != height or width not in (32, 64, 128) or depth != 8 or mode not in (3, 6) or interlace:
                raise ValueError("Unsupported blaster texture format")
            chunks.append((kind, struct.pack(">II", width, height*2) + block[8:]))
        elif kind == b"PLTE":
            index = len(block)//3
            if index >= 256:
                raise ValueError("No palette entry for blaster motion metadata")
            chunks.append((kind, block + bytes((7, width+96, identifier))))
        elif kind == b"IDAT":
            image.extend(block)
        elif kind != b"IEND":
            chunks.append((kind, block))
    pixel = bytes((index,)) if mode == 3 else bytes((7, width+96, identifier, 255))
    rows = zlib.decompress(image) + (b'\x00' + pixel*width)*height
    chunks.extend([(b"IDAT", zlib.compress(rows, 9)), (b"IEND", b"")])
    return data[:8] + b"".join(struct.pack(">I",len(chunk))+kind+chunk+struct.pack(">I",zlib.crc32(kind+chunk))
                              for kind, chunk in chunks)


def mesh_names(gun):
    for side in ("right", "left"):
        for mesh in ("", "grips/" if side == "right" else "grips/left/"):
            yield side, mesh


def marked_mesh(assets, layer, hand, name, identifier):
    """Emit a first-person mesh and its marked texture for the item shader."""
    for key, value in list(layer["textures"].items()):
        if ":" not in value:
            continue
        namespace, sprite = value.split(":")
        texture = assets / namespace / "textures" / (sprite + ".png")
        if value == "modelengine:entity/models/din_djarin":
            texture = assets.parents[1] / "artwork/blasters/first_person_gauntlet.png"
        tex = texture.read_bytes()
        marker = name + "_" + key
        layer["textures"][key] = "mandomc:" + marker
        yield "assets/mandomc/textures/" + marker + ".png", marked_texture(tex, identifier)
    for element in layer["elements"]:
        for face in element["faces"].values():
            u,v,x,y = face["uv"]
            face.update(uv=[u,v/2,x,y/2], tintindex=0)
    layer["display"] = {hand: layer["display"][hand]}
    yield f"assets/mandomc/models/{name}.json", layer


def frames(source, gun):
    """Only first-person layers carry the shader's rig marker. All other contexts use the stock item."""
    assets = source / "assets"
    ordinal = list(KICK).index(gun)
    support_layers = {}
    if gun in SUPPORT_GUNS:
        for index, side in enumerate(("right", "left")):
            hand = "firstperson_" + side + "hand"
            layer = rig(source, f"support/{gun}/{side}")
            name = f"item/blasters/frames/{gun}/support_{side}"
            marker = len(KICK)*12 + SUPPORT_GUNS.index(gun)*2 + index + 1
            yield from marked_mesh(assets, layer, hand, name, marker)
            support_layers[hand] = {"type": "minecraft:model", "model": "mandomc:"+name,
                                    "tints": [{"type": "minecraft:custom_model_data", "index": 1, "default": -1}]}
    for target, suffix in enumerate(("", "_scope", "_sprint")):
        skin = gun + suffix
        item = json.loads((assets / "mandomc/items/blasters" / (skin + ".json")).read_text())
        for part, (side, mesh) in enumerate(mesh_names(gun)):
            layer = rig(source, mesh + skin)
            hand = "firstperson_" + side + "hand"
            name = f"item/blasters/frames/{skin}/{part}"
            identifier = 1 + (ordinal*4+part)*3 + target
            yield from marked_mesh(assets, layer, hand, name, identifier)
            case = next(c for c in item["model"]["cases"] if c["when"] == hand)
            case["model"]["models"][part%2] = {"type":"minecraft:model","model":"mandomc:"+name,
                    "tints":[{"type":"minecraft:custom_model_data","index":0,"default":-1}]}
        for view in ("live", "bare"):
            yield f"assets/mandomc/items/blasters/motion/{skin}/{view}.json", item

        if support_layers:
            supported = deepcopy(item)
            for case in supported["model"]["cases"]:
                case["model"]["models"].append(support_layers[case["when"]])
            for view in ("support_live", "support_bare"):
                yield f"assets/mandomc/items/blasters/motion/{skin}/{view}.json", supported


def shader_table(source):
    # GLSL indexes the same artwork markers as frames(). Translation uses blocks.
    orientations, positions, sizes, kicks = [], [], [], []
    def vec(*values):
        return f"vec{len(values)}(" + ",".join(f"{x:.8f}" for x in values) + ")"
    for gun, (angle, travel) in KICK.items():
        kicks.append(vec(math.radians(angle),travel/16))
        for side, mesh in mesh_names(gun):
            for suffix in ("", "_scope", "_sprint"):
                pose = rig(source, mesh+gun+suffix)["display"]["firstperson_"+side+"hand"]
                x,y,z = pose["rotation"]
                tx,ty,tz = pose["translation"]
                if side == "left":
                    tx,y,z = -tx,-y,-z
                orientations.append(vec(*quaternion((x,y,z))))
                positions.append(vec(tx/16,ty/16,tz/16))
                sizes.append(vec(*pose["scale"]))
    def array(name,values):
        typename=values[0][:4]
        return f"const {typename} {name}[{len(values)}] = {typename}[](\n"+",\n".join(values)+"\n);\n"
    # Each auxiliary gauntlet is authored in its gun's sprint pose (right and left main hands).
    support_rigs = [list(KICK).index(gun)*12 + hand_offset for gun in SUPPORT_GUNS for hand_offset in (2, 8)]
    indices = ",".join(map(str, support_rigs))
    support_table = f"const int supportRig[{len(support_rigs)}] = int[]({indices});\n"
    return (support_table + "".join(array(name,values) for name,values in [
        ("poseRotation",orientations),("poseOffset",positions),("poseScale",sizes),("gunKick",kicks)])).encode()
