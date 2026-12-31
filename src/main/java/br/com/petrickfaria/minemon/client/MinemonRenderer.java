package br.com.petrickfaria.minemon.client;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.*;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
public class MinemonRenderer extends GeoEntityRenderer<MinemonCreature, MinemonRenderer.State> {
 public static final double ALAKAZAM_HOVER_VISUAL_Y_OFFSET=-0.375D;
 public static double alakazamHoverVisualYOffset(MinemonCreature entity){
  return entity.getSpeciesSlug().equals("alakazam")
      &&!entity.isSleeping()&&!entity.isOrderedToSit()&&!entity.isDefeated()
      &&entity.naturalPhaseForRender()==br.com.petrickfaria.minemon.entity.BehaviorCycle.Phase.AIR
      ?ALAKAZAM_HOVER_VISUAL_Y_OFFSET:0.0D;
 }
 private final MinemonModel minemonModel;
 public static final class State extends LivingEntityRenderState implements GeoRenderState {
  private final java.util.Map<DataTicket<?>,Object> tickets = new java.util.IdentityHashMap<>();
  public java.util.Map<DataTicket<?>,Object> getDataMap(){ return tickets; }
  @Override public <D> void addGeckolibData(DataTicket<D> key, D value){ tickets.put(key,value); }
  @Override public boolean hasGeckolibData(DataTicket<?> key){ return tickets.containsKey(key); }
  MinemonCreature entity;
  float modelScale;
  double lift;
  boolean choices;
 }
 static final boolean VALIDATING = Boolean.getBoolean("minemon.clientSmokeTest");
 private static final java.util.Map<String,java.util.Set<String>> drawnFireBones=new java.util.concurrent.ConcurrentHashMap<>();
 private static final java.util.Map<String,java.util.Set<String>> drawnRocketEyeBones=new java.util.concurrent.ConcurrentHashMap<>();
 private static final java.util.Map<String,java.util.Set<String>> rocketEyeBoneSamples=new java.util.concurrent.ConcurrentHashMap<>();
 public static java.util.Map<String,java.util.Set<String>> drawnRocketEyeBoneSamples(){return java.util.Map.copyOf(drawnRocketEyeBones);}
 public static java.util.Map<String,java.util.Set<String>> rocketEyeBoneSamples(){return java.util.Map.copyOf(rocketEyeBoneSamples);}
 public static java.util.Map<String,java.util.Set<String>> drawnFireBoneSamples(){return java.util.Map.copyOf(drawnFireBones);}
 private static final java.util.Map<String,java.util.Set<Integer>> fireOverlayFrames=new java.util.concurrent.ConcurrentHashMap<>();
 private static final java.util.Map<String,java.util.Set<String>> fireOverlayBones=new java.util.concurrent.ConcurrentHashMap<>();
 public static boolean previewRendering;
 public static java.util.function.Consumer<MinemonCreature> validationInput;
 public static java.util.function.BiConsumer<MinemonCreature,MinemonModel> validationObserver;
 public static java.util.Map<String,java.util.Set<Integer>> fireOverlayFrameSamples(){return java.util.Map.copyOf(fireOverlayFrames);}
 public static java.util.Map<String,java.util.Set<String>> fireOverlayBoneSamples(){return java.util.Map.copyOf(fireOverlayBones);}
 public MinemonRenderer(EntityRendererProvider.Context context){this(context,new MinemonModel());}
 private MinemonRenderer(EntityRendererProvider.Context context,MinemonModel model){super(context,model);this.minemonModel=model;this.shadowRadius=.45F;}
 @Override public State createRenderState(MinemonCreature entity, Void unused) {
  State state = new State();
  state.entity = entity;
  return state;
 }
 @Override public void extractRenderState(MinemonCreature entity,State state,float partialTick){
  state.entity=entity;
  if(validationInput!=null)validationInput.accept(entity);
  MotionQueries.update(entity);
  super.extractRenderState(entity,state,partialTick);
  var d=SpeciesDefinitions.get(entity.getSpeciesSlug());
  float shadowScale=switch(entity.getSpeciesSlug()){
   case "gastly" -> 0.5F;
   case "electabuzz" -> 1.5F;
   default -> 1.0F;
  };
  this.shadowRadius=0.45F*shadowScale;
  float scale=d.scale()*(entity.isBaby()?0.5F:1.0F);
  state.modelScale=scale;
  state.choices=showEncounterChoices(entity);
  if(!entity.isPokecPreview()){
   double vertical=entity.isDefeated()?br.com.petrickfaria.minemon.entity.ModelMetrics.defeatedOffset(entity.getSpeciesSlug(),scale)
       :br.com.petrickfaria.minemon.entity.ModelMetrics.floatOffset(entity.getSpeciesSlug(),scale);
   if(entity.getSpeciesSlug().equals("gyarados")&&entity.isInWater()&&!entity.isSleeping()
       &&!entity.isNightResting()&&!entity.isOrderedToSit()&&!entity.isDefeated()){
    double surface=br.com.petrickfaria.minemon.entity.WaterMovementGoal.restSurfaceAt(entity,entity.blockPosition());
    if(Double.isFinite(surface)){
     double target=br.com.petrickfaria.minemon.entity.WaterMovementGoal.surfaceSwimY(entity,surface);
     double lift=target-entity.getY();
     var visualBox=entity.getBoundingBox().move(0.0D,lift,0.0D);
     if(entity.level().noCollision(entity,visualBox))vertical+=lift;
    }
   }
   if(entity.isSleeping()&&entity.isInWater()
       &&br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles.sleepsAtWaterBottom(entity.getSpeciesSlug())){
    double support=br.com.petrickfaria.minemon.entity.WaterMovementGoal.waterBottomSupportY(entity,entity.blockPosition());
    if(Double.isFinite(support)&&Math.abs(entity.getY()-(support+0.015D))<=0.08D)
     vertical+=br.com.petrickfaria.minemon.entity.ModelMetrics.waterFloorContactOffset(entity.getSpeciesSlug(),scale);
   }
   if(entity.getSpeciesSlug().equals("gengar")&&entity.isSleeping()&&!entity.isDefeated())
    vertical-=br.com.petrickfaria.minemon.entity.ModelMetrics.bodyHeight("gengar")*scale
        *br.com.petrickfaria.minemon.entity.GhostLineAnimationRules.GENGAR_SLEEP_SINK_FRACTION;
   state.lift=vertical+alakazamHoverVisualYOffset(entity);
  }
 }

 @Override public void adjustModelBonesForRender(RenderPassInfo<State> pass, BoneSnapshots snapshots){
  minemonModel.adjust(pass.renderState(),snapshots);
 }
 @Override public void scaleModelForRender(RenderPassInfo<State> pass,float width,float height){
  var state=pass.renderState();
  pass.poseStack().translate(0,state.lift,0);
  super.scaleModelForRender(pass,width*state.modelScale,height*state.modelScale);
 }
 private boolean showEncounterChoices(MinemonCreature entity){
  var player=net.minecraft.client.Minecraft.getInstance().player;
  return player!=null&&br.com.petrickfaria.minemon.pokec.WildEncounterManager.isDowned(entity)
      &&player.getUUID().toString().equals(entity.wildEncounterOwner());
 }
 @Override public boolean shouldShowName(MinemonCreature entity,double distance){
  return !entity.isPokecPreview() && distance < 4096;
 }
 @Override protected void submitNameTag(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera){
  if(state.nameTag==null || state.entity.isPokecPreview())return;
  var entity=state.entity;
  var original=state.nameTag;
  pose.pushPose();
  try{
   double top=br.com.petrickfaria.minemon.entity.ModelMetrics.top(entity.getSpeciesSlug(),state.modelScale);
   pose.translate(0,state.lift+Math.max(0,top-entity.getBbHeight()),0);
   state.nameTag=OwnershipNameplate.tint(entity.isTame()&&entity.hasCustomName()?entity.getCustomName():entity.getName(),entity.isTame());
   super.submitNameTag(state,pose,collector,camera);
   pose.translate(0,-.22,0);
   state.nameTag=OwnershipNameplate.tint(Component.literal("Nível: "+entity.getPokemonLevel()),entity.isTame());
   super.submitNameTag(state,pose,collector,camera);
   if(state.choices){
    pose.translate(0,-.44,0);
    state.nameTag=Component.literal("Capturar - Botão Direito").withStyle(net.minecraft.ChatFormatting.GREEN);
    super.submitNameTag(state,pose,collector,camera);
    pose.translate(0,-.22,0);
    state.nameTag=Component.literal("Saquear - Botão Esquerdo").withStyle(net.minecraft.ChatFormatting.RED);
    super.submitNameTag(state,pose,collector,camera);
   }
  } finally {state.nameTag=original;pose.popPose();}
 }

 @Override public void preRenderPass(RenderPassInfo<State> pass,SubmitNodeCollector tasks){
  var state=pass.renderState();
  var entity=state.entity;
  String slug=entity.getSpeciesSlug();
  boolean rocket=entity.isRocketSpecial();
  boolean horse=slug.equals("ponyta")||slug.equals("rapidash");
  boolean starter=slug.equals("charmander")||slug.equals("charmeleon")||slug.equals("charizard");
  boolean full=slug.equals("moltres");
  if(!rocket&&!horse&&!starter&&!full)return;
  int frame=horse?((int)(state.ageInTicks*.5F)&3):0;
  Identifier texture=full?getTextureLocation(state):Identifier.fromNamespaceAndPath("minemon_gen1",
      rocket?"textures/emissive/rocket_eye_red.png":horse?"textures/pokemon/"+slug+"_cobblemon_1_8_2/fire/normal/"+(frame+1)+".png":
      "textures/emissive/"+slug+"_tail_flame.png");
  var selected=VALIDATING ? new java.util.HashSet<String>() : null;
  for(var bone:pass.model().boneLookup().get().values()){
   if(!(bone instanceof CuboidGeoBone cuboid)||cuboid.cubes.length==0)continue;
   boolean include=rocket?RocketVisuals.isEyeCubeBone(bone.name()):full||isFlame(bone,horse);
   if(!include)continue;
   if(VALIDATING)selected.add(bone.name());
   pass.addPerBoneRender(bone,(info,b,collector)->{
    collector.submitCustomGeometry(info.poseStack(),RenderTypes.entityTranslucentEmissive(texture),(matrix,buffer)->{
     var stack=info.poseStack();
     stack.pushPose();
     try{
      stack.last().set(matrix);
      b.translateAwayFromPivotPoint(stack);
      b.render(info,stack,buffer,15728880,info.packedOverlay(),-1);
      if(VALIDATING)
       (rocket?drawnRocketEyeBones:drawnFireBones).computeIfAbsent(slug,k->java.util.concurrent.ConcurrentHashMap.newKeySet()).add(b.name());
     }finally{stack.popPose();}
    });
   });
  }
  if(!VALIDATING)return;
  if(rocket)rocketEyeBoneSamples.put(slug,selected);
  else{
   fireOverlayBones.put(slug,full?java.util.Set.of("FULL_MODEL"):selected);
   fireOverlayFrames.computeIfAbsent(slug,k->java.util.concurrent.ConcurrentHashMap.newKeySet()).add(frame);
  }
 }
 private static boolean isFlame(GeoBone bone,boolean horse){
  for(var current=bone;current!=null;current=current.parent()){
   var name=current.name();
   if(horse?(name.startsWith("fire_mane")||name.endsWith("_fire")||name.equals("tail")):name.equals("tail_flame"))return true;
  }
  return false;
 }
}
