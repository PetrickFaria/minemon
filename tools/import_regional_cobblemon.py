#!/usr/bin/env python3
"""Append the requested regional species using inspected and licensed visual files."""
import argparse
import json
import shutil
from pathlib import Path

from import_cobblemon_184 import (
    ARCHIVE, ASSETS, DATA, LICENSE_SHA256, RELEASE, RESOURCES, ROOT, import_species, read, sha, write,
)
from johto_animations import make_animations

REGIONS = {'JOHTO': 2, 'HOENN': 3, 'SINNOH': 4, 'UNOVA': 5, 'KALOS': 6, 'PALDEA': 9}
PROFILES = {
    'FLOAT_CYCLE': set('castform baltoy claydol duskull dusclops dusknoir chingling rotom shuppet banette '
                       'shedinja misdreavus mismagius solosis duosion reuniclus litwick lampent chandelure '
                       'beldum metang metagross phantump jirachi celebi darkrai deoxys cresselia '
                       'uxie mesprit azelf miraidon'.split()),
    'AQUATIC_CYCLE': set('carvanha sharpedo wailmer wailord barboach whiscash feebas milotic '
                         'clamperl relicanth finneon lumineon basculin tirtouga kyogre'.split()),
    'WATER_VISITOR': set('mudkip marshtomp swampert lotad lombre ludicolo corphish crawdaunt '
                         'spheal sealeo walrein piplup prinplup empoleon carracosta suicune manaphy phione'.split()),
    'FLYER': set('beautifly dustox woobat swoobat rayquaza latias latios vespiquen yveltal tornadus thundurus landorus'.split()),
    'GROUND_FLIGHT': set('taillow swellow vibrava flygon tropius swablu altaria salamence '
                         'starly staravia staraptor combee gliscor giratina reshiram zekrom kyurem genesect '
                         'arceus koraidon'.split()),
    'GROUND': set('dialga palkia groudon keldeo entei raikou heatran shaymin cobalion terrakion zygarde'.split()),
}
NOCTURNAL = set('sableye duskull dusclops dusknoir shuppet banette spiritomb mismagius '
                'woobat swoobat zorua zoroark litwick lampent chandelure'.split())
BASE_FLYERS_CAN_LAND = {'taillow', 'swellow', 'yveltal', 'staraptor', 'staravia', 'starly', 'latias', 'latios'}
YVELTAL_SOURCE = "https://gitlab.com/cable-mc/cobblemon-assets/-/tree/06552f09f8382679a494bc0480e51eaf12aabd83/blockbench/pokemon/gen6/0717_yveltal"
PACKS = {
    'pokemans': ('https://modrinth.com/datapack/cobblemon-pokemans/version/YRMjzyUR', 'Pokemans by Tontra and contributors',
                 'CC BY-NC 4.0', 'cc-by-nc-4.0.txt', frozenset('giratina groudon keldeo kyogre kyurem landorus reshiram thundurus tornadus zekrom'.split())),
    'mysticmons': ('https://modrinth.com/datapack/mysticmons/version/n1gBFmIp', 'iMystxc', 'MIT', 'mit-mysticmons.txt',
                   frozenset(('dialga', 'palkia'))),
    'legendaryencounters': ('https://modrinth.com/datapack/legendary-encounters(cobblemon)/version/XKUiTYjA',
                           'Legendary Encounters by rjsonic and contributors', 'MIT', 'mit-legendary-encounters.txt',
                           frozenset(('jirachi', 'meloetta'))),
    'darkrai': ('https://github.com/0vergrown/Cobblemon-Darkrai/tree/ec4291d1596ff2a57bae02b72a7c85a663921d99',
                'Overgrown', 'CC0 1.0', 'cc0-darkrai.txt', frozenset(('darkrai',))),
    'legendsmyths': ('https://modrinth.com/datapack/legends-myths/version/gznkKXv0',
                    'Legends & Myths by Multifruit and contributors', 'CC BY-NC 4.0', 'cc-by-nc-4.0.txt',
                    frozenset(('deoxys', 'genesect'))),
    'cavscobblemons': ('https://modrinth.com/datapack/cavscobblemons/version/j9azip42',
                      'CavsCobbleMons by Xcavalier and contributors', 'CC BY-NC 4.0', 'cc-by-nc-4.0.txt',
                      frozenset(('cresselia', 'virizion'))),
    'pokecubemobs': ('https://github.com/Pokecube-Development/PokecubeMobs/tree/a656c3bda3025495ae96e3dce06b349026492df4',
                    'Thutmose and PokecubeMobs contributors', 'MIT', 'mit-pokecubemobs.txt',
                    frozenset(('raikou', 'entei', 'suicune', 'celebi', 'castform', 'uxie', 'mesprit', 'azelf',
                               'heatran', 'phione', 'manaphy', 'shaymin', 'arceus', 'cobalion', 'terrakion',
                               'zygarde', 'koraidon', 'miraidon'))),
}
PACK_DIMENSIONS = {
    'dialga': (1.0, 2.7, 3.6), 'palkia': (1.0, 2.4, 3.2), 'giratina': (0.72, 5.0, 7.0),
    'groudon': (0.76, 5.5, 6.0), 'kyogre': (0.63, 10.0, 2.1), 'keldeo': (1.0, 1.0, 1.5),
    'kyurem': (1.0, 2.6, 3.0), 'reshiram': (0.81, 3.5, 5.0), 'zekrom': (0.81, 4.0, 5.0),
    'jirachi': (1.0, 0.65, 0.70), 'meloetta': (1.0, 0.65, 1.05), 'darkrai': (1.0, 1.05, 1.90),
    'deoxys': (1.0, 0.9, 1.72), 'genesect': (1.0, 0.97, 1.58),
    'cresselia': (0.8, 1.3, 2.45), 'virizion': (0.8, 1.3, 2.4),
    **{slug: (1.1, 1.5, 2.5) for slug in ('landorus', 'thundurus', 'tornadus')},
}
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
    moving = metadata.get('behaviour', {}).get('moving', {})
    walk = moving.get('walk', {})
    if moving.get('fly', {}).get('canFly'):
        return 'FLYER' if walk.get('canWalk') is False else 'GROUND_FLIGHT'
    if moving.get('swim', {}).get('canBreatheUnderwater'):
        return 'AQUATIC_CYCLE' if walk.get('avoidsLand') or walk.get('canWalk') is False else 'WATER_VISITOR'
    return 'GROUND'


def texture_paths(source, available, key, paths, prefix=''):
    values = source.get('frames', []) if isinstance(source, dict) else [source]
    textures = [prefix + 'assets/' + value.replace(':', '/', 1) for value in values if isinstance(value, str)]
    if not textures or not all(texture in available for texture in textures):
        return
    paths[key] = textures[0]
    if len(textures) > 1:
        paths[key + '_sequence'] = dict(fps=source['fps'], loop=source.get('loop', True), frames=textures)


def candidate_files(entry, visuals):
    if entry['slug'] == 'yveltal':
        source = 'yveltal-cobblemon-source/'
        paths = {'model':source+'yveltal.geo.json','animation':source+'yveltal.animation.json',
                 'texture':source+'yveltal.png','shiny_texture':source+'yveltal_shiny.png',
                 'license':source+'LICENSE','species':entry['species']}
        if all(p and (visuals / p).is_file() for p in paths.values()) and sha(visuals / paths['license']) == LICENSE_SHA256:
            return paths

    return resolver_files(entry, visuals)


def resolver_files(entry, visuals, prefix=''):
    resource = entry['resources']
    if not entry['species'] or any(not resource.get(f) for f in ('models','animations','resolvers','textures')):
        return None
    slug = entry['slug']
    resolver = next((p for p in resource['resolvers'] if Path(p).name == f'0_{slug}_base.json'),
                    next((p for p in resource['resolvers'] if Path(p).name.startswith('0_')), None))
    if resolver is None:
        return None
    variants = read(visuals / resolver)['variations']
    base = next((variant for variant in variants if not variant.get('aspects') and variant.get('model') and variant.get('texture')), None)
    if base is None:
        return None
    model_name = base['model'].split(':', 1)[-1].rsplit('/', 1)[-1] + '.json'
    model = next((p for p in resource['models'] if Path(p).name == model_name), None)
    poser = base.get('poser', base['model']).split(':', 1)[-1].rsplit('/', 1)[-1].removesuffix('.geo')
    animation_names = {poser + '.animation.json', slug + '.animation.json', 'pokemans_' + poser + '.animation.json'}
    animation = next((p for p in resource['animations'] if Path(p).name in animation_names), None)
    if not model or not animation:
        return None
    paths = dict(model=model, animation=animation, resolver=resolver, species=entry['species'])
    texture_paths(base['texture'], resource['textures'], 'texture', paths, prefix)
    if 'texture' not in paths:
        return None
    shiny = next((v for v in variants if v.get('aspects') == ['shiny'] and v.get('texture')), None)
    if shiny:
        texture_paths(shiny['texture'], resource['textures'], 'shiny_texture', paths, prefix)
    license_path = next((p for p in resource['models'] if Path(p).name.lower() in ('license','license.txt')), None)
    if license_path:
        if sha(visuals / license_path) != LICENSE_SHA256:
            return None
        paths['license'] = license_path
    return paths


def pack_files(entry, visuals, packs):
    slug = entry['slug']
    for pack, members in packs.items():
        if slug not in members:
            continue
        if pack in ('pokemans', 'legendsmyths', 'cavscobblemons'):
            resources = {
                key: [f'{pack}/{p}' for p in members[slug] if p.endswith(suffix)]
                for key, suffix in [('models', '.geo.json'), ('animations', '.animation.json'),
                                    ('resolvers', 'base.json'), ('textures', '.png')]
            }
            paths = resolver_files(dict(entry, resources=resources), visuals, prefix=pack + '/')
        else:
            members_for_species = members[slug]
            if pack == 'pokecubemobs':
                files = {Path(member).name: member for member in members_for_species['files']}
            else:
                files = {Path(member).name: f'{pack}/{member}' for member in members_for_species}
            paths = dict(species=entry['species'], model=files.get(slug + '.geo.json'),
                         animation=files.get(slug + '.animation.json'), texture=files.get(slug + '.png'),
                         shiny_texture=files.get(slug + '_shiny.png'))
        if paths and all(paths.get(key) and (visuals / paths[key]).is_file()
                         for key in ('species','model','animation','texture')):
            return paths, pack
    return None, None


def import_deerling_forms(index, roster, visuals):
    definition = next((row for row in roster if row['slug'] == 'deerling'), None)
    if definition is None:
        return
    source = candidate_files(index['585'], visuals)
    if source is None:
        return
    available = index['585']['resources']['textures']
    variations = read(visuals / source['resolver'])['variations']
    forms = {}
    evidence = {}
    for season in ('summer', 'autumn', 'winter'):
        forms[season], evidence[season] = {}, {}
        for key, aspects in [('texture', [season]), ('shiny_texture', [season, 'shiny'])]:
            authored = next(v for v in variations if v['aspects'] == aspects)
            if authored.get('model') or authored.get('poser'):
                raise ValueError(f'Deerling {season} no longer uses the base rig')
            paths = {}
            texture_paths(authored['texture'], available, key, paths)
            src = paths[key]
            dest = str(Path(definition[key]).with_name(Path(src).name))
            shutil.copyfile(visuals / src, RESOURCES / dest)
            forms[season][key] = dest
            evidence[season][key] = dict(path=src, sha256=sha(visuals / src))
    definition['texture_forms'] = forms
    report = ROOT / 'docs/port/expansao-2.22/unova.json'
    audit = read(report)
    next(row for row in audit['added'] if row['slug'] == 'deerling')['texture_forms'] = evidence
    write(report, audit)


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('audit_dir', type=Path)
    cli.add_argument('--region', choices=REGIONS, action='append', required=True)
    cli.add_argument('--alternate-packs', action='store_true')
    args = cli.parse_args()
    visuals = args.audit_dir / 'visuals'
    index = read(args.audit_dir / 'index.json')
    packs = {}
    for pack, (_, _, _, _, licensed) in PACKS.items():
        manifest = args.audit_dir / f'{pack}-visual.json'
        if args.alternate_packs and manifest.is_file():
            packs[pack] = {slug: files for slug, files in read(manifest).items() if slug in licensed}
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
            pack = None
            if paths is None:
                paths, pack = pack_files(entry, visuals, packs)
            if paths is None:
                missing.append(dict(number=number,slug=slug,name=name,reason='no matching licensed base rig, texture, and animation'))
                continue
            metadata = metadata_by_slug[slug]
            kind = profile(slug,metadata)
            versioned_license = license_file if pack is None else f'assets/minemon/licenses/pokemon/regional/{PACKS[pack][3]}'
            if not (RESOURCES / versioned_license).is_file():
                raise ValueError(f'Missing attribution for {slug}: {versioned_license}')
            dimensions = None
            if pack == 'pokecubemobs':
                original = packs[pack][slug]
                dimensions = original['scale'], original['hitbox']
            elif pack:
                scale, width, height = PACK_DIMENSIONS[slug]
                dimensions = scale, dict(width=width, height=height)
            runtime, listing, pokedex, audit = import_species(
                number,entry,paths,visuals,by_slug.keys() | planned,behavior=kind,
                license_path=versioned_license,clip_prefix='minemon_regional',bound_only=True,
                dimensions=dimensions,visual_suffix='pokecube_mobs' if pack == 'pokecubemobs' else pack or 'cobblemon_1_8_4')
            if pack == 'pokecubemobs':
                runtime.pop('strip_bedrock_locators')
                audit['original_visual_member_sha256'] = original['source']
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
            if pack:
                audit['visual_source'], audit['attribution'], audit['license_scope'], _, _ = PACKS[pack]
            elif slug == 'yveltal':
                audit['visual_source'] = YVELTAL_SOURCE
            if not pack:
                audit['license_scope'] = f'CC BY-NC 3.0 artwork, gen{REGIONS[region]}'
            added.append(audit)
            for locale, texts in locales.items():
                texts[f'entity.minemon_gen1.{slug}'] = name
                texts[f'item.minemon_gen1.{slug}_spawn_egg'] = (
                    f'{name} Spawn Egg' if locale == 'en_us' else f'Ovo de invocação de {name}')
        if targets:
            report = ROOT / f'docs/port/expansao-2.22/{region.lower()}.json'
            total_added = {row['number']: row for row in read(report)['added']} if report.is_file() else {}
            total_added.update({row['number']: row for row in added})
            write(report,
                  {'region':region,'archive':ARCHIVE,'reference':RELEASE,
                   'source':f'https://gitlab.com/cable-mc/cobblemon-assets/-/tree/master/blockbench/pokemon/gen{REGIONS[region]}',
                   'added':[total_added[n] for n in sorted(total_added)],'missing':missing})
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
    if 'UNOVA' in args.region:
        import_deerling_forms(index, roster, visuals)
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
