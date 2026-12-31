package br.com.petrickfaria.minemon.registry;
import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import br.com.petrickfaria.minemon.pokec.SoulItem;
import br.com.petrickfaria.minemon.pokec.SoulType;
import br.com.petrickfaria.minemon.item.PokemonTreatItem;
import br.com.petrickfaria.minemon.item.PokemonTreatType;
import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.item.PokecOwnedSpawnEggItem;
import java.util.*;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;
public final class ModItems {
 public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Minemon.MOD_ID);
 public static final Supplier<CreativeModeTab> MINEMON_TAB = TABS.register("minemon_gen1", () ->
     CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.minemon_gen1"))
         .icon(() -> ModItems.BULBASAUR_SPAWN_EGG.get().getDefaultInstance())
         .displayItems((parameters, output) -> displayItems(output))
         .build());

 private static void displayItems(CreativeModeTab.Output items) {
   EGGS.entrySet().stream()
    .sorted(Comparator.comparingInt(e->SpeciesDefinitions.get(e.getKey()).nationalPokedexNumber()))
    .forEach(e->items.accept(e.getValue().get().getDefaultInstance()));
  items.accept(POKEC.get().getDefaultInstance());
  items.accept(ROCKET_BLOCK.get().getDefaultInstance());
  items.accept(BREEDING_EGG.get().getDefaultInstance());
  SOULS.values().forEach(s->items.accept(s.get().getDefaultInstance()));
  TREATS.values().forEach(s->items.accept(s.get().getDefaultInstance()));
  items.accept(POKE_COIN.get().getDefaultInstance());
  items.accept(POKEBALL.get().getDefaultInstance());
  items.accept(MASTER_BALL.get().getDefaultInstance());
 }
 public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.ITEM,Minemon.MOD_ID);
 public static final DeferredRegister<Item> TREAT_ITEMS=DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.ITEM,"minemon");
 public static final Map<String,Supplier<Item>> EGGS=register();
 public static final Supplier<Item> POKEC=ITEMS.register("pokec",id->new PokecBlockItem(ModBlocks.POKEC.get(),new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id))));
 public static final Supplier<Item> ROCKET_BLOCK=ITEMS.register("rocket_block",id->new BlockItem(ModBlocks.ROCKET_BLOCK.get(),new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id))));
 public static final Supplier<Item> BREEDING_EGG=ITEMS.register("breeding_egg",id->new BlockItem(ModBlocks.BREEDING_EGG.get(),new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id))));
 public static final Map<String,Supplier<Item>> SOULS=registerSouls();
 public static final Map<PokemonTreatType,Supplier<Item>> TREATS=registerTreats();
 public static final Supplier<Item> POKE_COIN=TREAT_ITEMS.register("poke_coin",id->new Item(new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id)).stacksTo(64)));
 public static final Supplier<Item> POKEBALL=TREAT_ITEMS.register("pokeball",id->new PokeballItem(new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id)).stacksTo(64)));
 public static final Supplier<Item> MASTER_BALL=TREAT_ITEMS.register("master_ball",id->new PokeballItem(new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id)).stacksTo(64), true));
 public static final Supplier<Item> BULBASAUR_SPAWN_EGG=EGGS.get("bulbasaur");
 private static Map<String,Supplier<Item>> register(){
  Map<String,Supplier<Item>> map=new LinkedHashMap<>();
  for(var e:ModEntities.SPECIES.entrySet()) {var d=SpeciesDefinitions.get(e.getKey());map.put(e.getKey(),ITEMS.register(e.getKey()+"_spawn_egg",id->new PokecOwnedSpawnEggItem(e.getValue(),d.eggBase(),d.eggSpots(),new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id)))));}
  return Collections.unmodifiableMap(map);
 }
 private static Map<PokemonTreatType,Supplier<Item>> registerTreats(){
  Map<PokemonTreatType,Supplier<Item>> map=new LinkedHashMap<>();
  for(PokemonTreatType type:PokemonTreatType.values())map.put(type,TREAT_ITEMS.register(type.itemId(),id->new PokemonTreatItem(type,new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id)).stacksTo(64))));
  return Collections.unmodifiableMap(map);
 }
 private static Map<String,Supplier<Item>> registerSouls(){
  Map<String,Supplier<Item>> map=new LinkedHashMap<>();
  for(SoulType type:SoulType.values())map.put(type.id(),ITEMS.register(type.id()+"_soul",id->new SoulItem(type,new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(Registries.ITEM,id)).stacksTo(64))));
  return Collections.unmodifiableMap(map);
 }
 private ModItems(){}
}
