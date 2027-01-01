#!/usr/bin/env python3
"""Convert the selected MIT-licensed PokecubeMobs assets into Minemon mesh rigs."""
import argparse
from collections import defaultdict
import json
import math
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from PIL import Image

from import_cobblemon_184 import sha, write
from johto_animations import make_animations, pulse

REVISION = 'a656c3bda3025495ae96e3dce06b349026492df4'
LICENSE_SHA256 = '9055875ccfa30fb0ef12e5edabef46e20398c4f512e343879fa868f3fdaabb0a'
SLUGS = ('raikou', 'entei', 'suicune', 'celebi', 'castform', 'uxie', 'mesprit', 'azelf', 'heatran',
         'phione', 'manaphy', 'shaymin', 'arceus', 'cobalion', 'terrakion', 'zygarde', 'koraidon', 'miraidon')
FORMS = {'shaymin': 'shaymin-land', 'zygarde': 'zygarde-50'}
ALTERNATE_FORMS = {'shaymin-sky': 'GROUND_FLIGHT', 'zygarde-10': 'GROUND', 'zygarde-complete': 'GROUND'}
MODEL_DIR = Path('pokecube_mobs/assets/pokecube_mobs/models/entity/pokemob')
TEXTURE_DIR = Path('pokecube_mobs/assets/pokecube_mobs/textures/entity/pokemob')
DATA_DIR = Path('pokecube_mobs/data/pokecube_mobs/database/pokemobs/pokedex_entries')
IDENTITY = ((1, 0, 0), (0, 1, 0), (0, 0, 1))
ZERO = (0, 0, 0)
ONE = (1, 1, 1)
PHASES = {'idle': 'ground_idle', 'walking': 'ground_walk', 'floating': 'air_idle',
          'flying': 'air_fly', 'swimming': 'water_swim', 'sitting': 'sleep'}
FLYING = {'celebi', 'castform', 'uxie', 'mesprit', 'azelf', 'miraidon'}
WATER = {'phione', 'manaphy', 'suicune'}
LEG_FIELDS = ('leftFront', 'rightFront', 'leftHind', 'rightHind', 'left', 'right',
              'leftLeg', 'rightLeg', 'left_leg', 'right_leg')
GEAR = {'zygarde': ('tail', 'tail1', 'tail2', 'tail3', 'tail4')}


def numbers(text):
    return tuple(float(c) for c in re.split(r'[\s,]+', text.strip(' ,')) if c)


def groups(text, stride, cast=float):
    values = tuple(map(cast, text.split()))
    if len(values) % stride:
        raise ValueError('Invalid X3D array width')
    return [values[i:i+stride] for i in range(0, len(values), stride)]


def vector(value, default=ZERO):
    if not value:
        return default
    result = numbers(value)
    if len(result) == 1:
        return result * 3
    if len(result) != 3:
        raise ValueError(value)
    return result


def add(a, b):
    return tuple(x+y for x, y in zip(a, b))


def transform(matrix, point):
    return tuple(sum(v*x for v, x in zip(row, point)) for row in matrix)


def matrix_product(a, b):
    return tuple(tuple(sum(i*j for i, j in zip(row, col)) for col in zip(*b)) for row in a)


def transform_node(node, parent_matrix, parent_origin):
    x, y, z, angle = numbers(node.get('rotation', '0 0 1 0'))
    c, s = math.cos(angle), math.sin(angle)
    t = 1-c
    rotation = ((c+x*x*t, x*y*t-z*s, x*z*t+y*s),
                (y*x*t+z*s, c+y*y*t, y*z*t-x*s),
                (z*x*t-y*s, z*y*t+x*s, c+z*z*t))
    scale = vector(node.get('scale'), ONE)
    local = tuple(tuple(value*factor for value, factor in zip(row, scale)) for row in rotation)
    translation = vector(node.get('translation'))
    return matrix_product(parent_matrix, local), add(parent_origin, transform(parent_matrix, translation))


def normal_name(name):
    return re.sub('[^a-z0-9_]', '_', name.lower())


def parse_model(path):
    bones = {}
    surfaces = defaultdict(list)

    def visit(node, matrix, origin, parent=None):
        matrix, origin = transform_node(node, matrix, origin)
        label = node.attrib['DEF']
        if not label.endswith('_ifs_TRANSFORM'):
            helper = node.find(f"./Transform[@DEF='{label.removesuffix('_TRANSFORM')}_ifs_TRANSFORM']")
            group = helper.find('Group') if helper is not None else None
            plain = label.removesuffix('_TRANSFORM')
            name = normal_name(group.attrib['DEF'].removeprefix('group_ME_') if group is not None
                               and 'DEF' in group.attrib else plain)
            if name in bones:
                raise ValueError(f'{path.name} has duplicate bone {name}')
            bones[name] = (origin, parent)
            parent = name

        for shape in node.findall('Group/Shape'):
            surface = shape.find('IndexedTriangleSet')
            material = shape.find('Appearance/Material')
            texture_key = (normal_name((material.get('DEF') or material.get('USE')).removeprefix('MA_'))
                           if material is not None else 'base')
            points = groups(surface.find('Coordinate').attrib['point'], 3)
            uv = surface.find('TextureCoordinate')
            uv = groups(uv.attrib['point'], 2) if uv is not None else [(0.5, 0.5)]*len(points)
            faces = groups(surface.attrib['index'], 3, int)
            if len(points) != len(uv) or max(max(f) for f in faces) >= len(points):
                raise ValueError(f'{path.name} has an inconsistent surface on {parent}')
            points = [add(origin, transform(matrix, vertex)) for vertex in points]
            surfaces[parent].append((points, uv, faces, texture_key))

        for child in node.findall('Transform'):
            visit(child, matrix, origin, parent)

    for branch in ET.parse(path).findall('./Scene/Transform'):
        visit(branch, IDENTITY, ZERO)
    if not surfaces:
        raise ValueError(f'{path.name} has no indexed triangles')
    return bones, surfaces


def texture_atlas(source, output, texture_names, alias):
    maps = {}
    assets = set()
    for shiny in (False, True):
        start = 0
        placements = {}
        images = {}
        for label, name in sorted(texture_names.items()):
            ordinary = source / (name + '.png')
            special = source / (name + '_s.png')
            if not ordinary.is_file():
                raise ValueError(f'Missing texture {ordinary.name}')
            path = special if shiny and special.is_file() else ordinary
            image = Image.open(path).convert('RGBA')
            assets.add(path)
            if shiny:
                image = image.resize(maps[label][1].size, Image.Resampling.NEAREST)
            images[label] = image
            placements[label] = (start, image)
            start += image.height
        atlas = Image.new('RGBA', (max(i.width for i in images.values()), start))
        for top, image in placements.values():
            atlas.paste(image, (0, top))
        if not shiny:
            maps = placements
        atlas.save(output / (alias + ('_shiny.png' if shiny else '.png')), optimize=True)
    return atlas.size, maps, assets


def pack_mesh(slug, bones, surfaces, atlas_size, placements, texture_names):
    def axis(point):
        x, y, z = point
        return (x, z, -y)

    floor = min(axis(point)[1] for parts in surfaces.values() for data in parts for point in data[0])

    def world(point):
        x, y, z = axis(point)
        return (x, y-floor, z)

    width, height = atlas_size
    skeleton = []
    meshes = {}
    for name, (position, parent) in bones.items():
        x, y, z = world(position)
        bone = {'name': name, 'pivot': [round(n*16, 5) for n in (-x, y, z)]}
        if parent is not None:
            bone['parent'] = parent
        skeleton.append(bone)
        if name not in surfaces:
            continue
        vertices = []
        triangles = []
        for points, uv, faces, texture_key in surfaces[name]:
            label = texture_key if texture_key in texture_names else 'base'
            top, image = placements[label]
            offset = len(vertices)//5
            for point, (u, v) in zip(points, uv):
                xyz = world(point)
                u = max(0.5, min(image.width-0.5, u*image.width)) / width
                v = (top + max(0.5, min(image.height-0.5, (1-v)*image.height))) / height
                vertices.extend(round(n, 6) for n in (*xyz, u, v))
            triangles.extend(i+offset for face in faces for i in face)
        meshes[name] = {'vertices': vertices, 'triangles': triangles}
    return {'format_version': '1.12.0', 'minecraft:geometry': [
        {'description': {'identifier': 'geometry.'+slug, 'texture_width': width, 'texture_height': height},
         'bones': skeleton}], 'minemon_mesh': meshes}


def clip_channels(part, length):
    data = {}
    segments = sorted(part.findall('component'), key=lambda c: float(c.attrib['startKey']))
    for target, attribute, default, signs in (
            ('rotation', 'rot', ZERO, (-1, -1, 1)),
            ('position', 'pos', ZERO, (1, 1, 1)),
            ('scale', 'scale', ONE, (1, 1, 1))):
        frames = {}
        cumulative = default
        for segment in segments:
            start = float(segment.attrib['startKey'])
            end = start + float(segment.attrib['length'])
            attrs = segment.attrib
            hide = target == 'scale' and attrs.get('hidden') == 'true'
            if attribute+'Change' not in attrs and attribute+'Offset' not in attrs and not hide:
                continue
            offset = vector(attrs.get(attribute+'Offset'), default)
            origin = offset if target == 'scale' else add(cumulative, offset)
            if hide:
                origin = (0.00001,)*3
            ending = add(origin, vector(attrs.get(attribute+'Change')))
            for time, coordinates in ((start, origin),(end, ending)):
                frames[round(time/20, 5)] = [round(value*direction, 5) for value,direction in zip(coordinates,signs)]
            cumulative = ending

        if frames:
            frames.setdefault(0., next(iter(frames.values())))
            frames.setdefault(length, next(reversed(frames.values())))
            data[target] = {str(time): v for time,v in sorted(frames.items())}
    return data


def bind_animations(slug, skeleton, controls):
    phases = controls.findall('phase')
    result = {}
    root = 'body' if 'body' in skeleton else next(iter(skeleton))

    def add_clip(name, length, tracks):
        if tracks:
            result[name] = {'animation_length': length, 'loop': True, 'bones': tracks}

    for phase in phases:
        name = PHASES.get(phase.get('type'))
        parts = phase.findall('part')
        if not name or not parts:
            continue
        length = max((float(t.get('startKey'))+float(t.get('length'))
                      for part in parts for t in part.findall('component')), default=1)/20
        tracks = {}
        for part in parts:
            bone = normal_name(part.attrib['name'])
            channels = clip_channels(part, length)
            if bone in skeleton and channels:
                tracks[bone] = channels
        add_clip(name, max(length, 0.05), tracks)

    # Pokecube combines named tracks with procedural leg and fin phases.
    walk = result.get('ground_walk', {'animation_length': 1, 'loop': True, 'bones': {}})
    joints = walk['bones']
    for phase in phases:
        kind = phase.get('name', '')
        if kind not in ('quadWalk', 'biWalk', 'snakeWalk'):
            continue
        if kind == 'snakeWalk':
            parts = phase.get('parts', '').split(':')
            axis = int(phase.get('axis1', '1'))
        else:
            parts = [phase.get(key) for key in LEG_FIELDS if phase.get(key)]
            axis = 0
        magnitude = float(phase.get('angle', '16'))
        for i, chain in enumerate(parts):
            for depth, name in enumerate(chain.split(':')):
                name = normal_name(name)
                if name in skeleton:
                    shift = i*.10 if kind == 'snakeWalk' else (i//2+i%2)*.5 + depth*.125
                    joints.setdefault(name, {}).setdefault('rotation',
                        pulse(walk['animation_length'], axis, magnitude/(1+depth), shift))
    if slug in GEAR:
        for i, joint in enumerate(GEAR[slug]):
            if joint in skeleton:
                joints.setdefault(joint, {})['rotation'] = pulse(1.2, 1, 10, i*.12)
        joints.setdefault(root, {})['position'] = pulse(1.2, 1, 0.5)
        walk['animation_length'] = 1.2
    if joints:
        result['ground_walk'] = walk

    if slug in FLYING and 'air_fly' not in result:
        # Retain the pose of the hovering rig and articulate available fins or tail.
        idle = result.get('air_idle', result.get('ground_idle'))
        tracks = json.loads(json.dumps(idle['bones'])) if idle else {}
        tracks.setdefault(root, {})['rotation'] = pulse(1.35, 0, 7)
        tracks.setdefault(root, {})['position'] = pulse(1.35, 1, 1.2)
        for i, name in enumerate(bone for bone in skeleton if re.fullmatch(r'(wing|fin|tail)[12]?', bone)):
            tracks.setdefault(name, {})['rotation'] = pulse(1.35, 2, 11, i*.2)
        add_clip('air_fly', 1.35, tracks)

    if slug in WATER and 'water_swim' not in result:
        tracks = {root: {'rotation': pulse(1.15, 1, 9), 'position': pulse(1.15, 1, .9)}}
        for i, joint in enumerate(name for name in skeleton if re.fullmatch(r'(leg|arm|tail)[12]?', name)):
            tracks[joint] = {'rotation': pulse(1.15, 0, 24, i*.23)}
        add_clip('water_swim', 1.15, tracks)
    return {'format_version': '1.8.0',
            'animations': {f'animation.{slug}.{name}': clip for name,clip in result.items()}}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path, help=f'Asset checkout of PokecubeMobs {REVISION}')
    parser.add_argument('audit_dir', type=Path, help='Regional importer staging directory')
    parser.add_argument('--only', choices=SLUGS + tuple(ALTERNATE_FORMS), nargs='+', default=SLUGS)
    args = parser.parse_args()
    source = args.source
    license_file = source / 'LICENSE'
    if sha(license_file) != LICENSE_SHA256:
        raise ValueError('Unexpected PokecubeMobs copyright notice')
    index_file = args.audit_dir/'pokecubemobs-visual.json'
    selected = json.loads(index_file.read_text()) if index_file.exists() else {}
    for slug in args.only:
        alias = FORMS.get(slug, slug)
        model = source/MODEL_DIR/(alias+'.x3d')
        config = source/MODEL_DIR/(alias+'.xml')
        stats = source/DATA_DIR/(alias+'.json')
        definition = ET.parse(config).find('model')
        bones, surfaces = parse_model(model)
        materials = definition.find('customTex')
        texture_names = {'base': materials.get('default', alias) if materials is not None else alias}
        if materials is not None:
            texture_names.update({normal_name(part.attrib['name']): part.attrib['tex']
                                  for part in materials.findall('part')})
        if slug == 'arceus':
            # The separate glow mask is absent in the source checkout. Use the
            # normal-type body palette for the same authored UVs.
            texture_names['glow'] = texture_names['base']
        output = args.audit_dir/'visuals'/'pokecubemobs'/slug
        output.mkdir(parents=True, exist_ok=True)
        size, maps, texture_sources = texture_atlas(source/TEXTURE_DIR, output, texture_names, slug)
        geometry = pack_mesh(slug, bones, surfaces, size, maps, texture_names)
        path = output/(slug+'.geo.json')
        path.write_text(json.dumps(geometry, separators=(',', ':'))+'\n')
        animation = bind_animations(slug, bones, definition)
        if slug in ALTERNATE_FORMS:
            clips, provenance, ticks = make_animations(slug, geometry, animation, ALTERNATE_FORMS[slug], 'minemon_regional')
        write(output/(slug+'.animation.json'), animation)

        authored = [model, config, stats, license_file, *sorted(texture_sources)]
        global_pose = definition.find("./phase[@name='global']")
        scale = vector(global_pose.get('scale') if global_pose is not None else None, ONE)[0]
        dimensions = json.loads(stats.read_text())['size']
        selected[slug] = {
            'files': [str(p.relative_to(output.parents[1])) for p in sorted(output.iterdir())],
            'source': {str(p.relative_to(source)): sha(p) for p in authored},
            'scale': scale,
            'hitbox': {'width': dimensions.get('width', max(.45, dimensions['height']*.63)),
                       'height': dimensions['height'], 'fixed': True}
        }
        if slug in ALTERNATE_FORMS:
            selected[slug].update(clips=clips, animation_provenance=provenance, attackTicks=ticks)
        print(f'{slug}: {len(bones)} joints, {sum(len(part["triangles"])//3 for part in geometry["minemon_mesh"].values())} triangles, {size[0]}x{size[1]} texture')
    write(index_file, selected)


if __name__ == '__main__':
    main()
