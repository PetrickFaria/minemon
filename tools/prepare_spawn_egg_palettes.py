"""Refresh spawn egg palettes from the selected normal textures (requires Pillow)."""

import colorsys
import json
from pathlib import Path

from PIL import Image


ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
PALETTES = ROOT / "data/minemon_gen1/spawn_egg_palettes.json"

# A small set of signatures whose characteristic accents cover very little UV area.
SIGNATURES = {
    "bulbasaur": ("6baaa0", "316344", "a9cc65"),
    "ivysaur": ("548e95", "34634b", "d46c98"),
    "venusaur": ("5b9995", "3e724c", "e67987"),
    "charmander": ("ed8e4b", "f6ce74", "d84b37"),
    "charmeleon": ("d96351", "f1c578", "e8913a"),
    "charizard": ("e49249", "397c84", "f7cf7c"),
    "squirtle": ("76b4cc", "805237", "efd09a"),
    "wartortle": ("7296c7", "735246", "d9dbed"),
    "blastoise": ("527eab", "70523c", "e9d6ae"),
    "pikachu": ("f2cb4c", "3b3436", "e65442"),
    "raichu": ("e99c43", "71513b", "f5d981"),
    "eevee": ("b48255", "eee0b6", "593f36"),
    "gengar": ("725785", "483453", "d55763"),
    "mewtwo": ("d4cfdb", "765398", "50465b"),
    "mew": ("e5aebc", "be7f9c", "5e8fae"),
    "dugtrio": ("bb744a", "6b625b", "bc625e"),
    "alakazam": ("ead052", "745336", "b5b8bf"),
    "magneton": ("a5bab8", "47639c", "ba2337"),
    "kirlia": ("e4e3ee", "6fb067", "b84266"),
    "aggron": ("353744", "e1e5e8", "6a8394"),
    "luxray": ("30333c", "3d86cd", "e6c64d"),
    "simipour": ("1769a9", "ead0a3", "2aa9d8"),
    "articuno": ("9cd1ed", "588cbe", "325786"),
    "zapdos": ("e9c74a", "403d44", "d78038"),
    "moltres": ("f3cc57", "e8873c", "bd453c"),
}


def distance(left, right):
    # Weighted RGB keeps differences in lightness legible in a 16 px icon.
    return sum((a - b) ** 2 * weight for a, b, weight in zip(left, right, (.88, 1.34, .72))) ** .5


def saturation(color):
    return colorsys.rgb_to_hsv(*(channel / 255 for channel in color))[1]


def lightness(color):
    return sum(channel * weight for channel, weight in zip(color, (.213, .715, .072)))


def readable(color):
    if lightness(color) < 32:
        return tuple(round(channel * .86 + 19) for channel in color)
    if max(color) > 247 and saturation(color) > .85:
        return tuple(round(channel * .93 + 8) for channel in color)
    return color


def palette(path):
    with Image.open(path) as image:
        rgba = image.convert("RGBA")
        pixels = rgba.get_flattened_data() if hasattr(rgba, "get_flattened_data") else rgba.getdata()
        opaque = [pixel[:3] for pixel in pixels if pixel[3] >= 160]
    if not opaque:
        raise ValueError(f"No visible texture pixels in {path}")
    swatch = Image.new("RGB", (len(opaque), 1))
    swatch.putdata(opaque)
    indexed = swatch.quantize(colors=20)
    bins = indexed.getpalette()
    options = sorted((count, tuple(bins[i*3:i*3+3])) for count, i in indexed.getcolors())
    floor = max(3, len(opaque) * .007)
    viable = [(count, color) for count, color in options if count >= floor]
    if not viable:
        viable = options
    weighted = [(count * (.40 if lightness(color) < 26 else 1.0), color) for count, color in viable]
    primary = max(weighted)[1]
    selected = [readable(primary)]
    for accent in (False, True):
        candidates = []
        for count, color in viable:
            tone = readable(color)
            separation = min(distance(tone, other) for other in selected)
            if separation >= 32:
                weight = (count / len(opaque)) ** (.31 if accent else .57)
                candidates.append((weight * min(separation, 132) * (.7 + saturation(tone) if accent else 1.0), tone))
        if candidates:
            selected.append(max(candidates)[1])
        else:
            # Some textures are nearly monochrome. Keep the same hue and use
            # readable light and dark details, as the source rig does.
            hue, sat, value = colorsys.rgb_to_hsv(*(c / 255 for c in selected[0]))
            shades = [.27, .44, .60, .77, .94]
            tones = [tuple(round(c * 255) for c in colorsys.hsv_to_rgb(hue, min(.80, sat), v)) for v in shades]
            selected.append(max(tones, key=lambda tone: min(distance(tone, other) for other in selected)))
    return ["".join(f"{channel:02x}" for channel in color) for color in selected]


def main():
    roster = json.loads((ROOT / "data/minemon_gen1/runtime_species.json").read_text(encoding="utf-8"))
    palettes = {species["slug"]: SIGNATURES.get(species["slug"]) or palette(ROOT / species["texture"])
                for species in roster}
    PALETTES.write_text(json.dumps(palettes, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(palettes)} palettes, {len({tuple(p) for p in palettes.values()})} distinct")


if __name__ == "__main__":
    main()
