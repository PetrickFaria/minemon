"""Translate only the processed copy. Keep the provenance tree untouched."""
import json
from pathlib import Path
import sys
import re


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def prepare_pokec(path):
    # Preserve the original UVs. Only four cyan pixels on each 16x16 side
    # and the dedicated screen/glow faces receive full emission.
    model = json.loads(path.read_text())
    lit = {"light_emission": 15, "ambient_occlusion": False}
    pieces = []
    for element in model["elements"]:
        for direction, face in list(element["faces"].items()):
            if face["texture"] in ("#screen", "#glow"):
                face["neoforge_data"] = lit
                del element["faces"][direction]
                pieces.append(dict(element, shade=False, faces={direction: face}))
            if face["texture"] != "#side":
                continue
            assert direction in ("east", "west") and face["uv"] == [0, 0, 16, 16]
            del element["faces"][direction]
            x, y, z = element["from"]
            X, Y, Z = element["to"]
            for u, U in [(0, 10), (10, 12), (12, 16)]:
                for v, V in [(0, 6), (6, 8), (8, 16)]:
                    a, b = (16-U, 16-u) if direction == "east" else (u, U)
                    section = dict(face, uv=[u, v, U, V])
                    if (u, v) == (10, 6):
                        section["neoforge_data"] = lit
                    pieces.append({"from": [x, Y-(Y-y)*V/16, z+(Z-z)*a/16],
                                   "to": [X, Y-(Y-y)*v/16, z+(Z-z)*b/16],
                                   "shade": "neoforge_data" not in section,
                                   "faces": {direction: section}})
    model["elements"] = [e for e in model["elements"] if e["faces"]] + pieces
    write(path, model)


def egg_masks(folder):
    # Vanilla no longer supplies the two tintable layers. Build neutral
    # masks once, shared by the registered species' original color pairs.
    import struct
    import zlib
    def chunk(name, data):
        return struct.pack(">I", len(data)) + name + data + struct.pack(">I", zlib.crc32(name+data))
    for overlay in (False, True):
        raw = bytearray()
        for y in range(16):
            raw.append(0)
            for x in range(16):
                dx, dy = (x-7.5)/(5.7+.12*(y-8)), (y-7.8)/7
                r = dx*dx + dy*dy
                spot = any((x-a)**2+(y-b)**2 <= k for a,b,k in [(6,4,2),(10,8,3),(5,11,3),(10,13,1)])
                value = int(max(55,min(255,225-44*dx-57*dy-35*r-(70 if r>.7 else 0))))
                raw.extend([value]*3+[255 if r<=1 and (not overlay or spot) else 0])
        name = "spawn_egg_overlay.png" if overlay else "spawn_egg.png"
        (folder/name).write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0))
                                  + chunk(b"IDAT",zlib.compress(raw)) + chunk(b"IEND",b""))


def prepare(root):
    data = root / "data"
    assets = root / "assets"
    species = json.loads((data / "minemon_gen1/runtime_species.json").read_text())
    eggs = {entry["slug"] + "_spawn_egg": entry for entry in species}
    for old, new in [("recipes", "recipe"), ("loot_tables", "loot_table"), ("structures", "structure")]:
        for directory in data.glob("*/" + old):
            directory.rename(directory.with_name(new))

    # The new GameTest runner builds barrier walls and places adjacent cases
    # using template bounds. Reserve room for the largest scripted arena.
    # This changes the empty margin only, leaving every block in place.
    import gzip
    import struct
    for arena in data.glob("*/structure/test_arena.nbt"):
        nbt = gzip.decompress(arena.read_bytes())
        size = b"\x09\x00\x04size\x03" + struct.pack(">4i", 3, 16, 6, 16)
        assert nbt.count(size) == 1
        arena.write_bytes(gzip.compress(nbt.replace(size, size[:-12] + struct.pack(">3i", 48, 32, 48)), mtime=0))

    for path in data.glob("*/recipe/*.json"):
        recipe = json.loads(path.read_text())
        if "ingredients" in recipe:
            recipe["ingredients"] = [value["item"] for value in recipe["ingredients"]]
        if "key" in recipe:
            recipe["key"] = {key: value["item"] for key, value in recipe["key"].items()}
        result = recipe["result"]
        result["id"] = result.pop("item")
        write(path, recipe)

    gen = assets / "minemon_gen1"
    (gen / "geckolib").mkdir(exist_ok=True)
    for old, new in [("geo", "models"), ("animations", "animations")]:
        (gen / old).rename(gen / "geckolib" / new)

    for path in gen.glob("geckolib/animations/**/*.json"):
        source = path.read_text()
        converted = re.sub(r"query\.r\.([a-z_]+)\((\d+)\)", r"query.minemon_\1_\2", source)
        converted = converted.replace('"+math.', '"math.')
        converted = converted.replace("*5math.clamp(", "*5+math.clamp(")
        if converted != source:
            path.write_text(converted)
    egg_masks(gen / "textures/item")
    for path in gen.glob("models/block/pokec_*.json"):
        prepare_pokec(path)
    egg_path = gen / "models/block/breeding_egg.json"
    write(egg_path, dict(json.loads(egg_path.read_text()), render_type="minecraft:cutout"))
    for path in assets.glob("*/models/item/*.json"):
        namespace = path.parents[2]
        item = path.stem
        model = {"type": "minecraft:model", "model": f"{namespace.name}:item/{item}"}
        if item in eggs:
            egg = eggs[item]
            model["tints"] = [{"type": "minecraft:constant", "value": egg[key] - 16777216}
                              for key in ("eggBase", "eggSpots")]
            write(path, {"parent": "minecraft:item/generated",
                         "textures": {"layer0": "minemon_gen1:item/spawn_egg",
                                      "layer1": "minemon_gen1:item/spawn_egg_overlay"}})
        if item == "breeding_egg":
            model["tints"] = [{"type": "minemon_gen1:egg"}]
        if item == "pokeball":
            base = json.loads(path.read_text())
            base.pop("overrides")
            write(path, base)
            model = {"type": "minecraft:condition", "property": "minecraft:custom_model_data",
                     "index": 0, "on_false": model,
                     "on_true": {"type": "minecraft:model", "model": "minemon:item/pokeball_3d"}}
        write(namespace / "items" / path.name, {"model": model})


if __name__ == "__main__":
    prepare(Path(sys.argv[1]))
