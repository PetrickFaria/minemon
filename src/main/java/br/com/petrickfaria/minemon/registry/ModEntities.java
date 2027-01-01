package br.com.petrickfaria.minemon.registry;
import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.*;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;
public final class ModEntities {
 public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE,Minemon.MOD_ID);
 public static final Supplier<EntityType<ElementalProjectile>> ELEMENTAL_PROJECTILE=ENTITIES.register("elemental_projectile",id->EntityType.Builder.<ElementalProjectile>of(ElementalProjectile::new,MobCategory.MISC).sized(.25F,.25F).clientTrackingRange(8).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE,id)));
 public static final Supplier<EntityType<CaptureBallProjectile>> CAPTURE_BALL=ENTITIES.register("capture_ball",id->EntityType.Builder.<CaptureBallProjectile>of(CaptureBallProjectile::new,MobCategory.MISC).sized(.35F,.35F).clientTrackingRange(8).updateInterval(1).build(ResourceKey.create(Registries.ENTITY_TYPE,id)));
 public static final Map<String,Supplier<EntityType<MinemonCreature>>> SPECIES=register();
 public static final Supplier<EntityType<MinemonCreature>> BULBASAUR=SPECIES.get("bulbasaur");
 private static Map<String,Supplier<EntityType<MinemonCreature>>> register(){
  Map<String,Supplier<EntityType<MinemonCreature>>> map=new LinkedHashMap<>();
  for(var d:SpeciesDefinitions.ALL.values())map.put(d.slug(),ENTITIES.register(d.slug(),id->{
   EntityType.EntityFactory<MinemonCreature> factory=SpeciesBehaviorProfiles.canFly(d.slug())||d.hasFlyingForm()?MinemonFlyingCreature::new:
       SpeciesBehaviorProfiles.waterCapable(d.slug())?MinemonAquaticCreature::new:MinemonCreature::new;
   float width = d.nationalPokedexNumber() > 151 ? d.width() : ModelMetrics.width(d.slug(), d.scale());
   float height = d.nationalPokedexNumber() > 151 ? d.height() : ModelMetrics.height(d.slug(), d.scale());
   return EntityType.Builder.of(factory,MobCategory.CREATURE).sized(width,height).clientTrackingRange(10).build(ResourceKey.create(Registries.ENTITY_TYPE,id));
  }));
  return Collections.unmodifiableMap(map);
 }
 @net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID)
 public static final class Attributes {
  @SubscribeEvent public static void register(EntityAttributeCreationEvent event){for(var e:SPECIES.entrySet())event.put(e.getValue().get(),MinemonCreature.createAttributes(SpeciesDefinitions.get(e.getKey())).build());}
 }
 private ModEntities(){}
}
