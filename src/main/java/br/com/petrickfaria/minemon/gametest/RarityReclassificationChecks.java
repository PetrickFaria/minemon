package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.PokemonProgression;
import br.com.petrickfaria.minemon.pokec.*;
import br.com.petrickfaria.minemon.registry.ModEntities;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.*;
import net.neoforged.fml.loading.FMLPaths;
import java.nio.file.*;

public final class RarityReclassificationChecks {
 public static void allEntitiesUseCatalogStatsAndSavedProgress(GameTestHelper h){
  for(var s:PokecSpecies.ordered()){
   var m=ModEntities.SPECIES.get(s.slug()).get().create(h.getLevel(),net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
   m.setPokemonLevel(5);
   if(!m.getPokemonRarity().equals(s.rarity())
     ||m.getMaxHealth()!=PokemonProgression.healthForRarity(s.rarity(),5)
     ||m.getAttributeValue(Attributes.ATTACK_DAMAGE)!=PokemonProgression.damageForRarity(s.rarity(),5))h.fail("Rarity/stat mismatch: "+s.slug());
   m.setHealth(3);var saved=FixtureData.write(m);
   var copy=ModEntities.SPECIES.get(s.slug()).get().create(h.getLevel(),net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);FixtureData.read(copy,saved);
   if(copy.getPokemonLevel()!=5||copy.getHealth()!=3||copy.getMaxHealth()!=m.getMaxHealth()
     ||!copy.getPokemonRarity().equals(s.rarity()))h.fail("Reload changed progress: "+s.slug());
  }
 }
 public static void reclassificationKeepsOverflowXpUntilNextAward(GameTestHelper h){
  var m=ModEntities.SPECIES.get("rattata").get().create(h.getLevel(),net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
  var owner=java.util.UUID.randomUUID();m.setTame(true,true);m.setOwnerUUID(owner);m.setPokemonLevel(3);m.setHealth(3);
  var saved=FixtureData.write(m);saved.remove("MinemonPokemonExperienceHalfUnits");saved.putInt("MinemonPokemonExperience",37);
  FixtureData.read(m,saved);FixtureData.read(m,FixtureData.write(m));
  if(m.getPokemonLevel()!=3||m.getPokemonExperience()!=37||m.getHealth()!=3||!owner.equals(m.getOwnerUUID()))h.fail("Existing XP, level, health or owner was lost");
  if(m.awardPokemonExperience(1)!=1||m.getPokemonLevel()!=3||m.getPokemonExperience()!=38||m.getHealth()!=3)h.fail("Legacy XP must remain below the new level-three threshold without duplicated growth or healing");
 }
 public static void oldConfigCannotOverrideCatalogAndUnrelatedSettingsSurvive(GameTestHelper h) throws Exception{
  Path file=FMLPaths.CONFIGDIR.get().resolve("minemon/pokec-economy.toml");byte[] original=Files.readAllBytes(file);
  try{
   Files.writeString(file,"economyVersion = 4\nrarityVersion = 3\nspecies.bulbasaur.rarity = \"common\"\nspecies.mewtwo.rarity = \"legendary\"\nspecies.mewtwo.rarity = \"rare\"\nspecies.bulbasaur.coins = 37\nyield.stage.initial = 7\n");
   PokecEconomy.load();String migrated=Files.readString(file);
   for(var s:PokecSpecies.ordered())if(!PokecEconomy.get().rarity(s.slug()).equals(s.rarity()))h.fail("Old override retained: "+s.slug());
   if(migrated.lines().filter(l->l.startsWith("species.")&&l.contains(".rarity")).count()!=br.com.petrickfaria.minemon.pokec.PokecSpecies.ALL.size()
    ||!migrated.contains("rarityVersion = 4")||PokecEconomy.get().coins("bulbasaur")!=37
    ||PokecEconomy.get().stageSouls(PokemonSoulConversion.Stage.INITIAL)!=7)h.fail("Migration duplicated rarities or changed unrelated settings");
   PokecEconomy.load();if(!Files.readString(file).equals(migrated))h.fail("Migration is not idempotent");
  }finally{Files.write(file,original);PokecEconomy.load();}
 }
}
