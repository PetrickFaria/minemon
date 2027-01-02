#!/usr/bin/env python3
"""Adapt copied runtime animations to GeckoLib 3; original assets remain intact."""
import json,re,sys,struct,zlib
from pathlib import Path
root=Path(sys.argv[1])
count=0
preview_bounds={}
from preview_bounds import mesh_bounds
from kanto_animations import prepare_kanto_animations
from flight_refinements import refine_flight
from ground_water_refinements import refine_ground_water
from locomotion_refinements import prepare_reviewed_locomotion
from rest_refinements import apply_rest_refinements
from travel_refinements import prepare_travel_refinements
from legendary_animations import prepare_legendary_animations, separate_zapdos_feather_faces
from avian_refinements import refine_avians
from aerial_quality import refine_aerial_quality
manifest=root/'data/minemon_gen1/runtime_species.json'
definitions={}
if manifest.exists():
 for species in json.loads(manifest.read_text()):
  for definition in (species, *species.get('model_forms', {}).values()):
   definitions[definition['animation'].replace('assets/minemon/', 'assets/minemon_gen1/')]=definition
def add_pose_animation(data, geo, d, name, kind):
 animations=data.setdefault('animations',{})
 if name in animations:return
 clips=d.get('clips',{})
 idle_name=d.get('idle') or clips.get('ground_idle') or clips.get('air_idle')
 source=animations.get(idle_name)
 if not source:return
 animation=json.loads(json.dumps(source));animation['loop']=kind!='physical_attack';animation['animation_length']=0.6 if kind=='physical_attack' else 4.0
 bones={b['name'] for g in geo.get('minecraft:geometry',[]) for b in g.get('bones',[])}
 channels=animation.setdefault('bones',{})
 if kind=='sit':
  root=next((n for n in ('body','torso','torso2') if n in bones),None)
  if root:
   channels.setdefault(root,{})['position']=[0,-1.0,0]
   channels[root]['rotation']=[8,0,0]
  for n in ('leg_left','leg_right','leg_front_left','leg_front_right','leg_back_left','leg_back_right'):
   if n in bones:channels.setdefault(n,{})['rotation']=[24,0,0]
  for n in ('leg_left2','leg_right2','knee_left','knee_right'):
   if n in bones:channels.setdefault(n,{})['rotation']=[-32,0,0]
 elif kind=='sleep':
  root=next((n for n in ('body','torso','torso2') if n in bones),None)
  if root:
   channels.setdefault(root,{})['position']=[0,-1.4,0]
   channels[root]['rotation']=[18,0,0]
  for n in ('eyelid_left','eyelid_right','eyelid','eye_lid'):
   if n in bones:channels.setdefault(n,{})['position']=[0,-2,0]
 elif kind=='physical_attack':
  root=next((n for n in ('torso','body','head','head_ai') if n in bones),None)
  attack_curve={'0.0':{'vector':[0,0,0]},'0.15':{'vector':[-20,0,0]},'0.32':{'vector':[12,0,0]},'0.6':{'vector':[0,0,0]}}
  if root:channels.setdefault(root,{})['rotation']=attack_curve
  for n in ('arm_right','arm_left','forearm_right','forearm_left','leg_right','leg_left','tail'):
   if n in bones:
    angle=-34 if 'right' in n or 'tail' in n else 24
    channels.setdefault(n,{})['rotation']={'0.0':{'vector':[0,0,0]},'0.15':{'vector':[angle,0,0]},'0.32':{'vector':[-angle*0.45,0,0]},'0.6':{'vector':[0,0,0]}}
 animations[name]=animation


def gastly_body_sway(channels,kind,scale):
 """Native Gastly oscillation, centered on the target species' existing pose."""
 import copy
 source=root/'assets/minemon_gen1/animations/gastly_cobblemon_1_8_2/gastly.animation.json'
 native=json.loads(source.read_text())['animations']['animation.gastly.'+('ground_idle' if kind=='air_idle' else 'ground_walk')]['bones']['body']
 body=channels.setdefault('body',{})
 original_position=copy.deepcopy(body.get('position',[0,0,0]))
 original_rotation=copy.deepcopy(body.get('rotation',[0,0,0]))
 for channel,base in (('position',original_position),('rotation',original_rotation)):
  vector=native[channel];values=[]
  for axis in range(3):
   expr=re.sub(r'\bq\.', 'query.',str(vector[axis]))
   center=5 if (channel=='position' and axis==1 or channel=='rotation' and axis==0) else 0
   values.append(f'({base[axis]})+{scale}*(({expr})-{center})')
  body[channel]=values

def compatible_locomotion(data,geo,d):
 """Skeleton-specific new gaits. Every original animation remains byte-equivalent after normal adaptation."""
 import copy
 slug=d['slug'];animations=data['animations']
 def source(name):return copy.deepcopy(animations.get('animation.'+slug+'.'+name,{}))
 def put(kind,clip):animations['animation.'+slug+'.minemon_'+kind]=clip
 def sinus(base,amplitude,freq,phase=0):return f'({base})+{amplitude}*math.sin(query.anim_time*360*{freq}+{phase})'
 if slug in ('eevee','jolteon','flareon','vaporeon','scyther'):
  front='frontleg_' if slug=='vaporeon' else 'front_leg_'
  back='backleg_' if slug=='jolteon' else 'back_leg_'
  joints=[front+'left',front+'right',back+'left',back+'right'] if slug!='scyther' else ['left_upper_leg','right_upper_leg']
  for kind,freq,amp in [('walk',1.6,18),('run',2.7,30)]:
   if slug=='scyther' and kind=='run':continue
   clip=source('ground_idle');clip.update(loop=True,animation_length=1/freq)
   channels=clip.setdefault('bones',{})
   for i,joint in enumerate(joints):
    ch=channels.setdefault(joint,{})
    rotation=ch.get('rotation',[0,0,0]);rotation=list(rotation) if isinstance(rotation,list) else [0,0,0]
    rotation[0]=sinus(rotation[0],amp,freq,0 if i in (0,3) else 180)
    ch['rotation']=rotation
   body=channels.setdefault('body',{});position=body.get('position',[0,0,0]);position=list(position) if isinstance(position,list) else [0,0,0]
   position[1]=sinus(position[1],0.18 if kind=='walk' else 0.32,freq*2)
   body['position']=position
   tail=next((n for n in ('tail1','tail','abdomen') if n in {b['name'] for g in geo['minecraft:geometry'] for b in g['bones']}),None)
   if tail:
    ch=channels.setdefault(tail,{});rot=list(ch.get('rotation',[0,0,0]));rot[1]=sinus(rot[1],4 if kind=='walk' else 7,freq);ch['rotation']=rot
   put(kind,clip)
 if slug in ('meowth','persian'):
  # These two retained rigs have no locomotion clips. Animate their real
  # upper-leg bones with a reciprocal walk/run stride and a small body bob.
  joints={'meowth':['leg_left','leg_right'],
          'persian':['leg_front_left1','leg_front_right1','leg_back_left1','leg_back_right1']}[slug]
  for kind,freq,amp in [('walk',1.5,17),('run',2.5,27)]:
   clip=source('ground_idle');clip.update(loop=True,animation_length=1/freq)
   channels=clip.setdefault('bones',{})
   for i,joint in enumerate(joints):
    if joint not in {b['name'] for g in geo['minecraft:geometry'] for b in g['bones']}:continue
    channels.setdefault(joint,{})['rotation']=[sinus(0,amp,freq,0 if i%2==0 else 180),0,0]
   body=channels.setdefault('body',{})
   body['position']=[0,sinus(0,0.12 if kind=='walk' else 0.2,freq*2),0]
   put(kind,clip)
 if slug=='haunter':
  # The retained Haunter poser has no flight clips and falls back to a static
  # idle while its flying navigator moves. Derive two small, additive gaits
  # from that source pose and animate only bones present in its rig.
  names={b['name'] for g in geo['minecraft:geometry'] for b in g['bones']}
  base=source('ground_idle')
  for kind,bob,roll,freq in (('air_idle',0.16,1.6,0.14),('air_fly',0.24,2.4,0.18)):
   clip=copy.deepcopy(base);clip.update(loop=True,animation_length=1.0/freq)
   channels=clip.setdefault('bones',{})
   gastly_body_sway(channels,kind,0.70)
   clip['animation_length']=4.0 if kind=='air_idle' else 8.0
   for side,sign in (('left',1),('right',-1)):
    for segment,scale in ((1,1.0),(2,0.55)):
     bone=f'hand_{side}{segment}'
     if bone not in names:continue
     ch=channels.setdefault(bone,{})
     r=list(ch.get('rotation',[0,0,0]));
     while len(r)<3:r.append(0)
     r[2]=sinus(r[2],sign*2.2*scale,freq,segment*25);ch['rotation']=r
   for tail,scale in (('tail1',1.0),('tail2',0.65),('tail3',0.4)):
    if tail in names:
     ch=channels.setdefault(tail,{});r=list(ch.get('rotation',[0,0,0]));
     while len(r)<3:r.append(0)
     r[1]=sinus(r[1],2.5*scale,freq,35);ch['rotation']=r
   put(kind,clip)
 if slug=='gengar':
  # Keep Gengar's retained air clips, adding only a gentle floating body/tail
  # rhythm so its existing leg/arm gait does not appear to stop and start.
  names={b['name'] for g in geo['minecraft:geometry'] for b in g['bones']}
  for kind,bob,roll,freq in (('air_idle',0.14,1.2,0.14),('air_fly',0.20,1.8,0.18)):
   clip=animations.get('animation.gengar.'+kind)
   if not clip:continue
   channels=clip.setdefault('bones',{})
   gastly_body_sway(channels,kind,0.60)
   clip['animation_length']=4.0 if kind=='air_idle' else 8.0
   for tail,scale in (('tail',1.0),('tail2',0.65)):
    if tail in names:
     ch=channels.setdefault(tail,{});r=list(ch.get('rotation',[0,0,0]));
     while len(r)<3:r.append(0)
     r[1]=sinus(r[1],3*scale,freq,55);ch['rotation']=r
 if slug in ('articuno','zapdos','moltres','fearow'):
  # Retained air clips contain poses only: the source poser's procedural
  # wing beat is absent in GeckoLib. Add it to the copied air tracks only.
  for kind in ('air_fly','air_idle'):
   clip=animations.get('animation.'+slug+'.'+kind)
   if not clip:continue
   names={b['name'] for g in geo['minecraft:geometry'] for b in g['bones']}
   for side,sign in (('left',1),('right',-1)):
    joint='wing_open_'+side
    if joint not in names:raise ValueError(slug+' missing wing joint '+joint)
    ch=clip.setdefault('bones',{}).setdefault(joint,{})
    rotation=list(ch.get('rotation',[0,0,0]))
    rotation[2]=sinus(rotation[2],sign*32,1.4)
    ch['rotation']=rotation
 if slug=='vaporeon':
  clip=source('ground_idle');clip.update(loop=True,animation_length=1.0)
  channels=clip['bones']
  for i in range(1,7):
   name='tail' if i==1 else 'tail'+str(i)
   ch=channels.setdefault(name,{});rot=list(ch.get('rotation',[0,0,0]));rot[1]=sinus(rot[1],10+i*2,1.0,-i*25);ch['rotation']=rot
  for i,joint in enumerate(('frontleg_left','frontleg_right','back_leg_left','back_leg_right')):
   ch=channels.setdefault(joint,{});rot=list(ch.get('rotation',[0,0,0]));rot[0]=sinus(25,14,1.0,0 if i%2==0 else 180);ch['rotation']=rot
  put('swim',clip)

def native_air_pose_adaptations(data,geo,d):
 """Use each retained bird rig's source pose and animate its actual wing joints."""
 import copy
 slug=d['slug'];animations=data['animations']
 supported=('spearow','fearow','articuno','moltres')
 if slug not in supported:return
 names={b['name'] for g in geo.get('minecraft:geometry',[]) for b in g.get('bones',[])}
 for kind,freq,amplitude in (('air_idle',0.9,14),('air_fly',1.4,30)):
  if slug in ('spearow','fearow'):
   source_name='animation.'+slug+('.air_idle' if slug=='fearow' else '.ground_idle')
   source=animations.get(source_name)
   if not source:raise ValueError(slug+' is missing its inspected source pose '+source_name)
  else:
   source_name='animation.'+slug+'.'+kind
   source=animations.get(source_name)
   if not source:raise ValueError(slug+' is missing its original flight clip '+source_name)
  clip=copy.deepcopy(source);clip.update(loop=True,animation_length=1.0/freq)
  channels=clip.setdefault('bones',{})
  if slug=='spearow':
   # Pidgey's actual active tracks: 540 degrees/s = 1.5 wingbeats/s.
   # Both rigs have matching body/torso and three-segment open-wing chains.
   # Copy their timing, amplitude and phase; retain Spearow's own geometry,
   # bind rotations, neck/head anatomy, ground clips and folded night rig.
   pidgey_path=globals()['root']/'assets/minemon_gen1/animations/pidgey_cobblemon_1_8_2/pidgey.animation.json'
   reference=json.loads(pidgey_path.read_text())['animations']['animation.pidgey.'+kind]
   def normalize_reference(v):
    if isinstance(v,str):return re.sub(r'\bq\.', 'query.',v)
    if isinstance(v,list):return [normalize_reference(x) for x in v]
    if isinstance(v,dict):return {k:normalize_reference(x) for k,x in v.items()}
    return v
   reference=normalize_reference(reference)
   clip['animation_length']=reference['animation_length']
   for bone in ('body','torso','wing_open_left','wing_open_left2','wing_open_left3',
                'wing_open_right','wing_open_right2','wing_open_right3'):
    if bone not in names:raise ValueError('Spearow missing mapped Pidgey joint '+bone)
    channels[bone]=copy.deepcopy(reference['bones'][bone])
   # Its torso bind pitch differs by five degrees from Pidgey's.
   channels['torso']['rotation'][0]='5+('+str(channels['torso']['rotation'][0])+')'
   for leg in ('leg_left','leg_right'):
    if leg in names:channels.setdefault(leg,{})['rotation']=[0,0,0]
   if 'wings_open' in names:channels.setdefault('wings_open',{})['scale']=[1,1,1]
   if 'wings_closed' in names:channels.setdefault('wings_closed',{})['scale']=[0,0,0]
  elif slug=='fearow':
   # Fearow's only original flying clip points the head down and splays both
   # legs. Retain its air rig and wing keys, then straighten the head chain and
   # lower the feet without changing model geometry.
   pose={'body':[-22,0,0],'torso':[5,0,0],'neck':[-33,0,0],
         'neck_2':[0,0,0],'neck3':[0,0,0],'head':[-15,0,0],
         'leg_left':[-5,0,-5],'leg_right':[-5,0,5]}
   for bone,rotation in pose.items():
    if bone in names:channels.setdefault(bone,{})['rotation']=rotation
  if slug=='fearow':
   for side,sign in (('left',1),('right',-1)):
    root='wing_open_'+side
    if root not in names:raise ValueError(slug+' missing wing joint '+root)
    rotation=list(channels.setdefault(root,{}).get('rotation',[0,0,0]))
    base=rotation[2];rotation[2]=f'({base})+{sign*amplitude}*math.sin(query.anim_time*360*{freq})'
    channels[root]['rotation']=rotation
  elif slug in ('articuno','moltres'):
   # The imported clips contain static poses for their real articulated wing
   # chains. Preserve every source body/head/leg key and add a staggered beat
   # to each existing open-wing joint so the whole wing moves, not one hinge.
   for side,sign in (('left',1),('right',-1)):
    root='wing_open_'+side
    joints=sorted((n for n in names if n==root or n.startswith(root+'_') or n.startswith(root) and n[len(root):].isdigit()),
                  key=lambda n:(0 if n==root else 1,int(re.search(r'\d+$',n).group()) if re.search(r'\d+$',n) else 0,n))
    if root not in joints:raise ValueError(slug+' missing wing joint '+root)
    for segment,bone in enumerate(joints):
     channel=channels.setdefault(bone,{})
     rotation=list(channel.get('rotation',[0,0,0]))
     while len(rotation)<3:rotation.append(0)
     original=rotation[2]
     scale=1.0 if segment==0 else max(0.22,0.62**segment)
     phase=segment*28
     rotation[2]=f'({original})+{sign*amplitude*scale:.3f}*math.sin(query.anim_time*360*{freq}+{phase})'
     channel['rotation']=rotation
  animations[f'animation.{slug}.minemon_{kind}']=clip
  if slug in ('articuno','moltres'):
   # The source clips are static Bedrock poses; runtime must select these
   # articulated GeckoLib adaptations instead of the frozen originals.
   d.setdefault('clips',{})[kind]=f'animation.{slug}.minemon_{kind}'

def night_sleep_clip(data,geo,d):
 """Keep each source sleeping pose and hold its own closed-eye blink pose."""
 import copy
 clips=d.get('clips',{});animations=data['animations'];slug=d['slug']
 airborne=slug in ('butterfree','beedrill','pidgey','pidgeotto','pidgeot','spearow','fearow','zubat','golbat','venomoth','magnemite','magneton','gastly','haunter','gengar','koffing','weezing','aerodactyl','articuno','zapdos','moltres','mewtwo','mew')
 source=clips.get('air_sleep') if airborne else None
 source=source or clips.get('sleep')
 if slug in ('zapdos', 'mewtwo'):
  source='animation.'+slug+('.ground_idle' if slug=='zapdos' else '.air_idle')
 if source and source.endswith('.minemon_sleep'):source=None
 if slug=='poliwag':source='animation.poliwag.sleep_placeholder'
 # These five species are grounded for night rest. Their flight idle clips
 # include wing motion, so sleep must be based on the real folded ground pose.
 if slug in ('spearow','fearow','articuno','moltres'):
  source=clips.get('ground_idle')
 if source not in animations:source=clips.get('air_idle') if airborne else clips.get('ground_idle')
 source=source or d['idle']
 if slug in ('pidgey','pidgeotto','pidgeot') and clips.get('sleep') in animations:
  # The native ground sleep clips select the tucked-wing rig. Their separate
  # air_sleep clips deliberately keep the wings open for airborne rest.
  source=clips['sleep']
 if slug=='gengar' and clips.get('sit') in animations:
  # Gengar has no native sleep clip; keep the compatible seated pose and
  # hold its own blink's closed-eye bones while it rests on the ground.
  source=clips['sit']
 clip=copy.deepcopy(animations.get(source,{}));clip.update(loop=True,animation_length=4.0)
 channels=clip.setdefault('bones',{})
 blink=animations.get(clips.get('blink'),{}).get('bones',{})
 if slug=='poliwag':blink=animations.get('animation.poliwag.blink_placeholder',{}).get('bones',{})
 # Blink clips hold the source closed pose before their final reopening key.
 def closed(value):
  if isinstance(value,dict):
   if 'vector' in value:return copy.deepcopy(value['vector'])
   # The Eevee line's native blink keyframe stores the closed pose in `pre`
   # and the reopened pose in `post`. Preserve the pre-key pose for sleep.
   if slug in ('eevee','vaporeon','jolteon','flareon') and 'pre' in value:return closed(value['pre'])
   if 'post' in value:return closed(value['post'])
   if 'pre' in value:return closed(value['pre'])
   keys=sorted((float(k),k) for k in value if re.fullmatch(r'[0-9.]+',k))
   if keys:return closed(value[keys[max(0,len(keys)-2)][1]])
  return copy.deepcopy(value)
 for bone,tracks in blink.items():
  for channel,value in tracks.items():
   if channel in ('position','rotation','scale'):
    channels.setdefault(bone,{})[channel]=closed(value)
 if slug=='growlithe':
  # Its retained model reverses the source blink's eyelid naming order.
  channels.setdefault('eyelid_left',{})['position']=[0.1,0,-0.1]
  channels.setdefault('eyelid_right',{})['position']=[-0.1,0,-0.1]
 if slug=='haunter':
  # The retained Haunter rig uses different names than its stripped source
  # blink channels. Reuse its actual closed-lid meshes, not absent bones.
  for side in ('left','right'):
   channels.setdefault('closed_eyelid_'+side,{})['position']=[0,0,-0.15]
   for part in ('half_eye_','full_eye_','pupil_'):
    channels.setdefault(part+side,{})['position']=[0,0,0.2]
 if slug=='fearow':
  for side in ('left','right'):
   channels.setdefault('eyelid_'+side,{})['position']=[0,0,-0.15]
   channels.setdefault('pupil_'+side,{})['position']=[0,0,0.15]
 if slug=='tangela':channels.setdefault('eyelids',{})['position']=[0,0,-0.2]
 if slug in ('butterfree','beedrill','parasect','kakuna'):
  # These rigs have separate eyes but no eyelid/blink track. A held squint
  # affects only that eye assembly, retaining its native colors and UVs.
  channels.setdefault('eyes',{})['scale']=[1,0.10,1]
 # These four rigs have no native sleep/rest clip. Their genuine ground_idle
 # and blink clips are the source pose; fold only existing body/limb joints.
 # Position offsets are in model pixels, so the low posture stays within the
 # existing ground collision and does not change entity dimensions.
 def set_pose(bone,channel,value):
  if bone in {b['name'] for g in geo.get('minecraft:geometry',[]) for b in g.get('bones',[])}:
   channels.setdefault(bone,{})[channel]=copy.deepcopy(value)
 if slug in ('eevee','vaporeon','jolteon','flareon'):
  set_pose('body','position',[0,-1.1,0])
  set_pose('body','rotation',[12,0,0])
  set_pose('torso2','rotation',[5,0,0]);set_pose('torso3','rotation',[-4,0,0])
  set_pose('neck','rotation',[8,0,0]);set_pose('head_angle','rotation',[5,0,0])
  front='frontleg_' if slug=='vaporeon' else 'front_leg_'
  back='backleg_' if slug=='jolteon' else 'back_leg_'
  for side in ('left','right'):
   set_pose(front+side,'rotation',[38,0,0])
   set_pose(('elbow_' if slug=='eevee' else 'elbow_')+side,'rotation',[-62,0,0])
   set_pose(back+side,'rotation',[48,0,0])
   set_pose(('knee_' if slug=='eevee' else 'knee_')+side,'rotation',[-70,0,0])
  # Let Eevee's segmented tail and the evolved tails rest instead of keeping
  # their idle sway; Jolteon's spines and Flareon's fur remain untouched.
  for bone in ('tail','tail1','tail2','tail3','tail4','tail5','tail6'):
   set_pose(bone,'rotation',[8,0,0])
 if slug=='gengar':
  # Sit on the floor with the two articulated leg segments folded forward.
  # This uses the retained joints only; no mesh or hitbox changes are needed.
  set_pose('body','position',[0,-1.2,0]);set_pose('body','rotation',[8,0,0])
  for side in ('left','right'):
   set_pose('leg_'+side,'rotation',[58,0,0])
   set_pose('leg_'+side+'2','rotation',[-72,0,0])
 if slug=='haunter':
  # Native fingers remain byte-equivalent to ground_idle. Positive X turns
  # their forward (-Z) direction downward in GeckoLib's inverted X basis.
  clip['animation_length']=8.0
  set_pose('body','rotation',[0,0,'1.5*math.sin(query.anim_time*360*0.125)'])
  natural=animations[clips['ground_idle']]['bones']
  for side,sign in (('left',1),('right',-1)):
   hand='hand_'+side+'1';rotation=copy.deepcopy(natural[hand]['rotation'])
   rotation[0]=90
   rotation[2]=str(rotation[2])+f'+{sign}*1.2*math.sin(query.anim_time*360*0.125)'
   set_pose(hand,'rotation',rotation)
 if slug=='fearow':
  # Swap the effective old daytime head/neck chain into sleep. The parent
  # chest pitch is 33 degrees different, so compensate at the first neck.
  # GeckoLib negates source X and adds each model's bind rotation.
  set_pose('neck','rotation',[28,0,0])
  set_pose('neck_2','rotation',[10,0,0])
  set_pose('neck3','rotation',[10,0,0])
  set_pose('head','rotation',[85,0,0])
 if slug=='gengar':
  # The short blink covers only the upper lid. Select the retained full
  # closed-eye meshes, positioned just in front of the open eye surface.
  for side in ('left','right'):
   set_pose('closed_eyelid_'+side,'position',[0,0,-0.2])
 # A fallback uses the retained idle pose without generic limb rotations.
 # No source geometry or eye texture is changed.
 animations['animation.'+slug+'.minemon_night_sleep']=clip
 if slug=='vaporeon':
  # Vaporeon remains at the AI-selected safe water depth. Keep a flatter,
  # buoyant body and loose tail for water rest; the land clip stays curled.
  water=copy.deepcopy(clip);water_bones=water.setdefault('bones',{})
  for bone,channel,value in (
   ('body','position',[0,-0.2,0]),('body','rotation',[2,0,0]),
   ('torso2','rotation',[1,0,0]),('torso3','rotation',[0,0,0]),
   ('neck','rotation',[4,0,0]),('head_angle','rotation',[3,0,0]),
   ('frontleg_left','rotation',[18,0,0]),('frontleg_right','rotation',[18,0,0]),
   ('back_leg_left','rotation',[22,0,0]),('back_leg_right','rotation',[22,0,0]),
   ('tail','rotation',[3,0,0]),('tail2','rotation',[4,0,0]),('tail3','rotation',[5,0,0]),
   ('tail4','rotation',[6,0,0]),('tail5','rotation',[6,0,0]),('tail6','rotation',[6,0,0])):
   water_bones.setdefault(bone,{})[channel]=value
  animations['animation.vaporeon.minemon_night_sleep_water']=water
  animations['animation.vaporeon.minemon_night_sleep_land']=copy.deepcopy(clip)

def awake_rest_clips(data,geo,d):
 """Reuse final sleep body tracks verbatim, restoring only awake eye tracks."""
 import copy
 animations=data['animations'];slug=d['slug'];clips=d.get('clips',{})
 idle=animations.get(clips.get('ground_idle',d['idle']),{}).get('bones',{})
 blink=animations.get(clips.get('blink'),{}).get('bones',{})
 eye_bones={b['name'] for g in geo.get('minecraft:geometry',[]) for b in g.get('bones',[])
            if any(k in b['name'].lower() for k in ('eye','lid','pupil'))}
 eye_bones.update(blink)
 for suffix in ('','_water'):
  source='animation.'+slug+'.minemon_night_sleep'+suffix
  if source not in animations:continue
  clip=copy.deepcopy(animations[source]);bones=clip.setdefault('bones',{})
  for bone in eye_bones:
   bones.pop(bone,None)
   if bone in idle:bones[bone]=copy.deepcopy(idle[bone])
  for field in ('sound_effects','particle_effects','timeline'):clip.pop(field,None)
  animations['animation.'+slug+'.minemon_awake_rest'+suffix]=clip

def build_runtime_clips(data,geo,d):
 animations=data.setdefault('animations',{});clips=d.get('clips',{})
 walk_name=d.get('walk')
 run_name=clips.get('ground_run','')
 if run_name.endswith('.minemon_run') and walk_name in animations:
  run=json.loads(json.dumps(animations[walk_name]));run['loop']=True
  def speed(v):
   if isinstance(v,str):return re.sub(r'\b(query|q)\.anim_time\s*\*\s*(\d+(?:\.\d+)?)',lambda m:f'{m.group(1)}.anim_time*{float(m.group(2))*1.35:.6g}',v)
   if isinstance(v,list):return [speed(x) for x in v]
   if isinstance(v,dict):return {k:speed(x) for k,x in v.items()}
   return v
  animations[run_name]=speed(run)
 for key,kind in [('sit','sit'),('sleep','sleep'),('physical_attack','physical_attack')]:
  name=clips.get(key,'')
  if name.endswith('.minemon_'+kind):add_pose_animation(data,geo,d,name,kind)
 flame_name=clips.get('tail_flame','')
 if d.get('tail_flame_animation') and flame_name:
  animations[flame_name]={
   'animation_length':1.0,'loop':True,
   'bones':{'tail_flame':{
    # Molang math.sin takes degrees; the previous sub-degree-per-second
    # multipliers produced effectively static bending and scale changes.
    'rotation':['2.4*math.sin(query.anim_time*90*16)','1.2*math.sin(query.anim_time*90*14+35)','1.8*math.sin(query.anim_time*90*12+110)'],
    'scale':['1.0+0.02*math.sin(query.anim_time*90*16+20)','1.0+0.025*math.sin(query.anim_time*90*14+45)','1.0+0.02*math.sin(query.anim_time*90*16+20)']
   }}
  }

 # The three fire starters have arm bones posed outward in their bind pose.
 # Their source walk clips animate those bones but flatten the Z rotation to
 # roughly zero, unlike the inward rotations in each species' idle clip.
 # Keep the original shoulder swing channels and restore the model-specific
 # inward pose with a restrained opposite-phase gait swing.
 if d.get('slug') in ('charmander','charmeleon','charizard') and not d.get('preserve_arm_pose',False) and walk_name in animations:
  rest={'charmander':35.0,'charmeleon':42.5,'charizard':55.0}[d['slug']]
  swing={'charmander':5.0,'charmeleon':4.0,'charizard':5.0}[d['slug']]
  frequency={'charmander':'90*6','charmeleon':'90*4.5','charizard':'90*3'}[d['slug']]
  for clip_name in (walk_name,run_name):
   if not clip_name or clip_name not in animations: continue
   walk_bones=animations[clip_name].setdefault('bones',{})
   for side,sign in (('left',1),('right',-1)):
    name='arm_'+side
    channel=walk_bones.get(name)
    if not isinstance(channel,dict): continue
    rotation=channel.get('rotation')
    if isinstance(rotation,list) and len(rotation)==3:
     channel['rotation'][2]=f'{sign*rest:g}{"+" if sign>0 else "-"}{swing:g}*math.sin(query.anim_time*{frequency})'
    elif clip_name==run_name and isinstance(rotation,dict):
     # Some native run clips use a keyframed, almost flat arm Z angle instead
     # of a Molang vector. Rebase only that axis onto the species' validated
     # lowered arm pose; retain source X/Y motion and all relative Z keyframes.
     frames=[]
     for frame in rotation.values():
      vector=frame.get('post',frame.get('pre',frame.get('vector'))) if isinstance(frame,dict) else frame
      if isinstance(vector,list) and len(vector)==3 and isinstance(vector[2],(int,float)):
       frames.append((frame,vector))
     if frames:
      offset=sign*rest-frames[0][1][2]
      for frame,vector in frames:
       if isinstance(frame,dict):
        for key in ('post','pre','vector'):
         if isinstance(frame.get(key),list) and len(frame[key])==3:
          frame[key][2]+=offset
       else:
        vector[2]+=offset

def flatten_bedrock_keyframes(data):
 # GeckoLib 3.1.40 does not deserialize Bedrock pre/post + lerp_mode objects.
 # Keep each source keyframe's post value (or pre when it has no post) and let
 # GeckoLib interpolate between those unchanged time/value anchors linearly.
 for animation in data.get('animations',{}).values():
  for channels in animation.get('bones',{}).values():
   for channel,value in list(channels.items()):
    if not isinstance(value,dict):continue
    frames={}
    for timestamp,keyframe in value.items():
     if isinstance(keyframe,dict):
      keyframe=keyframe.get('post',keyframe.get('pre',keyframe.get('vector',keyframe)))
      if isinstance(keyframe,dict):keyframe=keyframe.get('vector',keyframe)
     frames[timestamp]=keyframe
    channels[channel]=frames

def png_chunks(data):
 if data[:8]!=b'\x89PNG\r\n\x1a\n': raise ValueError('Not a PNG texture')
 pos=8;chunks=[]
 while pos<len(data):
  n=struct.unpack('>I',data[pos:pos+4])[0];kind=data[pos+4:pos+8];payload=data[pos+8:pos+8+n];chunks.append((kind,payload));pos+=12+n
  if kind==b'IEND':break
 return chunks

def decode_png_rgba(data):
 chunks=png_chunks(data);items={kind:payload for kind,payload in chunks}
 w,h,depth,color,compression,filter_method,interlace=struct.unpack('>IIBBBBB',items[b'IHDR'])
 if depth not in (1,2,4,8) or color not in (2,3,6) or interlace!=0 or (color!=3 and depth!=8):raise ValueError('Unsupported source PNG format')
 channels={2:3,3:1,6:4}[color];filter_bpp=max(1,(channels*depth+7)//8);stride=(w*channels*depth+7)//8
 packed=zlib.decompress(b''.join(payload for kind,payload in chunks if kind==b'IDAT'))
 prev=bytearray(stride);rows=[];offset=0
 for _ in range(h):
  f=packed[offset];offset+=1;scan=bytearray(packed[offset:offset+stride]);offset+=stride
  for i in range(stride):
   a=scan[i-filter_bpp] if i>=filter_bpp else 0;b=prev[i];c=prev[i-filter_bpp] if i>=filter_bpp else 0
   if f==1:scan[i]=(scan[i]+a)&255
   elif f==2:scan[i]=(scan[i]+b)&255
   elif f==3:scan[i]=(scan[i]+((a+b)//2))&255
   elif f==4:
    p=a+b-c;pa=abs(p-a);pb=abs(p-b);pc=abs(p-c);scan[i]=(scan[i]+(a if pa<=pb and pa<=pc else b if pb<=pc else c))&255
   elif f!=0:raise ValueError('Unsupported PNG filter')
  rows.append(scan);prev=scan
 palette=items.get(b'PLTE',b'');alpha=items.get(b'tRNS',b'');pixels=[]
 for row in rows:
  out=bytearray()
  if color==6: out.extend(row)
  elif color==2:
   for i in range(0,len(row),3):out.extend((row[i],row[i+1],row[i+2],255))
  else:
   if depth==8:indices=row[:w]
   else:
    mask=(1<<depth)-1;indices=[]
    for byte in row:
     for shift in range(8-depth,-1,-depth):
      if len(indices)<w:indices.append((byte>>shift)&mask)
   for index in indices:
    j=index*3
    if j+2>=len(palette):raise ValueError('PNG palette index outside palette')
    out.extend((palette[j],palette[j+1],palette[j+2],alpha[index] if index<len(alpha) else 255))
  pixels.append(out)
 return w,h,pixels

def encode_png_rgba(w,h,rows):
 def chunk(kind,payload):return struct.pack('>I',len(payload))+kind+payload+struct.pack('>I',zlib.crc32(kind+payload)&0xffffffff)
 raw=b''.join(b'\0'+bytes(row) for row in rows)
 return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',w,h,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(raw,9))+chunk(b'IEND',b'')

def prepare_tail_flame(root,d):
 slug=d.get('slug')
 if slug not in ('charmander','charmeleon','charizard'):return
 model=root/'assets/minemon_gen1'/d['model'].removeprefix('assets/minemon/')
 texture=root/'assets/minemon_gen1'/d['texture'].removeprefix('assets/minemon/')
 geo=json.loads(model.read_text());texture_data=texture.read_bytes();w,h,_=decode_png_rgba(texture_data)
 bones=geo['minecraft:geometry'][0]['bones']
 if d.get('strip_bedrock_locators'):
  for bone in bones:bone.pop('locators',None)
 host=next((b for b in bones if b['name'] in ('fire2','fire') and b.get('cubes')),None)
 if host is None:raise ValueError(slug+' model has no source tail-flame mesh')
 source_cubes=host['cubes']
 if len(source_cubes)!=2:raise ValueError(slug+' source flame did not contain its two native crossing planes')
 source_flame=root/'assets/minemon_gen1'/d['flame_texture'].removeprefix('assets/minemon/')
 sw,sh,flame_rows=decode_png_rgba(source_flame.read_bytes())
 mask_rows=[bytearray(w*4) for _ in range(h)];runtime_cubes=[];cursor_y=0
 # Each zero-width Bedrock plane has an independent flame sprite and, in some
 # species, its own pivot/rotation. Preserve both native UV regions and poses.
 for source_cube in source_cubes:
  origin=source_cube['origin'];size=source_cube['size'];uv=source_cube['uv']
  if len(size)!=3 or size[0]!=0:raise ValueError(slug+' source flame plane did not match the audited zero-width layout')
  fw,fh=int(round(size[2])),int(round(size[1]));u,v=int(round(uv[0])),int(round(uv[1]))
  # Bedrock's zero-width plane selects its visible face from the side UV
  # rectangles, whose vertical origin includes the depth (z) of the box.
  source_y=v+fw
  if u<0 or source_y<0 or u+fw>sw or source_y+fh>sh:raise ValueError(slug+' source flame UV lies outside its flame sheet')
  sprite=[bytes(flame_rows[source_y+yy][u*4:(u+fw)*4]) for yy in range(fh)]
  # Keep the original texture atlas and dimensions untouched. The separate,
  # same-size emissive mask contains these pixels at a private UV footprint.
  uv_x,uv_y=0,cursor_y
  # For a thin X-by-Y-by-Z box the visible side faces are (u,v+z) and
  # (u+x+z,v+z). Fill both with this plane's own original flame pixels.
  for sprite_x in (uv_x,uv_x+1+fw):
   for yy in range(fh):
    row=mask_rows[uv_y+fw+yy]
    row[sprite_x*4:(sprite_x+fw)*4]=sprite[yy]
  cube={'origin':[-0.5,origin[1],origin[2]],'size':[1,fh,fw],'uv':[uv_x,uv_y]}
  for field in ('pivot','rotation'):
   if field in source_cube:cube[field]=source_cube[field]
  runtime_cubes.append(cube)
  cursor_y+=fh+fw+1
 # Replace the native zero-width planes with finite meshes while retaining
 # each source plane's pivot, rotation, dimensions and independent texture UVs.
 pivot=host.get('pivot',[0,0,0]);parent=host['name'];host['cubes']=[]
 bones.append({'name':'tail_flame','parent':parent,'pivot':pivot,'cubes':runtime_cubes})
 model.write_text(json.dumps(geo,ensure_ascii=False,indent=2)+'\n')
 mask=root/'assets/minemon_gen1/textures/emissive'/f'{slug}_tail_flame.png'
 mask.parent.mkdir(parents=True,exist_ok=True)
 mask.write_bytes(encode_png_rgba(w,h,mask_rows))
 # This is only a staging copy; keep the canonical source atlas untouched.
 source_flame.unlink()

def prepare_moltres_emissive_mask(root,d):
 if d.get('slug')!='moltres':return
 source=root/'assets/minemon_gen1'/d['texture'].removeprefix('assets/minemon/')
 w,h,pixels=decode_png_rgba(source.read_bytes())
 # Fire pixels only: retain Moltres's native RGB and alpha, discard all
 # plumage/body pixels from the emissive atlas. The renderer further limits
 # this mask to the wing and native fire bone branches.
 for row in pixels:
  for i in range(0,len(row),4):
   r,g,b,a=row[i:i+4]
   flame=(a>0 and r>=180 and g>=55 and g<=r*0.82 and b<=105 and r-b>=85)
   if not flame:row[i+3]=0
 mask=root/'assets/minemon_gen1/textures/emissive/moltres_fire.png'
 mask.parent.mkdir(parents=True,exist_ok=True)
 mask.write_bytes(encode_png_rgba(w,h,pixels))
for d in definitions.values():
 if d.get('generated_static_animation'):
  p=root/'assets/minemon_gen1'/d['animation'].removeprefix('assets/minemon/')
  p.parent.mkdir(parents=True,exist_ok=True)
  data=json.loads(p.read_text()) if p.is_file() else {'format_version':'1.8.0','animations':{}}
  data.setdefault('animations',{})[d['idle']]={'animation_length':1.0,'loop':True,'bones':{}}
  p.write_text(json.dumps(data,ensure_ascii=False,indent=2)+chr(10))
for p in (root/'assets/minemon_gen1/animations').rglob('*.animation.json'):
 data=json.loads(p.read_text())
 def normalize(v):
  if isinstance(v,str):
   v = re.sub(r'\bq\.', 'query.', v)
   if p.parent.name == 'deoxys_legendsmyths':
    # Bedrock accepts the source's leading unary plus and mixed-case Math calls.
    v = re.sub(r'^\s*\+\s*', '', v).replace('Math.', 'math.').replace('++', '+').replace('--', '+')
   if '_cobblemon_1_8_4' in p.parent.name:
    # Repair malformed source arithmetic operators and parentheses for GeckoLib.
    v = re.sub(r'(math\.sin\([^)]*\)\*[12]-1)\)\+6\*\((math\.sin\([^)]*\)\*-?\d+)$',
               r'(\1)+6*(\2)', v)
    v = re.sub(r'\)0$', ')', v.replace('*+1', '*1').replace('++', '+'))
    v = re.sub(r'\)([1-9]\d*)$', r')*\1', v)
   return v
  if isinstance(v,list): return [normalize(x) for x in v]
  if isinstance(v,dict): return {k:normalize(x) for k,x in v.items()}
  return v
 data=normalize(data)
 definition=definitions.get(str(p.relative_to(root)),{})
 if definition.get('geckolib3_bedrock_keyframes'):
  flatten_bedrock_keyframes(data)
 for name in definition.get('excluded_clips',[]): data.get('animations',{}).pop(name,None)
 if definition:
  # Some source clips contain channels for bones omitted from the selected
  # model variant. Remove only those channels in the copied runtime resource;
  # keep the original animation file and all valid animated bones intact.
  for clip_name,missing_bones in definition.get('stripped_bones',{}).items():
   clip=data.get('animations',{}).get(clip_name,{})
   channels=clip.get('bones',{})
   for bone in missing_bones: channels.pop(bone,None)
  # Files in the processed resource tree keep the normal assets/minemon root.
  model=root/'assets/minemon_gen1'/definition['model'].removeprefix('assets/minemon/')
  if model.exists():
   geometry=json.loads(model.read_text())
   preview_bounds[definition["slug"]]=mesh_bounds(geometry)
   if definition["slug"]=="zapdos":
    separate_zapdos_feather_faces(geometry)
    model.write_text(json.dumps(geometry,ensure_ascii=False,indent=2)+'\n')
   build_runtime_clips(data,geometry,definition)
   compatible_locomotion(data,geometry,definition)
   native_air_pose_adaptations(data,geometry,definition)
   prepare_kanto_animations(data,geometry,definition)
   night_sleep_clip(data,geometry,definition)
   apply_rest_refinements(data,geometry,definition)
   awake_rest_clips(data,geometry,definition)
   prepare_legendary_animations(data,geometry,definition)
   refine_flight(data,geometry,definition)
   refine_ground_water(data,geometry,definition)
   prepare_reviewed_locomotion(data,geometry,definition)
   prepare_travel_refinements(data,geometry,definition)
   refine_avians(data,geometry,definition)
   refine_aerial_quality(data,geometry,definition)
  prepare_tail_flame(root,definition)
  prepare_moltres_emissive_mask(root,definition)
 # GeckoLib 3.1.40 dereferences this field while parsing every clip, including
 # expression-only looping clips. Keep the source untouched and add a runtime fallback.
 for animation in data.get('animations',{}).values():
  for field in ('particle_effects','sound_effects'):
   events=animation.get(field)
   if not isinstance(events,dict) or any(not isinstance(value,dict) for value in events.values()): animation.pop(field,None)
  if 'animation_length' not in animation:animation['animation_length']=4.0
 p.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
 count+=1
for definition in definitions.values():
 if not definition.get('strip_bedrock_locators'):continue
 model=root/'assets/minemon_gen1'/definition['model'].removeprefix('assets/minemon/')
 if not model.is_file():continue
 geo=json.loads(model.read_text());changed=False
 for bone in geo.get('minecraft:geometry',[{}])[0].get('bones',[]):
  if 'locators' in bone:bone.pop('locators');changed=True
 if changed:model.write_text(json.dumps(geo,ensure_ascii=False,indent=2)+'\n')
print('GeckoLib 3 runtime animations prepared:',count)

preview_path=root/"data/minemon_gen1/preview_bounds.json"
preview_path.parent.mkdir(parents=True,exist_ok=True)
preview_path.write_text(json.dumps(preview_bounds,indent=2)+"\n")

# Preserve the hand-tuned Kanto pivots, and measure the additional rigs as
# part of the same pass that computes their rotation-safe preview bounds.
pivots_path = preview_path.with_name("preview_body_pivots.json")
pivots = json.loads(pivots_path.read_text())
for slug, bounds in preview_bounds.items():
 if slug not in pivots:
  pivots[slug] = {"bone": "geometry_center", "center": [(bounds[i] + bounds[i+3])/2 for i in range(3)]}
pivots_path.write_text(json.dumps(pivots, indent=2) + "\n")

# The registered collision dimensions come from the selected species data.
# Render offsets and labels still need each rig's measured model-space bounds.
measurements_path = preview_path.with_name("model_metrics.json")
rest_path = preview_path.with_name("defeated_rest_metrics.json")
measurements = json.loads(measurements_path.read_text())
rest = json.loads(rest_path.read_text())
for d in definitions.values():
 slug = d["slug"]
 if slug in measurements:
  continue
 bounds = preview_bounds[slug]
 measurements[slug] = {
  "width": d["width"] / d["scale"], "height": d["height"] / d["scale"],
  "bottom": bounds[1], "top": bounds[4], "core_bounds": bounds, "source": d["model"]
 }
 rest[slug] = {"bottom": bounds[1], "centerY": (bounds[1] + bounds[4])/2}
measurements_path.write_text(json.dumps(measurements, indent=2) + "\n")
rest_path.write_text(json.dumps(rest, indent=2) + "\n")
