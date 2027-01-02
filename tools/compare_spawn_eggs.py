"""Compose every regional comparison from the item assets in two actual Minemon JARs."""

import argparse
import csv
from collections import defaultdict
from io import BytesIO
import json
from pathlib import Path
from zipfile import ZipFile

from PIL import Image, ImageChops, ImageDraw, ImageFont


REGIONS = (
    ("Kanto", 1, 151), ("Johto", 152, 251), ("Hoenn", 252, 386), ("Sinnoh", 387, 493),
    ("Unova", 494, 649), ("Kalos", 650, 721), ("Paldea", 906, 1025),
)
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"


def read(pack, path):
    return json.loads(pack.read(path))


def sprite(pack, slug):
    root = "assets/minemon_gen1/"
    path = f"{slug}_spawn_egg.json"
    item = read(pack, f"{root}items/{path}")["model"]
    model = read(pack, f"{root}models/item/{path}")
    masks = model["textures"]
    colors = [tint["value"] & 0xffffff for tint in item["tints"]]
    assert len(colors) == len(masks)
    icon = Image.new("RGBA", (16, 16))
    for index, color in enumerate(colors):
        namespace, texture = masks[f"layer{index}"].split(":", 1)
        with Image.open(BytesIO(pack.read(f"assets/{namespace}/textures/{texture}.png"))) as source:
            pixels = source.convert("RGBA")
        tint = Image.new("RGB", pixels.size, (color >> 16, color >> 8 & 255, color & 255))
        tinted = ImageChops.multiply(pixels.convert("RGB"), tint)
        tinted.putalpha(pixels.getchannel("A"))
        icon.alpha_composite(tinted)
    return icon, colors


def panel(region, entries):
    cols, dx, dy = 10, 122, 98
    rows = (len(entries) + cols - 1) // cols
    page = Image.new("RGB", (cols*dx + 48, rows*dy + 110), "#20252b")
    draw = ImageDraw.Draw(page)
    title, subtitle, caption, small = (
        ImageFont.truetype(BOLD, 27), ImageFont.truetype(FONT, 14),
        ImageFont.truetype(BOLD, 12), ImageFont.truetype(FONT, 10),
    )
    draw.text((24, 17), f"{region} · {len(entries)} ovos", font=title, fill="#f5ead8")
    draw.text((24, 58), "2.30 à esquerda · 2.31 à direita", font=subtitle, fill="#d3d9e1")
    for i, (species, old, new, colors) in enumerate(entries):
        x, y = 24 + (i % cols)*dx, 86 + (i // cols)*dy
        draw.rounded_rectangle((x, y, x + dx - 5, y + dy - 5), radius=6, fill="#353d47")
        for col, icon in ((5, old), (62, new)):
            big = icon.resize((48, 48), Image.Resampling.NEAREST)
            page.paste(big, (x+col, y+4), big)
        name = species["name"]
        draw.text((x + 6, y + 54), f'#{species["nationalPokedexNumber"]:03d}', font=small, fill="#cbd5e4")
        draw.text((x + 6, y + 68), name, font=caption, fill="#f5ead8")
        for j, color in enumerate(colors):
            draw.rectangle((x + 70+j*12, y+57, x+79+j*12, y+64), fill=f"#{color:06x}")
    return page


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("updated", type=Path)
    parser.add_argument("output", type=Path)
    params = parser.parse_args()
    params.output.mkdir(parents=True, exist_ok=True)
    groups = defaultdict(list)
    with ZipFile(params.baseline) as old, ZipFile(params.updated) as new:
        roster = read(new, "data/minemon_gen1/runtime_species.json")
        assert roster == read(old, "data/minemon_gen1/runtime_species.json")
        names = set()
        for species in sorted(roster, key=lambda d: d["nationalPokedexNumber"]):
            dex = species["nationalPokedexNumber"]
            region = next(name for name, first, last in REGIONS if first <= dex <= last)
            slug = species["slug"]
            assert slug not in names
            names.add(slug)
            previous, _ = sprite(old, slug)
            after, colors = sprite(new, slug)
            assert len(colors) == len(set(colors)) == 3 and after.getchannel("A").getextrema() == (0, 255)
            groups[region].append((species, previous, after, colors))
    panels = []
    with (params.output / "paletas.csv").open("w", newline="", encoding="utf-8-sig") as stream:
        csv_out = csv.writer(stream, delimiter=";")
        csv_out.writerow(["Pokédex", "Pokémon", "Região", "Primária", "Secundária", "Terciária"])
        for region, _, _ in REGIONS:
            entries = groups[region]
            for species, _, _, colors in entries:
                csv_out.writerow([species["nationalPokedexNumber"], species["name"], region,
                                  *(f"#{color:06X}" for color in colors)])
            page = panel(region, entries)
            page.save(params.output / f"ovos-{region.lower()}.png")
            panels.append(page)
    merged = Image.new("RGB", (panels[0].width, sum(page.height for page in panels)), "#20252b")
    offset_y = 0
    for page in panels:
        merged.paste(page, (0, offset_y))
        offset_y += page.height
    merged.save(params.output / "ovos-todas-as-regioes.png")
    print(f"{len(names)} species in {len(panels)} regional comparisons")


if __name__ == "__main__":
    main()
