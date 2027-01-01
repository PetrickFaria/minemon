package br.com.petrickfaria.minemon.entity;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class SpeciesDefinitions {
 public record Definition(int nationalPokedexNumber,String slug,String name,String model,String texture,String shinyTexture,String animation,String mode,float scale,float width,float height,double health,double attack,double speed,int eggBase,int eggSpots,String idle,String walk,String movementFallback,int attackTicks,Map<String,String> clips,TextureSequence textureSequence,TextureSequence shinyTextureSequence,Map<String,TextureForm> textureForms,Map<String,Definition> modelForms) {
  public boolean hasFlyingForm() {
   return modelForms.values().stream().anyMatch(form -> form.mode().equals("air"));
  }
  public String nextModelForm(String current) {
   var forms = new ArrayList<>(modelForms.keySet());
   int next = forms.indexOf(current) + 1;
   return next == forms.size() ? "" : forms.get(next);
  }
 }
 public record TextureForm(String texture, String shiny) {}
 public record TextureSequence(List<String> frames, int fps, boolean loop) {
  public String frameAt(int tick) {
   long frame = (long)Math.max(0, tick) * fps / 20L;
   return frames.get(loop ? (int)(frame % frames.size()) : (int)Math.min(frame, frames.size()-1));
  }
 }
 public static final Map<String,Definition> ALL=load();
 private static Map<String,Definition> load() {
  Map<String,Definition> result=new LinkedHashMap<>();
  try(InputStream in=SpeciesDefinitions.class.getResourceAsStream("/data/minemon_gen1/runtime_species.json")) {
   if(in==null)throw new IllegalStateException("Missing runtime species manifest");
   for(JsonElement element:JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonArray()) {
    Definition d=readDefinition(element.getAsJsonObject(), false);
    if(result.put(d.slug(),d)!=null)throw new IllegalStateException("Duplicate species "+d.slug());
   }
  }catch(Exception e){throw new IllegalStateException("Could not load runtime species",e);}
  return Collections.unmodifiableMap(result);
 }
 private static Definition readDefinition(JsonObject o, boolean alternate) {
    Map<String,String> clips=new HashMap<>();o.getAsJsonObject("clips").entrySet().forEach(e->clips.put(e.getKey(),e.getValue().getAsString()));
    String slug=str(o,"slug");
    if(slug.equals("alakazam"))clips.put("meditate","animation.alakazam.meditate");
    CompatibleLocomotion.apply(slug,clips);
    if (o.has("supplementalClips"))
     o.getAsJsonObject("supplementalClips").entrySet().forEach(e->clips.putIfAbsent(e.getKey(),e.getValue().getAsString()));
    JsonObject authoredLocomotion = o.getAsJsonObject("authoredLocomotion");
    if (authoredLocomotion != null)
     authoredLocomotion.entrySet().forEach(e -> clips.put(e.getKey(), e.getValue().getAsString()));
    clips.put("awake_rest","animation."+slug+".minemon_awake_rest");
    if(slug.equals("vaporeon")) clips.put("awake_rest_water","animation.vaporeon.minemon_awake_rest_water");
    clips.put("night_sleep","animation."+slug+".minemon_night_sleep");
    if(slug.equals("vaporeon")){
     clips.put("night_sleep_land","animation.vaporeon.minemon_night_sleep_land");
     clips.put("night_sleep_water","animation.vaporeon.minemon_night_sleep_water");
    }
    // Jynx/Magmar/Victreebel factors were derived from the selected geo mesh:
    // sum cube volume and vertical extent, balanced geometrically against the
    // approved Electabuzz/Rhydon render bounds. The source manifest stays raw.
    float factor=switch(slug){
     case "pidgeot" -> 1.10F;
     case "seaking" -> 0.75F;
     case "dewgong" -> 0.50F;
     case "kangaskhan" -> 0.75F;
     case "snorlax" -> 0.75F*0.90F;
     case "venusaur" -> 0.75F*0.90F;
     case "jynx" -> 0.965F/o.get("scale").getAsFloat();
     case "magmar" -> 1.47F/o.get("scale").getAsFloat();
     case "victreebel" -> (1.46F*0.85F*0.90F)/o.get("scale").getAsFloat();
     default -> 1.0F;
    };
    var profile=alternate ? null : SpeciesBehaviorProfiles.profile(slug);
    boolean ground=profile==SpeciesBehaviorProfiles.Profile.GROUND||profile==SpeciesBehaviorProfiles.Profile.GROUND_FLIGHT
        ||profile==SpeciesBehaviorProfiles.Profile.GROUND_FLOAT_CYCLE||profile==SpeciesBehaviorProfiles.Profile.WATER_VISITOR;
    String idle=ground?clips.getOrDefault("ground_idle",str(o,"idle")):str(o,"idle");
    String walk=ground?clips.getOrDefault("ground_walk",str(o,"walk")):str(o,"walk");
    boolean hasGroundGait = CompatibleLocomotion.groundGait(slug)
        || authoredLocomotion != null && authoredLocomotion.has("ground_walk");
    String fallback=hasGroundGait?null:o.has("movement_fallback")&&!o.get("movement_fallback").isJsonNull()?o.get("movement_fallback").getAsString():null;
    float width=o.get("width").getAsFloat()*factor,height=o.get("height").getAsFloat()*factor;
    if(slug.equals("jynx")||slug.equals("magmar")){width=1.05F;height=2.25F;}
    else if(slug.equals("victreebel")){width=1.10F*0.85F*0.90F;height=1.70F*0.85F*0.90F;}
    Map<String,TextureForm> forms = new HashMap<>();
    if (o.has("texture_forms")) o.getAsJsonObject("texture_forms").entrySet().forEach(form -> {
     JsonObject textures = form.getValue().getAsJsonObject();
     forms.put(form.getKey(), new TextureForm(str(textures, "texture"), str(textures, "shiny_texture")));
    });
    Map<String,Definition> modelForms = new LinkedHashMap<>();
    if (o.has("model_forms")) o.getAsJsonObject("model_forms").entrySet().forEach(form -> {
     var appearance = o.deepCopy();
     for (String key : List.of("model_forms", "texture_forms", "texture_sequence", "shiny_texture_sequence"))
      appearance.remove(key);
     form.getValue().getAsJsonObject().entrySet().forEach(asset -> appearance.add(asset.getKey(), asset.getValue()));
     modelForms.put(form.getKey(), readDefinition(appearance, true));
    });
    return new Definition(o.get("nationalPokedexNumber").getAsInt(),str(o,"slug"),str(o,"name"),str(o,"model"),str(o,"texture"),o.has("shiny_texture")?str(o,"shiny_texture"):null,str(o,"animation"),str(o,"mode"),o.get("scale").getAsFloat()*factor,width,height,o.get("health").getAsDouble(),o.get("attack").getAsDouble(),o.get("speed").getAsDouble(),o.get("eggBase").getAsInt(),o.get("eggSpots").getAsInt(),idle,walk,fallback,o.has("attackTicks")?o.get("attackTicks").getAsInt():0,Collections.unmodifiableMap(clips),sequence(o,"texture_sequence"),sequence(o,"shiny_texture_sequence"),Map.copyOf(forms),Collections.unmodifiableMap(modelForms));
 }
 private static TextureSequence sequence(JsonObject species, String key) {
  if (!species.has(key)) return null;
  var sequence = species.getAsJsonObject(key);
  List<String> frames = new ArrayList<>();
  sequence.getAsJsonArray("frames").forEach(frame -> frames.add(frame.getAsString()));
  int fps = sequence.get("fps").getAsInt();
  if (frames.isEmpty() || fps <= 0) throw new IllegalArgumentException("Invalid texture sequence: " + key);
  return new TextureSequence(List.copyOf(frames), fps, sequence.get("loop").getAsBoolean());
 }
 private static String str(JsonObject o,String key){return o.get(key).getAsString();}
 public static Definition get(String slug){return ALL.get(slug);}
 public static Definition appearance(String species, String form) {
  var base = get(species);
  return base.modelForms().getOrDefault(form, base);
 }
 private SpeciesDefinitions(){}
}
