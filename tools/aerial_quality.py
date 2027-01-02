"""Restore coordinated motion where the 2.28 flight poses lacked articulation."""

from copy import deepcopy

from avian_refinements import pose
from legendary_animations import banking, rotate, set_track, slide, wave


def wingull(clip, band):
    # Wingull alternates glides with short strokes. The slower undulation
    # modulates the wings and the trailing tip follows after the root.
    rate = (1.32,.96,1.49)[band]
    amplitude = (34,22,16)[band]
    for side, sign in (('left',1),('right',-1)):
        root = f'wing_{side}'
        taper = f'({.72 if band == 0 else .56}+{wave(.28,.46,46)})'
        set_track(clip,root,'rotation',(wave(4.2,rate,-40),wave(sign*4.3,.58,-50),
                  f'{sign*(-8 if band == 0 else -4)}+({wave(sign*amplitude,rate)})*{taper}'))
        set_track(clip,root+'2','rotation',(wave(3.1,rate,-64),wave(sign*3.8,rate,-60),wave(sign*12,rate,-60)))
        rotate(clip,f'foot_{side}',x=wave(3.7,.79,-105))
    set_track(clip,'body','rotation',(f'{(1,6,13)[band]}+{wave(2.5,rate,-71)}',0,banking(-.40)))
    set_track(clip,'body','position',(0,wave((.80,.48,.30)[band],rate,-93),0))
    rotate(clip,'torso',x=wave(-3.0,rate,-102),y=wave(2.1,.47,35))
    set_track(clip,'tail','rotation',(wave(7.0,.63,-108),wave(4.7,.42),0))
    for name, sign in (('tail_left',1),('tail_right',-1)):
        rotate(clip,name,z=wave(sign*3.6,.68,-120))


def gligar(clip, band):
    # A gliding membrane stays spread; the shoulders adjust its angle while
    # the small tail segments steer the whole silhouette through a turn.
    rate = (.88,.71,.96)[band]
    set_track(clip,'body','rotation',(f'{(2,13,25)[band]}+{wave(3.8,rate,-35)}',0,banking(-.72)))
    slide(clip,'body', y=wave((.65,.42,.28)[band],rate,-85))
    rotate(clip,'head', x=wave(-5,rate,-73),y=wave(4,.35,32))
    for side, sign in (('left',1),('right',-1)):
        set_track(clip,f'{side}_flying_membrane','rotation',(wave(5.3,rate,-30),wave(sign*4,.57,30),
                  wave(sign*(13,8,6)[band],rate,-28)))
        rotate(clip,f'{side}_middle_membrane',z=wave(sign*5.8,rate,-81))
        rotate(clip,f'{side}_lower_membrane',x=wave(4.3,rate,-108))
        set_track(clip,f'{side}_upper_arm','rotation',(wave(6,rate,-49),wave(sign*5,.55,56),
                  wave(sign*(15,10,7)[band],rate,-7)))
        rotate(clip,f'{side}_claw',x=wave(4.5,rate,-88))
        rotate(clip,f'{side}_upper_leg',x=wave(5.7,rate,-132))
    for index, joint in enumerate(('tail_segment_1','tail_segment_2','tail_segment_3','tail_end','tail_stinger')):
        rotate(clip,joint,x=wave(4.7+index*.44,rate*.76,-69-index*26),y=wave(4.4,.54,-41-index*33))


def dustox(clip, band):
    rate = (2.58,2.91,3.26)[band]
    set_track(clip,'body','rotation',(f'{(5,14,23)[band]}+{wave(3.4,rate,-37)}',0,banking(-.49)))
    slide(clip,'body', y=wave((.82,.49,.31)[band],rate*.50,-55))
    rotate(clip,'head',x=wave(-4.0,rate*.52,-90),y=wave(4.4,.54,87))
    rotate(clip,'skirt',x=wave(5.6,rate*.72,-124))
    for side, sign in (('left',1),('right',-1)):
        set_track(clip,f'wings_{side}','rotation',(wave(5.5,rate,-28),
                  f'{sign*-38}+{wave(sign*(31,25,22)[band],rate)}',wave(sign*6.0,rate,-34)))
        rotate(clip,f'wing_top_{side}',y=wave(sign*10,rate,-45))
        rotate(clip,f'wing_bottom_{side}',y=wave(sign*9.0,rate,-74),z=wave(sign*4,rate,-89))
        rotate(clip,f'antenna_{side}',x=wave(7,rate*.65,-119))
        rotate(clip,f'arm_bottom_{side}',x=wave(4.8,rate*.47,-142))


def vibrava(clip, band):
    rate = (3.82,4.34,4.87)[band]
    set_track(clip,'body','rotation',(f'{(2,11,21)[band]}+{wave(3.0,rate*.48,-59)}',0,banking(-.47)))
    slide(clip,'body', y=wave((.45,.30,.16)[band], rate*.48,-32))
    rotate(clip,'head',x=wave(-4.1,rate*.40,-71),y=wave(3.8,.79,83))
    for side, sign in (('left',1),('right',-1)):
        rotate(clip,f'wing_base_{side}',y=wave(sign*4.9,rate,10))
        for position, lag in (('front',0),('back',126)):
            joint=f'wing_{position}_{side}_rotation'
            rotate(clip,joint,z=wave(sign*(25,22,19)[band],rate,lag),x=wave(4.4,rate,lag-30))
        rotate(clip,f'antenna_{side}2',x=wave(6.8,rate*.55,-104))
        rotate(clip,f'leg_front_{side}2',x=wave(5.2,rate*.33,-104))
    for index,name in enumerate(('tail','tail2','tail3','tail4')):
        rotate(clip,name,x=wave(4.0+index*.52,rate*.35,-70-31*index),y=wave(3.0,.87,-34*index))


def celebi(clip, band):
    # The retained travel timeline tipped most of the model backwards then
    # held both wings for ~50 seconds. Use the upright hovering pose as base.
    rate = (2.7,3.16,3.59)[band]
    set_track(clip,'body','rotation',(f'{(0,12,21)[band]}+{wave(3.7,rate*.49,-43)}',0,banking(-.38)))
    set_track(clip,'body','position',(0,wave((1.05,.69,.48)[band],rate*.57,-76),0))
    for index,sign in ((1,1),(2,-1)):
        set_track(clip,f'wing{index}','rotation',(wave(7.1,rate,-38),wave(sign*11,rate,-53),
                  wave(sign*(29,31,26)[band],rate)))
        rotate(clip,f'arm{index}',x=wave(7.1,rate*.63,-78+index*22))
        rotate(clip,f'leg{index}',x=wave(8.4,rate*.43,-135+index*15))
    rotate(clip,'head',x=wave(-6.5,rate*.44,-72),y=wave(4.9,.61,66))
    rotate(clip,'hair',x=wave(4.9,.77,-93))
    rotate(clip,'ant',x=wave(7.2,rate*.57,-115))


def beautifly(clip, band):
    rate = (1.62, 1.94, 2.37)[band]
    stroke = (46, 42, 34)[band]
    set_track(clip, 'body', 'rotation', (f'{(1, 8, 16)[band]}+{wave(3.3, rate, -54)}', 0, banking(-.43)))
    set_track(clip, 'body', 'position', (0, wave((.95, .66, .42)[band], rate, -77), 0))
    rotate(clip, 'head', x=wave(-4.3, rate, -92), y=wave(3.6, .48, 44))
    for side, sign in (('left', 1), ('right', -1)):
        set_track(clip, f'wings_{side}', 'rotation', (
            wave(6.1, rate, -46), f'{-27 * sign}+{wave(stroke * sign, rate)}', wave(5.1 * sign, rate, -64)))
        rotate(clip, f'wing_top_{side}', y=wave(8.7 * sign, rate, -33))
        rotate(clip, f'wing_bottom_{side}', y=wave(11 * sign, rate, -71))
        for index, suffix in enumerate(('', '2', '3', '4')):
            rotate(clip, f'wing_bottom_string_{side}{suffix}',
                   x=wave(4.3 + index, rate, -107 - index * 24), y=wave(3.5 * sign, rate, -92 - index * 28))
        rotate(clip, f'antenna_{side}', x=wave(4.6, rate * .54, -116), z=wave(sign * 3.4, rate * .48, 23))
        rotate(clip, f'antenna_{side}3', x=wave(6.4, rate * .54, -152))
        set_track(clip, f'arm_{side}', 'rotation', (wave(4.2, rate * .50, -75), 0, wave(sign * 6.2, rate, -78)))


def gliscor(clip, band):
    rate = (1.05, .77, .93)[band]
    set_track(clip, 'body', 'rotation', (f'{(0, 9, 17)[band]}+{wave(3.2, rate, -39)}', 0, banking(-.64)))
    set_track(clip, 'body', 'position', (0, wave((.70, .44, .28)[band], rate, -82), 0))
    rotate(clip, 'flying_membrane', x=wave(5.0, rate, -38))
    rotate(clip, 'upper_torso', x=wave(-4.6, rate, -74))
    rotate(clip, 'head', x=wave(5.2, rate, -104), y=wave(4.2, .46, 15))
    for side, sign in (('left', 1), ('right', -1)):
        rotate(clip, f'{side}_upper_arm', z=wave(sign * (13, 9, 6)[band], rate, -4))
        rotate(clip, f'{side}_lower_arm', y=wave(sign * 5.8, rate, -45))
        for index, section in enumerate(('top', 'middle', 'bottom')):
            rotate(clip, f'{section}_{side}_membrane',
                   z=wave(sign * (13 - 2 * index), rate, -35 - index * 37),
                   x=wave(4.1, rate, -47 - index * 29))
        rotate(clip, f'tail_{side}_stinger', y=wave(sign * 4.8, rate * .68, -153))
    for index, joint in enumerate(('tail_segment_1', 'tail_segment_2', 'tail_segment_3',
                                   'tail_segment_4', 'tail_segment_end')):
        rotate(clip, joint, x=wave(5.7 + index * .5, rate * .76, -64 - index * 27),
               y=wave(5.2, rate * .62, -38 - index * 34))


def yanma(clip, band):
    rate = (3.26, 3.94, 4.62)[band]
    set_track(clip, 'body', 'rotation', (f'{(0, 10, 20)[band]}+{wave(2.6, rate * .44, -60)}', 0, banking(-.38)))
    set_track(clip, 'body', 'position', (0, wave((.67, .45, .30)[band], rate * .52, -64), 0))
    rotate(clip, 'head', x=wave(-4.1, rate * .54, -78), y=wave(3.7, .66, 17))
    for side, sign in (('left', 1), ('right', -1)):
        for index, phase in ((1, 0), (2, 118)):
            set_track(clip, f'wing_{side}{index}', 'rotation', (
                wave(4.4, rate, phase - 50), wave(sign * 5.0, rate, phase - 36),
                wave(sign * (29, 24, 21)[band], rate, phase)))
        rotate(clip, f'atenna_{side}', x=wave(5.4, rate * .49, -95))
    for index, joint in enumerate(('tail1', 'tail2', 'tail3', 'tail_end')):
        rotate(clip, joint, x=wave(4.7 + index * .55, rate * .36, -62 - 33 * index),
               y=wave(3.9, .64, -52 - 34 * index))


def scyther(clip, band):
    # Keep the source wing beats and arm poses. The thorax and blade arms now
    # balance the thrust, with a smaller delayed response at the head and abdomen.
    rate = (1.12, 1.34, 1.62)[band]
    rotate(clip, 'thorax', x=wave(3.8, rate, -48), z=banking(-.37))
    rotate(clip, 'neck', x=wave(-4.7, rate, -77))
    rotate(clip, 'head', x=wave(3.3, rate, -97), y=wave(4.0, .55, 44))
    rotate(clip, 'abdomen', x=wave(5.4, rate, -105), y=wave(3.5, .62, -115))
    for side, sign in (('left', 1), ('right', -1)):
        rotate(clip, f'{side}_arm', z=wave(sign * 4.4, rate, -81))
        rotate(clip, f'{side}_scythe', x=wave(3.6, rate, -95))
        rotate(clip, f'{side}_lower_leg', x=wave(4.7, rate * .72, -130))


FLIGHT_REVISIONS = {
    'scyther': scyther,
    'yanma': yanma,
    'gligar': gligar,
    'celebi': celebi,
    'beautifly': beautifly,
    'dustox': dustox,
    'wingull': wingull,
    'vibrava': vibrava,
    'gliscor': gliscor,
}


def refine_aerial_quality(data, geometry, definition):
    slug = definition['slug']
    if (author := FLIGHT_REVISIONS.get(slug)) is None:
        return
    animations = data['animations']
    keys = definition['clips'] | definition.get('supplementalClips', {})
    skeleton = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    upright = pose(animations, keys['air_idle'], 4.0) if slug == 'celebi' else None
    for band, state in enumerate(('air_idle','air_fly','air_fast')):
        selected = keys[state]
        if slug == 'scyther':
            clip = deepcopy(animations[selected])
        else:
            clip = deepcopy(upright) if upright is not None else pose(animations, selected, 4.0)
        author(clip,band)
        if unknown := set(clip['bones']) - skeleton:
            raise ValueError(f'{selected}: unknown joints {sorted(unknown)}')
        animations[selected] = clip
