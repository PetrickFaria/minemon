#!/usr/bin/env python3
"""Inventory the exact rigs and clips in the processed Minemon resources."""
import argparse
import csv
import json
from pathlib import Path
import re


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def resource(root, definition, field, original, runtime):
    name = definition[field].removeprefix(f"assets/minemon/{original}/")
    return root / "assets/minemon_gen1/geckolib" / runtime / name


def canonical_vector(value):
    if isinstance(value, dict):
        for field in ("post", "pre", "vector"):
            if field in value:
                return canonical_vector(value[field])
    return json.dumps(value, sort_keys=True)


def varies(value):
    if isinstance(value, dict) and not {"pre", "post", "vector"} & value.keys():
        vectors = {canonical_vector(frame) for frame in value.values()}
    else:
        vectors = {canonical_vector(value)}
    return len(vectors) > 1 or any(re.search(r"\b(?:q|query|v|variable)\.", v, re.IGNORECASE) for v in vectors)


def inspect(root, definition):
    model = resource(root, definition, "model", "geo", "models")
    animation = resource(root, definition, "animation", "animations", "animations")
    bones = {
        bone["name"]: {"parent": bone.get("parent"), "pivô": bone["pivot"], "cubos": len(bone.get("cubes", []))}
        for mesh in read_json(model)["minecraft:geometry"] for bone in mesh["bones"]
    }
    clips = {}
    for name, clip in read_json(animation)["animations"].items():
        channels = clip.get("bones", {})
        movable = channels.keys() & bones.keys()
        clips[name] = {
            "duração": clip.get("animation_length"),
            "loop": clip.get("loop", False),
            "ossos_animados": sorted(b for b in movable if any(varies(track) for track in channels[b].values())),
            "ossos_ausentes": sorted(channels.keys() - bones.keys()),
        }
    bindings = definition["clips"] | definition.get("supplementalClips", {})
    for state in ("awake_rest", "night_sleep"):
        name = f"animation.{definition['slug']}.minemon_{state}"
        if name in clips:
            bindings[state] = name
    return {"modelo": str(model.relative_to(root)), "animação": str(animation.relative_to(root)),
            "perfil": definition.get("behaviorProfile", definition["mode"]), "ossos": bones,
            "vínculos_do_manifesto": bindings, "trilhas": clips}


def main():
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("resources", type=Path)
    args.add_argument("output", type=Path)
    options = args.parse_args()
    root = options.resources
    roster = read_json(root / "data/minemon_gen1/runtime_species.json")
    report = []
    for row in sorted(roster, key=lambda item: item["nationalPokedexNumber"]):
        details = inspect(root, row)
        forms = {name: inspect(root, row | form) for name, form in row.get("model_forms", {}).items()}
        report.append({"número": row["nationalPokedexNumber"], "espécie": row["slug"], **details, "formas": forms})
    options.output.mkdir(parents=True, exist_ok=True)
    (options.output / "inventario.json").write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n",
                                                   encoding="utf-8")
    with (options.output / "inventario.csv").open("w", encoding="utf-8", newline="") as file:
        columns = ("número", "espécie", "perfil", "ossos", "trilhas", "trilhas_sem_movimento",
                   "trilhas_com_ossos_ausentes", "formas")
        out = csv.writer(file)
        out.writerow(columns)
        for row in report:
            clips = row["trilhas"].values()
            out.writerow((row["número"], row["espécie"], row["perfil"], len(row["ossos"]), len(clips),
                          sum(not c["ossos_animados"] for c in clips), sum(bool(c["ossos_ausentes"]) for c in clips),
                          ", ".join(row["formas"])))
    print(f"{len(report)} species, {sum(len(row['formas']) for row in report)} alternate rigs, "
          f"{sum(len(rig['trilhas']) for row in report for rig in (row, *row['formas'].values()))} runtime clips")


if __name__ == "__main__":
    main()
