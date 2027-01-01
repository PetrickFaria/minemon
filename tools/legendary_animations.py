"""Minemon-authored motion on the retained Zapdos and Mewtwo rigs."""

from copy import deepcopy


def separate_zapdos_feather_faces(geometry):
    # A paper-thin plate has two different UV faces at the same depth in
    # GeckoLib. Give those faces subpixel separation in the processed mesh.
    half_thickness = 1 / 64
    for mesh in geometry['minecraft:geometry']:
        for bone in mesh['bones']:
            for cube in bone.get('cubes', []):
                if cube.get('inflate', 0) or 0 not in cube['size']:
                    continue
                axis = cube['size'].index(0)
                cube['origin'][axis] -= half_thickness
                cube['size'][axis] = 2 * half_thickness


def wave(amplitude, rate, phase=0):
    # Life time keeps the secondary motion continuous across loop and gait changes.
    return f'{amplitude:g}*math.sin(query.life_time*{360*rate:g}{phase:+g})' if amplitude else 0


def set_track(clip, bone, channel, values):
    clip['bones'].setdefault(bone, {})[channel] = list(values)


def add_track(clip, bone, channel, values):
    tracks = clip['bones'].setdefault(bone, {})
    base = tracks.get(channel, [0, 0, 0])
    tracks[channel] = [f'({a})+({b})' if b and (isinstance(a, str) or isinstance(b, str))
                       else a+b if b else a for a, b in zip(base, values)]


def rotate(clip, bone, x=0, y=0, z=0):
    add_track(clip, bone, 'rotation', (x, y, z))


def slide(clip, bone, x=0, y=0, z=0):
    add_track(clip, bone, 'position', (x, y, z))


def banking(strength):
    return ('math.clamp((query.minemon_yaw_change_0+query.minemon_yaw_change_2'
            f'+query.minemon_yaw_change_4)*{strength:g},-10,10)')


def flight_zapdos(clip, state):
    if state == 'air_idle':
        rate, power, elbow, pitch, lift = 1.16, 31, 12, 1, 1.20
    elif state == 'air_fly':
        rate, power, elbow, pitch, lift = 1.47, 28, 15, 8, .65
    else:
        rate, power, elbow, pitch, lift = 1.88, 22, 18, 18, .30
    set_track(clip, 'body', 'rotation',
              (f'{pitch}+{wave(3.4 if state=="air_idle" else 2.3, rate, -50)}',
               0, banking(-.44) if state != 'air_idle' else wave(1.8, .31)))
    slide(clip, 'body', y=wave(lift, rate, -90))
    rotate(clip, 'torso', x=wave(2.7, rate, -55))
    rotate(clip, 'neck', x=wave(-5, rate, -66), y=wave(2.8, .33))
    rotate(clip, 'head', x=f'{-pitch*.65:g}+{wave(-3, rate, -85)}', y=wave(4, .27, 65))
    rotate(clip, 'tail', x=wave(7 if state != 'air_fast' else 4, rate, -110), y=wave(4, .43))
    rotate(clip, 'tail_outer', x=wave(3.5, rate, -136))
    set_track(clip, 'wings_open', 'scale', (1, 1, 1))
    set_track(clip, 'wings_closed', 'scale', (0, 0, 0))
    for side, mirror in (('left', 1), ('right', -1)):
        shoulder = f'wing_open_{side}'
        wrist = f'{shoulder}2'
        # The power stroke spends less time sweeping down than recovering upward.
        # The wrists follow the shoulders; feathers have their own smaller delayed flex.
        neutral_yaw = -7.5 if state == 'air_idle' else 0
        neutral_roll = -20 if state == 'air_idle' else -10
        beat = f'{wave(mirror*power, rate)}+{wave(mirror*power*.22, rate*2, 105)}'
        if state == 'air_fast':
            beat += f'+{wave(mirror*4.3, rate*.5, 65)}'
        set_track(clip, shoulder, 'rotation',
                  (wave(3.8, rate, -28), mirror*(neutral_yaw-9 if state == 'air_fast' else neutral_yaw),
                   f'{mirror*neutral_roll}+{beat}+{wave(mirror*2.2, .23)}'))
        rotate(clip, wrist, x=wave(5, rate, -62), y=wave(mirror*5, rate, -61),
               z=wave(mirror*elbow, rate, -56))
        # These are the dark overlays on the same wing. They inherit the main
        # hinge; give their distal segment the matching wrist timing as well.
        rotate(clip, shoulder+'_anti', x=wave(1.5, rate, -36))
        rotate(clip, shoulder+'_anti2', x=wave(4, rate, -62), y=wave(mirror*4, rate, -61),
               z=wave(mirror*elbow, rate, -56))
        for bone in (f'wing_open_feather_top_{side}', f'wing_open_feather_{side}',
                     f'wing_open_feather_{side}_anti'):
            rotate(clip, bone, x=wave(3.0, rate, -111), z=wave(mirror*5.5, rate, -108))
        rotate(clip, f'leg_{side}', x=wave(4, rate, -112), z=wave(mirror*1.8, .42))


def resting_zapdos(clip, sleeping):
    weight = .47 if sleeping else 1
    rotate(clip, 'torso', x=wave(1.9*weight, .34))
    rotate(clip, 'neck', x=wave(2.9*weight, .34, -55), y=wave(3.5*weight, .22))
    rotate(clip, 'head', x=wave(-2.1*weight, .34, -95), y=wave(5.3*weight, .19, 54))
    rotate(clip, 'tail', x=wave(4.4*weight, .43, -98), y=wave(2.5*weight, .27))
    for side, mirror in (('left', 1), ('right', -1)):
        rotate(clip, f'wing_closed_{side}', x=wave(1.6*weight, .38, -45), z=wave(mirror*2.7*weight, .34, -75))
        rotate(clip, f'wing_closed_{side}2', z=wave(mirror*1.8*weight, .32, -112))


def flowing_tail(clip, rate, lift, sweep):
    for index in range(9):
        bone = 'tail' if index == 0 else f'tail{index+1}'
        rotate(clip, bone, x=wave(lift*(.63+index*.09), rate, -27*index),
               y=wave(sweep*(.63+index*.075), rate*.79, -31*index),
               z=wave(sweep*.34, rate, 70-24*index))


def poised_mewtwo(clip, state):
    travelling = state in ('air_fly', 'air_fast')
    fast = state == 'air_fast'
    hovering = state in ('air_idle', 'air_fly', 'air_fast', 'night_sleep', 'awake_rest')
    sleeping = state == 'night_sleep'
    amplitude = .55 if sleeping else 1
    if travelling:
        pitch = 31 if fast else 19
        set_track(clip, 'body', 'rotation', (f'{pitch}+{wave(2.0,.57)}', 0, banking(-.32)))
        set_track(clip, 'body', 'position', (0, wave(.42 if fast else .70,.49), -1 if fast else -.55))
        set_track(clip, 'neck', 'rotation', (-12 if fast else -8, 0, 0))
        set_track(clip, 'head', 'rotation', (-23 if fast else -12, 0, 0))
        set_track(clip, 'torso', 'rotation', (6 if fast else 3, 0, 0))
    elif hovering:
        slide(clip, 'body', y=wave((.52 if sleeping else .94), .52 if sleeping else .64))
    rotate(clip, 'torso2', x=wave(2.4*amplitude, .38))
    rotate(clip, 'torso3', y=wave(2.0*amplitude, .26, 44), z=wave(1.6*amplitude, .23))
    rotate(clip, 'head', x=wave(2.2*amplitude, .41, -36), y=wave(3.7*amplitude, .17, 80))
    flowing_tail(clip, .67 if travelling else .52, 4.4*amplitude, (3.4 if fast else 5.8)*amplitude)
    for side, mirror in (('left', 1), ('right', -1)):
        delay = 25 if side == 'right' else 0
        rotate(clip, f'arm_{side}', x=wave(3.5*amplitude, .29, delay),
               z=wave(mirror*2.0*amplitude,.34,delay))
        rotate(clip, f'arm_{side}2', y=wave(mirror*5.0*amplitude,.36,delay-41))
        rotate(clip, f'hand_{side}', x=wave(4.2*amplitude,.32,delay-74))
        rotate(clip, f'finger_front_{side}', y=wave(mirror*3.6*amplitude,.29,delay-96))
        if hovering and not sleeping:
            rotate(clip, f'leg_{side}', x=wave(3.1,.48,delay-52))


def ground_gait(clip, running):
    # Knees flex on swing and recover through stance. Counter-rotated feet
    # keep the toes level during the weight-bearing portion of each step.
    rate, stride, lift = (1.75, 32, 1.2) if running else (1.14, 19, .62)
    set_track(clip, 'body', 'position', (wave(.5 if running else .32, rate),
              f'{-lift*.46:g}+{wave(lift,rate*2,90)}', 0))
    set_track(clip, 'torso', 'rotation', (f'{18 if running else 8}+{wave(3,rate*2,25)}',
              wave(5 if running else 3, rate), wave(3,rate,90)))
    set_track(clip, 'head', 'rotation', (-11 if running else -5, wave(-3,rate,-30), wave(-2,rate,45)))
    flowing_tail(clip, rate*.66, 3.7, 5.6)
    for side, offset in (('left', 0), ('right', 180)):
        swing = wave(stride, rate, offset)
        knee = f'math.max(0,{wave(stride*1.55,rate,offset-66)})'
        set_track(clip, f'leg_{side}', 'rotation',
                  (swing, -11 if side == 'left' else 11, 0))
        set_track(clip, f'leg_{side}2', 'rotation', (f'7+{knee}', 0, 0))
        set_track(clip, f'foot_{side}', 'rotation', (f'-6-0.55*({swing})-0.45*({knee})', 0, 0))
        rotate(clip, f'arm_{side}', x=wave(-stride*.77,rate,offset-24))
        rotate(clip, f'arm_{side}2', x=wave(-5,rate,offset-64))


def key_track(clip, bone, channel, values):
    # These authored poses include the brace, the extension and settling.
    # Sample smoothstep at render-scale spacing rather than relying on
    # Bedrock-only pre/post interpolation objects.
    times = (0., .11, .25, .48, .72, .95)
    frames = {}
    for i in range(len(times)-1):
        start, end = times[i:i+2]
        subdivisions = max(2, round((end-start)*30))
        for step in range(subdivisions):
            t = step/subdivisions
            eased = t*t*(3-2*t)
            frames[f'{start+(end-start)*t:.4f}'] = [
                round(a+(b-a)*eased, 4) for a,b in zip(values[i], values[i+1])]
    frames[str(times[-1])] = values[-1]
    clip['bones'].setdefault(bone, {})[channel] = frames


def attack(clip, species, ground=False):
    clip.update(loop=False, animation_length=.95)
    if species == 'zapdos':
        for bone, pitches in {
            'body': (5,-10,17,6,-2,2), 'torso': (-20,-32,5,-12,-18,-23),
            'neck': (8,18,-24,-9,5,12), 'head': (11,2,-9,8,12,16),
            'jaw': (0,8,25,11,1,0), 'tail': (6,26,-14,10,17,14)
        }.items():
            key_track(clip, bone, 'rotation', [(x,0,0) for x in pitches])
        key_track(clip, 'body', 'position',
                  ((0,0,0),(0,.75,.55),(0,-.6,-1.7),(0,-.25,-.7),(0,.2,0),(0,0,0)))
        for side, mirror in (('left',1),('right',-1)):
            bone = f'wing_open_{side}'
            key_track(clip,bone,'rotation',[(x,mirror*y,mirror*z) for x,y,z in (
                (0,-5,-17),(-8,10,-53),(13,-16,29),(7,-6,13),(-4,2,-32),(0,-7,-18))])
            key_track(clip,bone+'2','rotation',[(0,0,mirror*z) for z in (0,-20,12,25,-12,-4)])
            key_track(clip,bone+'_anti2','rotation',[(0,0,mirror*z) for z in (0,-20,12,25,-12,-4)])
    else:
        for bone, pitches in {
            'body': (2,-6,12,7,3,1), 'torso': (0,-4,9,5,0,0),
            'head': (0,12,-8,-6,6,0), 'tail': (-19,-24,-35,-25,-14,-20),
            'tail3': (31,42,24,12,35,33), 'tail6': (5,10,-6,-12,6,8)
        }.items():
            key_track(clip,bone,'rotation',[(x,28 if bone == 'tail' else 0,0) for x in pitches])
        key_track(clip,'body','position',((0,0,0),(0,-.45,.35),(0,.45,-.85),(0,.15,-.55),(0,-.1,0),(0,0,0)))
        for side, mirror in (('left',1),('right',-1)):
            front = side == 'right'
            key_track(clip,f'arm_{side}','rotation',[(x,y*mirror,z*mirror) for x,y,z in (
                (0,0,45),(-13,32,36),(-28 if front else -17,67 if front else 51,28),
                (-20,51,30),(-8,16,38),(0,0,45))])
            key_track(clip,f'arm_{side}2','rotation',[(0,mirror*y,0) for y in (20,58,9 if front else 27,19,34,20)])
            key_track(clip,f'hand_{side}','rotation',[(x,mirror*y,mirror*z) for x,y,z in (
                (5,0,20),(18,-12,8),(-29,6,4),(-13,3,12),(3,0,15),(5,0,20))])
            for finger in ('front','back'):
                key_track(clip,f'finger_{finger}_{side}','rotation',[(0,mirror*y,0) for y in (0,14,-17,-8,3,0)])
        if ground:
            # Take the ground strike from the standing rig: keep its feet planted.
            clip['bones']['body'].pop('position', None)


def prepare_legendary_animations(data, geometry, definition):
    slug = definition['slug']
    if slug not in ('zapdos', 'mewtwo'):
        return
    animations = data['animations']
    prefix = f'animation.{slug}.'
    known_bones = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}

    def state(kind, source):
        copy = deepcopy(animations[prefix+source])
        copy.update(loop=True, animation_length=4.0)
        copy.pop('sound_effects', None)
        copy.pop('particle_effects', None)
        copy.pop('timeline', None)
        animations[definition['clips'][kind]] = copy
        return copy

    for kind, source in (('air_idle','air_idle'), ('air_fly','air_fly'), ('air_fast','air_fly')):
        clip = state(kind, source)
        if slug == 'zapdos':
            # The imported compatibility clip adds an isolated sinusoid. Its neutral
            # shoulder values are explicitly reconstructed from the approved poses.
            flight_zapdos(clip, kind)
        else:
            poised_mewtwo(clip, kind)

    grounded = state('ground_idle','ground_idle')
    if slug == 'mewtwo':
        poised_mewtwo(grounded, 'ground_idle')
        for kind in ('ground_walk','ground_run'):
            ground_gait(state(kind, 'ground_walk'), kind == 'ground_run')
        attack(state('attack_ground','ground_idle'), slug, ground=True)
    else:
        resting_zapdos(grounded, False)
    attack(state('physical_attack','air_idle'), slug)
    for rest in ('night_sleep','awake_rest'):
        clip = animations[prefix+'minemon_'+rest]
        if slug == 'zapdos':
            resting_zapdos(clip, True)
        else:
            poised_mewtwo(clip, 'night_sleep')
    for name, clip in animations.items():
        if name.startswith(prefix+'minemon_legendary_'):
            if unknown := set(clip['bones']) - known_bones:
                raise ValueError(f'{name} contains unknown bones {sorted(unknown)}')
