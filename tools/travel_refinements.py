"""Authored aquatic propulsion and restrained fast-travel poses."""

from legendary_animations import banking, rotate, slide, wave
from johto_animations import pose_at_start


def poliwag(clip, band):
    rate, sweep = ((.61,8),(1.25,25),(1.90,31))[band]
    rotate(clip,'torso',z=wave(sweep*.20,rate,61),x=wave(2.5,rate,-47))
    slide(clip,'body',y=wave((.29,.38,.25)[band],rate,-90))
    for index,joint in enumerate(('tail','tail2','tail3')):
        rotate(clip,joint,y=wave(sweep*(.69+.15*index),rate,-31*index-47))
    rotate(clip,'left_leg',x=wave((3.0,11,16)[band],rate,-41))
    rotate(clip,'right_leg',x=wave(-(3.0,11,16)[band],rate,-41))


def crab(clip, band, kingler):
    # These bottom dwellers continue to walk. The claws balance the sideways
    # gait, with extra counterweight on Kingler's large pincer.
    rate = ((.39,.99,1.47) if kingler else (.52,1.40,1.92))[band]
    step = ((4,23,35) if kingler else (5,24,32))[band]
    rotate(clip,'torso',z=wave(step*.18,rate,37))
    slide(clip,'body',y=wave((.13,.45,.29)[band],2*rate,-70))
    for side, mirror in (('left',1),('right',-1)):
        for leg, phase in (('front',0),('back',147 if kingler else 156)):
            root = f'leg_{side}_{leg}'
            degrees = step*(.86 if leg == 'back' else 1)
            rotate(clip,root,y=wave(mirror*degrees,rate,phase),z=wave(degrees*.43,rate,phase-46))
            rotate(clip,root+'2',z=wave(-degrees*.33,rate,phase-76))
            rotate(clip,root+'3',x=wave(mirror*degrees*.25,rate,phase-101))
        span = step*(.28 if kingler and side=='left' else .38)
        rotate(clip,f'arm_{side}',x=wave(mirror*span,rate,-82))
        rotate(clip,f'arm_{side}2',z=wave(mirror*span*.63,rate,-113))


def kabuto(clip, band):
    rate, step = ((.41,3),(.94,22),(1.55,34))[band]
    slide(clip,'body',y=wave((.08,.32,.22)[band],rate*2,-92))
    rotate(clip,'body',z=wave(step*.12,rate,-61))
    for side, offset in (('left',0),('right',180)):
        for leg, phase in (('front',0),('back',133)):
            root=f'{side}_{leg}_leg'
            rotate(clip,root,x=wave(step,rate,phase+offset),y=wave(step*.27,rate,phase+offset-45))
            rotate(clip,root+'2',x=wave(-step*.52,rate,phase+offset-57))


def kabutops(clip, band):
    rate, stride = ((.35,4),(.83,24),(1.29,34))[band]
    rotate(clip,'body',x=wave(stride*.20,rate,-59),z=wave(stride*.14,rate,-14))
    slide(clip,'body',y=wave((.15,.37,.23)[band],rate*2,-110))
    rotate(clip,'torso3',y=wave(-stride*.22,rate,-65))
    rotate(clip,'head',x=wave(-stride*.14,rate,-105))
    rotate(clip,'tail',y=wave(stride*.37,rate,-100))
    for side, mirror in (('left',1),('right',-1)):
        rotate(clip,f'{side}_upper_leg',x=wave(mirror*stride,rate))
        rotate(clip,f'{side}_lower_leg',x=wave(-mirror*stride*.55,rate,-53))
        rotate(clip,f'{side}_forearm',x=wave(-mirror*stride*.42,rate,-46))
        rotate(clip,f'fin_middle_{side}',z=wave(mirror*stride*.22,rate,-95))


def vaporeon(clip):
    # On a surge the forelegs tuck, and the tail fin supplies the thrust.
    rotate(clip,'body',x=wave(2.7,1.41,-41),z=banking(-.42))
    rotate(clip,'neck',x=wave(-3.6,1.41,-62))
    for index,joint in enumerate(('tail','tail2','tail3','tail4','tail5','tail6')):
        rotate(clip,joint,x=wave(4.6+index*.74,1.41,-29*index),y=wave(4.7+index*.69,1.41,-31*index-73))
    for side, mirror in (('left',1),('right',-1)):
        rotate(clip,f'frontleg_{side}',x=f'-7+{wave(mirror*8,1.41,-70)}')
        rotate(clip,f'back_leg_{side}',x=wave(-mirror*10,1.41,-104))
        rotate(clip,f'tailfin_{side}',z=wave(mirror*8.1,1.41,-137))


def porygon(clip, band):
    # Separate stepped turns of its solid joints suggest mechanical movement
    # without making the whole mesh shake or changing its hover height.
    rate = (.52,.74,1.03)[band]
    turn = (3.4,7.5,9)[band]
    rotate(clip,'body',x=f'{(0,9,16)[band]}+{wave(1.9,rate,-45)}',
           z=banking(-.55) if band else wave(2.5,rate))
    slide(clip,'body',y=wave((.30,.25,.16)[band],rate,-91))
    rotate(clip,'head',x=wave(-2.3,rate,-81),y=wave(turn*.46,rate,-104))
    rotate(clip,'tail',y=wave(turn*.58,rate,-98))
    rotate(clip,'tail2',y=wave(turn*.76,rate,-147))
    rotate(clip,'leg_left',x=wave(turn*.47,rate,23))
    rotate(clip,'leg_right',x=wave(-turn*.47,rate,23))


def scyther(clip):
    rotate(clip,'body',x=f'10+{wave(4.5,3.8,-57)}',z=wave(3.4,1.90,-14))
    slide(clip,'body',y=wave(.61,3.8,-95))
    rotate(clip,'head',x=wave(-4.8,1.90,-61))
    rotate(clip,'abdomen',x=wave(6.5,1.90,-108))
    for side, mirror in (('left',1),('right',-1)):
        rotate(clip,f'{side}_upper_leg',x=wave(mirror*34,1.90))
        rotate(clip,f'{side}_lower_leg',x=wave(-mirror*24,1.90,-39))
        rotate(clip,f'{side}_shoulder',x=wave(-mirror*7,1.90,-47))
        rotate(clip,f'{side}_scythe',z=wave(mirror*7.2,1.90,-85))
        rotate(clip,f'{side}_wing',z=wave(mirror*3.1,1.90,-106))


def prepare_travel_refinements(data, geometry, definition):
    slug=definition['slug']
    bindings=definition.get('authoredLocomotion',{})
    if slug not in ('poliwag','krabby','kingler','kabuto','kabutops','vaporeon','porygon','scyther'):
        return
    animations=data['animations']
    bones={bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    for state,name in bindings.items():
        band=('idle','travel','fast').index('fast' if state.endswith(('fast','run')) else
                                            'idle' if state.endswith('idle') else 'travel')
        source_name=definition['idle']
        if slug=='vaporeon':
            source_name='animation.vaporeon.minemon_swim'
        elif slug=='scyther':
            source_name='animation.scyther.minemon_walk'
        elif band>0 and slug not in ('poliwag','porygon'):
            source_name=definition['walk']
        animation=pose_at_start(animations[source_name])
        animation.update(loop=True,animation_length=(3,1.2,.70)[band])
        for key in ('sound_effects','particle_effects','timeline'):
            animation.pop(key,None)
        if slug=='poliwag':
            poliwag(animation,band)
        elif slug in ('krabby','kingler'):
            crab(animation,band,slug=='kingler')
        elif slug=='kabuto':
            kabuto(animation,band)
        elif slug=='kabutops':
            kabutops(animation,band)
        elif slug=='vaporeon':
            vaporeon(animation)
        elif slug=='porygon':
            porygon(animation,band)
        else:
            scyther(animation)
        unknown=animation['bones'].keys() - set(animations[source_name]['bones']) - bones
        if unknown:
            raise ValueError(f'{slug}/{state} unknown joints: {sorted(unknown)}')
        animations[name]=animation
