#!/usr/bin/env python3
"""Append the requested regional species using inspected and licensed visual files."""
import argparse
import json
from pathlib import Path

from import_cobblemon_184 import (
    ARCHIVE, ASSETS, DATA, LICENSE_SHA256, RELEASE, RESOURCES, ROOT, import_species, read, sha, write,
)
from johto_animations import make_animations

REGIONS = {'JOHTO': 2, 'HOENN': 3, 'SINNOH': 4, 'UNOVA': 5, 'KALOS': 6, 'PALDEA': 9}
PROFILES = {
    'FLOAT_CYCLE': set('castform baltoy claydol duskull dusclops dusknoir chingling rotom shuppet banette '
                       'shedinja misdreavus mismagius solosis duosion reuniclus litwick lampent chandelure '
                       'beldum metang metagross snorunt phantump jirachi celebi'.split()) - {'snorunt'},
    'AQUATIC_CYCLE': set('carvanha sharpedo wailmer wailord barboach whiscash feebas milotic '
                         'clamperl relicanth finneon lumineon basculin tirtouga'.split()),
    'WATER_VISITOR': set('mudkip marshtomp swampert lotad lombre ludicolo corphish crawdaunt '
                         'spheal sealeo walrein piplup prinplup empoleon carracosta kyogre suicune'.split()) - {'kyogre'},
    'FLYER': set('beautifly dustox woobat swoobat rayquaza latias latios vespiquen yveltal'.split()),
    'GROUND_FLIGHT': set('taillow swellow vibrava flygon tropius swablu altaria salamence '
                         'starly staravia staraptor combee gliscor'.split()),
}
NOCTURNAL = set('sableye duskull dusclops dusknoir shuppet banette spiritomb mismagius '
                'woobat swoobat zorua zoroark litwick lampent chandelure'.split())
BASE_FLYERS_CAN_LAND = {'taillow', 'swellow', 'yveltal', 'staraptor', 'staravia', 'starly', 'latias', 'latios'}
PRE_EVOLUTION_OVERRIDES = {
    'sylveon': 'eevee',
    'glaceon': 'eevee',
    'leafeon': 'eevee',
    'mismagius': 'misdreavus',
    'gallade': 'kirlia',
    'bronzong': 'bronzor',
}


def profile(slug, metadata):
    for mode, members in PROFILES.items():
        if slug in members:
            return mode
    if slug == 'kyogre':
        return 'AQUATIC_CYCLE'
    moving = metadata.get('behaviour', {}).get('moving', {})
    walk = moving.get('walk', {})
    if moving.get('fly', {}).get('canFly'):
        return 'FLYER' if walk.get('canWalk') is False else 'GROUND_FLIGHT'
    if moving.get('swim', {}).get('canBreatheUnderwater'):
        return 'AQUATIC_CYCLE' if walk.get('avoidsLand') or walk.get('canWalk') is False else 'WATER_VISITOR'
    return 'GROUND'


def candidate_files(entry, visuals):
    resource = entry['resources']
    if not entry['species'] or any(not resource.get(f) for f in ('models','animations','resolvers','textures')):
        return None
    resolver = next((p for p in resource['resolvers'] if Path(p).name.startswith('0_')), None)
    if resolver is None:
        return None
    variants = read(visuals / resolver)['variations']
    base = next((variant for variant in variants if not variant.get('aspects') and variant.get('model') and variant.get('texture')), None)
    if base is None:
        return None
    model_name = base['model'].split(':', 1)[-1].rsplit('/', 1)[-1] + '.json'
    model = next((p for p in resource['models'] if Path(p).name == model_name), None)
    texture = 'assets/' + base['texture'].replace(':', '/', 1)
    poser = base.get('poser', base['model']).split(':', 1)[-1].rsplit('/', 1)[-1].removesuffix('.geo')
    animation = next((p for p in resource['animations'] if Path(p).name == poser + '.animation.json'),
                     next((p for p in resource['animations'] if Path(p).name == entry['slug'] + '.animation.json'), None))
    if not model or not animation or texture not in resource['textures']:
        return None
    paths = dict(model=model, animation=animation, texture=texture, resolver=resolver, species=entry['species'])
    shiny = next((v for v in variants if v.get('aspects') == ['shiny'] and v.get('texture')), None)
    if shiny:
        path = 'assets/' + shiny['texture'].replace(':', '/', 1)
        if path in resource['textures']:
            paths['shiny_texture'] = path
    license_path = next((p for p in resource['models'] if Path(p).name.lower() in ('license','license.txt')), None)
    if license_path:
        if sha(visuals / license_path) != LICENSE_SHA256:
            return None
        paths['license'] = license_path
    return paths


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('audit_dir', type=Path)
    cli.add_argument('--region', choices=REGIONS, action='append', required=True)
    args = cli.parse_args()
    visuals = args.audit_dir / 'visuals'
    index = read(args.audit_dir / 'index.json')
    roster = read(DATA / 'runtime_species.json')
    pokec = read(DATA / 'pokec_species.json')
    dex = read(DATA / 'pokedex.json')
    locales = {locale:read(ASSETS / f'lang/{locale}.json') for locale in ('en_us','pt_br')}
    seen = {d['nationalPokedexNumber'] for d in roster}
    license_file = 'assets/minemon/licenses/pokemon/johto/cobblemon-assets-cc-by-nc-3.0.txt'
    if sha(RESOURCES / license_file) != LICENSE_SHA256:
        raise ValueError('Unexpected packaged Cobblemon artwork license')
    by_slug = {entry['slug']:entry for entry in pokec}
    planned = {t['slug'] for n,t in index.items() if t['region'] in args.region and int(n) not in seen}
    metadata_by_slug = {}
    for n, entry in index.items():
        if entry['species'] and (visuals / entry['species']).is_file():
            metadata_by_slug[entry['slug']] = read(visuals / entry['species'])
    for region in args.region:
        targets = {int(n):entry for n,entry in index.items() if entry['region'] == region and int(n) not in seen}
        added, missing = [], []
        for number, entry in sorted(targets.items()):
            slug, name = entry['slug'], entry['name']
            paths = candidate_files(entry, visuals)
            if paths is None:
                missing.append(dict(number=number,slug=slug,name=name,reason='no matching licensed base rig, texture, and animation'))
                continue
            metadata = metadata_by_slug[slug]
            kind = profile(slug,metadata)
            runtime, listing, pokedex, audit = import_species(
                number,entry,paths,visuals,by_slug.keys() | planned,behavior=kind,
                license_path=license_file,clip_prefix='minemon_regional',bound_only=True)
            if kind in ('GROUND_FLIGHT','FLYER') and (kind == 'GROUND_FLIGHT' or slug in BASE_FLYERS_CAN_LAND):
                runtime['landForNightRest'] = True
            if slug in NOCTURNAL:
                runtime['nocturnal'] = True
            labels = metadata.get('labels', [])
            if 'mythical' in labels:
                listing['rarity'] = 'mythic'
            elif 'legendary' in labels or 'restricted' in labels:
                listing['rarity'] = 'legendary'
            elif 'starter' in labels:
                listing['rarity'] = 'uncommon'
            if slug in PRE_EVOLUTION_OVERRIDES:
                listing['evolvesFrom'] = PRE_EVOLUTION_OVERRIDES[slug]
            roster.append(runtime)
            pokec.append(listing)
            by_slug[slug] = listing
            dex.append(pokedex)
            audit['region'] = region
            audit['license_scope'] = f'CC BY-NC 3.0 artwork, gen{REGIONS[region]}'
            added.append(audit)
            for locale, texts in locales.items():
                texts[f'entity.minemon_gen1.{slug}'] = name
                texts[f'item.minemon_gen1.{slug}_spawn_egg'] = (
                    f'{name} Spawn Egg' if locale == 'en_us' else f'Ovo de invocação de {name}')
        if targets:
            write(ROOT / f'docs/port/expansao-2.22/{region.lower()}.json',
                  {'region':region,'archive':ARCHIVE,'reference':RELEASE,
                   'source':f'https://gitlab.com/cable-mc/cobblemon-assets/-/tree/master/blockbench/pokemon/gen{REGIONS[region]}',
                   'added':added,'missing':missing})
            print(f'{region}: {len(added)} imported, {len(missing)} pending')
    # Source records can mention species outside this selection. Leave those
    # edges disabled, and repair them once their parents enter a later batch.
    for slug, entry in by_slug.items():
        parent = PRE_EVOLUTION_OVERRIDES.get(slug,metadata_by_slug.get(slug,{}).get('preEvolution'))
        if parent in by_slug and entry['evolvesFrom'] is None:
            entry['evolvesFrom'] = parent
        if entry['evolvesFrom'] not in by_slug:
            entry['evolvesFrom'] = None

    roster.sort(key=lambda entry:entry['nationalPokedexNumber'])
    dex.sort(key=lambda entry:entry['nationalPokedexNumber'])
    pokec.sort(key=lambda entry:entry['number'])
    for name, value in [('runtime_species',roster),('pokedex',dex),('pokec_species',pokec)]:
        write(DATA / (name + '.json'),value)
    for locale, texts in locales.items():
        write(ASSETS / f'lang/{locale}.json',texts)
    config = ROOT / 'gradle.properties'
    lines = [line for line in config.read_text().splitlines() if not line.startswith('runtime_species=')]
    config.write_text('\n'.join(lines + ['runtime_species=' + ','.join(row['slug'] for row in roster)]) + '\n')
    print(f'{len(roster)} registered species')


if __name__ == '__main__':
    main()
