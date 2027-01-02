"""Original 16 px spawn egg, shared by every registered Pokémon."""

import json
import re
import struct
import zlib


LAYERS = ("spawn_egg_base", "spawn_egg_markings", "spawn_egg_accent")
SILHOUETTE = (
    "                ",
    "      ####      ",
    "     ######     ",
    "    ########    ",
    "    ########    ",
    "   ##########   ",
    "   ##########   ",
    "  ############  ",
    "  ############  ",
    "  ############  ",
    "  ############  ",
    "   ##########   ",
    "   ##########   ",
    "    ########    ",
    "      ####      ",
    "                ",
)
MARKINGS = {
    (8, 3), (9, 3), (8, 4), (9, 4), (10, 4), (9, 5), (10, 5),
    (4, 6), (5, 6), (3, 7), (4, 7), (5, 7), (3, 8), (4, 8), (5, 8), (4, 9),
    (10, 9), (11, 9), (9, 10), (10, 10), (11, 10), (12, 10), (9, 11),
    (10, 11), (11, 11), (10, 12), (11, 12),
}
ACCENTS = {
    (6, 3), (5, 4), (6, 4), (7, 4), (6, 5),
    (10, 6), (11, 6), (10, 7), (11, 7), (11, 8),
    (5, 10), (6, 10), (5, 11), (6, 11), (7, 11), (6, 12), (7, 12),
}
PIXELS = {(x, y) for y, row in enumerate(SILHOUETTE) for x, pixel in enumerate(row) if pixel == "#"}
assert MARKINGS | ACCENTS <= PIXELS and not MARKINGS & ACCENTS


def png_chunk(kind, payload):
    return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))


def write_masks(folder):
    folder.mkdir(parents=True, exist_ok=True)
    for layer, pixels in zip(LAYERS, (PIXELS, MARKINGS, ACCENTS), strict=True):
        data = bytearray()
        for y in range(16):
            data.append(0)
            for x in range(16):
                shade = max(130, min(255, 268 - 5 * (x - 4) - 5 * (y - 4)))
                edge = any((x + dx, y + dy) not in PIXELS for dx, dy in ((-1,0),(1,0),(0,-1),(0,1)))
                if edge:
                    shade = min(shade - 32, 167 if x + y > 16 else 198)
                data.extend((shade, shade, shade, 255 if (x, y) in pixels else 0))
        (folder / f"{layer}.png").write_bytes(
            b"\x89PNG\r\n\x1a\n"
            + png_chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
            + png_chunk(b"IDAT", zlib.compress(data))
            + png_chunk(b"IEND", b"")
        )
    for old in ("spawn_egg.png", "spawn_egg_overlay.png"):
        (folder / old).unlink(missing_ok=True)


def load_palettes(path, species):
    palettes = json.loads(path.read_text(encoding="utf-8"))
    expected = {entry["slug"] for entry in species}
    if expected != set(palettes):
        raise ValueError(f"Spawn egg palettes do not match the runtime roster: {sorted(expected ^ set(palettes))}")
    for slug, colors in palettes.items():
        if len(colors) != 3 or len(set(colors)) != 3 or not all(re.fullmatch("[0-9a-f]{6}", c) for c in colors):
            raise ValueError(f"{slug}: expected three distinct six-digit spawn egg colors")
    return palettes


def models():
    return {"parent": "minecraft:item/generated",
            "textures": {f"layer{i}": f"minemon_gen1:item/{layer}" for i, layer in enumerate(LAYERS)}}
