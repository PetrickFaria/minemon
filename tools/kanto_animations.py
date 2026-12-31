"""Supplement missing Kanto state bindings without rewriting the approved clips."""
import copy

from johto_animations import faster, frames, joint_tracks, pose_at_start, pulse


# Use attack joints already present on the species' approved skeletons.
STRIKE_JOINTS = {
    'electrode': ('body',), 'exeggcute': ('egg_1', 'egg_2'),
    'exeggutor': ('neck', 'head'), 'cubone': ('arm_right', 'forearm_right'),
    'marowak': ('arm_right', 'forearm_right'), 'hitmonlee': ('leg_right', 'right_upper_leg'),
    'hitmonchan': ('arm_right', 'right_upper_arm'), 'lickitung': ('tongue', 'head'),
    'tangela': ('vine1', 'vine2'), 'kangaskhan': ('arm_right', 'head'),
    'starmie': ('star',), 'pinsir': ('pincer_left', 'pincer_right'),
    'mrmime': ('arm_right', 'right_upper_arm'), 'jynx': ('arm_right', 'head'),
    'electabuzz': ('arm_right', 'torso'), 'magmar': ('neck', 'head'),
    'scyther': ('right_upper_arm', 'left_upper_arm'), 'ditto': ('body',),
    'gyarados': ('neck', 'head', 'jaw'), 'lapras': ('neck', 'head'),
    'snorlax': ('arm_right', 'torso'), 'mewtwo': ('arm_right', 'arm_left'),
    'mew': ('tail', 'tail1'),
}


def supplemental_bindings(definition, profile, animation):
    clips = definition['clips']
    slug = definition['slug']
    extra = {}

    def add(key):
        extra[key] = f'animation.{slug}.minemon_kanto_{key}'

    if 'physical_attack' not in clips and 'attack' not in clips:
        add('physical_attack')
    if 'recoil' not in clips:
        add('recoil')
    ground = profile in ('GROUND', 'WATER_VISITOR', 'GROUND_FLIGHT', 'GROUND_FLOAT_CYCLE')
    compatible_run = slug in ('eevee', 'jolteon', 'flareon', 'vaporeon', 'meowth', 'persian')
    if ground and not compatible_run and 'ground_run' not in clips and not definition.get('movement_fallback'):
        if definition['walk'] != definition['idle'] and definition['walk'] in animation:
            add('ground_run')
    # Fixed-height sleepers keep the approved meditation/hover presentation.
    if slug not in ('abra', 'metapod', 'kakuna', 'geodude', 'porygon', 'alakazam'):
        if profile in ('FLYER', 'GROUND_FLIGHT', 'FLOAT_CYCLE', 'GROUND_FLOAT_CYCLE'):
            if 'air_idle' not in clips and slug != 'haunter':
                add('air_idle')
            if 'air_fly' not in clips and slug != 'haunter':
                add('air_fly')
            if 'air_fast' not in clips:
                add('air_fast')
    if profile.startswith('AQUATIC') or profile == 'WATER_VISITOR':
        if any(key in clips for key in ('water_swim', 'surface_water_swim', 'surfacewater_swim', 'water_surface_swim')):
            add('water_fast')
    return extra


def prepare_kanto_animations(data, geometry, definition):
    extra = definition.get('supplementalClips', {})
    if not extra:
        return
    animations = data['animations']
    slug = definition['slug']
    bones = {b['name']: b for g in geometry['minecraft:geometry'] for b in g['bones']}
    root = next((name for name in ('body', 'torso', 'torso2', 'head') if name in bones), next(iter(bones)))

    def get(*names):
        for name in names:
            if animations.get(name, {}).get('bones'):
                return copy.deepcopy(animations[name])
        return None

    def clip(*keys):
        return get(*(extra.get(key) or definition['clips'].get(key) for key in keys))

    def put(key, track):
        for event in ('sound_effects', 'particle_effects', 'timeline'):
            track.pop(event, None)
        animations[extra[key]] = track

    idle = get(definition['idle']) or {'bones': {}}
    if 'physical_attack' in extra:
        native = next((track for name, track in animations.items()
                       if name.rsplit('.', 1)[-1] in ('physical', 'special', 'attack')
                       and track.get('bones') and set(track['bones']) <= set(bones)), None)
        if native:
            # Match the existing combat event's 12-tick animation window.
            from johto_animations import duration
            attack = faster(native, duration(native) / 0.60)
        else:
            attack = pose_at_start(idle)
            names = [name for name in STRIKE_JOINTS.get(slug, ()) if name in bones]
            if not names:
                names = [next((name for name in ('jaw', 'neck', 'head', 'torso', 'body') if name in bones), root)]
            for i, name in enumerate(names):
                joint_tracks(attack, name)['rotation'] = frames(0.6, [(0,0,0), (-15,0,0), (19-i*3,0,0), (0,0,0)])
            # Staying inside the approved swimming pose is especially important for Gyarados.
            if slug != 'gyarados':
                joint_tracks(attack, root)['position'] = frames(0.6, [(0,0,0), (0,0,-0.8), (0,0,1.8), (0,0,0)])
        attack.update(loop=False, animation_length=0.6)
        put('physical_attack', attack)
    if 'recoil' in extra:
        hurt = pose_at_start(idle)
        hurt.update(loop=False, animation_length=0.35)
        joint_tracks(hurt, root)['position'] = frames(0.35, [(0,0,0), (0,0.5,-1.2), (0,0,0)])
        put('recoil', hurt)

    if 'ground_run' in extra:
        run = faster(clip('ground_walk') or get(definition['walk']), 1.47)
        span = run['animation_length']
        if 'position' not in joint_tracks(run, root):
            joint_tracks(run, root)['position'] = pulse(span, 1, 0.45)
        put('ground_run', run)
    if 'air_idle' in extra:
        hover = pose_at_start(idle)
        hover.update(loop=True, animation_length=1.65)
        if slug != 'mew':
            joint_tracks(hover, root)['position'] = pulse(1.65, 1, 0.65)
        put('air_idle', hover)
    if 'air_fly' in extra:
        if slug == 'mew':
            # The native ground_walk identifier is the airborne forward pose
            # from Mew's source poser, including its authored arms and tail.
            fly = get(definition['walk'])
        else:
            fly = faster(clip('air_idle') or idle, 1.2)
            joint_tracks(fly, root)['rotation'] = pulse(fly['animation_length'], 0, 7)
        put('air_fly', fly)
    if 'air_fast' in extra:
        flight = clip('air_fly', 'air_idle')
        if slug == 'haunter':
            flight = get('animation.haunter.minemon_air_fly') or flight
        fast = faster(flight or idle, 1.42)
        outer = next(iter(bones))
        joint_tracks(fast, outer)['rotation'] = pulse(fast['animation_length'], 2, 5)
        put('air_fast', fast)
    if 'water_fast' in extra:
        swim = clip('water_swim', 'surface_water_swim', 'surfacewater_swim', 'water_surface_swim')
        put('water_fast', faster(swim or idle, 1.45))
