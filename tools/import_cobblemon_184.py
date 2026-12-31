#!/usr/bin/env python3
"""Import the requested Johto roster from audited Cobblemon 1.8.4 visual resources."""
import argparse
import collections
import hashlib
import json
from pathlib import Path
import shutil

from johto_animations import make_animations, profile
from preview_bounds import mesh_bounds

ROOT = Path(__file__).resolve().parents[1]
RESOURCES = ROOT / 'src/main/resources'
DATA = RESOURCES / 'data/minemon_gen1'
ASSETS = RESOURCES / 'assets/minemon'
LICENSE = 'assets/minemon/licenses/pokemon/johto/cobblemon-assets-cc-by-nc-3.0.txt'
LICENSE_SHA256 = 'fb8e971d1895863ec9fc5f3cfc526c64af980bd6c93d0a1615c7969df46a6660'
ARCHIVE = 'Cobblemon-neoforge-1.8.4+1.21.1.jar'
RELEASE = 'https://modrinth.com/mod/cobblemon/version/xsVHrAsY'
SOURCE = 'https://gitlab.com/cable-mc/cobblemon-assets/-/tree/master/blockbench/pokemon/gen2'

EGG_COLORS = {
    'normal': 0xb89985, 'fire': 0xb64a25, 'water': 0x428ed0, 'grass': 0x65a24d,
    'electric': 0xddb447, 'ice': 0x89c2d5, 'fighting': 0x9f493a, 'poison': 0x985ba0,
    'ground': 0xb4915e, 'flying': 0x8599cc, 'psychic': 0xc96791, 'bug': 0x8b9b31,
    'rock': 0xa99564, 'ghost': 0x745e9f, 'dragon': 0x6855a5, 'fairy': 0xcc87a6,
    'steel': 0x84969f, 'dark': 0x68564f,
}
PRE_EVOLUTIONS = {
    'hitmonlee': 'tyrogue', 'hitmonchan': 'tyrogue',
    'jynx': 'smoochum', 'electabuzz': 'elekid', 'magmar': 'magby',
}
RARITY_EXCEPTIONS = {
    'chikorita': 'uncommon', 'cyndaquil': 'uncommon', 'totodile': 'uncommon',
    'togepi': 'uncommon', 'lugia': 'legendary', 'hooh': 'legendary',
    'raikou': 'legendary', 'entei': 'legendary', 'suicune': 'legendary', 'celebi': 'mythic',
}


def read(path):
    return json.loads(path.read_text())


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + '\n')


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def source_version_diff(current, upstream, visuals, packaged):
    row = {'number': current['nationalPokedexNumber'], 'slug': current['slug']}
    for kind in ('model', 'texture', 'animation'):
        local = RESOURCES / current[kind]
        remote = visuals / upstream[kind] if kind in upstream else None
        row[kind] = ('missing_reference' if not remote or not remote.is_file()
                     else 'same' if local.is_file() and sha(local) == sha(remote) else 'different')
    if 'model' in upstream:
        bounds = mesh_bounds(read(visuals / upstream['model']))
        active_bounds = mesh_bounds(read(RESOURCES / current['model']))
        row['bind_bounds'] = {'minemon': active_bounds, 'cobblemon': bounds}
    if 'animation' in upstream:
        upstream_names = read(visuals / upstream['animation'])['animations']
        row['upstream_clip_count'] = len(upstream_names)
        row['active_bindings'] = current['clips']
        if packaged.is_file():
            active_names = read(packaged)['animations']
            row['packaged_clip_count'] = len(active_names)
            row['upstream_only_names'] = sorted(upstream_names.keys() - active_names.keys())
    row['decision'] = 'retain current validated rig and bindings pending visual and behavior comparison'
    return row


def import_species(number, target, paths, visuals, catalog, *, behavior=None, license_path=LICENSE,
                   clip_prefix="minemon_johto", bound_only=False, dimensions=None, visual_suffix='cobblemon_1_8_4'):
    slug, name = target['slug'], target['name']
    metadata = read(visuals / paths['species'])
    geometry = read(visuals / paths['model'])
    animation = read(visuals / paths['animation'])
    kind = behavior or profile(slug)
    clips, provenance, ticks = make_animations(slug, geometry, animation, kind, clip_prefix)
    if bound_only:
        referenced = set(clips.values())
        animation['animations'] = {name: clip for name, clip in animation['animations'].items() if name in referenced}
        for clip in animation['animations'].values():
            for channel in ('sound_effects', 'particle_effects', 'timeline'):
                clip.pop(channel, None)
    folder = f'{slug}_{visual_suffix}'
    runtime = {'nationalPokedexNumber': number, 'slug': slug, 'name': name}
    for key, directory, filename in (
        ('model', 'geo', f'{slug}.geo.json'),
        ('animation', 'animations', f'{slug}.animation.json'),
        ('texture', 'textures/pokemon', f'{slug}.png'),
        ('shiny_texture', 'textures/pokemon', f'{slug}_shiny.png'),
    ):
        if not paths.get(key):
            continue
        relative = Path(f'assets/minemon/{directory}/{folder}/{filename}')
        destination = RESOURCES / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        if key == 'animation':
            write(destination, animation)
        else:
            shutil.copyfile(visuals / paths[key], destination)
        runtime[key] = relative.as_posix()

    asset_digests = {k: sha(visuals / v) for k, v in paths.items() if isinstance(v, str)}
    for key in ('texture', 'shiny_texture'):
        sequence = paths.get(key + '_sequence')
        if sequence is None:
            continue
        frames = [runtime[key]]
        for index, source in enumerate(sequence['frames'][1:], 1):
            relative = f'assets/minemon/textures/pokemon/{folder}/{key}_frame_{index}.png'
            shutil.copyfile(visuals / source, RESOURCES / relative)
            frames.append(relative)
            asset_digests[source] = sha(visuals / source)
        runtime[key + '_sequence'] = dict(fps=sequence['fps'], loop=sequence['loop'], frames=frames)

    scale, hitbox = dimensions if dimensions else (metadata['baseScale'], metadata['hitbox'])
    collision_scale = 1 if hitbox.get('fixed') else scale
    stats = metadata['baseStats']
    primary = metadata['primaryType']
    secondary = metadata.get('secondaryType')
    runtime.update(
        behaviorProfile=kind,
        mode='water' if kind == 'AQUATIC_CYCLE' else 'air' if kind in ('FLYER', 'FLOAT_CYCLE') else 'ground',
        scale=scale, width=round(hitbox['width']*collision_scale, 4),
        height=round(hitbox['height']*collision_scale, 4),
        health=round(12+stats['hp']*0.12, 2), attack=round(2+stats['attack']*0.035, 2),
        speed=round(min(0.32, 0.19+stats['speed']*0.00085), 3),
        eggBase=EGG_COLORS[primary], eggSpots=EGG_COLORS.get(secondary, 0xe2cba3),
        clips=clips, attackTicks=ticks, sounds=[], licenses=[license_path],
        geckolib3_bedrock_keyframes=True, strip_bedrock_locators=True,
    )
    idle_key, move_key = (
        ('water_idle', 'water_swim') if kind == 'AQUATIC_CYCLE' else
        ('air_idle', 'air_fly') if kind in ('FLYER', 'FLOAT_CYCLE') else
        ('ground_idle', 'ground_walk'))
    runtime.update(idle=clips[idle_key], walk=clips[move_key])

    parent = metadata.get('preEvolution')
    if parent not in catalog:
        parent = None
    stat_total = sum(stats.values())
    rarity = RARITY_EXCEPTIONS.get(slug, 'rare' if stat_total >= 500 else 'uncommon' if stat_total >= 355 else 'common')
    pokec = {'number': number, 'slug': slug, 'name': name, 'types': [t for t in (primary, secondary) if t],
             'rarity': rarity, 'evolvesFrom': parent}
    dex = {'nationalPokedexNumber': number, 'slug': slug, 'name': name, 'registered': True}
    audit = {'number': number, 'slug': slug, 'profile': kind, 'clips': provenance,
             'archive_members': paths, 'member_sha256': asset_digests,
             'license_scope': 'species notice and repository' if 'license' in paths else 'repository generation 2 notice'}
    write(ASSETS / f'models/item/{slug}_spawn_egg.json', {'parent': 'minecraft:item/template_spawn_egg'})
    return runtime, pokec, dex, audit


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('audit_dir', type=Path, help='Directory with selected archive members, targets.json and selection.json')
    parser.add_argument('--active-assets', type=Path, default=ROOT / 'build/resources/main')
    args = parser.parse_args()
    visuals = args.audit_dir / 'visuals'
    selected = read(args.audit_dir / 'selection.json')
    targets = read(args.audit_dir / 'targets.json')
    original = [row for row in read(DATA / 'runtime_species.json') if row['nationalPokedexNumber'] <= 151]
    pokec = [row for row in read(DATA / 'pokec_species.json') if row['number'] <= 151]
    dex = [row for row in read(DATA / 'pokedex.json') if row['nationalPokedexNumber'] <= 151]
    assert len(original) == len(pokec) == len(dex) == 151
    assert len(targets) == 75
    eligible = {n: target for n, target in targets.items()
                if all(key in selected[n] and (visuals / selected[n][key]).is_file()
                       for key in ('model', 'texture', 'animation', 'species'))}
    missing = {n: target for n, target in targets.items() if n not in eligible}
    license_file = RESOURCES / 'assets/minemon/licenses/pokemon/bulbasaur/cobblemon-1.8.2-model-license.txt'
    assert sha(license_file) == LICENSE_SHA256
    (RESOURCES / LICENSE).parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(license_file, RESOURCES / LICENSE)
    catalog = {d['slug'] for d in original} | {t['slug'] for t in eligible.values()}
    audit = {'archive': ARCHIVE, 'reference': RELEASE, 'source': SOURCE,
             'license': 'CC BY-NC 3.0', 'missing_visual_assets': missing, 'original': [], 'added': []}
    for d in original:
        path = args.active_assets / d['animation'].replace('assets/minemon/', 'assets/minemon_gen1/')
        audit['original'].append(source_version_diff(d, selected[str(d['nationalPokedexNumber'])], visuals, path))
    for row in pokec:
        if row['slug'] in PRE_EVOLUTIONS and PRE_EVOLUTIONS[row['slug']] in catalog:
            row['evolvesFrom'] = PRE_EVOLUTIONS[row['slug']]
    keys = {row['slug'] for row in original}
    locales = {locale: read(ASSETS / f'lang/{locale}.json') for locale in ('en_us', 'pt_br')}
    for n, target in eligible.items():
        paths = selected[n]
        if 'license' in paths and sha(visuals / paths['license']) != LICENSE_SHA256:
            raise ValueError(f"Unexpected license for {target['slug']}")
        if target['slug'] in keys:
            raise ValueError(f"Conflicting slug {target['slug']}")
        runtime_row, pokec_row, dex_row, evidence = import_species(int(n), target, paths, visuals, catalog)
        original.append(runtime_row)
        pokec.append(pokec_row)
        dex.append(dex_row)
        audit['added'].append(evidence)
        slug, name = target['slug'], target['name']
        for locale, lang in locales.items():
            lang[f'entity.minemon_gen1.{slug}'] = name
            lang[f'item.minemon_gen1.{slug}_spawn_egg'] = f'{name} Spawn Egg' if locale == 'en_us' else f'Ovo de invocação de {name}'

    write(DATA / 'runtime_species.json', original)
    write(DATA / 'pokedex.json', dex)
    write(DATA / 'pokec_species.json', pokec)
    properties = ROOT / 'gradle.properties'
    roster = 'runtime_species=' + ','.join(row['slug'] for row in original)
    lines = [line for line in properties.read_text().splitlines() if not line.startswith('runtime_species=')]
    properties.write_text('\n'.join(lines + [roster]) + '\n')
    for locale, lang in locales.items():
        write(ASSETS / f'lang/{locale}.json', lang)
    write(ROOT / 'docs/port/cobblemon-1.8.4-audit.json', audit)
    for key in ('model', 'texture', 'animation'):
        print(key, dict(collections.Counter(row[key] for row in audit['original'])))
    print(f'Imported {len(eligible)} species. Missing visual assets: {", ".join(t["slug"] for t in missing.values())}')


if __name__ == '__main__':
    main()
