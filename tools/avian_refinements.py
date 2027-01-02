"""Flight, pose and strike work for the two retained legendary bird rigs."""
import re

from legendary_animations import banking, rotate, set_track, slide, wave
from johto_animations import pose_at_start


BIRDS = ('articuno', 'moltres')


def pose(animations, name, length, loop=True):
    clip = pose_at_start(animations[name])
    clip.update(loop=loop, animation_length=length)
    for key in ('sound_effects', 'particle_effects', 'timeline'):
        clip.pop(key, None)
    return clip


def flight(clip, slug, band, skeleton):
    ice = slug == 'articuno'
    rate = ((.86, 1.13, 1.44) if ice else (1.14, 1.51, 1.83))[band]
    power = ((25, 28, 19) if ice else (30, 34, 24))[band]
    pitch = ((1, 25, 38) if ice else (2, 35, 47))[band]
    lift = ((.94, .60, .28) if ice else (1.10, .78, .37))[band]
    set_track(clip, 'body', 'rotation', (f'{pitch}+{wave(2.6 if ice else 4.2, rate, -62)}', 0,
              f'{banking(-.43 if ice else -.62)}+{wave(1.2 if ice else 2.0,.42,62)}'))
    slide(clip, 'body', y=wave(lift, rate, -82))
    rotate(clip, 'torso', x=wave(2.3 if ice else 3.4, rate, -37))
    rotate(clip, 'chest', x=wave(1.8 if ice else 2.8, rate, -58))
    rotate(clip, 'neck', x=wave(-4.8 if ice else -7.6, rate, -72), y=wave(3.2,.33,56))
    if ice:
        set_track(clip, 'head', 'rotation', (f'{(28,-20,-32)[band]}+{wave(-3.8,rate,-104)}', wave(2.9,.31,95), 0))
        rotate(clip, 'crown', x=wave(4.5, rate, -115))
        rotate(clip, 'crown_mid', x=wave(3.0, rate, -147))
        rotate(clip, 'tail_base', x=wave(5.4 if band < 2 else 4.2, rate, -95), y=wave(4.0,.52,30))
        # Small, staggered bends build a continuous curve along the long ribbon.
        for index in range(1, 19):
            name = 'tail' if index == 1 else f'tail{index}'
            rotate(clip, name, x=wave(1.35+index*.05, rate*.73, -18*index),
                   y=wave(.62+index*.05,.54,-18*index))
    else:
        rotate(clip, 'neck2', x=wave(-4.4,rate,-101), y=wave(2.8,.44,-55))
        set_track(clip, 'head', 'rotation', (f'{(-5,-32,-42)[band]}+{wave(-4.8,rate,-119)}', wave(3.5,.48,76), 0))
        rotate(clip, 'tail_base', x=wave(6.2,rate,-133), y=wave(4.3,.61,44))
        for index in range(1, 8):
            rotate(clip, 'tail' if index == 1 else f'tail{index}',
                   x=wave(1.7+index*.23, rate*.77, -30*index), z=wave(1.9,.60,-30*index))
        flame_motion(clip, rate, 1.0 if band == 0 else 1.23)

    set_track(clip, 'wings_open', 'scale', (1, 1, 1))
    set_track(clip, 'wings_closed', 'scale', (0, 0, 0))
    for side, mirror in (('left', 1), ('right', -1)):
        root = f'wing_open_{side}'
        # An oblique upstroke controls sweep. A shorter power stroke leads each wrist.
        roll = f'{mirror*(-10 if ice else -7):g}+{wave(mirror*power,rate)}'
        roll += f'+{wave(mirror*power*(.16 if ice else .27),rate*2,92 if ice else 128)}'
        set_track(clip, root, 'rotation', (f'{(10 if ice else -12):g}+{wave(4.8 if ice else 7.2,rate,-34)}',
                  f'{mirror*(11, 6, -8)[band]:g}+{wave(mirror*(4.5 if ice else 6.3),rate,-61)}', roll))
        for name in sorted(skeleton):
            if not (match := re.fullmatch(re.escape(root)+r'([2-7])', name)):
                continue
            segment = int(match[1]) - 1
            lag = -(42 if ice else 34) - segment*(13 if ice else 14)
            flex = (12 if ice else 15) * .68**(segment-1)
            rotate(clip, name, x=wave(2.6 if ice else 4.4,rate,lag-20),
                   y=wave(mirror*(3.6 if ice else 4.5),rate,lag-33),
                   z=wave(mirror*flex,rate,lag))
        rotate(clip, f'leg_{side}', x=wave(3.2 if ice else 4.6,rate,-135))


def flame_motion(clip, rate, intensity):
    for index, name in enumerate(('head_fire2','head_fire3','head_fire_top','head_fire_top2',
                                  'tail_fire_puff2','tail_fire_puff3','tail_fire_puff4','tail_fire_puff5')):
        rotate(clip, name, x=wave((3.8+index*.24)*intensity,rate*1.24,-32*index),
               z=wave((2.6+index*.18)*intensity, rate*.88, 30+41*index))


def rest(clip, slug, asleep):
    ice = slug == 'articuno'
    amount = .45 if asleep else 1
    rhythm = .32 if ice else .49
    rotate(clip, 'chest', x=wave(3.3*amount,rhythm))
    rotate(clip, 'neck', x=wave(3.8*amount,rhythm,-45), y=wave(2.8*amount,.23,64))
    rotate(clip, 'head', x=wave(-2.7*amount,rhythm,-75), y=wave((4.2 if ice else 5.6)*amount,.22,100))
    for side, mirror in (('left',1), ('right',-1)):
        rotate(clip, f'wing_closed_{side}', x=wave(1.6*amount,rhythm,-71), z=wave(mirror*2.0*amount,rhythm,-94))
    rotate(clip, 'tail_main', x=wave(2.8*amount,rhythm,-129), y=wave(2.0*amount,.25,33))
    if ice:
        rotate(clip, 'crown', x=wave(2.1*amount,.35,67))
        for index in (2, 5, 8, 11, 14, 17):
            rotate(clip, f'tail{index}', x=wave(.75*amount,.39,-16*index), y=wave(.64*amount,.28,-16*index))
    else:
        rotate(clip, 'neck2', x=wave(-2.4*amount,rhythm,-55))
        flame_motion(clip, .78 if asleep else 1.11, .63 if asleep else 1)


def eased_keys(clip, bone, channel, points):
    times = (0, .08, .17, .30, .44, .60)
    keys = {}
    for first, last, a, b in zip(times, times[1:], points, points[1:]):
        steps = max(2, round((last-first)*36))
        for i in range(steps):
            u = i/steps
            ease = u*u*(3-2*u)
            keys[f'{first+u*(last-first):.4f}'] = [round(x+(y-x)*ease, 3) for x, y in zip(a,b)]
    keys['0.6000'] = list(points[-1])
    clip['bones'].setdefault(bone,{})[channel] = keys


def strike(clip, slug):
    ice = slug == 'articuno'
    pitch = {'body': (4, -8, 17, 11, 5, 1), 'chest': (0,-12,8,5,1,0),
             'neck': (-4,13,-25,-14,-6,-4), 'head': (22,9,6,18,26,26),
             'jaw': (0,6,23,12,2,0), 'tail_base': (0,11,-14,-8,2,0)} if ice else {
             'body': (5,-17,28,20,8,2), 'chest': (0,-17,19,8,-3,0),
             'neck': (-4,13,-24,-17,-8,-2), 'neck2': (8,15,-14,-3,7,10),
             'head': (-5,6,-22,-16,-7,-5), 'jaw': (1,12,37,20,5,0), 'tail_base': (0,16,-18,-6,6,0)}
    for name, angles in pitch.items():
        eased_keys(clip,name,'rotation',[(angle,0,0) for angle in angles])
    if ice:
        for index in (2, 6, 10, 14, 18):
            eased_keys(clip,f'tail{index}','rotation',[(angle,0,0) for angle in (0,3,-1,-5,-2,0)])
    else:
        for name in ('head_fire2','head_fire3','tail_fire_puff2','tail_fire_puff5'):
            eased_keys(clip,name,'rotation',[(angle,0,0) for angle in (-4,8,-13,-8,1,-4)])
    eased_keys(clip,'body','position',[(0,y,z) for y,z in (
        (-3,0),(-2.35,.60),(-3.43,-1.5),(-3.25,-.7),(-3.1,-.12),(-3,0))] if ice else [
        (0,y,z) for y,z in ((0,0),(.88,1.0),(-.88,-2.4),(-.43,-1.4),(.15,-.3),(0,0))])
    for side, mirror in (('left',1),('right',-1)):
        root = f'wing_open_{side}'
        angles = (-9,-29,21,11,-14,-9) if ice else (-7,-40,35,18,-22,-7)
        eased_keys(clip,root,'rotation',[(7 if ice else -10,mirror*y,mirror*z)
                   for y,z in zip((14,25,-8,2,12,14),angles)])
        eased_keys(clip,root+'2','rotation',[(0,0,mirror*z) for z in (0,-8,10,15,-6,0)])
        eased_keys(clip,root+'3','rotation',[(0,mirror*9,mirror*z) for z in (0,-4,8,11,-3,0)])


def refine_avians(data, geometry, definition):
    slug = definition['slug']
    if slug not in BIRDS:
        return
    animations = data['animations']
    prefix = f'animation.{slug}.'
    skeleton = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    for band, (key, origin) in enumerate((('air_idle','air_idle'),('air_fly','air_fly'),('air_fast','air_fly'))):
        name = (definition['clips'].get(key) or definition['supplementalClips'][key])
        clip = pose(animations,prefix+origin,4.0)
        flight(clip,slug,band,skeleton)
        animations[name] = clip
    for key in ('ground_idle','minemon_awake_rest','minemon_night_sleep'):
        clip = animations[prefix+key]
        rest(clip,slug,key=='minemon_night_sleep')
    clip = pose(animations,prefix+'air_idle',.60,False)
    strike(clip,slug)
    animations[definition['supplementalClips']['physical_attack']] = clip
    for name in (definition['clips']['air_idle'],definition['clips']['air_fly'],
                 definition['supplementalClips']['air_fast'],definition['supplementalClips']['physical_attack'],
                 *(prefix+key for key in ('ground_idle','minemon_awake_rest','minemon_night_sleep'))):
        if extra := set(animations[name]['bones']) - skeleton:
            raise ValueError(f'{name}: unknown joints {sorted(extra)}')
