package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.*;
import br.com.petrickfaria.minemon.registry.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import java.util.UUID;

/** Isolated synchronous checks inside the existing persistence batch. */
final class TwelveAdjustmentChecks {
 static void verify(GameTestHelper h){
  var level=h.getLevel();
  var owner=new net.minecraft.server.level.ServerPlayer(level.getServer(),level,new GameProfile(UUID.randomUUID(),"RecoveryTester"),net.minecraft.server.level.ClientInformation.createDefault());
  owner.connection=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"RecoveryConnection")).connection;
  var ownerPos=h.absolutePos(BlockPos.containing(7,1,7));owner.snapTo(ownerPos.getX()+.5,ownerPos.getY(),ownerPos.getZ()+.5,0,0);
  level.addNewPlayer(owner);
  try{
  var mob=ModEntities.SPECIES.get("bulbasaur").get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
  mob.tame(owner);mob.setPokemonProgress(3,2);
  mob.die(mob.damageSources().generic());
  if(!mob.isDefeated() || !mob.isAlive() || mob.isRemoved() || !mob.isSleeping())h.fail("Defeat must preserve living entity identity and sleep pose");
  if(mob.awardPokemonExperience(5)!=0)h.fail("Defeated companion gained XP");
  mob.heal(999);if(mob.getHealth()!=0)h.fail("Natural healing revived defeated companion");
  var saved=FixtureData.write(mob);
  var copy=ModEntities.SPECIES.get("bulbasaur").get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);FixtureData.read(copy,saved);
  if(!copy.isDefeated() || !copy.getUUID().equals(mob.getUUID()) || copy.getPokemonLevel()!=3 || copy.getPokemonExperience()!=2 || !owner.getUUID().equals(copy.getOwnerUUID()))h.fail("Defeat lost identity, owner or progress on reload");
  var treat=ModItems.TREATS.get(br.com.petrickfaria.minemon.item.PokemonTreatType.GRASS).get();
  owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(treat,64));
  copy.mobInteract(owner,InteractionHand.MAIN_HAND);
  if(copy.getHealth()<copy.getMaxHealth() && !copy.isDefeated())h.fail("Partial treat healing revived companion");
  for(int n=0;n<64 && copy.isDefeated();n++)copy.mobInteract(owner,InteractionHand.MAIN_HAND);
  if(copy.isDefeated() || copy.getHealth()!=copy.getMaxHealth())h.fail("Matching treats failed to fully recover companion");
  var creeper=EntityType.CREEPER.create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);creeper.setPos(copy.getX()+2,copy.getY(),copy.getZ());
  if(copy.isBlackListTarget(creeper))h.fail("Creeper must be unselected by default");
  var id=net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","creeper");copy.setBlackListOverride(id,true);
  saved=FixtureData.write(copy);FixtureData.read(mob,saved);
  if(!mob.isBlackListTarget(creeper))h.fail("Explicit creeper choice did not persist");
  creeper.setPos(mob.getX()+20,mob.getY(),mob.getZ());
  if(mob.canPerceive(creeper)||mob.canFireAt(creeper))h.fail("Target beyond perception and projectile ranges remained visible or hittable");
  verifyCombat(h,owner);
  verifyRecipes(h,owner);
  verifyExactHatching(h);
  var pos=BlockPos.containing(0,1,0);var state=ModBlocks.BREEDING_EGG.get().defaultBlockState();
  var egg=new BreedingEggBlockEntity(pos,state);egg.initialize("bulbasaur",owner.getUUID(),BreedingEggBlockEntity.INCUBATION_TICKS);
  for(int n=0;n<1234;n++)BreedingEggBlockEntity.serverTick(level,pos,state,egg);
  var restored=new BreedingEggBlockEntity(pos,state);FixtureData.read(restored,egg.saveWithoutMetadata(h.getLevel().registryAccess()),h);
  if(restored.remainingTicks()!=10766)h.fail("Egg timer lost effective tick progress");
  var legacy=new BreedingEggBlockEntity(pos,state);legacy.initialize("bulbasaur",owner.getUUID(),12000);
  FixtureData.read(restored,legacy.saveWithoutMetadata(h.getLevel().registryAccess()),h);if(restored.remainingTicks()!=12000)h.fail("Existing egg progress was reset");
  }finally{owner.discard();}
 }
 private static void verifyCombat(GameTestHelper h,ServerPlayer owner){
  var level=h.getLevel();long originalTime=level.getGameTime();
  var attacker=ModEntities.SPECIES.get("charmander").get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
  var point=h.absolutePos(BlockPos.containing(5,2,5));attacker.snapTo(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
  attacker.tame(owner);attacker.setOwnerUUID(owner.getUUID());attacker.setNoAi(true);
  var cow=EntityType.COW.create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);cow.snapTo(attacker.getX()+4,attacker.getY(),attacker.getZ(),0,0);
  cow.setNoAi(true);cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);cow.setHealth(200);level.addFreshEntity(cow);
  var blocker=EntityType.COW.create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);blocker.snapTo(attacker.getX()+4.5D,attacker.getY(),attacker.getZ(),0,0);
  blocker.setNoAi(true);float blockerHealth=blocker.getHealth();level.addFreshEntity(blocker);
  try{
   cow.setPos(attacker.getX()+4,attacker.getY(),attacker.getZ());
   for(int pokemonLevel=1;pokemonLevel<=3;pokemonLevel++){
    attacker.setPokemonProgress(pokemonLevel,0);
    float expectedDamage=4.0F+(pokemonLevel-1);
    if(Math.abs(attacker.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)-expectedDamage)>.001D)
     h.fail("Charmander level "+pokemonLevel+" must have deterministic nominal damage "+expectedDamage);
    for(int i=0;i<3;i++){
    cow.invulnerableTime=0;float before=cow.getHealth();attacker.focusPlayerTarget(cow);
    if(!attacker.fireElementalProjectile(cow))h.fail("A ranged strike inside the level-one projectile limit was cancelled");
    if(attacker.fireElementalProjectile(cow)||attacker.doHurtTarget((net.minecraft.server.level.ServerLevel)attacker.level(),cow))h.fail("Physical contact or a second shot bypassed ranged-only cooldown");
    var shots=level.getEntitiesOfClass(ElementalProjectile.class,attacker.getBoundingBox().inflate(12),shot->shot.getOwner()==attacker);
    if(shots.size()!=1)h.fail("Projectile absent or duplicated");var shot=shots.get(0);
    if(shot.color()!=EggAppearance.color("fire"))h.fail("Wrong first elemental color");
    for(int tick=0;tick<30&&!shot.isRemoved();tick++)shot.tick();
    if(Math.abs(before-cow.getHealth()-expectedDamage)>.001||cow.isOnFire())h.fail("Charmander level "+pokemonLevel+" attack "+(i+1)+" damage changed or ignited target; expected="+expectedDamage+" actual="+(before-cow.getHealth()));
    if(blocker.getHealth()!=blockerHealth)h.fail("A creature crossing the shot path must not absorb a projectile aimed at another target");
    level.getServer().getWorldData().overworldData().setGameTime(level.getGameTime()+59);
    if(attacker.combatReady())h.fail("Attack cooldown ended before 60 ticks");
    level.getServer().getWorldData().overworldData().setGameTime(level.getGameTime()+1);
    }
   }
   verifySpeciesDamageSeries(h,owner,"bulbasaur");
   if(!attacker.projectileReady()||attacker.rangedCharges().charges()!=3)h.fail("Ranged-only attacks must not be gated by or consume finite ammunition charges");
   cow.setPos(attacker.getX()+20,attacker.getEyeY()-.1D,attacker.getZ());
   ElementalProjectile rangeLimitedShot=new ElementalProjectile(attacker,cow);level.addFreshEntity(rangeLimitedShot);
   var launchPoint=rangeLimitedShot.position();
   for(int tick=0;tick<20&&!rangeLimitedShot.isRemoved();tick++)rangeLimitedShot.tick();
   if(!rangeLimitedShot.isRemoved()||rangeLimitedShot.position().distanceToSqr(launchPoint)>attacker.attackRange()*attacker.attackRange()+1.0E-5D)
    h.fail("A missed projectile must stop exactly at the attacker's maximum range");
   cow.invulnerableTime=0;cow.setPos(attacker.getX()+.7,attacker.getY(),attacker.getZ());
   if(attacker.doHurtTarget((net.minecraft.server.level.ServerLevel)attacker.level(),cow))h.fail("A Pokémon must never deal melee damage at close range");
   cow.setPos(attacker.getX(),attacker.getY()+8,attacker.getZ());if(!attacker.canAttack(cow))h.fail("Target above eight blocks rejected");
   cow.setPos(attacker.getX(),attacker.getY()-8,attacker.getZ());if(!attacker.canAttack(cow))h.fail("Target below eight blocks rejected");
   cow.setPos(attacker.getX(),attacker.getY()+20,attacker.getZ());if(!attacker.canAttack(cow)||attacker.canFireAt(cow))h.fail("A focused target must remain authorized outside perception while staying beyond projectile range");
  }finally{
   for(var shot:level.getEntitiesOfClass(ElementalProjectile.class,attacker.getBoundingBox().inflate(16),shot->shot.getOwner()==attacker))shot.discard();
   cow.discard();blocker.discard();level.getServer().getWorldData().overworldData().setGameTime(originalTime);
  }
 }
 private static void verifySpeciesDamageSeries(GameTestHelper h,ServerPlayer owner,String species){
  var level=h.getLevel();
  var attacker=ModEntities.SPECIES.get(species).get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
  var point=h.absolutePos(BlockPos.containing(5,2,9));attacker.snapTo(point.getX()+.5D,point.getY(),point.getZ()+.5D,0,0);
  attacker.tame(owner);attacker.setOwnerUUID(owner.getUUID());attacker.setNoAi(true);level.addFreshEntity(attacker);
  var cow=EntityType.COW.create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);cow.snapTo(attacker.getX()+4.0D,attacker.getY(),attacker.getZ(),0,0);
  cow.setNoAi(true);cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0D);cow.setHealth(200.0F);level.addFreshEntity(cow);
  try{
   for(int pokemonLevel=1;pokemonLevel<=3;pokemonLevel++){
    attacker.setPokemonProgress(pokemonLevel,0);float expected=4.0F+(pokemonLevel-1);
    for(int hit=1;hit<=3;hit++){
     cow.invulnerableTime=0;float before=cow.getHealth();attacker.focusPlayerTarget(cow);
     if(!attacker.fireElementalProjectile(cow))h.fail(species+" level "+pokemonLevel+" failed to launch damage-series shot "+hit);
     var shots=level.getEntitiesOfClass(ElementalProjectile.class,attacker.getBoundingBox().inflate(12.0D),shot->shot.getOwner()==attacker);
     if(shots.size()!=1)h.fail(species+" damage-series shot was absent or duplicated");
     var shot=shots.get(0);for(int tick=0;tick<30&&!shot.isRemoved();tick++)shot.tick();
     if(Math.abs((before-cow.getHealth())-expected)>.001D)
      h.fail(species+" level "+pokemonLevel+" hit "+hit+" expected "+expected+" points but applied "+(before-cow.getHealth()));
     level.getServer().getWorldData().overworldData().setGameTime(level.getGameTime()+60L);
    }
   }
  }finally{
   for(var shot:level.getEntitiesOfClass(ElementalProjectile.class,attacker.getBoundingBox().inflate(16.0D),shot->shot.getOwner()==attacker))shot.discard();
   cow.discard();attacker.discard();
  }
 }
 private static void verifyRecipes(GameTestHelper h,net.minecraft.server.level.ServerPlayer owner){
  for(var type:br.com.petrickfaria.minemon.item.PokemonTreatType.values()){
   var id=net.minecraft.resources.Identifier.fromNamespaceAndPath("minemon",type.itemId());
   var found=h.getLevel().getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,id)).map(holder -> holder.value()).orElse(null);
   if(!(found instanceof net.minecraft.world.item.crafting.ShapelessRecipe))h.fail("Missing shapeless treat recipe: "+id);
   var recipe=(net.minecraft.world.item.crafting.ShapelessRecipe)found;
   var grid=new net.minecraft.world.inventory.TransientCraftingContainer(owner.inventoryMenu,3,3);
   var soul=ModItems.SOULS.get(type.pokemonType()).get();
   grid.setItem(0,new ItemStack(net.minecraft.world.item.Items.BONE));
   grid.setItem(8,new ItemStack(soul));
   if(!recipe.matches(grid.asCraftInput(),h.getLevel()) || recipe.assemble(grid.asCraftInput(),h.getLevel().registryAccess()).getItem()!=ModItems.TREATS.get(type).get() || recipe.assemble(grid.asCraftInput(),h.getLevel().registryAccess()).getCount()!=1)
    h.fail("Invalid shapeless treat recipe: "+id);
   var inventoryGrid=new net.minecraft.world.inventory.TransientCraftingContainer(owner.inventoryMenu,2,2);
   inventoryGrid.setItem(1,new ItemStack(soul));inventoryGrid.setItem(2,new ItemStack(net.minecraft.world.item.Items.BONE));
   if(!recipe.matches(inventoryGrid.asCraftInput(),h.getLevel()))h.fail("Treat recipe must also work in a 2x2 inventory grid: "+id);
   var other=type.pokemonType().equals("fire")?"water":"fire";
   grid.clearContent();grid.setItem(4,new ItemStack(net.minecraft.world.item.Items.BONE));
   grid.setItem(0,new ItemStack(ModItems.SOULS.get(other).get()));
   if(recipe.matches(grid.asCraftInput(),h.getLevel()))h.fail("Treat recipe accepted a different elemental soul: "+id);
  }
  var ball=(net.minecraft.world.item.crafting.ShapedRecipe)h.getLevel().getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.fromNamespaceAndPath("minemon","pokeball"))).orElseThrow().value();
  var upgrade=(net.minecraft.world.item.crafting.ShapedRecipe)h.getLevel().getServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,net.minecraft.resources.Identifier.fromNamespaceAndPath("minemon","master_ball"))).orElseThrow().value();
  var grid=new net.minecraft.world.inventory.TransientCraftingContainer(owner.inventoryMenu,3,3);
  grid.setItem(1,new ItemStack(net.minecraft.world.item.Items.RED_DYE));
  grid.setItem(3,new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
  grid.setItem(4,new ItemStack(net.minecraft.world.item.Items.ENDER_PEARL));
  grid.setItem(5,new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
  grid.setItem(7,new ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
  if(!ball.matches(grid.asCraftInput(),h.getLevel())||ball.assemble(grid.asCraftInput(),h.getLevel().registryAccess()).getItem()!=ModItems.POKEBALL.get()||ball.assemble(grid.asCraftInput(),h.getLevel().registryAccess()).getCount()!=1)h.fail("Pokeball recipe mismatch");
  grid.clearContent();for(int i:new int[]{1,3,5,7})grid.setItem(i,new ItemStack(net.minecraft.world.item.Items.DIAMOND));
  grid.setItem(4,new ItemStack(ModItems.POKEBALL.get()));
  if(!upgrade.matches(grid.asCraftInput(),h.getLevel())||upgrade.assemble(grid.asCraftInput(),h.getLevel().registryAccess()).getItem()!=ModItems.MASTER_BALL.get()||upgrade.assemble(grid.asCraftInput(),h.getLevel().registryAccess()).getCount()!=1)h.fail("Master Ball recipe mismatch");
  net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,grid.getItem(4),tag -> tag.putString("CustomData","must survive"));
  if(upgrade.matches(grid.asCraftInput(),h.getLevel()))h.fail("Master Ball accepted a special tagged Pokeball");
  net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,grid.getItem(4),tag -> tag.put("MinemonStoredPokemon",new CompoundTag()));
  if(upgrade.matches(grid.asCraftInput(),h.getLevel()))h.fail("Master Ball accepted an occupied Pokeball");
 }
 private static void verifyExactHatching(GameTestHelper h){
  var level=h.getLevel();var pos=h.absolutePos(BlockPos.containing(12,1,12));
  var previousBlocks=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
  // Legacy GameTest templates contain a floor only: prior water batches may
  // leave fluid above it. Establish an explicit dry, collision-free hatch site.
  for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=-1;dy<=2;dy++){
   var at=pos.offset(dx,dy,dz);previousBlocks.put(at,level.getBlockState(at));
   level.setBlock(at,(dy==-1?net.minecraft.world.level.block.Blocks.STONE:net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(),3);
  }
  var state=ModBlocks.BREEDING_EGG.get().defaultBlockState();var owner=UUID.randomUUID();
  level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
  level.setBlock(pos,state,3);
  var egg=(BreedingEggBlockEntity)level.getBlockEntity(pos);egg.initialize("caterpie",owner,BreedingEggBlockEntity.INCUBATION_TICKS);
  try{
   for(int tick=0;tick<11999;tick++)BreedingEggBlockEntity.serverTick(level,pos,state,egg);
   if(egg.remainingTicks()!=1 || level.getBlockEntity(pos)!=egg)h.fail("Egg hatched before 12000 ticks");
   FixtureData.read(egg,egg.saveWithoutMetadata(h.getLevel().registryAccess()),h);
   BreedingEggBlockEntity.serverTick(level,pos,state,egg);
   var hatchlings=level.getEntitiesOfClass(MinemonCreature.class,new net.minecraft.world.phys.AABB(pos).inflate(4),m->owner.equals(m.getOwnerUUID()));
   if(hatchlings.size()!=1 || !level.getBlockState(pos).isAir())h.fail("Egg did not hatch exactly once at tick 12000: remaining="+egg.remainingTicks()+" count="+hatchlings.size()+" block="+level.getBlockState(pos)+" data="+egg.saveWithoutMetadata(h.getLevel().registryAccess()));
   BreedingEggBlockEntity.serverTick(level,pos,state,egg);
   if(level.getEntitiesOfClass(MinemonCreature.class,new net.minecraft.world.phys.AABB(pos).inflate(4),m->owner.equals(m.getOwnerUUID())).size()!=1)h.fail("Egg duplicated hatchling");
  }finally{
   for(var child:level.getEntitiesOfClass(MinemonCreature.class,new net.minecraft.world.phys.AABB(pos).inflate(4),m->owner.equals(m.getOwnerUUID())))child.discard();
   for(var entry:previousBlocks.entrySet())level.setBlock(entry.getKey(),entry.getValue(),3);
  }
 }

}
