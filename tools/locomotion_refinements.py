"""Articulate existing Minemon rigs without adding joints or changing their meshes."""

from copy import deepcopy

from legendary_animations import banking, rotate, set_track, slide, wave


def seel(clip, state, effort):
    water = state.startswith('water_')
    rate = ((.54,.84,1.27) if water else (.38,.82,1.21))[effort]
    drive = ((6,24,34) if water else (4,14,20))[effort]
    # Seel draws its front flippers back on land. In water the body and the
    # forked tail pass the stroke rearwards, with the front limbs stabilizing.
    rotate(clip, 'body', x=wave(drive*.20,rate,-29), z=wave(drive*.10,rate))
    slide(clip, 'body', y=wave((.16,.60,.83)[effort]*(.68 if water else 1),rate,-73))
    rotate(clip, 'neck', x=wave(-drive*.31,rate,-60))
    rotate(clip, 'head', x=wave(drive*.25,rate,-101))
    for index, joint in enumerate(('tail','tail2','tail3')):
        rotate(clip,joint,x=wave(drive*(.30+index*.17),rate,-35-index*44))
    for side, mirror in (('left',1),('right',-1)):
        rotate(clip,f'arm_{side}',x=wave(drive*(.24 if water else .81),rate,-13),
               z=wave(mirror*drive*.21,rate,-42))
        rotate(clip,f'arm_{side}2',y=wave(mirror*drive*.42,rate,-66))
        rotate(clip,f'flipper_{side}',z=wave(mirror*drive*.39,rate,-109))


def muk(clip, state, effort):
    rate = (.31,.54,.86)[effort]
    drive = (1.4,4.6,7.2)[effort]
    # Move the base in a pressure wave. There are no feet to cycle.
    for joint, phase in (('body_base_front',15),('body_base_left',-45),('body_base_back',-111),
                         ('body_base_right',-183),('body_base_back2',-154)):
        slide(clip,joint,y=wave(.13*drive,rate,phase),z=wave(.10*drive,rate,phase-45))
    rotate(clip,'body2',x=wave(drive,rate,-63),z=wave(drive*.61,rate,-111))
    rotate(clip,'head2',x=wave(-drive*.60,rate,-92))
    rotate(clip,'arm_left',z=wave(drive*.77,rate,-102))
    rotate(clip,'arm_right',z=wave(-drive*.95,rate,-135))
    rotate(clip,'slime_right2',x=wave(drive*.66,rate,-152))


def bone_carrier(clip, effort, heavy):
    rate = ((.32,1.01,1.55) if heavy else (.49,1.36,1.96))[effort]
    stride = ((1.6,18,28) if heavy else (1.8,21,34))[effort]
    lift = ((.20,.51,.94) if heavy else (.15,.72,1.03))[effort]
    slide(clip,'body',y=wave(lift,2*rate,-90))
    rotate(clip,'body',z=wave(stride*(.17 if heavy else .11),rate,-30))
    rotate(clip,'torso',y=wave(stride*(.25 if heavy else .17),rate,120))
    rotate(clip,'head',x=wave(-stride*.14,rate,-61))
    rotate(clip,'tail',y=wave(stride*.42,rate,-72))
    rotate(clip,'tail2',y=wave(stride*.35,rate,-125))
    if heavy:
        rotate(clip,'tail3',x=wave(stride*.21,rate,-154))
    for side, mirror in (('left',1),('right',-1)):
        advance = mirror*stride
        rotate(clip,f'{side}_leg',x=wave(advance,rate))
        rotate(clip,f'{side}_foot',x=wave(-advance*.62,rate,-31))
        rotate(clip,f'{side}_upper_arm',x=wave(-advance*(.28 if heavy else .44),rate,-28))
    rotate(clip,'bone_right_upper_arm',x=wave(stride*(.28 if heavy else .44),rate,-28))


def tangela(clip, state, effort):
    rate, stride = ((.45,2),(1.52,19),(2.15,29))[effort]
    rotate(clip,'body',z=wave(stride*.25,rate,99),y=wave(stride*.11,rate,130))
    slide(clip,'body',y=wave((.11,.45,.73)[effort],2*rate,-78))
    for joint, sign in (('leftfoot',1),('rightfoot',-1)):
        rotate(clip,joint,x=wave(sign*stride,rate))
        slide(clip,joint,z=wave(sign*stride*.029,rate,25))


def jynx(clip, state, effort):
    # The rig has no feet. The dress hem and shoulders show lateral weight
    # transfer, with delayed hair and forearm motion.
    rate, sway = ((.33,2.6),(1.00,11),(1.48,16))[effort]
    slide(clip,'body',y=wave((.17,.33,.61)[effort],2*rate,-89))
    rotate(clip,'torso',z=wave(sway*.47,rate,-24),y=wave(sway*.39,rate,37))
    rotate(clip,'dress_front',x=wave(sway*.72,rate,-65))
    rotate(clip,'dress_back',x=wave(-sway*.59,rate,-91))
    rotate(clip,'head',z=wave(-sway*.29,rate,-51))
    for side, sign in (('left',1),('right',-1)):
        rotate(clip,f'dress_{side}',z=wave(sign*sway*.63,rate,-71))
        rotate(clip,f'arm_{side}',x=wave(sign*sway*.88,rate,-36))
        rotate(clip,f'hand_{side}',x=wave(-sign*sway*.45,rate,-84))
        rotate(clip,f'hair_front_{side}',z=wave(sign*sway*.27,rate,-103))
        rotate(clip,f'hair_front_{side}2',z=wave(sign*sway*.20,rate,-143))


def magmar(clip, state, effort):
    rate, stride = ((.46,2.5),(1.26,24),(1.83,37))[effort]
    rotate(clip,'body',z=wave(stride*.14,rate,-10))
    slide(clip,'body',y=wave((.14,.56,.91)[effort],rate*2,-83))
    rotate(clip,'torso',y=wave(stride*.20,rate,132))
    rotate(clip,'neck',x=wave(-stride*.16,rate,-70))
    for side, sign in (('left',1),('right',-1)):
        rotate(clip,f'leg_{side}',x=wave(sign*stride,rate))
        rotate(clip,f'leg_{side}2',x=wave(-sign*stride*.53,rate,-40))
        rotate(clip,f'foot_{side}',x=wave(sign*stride*.34,rate,-66))
        rotate(clip,f'arm_{side}',x=wave(-sign*stride*.43,rate,-27))
        rotate(clip,f'elbow_frill_{side}',y=wave(sign*stride*.24,rate,-85))
    for index, joint in enumerate(('tail','tail2','tail3','tail4')):
        rotate(clip,joint,y=wave(stride*(.15+index*.06),rate,-62-index*35))


GROUND = {'seel':seel,'muk':muk,'cubone':lambda c,s,e:bone_carrier(c,e,False),
          'marowak':lambda c,s,e:bone_carrier(c,e,True),'tangela':tangela,'jynx':jynx,'magmar':magmar}


def arceus(clip, state, band):
    rate = (.52,.74)[band]
    tuck = (4.5,10)[band]
    rotate(clip,'body1',x=wave(2.2,rate,-48),z=banking(-.35))
    rotate(clip,'neck2',x=wave(-2.4,rate,-83))
    rotate(clip,'head',x=wave(-1.8,rate,-95))
    for index, leg in enumerate(('leg1','leg2','leg3','leg4')):
        sign = 1 if index < 2 else -1
        rotate(clip,leg,x=f'{sign*tuck:g}+{wave(3.7,rate,-31*index)}')
        rotate(clip,leg+'_1',x=f'{-sign*tuck*.5:g}+{wave(2.6,rate,-31*index-51)}')
    for index, joint in enumerate(('hair','hair1','hair2','hair3','hair4','hair5','hair6',
                                    'tail','tail1','tail2','tail3','tail4')):
        rotate(clip,joint,y=wave(2.1+index*.15, rate*.69,-27*index))


def rayquaza(clip, state, band):
    rate, crest = ((.52, 4),(.75,6.2),(1.02,5.1))[band]
    chain = ('segment1','segment',*(f'segment{i}' for i in range(2,15)),
             'tail1','tail','tail2','tail3','tail4')
    for index,joint in enumerate(chain):
        rotate(clip,joint,x=wave(crest*.41,rate,-24*index-51),
               y=wave(crest*(.57+.032*index),rate,-28*index))
    rotate(clip,'neck',y=wave(-3.2,rate,-32),z=banking(-.37))
    rotate(clip,'neck3',x=wave(-4.0,rate,-61),y=wave(-3.5,rate,-71))
    rotate(clip,'head',x=wave(3.4,rate,-91))
    # The arms trim the pose while the spine provides propulsion.
    for side, sign in (('left',1),('right',-1)):
        set_track(clip,f'arm_{side}','rotation',(wave(3,rate,-38),0,wave(sign*(7-band),rate,-88)))


def phione(clip, state, band):
    rate, stroke = ((.62,8),(1.22,26),(1.81,37))[band]
    for side, sign in (('left',1),('right',-1)):
        rotate(clip,f'{side}_arm',y=wave(sign*stroke*.32,rate,-47*sign),
               z=wave(sign*stroke,rate,36*sign))
    rotate(clip,'head',x=wave(-stroke*.16,rate,-69))
    rotate(clip,'top_hair',y=wave(stroke*.36,rate,-97))
    rotate(clip,'bot_hair',y=wave(stroke*.46,rate,-143),x=wave(stroke*.19,rate,-173))


def manaphy(clip, state, band):
    rate, stroke = ((.48,8),(.93,31),(1.38,39))[band]
    rotate(clip,'head',x=wave(-stroke*.18,rate,-60))
    for side, mirror in (('left',1),('right',-1)):
        rotate(clip,f'{side}_arm',x=wave(stroke*.73,rate,21),
               z=wave(mirror*stroke*.48,rate,-44))
        rotate(clip,f'{side}_leg',x=wave(stroke*.38,rate,-149))
        rotate(clip,f'{side}_top_hair',z=wave(mirror*stroke*.30,rate,-89))
        rotate(clip,f'{side}_bot_hair',z=wave(mirror*stroke*.20,rate,-129))


def prepare_reviewed_locomotion(data, geometry, definition):
    slug = definition['slug']
    animations = data['animations']
    bones = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    if slug in GROUND:
        states = ('ground_idle','ground_walk','visual_ground_run')
        for index, state in enumerate(states):
            name = definition['authoredLocomotion'][state]
            source = deepcopy(animations[definition['idle']])
            source.update(animation_length=(4,1.2,.8)[index],loop=True)
            for key in ('sound_effects','particle_effects','timeline'):
                source.pop(key,None)
            GROUND[slug](source,state,index)
            unknown = source['bones'].keys() - bones
            if unknown:
                raise ValueError(f'{slug}/{state} unknown joints: {sorted(unknown)}')
            animations[name] = source
        if slug == 'seel':
            for band,state in enumerate(('water_idle','water_swim','water_fast')):
                source = deepcopy(animations[definition['idle']])
                source.update(animation_length=(3,1.3,.8)[band],loop=True)
                for key in ('sound_effects','particle_effects','timeline'):
                    source.pop(key,None)
                seel(source,state,band)
                animations[definition['authoredLocomotion'][state]] = source
        return

    refinements = {
        'arceus':(arceus,('air_fly','air_fast')),
        'rayquaza':(rayquaza,('air_idle','air_fly','air_fast')),
        'phione':(phione,('water_idle','water_swim','water_fast')),
        'manaphy':(manaphy,('water_idle','water_swim','water_fast')),
    }
    if slug in refinements:
        builder, states = refinements[slug]
        for band, state in enumerate(states):
            clip = animations[definition['clips'][state]]
            original = set(clip['bones'])
            builder(clip,state,band)
            unknown = clip['bones'].keys() - original - bones
            if unknown:
                raise ValueError(f'{slug}/{state} unknown joints: {sorted(unknown)}')
