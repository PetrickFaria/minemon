package br.com.petrickfaria.minemon.entity;
/** Runtime paths are selected explicitly, never by the first variant in a catalog. */
public final class SpeciesAssetIndex {
 public static String resource(String slug,String category,String fallback) {
  return resource(SpeciesDefinitions.get(slug),category,fallback);
 }
 public static String resource(SpeciesDefinitions.Definition d,String category,String fallback) {
  if(d==null)return fallback;
  String path=switch(category){case "models"->d.model();case "textures"->d.texture();case "shiny"->d.shinyTexture();case "animations"->d.animation();default->null;};
  return path!=null&&path.startsWith("assets/minemon/")?path.substring("assets/minemon/".length()):fallback;
 }
 public static String clip(String slug,String preferred,String fallback) {
  return clip(SpeciesDefinitions.get(slug),preferred,fallback);
 }
 public static String clip(SpeciesDefinitions.Definition d,String preferred,String fallback) {
  if(d==null)return null;
  return d.clips().getOrDefault(preferred,d.clips().get(fallback));
 }
 private SpeciesAssetIndex(){}
}
