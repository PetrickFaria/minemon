package br.com.petrickfaria.minemon;
import br.com.petrickfaria.minemon.entity.*;
import com.google.gson.*;
import java.nio.file.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class NightSleepAssetTest {
 private JsonObject animations(SpeciesDefinitions.Definition d)throws Exception{
  var root=Path.of(System.getProperty("minemon.testResources"));
  var file=root.resolve(d.animation().replace("assets/minemon/", "assets/minemon_gen1/geckolib/"));
  return JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("animations");
 }
 @Test public void allSpeciesHaveLoopingSleepWithOriginalBlinkBones() throws Exception {
  var root=Path.of(System.getProperty("minemon.testResources"));
  for(var d:SpeciesDefinitions.ALL.values()){
   var file=root.resolve(d.animation().replace("assets/minemon/", "assets/minemon_gen1/geckolib/"));
   var animations=JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("animations");
   var sleep=animations.getAsJsonObject(d.clips().get("night_sleep"));
   assertNotNull(d.slug(),sleep);
   if(d.slug().equals("growlithe")){
    assertEquals(.1,sleep.getAsJsonObject("bones").getAsJsonObject("eyelid_left").getAsJsonArray("position").get(0).getAsDouble(),.0001);
    assertEquals(-.1,sleep.getAsJsonObject("bones").getAsJsonObject("eyelid_right").getAsJsonArray("position").get(0).getAsDouble(),.0001);
   }
   if(d.slug().equals("haunter"))for(String side:java.util.List.of("left","right")){
    assertEquals(-.15,sleep.getAsJsonObject("bones").getAsJsonObject("closed_eyelid_"+side).getAsJsonArray("position").get(2).getAsDouble(),.0001);
    assertEquals(.2,sleep.getAsJsonObject("bones").getAsJsonObject("pupil_"+side).getAsJsonArray("position").get(2).getAsDouble(),.0001);
   }assertTrue(d.slug(),sleep.get("loop").getAsBoolean());
   assertFalse(d.slug(),sleep.toString().matches("(?s).*\\b(?:q|query)\\.r\\..*"));
   String blinkName=d.clips().get("blink");
   if(blinkName!=null&&animations.has(blinkName)){
    var blink=animations.getAsJsonObject(blinkName).getAsJsonObject("bones");
    if(blink!=null)for(var bone:blink.keySet()){
     assertTrue(d.slug()+" holds native eye bone "+bone,sleep.getAsJsonObject("bones").has(bone));
     for(var channel:sleep.getAsJsonObject("bones").getAsJsonObject(bone).entrySet())
      assertFalse(d.slug()+" closed eye must hold rather than reopen",channel.getValue().isJsonObject());
    }
   }
  }
 }
 @Test public void gengarNightRestUsesASeatedPoseAndPidgeLineSleepsWithFoldedWings() throws Exception {
  var gengar=animations(SpeciesDefinitions.get("gengar"));
  var sleep=gengar.getAsJsonObject(SpeciesDefinitions.get("gengar").clips().get("night_sleep")).getAsJsonObject("bones");
  assertEquals(-1.2,sleep.getAsJsonObject("body").getAsJsonArray("position").get(1).getAsDouble(),.0001);
  for(String side:java.util.List.of("left","right")){
   assertEquals(58.0,sleep.getAsJsonObject("leg_"+side).getAsJsonArray("rotation").get(0).getAsDouble(),.0001);
   assertEquals(-72.0,sleep.getAsJsonObject("leg_"+side+"2").getAsJsonArray("rotation").get(0).getAsDouble(),.0001);
  }
  for(String slug:java.util.List.of("pidgey","pidgeotto","pidgeot")){
   var d=SpeciesDefinitions.get(slug);var source=animations(d);
   var sleepBones=source.getAsJsonObject(d.clips().get("night_sleep")).getAsJsonObject("bones");
   assertTrue(slug+" night sleep must retain its source folded-wing pose",sleepBones.has("wing_closed_left"));
   assertTrue(slug+" night sleep must keep the open wings in their ground pose",sleepBones.has("wing_open_left"));
   if(!slug.equals("pidgey")){
    assertEquals(java.util.List.of(0.0,0.0,0.0),asNumbers(sleepBones.getAsJsonObject("wings_open").getAsJsonArray("scale")));
    assertEquals(java.util.List.of(1.0,1.0,1.0),asNumbers(sleepBones.getAsJsonObject("wings_closed").getAsJsonArray("scale")));
   }
  }
 }
 @Test public void haunterFearowSleepAndSpearowWingbeatKeepTheirRequestedPoses() throws Exception {
  var haunter=animations(SpeciesDefinitions.get("haunter"));
  var haunterSleep=haunter.getAsJsonObject(SpeciesDefinitions.get("haunter").clips().get("night_sleep")).getAsJsonObject("bones");
  assertTrue(haunterSleep.getAsJsonObject("body").getAsJsonArray("rotation").get(2).getAsString().contains("math.sin"));
  for(String side:java.util.List.of("left","right")){
   assertEquals(90.0,haunterSleep.getAsJsonObject("hand_"+side+"1").getAsJsonArray("rotation").get(0).getAsDouble(),.0001);
   var nativeHand=haunter.getAsJsonObject("animation.haunter.ground_idle").getAsJsonObject("bones");
   assertEquals(nativeHand.get("hand_"+side+"2"),haunterSleep.get("hand_"+side+"2"));
   for(String name:nativeHand.keySet())if(name.startsWith("finger_"+side+"_"))
    assertEquals("Sleep preserves the natural spread and curl of every finger",nativeHand.get(name),haunterSleep.get(name));
  }
  var fearow=animations(SpeciesDefinitions.get("fearow"));
  var fearowSleep=fearow.getAsJsonObject(SpeciesDefinitions.get("fearow").clips().get("night_sleep")).getAsJsonObject("bones");
  assertEquals(85.0,fearowSleep.getAsJsonObject("head").getAsJsonArray("rotation").get(0).getAsDouble(),.0001);
  for(String side:java.util.List.of("left","right"))
   assertEquals("Fearow folds its wings into the grounded idle pose",
       animations(SpeciesDefinitions.get("fearow")).getAsJsonObject(SpeciesDefinitions.get("fearow").clips().get("ground_idle")).getAsJsonObject("bones").get("wing_open_"+side),
       fearowSleep.get("wing_open_"+side));
  var spearow=animations(SpeciesDefinitions.get("spearow"));
  var spearowFly=spearow.getAsJsonObject(SpeciesDefinitions.get("spearow").clips().get("air_fly"));
  var pidgey=animations(SpeciesDefinitions.get("pidgey"));
  var pidgeyFly=pidgey.getAsJsonObject("animation.pidgey.air_fly");
  assertEquals(pidgeyFly.get("animation_length"),spearowFly.get("animation_length"));
  for(String bone:java.util.List.of("body","wing_open_left","wing_open_left2","wing_open_left3","wing_open_right","wing_open_right2","wing_open_right3"))
   assertEquals("Spearow uses Pidgey's actual rhythm and articulated tracks: "+bone,
       pidgeyFly.getAsJsonObject("bones").get(bone),spearowFly.getAsJsonObject("bones").get(bone));
 }
 @Test public void fearowSwapsTheEffectiveWorldHeadAnglesIncludingBindAndParentPitch() throws Exception {
  var clips=animations(SpeciesDefinitions.get("fearow"));
  var fly=clips.getAsJsonObject("animation.fearow.minemon_air_fly").getAsJsonObject("bones");
  var night=clips.getAsJsonObject("animation.fearow.minemon_night_sleep").getAsJsonObject("bones");
  // Original night: 37.5 parent + (-80 + 0 -55 +105) = 7.5 degrees.
  // Original flight: 4.5 parent + (-75 -10 -65 +5) = -140.5 degrees.
  double[] bind={0,-17.5,-10,80,0,55,-90};
  var chain=java.util.List.of("body","torso","chest","neck","neck_2","neck3","head");
  double day=0,sleep=0;
  for(int i=0;i<chain.size();i++){
   String name=chain.get(i);
   double f=fly.has(name)&&fly.getAsJsonObject(name).has("rotation")?fly.getAsJsonObject(name).getAsJsonArray("rotation").get(0).getAsDouble():0;
   double n=night.has(name)&&night.getAsJsonObject(name).has("rotation")?night.getAsJsonObject(name).getAsJsonArray("rotation").get(0).getAsDouble():0;
   day-=bind[i]+f;sleep-=bind[i]+n;
  }
  assertEquals("Old night head orientation becomes the daylight flight pose",7.5,day,.0001);
  assertEquals("Old daylight head orientation becomes the night pose",-140.5,sleep,.0001);
 }
 @Test public void gengarUsesBothNativeFullClosedLidMeshesWithoutReplacingItsTexture() throws Exception {
  var d=SpeciesDefinitions.get("gengar");var clips=animations(d);
  var night=clips.getAsJsonObject(d.clips().get("night_sleep")).getAsJsonObject("bones");
  for(String side:java.util.List.of("left","right"))
   assertEquals(-.2,night.getAsJsonObject("closed_eyelid_"+side).getAsJsonArray("position").get(2).getAsDouble(),.0001);
 }
 @Test public void eeveeLineHasGroundSleepAndVaporeonHasSeparateWaterRestPose() throws Exception {
  for(String slug:java.util.List.of("eevee","jolteon","flareon","vaporeon")){
   var d=SpeciesDefinitions.get(slug);var source=animations(d);
   var sleep=source.getAsJsonObject(d.clips().get("night_sleep"));
   assertNotNull(slug+" generated night sleep",sleep);
   assertTrue(slug+" sleep loops",sleep.get("loop").getAsBoolean());
   assertEquals(slug,4.0,sleep.get("animation_length").getAsDouble(),.0001);
   var bones=sleep.getAsJsonObject("bones");
   assertTrue(slug+" lowers the body",bones.getAsJsonObject("body").getAsJsonArray("position").get(1).getAsDouble()<0);
   String blinkName=d.clips().get("blink");var blink=source.getAsJsonObject(blinkName).getAsJsonObject("bones");
   for(String eyeBone:blink.keySet()){
    assertTrue(slug+" holds closed native eye bone "+eyeBone,bones.has(eyeBone));
    var blinkPosition=blink.getAsJsonObject(eyeBone).getAsJsonObject("position").getAsJsonArray("0.0");
    assertEquals(slug+" keeps its closed blink offset",asNumbers(blinkPosition),asNumbers(bones.getAsJsonObject(eyeBone).getAsJsonArray("position")));
   }
  }
  var vaporeon=SpeciesDefinitions.get("vaporeon");
  assertNotNull(vaporeon.clips().get("night_sleep_land"));assertNotNull(vaporeon.clips().get("night_sleep_water"));
  var animations=animations(vaporeon);
  var land=animations.getAsJsonObject(vaporeon.clips().get("night_sleep_land")).getAsJsonObject("bones");
  var water=animations.getAsJsonObject(vaporeon.clips().get("night_sleep_water")).getAsJsonObject("bones");
  assertEquals(-1.1,land.getAsJsonObject("body").getAsJsonArray("position").get(1).getAsDouble(),.0001);
  assertEquals(-.2,water.getAsJsonObject("body").getAsJsonArray("position").get(1).getAsDouble(),.0001);
  assertEquals("animation.vaporeon.minemon_night_sleep_land",SpeciesAssetIndex.clip("vaporeon","night_sleep_land","night_sleep"));
  assertEquals("animation.vaporeon.minemon_night_sleep_water",SpeciesAssetIndex.clip("vaporeon","night_sleep_water","night_sleep"));
 }
 @Test public void spearowAndFearowFlightClipsUseModelWingsWithoutGroundGaits() throws Exception {
  for(String slug:java.util.List.of("spearow","fearow")){
   var d=SpeciesDefinitions.get(slug);var source=animations(d);
   assertEquals("animation."+slug+".minemon_air_fly",d.clips().get("air_fly"));
   assertEquals("animation."+slug+".minemon_air_idle",d.clips().get("air_idle"));
   var fly=source.getAsJsonObject(d.clips().get("air_fly"));assertTrue(slug,fly.get("loop").getAsBoolean());
   var bones=fly.getAsJsonObject("bones");
   for(String wing:slug.equals("spearow")
       ?java.util.List.of("wing_open_left","wing_open_left2","wing_open_left3","wing_open_right","wing_open_right2","wing_open_right3")
       :java.util.List.of("wing_open_left","wing_open_right"))
    assertTrue(slug+" must animate retained wing joint "+wing,bones.has(wing));
   if(slug.equals("fearow")){
    assertEquals(-22,bones.getAsJsonObject("body").getAsJsonArray("rotation").get(0).getAsInt());
    assertEquals(-15,bones.getAsJsonObject("head").getAsJsonArray("rotation").get(0).getAsInt());
    assertEquals(-5,bones.getAsJsonObject("leg_left").getAsJsonArray("rotation").get(2).getAsInt());
    assertEquals(5,bones.getAsJsonObject("leg_right").getAsJsonArray("rotation").get(2).getAsInt());
   }
  }
 }
 @Test public void fiveRequestedFlyersKeepFoldedWingsForNightSleep() throws Exception {
  for(String slug:java.util.List.of("spearow","fearow","articuno","zapdos","moltres")){
   var d=SpeciesDefinitions.get(slug);var source=animations(d);
   var sleep=source.getAsJsonObject(d.clips().get("night_sleep")).getAsJsonObject("bones");
   var ground=source.getAsJsonObject(d.clips().get("ground_idle")).getAsJsonObject("bones");
   boolean explicitFoldedWings=ground.keySet().stream().anyMatch(n->n.startsWith("wing_closed")||n.equals("wings_closed"));
   boolean closedRigVisibleByDefault=slug.equals("spearow")&&ground.has("wings_open")
       &&ground.getAsJsonObject("wings_open").get("scale").getAsDouble()==0.0;
   assertTrue(slug+" retains a static folded ground wing pose",explicitFoldedWings||closedRigVisibleByDefault);
   for(String bone:ground.keySet())if(bone.startsWith("wing_")||bone.equals("wings_open")||bone.equals("wings_closed")) {
    if(java.util.Set.of("articuno","zapdos","moltres").contains(slug)&&bone.startsWith("wing_closed_")
        &&sleep.has(bone)&&sleep.get(bone).toString().contains("math.sin")) {
     var axes=sleep.getAsJsonObject(bone).getAsJsonArray("rotation");
     assertEquals(slug+" keeps three rotation axes in the folded wing",3,axes.size());
    } else {
     assertEquals(slug+" holds ground wing pose while asleep: "+bone,ground.get(bone),sleep.get(bone));
    }
   }
   if(slug.equals("zapdos")) {
    assertEquals(0.0,sleep.getAsJsonObject("wings_open").get("scale").getAsDouble(),0.0);
    assertFalse("Zapdos cannot flap its open wings in sleep",sleep.has("wing_open_left"));
   } else if(java.util.Set.of("articuno","moltres").contains(slug)) {
    assertTrue(slug+" breathes in the folded posture",sleep.get("chest").toString().contains("math.sin"));
    for(String side:java.util.List.of("left","right")) {
     var wing=sleep.get("wing_open_"+side);
     assertTrue(slug+" never flaps an extended wing in sleep",wing==null||!wing.toString().contains("math.sin"));
    }
   } else {
    assertFalse(slug+" sleep cannot contain a flap oscillator",sleep.toString().contains("math.sin"));
   }
  }
 }
 @Test public void revisedBirdsMoveTheirHeadTailAndFlightJointsInAllSpeedBands() throws Exception {
  for(String slug:java.util.List.of("articuno","moltres")) {
   var definition=SpeciesDefinitions.get(slug);
   var clips=animations(definition);
   for(String key:java.util.List.of("air_idle","air_fly","air_fast")) {
    var bones=clips.getAsJsonObject(definition.clips().get(key)).getAsJsonObject("bones");
    for(String name:java.util.List.of("head","neck","tail_base","wing_open_left","wing_open_right","wing_open_left3","wing_open_right3")) {
     assertTrue(slug+"/"+key+" / "+name,bones.get(name).toString().contains("math.sin"));
    }
   }
   var attack=clips.getAsJsonObject(definition.clips().get("physical_attack"));
   assertEquals(slug,definition.attackTicks()/20.0,attack.get("animation_length").getAsDouble(),.00001);
   assertFalse(slug,attack.get("loop").getAsBoolean());
   assertTrue(slug,attack.getAsJsonObject("bones").getAsJsonObject("jaw").getAsJsonObject("rotation").size()>12);
  }
 }
 @Test public void legendaryFlightSelectsAnimatedOriginalRigAndSpearowShowsOpenWings() throws Exception {
  for(String slug:java.util.List.of("articuno","zapdos","moltres")){
   var d=SpeciesDefinitions.get(slug);var source=animations(d);
   String prefix="animation."+slug+(slug.equals("zapdos")?".minemon_legendary_":".minemon_");
   assertEquals(prefix+"air_fly",d.clips().get("air_fly"));
   assertEquals(prefix+"air_idle",d.clips().get("air_idle"));
   for(String side:java.util.List.of("left","right")){
    var clip=source.getAsJsonObject(d.clips().get("air_fly"));
    var wings=clip.getAsJsonObject("bones");
    String root="wing_open_"+side;
    assertTrue(slug+" animates its real wing hinge",wings.getAsJsonObject(root).get("rotation").toString().contains("math.sin"));
    for(String name:wings.keySet())if(name.startsWith(root+"_")||name.matches(root+"\\d+"))
     assertTrue(slug+" articulates wing segment "+name,wings.getAsJsonObject(name).get("rotation").toString().contains("math.sin"));
   }
  }
  var spearow=SpeciesDefinitions.get("spearow");var air=animations(spearow).getAsJsonObject(spearow.clips().get("air_fly")).getAsJsonObject("bones");
  assertEquals(java.util.List.of(1.0,1.0,1.0),asNumbers(air.getAsJsonObject("wings_open").getAsJsonArray("scale")));
  assertEquals(java.util.List.of(0.0,0.0,0.0),asNumbers(air.getAsJsonObject("wings_closed").getAsJsonArray("scale")));
 }
 private static java.util.List<Double> asNumbers(com.google.gson.JsonArray values){
  var result=new java.util.ArrayList<Double>();for(var value:values)result.add(value.getAsDouble());return result;
 }
}
