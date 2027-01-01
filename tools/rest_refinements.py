"""Small secondary motions on retained idle poses selected by the in-game audit."""

from dataclasses import dataclass

from legendary_animations import wave


@dataclass(frozen=True)
class Joint:
    name: str
    axis: int
    degrees: float
    frequency: float
    lag: float = 0


def x(name, degrees, frequency, lag=0):
    return Joint(name,0,degrees,frequency,lag)


def y(name, degrees, frequency, lag=0):
    return Joint(name,1,degrees,frequency,lag)


def z(name, degrees, frequency, lag=0):
    return Joint(name,2,degrees,frequency,lag)


GROUND_IDLE = {
    'umbreon': (x('torso3',1.5,.33),z('ear_right2',-2.6,.52,-71),y('tail3',4.2,.38,-94),y('head',1.9,.27,36)),
    'smoochum': (x('torso2',2.2,.48),z('head',2.9,.37,-29),x('hair',2.4,.54,-73),x('arm_right',3.3,.48,-96)),
    'larvitar': (x('torso',1.9,.41),y('head',2.6,.29,53),x('arm_left',2.9,.45,-61),y('tail',4.0,.43,-103)),
    'pupitar': (x('body',1.45,.27),z('body',1.2,.22,61)),
    'wurmple': (x('torso',1.8,.54),x('torso2',2.6,.53,-53),x('neck',-1.7,.53,-95),x('tail',3.5,.53,-117)),
    'silcoon': (x('torso',1.4,.35),z('body',1.45,.23,-55)),
    'cascoon': (z('torso',1.45,.30,36),x('body',1.3,.24,-81)),
    'whismur': (x('torso',2.5,.49),z('ear_right2',4.2,.62,-59),z('ear_left2',-3.1,.54,-91)),
    'loudred': (x('torso',2.1,.39),x('jaw',2.6,.37,-38),z('ear_left',3.9,.48,-96),x('arm_left',3.5,.40,-117)),
    'exploud': (x('torso',1.7,.26),x('neck',2.1,.27,-49),x('jaw',2.3,.31,-73),
                 y('tail_left2',3.5,.34,-83),y('tail_right2',-2.9,.34,-106)),
    'mawile': (x('torso',1.6,.34),y('head',2.8,.41,49),x('hair',3.4,.35,-72),x('arm_left2',2.2,.45,-109)),
    'lairon': (x('torso',1.5,.32),x('neck',-1.8,.32,-62),y('tail2',3.3,.38,-129)),
    'trapinch': (x('torso',1.6,.43),x('neck',2.3,.41,-33),y('head',2.8,.51,-62)),
    'vibrava': (x('torso',1.5,.49),x('head',-1.7,.45,-35),y('tail2',3.8,.48,-73),z('tail_fin_left',3.3,.47,-114)),
    'snorunt': (z('body',2.3,.61),x('torso',2.1,.53,-40),x('leg_left',1.42,.61,-93)),
    'regirock': (z('torso',1.22,.27),x('arm_left2',1.55,.34,-83),x('arm_right2',1.47,.28,-135)),
    'registeel': (x('chest',1.15,.30),x('arm_left3',1.55,.27,-61),z('arm_right2',1.34,.24,-115)),
    'burmy': (z('body',1.6,.39),x('leg_left2',2.1,.51,-51),x('leg_right3',1.8,.44,-106)),
    'wormadam': (x('chest',1.53,.41),z('ear_right3',2.2,.35,-66),z('ear_left4',-2.0,.35,-98)),
    'abomasnow': (x('torso2',1.56,.28),x('arm_right2',2.2,.32,-54),y('tail_spikes',2.9,.35,-112)),
    'gliscor': (x('torso',1.7,.34),y('head',2.5,.28,50),y('tail_segment_3',4.0,.36,-88),x('tail_segment_end',3.1,.38,-123)),
    'regigigas': (x('chest',1.23,.19),y('head',1.46,.24,54),x('arm_right2',1.72,.27,-66),z('arm_left2',1.49,.23,-139)),
    'pansage': (x('torso',2.1,.48),z('hair',3.9,.48,-61),y('tail_tip_left',3.9,.63,-102),x('arm_left',2.8,.55,37)),
    'simisage': (x('torso2',1.7,.41),y('head',2.7,.33,71),y('tail4',4.1,.39,-92),z('hair',2.0,.41,-138)),
    'pansear': (z('torso',1.8,.52),x('hair',4.0,.61,-43),y('tail3',4.6,.53,-88),z('ear_right',-3.0,.62,-137)),
    'simisear': (x('torso',1.9,.36),x('arm_right2',3.1,.42,-39),z('tail_fluff2',4.4,.44,-82),y('tail_tip',4.8,.47,-119)),
    'panpour': (x('torso',2.0,.44),z('head',2.3,.37,57),z('ear_left',3.1,.51,-72),y('tail_tip_center',4.1,.43,-116)),
    'simipour': (x('torso2',1.6,.37),x('hair',2.7,.40,-58),y('tail5',4.1,.43,-95),z('arm_left2',2.8,.38,-132)),
    'zorua': (x('torso',1.7,.46),z('ear_left',3.7,.73,-55),y('head',3.4,.43,59),y('tail_end',4.7,.52,-108)),
    'nidoqueen': (x('torso',2.0,.36),x('head',-1.8,.32,-47),y('tail2',3.8,.29,-71),y('tail3',4.8,.29,-116)),
    'jigglypuff': (x('body',1.9,.48),z('hair',2.9,.53,-32),z('ear_right2',-2.9,.61,-68),
                   x('arm_left2',2.1,.45,-103)),
    'wigglytuff': (x('torso2',1.8,.40),x('neck',-1.6,.39,-42),z('ear_left3',3.6,.53,-70),
                   z('ear_right2',-2.9,.47,-97)),
    'quagsire': (x('torso',1.9,.33),x('head',-1.7,.30,-60),y('tail',3.1,.33,-76),y('tail2',3.9,.33,-125)),
    'grovyle': (x('torso2',1.5,.38),x('neck2',-1.7,.34,-47),z('leaf',3.2,.56,-47),y('tail_left2',3.6,.41,-93),
                 y('tail_right2',-3.0,.37,-135)),
    'sceptile': (x('torso2',1.4,.31),x('neck2',-1.7,.30,-54),y('tail2',3.8,.35,-86),y('tail5',4.6,.35,-142)),
    'combusken': (x('torso',2.3,.46),y('head',3.6,.51,33),z('arm_left',2.6,.62,-42),x('tail2',3.2,.49,-93)),
    'aggron': (x('torso2',1.36,.27),x('neck',-1.4,.27,-63),x('hood',1.4,.35,-48),y('tail3',4.2,.29,-136)),
    'zangoose': (x('torso2',1.7,.42),z('ear_right',-3.1,.71,-65),x('arm_right2',2.4,.55,-36),
                  y('tail4',4.8,.48,-109)),
    'seviper': (x('torso',1.9,.34),y('neck2',2.7,.35,-43),x('head',1.8,.34,-93),
                 y('tail_blade',5.0,.41,-126)),
    'spheal': (x('torso',1.84,.44),z('ear_left',2.6,.58,-67),y('tail2',4.1,.55,-96),
                x('flipper_right',2.3,.48,-114)),
    'walrein': (x('chest',1.6,.30),x('neck2',-1.9,.29,-60),z('flipper_left',2.2,.41,-87),
                 y('tail_fins',3.1,.34,-126)),
    'electivire': (x('torso',1.55,.38),x('head',-1.5,.31,-46),z('arm_right2',2.4,.48,-59),
                    y('tail_left4',4.2,.56,-68),y('tail_right5',-4.6,.48,-131)),
    'magmortar': (x('torso',1.62,.34),y('head',2.7,.38,29),z('arm_left3',2.4,.43,-68),
                   x('arm_right3',3.0,.40,-102),x('tail2',3.3,.46,-146)),
    'samurott': (x('chest',1.7,.29),x('neck2',-1.7,.29,-52),y('head',2.3,.26,58),y('tail2',3.8,.35,-106)),
    'servine': (x('neck',1.5,.44),y('head',2.7,.39,52),x('arm_right2',2.6,.53,-56),
                 y('tail_leaf_middle2',5.2,.49,-107)),
    'deerling': (x('torso2',1.5,.43),z('ear_left2',4.1,.61,-52),y('tail2',3.4,.55,-97),
                  y('head',2.7,.35,33)),
    'sawsbuck': (x('torso2',1.5,.29),x('neck2',-1.8,.29,-62),z('ear_right',-3.4,.53,-105),
                  y('tail1',3.7,.40,-127)),
    'fraxure': (x('chest',1.8,.38),y('head',2.6,.32,21),x('arm_right',2.4,.46,-59),
                 y('tail3',4.6,.45,-107),x('tail4',3.1,.45,-144)),
    'beartic': (x('torso2',1.7,.28),x('front_fluff',2.1,.31,-78),y('head',2.3,.27,70)),
    'malamar': (x('torso',1.6,.33),y('neck',2.4,.32,16),y('tail2',4.6,.41,-68),
                 z('tail3',3.9,.40,-108)),
    'zygarde': (x('body2',1.6,.30),y('neck2',2.2,.36,-54),y('tail2',3.6,.36,-91),y('tail3',4.2,.36,-134)),
    'ninetales': (x('chest',1.7,.31),y('tail_middle3',4.1,.28,-64),y('tail_left1_3',3.4,.28,-102),
                  z('ear_right',2.1,.69,-27)),
    'eevee': (x('torso2',1.6,.39),x('neckfur_front',1.4,.39,-49),z('ear_left',3.6,.63,58),
              z('ear_right',-2.6,.54,-75),y('tail3',4.7,.44,-91)),
    'meowth': (x('torso',2.2,.43),z('ear_right',3.4,.62,-72),y('head',2.3,.31,41),y('tail3',7.2,.54,-91)),
    'persian': (x('torso',1.4,.28),z('ear_left',3.4,.62,-83),y('tail4',3.8,.37,-77),y('tail6',5.1,.37,-132)),
    'growlithe': (x('torso',2.0,.46),x('chest_fluff_front',2.4,.46,-62),z('ear_left',3.0,.67,30),
                   y('tail2',5.3,.65,-107)),
    'espeon': (x('torso3',1.4,.35),y('ear_left',2.4,.61),y('ear_right',-2.4,.54,-42),
                y('tail2',3.3,.33,-32),z('tail_left2',3.7,.33,-81),z('tail_right2',-3.3,.33,-117)),
    'leafeon': (x('torso2',1.8,.36),z('neck_leaf2',2.9,.47,-63),x('ear_left',3.3,.53,-11),
                 z('tail3',5.3,.36,-72),z('tail4',4.1,.36,-108)),
    'glaceon': (x('torso',1.5,.30),y('head',2.4,.29,69),z('hair_left3',3.2,.38,-57),
                 z('hair_right3',-2.8,.38,-104),y('tail4',3.9,.33,-137)),
    'sylveon': (x('torso2',1.4,.39),y('head',2.3,.31,-42),z('ribbon_ear_left4',3.7,.42,-55),
                 z('ribbon_ear_right5',-4.5,.44,-100),y('ribbon_neck_left5',3.8,.37,-128),
                 y('ribbon_neck_right6',-3.3,.40,-148)),
    'shinx': (x('torso2',2.4,.48),z('ear_left',3.5,.65),y('tail_2',5.5,.56,-54),
               y('tail_3',6.0,.56,-95)),
    'luxio': (x('neck',1.4,.41),z('head_fluff_top',2.1,.43,-71),z('ear_right',-3.2,.54),
               y('tail3',4.7,.44,-91),y('tail4',5.0,.44,-136)),
    'luxray': (x('torso3',1.4,.27),x('neck',1.3,.30,-57),z('ear_left',2.1,.54,-74),
                y('tail5',3.8,.31,-103),y('tail7',4.6,.31,-151)),
    'sentret': (x('torso',1.3,.44),z('ear_right2',3.2,.62,-31),x('tail2',3.4,.35,-67),x('tail4',4.6,.35,-107)),
    'togepi': (z('body',2.3,.41),x('head',2.1,.37,-35),x('arm_left',3.8,.53,-84),x('arm_right',-2.7,.42,-118)),
    'gligar': (z('torso',1.9,.34),y('head',2.3,.28),x('tail_segment_2',3.8,.38,-51),
                y('tail_end',5.2,.38,-100)),
    'delibird': (x('chest',2.1,.42),x('neck',-2.7,.38,-43),z('arm_left2',2.9,.48,-65),
                  y('tail5',3.1,.31,-99)),
    'houndour': (x('torso',2.0,.47),z('ear_right',-3.8,.73,-59),y('head',2.2,.42,26),y('tail',4.7,.47,-91)),
    'houndoom': (x('torso2',1.5,.32),y('head',2.1,.26),z('tail3',3.2,.36,-51),y('tail7',4.2,.36,-128)),
    'starly': (x('torso',2.1,.48),x('neck',-2.6,.43,-31),y('head',4.1,.61,33),
                x('tail',3.1,.52,-87),z('wing_closed_left2',1.6,.42,-104)),
    'staravia': (x('torso2',1.6,.41),y('head',3.0,.45,63),x('tail_middle',3.4,.44,-85),
                  z('wing_closed_right2',-1.9,.39,-109)),
    'lugia': (x('torso2',1.7,.29),x('neck',-2.1,.29,-61),x('head',1.7,.29,-96),
               x('tail2',3.6,.34,-118),z('wing_folded_left2',1.8,.31,-127)),
    'hooh': (x('torso2',1.7,.33),x('neck2',-2.1,.33,-64),y('head',2.7,.28),
              x('tail_feathers',2.9,.34,-105),z('wing_folded_right2',-2.3,.32,-101)),
    'marill': (x('torso',2.0,.48),z('ear_left',3.9,.54,-23),y('tail2',4.3,.46,-55),
                z('tail6',3.1,.46,-103)),
    'azumarill': (x('torso',1.6,.39),z('ear_left2',3.5,.45,-56),z('ear_right2',-3.1,.43,-83),
                   x('tail4',3.9,.41,-86),z('tail7',3.8,.41,-132)),
}

WATER_IDLE = {
    'marill': (x('torso',2.1,.49),y('tail',3.4,.64,-45),y('tail2',4.7,.64,-92),x('arm_left',4.1,.63)),
    'azumarill': (x('torso',2.0,.38),y('tail3',5.2,.53,-60),y('tail6',5.5,.53,-115),
                   x('arm_right',4.7,.52,90),z('ear_left2',3.1,.51,-99)),
    'kingdra': (z('dorsal_fin',6.6,1.43),x('neck2',2.1,.53,-49),y('tail2',3.8,.52,-75),
                 y('tail4',4.0,.52,-127)),
    'whiscash': (z('fin_left2',4.8,.73),z('fin_right2',-4.0,.67,-29),x('jaw',1.9,.58),
                   y('tail2',4.3,.53,-74),y('tail4',3.8,.53,-128)),
}
SLEEP = {
    'raticate': (x('torso',1.5,.37),y('tail4',1.3,.31,-88)),
    'sandslash': (x('torso2',1.44,.28),x('tail2',1.34,.26,-100)),
    'nidoqueen': (x('torso',1.4,.31),x('tail3',1.25,.29,-106)),
    'clefairy': (x('torso',1.53,.36),z('tail2',1.27,.32,-72)),
    'jigglypuff': (x('body',1.42,.40),x('hair',1.28,.40,-66)),
    'wigglytuff': (x('torso2',1.53,.34),z('ear_left3',1.30,.33,-87)),
    'golbat': (x('torso',1.32,.32),z('ear_right',1.21,.36,-59)),
    'paras': (x('body',1.36,.36),x('arm_left',1.22,.32,-80)),
    'parasect': (x('torso',1.33,.29),x('arm_right',1.21,.27,-102)),
    'psyduck': (x('torso',1.41,.37),x('neck',-1.20,.37,-61),y('tail2',1.36,.33,-93)),
    'golduck': (x('chest',1.40,.31),y('tail3',1.39,.30,-90)),
    'growlithe': (x('torso',1.56,.36),x('chest_fluff_front',1.28,.36,-67),y('tail2',1.32,.33,-104)),
    'poliwhirl': (x('torso',1.53,.34),z('arm_left2',1.21,.34,-76)),
    'seel': (x('neck',1.55,.29),x('tail3',1.29,.30,-95),z('flipper_left2',1.23,.32,-114)),
    'muk': (x('body2',1.51,.25),x('arm_right3',1.26,.28,-77)),
    'cubone': (x('torso',1.4,.38),y('tail2',1.31,.35,-105)),
    'marowak': (x('torso',1.43,.32),x('tail3',1.24,.30,-103)),
    'tangela': (x('body',1.26,.34),z('body',1.2,.26,-81)),
    'jynx': (x('torso',1.41,.30),x('dress_front',1.24,.30,-67),z('hair_front_left2',1.27,.33,-111)),
    'magmar': (x('torso',1.52,.33),x('tail4',1.33,.31,-93)),
    'jolteon': (x('torso3',1.47,.36),z('ear_left',1.27,.36,-92)),
    'flareon': (x('torso2',1.58,.28),y('tail5',1.41,.31,-99)),
    'crobat': (x('body',1.31,.28),z('ear_left',1.23,.32,-69)),
    'elekid': (x('torso',1.48,.39),x('arm_right2',1.30,.35,-81)),
    'wurmple': (x('torso2',1.52,.38),x('tail',1.32,.35,-77)),
    'silcoon': (x('torso',1.32,.26),z('body',1.20,.23,-83)),
    'beautifly': (x('torso',1.33,.32),x('head',-1.20,.32,-66)),
    'cascoon': (z('torso',1.32,.24),x('body',1.21,.27,-105)),
    'dustox': (x('torso',1.31,.29),x('head',-1.22,.30,-73)),
    'zangoose': (x('torso2',1.46,.30),y('tail4',1.40,.33,-105)),
    'yamask': (x('torso',1.36,.33),y('tail3',1.43,.30,-101)),
    'cofagrigus': (x('torso',1.34,.24),z('body',1.20,.22,-98)),
    'terrakion': (x('body1',1.48,.28),x('tail',1.19,.28,-86)),
    'ninetales': (x('chest',1.7,.25),x('tail_middle5',1.21,.25,-79)),
    'eevee': (x('torso2',1.5,.35),x('neckfur_front',1.24,.35,-52),x('tail4',1.4,.30,-93)),
    'meowth': (x('torso',1.57,.36),x('tail3',1.4,.34,-96)),
    'persian': (x('torso',1.23,.26),y('tail6',1.22,.26,-123)),
    'lugia': (x('torso2',1.48,.24),x('neck',1.18,.24,-59),x('tail2',1.2,.27,-109)),
    'hooh': (x('torso2',1.44,.26),x('neck2',1.1,.26,-67),x('tail_feathers',1.7,.26,-116)),
    'marill': (x('torso',1.6,.37),x('tail5',1.3,.37,-80)),
    'azumarill': (x('torso',1.43,.32),x('tail7',1.29,.32,-108)),
}


def animate_track(track, joint):
    if isinstance(track,dict):
        return {time: animate_track(frame,joint) if time not in {'lerp_mode','easing'} else frame
                for time,frame in track.items()}
    values = list(track)
    values[joint.axis] = f'({values[joint.axis]})+({wave(joint.degrees,joint.frequency,joint.lag)})'
    return values


def apply_rest_refinements(data, geometry, definition):
    slug = definition['slug']
    animations = data['animations']
    bones = {bone['name'] for mesh in geometry['minecraft:geometry'] for bone in mesh['bones']}
    for state, profile in (('ground_idle',GROUND_IDLE),('water_idle',WATER_IDLE),('night_sleep',SLEEP)):
        if slug not in profile:
            continue
        if state == 'night_sleep':
            clip_name = f'animation.{slug}.minemon_night_sleep'
        else:
            clip_name = definition['clips'].get(state,definition['idle'])
        clip = animations[clip_name]['bones']
        for joint in profile[slug]:
            if joint.name not in bones:
                raise ValueError(f'{slug}/{state}: unknown bone {joint.name}')
            channels = clip.setdefault(joint.name,{})
            channels['rotation'] = animate_track(channels.get('rotation',[0,0,0]),joint)
