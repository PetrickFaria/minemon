package br.com.petrickfaria.minemon.gametest;
import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.client.MinemonRenderer;
import br.com.petrickfaria.minemon.entity.*;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import software.bernie.geckolib.cache.GeckoLibResources;
import java.nio.file.*;
import java.util.UUID;
@net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID,value=Dist.CLIENT)
public final class ClientSmokeTest {
 private static boolean fixtureAir(String slug){return SpeciesBehaviorProfiles.isAirborne(slug)
     ||Boolean.getBoolean("minemon.clientSmokeAir")&&SpeciesBehaviorProfiles.canFly(slug);}
 private static boolean fixtureWater(String slug){return SpeciesBehaviorProfiles.isAquatic(slug)
     ||Boolean.getBoolean("minemon.clientSmokeWater")&&SpeciesBehaviorProfiles.waterCapable(slug);}
 private static boolean fixtureSurface(String slug){
  var profile=SpeciesBehaviorProfiles.profile(slug);
  return profile==SpeciesBehaviorProfiles.Profile.AQUATIC_SURFACE
      ||profile==SpeciesBehaviorProfiles.Profile.AQUATIC_NEAR_SURFACE;
 }
 private static final java.util.Map<String,Integer> smokeParticleSamples=new java.util.HashMap<>();
 private static boolean opened,setup;
 private static boolean arbokScreenshotPending;
 private static final java.util.Set<String> flightFrames=new java.util.HashSet<>();
 private static int worldTicks,titleTicks,frames;
 private static volatile UUID testEntity;
 private static volatile UUID combatTargetEntity;
 private static boolean customAudioSmokeRequested;
 private static int customAudioSmokeRequestTick=-1;
 private static volatile int initialEntityId;
 private static float minLeg=Float.MAX_VALUE,maxLeg=-Float.MAX_VALUE,minBody=Float.MAX_VALUE,maxBody=-Float.MAX_VALUE;
 private static volatile boolean combatPassed;
 private static volatile int combatHits;
 private static volatile long combatStartServerTick=-1,combatObservedServerTick=-1;
 private static final java.util.Map<String,java.util.List<String>> modelBones=new java.util.HashMap<>();
 private static final java.util.Map<String,float[]> motionRanges=new java.util.HashMap<>();
 private static int alakazamMeditationRenderFrames;
 private static int alakazamMeditationFirstAirTick=-1;
 private static int alakazamCurrentAirFirstTick=-1;
 private static BehaviorCycle.Phase alakazamLastNaturalPhase;
 private static int alakazamCompletedNaturalCycles;
 private static final java.util.Set<String> alakazamPoseScreenshots=java.util.concurrent.ConcurrentHashMap.newKeySet();
 private static String pendingAlakazamPoseScreenshot;
 private static final float[] alakazamMeditationBobRange={Float.MAX_VALUE,-Float.MAX_VALUE};
 private static final double[] alakazamMeditationHeightRange={Double.MAX_VALUE,-Double.MAX_VALUE};
 private static boolean alakazamAirHorizontalAnchorSet;
 private static boolean alakazamVisualOffsetClearedAfterAir;
 private static double alakazamAirHorizontalAnchorX;
 private static double alakazamAirHorizontalAnchorZ;
 private static double alakazamMaxAirHorizontalDrift;
 private static final java.util.Map<String,float[]> fireStarterArmRanges=new java.util.HashMap<>();
 private static boolean fearowNativeAirPoseObserved;
 private static final java.util.Map<String,float[]> sourceLookRanges=new java.util.HashMap<>();
 private static final java.util.Map<String,float[]> sourcePitchRanges=new java.util.HashMap<>();
 private static final java.util.Set<String> walkedSpecies=new java.util.HashSet<>();
 private static final java.util.Set<String> wingVisibilitySpecies=new java.util.HashSet<>();
 private static final java.util.Map<String,net.minecraft.world.phys.Vec3> firstRenderedPositions=new java.util.HashMap<>();
 private static String customAudioSmokeDiagnostics(UUID uuid) {
  StringBuilder out=new StringBuilder("audioPipeline{");
  try {
   var candidates=br.com.petrickfaria.minemon.sound.CustomSoundFolders.findAudioCandidates("bulbasaur");
   out.append("soundRoot=").append(br.com.petrickfaria.minemon.sound.CustomSoundFolders.root())
       .append(",candidates=").append(candidates.stream().map(p->{
        try{return p.getFileName()+"("+Files.size(p)+" bytes)";}catch(Exception e){return p.getFileName()+"("+e.getClass().getSimpleName()+")";}
       }).toList());
  } catch(Exception e) { out.append("candidateError=").append(e.getClass().getSimpleName()).append(':').append(e.getMessage()); }
  try {
   Class<?> audio=br.com.petrickfaria.minemon.client.CustomCreatureAudio.class;
   var requested=(java.util.Map<?,?>)privateAudioField(audio,"REQUESTED");
   var active=(java.util.List<?>)privateAudioField(audio,"ACTIVE");
   var decoder=(java.util.concurrent.ThreadPoolExecutor)privateAudioField(audio,"DECODER");
   Object executor=privateAudioField(audio,"audioExecutor");
   Object started=privateAudioField(audio,"lastStartedEntity");
   out.append(",requestedForEntity=").append(requested.containsKey(uuid))
       .append(",reserved=").append(privateAudioField(audio,"RESERVED"))
       .append(",decoderActive=").append(decoder.getActiveCount())
       .append(",decoderQueued=").append(decoder.getQueue().size())
       .append(",audioExecutor=").append(executor==null?"not-resolved":executor.getClass().getName())
       .append(",lastStartedEntity=").append(started)
       .append(",activePlayback=").append(active.stream().map(playback->{
        try{return "uuid="+readPrivateField(playback,"uuid")+",source="+readPrivateField(playback,"source")
            +",buffer="+readPrivateField(playback,"buffer")+",finished="+readPrivateField(playback,"finished")
            +",cancelled="+((java.util.concurrent.atomic.AtomicBoolean)readPrivateField(playback,"cancelled")).get();}
        catch(Exception e){return "unreadable="+e.getClass().getSimpleName()+":"+e.getMessage();}
       }).toList());
  } catch(Exception e) { out.append(",reflectionError=").append(e.getClass().getSimpleName()).append(':').append(e.getMessage()); }
  return out.append('}').toString();
 }
 private static Object privateAudioField(Class<?> owner,String name)throws ReflectiveOperationException {
  var field=owner.getDeclaredField(name);field.setAccessible(true);return field.get(null);
 }
 private static Object readPrivateField(Object owner,String name)throws ReflectiveOperationException {
  var field=owner.getClass().getDeclaredField(name);field.setAccessible(true);return field.get(owner);
 }
 @SubscribeEvent public static void actualDamage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
  if(Boolean.getBoolean("minemon.clientSmokeTest") && event.getNewDamage()>0 && event.getEntity() instanceof MinemonCreature target
     && target.getUUID().equals(combatTargetEntity)
     && event.getSource().getEntity() instanceof MinemonCreature b && b.getUUID().equals(testEntity))combatHits++;
 }
 private static int direction=1;
 private static String renderedPhaseSpecies;
 private static int renderedPhase=-1,renderedPhaseFrames;
 private static final java.util.Map<String,String> lastRenderedClip=new java.util.HashMap<>();
 private static final java.util.Map<String,Integer> clipChangedTick=new java.util.HashMap<>();
 private static final java.util.Map<String,Integer> lastRenderedEntityTick=new java.util.HashMap<>();
 private static final java.util.Map<String,Integer> finalIdleFirstTick=new java.util.HashMap<>();
 private static final java.util.Map<String,Integer> steadyWalkFirstTick=new java.util.HashMap<>();
 private static final java.util.Map<String,Integer> steadyRunFirstTick=new java.util.HashMap<>();
 private static boolean steadyMotionObserved(String slug,boolean running) {
  if(running&&(fixtureAir(slug)||fixtureWater(slug)
      ||SpeciesAssetIndex.clip(slug,"ground_run","run")==null))return true;
  var definition=SpeciesDefinitions.get(slug);
  if(!running&&(sourcePoseTransition(slug)||slug.equals("fearow")
      ||definition!=null&&("static".equals(definition.movementFallback())||"idle".equals(definition.movementFallback()))))return true;
  Integer first=(running?steadyRunFirstTick:steadyWalkFirstTick).get(slug),last=lastRenderedEntityTick.get(slug);
  return first!=null&&last!=null&&last-first>=(slug.equals("gengar")?120:40);
 }
 private static boolean finalIdleObserved(String slug) {
  // Generated Haunter air_idle has a 0.14 Hz hand/tail cycle (143 ticks).
  // Sample a complete cycle before checking its bounded animated channels.
  if(slug.equals("haunter")&&fixtureAir(slug)){
   Integer first=finalIdleFirstTick.get(slug),last=lastRenderedEntityTick.get(slug);
   return first!=null&&last!=null&&last-first>=160;
  }
  if(sourceStaticIdle(slug)||sourcePoseTransition(slug)||slug.equals("fearow"))return true;
  var definition=SpeciesDefinitions.get(slug);
  if(definition!=null&&"static".equals(definition.movementFallback()))return true;
  Integer first=finalIdleFirstTick.get(slug),last=lastRenderedEntityTick.get(slug);
  // Keep every threshold; collect enough real idle time for slow native
  // breathing. Rhyhorn's original idle is a four-second cycle.
  int required=slug.equals("gengar")?160:slug.equals("rhyhorn")?80:40;
  return first!=null&&last!=null&&last-first>=required;
 }
 private static boolean clipHasSettled(String slug) {
  Integer changed=clipChangedTick.get(slug);
  Integer observed=lastRenderedEntityTick.get(slug);
  // The production controller blends for four ticks (200 ms). Keep the
  // original visibility/articulation assertions, but sample after that blend.
  return changed!=null&&observed!=null&&observed-changed>=5;
 }
 private static final long smokeStartedNanos=System.nanoTime();
 private static final java.util.Set<String> loggedProgress=java.util.concurrent.ConcurrentHashMap.newKeySet();
 private static volatile int completedSpeciesWindows;
 private static volatile String lastApprovedCheck="Minecraft client initialized";
 private static void reportProgress(String slug,String phase) {
  if(!loggedProgress.add(slug+":"+phase))return;
  var definition=SpeciesDefinitions.get(slug);
  int dex=definition==null?0:definition.nationalPokedexNumber();
  int index=species.indexOf(slug)+1;
  double elapsed=(System.nanoTime()-smokeStartedNanos)/60_000_000_000.0D;
  System.out.printf(java.util.Locale.ROOT,"[CLIENT SMOKE] %d/%d — #%03d %s — %s — concluídas=%d/%d — duração=%.1f min — última=%s%n",
    index,species.size(),dex,slug,phase,completedSpeciesWindows,species.size(),elapsed,lastApprovedCheck);
  System.out.flush();
 }
 private static final boolean CHECK_STATE_BINDINGS = Boolean.getBoolean("minemon.clientSmokeStates");
 private static final int ATTACK_FIXTURE_PHASE = 80;
 private static final int HURT_FIXTURE_PHASE = 145;
 private static final int SLEEP_FIXTURE_PHASE = 158;
 private static final java.util.Map<String,java.util.Set<String>> observedStateClips = new java.util.HashMap<>();
 private static final java.util.Map<String,java.util.Set<String>> observedTravelClips = new java.util.HashMap<>();
 private static final int SPECIES_TEST_WINDOW=CHECK_STATE_BINDINGS?174:Boolean.getBoolean("minemon.clientSmokeAlakazamPose")?360:Boolean.getBoolean("minemon.clientSmokeAir")?200:80;
 private static final int BULBASAUR_VALIDATION_TICK=430;
 private static final int COMBAT_VALIDATION_TICK=BULBASAUR_VALIDATION_TICK+100;
 private static final int SPECIES_START_TICK=COMBAT_VALIDATION_TICK+10;
 private static final java.util.Set<String> renderedSpecies=java.util.concurrent.ConcurrentHashMap.newKeySet();
 private static final java.util.List<String> species=SmokeSpeciesSelection.select(
   SpeciesDefinitions.ALL.values(),System.getProperty("minemon.clientSmokeSpecies"));
  // Profiles use exact joints from each selected model skeleton, not one global bone-name list.
  // The active ten-species development batch receives detailed gait validation;
  // the general render, texture, movement and roster smoke continues to cover all 151.
  private static final java.util.Map<String,java.util.Map<String,java.util.List<String>>> ADDITIONAL_PROFILES=loadAdditionalProfiles();
  private static java.util.Map<String,java.util.Map<String,java.util.List<String>>> loadAdditionalProfiles() {
   try(var stream=ClientSmokeTest.class.getResourceAsStream("/data/minemon_gen1/animation_validation_profiles.json")) {
    if(stream==null)throw new IllegalStateException("Missing batch articulation profiles");
    var json=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream)).getAsJsonObject();
    var result=new java.util.HashMap<String,java.util.Map<String,java.util.List<String>>>();
    for(var species:json.entrySet()) {
     var states=new java.util.HashMap<String,java.util.List<String>>();
     for(var state:species.getValue().getAsJsonObject().entrySet()) {
      var joints=new java.util.ArrayList<String>();
      for(var joint:state.getValue().getAsJsonArray())joints.add(joint.getAsString());
      if(joints.isEmpty())throw new IllegalStateException("Empty articulation profile "+species.getKey()+"/"+state.getKey());
      states.put(state.getKey(),java.util.List.copyOf(joints));
     }
     String slug=species.getKey();
     if(CompatibleLocomotion.groundGait(slug)&&!fixtureAir(slug)&&!fixtureWater(slug)){
      states.put("walk",CompatibleLocomotion.gaitJoints(slug));
      states.put("run",CompatibleLocomotion.gaitJoints(slug));
     }
     result.put(slug,java.util.Map.copyOf(states));
    }
    return java.util.Map.copyOf(result);
   }catch(java.io.IOException e){throw new ExceptionInInitializerError(e);}
  }
  private static java.util.Set<String> validationSpecies() {
   var result=new java.util.HashSet<>(java.util.Set.of("bulbasaur","ivysaur","venusaur","charmander","charmeleon","charizard","squirtle","wartortle","blastoise","caterpie"));
   result.addAll(ADDITIONAL_PROFILES.keySet());return java.util.Set.copyOf(result);
  }
  private static java.util.Map<String,java.util.List<String>> addProfiles(java.util.Map<String,java.util.List<String>> original) {
   var result=new java.util.HashMap<>(original);
   ADDITIONAL_PROFILES.forEach((slug,states)->result.put(slug,states.get("walk")));
   return java.util.Map.copyOf(result);
  }
  private static final java.util.Set<String> ARTICULATION_VALIDATION_SPECIES=validationSpecies();
  private static final java.util.Map<String,java.util.List<String>> ARTICULATION_PROFILES=addProfiles(java.util.Map.ofEntries(
   java.util.Map.entry("bulbasaur",java.util.List.of("leg_front_right","leg_front_left","leg_back_right","leg_back_left")),
   java.util.Map.entry("ivysaur",java.util.List.of("leg_front_right","leg_front_left","leg_back_right","leg_back_left")),
   java.util.Map.entry("venusaur",java.util.List.of("leg_front_left","leg_front_right","leg_left","leg_right")),
   java.util.Map.entry("charmander",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("charmeleon",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("charizard",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("squirtle",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("wartortle",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("blastoise",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("pikachu",java.util.List.of("leg_right","leg_left")),
   java.util.Map.entry("caterpie",java.util.List.of("body_segment","body_segment2")),
   java.util.Map.entry("hitmonlee",java.util.List.of("leg_left","leg_right")),
   java.util.Map.entry("onix",java.util.List.of("segment1","segment7","segment14")),
   java.util.Map.entry("psyduck",java.util.List.of("foot_left","foot_right")),
   java.util.Map.entry("jolteon",java.util.List.of("leg_front_right","leg_front_left","leg_back_right","leg_back_left")),
   java.util.Map.entry("nidorina",java.util.List.of("left_leg","right_leg")),
   java.util.Map.entry("meowth",java.util.List.of("leg_left","leg_right"))
  ));
  // These source idle clips intentionally keep their gait legs static. Inspect
  // their animated idle joints without weakening the leg checks for walk/run.
  private static final java.util.Map<String,java.util.List<String>> IDLE_PROFILES=java.util.Map.of(
   "bulbasaur",java.util.List.of("torso","head"),
   "squirtle",java.util.List.of("arm_left","arm_right","torso"),
   "wartortle",java.util.List.of("arm_left","arm_right","torso")
  );
  private static java.util.List<String> profileJoints(String slug,String state) {
   if(slug.equals("geodude"))return java.util.List.of("arm_left","arm_right","body","torso");
   if(java.util.Set.of("pidgey","pidgeotto","pidgeot").contains(slug)) {
    if(fixtureAir(slug))return java.util.List.of("wing_open_left","wing_open_right");
    String idleJoint=switch(slug){case "pidgey"->"tail2";case "pidgeotto"->"tail";default->"hair5";};
    return state.startsWith("IDLE_")?java.util.List.of(idleJoint):java.util.List.of("leg_left","leg_right");
   }
   if(java.util.Set.of("spearow","fearow","articuno","zapdos","moltres").contains(slug)&&fixtureAir(slug))
    return java.util.List.of("wing_open_left","wing_open_right");
   if(fixtureWater(slug)) {
    var profiles=ADDITIONAL_PROFILES.getOrDefault(slug,java.util.Map.of());
    var waterJoints=profiles.get(state.startsWith("IDLE_")?"water_idle":"water_walk");
    if(waterJoints!=null)return waterJoints;
    if(state.startsWith("WALK_")&&profiles.containsKey("water_pose_transition"))return profiles.get("water_pose_transition");
   }
   if(ADDITIONAL_PROFILES.containsKey(slug)) {
    String key=state.startsWith("IDLE_")?"idle":state.startsWith("RUN_")
      &&!fixtureAir(slug)&&!fixtureWater(slug)?"run":"walk";
    var joints=ADDITIONAL_PROFILES.get(slug).get(key);
    if(joints!=null)return joints;
    // Some native posers map the smoke's faster-motion phase to their fly clip
    // and have no ground_run articulation profile. Do not invent one; the
    // final profile validator separately requires movement only when a native
    // run clip is declared.
    if(key.equals("run")&&SpeciesAssetIndex.clip(slug,"ground_run","run")==null)return java.util.List.of();
    throw new IllegalStateException("Missing articulation profile "+slug+"/"+key);
   }
   // Native turtle runs retract their limbs and spin the shell/body.
   if(java.util.Set.of("squirtle","wartortle","blastoise").contains(slug) && state.startsWith("RUN_"))return java.util.List.of("body","body2");
   return state.startsWith("IDLE_") && IDLE_PROFILES.containsKey(slug)
    ? IDLE_PROFILES.get(slug) : ARTICULATION_PROFILES.getOrDefault(slug,java.util.List.of());
  }
  private static final java.util.Map<String,java.util.Map<String,float[]>> articulationRanges=new java.util.HashMap<>();
  private static final java.util.Map<String,java.util.Map<String,java.util.Set<String>>> articulationClips=new java.util.HashMap<>();
  private static final java.util.Map<String,java.util.Map<String,Integer>> articulationSampleCounts=new java.util.HashMap<>();
  private static final java.util.Map<String,java.util.Map<String,java.util.Set<String>>> articulationInputs=new java.util.HashMap<>();
  private static final java.util.Map<String,java.util.Map<String,float[]>> tailFlameRanges=new java.util.HashMap<>();
  private static final java.util.Map<String,java.util.Set<String>> tailFlameClips=new java.util.HashMap<>();
 @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
  if(!Boolean.getBoolean("minemon.clientSmokeTest"))return;
  if(Boolean.getBoolean("minemon.clientSmokeFollowup"))return;
  if(Boolean.getBoolean("minemon.clientSmokeWildCapture")
      ||Boolean.getBoolean("minemon.clientSmokeWildCaptureReopen")){
   WildCaptureClientSmokeTest.tick(event);return;
  }
  if(Boolean.getBoolean("minemon.clientSmokeGhostLinePersistence")){GhostLineClientSmokeTest.reopenTick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokeGhostLine")){GhostLineClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokePokemonManagement")){PokemonManagementClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokeOwnership") || Boolean.getBoolean("minemon.clientSmokeOwnershipReopen")){SpawnOwnershipClientTest.tick();return;}
  if(Boolean.getBoolean("minemon.clientSmokeTreats")){PokemonTreatClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokeLegendary")){LegendaryAnimationClientTest.tick();return;}
  if (System.getProperty("minemon.animationShowcasePlan") != null) { AnimationShowcaseClientTest.tick(); return; }
  if(Boolean.getBoolean("minemon.clientSmokeAnimationAudit")){RosterAnimationClientTest.tick();return;}
  if(Boolean.getBoolean("minemon.clientSmokeForms")){PokemonFormsClientSmokeTest.tick();return;}
  if(Boolean.getBoolean("minemon.clientSmokeRegions")){PokecRegionsClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokePokecBlock")){PokemonBlockClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokeRocketProfession")){RocketVillagerClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokeReopen")){NightClientSmokeTest.reopenTick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokeSleep")){NightClientSmokeTest.tick(event);return;}
  if(Boolean.getBoolean("minemon.clientSmokePatrol")){HaunterPatrolClientSmokeTest.tick(event);return;}
  Minecraft mc=Minecraft.getInstance();
  try {
   if(pendingAlakazamPoseScreenshot!=null){
    String view=pendingAlakazamPoseScreenshot;pendingAlakazamPoseScreenshot=null;
    Screenshot.grab(mc.gameDirectory,"alakazam-1.73-"+view+".png",mc.getMainRenderTarget(),1,
        message->System.out.println("[CLIENT SMOKE] screenshot "+view+": "+message));
   }
   if(!opened && mc.screen instanceof TitleScreen && titleTicks==0)
   System.out.println("[CLIENT SMOKE] inicialização — TitleScreen alcançada; verificando cache GeckoLib e recursos registrados.");
  if(!opened && mc.screen instanceof TitleScreen && ++titleTicks==20) {
    var tabItems=net.minecraft.core.NonNullList.<net.minecraft.world.item.ItemStack>create();
    tabItems.addAll(ValidationWorld.tab());
    var eggOrder=new java.util.ArrayList<String>();
    for(var stack:tabItems){var key=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());if(key!=null&&key.getPath().endsWith("_spawn_egg"))eggOrder.add(key.getPath().substring(0,key.getPath().length()-"_spawn_egg".length()));}
    var expectedEggOrder=SpeciesDefinitions.ALL.values().stream()
      .sorted(java.util.Comparator.comparingInt(SpeciesDefinitions.Definition::nationalPokedexNumber))
      .map(SpeciesDefinitions.Definition::slug).toList();
    if(!eggOrder.equals(expectedEggOrder))throw new IllegalStateException("Creative spawn eggs are not unique and in National Pokédex order: "+eggOrder);
    for(var d:SpeciesDefinitions.ALL.values()) {
     var geo=Identifier.fromNamespaceAndPath(Minemon.MOD_ID,d.model().substring("assets/minemon/geo/".length()).replace(".geo.json",""));var anim=Identifier.fromNamespaceAndPath(Minemon.MOD_ID,d.animation().substring("assets/minemon/animations/".length()).replace(".animation.json",""));
     try(var stream=ClientSmokeTest.class.getResourceAsStream("/"+d.model().replace("assets/minemon/geo/","assets/minemon_gen1/geckolib/models/"))) {
      var json=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(stream)).getAsJsonObject();var names=new java.util.ArrayList<String>();
      for(var geometry:json.getAsJsonArray("minecraft:geometry"))for(var bone:geometry.getAsJsonObject().getAsJsonArray("bones"))names.add(bone.getAsJsonObject().get("name").getAsString());modelBones.put(d.slug(),names);
     }
     if(!GeckoLibResources.getBakedModels().cache().containsKey(geo)||!GeckoLibResources.getBakedAnimations().cache().containsKey(anim))throw new IllegalStateException("GeckoLib did not parse "+d.slug());
    }
    Files.writeString(Path.of("client-validation.txt"),"PASS MENU: Minecraft reached TitleScreen; every registered model/animation parsed by GeckoLib.\nPASS CREATIVE ORDER: all "+SpeciesDefinitions.ALL.size()+" spawn eggs are unique and appear in National Pokédex order.\n");
    opened=true;
    System.out.println("[CLIENT SMOKE] PASS carregamento — cache GeckoLib e "+SpeciesDefinitions.ALL.size()+" espécies verificadas.");
    System.out.flush();
    ValidationWorld.open(Minecraft.getInstance(),false);
    // Animation selection receives a controlled input, independent of the timing
    // of velocity packets and client-side friction. World movement is still
    // driven by real server travel and checked separately for every species.
    MinemonRenderer.validationInput=entity->{
     if(entity.getSpeciesSlug().equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose")
         &&entity.naturalPhaseForRender()==BehaviorCycle.Phase.AIR){
      int airFrame=alakazamMeditationFirstAirTick<0?0:entity.tickCount-alakazamMeditationFirstAirTick;
      float viewYaw=airFrame>=60?0.0F:airFrame>=36?90.0F:180.0F;
      entity.setYRot(viewYaw);entity.yBodyRot=viewYaw;entity.yHeadRot=viewYaw;
     }
     if(entity.getSpeciesSlug().equals("arbok")&&mc.player!=null){
      double dx=mc.player.getX()-entity.getX(),dz=mc.player.getZ()-entity.getZ();
      float yaw=(float)(Math.toDegrees(Math.atan2(dz,dx))-90.0D);
      entity.setYRot(yaw);entity.yBodyRot=yaw;entity.yHeadRot=yaw;
     }
     Integer phase=validationPhase(entity);
     if(phase!=null && ARTICULATION_VALIDATION_SPECIES.contains(entity.getSpeciesSlug())
         &&!(entity.getSpeciesSlug().equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose"))) {
      entity.setDeltaMovement(animationVelocity(phase),0,0);
      if(entity.getSpeciesSlug().equals("spearow")||entity.getSpeciesSlug().equals("fearow")) {
       // Probe the native procedural look input while preserving a static idle
       // stance; no invented autonomous idle oscillation is claimed.
       entity.setXRot((float)Math.sin(entity.tickCount*0.17F)*12.0F);
       entity.yHeadRot=entity.getYRot()+(float)Math.sin(entity.tickCount*0.13F)*25.0F;
      }
      if(java.util.Set.of("abra","kadabra","alakazam","bellsprout","geodude","golem","slowpoke","slowbro","mewtwo","mew").contains(entity.getSpeciesSlug())
          &&!(entity.getSpeciesSlug().equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose"))) {
       // Exercise source q.look('head') / q.look('head_ai') adaptations.
       entity.setXRot((float)Math.sin(entity.tickCount*0.17F)*12.0F);
       entity.yHeadRot=entity.getYRot()+(float)Math.sin(entity.tickCount*0.13F)*25.0F;
      }
     }
    };
    MinemonRenderer.validationObserver=(entity,model)->{
     if(mc.getResourceManager().getResource(model.getTextureResource(entity)).isEmpty())throw new IllegalStateException("Missing rendered texture "+entity.getSpeciesSlug());
     String slug=entity.getSpeciesSlug();renderedSpecies.add(slug);
     String currentClip=entity.getSelectedAnimationForValidation();
     if(Boolean.getBoolean("minemon.clientSmokeAlakazamPose")&&slug.equals("alakazam")){
      var naturalPhase=entity.naturalPhaseForRender();
      double visualOffset=MinemonRenderer.alakazamHoverVisualYOffset(entity);
      if(naturalPhase==BehaviorCycle.Phase.AIR&&Math.abs(visualOffset+0.375D)>1.0E-9D)
       throw new IllegalStateException("Alakazam visual Y offset is not -0.375 during AIR: "+visualOffset);
      if(naturalPhase!=BehaviorCycle.Phase.AIR&&alakazamMeditationFirstAirTick>=0){
       if(Math.abs(visualOffset)>1.0E-9D)
        throw new IllegalStateException("Alakazam visual Y offset persisted after AIR: "+visualOffset+" phase="+naturalPhase);
       alakazamVisualOffsetClearedAfterAir=true;
      }
      if(alakazamLastNaturalPhase==BehaviorCycle.Phase.LANDING&&naturalPhase==BehaviorCycle.Phase.LAND)
       alakazamCompletedNaturalCycles++;
      if(naturalPhase==BehaviorCycle.Phase.AIR&&alakazamLastNaturalPhase!=BehaviorCycle.Phase.AIR)
       {alakazamCurrentAirFirstTick=entity.tickCount;alakazamAirHorizontalAnchorSet=false;}
      alakazamLastNaturalPhase=naturalPhase;
     }
     if(Boolean.getBoolean("minemon.clientSmokeAlakazamPose")&&slug.equals("alakazam")
         &&entity.naturalPhaseForRender()==BehaviorCycle.Phase.AIR){
      if(alakazamMeditationFirstAirTick<0)alakazamMeditationFirstAirTick=entity.tickCount;
      var body=model.bone("body");
      // The movement controller blends for four ticks when AIR selects the
      // combined pose. Assert the completed pose after that transition.
      if(entity.tickCount-alakazamMeditationFirstAirTick>=8){
      if(!"animation.alakazam.meditate".equals(currentClip))
       throw new IllegalStateException("Alakazam natural hover did not select its combined idle/sleep pose: "+currentClip);

      var upperTorso=model.bone("upper_torso");
      var lowerTorso=model.bone("lower_torso");
      var head=model.bone("head");
      var hips=model.bone("hips");
      var leftUpper=model.bone("left_upper_leg");var leftLower=model.bone("left_lower_leg");
      var leftFoot=model.bone("foot_left");
      var rightUpper=model.bone("right_upper_leg");var rightLower=model.bone("right_lower_leg");
      var rightFoot=model.bone("foot_right");
      var leftArm=model.bone("left_upper_arm");var leftElbow=model.bone("left_lower_arm");
      var leftHand=model.bone("hand_left");var leftSpoon=model.bone("spoon_left");
      var rightArm=model.bone("right_upper_arm");var rightElbow=model.bone("right_lower_arm");
      var rightHand=model.bone("hand_right");var rightSpoon=model.bone("spoon_right");
      for(var bone:java.util.List.of(body,upperTorso,lowerTorso,head,hips,leftUpper,leftLower,leftFoot,
          rightUpper,rightLower,rightFoot,leftArm,leftElbow,leftHand,leftSpoon,rightArm,rightElbow,rightHand,rightSpoon,
          model.bone("left_eye"),model.bone("right_eye")))
       if(bone==null)throw new IllegalStateException("Alakazam combined idle/sleep pose is missing a rendered body, leg, arm, eye, or spoon bone");
      if(Math.abs(body.getRotX())>0.08F
          ||Math.abs(upperTorso.getRotX())>0.8F
          ||Math.abs(lowerTorso.getRotX())>0.8F
          ||Math.abs(head.getRotX())>1.3F
          ||Math.abs(head.getRotY())>1.3F
          ||Math.abs(leftArm.getRotZ())>2.0F
          ||Math.abs(rightArm.getRotZ())>2.0F
          ||Math.abs(leftElbow.getRotX())>2.0F
          ||Math.abs(rightElbow.getRotX())>2.0F
          ||Math.abs(leftSpoon.getRotX())>1.0F
          ||Math.abs(rightSpoon.getRotX())>1.0F)
       throw new IllegalStateException("Alakazam hover rendered an unexpected upper-body or spoon transform: torso="
           +lowerTorso.getRotX()+"/"+upperTorso.getRotX()+", head="+head.getRotX()+"/"+head.getRotY()
           +", arms="+leftArm.getRotX()+"/"+leftArm.getRotZ()+" and "+rightArm.getRotX()+"/"+rightArm.getRotZ());
      alakazamMeditationBobRange[0]=Math.min(alakazamMeditationBobRange[0],body.getTranslateY());
      alakazamMeditationBobRange[1]=Math.max(alakazamMeditationBobRange[1],body.getTranslateY());
      if(alakazamCurrentAirFirstTick>=0&&entity.tickCount-alakazamCurrentAirFirstTick>=8){
       double height=entity.getY()-entity.naturalSurface();var pos=entity.position();
       alakazamMeditationHeightRange[0]=Math.min(alakazamMeditationHeightRange[0],height);
       alakazamMeditationHeightRange[1]=Math.max(alakazamMeditationHeightRange[1],height);
       if(entity.tickCount-alakazamCurrentAirFirstTick>=24){
        if(!alakazamAirHorizontalAnchorSet){
         alakazamAirHorizontalAnchorX=pos.x;alakazamAirHorizontalAnchorZ=pos.z;alakazamAirHorizontalAnchorSet=true;
        }
        alakazamMaxAirHorizontalDrift=Math.max(alakazamMaxAirHorizontalDrift,
            Math.hypot(pos.x-alakazamAirHorizontalAnchorX,pos.z-alakazamAirHorizontalAnchorZ));
       }
      }
      alakazamMeditationRenderFrames++;
      int airFrame=entity.tickCount-alakazamMeditationFirstAirTick;
      if(airFrame>=12&&alakazamPoseScreenshots.add("front")){
       mc.options.hideGui=true;
       pendingAlakazamPoseScreenshot="front";
      }else if(airFrame>=36&&alakazamPoseScreenshots.add("side")){
       mc.options.hideGui=true;
       pendingAlakazamPoseScreenshot="side";
      }else if(airFrame>=60&&alakazamPoseScreenshots.add("back")){
       mc.options.hideGui=true;
       pendingAlakazamPoseScreenshot="back";
      }
      }
     }
     lastRenderedEntityTick.put(slug,entity.tickCount);
     if(currentClip!=null&&!currentClip.equals(lastRenderedClip.put(slug,currentClip)))
      clipChangedTick.put(slug,entity.tickCount);
     if(validationPhase(entity)!=null)reportProgress(slug,"renderização");
     var position=entity.position();var origin=firstRenderedPositions.putIfAbsent(slug,position);
     // Rendering can interpolate one server step over several frames. Measure
     // net movement from the first rendered position instead of requiring a
     // single frame to cross the threshold.
     if(origin!=null&&origin.distanceToSqr(position)>0.0025D) {
      walkedSpecies.add(slug);
     }
     // Sample every render frame, independently of position updates. Filtering
     // these samples by displacement can alias animation keyframes when the
     // client batches several server ticks into a single render frame.
     Integer validationPhase=validationPhase(entity);
     if(validationPhase!=null && ARTICULATION_VALIDATION_SPECIES.contains(slug)) {
      if(!slug.equals(renderedPhaseSpecies)||renderedPhase!=validationPhase) {
       renderedPhaseSpecies=slug;renderedPhase=validationPhase;renderedPhaseFrames=0;
      }
      renderedPhaseFrames++;
      if(clipHasSettled(slug)) {
       if(validationPhase>=68)finalIdleFirstTick.putIfAbsent(slug,entity.tickCount);
       if(validationPhase>=18&&validationPhase<24)steadyWalkFirstTick.putIfAbsent(slug,entity.tickCount);
       if(validationPhase>=41&&validationPhase<47)steadyRunFirstTick.putIfAbsent(slug,entity.tickCount);
      }
     }
     if(validationPhase!=null && java.util.Set.of("spearow","fearow","abra","kadabra","alakazam","bellsprout","geodude","golem","slowpoke","slowbro","mewtwo","mew").contains(slug)) {
      var lookHead=model.bone("head");
      if(lookHead==null)throw new IllegalStateException("Source q.look head adapter has no GeckoLib head bone for "+slug);
      float[] range=sourceLookRanges.computeIfAbsent(slug,k->{var v=new float[4];java.util.Arrays.fill(v,0,2,Float.MAX_VALUE);java.util.Arrays.fill(v,2,4,-Float.MAX_VALUE);return v;});
      float[] values={lookHead.getRotX(),lookHead.getRotY()};
      for(int axis=0;axis<2;axis++){range[axis]=Math.min(range[axis],values[axis]);range[axis+2]=Math.max(range[axis+2],values[axis]);}
     }
     if(validationPhase!=null&&(slug.equals("mewtwo")||slug.equals("mew"))) {
      var body=model.bone("body");
      if(body==null)throw new IllegalStateException("Source q.pitch_tilt adapter has no GeckoLib body bone for "+slug);
      float[] range=sourcePitchRanges.computeIfAbsent(slug,k->{var v=new float[2];v[0]=Float.MAX_VALUE;v[1]=-Float.MAX_VALUE;return v;});
      range[0]=Math.min(range[0],body.getRotX());range[1]=Math.max(range[1],body.getRotX());
     }
     if (CHECK_STATE_BINDINGS && validationPhase != null) observeStateClip(entity, validationPhase);
     if (validationPhase != null && checkNewTravelMode(slug)) observeTravelClip(entity, validationPhase);
     if(validationPhase!=null && (!CHECK_STATE_BINDINGS || validationPhase < ATTACK_FIXTURE_PHASE)) {
      if(slug.equals("koffing")||slug.equals("weezing"))smokeParticleSamples.merge(slug,entity.getSmokeParticleCountForValidation(),Math::max);
      if(slug.equals("charmander")||slug.equals("charmeleon")||slug.equals("charizard")) {
       var left=model.bone("arm_left");var right=model.bone("arm_right");
       int phase=validationPhase;
       int mode=phase>=38&&phase<=46?2:(phase>=16&&phase<=23?0:-1);
       if(mode>=0){
        var range=fireStarterArmRanges.computeIfAbsent(slug,k->new float[4]);
        range[mode]=Math.max(range[mode],Math.abs(left.getRotZ()));
        range[mode+1]=Math.max(range[mode+1],Math.abs(right.getRotZ()));
       }
      }
      for(String name:modelBones.get(slug)) {
       if(name.contains("eye")||name.contains("mouth")||name.contains("jaw"))continue;
       var bone=model.bone(name);if(bone==null)continue;
       float[] values={bone.getRotX(),bone.getRotY(),bone.getRotZ(),bone.getTranslateX(),bone.getTranslateY(),bone.getTranslateZ()};
       var range=motionRanges.computeIfAbsent(slug+":"+name,k->{var r=new float[12];java.util.Arrays.fill(r,0,6,Float.MAX_VALUE);java.util.Arrays.fill(r,6,12,-Float.MAX_VALUE);return r;});
       for(int axis=0;axis<6;axis++){range[axis]=Math.min(range[axis],values[axis]);range[axis+6]=Math.max(range[axis+6],values[axis]);}
      }
     }
      if(validationPhase!=null && (!CHECK_STATE_BINDINGS || validationPhase < ATTACK_FIXTURE_PHASE)
          && ARTICULATION_VALIDATION_SPECIES.contains(slug) && ARTICULATION_PROFILES.containsKey(slug)) {
       int phase=validationPhase;
       String state=locomotionState(phase);
       // Clip selection is sampled only after a phase has settled. The first render
       // frame at a boundary can still expose the previous controller value.
       if(isSettledClipSample(phase)) {
        if(fixtureWater(slug)&&!entity.isInWater())
         throw new IllegalStateException("Aquatic smoke fixture lost immersion for "+slug+" phase="+phase
             +" position="+entity.position()+" bounds="+entity.getBoundingBox()
             +" clip="+entity.getSelectedAnimationForValidation());
        articulationClips.computeIfAbsent(slug,k->new java.util.HashMap<>())
         .computeIfAbsent(state,k->new java.util.HashSet<>()).add(entity.getSelectedAnimationForValidation());
        articulationSampleCounts.computeIfAbsent(slug,k->new java.util.HashMap<>()).merge(state,1,Integer::sum);
        double velocitySqr=entity.getDeltaMovement().horizontalDistanceSqr();
        double displacementSqr=(entity.getX()-entity.xo)*(entity.getX()-entity.xo)+(entity.getZ()-entity.zo)*(entity.getZ()-entity.zo);
        articulationInputs.computeIfAbsent(slug,k->new java.util.HashMap<>())
         .computeIfAbsent(state,k->new java.util.HashSet<>()).add("phase="+phase+",clip="+entity.getSelectedAnimationForValidation()+",velocitySqr="+velocitySqr+",positionDeltaSqr="+displacementSqr);
       }
       if(slug.equals("zubat")&&isSettledClipSample(phase)) {
        var folded=model.bone("wings_folded");
        var open=model.bone("wings_open");
        if(folded==null||open==null||Math.abs(folded.getScaleX())>0.001F||Math.abs(open.getScaleX()-1.0F)>0.001F)
         throw new IllegalStateException("Zubat poser visibility failed: folded wings must be hidden and open wings visible; phase="+phase+" clip="+entity.getSelectedAnimationForValidation()+" scales="+(folded==null?"missing":folded.getScaleX())+"/"+(open==null?"missing":open.getScaleX()));
       }
       if((slug.equals("pidgeotto")||slug.equals("pidgeot"))&&isSettledClipSample(phase)) {
        var closed=model.bone("wings_closed");
        var open=model.bone("wings_open");
        boolean openPairSelected=open!=null&&closed!=null&&open.getScaleX()>=closed.getScaleX();
        if(closed==null||open==null||closed.isHidden()!=openPairSelected
           ||closed.areChildrenHidden()!=openPairSelected
           ||open.isHidden()==openPairSelected||open.areChildrenHidden()==openPairSelected)
         throw new IllegalStateException("Pidge wing poser visibility failed for "+slug+"/"+entity.getSelectedAnimationForValidation()+": hidden hierarchy must match the inactive wing pose; scales="+(closed==null?"missing":closed.getScaleX())+"/"+(open==null?"missing":open.getScaleX())+", hidden="+(closed==null?"missing":closed.isHidden())+"/"+(open==null?"missing":open.isHidden()));
        wingVisibilitySpecies.add(slug);
       }
       // Measure articulation only after the current phase has settled. The
       // selected-clip/input records already use this gate; applying it to pose
       // ranges prevents transition blend frames from contaminating static-idle
       // checks (notably Nidoqueen's native fixed ground_idle stance).
       if(isSettledClipSample(phase)) {
        var perSpecies=articulationRanges.computeIfAbsent(slug,k->new java.util.HashMap<>());
        for(String joint:profileJoints(slug,state)) {
         var bone=model.bone(joint);
         if(bone==null)throw new IllegalStateException("Locomotion profile references missing bone "+slug+":"+joint);
         float[] values={bone.getRotX(),bone.getRotY(),bone.getRotZ(),bone.getTranslateX(),bone.getTranslateY(),bone.getTranslateZ()};
         var range=perSpecies.computeIfAbsent(state+":"+joint,k->{var v=new float[12];java.util.Arrays.fill(v,0,6,Float.MAX_VALUE);java.util.Arrays.fill(v,6,12,-Float.MAX_VALUE);return v;});
         for(int axis=0;axis<6;axis++){range[axis]=Math.min(range[axis],values[axis]);range[axis+6]=Math.max(range[axis+6],values[axis]);}
        }
       }
       if(slug.equals("fearow")&&isSettledClipSample(phase)) {
        var body=model.bone("body");
        var head=model.bone("head");
        var leftLeg=model.bone("leg_left");
        var rightLeg=model.bone("leg_right");
        var left=model.bone("wing_open_left");
        var right=model.bone("wing_open_right");
        // The adapted pose lifts the head, straightens both legs and keeps
        // opposite wing orientation while the native rig's wing chains beat.
        float pitch=(float)Math.toRadians(22.0D),legSplay=(float)Math.toRadians(5.0D);
        // GeckoLib 5 stores a delta. Match RenderUtil.translateAndRotateMatrixForBone,
        // including the source head's 90-degree bind rotation.
        float lookPitch=head==null?Float.NaN:head.getBone().baseRotX()+head.getRotX();
        if(body==null||head==null||leftLeg==null||rightLeg==null||left==null||right==null
           ||Math.abs(Math.abs(body.getRotX())-pitch)>0.02F
           ||!Float.isFinite(lookPitch)||lookPitch<(float)Math.toRadians(95.0D)-0.02F
           ||lookPitch>(float)Math.toRadians(115.0D)+0.02F
           ||Math.abs(Math.abs(leftLeg.getRotZ())-legSplay)>0.02F
           ||Math.abs(Math.abs(rightLeg.getRotZ())-legSplay)>0.02F
           ||left.getRotZ()*right.getRotZ()>=0.0F)
         throw new IllegalStateException("Fearow adapted air pose must keep the body/feet aligned, opposite wings beating, and the q.look head within its supported pitch range; head="+lookPitch);
        fearowNativeAirPoseObserved=true;
       }
      if(java.util.Set.of("charmander","charmeleon","charizard").contains(slug)) {
        var flame=model.bone("tail_flame");
        if(flame==null)throw new IllegalStateException(slug+" runtime model is missing tail_flame bone");
        String mode=(phase<8||phase>=54)?"idle":(phase>=8&&phase<27)?"walk":null;
        if(mode!=null) {
         float[] range=tailFlameRanges.computeIfAbsent(slug,k->new java.util.HashMap<>()).computeIfAbsent(mode,k->{var v=new float[6];java.util.Arrays.fill(v,0,3,Float.MAX_VALUE);java.util.Arrays.fill(v,3,6,-Float.MAX_VALUE);return v;});
         float[] rotations={flame.getRotX(),flame.getRotY(),flame.getRotZ()};
         for(int axis=0;axis<3;axis++){range[axis]=Math.min(range[axis],rotations[axis]);range[axis+3]=Math.max(range[axis+3],rotations[axis]);}
        }
        String flameClip=entity.getSelectedTailFlameAnimationForValidation();if(flameClip!=null)tailFlameClips.computeIfAbsent(slug,k->java.util.concurrent.ConcurrentHashMap.newKeySet()).add(flameClip);
       }
      }
     if(testEntity==null||!entity.getUUID().equals(testEntity)||worldTicks<110||worldTicks>=BULBASAUR_VALIDATION_TICK)return;
     var leg=model.bone("leg_front_right");var body=model.bone("body");
     minLeg=Math.min(minLeg,leg.getRotX());maxLeg=Math.max(maxLeg,leg.getRotX());minBody=Math.min(minBody,body.getTranslateY());maxBody=Math.max(maxBody,body.getTranslateY());frames++;
    };
   }
   if(mc.level==null||mc.player==null||mc.getSingleplayerServer()==null)return;
   if(!setup) {
    setup=true;mc.getSingleplayerServer().execute(()->{
     var level=mc.getSingleplayerServer().overworld();level.setDayTime(1000);level.getGameRules().set(GameRules.SPAWN_MOBS,false,mc.getSingleplayerServer());
     for(int x=-8;x<=8;x++)for(int z=-5;z<=12;z++)level.setBlockAndUpdate(BlockPos.containing(x,100,z),Blocks.STONE.defaultBlockState());
     // The generated validation world can contain terrain or structures above y=100.
     // Clear a roomy air volume so the render fixture cannot suffocate before sampling.
     for(int x=-8;x<=8;x++)for(int z=-5;z<=12;z++)for(int y=101;y<=110;y++)
      level.setBlockAndUpdate(BlockPos.containing(x,y,z),Blocks.AIR.defaultBlockState());
     var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);player.setGameMode(GameType.CREATIVE);player.teleportTo(level,0,101,0,java.util.Set.of(),0,12,false);
     var b=ModEntities.BULBASAUR.get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);b.snapTo(0,101,4,180,0);b.tame(player);b.setOrderedToSit(false);b.setNoAi(true);level.addFreshEntity(b);testEntity=b.getUUID();initialEntityId=b.getId();
    });
   }
   if(mc.screen!=null || (worldTicks==0 && (initialEntityId==0 || mc.level.getEntity(initialEntityId)==null || mc.player.getY()<100)))return;
   if(worldTicks>=SPECIES_START_TICK&&worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW&&testEntity!=null) {
    // Keep real airborne/swimming specimens in view during the longer idle
    // observation; camera movement does not alter their pose or physics.
    for(var tracked:mc.level.entitiesForRendering())if(tracked.getUUID().equals(testEntity)) {
     double dx=tracked.getX()-mc.player.getX(),dz=tracked.getZ()-mc.player.getZ();
     double dy=tracked.getY()+tracked.getBbHeight()*0.5D-mc.player.getEyeY();
     mc.player.setYRot((float)(Math.toDegrees(Math.atan2(dz,dx))-90.0D));
     mc.player.setXRot((float)-Math.toDegrees(Math.atan2(dy,Math.sqrt(dx*dx+dz*dz))));
     break;
    }
   }
   // Do not skip a short input phase when the client batches ticks between
   // render frames. Keep every original phase and assertion, and require two
   // rendered observations before advancing the ten-species fixture.
   if(worldTicks>=SPECIES_START_TICK && worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW) {
    String active=species.get((worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW);
    int appliedPhase=(worldTicks-SPECIES_START_TICK)%SPECIES_TEST_WINDOW;
    if((!CHECK_STATE_BINDINGS || appliedPhase < ATTACK_FIXTURE_PHASE) && ARTICULATION_VALIDATION_SPECIES.contains(active)
       &&!(active.equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose"))
       && (!active.equals(renderedPhaseSpecies)||renderedPhase!=appliedPhase||renderedPhaseFrames<2
           ||!clipHasSettled(active)||appliedPhase==79&&!finalIdleObserved(active)
           ||appliedPhase==23&&!steadyMotionObserved(active,false)
           ||appliedPhase==46&&!steadyMotionObserved(active,true))) {
     applyValidationInput(mc,appliedPhase);
     return;
    }
   }
   // AI/projectiles advance on the integrated server, independently of client
   // ticks. Preserve the 100-tick combat window even when rendering catches up
   // faster than the server; do not judge a newly queued fixture prematurely.
   if(worldTicks==COMBAT_VALIDATION_TICK-1){
    mc.getSingleplayerServer().execute(()->combatObservedServerTick=mc.getSingleplayerServer().overworld().getGameTime());
    if(combatStartServerTick<0||combatObservedServerTick-combatStartServerTick<100)return;
   }
   worldTicks++;
   if(Boolean.getBoolean("minemon.clientSmokeAudio")&&worldTicks>=110&&worldTicks<350&&!customAudioSmokeRequested) {
    var audioEntity=mc.level.getEntity(initialEntityId);
    if(audioEntity instanceof MinemonCreature creature&&creature.isAlive()&&creature.getUUID().equals(testEntity)
        &&!mc.level.isDarkOutside()) {
     // Wait for client-side entity tracking and daytime synchronization before
     // issuing exactly one request. Decoding and OpenAL startup are asynchronous.
     br.com.petrickfaria.minemon.client.CustomCreatureAudio.play(initialEntityId,testEntity);
     customAudioSmokeRequested=true;
     customAudioSmokeRequestTick=worldTicks;
    }
   }
   if(Boolean.getBoolean("minemon.clientSmokeAudio")&&worldTicks==350) {
    if(!customAudioSmokeRequested||!br.com.petrickfaria.minemon.client.CustomCreatureAudio.wasStarted(testEntity))
     throw new IllegalStateException("Synthetic local OGG did not start positionally; requested="
         +customAudioSmokeRequested+", requestTick="+customAudioSmokeRequestTick+", clientEntity="
         +mc.level.getEntity(initialEntityId)+", daytime="+!mc.level.isDarkOutside()+", "+customAudioSmokeDiagnostics(testEntity));
    Files.writeString(Path.of("client-validation.txt"),"PASS CUSTOM AUDIO: synthetic local OGG decoded and started positionally in the Minecraft client.\n",StandardOpenOption.APPEND);
   }
   if(worldTicks>=SPECIES_START_TICK&&worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW) {
    int index=(worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW;
    int phase=(worldTicks-SPECIES_START_TICK)%SPECIES_TEST_WINDOW;
    if(phase==0&&index>completedSpeciesWindows) {
     completedSpeciesWindows=index;
     String previous=species.get(index-1);
     lastApprovedCheck=previous+" teve a janela de renderização e movimento coletada";
     System.out.printf("[CLIENT SMOKE] %d/%d — %s — janela concluída; verificações de renderização e movimento coletadas.%n",
       index,species.size(),previous);
     System.out.flush();
    }
    String slug=species.get(index);
    String stage=phase<8?"repouso inicial":phase<27?"caminhada":phase<34?"repouso após caminhada":phase<54?"corrida":"repouso final";
    reportProgress(slug,"Validando "+stage);
   }
   if(worldTicks==70||worldTicks==170)Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),message->{});
   if(worldTicks>=100&&worldTicks<BULBASAUR_VALIDATION_TICK)mc.getSingleplayerServer().execute(()->{
    var b=(MinemonCreature)mc.getSingleplayerServer().overworld().getEntity(testEntity);if(b!=null){b.setNoAi(true);b.getNavigation().stop();if(b.getX()>2.5)direction=-1;if(b.getX()< -2.5)direction=1;b.snapTo(b.getX()+direction*0.08,b.getY(),b.getZ(),b.getYRot(),b.getXRot());}
   });
   if(worldTicks==BULBASAUR_VALIDATION_TICK){
    if(frames<10||maxLeg-minLeg<0.1F||maxBody-minBody<0.01F)throw new IllegalStateException("Rendered body animation did not advance: frames="+frames+" leg="+(maxLeg-minLeg)+" body="+(maxBody-minBody));
    Files.writeString(Path.of("client-validation.txt"),"PASS WORLD: Bulbasaur rendered in a Minecraft world; frames="+frames+" leg rotation range="+(maxLeg-minLeg)+" body position range="+(maxBody-minBody)+"\n",StandardOpenOption.APPEND);
    mc.getSingleplayerServer().execute(()->{
     var level=mc.getSingleplayerServer().overworld();var old=level.getEntity(testEntity);if(old!=null)old.discard();
     var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);player.teleportTo(level,0,101,0,java.util.Set.of(),0,12,false);player.setGameMode(GameType.SURVIVAL);player.setHealth(20);player.getFoodData().setFoodLevel(20);
     var eggFloor=BlockPos.containing(0,100,1);var egg=ModItems.EGGS.get("bulbasaur").get();
     player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(egg));
     var eggHit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(eggFloor),net.minecraft.core.Direction.UP,eggFloor,false);
     if(!egg.useOn(new net.minecraft.world.item.context.UseOnContext(player,net.minecraft.world.InteractionHand.MAIN_HAND,eggHit)).consumesAction())
      throw new IllegalStateException("Bulbasaur spawn egg did not create a wild combat target");
     var spawned=level.getEntitiesOfClass(MinemonCreature.class,new net.minecraft.world.phys.AABB(eggFloor).inflate(4),m->m.getSpeciesSlug().equals("bulbasaur")&&!m.isTame());
     if(spawned.isEmpty())throw new IllegalStateException("Bulbasaur spawned by egg was not available for player attack");
     var wild=spawned.get(0);wild.snapTo(0.0D,101.0D,4.0D,0.0F,0.0F);combatTargetEntity=wild.getUUID();
     var companion=ModEntities.SPECIES.get("pikachu").get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);companion.snapTo(0,101,0.75,180,0);companion.tame(player);companion.setOwnerUUID(player.getUUID());companion.setOrderedToSit(false);level.addFreshEntity(companion);testEntity=companion.getUUID();
     companion.focusPlayerTarget(wild);
     if(companion.getTarget()!=wild)throw new IllegalStateException("Companion did not retain the player's explicitly focused wild target");
     var sword=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_SWORD);
     sword.enchant(level.registryAccess().getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS),5);
     player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,sword);
     player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH,200,2));
     player.setSprinting(false);player.setDeltaMovement(0.0D,-0.2D,0.0D);player.setOnGround(false);player.fallDistance=2.0F;
     float wildHealth=wild.getHealth();player.attack(wild);
     if(wild.getHealth()!=wildHealth-1.0F)throw new IllegalStateException("Critical Sharpness V Netherite hit with Strength must still deal exactly one HP to a spawn-egg Pokémon: before="+wildHealth+" after="+wild.getHealth());
     combatStartServerTick=level.getGameTime();
    });
   }
   if(worldTicks==COMBAT_VALIDATION_TICK)mc.getSingleplayerServer().execute(()->{
    var player=mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);var companion=(MinemonCreature)mc.getSingleplayerServer().overworld().getEntity(testEntity);var wild=(MinemonCreature)mc.getSingleplayerServer().overworld().getEntity(combatTargetEntity);
    combatPassed=companion!=null&&wild!=null&&combatHits>0&&wild.getHealth()<wild.getMaxHealth()&&player.getHealth()==20&&player.isAlive();
    if(!combatPassed)throw new IllegalStateException("Owned companion did not attack the exact focused target or capped player damage incorrectly; hits="+combatHits+" playerHealth="+player.getHealth()+" companionTarget="+(companion==null?null:companion.getTarget())+" wildHealth="+(wild==null?null:wild.getHealth())
      +" serverTicks="+(mc.getSingleplayerServer().overworld().getGameTime()-combatStartServerTick)
      +" companion="+(companion==null?null:companion.position())+" wild="+(wild==null?null:wild.position())
      +" sight="+(companion!=null&&wild!=null&&companion.getSensing().hasLineOfSight(wild))
      +" canFire="+(companion!=null&&wild!=null&&companion.canFireAt(wild))
      +" sleeping="+(companion!=null&&companion.isSleeping())+" noAI="+(companion!=null&&companion.isNoAi()));
    try{Files.writeString(Path.of("client-validation.txt"),"PASS COMBAT: direct player melee dealt exactly one HP and the owned companion damaged the focused wild target with ranged attacks; damage events="+combatHits+" playerHealth="+player.getHealth()+" serverTicks="+(mc.getSingleplayerServer().overworld().getGameTime()-combatStartServerTick)+"\n",StandardOpenOption.APPEND);}catch(java.io.IOException e){throw new RuntimeException(e);}
    if(companion!=null)companion.discard();if(wild!=null)wild.discard();combatTargetEntity=null;
    player.setGameMode(GameType.CREATIVE);player.setHealth(20);player.teleportTo(mc.getSingleplayerServer().overworld(),0,101,0,java.util.Set.of(),0,12,false);player.fallDistance=0;
   });
   if(worldTicks>=SPECIES_START_TICK && worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW && (worldTicks-SPECIES_START_TICK)%SPECIES_TEST_WINDOW==0) {
    String slug=species.get((worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW);
    reportProgress(slug,"carregamento");
    mc.getSingleplayerServer().execute(()->{
     var level=mc.getSingleplayerServer().overworld();var previous=level.getEntity(testEntity);if(previous!=null)previous.discard();
    boolean aquatic=fixtureWater(slug);
    // Still, contained water is required for an actual zero-input idle:
    // exposed sources above the platform push large entities like Gyarados.
    // The z=2..6 pool was only wide enough for Lapras; larger swimmers could
    // hit the rim and step onto the platform, so leave a wider submerged lane.
    for(int x=-9;x<=9;x++)for(int z=-2;z<=10;z++){
     boolean pool=aquatic&&x>=-8&&x<=8&&z>=-1&&z<=9;
     level.setBlockAndUpdate(BlockPos.containing(x,96,z),Blocks.STONE.defaultBlockState());
     for(int y=97;y<=100;y++)level.setBlockAndUpdate(BlockPos.containing(x,y,z),(pool?Blocks.WATER:Blocks.STONE).defaultBlockState());
     level.setBlockAndUpdate(BlockPos.containing(x,101,z),Blocks.AIR.defaultBlockState());
    }
    var next=ModEntities.SPECIES.get(slug).get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
    if(fixtureAir(slug)&&(SpeciesBehaviorProfiles.profile(slug)==SpeciesBehaviorProfiles.Profile.GROUND_FLIGHT
        ||SpeciesBehaviorProfiles.profile(slug)==SpeciesBehaviorProfiles.Profile.GROUND_FLOAT_CYCLE)){
     var saved=new net.minecraft.nbt.CompoundTag();FixtureData.save(next,saved);saved.putString("NaturalBehaviorPhase","AIR");FixtureData.load(next,saved);
    }
    double waterY=fixtureSurface(slug)?101.0D-WaterMovementGoal.preferredSurfaceDepth(next):101.0D-next.getBbHeight()-0.35D;
    double spawnY=slug.equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose")?102.0D:101.0D;
    next.snapTo(0,aquatic?waterY:spawnY,4,180,0);next.addTag("minemon-locomotion-fixture");next.setNoAi(false);
    boolean realAlakazamCycle=slug.equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose");
    if(!realAlakazamCycle){next.goalSelector.removeAllGoals(goal -> true);next.targetSelector.removeAllGoals(goal -> true);}
    else next.targetSelector.removeAllGoals(goal -> true);
    setValidationPhase(next,0);level.addFreshEntity(next);testEntity=next.getUUID();
    });
   }
   if(worldTicks>=SPECIES_START_TICK && worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW)
    applyValidationInput(mc,Math.floorMod(worldTicks-SPECIES_START_TICK,SPECIES_TEST_WINDOW));
   if(worldTicks>=SPECIES_START_TICK+20 && worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW && (worldTicks-(SPECIES_START_TICK+20))%SPECIES_TEST_WINDOW==0)Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),message->{});
   if(worldTicks>=SPECIES_START_TICK&&worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW){
    String active=species.get((worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW);
    int phase=(worldTicks-SPECIES_START_TICK)%SPECIES_TEST_WINDOW;
    if(fixtureAir(active)&&java.util.Set.of("spearow","pidgey","fearow","haunter","gengar").contains(active)
       &&phase>=18&&phase<=23&&flightFrames.add(active+":"+phase))
     Screenshot.grab(mc.gameDirectory,"flight-"+active+"-"+phase+".png",mc.getMainRenderTarget(),1,message->{});
   }
   if(arbokScreenshotPending){
    Screenshot.grab(mc.gameDirectory,"arbok-front-"+locomotionState(renderedPhase)+".png",mc.getMainRenderTarget(),1,message->{});
    mc.options.hideGui=false;arbokScreenshotPending=false;
   }
   if(worldTicks>=SPECIES_START_TICK && worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW
       &&species.get((worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW).equals("arbok")
       &&java.util.Set.of(5,20,73).contains((worldTicks-SPECIES_START_TICK)%SPECIES_TEST_WINDOW)){
    // One rendered frame later, this produces an unobstructed front view of
    // the cobra hood so the UV remap can be inspected in the client artifact.
    mc.options.hideGui=true;arbokScreenshotPending=true;
   }
   if(worldTicks>=SPECIES_START_TICK && worldTicks<SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW && ((worldTicks-SPECIES_START_TICK)%SPECIES_TEST_WINDOW)==42
       && java.util.Set.of("charmander","charmeleon","charizard","moltres","ponyta","rapidash").contains(species.get((worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW)))Screenshot.grab(mc.gameDirectory,"fire-night-"+species.get((worldTicks-SPECIES_START_TICK)/SPECIES_TEST_WINDOW)+".png",mc.getMainRenderTarget(),1,message->{});
   if(worldTicks==SPECIES_START_TICK+species.size()*SPECIES_TEST_WINDOW) {
    if(!combatPassed)throw new IllegalStateException("Survival combat check did not pass");
    if(!renderedSpecies.containsAll(species))throw new IllegalStateException("Some species were not rendered: expected="+species+" actual="+renderedSpecies);
    for(String slug:species) {
     boolean bodyMoved=motionRanges.entrySet().stream().filter(e->e.getKey().startsWith(slug+":")).anyMatch(e->{for(int axis=0;axis<6;axis++)if(e.getValue()[axis+6]-e.getValue()[axis]>0.0001)return true;return false;});
     var definition=SpeciesDefinitions.get(slug);
     boolean staticFallback=definition!=null&&"static".equals(definition.movementFallback());
     if(!walkedSpecies.contains(slug)||(!staticFallback&&!bodyMoved))throw new IllegalStateException("No rendered movement for "+slug+"; displacement="+walkedSpecies.contains(slug)+" bodyChanged="+bodyMoved+" staticFallback="+staticFallback);
     if (checkNewTravelMode(slug)) {
      var observed = observedTravelClips.getOrDefault(slug, java.util.Set.of());
      if (!observed.containsAll(java.util.Set.of("idle", "travel", "fast")))
       throw new IllegalStateException("Missing a rendered travel state for " + slug + ": " + observed);
      System.out.println("[CLIENT TRAVEL] " + slug + "," + String.join(",", new java.util.TreeSet<>(observed)));
     }
     if (CHECK_STATE_BINDINGS) {
      var states = observedStateClips.getOrDefault(slug, java.util.Set.of());
      if (!states.containsAll(java.util.Set.of("attack", "hurt", "sleep")))
       throw new IllegalStateException("Missing rendered attack, hurt or sleep state for " + slug + ": " + states);
      System.out.println("[CLIENT STATES] " + slug + "," + String.join(",", new java.util.TreeSet<>(states)));
     }
    }
    if(Boolean.getBoolean("minemon.clientSmokeAlakazamPose")){
     double bob=alakazamMeditationBobRange[1]-alakazamMeditationBobRange[0];
     double height=alakazamMeditationHeightRange[1]-alakazamMeditationHeightRange[0];
     double horizontal=alakazamMaxAirHorizontalDrift;
     if(alakazamMeditationRenderFrames<10||bob<0.45F||alakazamMeditationHeightRange[0]<0.90D
         ||alakazamMeditationHeightRange[1]>1.10D||height>0.04D||horizontal>0.02D)
      throw new IllegalStateException("Alakazam client hover verification failed: frames="+alakazamMeditationRenderFrames
          +" modelBob="+bob+" physicalHeight="+java.util.Arrays.toString(alakazamMeditationHeightRange)
          +" horizontalDrift="+horizontal);
     if(!alakazamPoseScreenshots.containsAll(java.util.Set.of("front","side","back")))
      throw new IllegalStateException("Missing real Alakazam hover screenshots: "+alakazamPoseScreenshots);
     if(alakazamCompletedNaturalCycles<2)
      throw new IllegalStateException("Alakazam did not complete two natural walk-hover-land cycles in fast client validation; completed="+alakazamCompletedNaturalCycles);
     if(!alakazamVisualOffsetClearedAfterAir)
      throw new IllegalStateException("Alakazam render-only visual offset was not cleared after landing.");
     Files.writeString(Path.of("client-validation.txt"),"PASS ALAKAZAM CLIENT POSE/CYCLE: approved 1.71 pose tracks preserved; render-only global vertical offset=-0.375 blocks during AIR and cleared after landing; three real AIR screenshots (front, side, back); completed natural cycles="+alakazamCompletedNaturalCycles+"; model-space vertical bob="+bob+"; physical hover height="+java.util.Arrays.toString(alakazamMeditationHeightRange)+"; horizontal drift="+horizontal+"; render frames="+alakazamMeditationRenderFrames+".\n",StandardOpenOption.APPEND);
    }
    for(String slug:java.util.List.of("charmander","charmeleon","charizard")) {
     if(!species.contains(slug))continue;
     float[] arms=fireStarterArmRanges.get(slug);
     // Native Charizard air_fly arms are 17.5 +/- 1 degrees;
     // the adapted ground gait uses 55 degrees. Validate the active source
     // flight pose without weakening the other starters' ground regression.
     float minimumArm=slug.equals("charizard")&&fixtureAir(slug)?(float)Math.toRadians(16.0D):0.35F;
     float maximumArm=slug.equals("charizard")&&fixtureAir(slug)?(float)Math.toRadians(19.0D):Float.MAX_VALUE;
     boolean walkArms=arms!=null&&arms[0]>=minimumArm&&arms[1]>=minimumArm
       &&arms[0]<=maximumArm&&arms[1]<=maximumArm;
     boolean fasterArms=slug.equals("charmander")||(arms!=null&&arms[2]>=minimumArm&&arms[3]>=minimumArm&&arms[2]<=maximumArm&&arms[3]<=maximumArm);
     if(!walkArms||!fasterArms)
      throw new IllegalStateException("Fire-starter arms remained near T-pose during validated movement for "+slug+"; arm rotations="+java.util.Arrays.toString(arms));
    }
    if(!Boolean.getBoolean("minemon.clientSmokeAlakazamPose"))validateArticulationProfiles();
    if(species.contains("gastly")) {
     var particleJson=Identifier.fromNamespaceAndPath(Minemon.MOD_ID,"particles/gastly_ghostly_smoke.json");
     if(mc.getResourceManager().getResource(particleJson).isEmpty())
      throw new IllegalStateException("Missing Gastly Cobblemon smoke particle definition");
     int smokeParticles=br.com.petrickfaria.minemon.client.GastlySmokeParticle.spawnCountForValidation();
     if(smokeParticles<10)throw new IllegalStateException("Gastly's native idle/walk smoke emitter did not create client particles: "+smokeParticles);
     Files.writeString(Path.of("client-validation.txt"),"PASS GASTLY SMOKE: Cobblemon ghostly_smoke definition loaded and "+smokeParticles+" client particle instances were created during the full render smoke. Manual appearance review remains separate.\\n",StandardOpenOption.APPEND);
    }
    for(String slug:java.util.List.of("spearow","fearow","abra","kadabra","alakazam","bellsprout","geodude","golem","slowpoke","slowbro","mewtwo","mew")) {
     if(!species.contains(slug)||(slug.equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose")))continue;
     float[] look=sourceLookRanges.get(slug);
     if(look==null||look[2]-look[0]<0.05F||look[3]-look[1]<0.05F)
      throw new IllegalStateException("Source q.look adaptation did not move the head for "+slug+": "+java.util.Arrays.toString(look));
    }
    var selectedPidge=java.util.Set.of("pidgeotto","pidgeot").stream().filter(species::contains).collect(java.util.stream.Collectors.toSet());
    if(!wingVisibilitySpecies.containsAll(selectedPidge))
     throw new IllegalStateException("Pidge wing visibility was not sampled for selected models "+selectedPidge+": "+wingVisibilitySpecies);
    Files.writeString(Path.of("client-validation.txt"),"PASS LOCOMOTION: every selected species moved and had changing body bone transforms.\n",StandardOpenOption.APPEND);
    if(!selectedPidge.isEmpty())Files.writeString(Path.of("client-validation.txt"),"PASS PIDGE WINGS: selected Pidgeotto/Pidgeot rendered the open pair only in settled idle/walk/run poses; closed alternatives stayed hidden.\n",StandardOpenOption.APPEND);
    for(String slug:java.util.List.of("mewtwo","mew"))if(species.contains(slug)) {
     float[] pitch=sourcePitchRanges.get(slug);
     if(pitch==null||pitch[1]-pitch[0]<0.05F)throw new IllegalStateException("Source q.pitch_tilt adaptation did not move "+slug+"'s body: "+java.util.Arrays.toString(pitch));
    }
    var selectedLook=java.util.List.of("spearow","fearow","abra","kadabra","alakazam","bellsprout","geodude","golem","slowpoke","slowbro","mewtwo","mew").stream().filter(species::contains).toList();
    if(!selectedLook.isEmpty())Files.writeString(Path.of("client-validation.txt"),"PASS SOURCE LOOK: selected head bones respond to source poser look input: "+selectedLook+"\n",StandardOpenOption.APPEND);
    for(String slug:java.util.List.of("mewtwo","mew"))if(species.contains(slug))Files.writeString(Path.of("client-validation.txt"),"PASS SOURCE PITCH: "+slug+" source q.pitch_tilt input moves the body bone: "+java.util.Arrays.toString(sourcePitchRanges.get(slug))+"\n",StandardOpenOption.APPEND);
    var selectedStarters=java.util.List.of("charmander","charmeleon","charizard").stream().filter(species::contains).toList();
    if(!selectedStarters.isEmpty())Files.writeString(Path.of("client-validation.txt"),"PASS FIRE-STARTER ARMS: validated walk and faster-movement poses remain lowered: "+selectedStarters+"; Charmander uses no source run clip.\n",StandardOpenOption.APPEND);
    var selectedFireHorses=java.util.List.of("ponyta","rapidash").stream().filter(species::contains).toList();
    for(String slug:selectedFireHorses) {
     var samples=MinemonRenderer.fireOverlayFrameSamples().getOrDefault(slug,java.util.Set.of());
     var bones=MinemonRenderer.fireOverlayBoneSamples().getOrDefault(slug,java.util.Set.of());
     if(!samples.containsAll(java.util.Set.of(0,1,2,3))||bones.isEmpty())
      throw new IllegalStateException("Animated original fire overlay did not render all frames/bones for "+slug+": frames="+samples+" bones="+bones);
     if(!bones.contains("tail")||bones.stream().noneMatch(name->name.startsWith("fire_mane")||name.endsWith("_fire")))
      throw new IllegalStateException("Selective fire overlay lost the "+slug+" tail or mane bone: "+bones);
    }
    if(!selectedFireHorses.isEmpty())Files.writeString(Path.of("client-validation.txt"),"PASS PONYTA/RAPIDASH FIRE OVERLAYS: source 10 fps atlas frames rendered only on mane, tail and fire bones: "+selectedFireHorses+".\n",StandardOpenOption.APPEND);
    for(String slug:selectedFireHorses){
     var drawn=MinemonRenderer.drawnFireBoneSamples().getOrDefault(slug,java.util.Set.of());
     if(!drawn.contains("tail")||drawn.stream().noneMatch(n->n.startsWith("fire_mane")||n.endsWith("_fire")))throw new IllegalStateException("No actual full-bright tail/mane cubes rendered: "+slug+" "+drawn);
    }
    var selectedEmissive=java.util.List.of("charmander","charmeleon","charizard","moltres").stream().filter(species::contains).toList();
    for(String slug:selectedEmissive) {
     var samples=MinemonRenderer.fireOverlayFrameSamples().getOrDefault(slug,java.util.Set.of());
     var bones=MinemonRenderer.fireOverlayBoneSamples().getOrDefault(slug,java.util.Set.of());
     if(!samples.contains(0)||bones.isEmpty())throw new IllegalStateException("Full-bright flame atlas did not render on fire rig for "+slug+": frames="+samples+" bones="+bones);
     var drawn=MinemonRenderer.drawnFireBoneSamples().getOrDefault(slug,java.util.Set.of());
     if(drawn.isEmpty())throw new IllegalStateException("No actual full-bright cubes rendered: "+slug);
     if(!slug.equals("moltres")&&!drawn.equals(java.util.Set.of("tail_flame")))throw new IllegalStateException("Starter overlay actually rendered a body/belly cube: "+slug+" "+drawn);
     if(slug.equals("moltres")) {
      if(!bones.equals(java.util.Set.of("FULL_MODEL")))
       throw new IllegalStateException("Moltres full-bright pass must retain the approved complete body: "+bones);
     } else if(!bones.equals(java.util.Set.of("tail_flame")))
      throw new IllegalStateException(slug+" full-bright pass must render the isolated tail_flame bone only: "+bones);
     var mask=net.minecraft.resources.Identifier.fromNamespaceAndPath(Minemon.MOD_ID,"textures/emissive/"+(slug.equals("moltres")?"moltres_fire":slug+"_tail_flame")+".png");
     if(mc.getResourceManager().getResource(mask).isEmpty())throw new IllegalStateException("Missing selective emissive mask "+mask);
    }
    if(!selectedEmissive.isEmpty())Files.writeString(Path.of("client-validation.txt"),"PASS EMISSIVE FIRE: isolated masks loaded; starter tail_flame bones rendered selectively and Moltres complete body rendered full-bright: "+selectedEmissive+".\n",StandardOpenOption.APPEND);
    Files.writeString(Path.of("client-validation.txt"),"PASS ROSTER: every selected species rendered with its texture in a world: "+renderedSpecies+"\n",StandardOpenOption.APPEND);
    completedSpeciesWindows=species.size();
    lastApprovedCheck="all selected species completed render/movement sampling";
    for(String gas:java.util.List.of("koffing","weezing"))if(species.contains(gas)){
     int particles=smokeParticleSamples.getOrDefault(gas,0);
     if(particles<2)throw new IllegalStateException("Real smoke particles were not emitted for "+gas+": "+particles);
     Files.writeString(Path.of("client-validation.txt"),"PASS GAS SMOKE: "+gas+" real Minecraft smoke particles="+particles+"\n",StandardOpenOption.APPEND);
    }
    mc.stop();
   }
  }catch(Exception e){throw new IllegalStateException("Minemon client validation failed",e);}
 }

 @SubscribeEvent public static void captureLegendaryFrame(net.neoforged.neoforge.client.event.RenderFrameEvent.Post event) {
  if (Boolean.getBoolean("minemon.clientSmokeLegendary")) LegendaryAnimationClientTest.captureFrame();
  if (Boolean.getBoolean("minemon.clientSmokeAnimationAudit")) RosterAnimationClientTest.captureFrame();
  if (System.getProperty("minemon.animationShowcasePlan") != null) AnimationShowcaseClientTest.captureFrame();
 }
 @SubscribeEvent public static void prepareAnimationShowcaseCamera(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
  if (System.getProperty("minemon.animationShowcasePlan") != null) AnimationShowcaseClientTest.prepareCamera();
  if (Boolean.getBoolean("minemon.clientSmokeAnimationAudit")) RosterAnimationClientTest.prepareCamera();
 }
  private static void applyValidationInput(Minecraft mc,int phase) {
    mc.getSingleplayerServer().execute(()->{
    var current=(MinemonCreature)mc.getSingleplayerServer().overworld().getEntity(testEntity);
     if(current!=null){
     boolean newPhase = !java.util.Objects.equals(validationPhase(current), phase);
     setValidationPhase(current,phase);
     if (CHECK_STATE_BINDINGS && newPhase) {
      var level = (net.minecraft.server.level.ServerLevel)current.level();
      if (phase == ATTACK_FIXTURE_PHASE) level.broadcastEntityEvent(current, (byte)61);
      if (phase == HURT_FIXTURE_PHASE) current.hurtServer(level, level.damageSources().magic(), 1.0F);
      if (phase == SLEEP_FIXTURE_PHASE) {
       current.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
       current.setSleeping(true);
      }
     }
     boolean emberFixture=java.util.Set.of("charmander","charmeleon","charizard","moltres","ponyta","rapidash").contains(current.getSpeciesSlug());
     // The ember fixtures need nighttime for their flame checks, then restore
     // daytime for every following species so natural run eligibility remains valid.
     mc.getSingleplayerServer().overworld().setDayTime(emberFixture&&phase>=27&&phase<54?18000L:1000L);
     // Keep the fixture's movement deterministic while still exercising its real travel
     // and render path. The goals are removed at spawn, so no pathfinding competes with
     // the controlled velocity used to select the locomotion clips.
     current.setNoAi(false);current.getNavigation().stop();
     if(current.getX()>2.5)direction=-1;if(current.getX()<-2.5)direction=1;
     double animationVelocity=animationVelocity(phase);
     if (checkNewTravelMode(current.getSpeciesSlug()) && phase >= 39 && phase < 47)
      animationVelocity = 0.34D;
     // Preserve ordinary land gravity: resetting Y to zero on every server
     // update prevents the negative collision step that maintains onGround,
     // which correctly disqualifies a production creature from ground runs.
     double vertical=current.isFlyingSpecies()||current.isAquaticSpecies()&&current.isInWater()?0.0D:current.getDeltaMovement().y;
     if(animationVelocity>0.0D){
      current.setDeltaMovement(direction*animationVelocity,vertical,0);
      current.needsSync=true;
     } else {
      current.setDeltaMovement(0,vertical,0);
     }
    }
    });
  }
  private static boolean checkNewTravelMode(String slug) {
   return SpeciesDefinitions.get(slug).nationalPokedexNumber() > 151
       && ((Boolean.getBoolean("minemon.clientSmokeAir") && fixtureAir(slug))
           || (Boolean.getBoolean("minemon.clientSmokeWater") && fixtureWater(slug)));
  }

  private static void observeTravelClip(MinemonCreature entity, int phase) {
   String slug = entity.getSpeciesSlug();
   var clips = SpeciesDefinitions.get(slug).clips();
   String selected = entity.getSelectedAnimationForValidation();
   if (selected == null) return;
   boolean water = fixtureWater(slug) && entity.isInWater();
   if (!water && (!fixtureAir(slug) || !entity.isFlyingSpecies())) return;
   var states = observedTravelClips.computeIfAbsent(slug, key -> new java.util.HashSet<>());
   String prefix = water ? "water_" : "air_";
   if ((phase < 8 || phase >= 68) && (selected.equals(clips.get(prefix + "idle"))
       || water && selected.equals(clips.get("surface_water_idle")))) states.add("idle");
   if (phase >= 14 && phase < 27 && (selected.equals(clips.get(water ? "water_swim" : "air_fly"))
       || water && selected.equals(clips.get("surface_water_swim")))) states.add("travel");
   if (phase >= 39 && phase < 50 && selected.equals(clips.get(prefix + "fast"))) states.add("fast");
  }

  private static void observeStateClip(MinemonCreature entity, int phase) {
   if (phase < ATTACK_FIXTURE_PHASE) return;
   String slug = entity.getSpeciesSlug();
   var clips = SpeciesDefinitions.get(slug).clips();
   String selected = entity.getSelectedAnimationForValidation();
   if (selected == null) return;
   var states = observedStateClips.computeIfAbsent(slug, key -> new java.util.HashSet<>());
   if (entity.isAttackAnimationActive() && selected.equals(clips.get("physical_attack"))) states.add("attack");
   if (entity.hurtTime > 0 && selected.equals(clips.get("recoil"))) states.add("hurt");
   if (entity.isSleeping() && java.util.Set.of("night_sleep", "night_sleep_water", "night_sleep_land",
       "sleep", "water_sleep", "water_idle", "water_swim", "surface_water_swim",
       "surfacewater_swim", "water_surface_swim", "ground_sleep").stream().map(clips::get).anyMatch(selected::equals))
    states.add("sleep");
  }

  private static double animationVelocity(int phase) {
   if(phase<8 || phase>=54)return 0.0D;
   if(phase<16)return (phase-7)*0.00625D;
   if(phase<24)return 0.05D;
   if(phase<27)return (27-phase)*0.0166667D;
   if(phase<34)return 0.0D;
   if(phase<38)return (phase-33)*0.03D;
   if(phase<47)return 0.12D;
   if(phase<49)return 0.16D;
   if(phase<52)return 0.05D;
   return 0.0D;
  }
  private static boolean isSettledClipSample(int phase) {
   if(!clipHasSettled(renderedPhaseSpecies))return false;
   // Ignore samples at phase boundaries; the model renderer can run before
   // GeckoLib has evaluated this tick's controller predicate.
   return (phase>=3&&phase<8) || (phase>=12&&phase<16) || (phase>=18&&phase<24)
     || (phase>=25&&phase<27) || (phase>=29&&phase<34) || (phase>=36&&phase<38)
     || (phase>=41&&phase<47) || (phase>=47&&phase<49) || (phase>=50&&phase<54) || phase>=68;
  }
  private static final String VALIDATION_PHASE_PREFIX="minemon-validation-phase:";
  private static void setValidationPhase(MinemonCreature entity,int phase) {
   if(!Boolean.getBoolean("minemon.clientSmokeTest"))return;
   String marker=VALIDATION_PHASE_PREFIX+phase;
   boolean phaseChanged=entity.getCustomName()==null||!marker.equals(entity.getCustomName().getString());
   entity.setCustomName(net.minecraft.network.chat.Component.literal(marker));
   entity.setCustomNameVisible(false);
   if(!entity.level().isClientSide()&&phase>=34&&phase<50
       &&!entity.isFlyingSpecies()&&!SpeciesBehaviorProfiles.isAquatic(entity.getSpeciesSlug())
       &&!(entity.getSpeciesSlug().equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose"))) {
    // This fixture scripts velocities and removes movement goals. Its run
    // prerequisite must also be scripted: an unrelated random gait pause
    // otherwise cancels SPONTANEOUS_RUN between server metadata packets.
    // Preserve the natural phase/depth counters and every rendered assertion.
    var cycle=net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING);entity.naturalCycle().save(cycle);
    cycle.putBoolean("NaturalGaitWalking",true);cycle.putInt("NaturalGaitTicks",100);
    entity.naturalCycle().restore(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,entity.registryAccess(),cycle.buildResult()));
   }
   entity.setSpontaneousRunForValidation(phase>=34&&phase<50);
   if(phaseChanged&&entity.level() instanceof net.minecraft.server.level.ServerLevel level) {
    // Each of the 80 fixture phases still waits for two real rendered samples.
    // Send the changed phase through the normal network packet immediately,
    // rather than adding the entity tracker's multi-tick delay to every phase.
    var changes=entity.getEntityData().packDirty();
    if(changes!=null)level.getChunkSource().sendToTrackingPlayersAndSelf(entity,
        new net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket(entity.getId(),changes));
   }
  }
  private static Integer validationPhase(MinemonCreature entity) {
   if(!Boolean.getBoolean("minemon.clientSmokeTest")||entity.getCustomName()==null)return null;
   String marker=entity.getCustomName().getString();
   if(!marker.startsWith(VALIDATION_PHASE_PREFIX))return null;
   try {int phase=Integer.parseInt(marker.substring(VALIDATION_PHASE_PREFIX.length()));return phase>=0&&phase<SPECIES_TEST_WINDOW?phase:null;}
   catch(NumberFormatException ignored) {return null;}
  }
  private static String locomotionState(int phase) {
   if(phase<8)return "IDLE_INITIAL";
   if(phase<16)return "WALK_START";
   if(phase<24)return "WALK_STEADY";
   if(phase<27)return "WALK_DECEL";
   if(phase<34)return "IDLE_RETURN";
   if(phase<38)return "RUN_START";
   if(phase<47)return "RUN_STEADY";
   if(phase<54)return "RUN_DECEL";
   return "IDLE_FINAL";
  }
  private static boolean hasSelectedClip(String slug,String state,String clip) {
   return clip!=null && articulationClips.getOrDefault(slug,java.util.Map.of()).getOrDefault(state,java.util.Set.of()).contains(clip);
  }
  private static boolean hasSelectedWaterClip(String slug,String state,boolean idle) {
   var definition=SpeciesDefinitions.get(slug);
   if(definition==null)return false;
   String surface=idle
       ?firstMappedClip(definition,"surface_water_idle","surfacewater_idle","water_surface_idle","water_idle")
       :firstMappedClip(definition,"surface_water_swim","surfacewater_swim","water_surface_swim","water_swim");
   String submerged=idle
       ?firstMappedClip(definition,"water_idle","water_surface_idle","surface_water_idle","surfacewater_idle")
       :firstMappedClip(definition,"water_swim","water_surface_swim","surface_water_swim","surfacewater_swim");
   if(surface==null&&submerged==null)
    return hasSelectedClip(slug,state,idle?definition.idle():definition.walk());
   return hasSelectedClip(slug,state,surface)||hasSelectedClip(slug,state,submerged);
  }
  private static boolean hasVelocitySample(String slug,String state,String clip,boolean aboveRunThreshold) {
   for(String sample:articulationInputs.getOrDefault(slug,java.util.Map.of()).getOrDefault(state,java.util.Set.of())) {
    if(!sample.contains("clip="+clip+",velocitySqr="))continue;
    int start=sample.indexOf("velocitySqr=")+12;int end=sample.indexOf(',',start);
    if(end<0)continue;
    double speedSqr=Double.parseDouble(sample.substring(start,end));
    if((speedSqr>0.01D)==aboveRunThreshold)return true;
   }
   return false;
  }
  private static int movingJointCount(String slug,String state) {
   int moved=0;
   for(String joint:profileJoints(slug,state)) {
    float[] range=articulationRanges.getOrDefault(slug,java.util.Map.of()).get(state+":"+joint);
    if(range==null)continue;
    for(int axis=0;axis<6;axis++)if(range[axis+6]-range[axis]>(axis<3?0.02F:0.05F)){moved++;break;}
   }
   return moved;
  }
  private static boolean sourceStaticIdle(String slug) {
   // Gengar's native ground_idle is a fixed pose; its body/tail float is
   // verified independently in the real airborne smoke.
   if(slug.equals("gengar")&&!fixtureAir(slug))return true;
   var profiles=ADDITIONAL_PROFILES.getOrDefault(slug,java.util.Map.of());
   if(fixtureWater(slug)&&profiles.containsKey("water_idle"))return false;
   return !java.util.Set.of("fearow","articuno","zapdos","moltres","mewtwo").contains(slug)&&profiles.containsKey("idle_static");
  }
  private static boolean sourcePoseTransition(String slug) {
   // A water visitor can use native, fixed water_idle/water_swim poses rather
   // than cyclic gait joints. Compare its separately profiled water poses.
   // Gengar's generated body/tail float remains covered by its airborne smoke.
   String profile=fixtureWater(slug)?"water_pose_transition":"pose_transition";
   return !java.util.Set.of("gengar","fearow","articuno","zapdos","moltres","mewtwo").contains(slug)
       &&ADDITIONAL_PROFILES.getOrDefault(slug,java.util.Map.of()).containsKey(profile);
  }
  private static int validateSourcePoseTransition(String slug,String idleState,String movementState) {
   String profileKey=fixtureWater(slug)?"water_pose_transition":"pose_transition";
   var profile=ADDITIONAL_PROFILES.getOrDefault(slug,java.util.Map.of()).get(profileKey);
   if(profile==null||profile.isEmpty())throw new IllegalStateException("Missing source pose transition profile for "+slug);
   if(articulationSampleCounts.getOrDefault(slug,java.util.Map.of()).getOrDefault(idleState,0)<2
      ||articulationSampleCounts.getOrDefault(slug,java.util.Map.of()).getOrDefault(movementState,0)<2)
    throw new IllegalStateException("Insufficient settled pose samples for "+slug+" states="+idleState+"/"+movementState);
   int transitioned=0;
   for(String joint:profile) {
    float[] idle=articulationRanges.getOrDefault(slug,java.util.Map.of()).get(idleState+":"+joint);
    float[] movement=articulationRanges.getOrDefault(slug,java.util.Map.of()).get(movementState+":"+joint);
    if(idle==null||movement==null)throw new IllegalStateException("Missing settled source pose "+slug+":"+joint);
    for(int axis=0;axis<6;axis++) {
     float tolerance=axis<3?0.02F:0.05F;
     if(!Float.isFinite(idle[axis])||!Float.isFinite(idle[axis+6])||idle[axis+6]<idle[axis]
        ||idle[axis+6]-idle[axis]>tolerance||!Float.isFinite(movement[axis])
        ||!Float.isFinite(movement[axis+6])||movement[axis+6]<movement[axis]
        ||movement[axis+6]-movement[axis]>tolerance)
      throw new IllegalStateException("Native source pose should settle without invented cyclic movement for "+slug+":"+joint);
     float idlePose=(idle[axis]+idle[axis+6])*0.5F;
     float movementPose=(movement[axis]+movement[axis+6])*0.5F;
     if(Math.abs(movementPose-idlePose)>tolerance){transitioned++;break;}
    }
   }
   if(transitioned<1)throw new IllegalStateException("Native movement pose did not articulate any profiled joint for "+slug);
   return transitioned;
  }
  private static void validateSourceStaticIdle(String slug) {
   if(articulationSampleCounts.getOrDefault(slug,java.util.Map.of()).getOrDefault("IDLE_FINAL",0)<2)
    throw new IllegalStateException("Insufficient static idle samples for "+slug);
   for(String joint:profileJoints(slug,"IDLE_FINAL")) {
    float[] range=articulationRanges.getOrDefault(slug,java.util.Map.of()).get("IDLE_FINAL:"+joint);
    if(range==null)throw new IllegalStateException("Missing static idle pose "+slug+":"+joint);
    for(int axis=0;axis<6;axis++) {
     if(!Float.isFinite(range[axis])||!Float.isFinite(range[axis+6])||range[axis+6]<range[axis])
      throw new IllegalStateException("Invalid static idle sample for "+slug+":"+joint);
     // Runtime preparation derives air_idle from the static source pose,
     // adding Z sway to BOTH hand segments and Y sway to all three tails.
     // Validate those authored amplitudes; every other channel stays static.
     double permittedSway=0;
     if(slug.equals("haunter")&&fixtureAir(slug)){
      if(axis==2&&java.util.Set.of("hand_left1","hand_right1").contains(joint))
       permittedSway=2*(Math.toRadians(2.2)+.055);
      else if(axis==2&&java.util.Set.of("hand_left2","hand_right2").contains(joint))
       permittedSway=2*Math.toRadians(2.2*.55);
      else if(axis==1&&java.util.Set.of("tail1","tail2","tail3").contains(joint))
       permittedSway=2*Math.toRadians(2.5*(joint.equals("tail1")?1:joint.equals("tail2")?.65:.4));
     }
     if(permittedSway>0){
      float observed=range[axis+6]-range[axis];
      if(observed<=.02F||observed>permittedSway+.005)
       throw new IllegalStateException("Haunter authored idle sway out of bounds: "+joint+" axis="+axis
           +" observed="+observed+" maximum="+permittedSway);
      continue;
     }
     if(range[axis+6]-range[axis]>(axis<3?0.02F:0.05F))
      throw new IllegalStateException("Native static idle pose was not stable for "+slug+":"+joint);
    }
   }
  }
  private static void validateArticulationProfiles() throws java.io.IOException {
   StringBuilder report=new StringBuilder();
   int passed=0,knownFallbacks=0;
   for(String slug:java.util.List.of("charmander","charmeleon","charizard")) {
    if(!species.contains(slug))continue;
    var ranges=tailFlameRanges.getOrDefault(slug,java.util.Map.of());var flameIdle=ranges.get("idle");var flameWalk=ranges.get("walk");
    String expected="animation."+slug+".minemon_tail_flame";
    boolean animatedFlame=flameIdle!=null&&flameWalk!=null&&tailFlameClips.getOrDefault(slug,java.util.Set.of()).contains(expected);
    for(int axis=0;axis<3&&animatedFlame;axis++)animatedFlame=flameIdle[axis+3]-flameIdle[axis]>0.01F&&flameWalk[axis+3]-flameWalk[axis]>0.01F;
    if(!animatedFlame)throw new IllegalStateException(slug+" tail flame did not animate independently during idle and walk; idle="+java.util.Arrays.toString(flameIdle)+" walk="+java.util.Arrays.toString(flameWalk)+" selected="+tailFlameClips.get(slug));
    Files.writeString(Path.of("client-validation.txt"),"PASS "+slug.toUpperCase(java.util.Locale.ROOT)+" TAIL FLAME: independent clip="+tailFlameClips.get(slug)+" changed in idle range="+java.util.Arrays.toString(flameIdle)+" and walk range="+java.util.Arrays.toString(flameWalk)+".\n",StandardOpenOption.APPEND);
   }
   for(var entry:ARTICULATION_PROFILES.entrySet()) {
    String slug=entry.getKey();
    if(!ARTICULATION_VALIDATION_SPECIES.contains(slug)||!species.contains(slug)
       ||slug.equals("alakazam")&&Boolean.getBoolean("minemon.clientSmokeAlakazamPose"))continue;
    var definition=SpeciesDefinitions.get(slug);
    if(definition==null)throw new IllegalStateException("Missing test profile species "+slug);
    String fallback=definition.movementFallback();
    if("static".equals(fallback)||"idle".equals(fallback)) {
    String expected=expectedWalk(slug,definition);
     if(!hasSelectedClip(slug,"WALK_STEADY",expected))throw new IllegalStateException("Fallback classification did not match selected walk clip for "+slug);
     if(ADDITIONAL_PROFILES.containsKey(slug)) {
      boolean sourceIdleMatches=fixtureWater(slug)
       ?hasSelectedWaterClip(slug,"IDLE_INITIAL",true)&&hasSelectedWaterClip(slug,"IDLE_FINAL",true)
       :hasSelectedClip(slug,"IDLE_INITIAL",expectedIdle(slug,definition))&&hasSelectedClip(slug,"IDLE_FINAL",expectedIdle(slug,definition));
      if(!sourceIdleMatches)
       throw new IllegalStateException("Source idle fallback did not select the expected clip for "+slug);
      if(sourceStaticIdle(slug))validateSourceStaticIdle(slug);
      else if(movingJointCount(slug,"IDLE_FINAL")<1)
       throw new IllegalStateException("Animated source idle fallback did not animate for "+slug);
     }
     knownFallbacks++;
     report.append("EXPECTED GAP ").append(slug).append(": fallback=").append(fallback)
       .append("; selected walk=").append(expected).append("; no gait pass claimed.\n");
     continue;
    }
    String walk=expectedWalk(slug,definition);
    String run=(fixtureAir(slug)&&!slug.equals("geodude"))||fixtureWater(slug)
      ?null:SpeciesAssetIndex.clip(slug,"ground_run","run");
    String idle=expectedIdle(slug,definition);
    boolean idleMatches=fixtureWater(slug)
      ?hasSelectedWaterClip(slug,"IDLE_INITIAL",true)&&hasSelectedWaterClip(slug,"IDLE_FINAL",true)&&hasSelectedWaterClip(slug,"IDLE_RETURN",true)
      :hasSelectedClip(slug,"IDLE_INITIAL",idle)&&hasSelectedClip(slug,"IDLE_FINAL",idle)&&hasSelectedClip(slug,"IDLE_RETURN",idle);
    if(!idleMatches)
     throw new IllegalStateException("Idle state selection did not return to expected clip for "+slug+" expected="+idle+" observed="+articulationClips.get(slug));
    boolean walkMatches=fixtureWater(slug)
      ?hasSelectedWaterClip(slug,"WALK_STEADY",false)&&hasSelectedWaterClip(slug,"WALK_START",false)&&hasSelectedWaterClip(slug,"WALK_DECEL",false)
      :hasSelectedClip(slug,"WALK_STEADY",walk)&&hasSelectedClip(slug,"WALK_START",walk)&&hasSelectedClip(slug,"WALK_DECEL",walk);
    if(!walkMatches)
     throw new IllegalStateException("Walk state selection failed for "+slug+" expected="+walk+" states="+articulationClips.get(slug)+" samples="+articulationSampleCounts.get(slug)+" measured="+articulationInputs.get(slug));
    if(run!=null&&!hasSelectedClip(slug,"RUN_STEADY",run))
     throw new IllegalStateException("Run state selection failed for "+slug+" expected="+run+" states="+articulationClips.get(slug));
    if(run!=null) {
     var deceleration=articulationClips.getOrDefault(slug,java.util.Map.of()).getOrDefault("RUN_DECEL",java.util.Set.of());
     boolean observedLowerSpeed=hasVelocitySample(slug,"RUN_DECEL",walk,false)||hasVelocitySample(slug,"RUN_DECEL",idle,false);
     if(!deceleration.contains(run)||java.util.Collections.disjoint(deceleration,java.util.List.of(walk,idle))
        ||!hasVelocitySample(slug,"RUN_DECEL",run,true)||!observedLowerSpeed)
      throw new IllegalStateException("Run deceleration did not transition from run to a lower-speed state for "+slug+" run="+run+" walk="+walk+" idle="+idle+" observed="+deceleration+" measured="+articulationInputs.getOrDefault(slug,java.util.Map.of()).get("RUN_DECEL"));
    }
    int walkJoints=movingJointCount(slug,"WALK_STEADY");
    if(slug.equals("geodude")) {
     for(String state:java.util.List.of("WALK_STEADY","IDLE_FINAL")) {
      float[] torso=articulationRanges.getOrDefault(slug,java.util.Map.of()).get(state+":torso");
      if(torso==null||Math.abs(torso[0])>.2F||Math.abs(torso[6])>.2F)
       throw new IllegalStateException("Geodude must hover without torso rolling in "+state);
     }
     float[] torso=articulationRanges.getOrDefault(slug,java.util.Map.of()).get("RUN_STEADY:torso");
     if(torso==null||torso[6]-torso[0]<1.0F)
      throw new IllegalStateException("Geodude running must visibly roll its rendered torso");
     report.append("GEODUDE: rendered idle and normal travel hover without rolling; running alone rolls.\n");
    }
    int runJoints=run==null?0:movingJointCount(slug,"RUN_STEADY");
    int minimum=slug.equals("charmander")?2:1;
    int idleJoints=movingJointCount(slug,"IDLE_FINAL");
    boolean staticIdle=sourceStaticIdle(slug);
    if(staticIdle)validateSourceStaticIdle(slug);
    boolean poseTransition=sourcePoseTransition(slug);
    int transitionedJoints=poseTransition?validateSourcePoseTransition(slug,"IDLE_FINAL","WALK_STEADY"):0;
    if((!staticIdle&&!poseTransition&&idleJoints<minimum)||(!poseTransition&&walkJoints<minimum)
       ||(poseTransition&&(idleJoints!=0||walkJoints!=0))||(run!=null&&runJoints<minimum))
     throw new IllegalStateException("Relevant locomotion joints did not animate for "+slug+" idle="+idleJoints+" walk="+walkJoints+" run="+runJoints+" required="+minimum);
    if(slug.equals("fearow")&&fixtureAir(slug))report.append("FEAROW FLIGHT: adapted source air pose lifts the head, aligns the feet and renders compatible wing beats.\n");
    if(slug.equals("spearow")&&fixtureAir(slug))report.append("SPEAROW FLIGHT: model-specific air clips flap all three retained wing joints; ground walk is not selected in air.\n");
    else if(staticIdle)report.append("SOURCE STATIC IDLE ").append(slug).append(": native stance stable; no idle oscillation claimed.\n");
    if(poseTransition)report.append("SOURCE STATIC POSE TRANSITION ").append(slug).append(": native idle and movement clips are stable poses; profiled joints changed between settled poses=").append(transitionedJoints).append(".\n");
    passed++;
    report.append("PASS ").append(slug).append(": idle/walk").append(run==null?" (no source run clip)":"/run").append(" clips selected; profile joints changed idle=")
      .append(idleJoints).append(" walk=").append(walkJoints).append(" run=").append(runJoints).append("; transition samples=")
      .append(articulationClips.get(slug)).append("; synchronized inputs=").append(articulationInputs.get(slug)).append(".\n");
   }
   var selectedProfiles=ARTICULATION_VALIDATION_SPECIES.stream().filter(species::contains).collect(java.util.stream.Collectors.toSet());
   Files.writeString(Path.of("client-validation.txt"),"ARTICULATION PROFILES: passed="+passed+" expected fallback gaps="+knownFallbacks+" selected profiles="+selectedProfiles.size()+" detailed scope="+selectedProfiles+"; unselected species were not tested in this targeted run.\n"+report,StandardOpenOption.APPEND);
  }
  private static String expectedIdle(String slug,SpeciesDefinitions.Definition definition) {
   if(fixtureWater(slug)) {
    String water=fixtureSurface(slug)?firstMappedClip(definition,"surface_water_idle","surfacewater_idle","water_surface_idle","water_idle"):firstMappedClip(definition,"water_idle","water_surface_idle","surface_water_idle","surfacewater_idle");
    if(water!=null)return water;
   }
   String air=fixtureAir(slug)?SpeciesAssetIndex.clip(slug,"air_idle","air_idle"):null;
   return air==null?definition.idle():air;
  }
  private static String expectedWalk(String slug,SpeciesDefinitions.Definition definition) {
   if(slug.equals("geodude"))return definition.idle();
   if(fixtureWater(slug)) {
    String water=fixtureSurface(slug)?firstMappedClip(definition,"surface_water_swim","surfacewater_swim","water_surface_swim","water_swim"):firstMappedClip(definition,"water_swim","water_surface_swim","surface_water_swim","surfacewater_swim");
    if(water!=null)return water;
   }
   if(!fixtureAir(slug))return definition.walk();
   String air=SpeciesAssetIndex.clip(slug,"air_fly","air_fly");
   if(air==null)air=SpeciesAssetIndex.clip(slug,"air_glide","air_glide");
   if(air==null)air=SpeciesAssetIndex.clip(slug,"air_idle","air_idle");
   return air==null?definition.walk():air;
  }
  private static String firstMappedClip(SpeciesDefinitions.Definition definition,String... keys) {
   for(String key:keys) {String clip=definition.clips().get(key);if(clip!=null)return clip;}
   return null;
  }
}
