"""Minemon motion for individual terrestrial and aquatic rigs."""

from legendary_animations import banking, rotate, slide, wave


def sampled(length, values):
    return {f'{length*i/(len(values)-1):.5f}': list(value) for i, value in enumerate(values)}


def regice(clip, state):
    if state == 'ground_idle':
        rotate(clip, 'torso', x=wave(1.35, .37, -36), z=wave(1.2, .27))
        rotate(clip, 'arm_left', z=wave(2.1, .37, -64))
        rotate(clip, 'arm_right', z=wave(-1.7, .37, -110))
        return
    running = state == 'ground_run'
    length = .67 if running else 1.06
    clip['animation_length'] = length
    clip['loop'] = True
    stride = 30 if running else 20
    lift = .65 if running else .32
    pitch = 17 if running else 9
    roll = 4.1 if running else 2.8
    clip['bones']['body']['rotation'] = sampled(length, (
        (pitch-1.9,0,0), (pitch+1.9,0,roll), (pitch-1.9,0,0),
        (pitch+1.9,0,-roll), (pitch-1.9,0,0)))
    clip['bones']['body']['position'] = sampled(length, (
        (0,0,0), (0,lift,0), (0,0,0), (0,lift,0), (0,0,0)))
    for side, mirror, step in (('left', 1, 0), ('right', -1, 4)):
        leg = f'leg_{side}'
        foot = f'foot_{side}'
        arm = f'arm_{side}'
        offsets = (0, -.49, -.92, -.58, 0, .62, 1, .52)
        compensated = (0, -.14, .10, .38, .33, -.13, -.28, -.21)
        clip['bones'].setdefault(leg,{})['rotation'] = sampled(length,
            [(offsets[(i+step)%8]*stride,-mirror*17.5,0) for i in range(9)])
        clip['bones'].setdefault(foot,{})['rotation'] = sampled(length,
            [(compensated[(i+step)%8]*stride,mirror*2.5,0) for i in range(9)])
        swing = wave(-mirror*(18 if running else 10),1/length,-24).replace('life_time', 'anim_time')
        balance = wave(mirror*3.1,1/length,-90).replace('life_time', 'anim_time')
        rotate(clip, arm, x=swing, z=balance)
    rotate(clip, 'torso', y=wave(4 if running else 2.3,1/length,143).replace('life_time', 'anim_time'))


def poliwrath(clip, band):
    # Feet follow the arms on recovery, then drive the thrust together.
    rate, reach, kick = ((.57, 8, 7), (1.12, 25, 23), (1.60, 32, 35))[band]
    slide(clip, 'body', y=wave((.38, .67, .45)[band], rate, -92))
    rotate(clip, 'body', x=wave((3,6,8)[band], rate, -64), z=banking(-.55) if band else 0)
    rotate(clip, 'torso', x=wave(3.8, rate, -99))
    rotate(clip, 'head', x=wave(-3.1, rate, -104))
    for side, mirror in (('left', 1), ('right', -1)):
        rotate(clip, f'arm_{side}1', x=wave(reach, rate, 20), z=wave(mirror*reach*.66, rate, -51))
        rotate(clip, f'arm_{side}2', x=wave(-reach*.71, rate, -47), y=wave(mirror*reach*.42, rate, -72))
        rotate(clip, f'leg_{side}', x=wave(kick, rate, -144), z=wave(mirror*kick*.44, rate, -128))
        rotate(clip, f'leg_{side}2', x=wave(-kick*.80, rate, -189))
        rotate(clip, f'foot_{side}', x=wave(kick*.52, rate, -212))
        rotate(clip, f'toes_{side}', x=wave(kick*.31, rate, -238))


def wooper(clip, band):
    # Short feet stabilize the animal while the back half supplies the thrust.
    rate, swing = ((.60, 8), (1.26, 20), (1.93, 27))[band]
    rotate(clip, 'tail', y=wave(swing, rate, -33))
    rotate(clip, 'tail2', y=wave(swing*1.10, rate, -91), x=wave(4,rate,-123))
    rotate(clip, 'torso', z=wave(swing*.13, rate, 33), y=wave(-swing*.15,rate))
    slide(clip, 'body', y=wave((.44, .38, .30)[band],rate,-88))
    for side, mirror, step in (('left', 1, 0), ('right', -1, 180)):
        rotate(clip, f'foot_{side}', x=wave((4.2,14,18)[band],rate,step))
        rotate(clip, f'gills_{side}', y=wave(mirror*(5.5 if band else 3),rate,step*.16-64))


def quagsire(clip, band):
    # The heavier tail sweeps more slowly; short front strokes counter body roll.
    rate, swing = ((.42, 7), (.80, 25), (1.17, 34))[band]
    rotate(clip, 'tail', y=wave(swing, rate, -39))
    rotate(clip, 'tail2', y=wave(swing*.75, rate, -107), z=wave(swing*.18,rate,-124))
    rotate(clip, 'torso', z=wave(swing*.19, rate, 17), y=wave(-swing*.14,rate))
    rotate(clip, 'head', z=wave(-swing*.13,rate,27), x=wave(3.5,rate,-61))
    slide(clip, 'body', y=wave((.53, .63, .37)[band],rate,-94))
    for side, phase in (('left', 0), ('right', 180)):
        rotate(clip, f'arm_{side}', x=wave((6,17,22)[band],rate,40+phase))
        rotate(clip, f'leg_{side}', x=wave((3.5,11,16)[band],rate,-33+phase))


WATER = {'poliwrath': poliwrath, 'wooper': wooper, 'quagsire': quagsire}


def refine_ground_water(data, geometry, definition):
    slug = definition['slug']
    if slug != 'regice' and slug not in WATER:
        return
    bones = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    bindings = definition['clips'] | definition.get('supplementalClips', {})
    states = ('ground_idle','ground_walk','ground_run') if slug == 'regice' else ('water_idle','water_swim','water_fast')
    for band, state in enumerate(states):
        clip = data['animations'][bindings[state]]
        initial_joints = set(clip['bones'])
        if slug == 'regice':
            regice(clip,state)
        else:
            # A whole-model roll in the generated fast overlay would hide the
            # articulations designed for the animal's fast swimming stroke.
            if band == 2 and slug in clip['bones']:
                clip['bones'][slug].pop('rotation', None)
            WATER[slug](clip, band)
        unknown = clip['bones'].keys() - initial_joints - bones
        if unknown:
            raise ValueError(f'{slug}/{state} unknown joints: {sorted(unknown)}')
