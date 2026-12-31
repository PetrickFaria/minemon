"""Adapt licensed Cobblemon rig tracks for the Minemon animation controller."""
import copy
import math
import re

GROUND_FLIGHT = set('hoothoot noctowl ledyba ledian murkrow gligar scizor heracross delibird skarmory lugia hooh'.split())
FLYERS = {'crobat', 'yanma'}
FLOATERS = {'misdreavus', 'celebi'}
SWIMMERS = set('chinchou lanturn remoraid mantine kingdra'.split())
VISITORS = set('totodile croconaw feraligatr marill azumarill wooper quagsire slowking corsola suicune'.split())

# The open feather and membrane rigs use different axes and bind poses.
FLIGHT_JOINTS = {
    'yanma': (('wing_right1', 'wing_right2', 'wing_left1', 'wing_left2'), 2, 33),
    'gligar': (('left_upper_arm', 'right_upper_arm', 'left_flying_membrane', 'right_flying_membrane'), 2, 20),
    'delibird': (('arm_left', 'arm_right'), 2, 29),
    'celebi': (('wing_left', 'wing_right'), 2, 25),
}
ATTACK_JOINTS = {
    'chikorita': ('head', 'leaf'), 'bayleef': ('head', 'leaf'), 'meganium': ('neck', 'head'),
    'aipom': ('tail_1', 'tail_hand'), 'sneasel': ('arm_right', 'arm_left'),
    'steelix': ('segment', 'head'), 'slugma': ('torso_front', 'neck'), 'magcargo': ('torso_front', 'neck'),
    'scizor': ('left_upper_arm', 'right_upper_arm'), 'heracross': ('neck', 'head'),
    'remoraid': ('torso_back', 'head'), 'kingdra': ('dorsal_fin', 'neck'),
    'lugia': ('neck', 'head'), 'hooh': ('neck', 'head'), 'pupitar': ('body_lower',),
}
ALIASES = {
    'sentret': ('tail_rot', 'torso'), 'hoothoot': ('leg_left',),
    'slugma': ('torso_back', 'torso_front'), 'magcargo': ('torso_back', 'torso_front'),
    'pupitar': ('body_lower',), 'sunkern': ('head',), 'pineco': ('torso',),
    'steelix': ('segment', 'segment2', 'segment3', 'segment4'),
}


def profile(slug):
    for kind, group in [('GROUND_FLIGHT', GROUND_FLIGHT), ('FLYER', FLYERS),
                        ('FLOAT_CYCLE', FLOATERS), ('AQUATIC_CYCLE', SWIMMERS),
                        ('WATER_VISITOR', VISITORS)]:
        if slug in group:
            return kind
    return 'GROUND'


def duration(clip):
    latest = max((float(t) for b in clip.get('bones', {}).values()
                  for channel in b.values() if isinstance(channel, dict)
                  for t in channel if re.fullmatch(r'[0-9]+(?:\.[0-9]+)?', t)), default=0)
    return float(clip.get('animation_length') or max(latest, 1.0))


def faster(clip, factor):
    result = copy.deepcopy(clip)
    result['animation_length'] = round(duration(clip) / factor, 5)

    def retime(value):
        if isinstance(value, str):
            return re.sub(r'\b(?:q|query)\.anim_time\b', f'(query.anim_time*{factor})', value)
        if isinstance(value, list):
            return [retime(item) for item in value]
        if isinstance(value, dict):
            return {str(round(float(k)/factor, 5)) if re.fullmatch(r'[0-9]+(?:\.[0-9]+)?', k) else k:
                    retime(v) for k, v in value.items()}
        return value

    result['bones'] = retime(result['bones'])
    result['loop'] = True
    return result


def leg_joints(bones):
    candidates = {name for name in bones if ('leg' in name or 'foot' in name)
                  and not name.startswith('locator_') and ('left' in name or 'right' in name)}
    return [name for name in bones if name in candidates and
            not any(parent in candidates for parent in ancestors(name, bones))]


def ancestors(name, bones):
    while (name := bones[name].get('parent')) in bones:
        yield name


def frames(length, vectors):
    return {str(round(length*i/(len(vectors)-1), 5)): list(v) for i, v in enumerate(vectors)}


def pulse(length, axis, magnitude, phase=0):
    vectors = []
    for i in range(9):
        vector = [0, 0, 0]
        vector[axis] = round(magnitude*math.sin(math.tau*(i/8 + phase)), 3)
        vectors.append(vector)
    return frames(length, vectors)


def joint_tracks(clip, name):
    return clip['bones'].setdefault(name, {})


def pose_at_start(clip):
    pose = copy.deepcopy(clip)
    for channels in pose.get('bones', {}).values():
        for name, value in channels.items():
            if not isinstance(value, dict) or not value:
                continue
            first = next(iter(value.values()))
            channels[name] = first.get('post', first.get('pre', [0, 0, 0])) if isinstance(first, dict) else first
    return pose


def make_animations(slug, geometry, data, behavior, prefix="minemon_johto"):
    bones = {bone['name']: bone for bone in geometry['minecraft:geometry'][0]['bones']}
    root = next((bone for bone in ('body', 'torso') if bone in bones), next(iter(bones)))
    source = {name.rsplit('.', 1)[-1]: (name, clip)
              for name, clip in data['animations'].items() if bones.keys() & clip.get('bones', {}).keys()}
    clips, provenance, adapted = {}, {}, {}

    def select(key, *names):
        for name in names:
            if name in source:
                clips[key], clip = source[name]
                provenance[key] = clips[key]
                return clip
        return None

    def add(key, clip, description):
        name = f'animation.{slug}.{prefix}_{key}'
        adapted[name] = clip
        clips[key] = name
        provenance[key] = description
        return clip

    def base(clip, length, loop=True):
        result = pose_at_start(clip)
        result.update(animation_length=length, loop=loop)
        for key in ('sound_effects', 'particle_effects', 'timeline'):
            result.pop(key, None)
        return result

    idle = select('ground_idle', 'ground_idle', 'idle', 'demopose')
    if not idle:
        idle = add('ground_idle', {'animation_length': 2, 'loop': True, 'bones': {
            root: {'rotation': pulse(2, 2, 1.8)}}}, 'small idle sway on root articulation')
    select('blink', 'blink')
    select('cry', 'cry')
    select('faint', 'faint')
    select('surface_water_idle', 'surface_water_idle', 'surfacewater_idle')
    select('surface_water_swim', 'surface_water_swim', 'surfacewater_swim')

    if behavior in ('GROUND', 'GROUND_FLIGHT', 'WATER_VISITOR'):
        walk = select('ground_walk', 'ground_walk', 'walk')
        if not walk:
            walk = base(idle, 0.95)
            gait_joints = [name for name in ALIASES.get(slug, ()) if name in bones] or leg_joints(bones)
            if gait_joints:
                for i, name in enumerate(gait_joints):
                    phase = 0.5 * (('left' in name) ^ ('back' in name)) if 'left' in name or 'right' in name else i/4
                    joint_tracks(walk, name)['rotation'] = pulse(0.95, 0, 23, phase)
                joint_tracks(walk, root)['position'] = frames(0.95, [(0,0,0), (0,0.7,0), (0,0,0), (0,0.7,0), (0,0,0)])
            else:
                joint_tracks(walk, root)['position'] = frames(0.95, [(0,0,0), (0,1.4,0), (0,0,0)])
                joint_tracks(walk, root)['rotation'] = pulse(0.95, 0, 12)
            add('ground_walk', walk, 'ground gait on ' + ', '.join(gait_joints or [root]))
        if not select('ground_run', 'ground_run', 'run'):
            run = faster(walk, 1.52)
            length = run['animation_length']
            joint_tracks(run, root)['rotation'] = frames(length, [(8,0,0), (13,0,0), (8,0,0)])
            if 'position' not in joint_tracks(run, root):
                joint_tracks(run, root)['position'] = frames(length, [(0,0,0), (0,1.3,0), (0,0,0)])
            add('ground_run', run, 'retimed gait with forward weight shift')

    if behavior in ('GROUND_FLIGHT', 'FLYER', 'FLOAT_CYCLE'):
        air_idle = select('air_idle', 'air_idle', 'hover', 'air_hover')
        if not air_idle:
            air_idle = base(idle, 1.15)
            joints, axis, amplitude = FLIGHT_JOINTS.get(slug, ((), 2, 27))
            if not any(name in bones for name in joints):
                joints = tuple(name for name in bones if re.fullmatch(r'(?:wing|arm)_(?:left|right)', name))
            for i, name in enumerate(joints):
                if name in bones:
                    joint_tracks(air_idle, name)['rotation'] = pulse(1.15, axis, amplitude if 'left' in name else -amplitude, i//2*0.1)
            joint_tracks(air_idle, root)['position'] = pulse(1.15, 1, 0.9)
            add('air_idle', air_idle, 'hover with ' + (', '.join(joints) if joints else 'root lift'))
        fly = select('air_fly', 'air_fly', 'fly')
        if not fly:
            fly = faster(air_idle, 1.25)
            joint_tracks(fly, root)['rotation'] = [11, 0, 0]
            add('air_fly', fly, 'forward flight pitch and cadence')
        if not select('air_fast', 'air_fast', 'air_fly_fast'):
            fast = faster(fly, 1.38)
            # Add pitch on the outer bone, keeping the source wing and tail tracks.
            outer = next(iter(bones))
            joint_tracks(fast, outer)['rotation'] = [16, 0, 0]
            add('air_fast', fast, 'increased flight cadence and forward pitch')

    if behavior in ('AQUATIC_CYCLE', 'WATER_VISITOR'):
        water_idle = select('water_idle', 'water_idle')
        joints = [n for n in bones if re.fullmatch(r'(?:tail(?:[1-4]|_[1-4]|_top1|_bottom1)?|(?:dorsal_)?fin(?:_left|_right|_top|_bottom)?)', n)]
        if not water_idle:
            water_idle = base(idle, 1.8)
            for index, name in enumerate(joints):
                joint_tracks(water_idle, name)['rotation'] = pulse(1.8, 1, 6, index/9)
            joint_tracks(water_idle, root)['position'] = pulse(1.8, 1, 0.65)
            add('water_idle', water_idle, 'aquatic hold on ' + ', '.join(joints or [root]))
        swim = select('water_swim', 'water_swim', 'swim')
        if not swim:
            swim = base(water_idle, 1.12)
            for index, name in enumerate(joints):
                joint_tracks(swim, name)['rotation'] = pulse(1.12, 1, 15, index/9)
            joint_tracks(swim, root)['rotation'] = pulse(1.12, 1, 5)
            add('water_swim', swim, 'swim wave on ' + ', '.join(joints or [root]))
        fast = faster(swim, 1.55)
        outer = next(iter(bones))
        joint_tracks(fast, outer)['rotation'] = pulse(fast['animation_length'], 2, 6)
        add('water_fast', fast, 'increased swim cadence and banking')
        select('water_sleep', 'water_sleep')

    if not select('sleep', 'sleep', 'ground_sleep', 'air_sleep'):
        rest = base(idle, 3.2)
        resting_joint = next((bone for bone in ('head', 'neck', 'torso') if bone in bones), root)
        joint_tracks(rest, resting_joint)['rotation'] = [11,0,0]
        joint_tracks(rest, root)['position'] = frames(3.2, [(0,-0.75,0), (0,-0.5,0), (0,-0.75,0)])
        add('sleep', rest, 'settled posture on ' + resting_joint)
    if behavior == 'AQUATIC_CYCLE' and 'water_sleep' not in clips:
        rest = base(water_idle, 3.2)
        for i, name in enumerate(joints):
            joint_tracks(rest, name)['rotation'] = pulse(3.2, 1, 3, i/9)
        add('water_sleep', rest, 'aquatic rest with low-amplitude fin or tail motion')

    attack = select('physical_attack', 'physical', 'attack', 'special')
    if not attack:
        attack = base(idle, 0.65, False)
        joints = [name for name in ATTACK_JOINTS.get(slug, ()) if name in bones]
        if not joints:
            joints = [next((name for name in ('head', 'neck', 'torso') if name in bones), root)]
        for index, name in enumerate(joints):
            joint_tracks(attack, name)['rotation'] = frames(0.65,
                [(0,0,0), (-13, index*6, 0), (22-index*4, 0, 0), (0,0,0)])
        joint_tracks(attack, root)['position'] = frames(0.65, [(0,0,0), (0,0,-1), (0,0.7,2.8), (0,0,0)])
        add('physical_attack', attack, 'windup and strike on ' + ', '.join(joints))
    if not select('recoil', 'recoil', 'hurt'):
        recoil = base(idle, 0.4, False)
        joint_tracks(recoil, root)['position'] = frames(0.4, [(0,0,0), (0,0.6,-1.6), (0,0,0)])
        joint_tracks(recoil, root)['rotation'] = frames(0.4, [(0,0,0), (-11,0,0), (0,0,0)])
        add('recoil', recoil, 'root recoil and recovery')

    for name in set(clips.values()) | set(adapted):
        clip = adapted.get(name, data['animations'].get(name))
        clip['bones'] = {bone: channels for bone, channels in clip['bones'].items() if bone in bones}
        if not clip['bones']:
            raise ValueError(f'{slug}: clip {name} has no channels on the selected rig')
        clip.setdefault('animation_length', duration(clip))
        if name not in (clips.get('physical_attack'), clips.get('recoil'), clips.get('blink'), clips.get('cry'), clips.get('faint')):
            clip['loop'] = True
        else:
            clip['loop'] = False
    data['animations'].update(adapted)
    return clips, provenance, min(60, max(6, math.ceil(duration(attack)*20)))
