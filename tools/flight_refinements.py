"""Minemon-authored motion for the flight poses that lacked articulation."""
from dataclasses import dataclass

from legendary_animations import banking, rotate, slide, wave


@dataclass(frozen=True)
class Flight:
    left_wing: tuple[str, ...]
    right_wing: tuple[str, ...]
    # Hover, travel, fast travel. Amplitudes are in degrees, lift in model pixels.
    rates: tuple[float, float, float]
    strokes: tuple[float, float, float]
    lift: tuple[float, float, float]
    bend: tuple[float, ...]
    delay: float
    pitch: tuple[float, float, float]
    turn: float
    recovery: float


FLIGHT = {
    # Broad strokes and a delayed wingtip catch for Lugia; the neck counteracts
    # its nearly horizontal travel pose.
    'lugia': Flight(('wing_left', 'wing_left2', 'wing_left3', 'wing_left4'),
                    ('wing_right', 'wing_right2', 'wing_right3', 'wing_right4'),
                    (.65, .79, 1.04), (29, 23, 16), (1.4, .85, .55), (.56, .38, .20), 48,
                    (3, 3, 2), -.42, .13),
    # Ho-Oh has a stronger shoulder sweep, flatter outer feathers, and a tail
    # that follows the shoulder stroke instead of moving in lockstep.
    'hooh': Flight(('wing_open_left', 'wing_open_left2', 'wing_open_left3', 'wing_open_left4'),
                   ('wing_open_right', 'wing_open_right2', 'wing_open_right3', 'wing_open_right4'),
                   (.81, .92, 1.15), (35, 26, 19), (1.26, .91, .48), (.45, .21, .14), 33,
                   (2, 5, 11), -.62, .22),
    'starly': Flight(('wing_open_left', 'wing_open_left2', 'wing_open_left3'),
                     ('wing_open_right', 'wing_open_right2', 'wing_open_right3'),
                     (2.42, 2.61, 3.08), (39, 32, 27), (.34, .24, .19), (.38, .28), 42,
                     (2, 2, 8), -.70, .19),
    'staravia': Flight(('wing_open_left', 'wing_open_left2', 'wing_open_left3', 'wing_open_left4'),
                       ('wing_open_right', 'wing_open_right2', 'wing_open_right3', 'wing_open_right4'),
                       (1.68, 1.87, 2.18), (33, 28, 23), (.52, .35, .22), (.44, .19, .15), 38,
                       (3, 0, 5), -.58, .10),
    'woobat': Flight(('left_wing', 'left_wing2'), ('right_wing', 'right_wing2'),
                     (2.19, 2.38, 2.78), (37, 35, 28), (.73, .54, .39), (.55,), 56,
                     (5, 5, 13), -.72, .27),
    'swoobat': Flight(('left_wing', 'left_wing2', 'left_wing3', 'left_wing4'),
                      ('right_wing', 'right_wing2', 'right_wing3', 'right_wing4'),
                      (1.57, 1.83, 2.18), (33, 30, 24), (.75, .50, .30), (.55, .27, .19), 48,
                      (4, 2, 9), -.63, .18),
}


def double_wave(primary, overtone, rate, phase):
    return f'{wave(primary, rate, phase)}+{wave(overtone, rate*2, phase+100)}'


def bird_or_bat(clip, slug, band):
    design = FLIGHT[slug]
    rate, stroke = design.rates[band], design.strokes[band]
    rotate(clip, 'body', x=f'{design.pitch[band]}+{wave(2.4, rate, -78)}',
           z=banking(design.turn) if band else wave(2, rate*.21, 30))
    slide(clip, 'body', y=wave(design.lift[band], rate, -94))
    for side, mirror in ((design.left_wing, 1), (design.right_wing, -1)):
        rotate(clip, side[0], x=wave(5 if slug.endswith('bat') else 3, rate, -40),
               y=wave(mirror*(6 if slug == 'hooh' else 3), rate, -19),
               z=double_wave(mirror*stroke, mirror*stroke*design.recovery, rate, 0))
        for index, joint in enumerate(side[1:], 1):
            bend = stroke * design.bend[index-1] * mirror
            rotate(clip, joint, y=wave(bend*.31, rate, -design.delay*index-25),
                   z=wave(bend, rate, -design.delay*index))
    if slug == 'lugia':
        rotate(clip, 'neck', x=wave(-5.2, rate, -96), y=wave(2.4, rate*.45))
        rotate(clip, 'head', x=wave(3.2, rate, -129))
        rotate(clip, 'tail', x=wave(6.4, rate, -111), y=wave(3.7, rate*.57))
        rotate(clip, 'tail2', x=wave(4.1, rate, -153), y=wave(4.2, rate*.57, -42))
    elif slug == 'hooh':
        rotate(clip, 'neck', x=wave(-3.7, rate, -67))
        rotate(clip, 'neck3', x=wave(-2.4, rate, -93))
        rotate(clip, 'head', x=wave(3.9, rate, -112), y=wave(3.3, rate*.38))
        rotate(clip, 'tail', x=wave(7.8, rate, -125), z=wave(4.8, rate*.59, 80))
    elif slug in ('starly', 'staravia'):
        rotate(clip, 'head', x=wave(-2.6 if slug == 'starly' else -3.3, rate, -72),
               y=wave(4.2 if slug == 'starly' else 2.9, rate*.34))
        rotate(clip, 'tail', x=wave(4.8, rate, -137), y=wave(3.6, rate*.40))
        if slug == 'staravia':
            rotate(clip, 'tail_left', z=wave(5.0, rate, -153))
            rotate(clip, 'tail_right', z=wave(-5.0, rate, -153))
    elif slug == 'woobat':
        rotate(clip, 'head', x=wave(-5, rate, -79), y=wave(4.5, rate*.35))
        rotate(clip, 'torso', z=wave(4.1 if band == 0 else 2.6, rate*.57, -43))
    else:
        rotate(clip, 'head', x=wave(-3.9, rate, -83), y=wave(3.8, rate*.46))
        rotate(clip, 'ears', x=wave(6.2, rate, -117))
        rotate(clip, 'tail', x=wave(8, rate, -86), z=wave(6, rate*.60))
        rotate(clip, 'tail2', x=wave(6, rate, -139), z=wave(8, rate*.60, -48))


def yanmega(clip, band):
    rate = (3.65, 4.21, 4.72)[band]
    stroke = (24, 20, 16)[band]
    for side, sign in (('left', 1), ('right', -1)):
        for pair, phase in ((1, 0), (2, 143)):
            rotate(clip, f'wing_{side}{pair}', y=wave(sign*7, rate, phase-55),
                   z=wave(sign*stroke*(1.0 if pair==1 else .88), rate, phase))
        rotate(clip, f'wing_{side}', z=wave(sign*(3 if band else 5), rate*.46, -80))
    rotate(clip, 'body', x=f'{(0,3,8)[band]}+{wave(1.8, rate*.36)}',
           z=banking(-.75) if band else wave(1.2, rate*.29))
    slide(clip, 'body', y=wave((.38, .26, .15)[band], rate*.48))
    for index in range(1, 6):
        rotate(clip, f'tail{index}', x=wave(2.1+index*.30, rate*.32, -31*index),
               y=wave(1.4+index*.46, rate*.26, -25*index))


def refine_flight(data, geometry, definition):
    slug = definition['slug']
    if slug not in FLIGHT and slug != 'yanmega':
        return
    clips = definition['clips']
    animations = data['animations']
    bones = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    for band, state in enumerate(('air_idle', 'air_fly', 'air_fast')):
        clip = animations[clips[state]]
        # The generic fast variant already pitches the entire outer rig. Move
        # the extra pitch onto the body to keep the untouched source alignment.
        if band == 2:
            outer = geometry['minecraft:geometry'][0]['bones'][0]['name']
            clip['bones'].pop(outer, None)
        original = set(clip['bones'])
        if slug == 'yanmega':
            yanmega(clip, band)
        else:
            bird_or_bat(clip, slug, band)
        missing = clip['bones'].keys() - original - bones
        if missing:
            raise ValueError(f'{slug}/{state} unknown joints: {sorted(missing)}')
