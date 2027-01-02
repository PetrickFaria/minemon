package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.block.PokecBlock;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.entity.CaptureBallProjectile;
import br.com.petrickfaria.minemon.menu.PokecMenu;
import br.com.petrickfaria.minemon.pokec.*;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.item.PokemonBallLedger;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import java.util.UUID;
import net.neoforged.fml.common.Mod;

@net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID)


public final class PokecGameTests {
    private static final java.util.Set<ServerPlayer> TEST_PLAYERS=new java.util.HashSet<>();
    @net.neoforged.bus.api.SubscribeEvent public static void tickPlayers(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event){
        TEST_PLAYERS.removeIf(net.minecraft.world.entity.Entity::isRemoved);for(ServerPlayer p:TEST_PLAYERS)p.doTick();
    }
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static int playerSoulCount(ServerPlayer player){return player.getInventory().getNonEquipmentItems().stream()
            .filter(stack->ModItems.SOULS.values().stream().anyMatch(item->stack.is(item.get())))
            .mapToInt(ItemStack::getCount).sum();}
    private static void floor(GameTestHelper h){for(int x=0;x<16;x++)for(int z=0;z<16;z++){h.setBlock(BlockPos.containing(x,0,z),Blocks.STONE);for(int y=1;y<6;y++)h.setBlock(BlockPos.containing(x,y,z),Blocks.AIR);}}
    private static ServerPlayer player(GameTestHelper h,BlockPos pos){
        ServerPlayer p=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),new GameProfile(UUID.randomUUID(),"PokecTester"),net.minecraft.server.level.ClientInformation.createDefault());
        p.connection=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"PokecConnection")).connection;
        p.snapTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);p.tickCount=100;h.getLevel().addNewPlayer(p);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);TEST_PLAYERS.add(p);return p;
    }
    private static void terminal(GameTestHelper h,BlockPos p){
        var lower=ModBlocks.POKEC.get().defaultBlockState().setValue(PokecBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
        h.getLevel().setBlock(p,lower,3);h.getLevel().setBlock(p.above(),lower.setValue(PokecBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),3);
    }

    public static void terminalHasPairedTwoBlockState(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);
        BlockPos relative=BlockPos.containing(5,1,5);
        h.assertBlockPresent(ModBlocks.POKEC.get(),relative);h.assertBlockPresent(ModBlocks.POKEC.get(),relative.above());
        h.assertBlockProperty(relative,PokecBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER);
        h.assertBlockProperty(relative.above(),PokecBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
        var level=h.getLevel();
        for(var direction:net.minecraft.core.Direction.Plane.HORIZONTAL){
            var oriented=ModBlocks.POKEC.get().defaultBlockState().setValue(PokecBlock.FACING,direction);
            check(oriented.getValue(PokecBlock.FACING)==direction,"PokéC must retain the " + direction + " orientation");
            var box=oriented.getShape(level,p,net.minecraft.world.phys.shapes.CollisionContext.empty()).bounds();
            check(box.minX==0.0D&&box.minY==0.0D&&box.minZ==0.0D&&box.maxX==1.0D&&box.maxY==1.0D&&box.maxZ==1.0D,
                    "Each PokéC half must keep a full 1x1 collision box");
        }
        level.destroyBlock(p,false,null);
        check(level.getBlockState(p).isAir()&&level.getBlockState(p.above()).isAir(),
                "Breaking the lower PokéC half must remove its paired upper half");
        terminal(h,p);h.assertBlockPresent(ModBlocks.POKEC.get(),relative);h.assertBlockPresent(ModBlocks.POKEC.get(),relative.above());h.succeed();
    }

    public static void firstPokecUseOffersOnePersistentStarterEgg(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer buyer=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        var menu=new PokecMenu(7,buyer.getInventory(),p);buyer.containerMenu=menu;PokecPlayerData.setCoins(buyer,0);
        boolean ok=PokecTransactions.perform(buyer,p,"eevee",PokecTransactions.Action.CLAIM_STARTER,0x500L);
        menu.terminal.refresh();
        h.runAfterDelay(2,()->{
            var egg=ModItems.EGGS.get("eevee").get();
            var output=menu.slots.get(37).getItem();
            boolean outputBound=output.is(egg)&&output.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                    &&output.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).isPresent()&&buyer.getUUID().equals(output.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).orElse(null));
            check(ok&&PokecPlayerData.starterChosen(buyer)&&PokecPlayerData.starterEggPending(buyer),"the first PokéC use must grant exactly one starter claim");
            check(PokecPlayerData.isUnlocked(buyer,"eevee")&&!PokecPlayerData.isUnlocked(buyer,"bulbasaur")
                    &&!PokecPlayerData.isUnlocked(buyer,"charmander")&&!PokecPlayerData.isUnlocked(buyer,"squirtle")
                    &&!PokecPlayerData.isUnlocked(buyer,"pikachu"),"only the chosen starter may be unlocked for free");
            check(outputBound,"the selected starter egg must be held in the PokéC output and bound to its claimant");
            var delivered=menu.slots.get(37).remove(1);menu.slots.get(37).onTake(buyer,delivered);
            check(delivered.getCount()==1&&!PokecPlayerData.starterEggPending(buyer),"collecting the output must finish the pending, one-time egg delivery");
            check(!PokecTransactions.perform(buyer,p,"pikachu",PokecTransactions.Action.CLAIM_STARTER,0x501L),"a second starter selection must be rejected");
            check(!PokecPlayerData.usedFreePurchase(buyer),"the starter entitlement must not create another free purchase");
            PokecPlayerData.setCoins(buyer,0);
            check(!PokecTransactions.perform(buyer,p,"eevee",PokecTransactions.Action.PURCHASE,0x502L),"later PokéC purchases remain paid");
            PokecPlayerData.setCoins(buyer,PokecEconomy.get().coins("eevee"));buyer.tickCount+=4;
            check(PokecTransactions.perform(buyer,p,"eevee",PokecTransactions.Action.PURCHASE,0x503L),"a later purchase should debit PokéCoins");
            check(PokecPlayerData.coins(buyer)==0,"successful paid purchase must debit PokéCoins once");
            long ownedEggs=buyer.getInventory().getNonEquipmentItems().stream().filter(stack->stack.is(egg)&&stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                    &&stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).isPresent()&&buyer.getUUID().equals(stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).orElse(null)))
                    .mapToLong(net.minecraft.world.item.ItemStack::getCount).sum();
            check(ownedEggs==1,"a later paid acquisition creates one additional owned egg");
            buyer.discard();h.succeed();
        });
    }

    public static void starterEggHatchesAsAnOwnedPokemon(GameTestHelper h){
        floor(h);BlockPos base=h.absolutePos(BlockPos.containing(5,0,5));
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(8,1,5)));
        ItemStack egg=br.com.petrickfaria.minemon.item.PokecOwnedSpawnEggItem.ownedStack(
                ModItems.EGGS.get("charmander").get().getDefaultInstance(),owner.getUUID(),owner.getGameProfile().name());
        owner.setItemInHand(InteractionHand.MAIN_HAND,egg);
        var hit=new BlockHitResult(Vec3.atCenterOf(base),net.minecraft.core.Direction.UP,base,false);
        var result=ModItems.EGGS.get("charmander").get().useOn(new net.minecraft.world.item.context.UseOnContext(owner,InteractionHand.MAIN_HAND,hit));
        var spawned=h.getLevel().getEntitiesOfClass(MinemonCreature.class,new net.minecraft.world.phys.AABB(base).inflate(4),pokemon->pokemon.getSpeciesSlug().equals("charmander"));
        check(result.consumesAction()&&spawned.size()==1,"using an owned PokéC egg should spawn exactly one Pokémon");
        MinemonCreature pokemon=spawned.get(0);
        check(pokemon.isTame()&&owner.getUUID().equals(pokemon.getOwnerUUID()),"PokéC eggs must spawn already domesticated and linked to their owner");
        check(!br.com.petrickfaria.minemon.pokec.WildEncounterManager.isEncounter(pokemon),"owned eggs must not enter the wild encounter lifecycle");
        owner.discard();h.succeed();
    }

    public static void wildLevelUsesTheAverageOfActiveAndStoredPokemon(GameTestHelper h){
        floor(h);ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(14,1,14)));
        var low=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(3,1,3));low.tame(owner);low.setOwnerUUID(owner.getUUID());low.applyManagedBehavior("free");low.setPokemonLevel(1);
        var firstHigh=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(5,1,3));firstHigh.tame(owner);firstHigh.setOwnerUUID(owner.getUUID());firstHigh.applyManagedBehavior("free");firstHigh.setPokemonLevel(10);
        check(br.com.petrickfaria.minemon.pokec.WildEncounterManager.averageOwnedPokemonLevel(owner)==5,"levels 1 and 10 must average to 5 after rounding down");
        var otherHigh=new java.util.ArrayList<MinemonCreature>();
        for(BlockPos pos:java.util.List.of(BlockPos.containing(7,1,3),BlockPos.containing(9,1,3),BlockPos.containing(11,1,3),BlockPos.containing(13,1,3))){
            var pokemon=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),pos);pokemon.tame(owner);pokemon.setOwnerUUID(owner.getUUID());pokemon.applyManagedBehavior("free");pokemon.setPokemonLevel(10);otherHigh.add(pokemon);
        }
        check(br.com.petrickfaria.minemon.pokec.WildEncounterManager.averageOwnedPokemonLevel(owner)==8,"one level 1 plus five level 10 Pokémon must average to 8");
        owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.POKEBALL.get()));
        var capture=ModItems.POKEBALL.get().interactLivingEntity(owner.getMainHandItem(),owner,firstHigh,InteractionHand.MAIN_HAND);
        check(capture.consumesAction(),"a team member stored in a Pokébola must remain part of the average");
        owner.getInventory().setItem(9,owner.getMainHandItem().copy());
        check(br.com.petrickfaria.minemon.pokec.WildEncounterManager.averageOwnedPokemonLevel(owner)==8,"a stored Pokémon must be counted once even if the ball record is duplicated");
        owner.discard();low.discard();for(var pokemon:otherHigh)if(pokemon.isAlive())pokemon.discard();h.succeed();
    }

    public static void correctSoulTypeUnlocksBaseSpecies(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer buyer=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        buyer.containerMenu=new PokecMenu(8,buyer.getInventory(),p);int required=PokecEconomy.get().souls("oddish");buyer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(ModItems.SOULS.get("grass").get(),required));
        PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.SELECT,0x5FFL);
        boolean all=true;for(int i=0;i<required;i++)all&=PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.DEPOSIT,0x600L+i);
        check(all,"matching Grass Soul should be accepted");check(PokecPlayerData.isUnlocked(buyer,"oddish"),"species unlock should persist");
        check(buyer.getMainHandItem().isEmpty(),"exactly the required souls should be consumed");buyer.discard();h.succeed();
    }

    public static void stagedPhysicalCoinsChargeExactPriceAndDoNotDuplicate(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer buyer=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(9,buyer.getInventory(),p);buyer.containerMenu=menu;PokecPlayerData.unlock(buyer,"oddish");menu.selectSpecies(buyer,"oddish");PokecPlayerData.setCoins(buyer,0);
        int price=PokecEconomy.get().coins("oddish"), total=price+5;int slot=0;
        while(total>0){int count=Math.min(64,total);buyer.getInventory().setItem(slot++,new net.minecraft.world.item.ItemStack(ModItems.POKE_COIN.get(),count));total-=count;}
        PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.SELECT,0x700L);
        check(PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.STAGE_COINS,0x701L),"physical coins should stage from inventory");
        check(menu.stagedCoins()==price,"slot stages only the selected species price");
        check(buyer.getInventory().getNonEquipmentItems().stream().filter(s->s.is(ModItems.POKE_COIN.get())).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum()==5,"coins beyond the price remain with the player");
        check(PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.PURCHASE,0x702L),"staged coins should complete purchase");
        check(menu.stagedCoins()==0,"spent coins must leave escrow exactly once");
        check(buyer.getInventory().getNonEquipmentItems().stream().filter(s->s.is(ModItems.POKE_COIN.get())).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum()==5,"purchase must not consume excess coins");
        var egg=ModItems.EGGS.get("oddish").get();
        long ownedEggs=buyer.getInventory().getNonEquipmentItems().stream().filter(stack->stack.is(egg)&&stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                &&stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).isPresent()&&buyer.getUUID().equals(stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).orElse(null)))
                .mapToLong(net.minecraft.world.item.ItemStack::getCount).sum();
        check(ownedEggs==1,"one accepted payment delivers one owner-bound spawn egg");buyer.discard();h.succeed();
    }

    public static void stagedSoulsRequirePrimaryTypeAndPersistOnlyOnConfirmation(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer buyer=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(10,buyer.getInventory(),p);buyer.containerMenu=menu;int required=PokecEconomy.get().souls("oddish");
        buyer.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(ModItems.SOULS.get("fire").get(),4));
        buyer.getInventory().setItem(1,new net.minecraft.world.item.ItemStack(ModItems.SOULS.get("grass").get(),required+3));
        PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.SELECT,0x800L);
        check(PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.STAGE_SOULS,0x801L),"primary-type souls should stage");
        check(menu.stagedSouls()==required,"two display slots accept the same required soul type up to the remaining amount");
        check(buyer.getInventory().getItem(0).getCount()==4,"incompatible souls are untouched");
        check(!PokecPlayerData.isUnlocked(buyer,"oddish"),"staging alone cannot unlock a species");
        check(PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.CONFIRM_SOULS,0x802L),"complete staged soul amount should confirm");
        check(PokecPlayerData.isUnlocked(buyer,"oddish"),"confirmed soul requirement unlocks permanently");
        check(PokecPlayerData.deposited(buyer,"oddish")==required,"confirmed progress persists per player");
        check(buyer.getInventory().getItem(1).getCount()==3,"excess souls are returned to the player's inventory");
        check(buyer.getInventory().getItem(0).getCount()==4,"wrong-type souls remain unchanged");buyer.discard();h.succeed();
    }

    public static void stagedCoinsReturnWhenMenuCloses(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer buyer=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(11,buyer.getInventory(),p);buyer.containerMenu=menu;PokecPlayerData.unlock(buyer,"oddish");menu.selectSpecies(buyer,"oddish");
        buyer.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(ModItems.POKE_COIN.get(),12));
        PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.SELECT,0x900L);
        check(PokecTransactions.perform(buyer,p,"oddish",PokecTransactions.Action.STAGE_COINS,0x901L),"coins should move into the temporary slot");
        int staged=Math.min(12,PokecEconomy.get().coins("oddish"));
        check(menu.stagedCoins()==staged&&buyer.getInventory().getNonEquipmentItems().stream().filter(s->s.is(ModItems.POKE_COIN.get())).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum()==12-staged,
                "only coins needed for the configured price leave inventory temporarily");
        menu.removed(buyer);
        check(menu.stagedCoins()==0,"closing clears the temporary slot");
        check(buyer.getInventory().getNonEquipmentItems().stream().filter(s->s.is(ModItems.POKE_COIN.get())).mapToInt(net.minecraft.world.item.ItemStack::getCount).sum()==12,"uncommitted coins return on close");
        buyer.discard();h.succeed();
    }

    public static void lockedEvolutionRejectsEveryPokecDeposit(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer buyer=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(12,buyer.getInventory(),p);buyer.containerMenu=menu;
        buyer.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(ModItems.POKE_COIN.get(),16));
        buyer.getInventory().setItem(1,new net.minecraft.world.item.ItemStack(ModItems.SOULS.get("fire").get(),16));
        PokecTransactions.perform(buyer,p,"charmeleon",PokecTransactions.Action.SELECT,0xA00L);
        check(!PokecTransactions.perform(buyer,p,"charmeleon",PokecTransactions.Action.STAGE_COINS,0xA01L),"locked evolutions cannot stage PokéCoins");
        check(!PokecTransactions.perform(buyer,p,"charmeleon",PokecTransactions.Action.STAGE_SOULS,0xA02L),"locked evolutions cannot stage souls");
        check(!PokecTransactions.perform(buyer,p,"charmeleon",PokecTransactions.Action.PURCHASE,0xA03L),"locked evolutions cannot be purchased");
        check(buyer.getInventory().getItem(0).getCount()==16&&buyer.getInventory().getItem(1).getCount()==16,"blocked inputs remain untouched");
        check(menu.stagedCoins()==0&&menu.stagedSouls()==0,"blocked slots stay empty");buyer.discard();h.succeed();
    }

    public static void evolutionUnlockIsOwnerAndEdgeBound(GameTestHelper h){
        floor(h);ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature owned=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(5,1,5));owned.tame(owner);
        owned.notifyPokecEvolution("charmeleon");check(PokecPlayerData.isUnlocked(owner,"charmeleon"),"owned valid evolution unlocks its target");
        owned.notifyPokecEvolution("charizard");check(!PokecPlayerData.isUnlocked(owner,"charizard"),"must evolve through the declared adjacent stage");owner.discard();h.succeed();
    }

    public static void pokeballCapturesOnlyOwnersAndRestoresPokemonData(GameTestHelper h){
        floor(h);ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        ServerPlayer stranger=player(h,h.absolutePos(BlockPos.containing(9,1,5)));
        MinemonCreature owned=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(5,1,5));
        owned.tame(owner);owned.setPokemonLevel(7);owned.setHealth(5.0F);
        ItemStack occupied=new ItemStack(ModItems.POKEBALL.get());owner.setItemInHand(InteractionHand.MAIN_HAND,occupied);
        var capture=ModItems.POKEBALL.get().interactLivingEntity(occupied,owner,owned,InteractionHand.MAIN_HAND);
        ItemStack storedBall=owner.getMainHandItem();var stored=PokeballItem.readStored(storedBall);
        check(capture.consumesAction()&&stored!=null,"owned tamed Pokémon should be captured in a filled Pokébola");
        check(stored.species().equals("charmander")&&stored.owner().equals(owner.getUUID())&&stored.level()==7,"species, owner, and level must persist in the ball");
        check(stored.health()==5.0F&&stored.entityData().getFloatOr("Health", 0F)==5.0F,"current health and full entity NBT must persist");
        check(!owned.isAlive(),"capturing removes exactly the original entity");

        MinemonCreature clickRouted=h.spawn(ModEntities.SPECIES.get("pikachu").get(),BlockPos.containing(6,1,6));
        clickRouted.tame(owner);
        Zombie activeEnemy=h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,BlockPos.containing(9,1,6));
        clickRouted.setTarget(activeEnemy);
        clickRouted.setDeltaMovement(0.2D,0.0D,0.0D);
        clickRouted.setInLove(owner);
        clickRouted.handleEntityEvent((byte)61); // active attack animation
        ItemStack clickBall=new ItemStack(ModItems.POKEBALL.get());owner.setItemInHand(InteractionHand.OFF_HAND,clickBall);
        var routedResult=clickRouted.mobInteract(owner,InteractionHand.OFF_HAND);
        check(routedResult.consumesAction()&&PokeballItem.isOccupied(owner.getOffhandItem())&&!clickRouted.isAlive(),
                "A valid empty Pokébola must take priority and store its owner’s Pokémon during movement, combat, attack animation, and breeding state");
        check(PokeballItem.readStoredEntity(owner.getOffhandItem())!=null,
                "Combat interruption must finish storing complete entity data before removing the Pokémon");
        var storedToken=PokeballItem.readStoredEntity(owner.getOffhandItem()).token();
        var repeated=ModItems.POKEBALL.get().interactLivingEntity(owner.getOffhandItem(),owner,clickRouted,InteractionHand.OFF_HAND);
        check(!repeated.consumesAction() && PokeballItem.readStoredEntity(owner.getOffhandItem()).token().equals(storedToken)
                        && PokeballItem.isOccupied(owner.getOffhandItem()),
                "Repeated immediate use cannot duplicate a Pokémon or overwrite its stored token");

        MinemonCreature wild=h.spawn(ModEntities.SPECIES.get("squirtle").get(),BlockPos.containing(6,1,5));
        ItemStack empty=new ItemStack(ModItems.POKEBALL.get());owner.setItemInHand(InteractionHand.OFF_HAND,empty);
        check(!ModItems.POKEBALL.get().interactLivingEntity(empty,owner,wild,InteractionHand.OFF_HAND).consumesAction(),"wild Pokémon cannot be captured");
        MinemonCreature foreign=h.spawn(ModEntities.SPECIES.get("pikachu").get(),BlockPos.containing(10,1,5));foreign.tame(stranger);
        check(!ModItems.POKEBALL.get().interactLivingEntity(empty,owner,foreign,InteractionHand.OFF_HAND).consumesAction(),"another owner's Pokémon cannot be captured");

        for(int y=1;y<=4;y++)h.setBlock(BlockPos.containing(5,y,5),Blocks.WATER);
        BlockPos floorPos=BlockPos.containing(5,0,5);
        var hit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(floorPos)),net.minecraft.core.Direction.UP,h.absolutePos(floorPos),false);
        var release=ModItems.POKEBALL.get().useOn(new net.minecraft.world.item.context.UseOnContext(owner,InteractionHand.MAIN_HAND,hit));
        check(release.consumesAction()&&!PokeballItem.isOccupied(owner.getMainHandItem()),"successful release must empty, not destroy, the ball");
        var restored=h.getLevel().getEntitiesOfClass(MinemonCreature.class,net.minecraft.world.phys.AABB.encapsulatingFullBlocks(h.absolutePos(BlockPos.containing(3,1,3)),h.absolutePos(BlockPos.containing(12,5,8))),e->e.getSpeciesSlug().equals("charmander")&&owner.getUUID().equals(e.getOwnerUUID()));
        check(restored.size()==1&&restored.get(0).getPokemonLevel()==7&&restored.get(0).getHealth()==5.0F,"release restores one owned Pokémon with captured state");
        check(h.getLevel().getFluidState(restored.get(0).blockPosition()).is(net.minecraft.tags.FluidTags.WATER),"Pokébola must release directly inside submerged space");
        for(int y=1;y<=4;y++)h.setBlock(BlockPos.containing(5,y,5),Blocks.AIR);
        check(!PokeballItem.isOccupied(empty),"empty balls stay empty after rejected capture attempts");
        stranger.discard();owner.discard();h.succeed();
    }

    public static void pokeballsStoreSleepingAndDefeatedOwnedPokemonWithoutHealing(GameTestHelper h){
        floor(h);ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature sleeper=h.spawn(ModEntities.SPECIES.get("pikachu").get(),BlockPos.containing(5,1,5));
        sleeper.tame(owner);sleeper.setOwnerUUID(owner.getUUID());sleeper.setHealth(sleeper.getMaxHealth()-4);
        // The roster restores its saved follow/sit/free mode on registration;
        // choose Sentar so that the test's explicit sleep state is not woken
        // by the expected follow-command priority.
        sleeper.setOrderedToSit(true);sleeper.setSleeping(true);
        float expectedSleepHealth=sleeper.getHealth();
        ActivePokemonData.register(sleeper);
        owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.POKEBALL.get()));
        var sleepResult=ModItems.POKEBALL.get().interactLivingEntity(owner.getMainHandItem(),owner,sleeper,InteractionHand.MAIN_HAND);
        check(sleepResult.consumesAction()&&PokeballItem.isOccupied(owner.getMainHandItem()),"An owned sleeping Pokémon should be stored directly");
        var capturedSleep=PokeballItem.readStoredEntity(owner.getMainHandItem());
        check(capturedSleep!=null&&capturedSleep.entityData().getBooleanOr("MinemonSleeping", false),
                "Pokébola capture must record the fixture's active sleep state");
        check(capturedSleep.entityData().getFloatOr("Health", 0F)==expectedSleepHealth,
                "Pokébola capture must record the fixture's current health");
        // ItemStack NBT is the representation written into player/world saves. Round-trip it
        // before releasing so the actual saved item payload and entity restoration are covered.
        owner.setItemInHand(InteractionHand.MAIN_HAND,
                FixtureData.roundTrip(owner));
        var sleepStored=PokeballItem.readStoredEntity(owner.getMainHandItem());
        check(sleepStored!=null,"Saved occupied Pokébola should remain readable after an NBT reload");
        var persistedBallData=owner.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getCompoundOrEmpty("MinemonStoredPokemon");
        check(sleepStored.entityData().getBooleanOr("MinemonSleeping", false),
                "Stored sleep state must survive an NBT reload; item="+persistedBallData+", entity="+sleepStored.entityData());
        check(sleepStored.entityData().getFloatOr("Health", 0F)==expectedSleepHealth,"Stored current health must survive without healing");
        check(sleeper.isRemoved()&&ActivePokemonData.get(h.getLevel()).count(owner.getUUID())==0,
                "Storage must remove the original and release the active slot");
        BlockPos releaseFloor=h.absolutePos(BlockPos.containing(4,0,4));
        var releaseHit=new BlockHitResult(Vec3.atCenterOf(releaseFloor),net.minecraft.core.Direction.UP,releaseFloor,false);
        var sleepRelease=ModItems.POKEBALL.get().useOn(new net.minecraft.world.item.context.UseOnContext(owner,InteractionHand.MAIN_HAND,releaseHit));
        var releasedSleeping=h.getLevel().getEntitiesOfClass(MinemonCreature.class,
                net.minecraft.world.phys.AABB.encapsulatingFullBlocks(h.absolutePos(BlockPos.containing(2,1,2)),h.absolutePos(BlockPos.containing(9,5,9))),
                pokemon->pokemon.getSpeciesSlug().equals("pikachu")&&owner.getUUID().equals(pokemon.getOwnerUUID()));
        check(sleepRelease.consumesAction()&&releasedSleeping.size()==1,"Saved sleeping Pokémon should release exactly once");
        check(releasedSleeping.get(0).getHealth()==expectedSleepHealth,"Pokébola release must restore current health without healing");
        check(releasedSleeping.get(0).isSleeping(),"Pokébola release must restore the saved sleeping state");
        releasedSleeping.get(0).discard();ActivePokemonData.unregister(releasedSleeping.get(0));

        MinemonCreature defeated=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(6,1,5));
        defeated.tame(owner);defeated.setOwnerUUID(owner.getUUID());defeated.setPokemonProgress(4,3);ActivePokemonData.register(defeated);
        defeated.die(defeated.damageSources().generic());
        check(defeated.isDefeated()&&defeated.getHealth()==0.0F,"Fixture must be genuinely defeated before storage");
        owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.POKEBALL.get()));
        var downResult=ModItems.POKEBALL.get().interactLivingEntity(owner.getMainHandItem(),owner,defeated,InteractionHand.MAIN_HAND);
        var downStored=PokeballItem.readStoredEntity(owner.getMainHandItem());
        check(downResult.consumesAction()&&downStored!=null&&downStored.entityData().getBooleanOr("MinemonDefeated", false),
                "A defeated Pokémon should be stored with its defeat flag intact");
        check(downStored.entityData().getFloatOr("Health", 0F)==0.0F&&downStored.entityData().getIntOr("MinemonPokemonLevel", 0)==4,
                "Storage must preserve zero health and progression without reviving");
        check(defeated.isRemoved()&&ActivePokemonData.get(h.getLevel()).count(owner.getUUID())==0,
                "Storing a defeated Pokémon must release its active slot exactly once");
        owner.discard();h.succeed();
    }

    private static InteractionResult storeFromHand(ServerPlayer player, net.minecraft.world.entity.Mob creature) {
        ItemStack held = player.getMainHandItem();
        return held.getItem().interactLivingEntity(held, player, creature, InteractionHand.MAIN_HAND);
    }

    private static InteractionResult releaseFromHand(GameTestHelper h, ServerPlayer player, BlockPos relative) {
        BlockPos floor = h.absolutePos(relative);
        var hit = new BlockHitResult(Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false);
        return player.getMainHandItem().getItem().useOn(
                new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    public static void catalogCaptureAndRelease(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        var owner = player(h, h.absolutePos(new BlockPos(4, 1, 4)));
        var stranger = player(h, h.absolutePos(new BlockPos(4, 1, 7)));
        var roster = ActivePokemonData.get(level);
        for (int x = 9; x <= 14; x++) for (int z = 9; z <= 14; z++) for (int y = 1; y <= 4; y++)
            h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        for (var definition : br.com.petrickfaria.minemon.entity.SpeciesDefinitions.ALL.values()) {
            String slug = definition.slug();
            boolean water = br.com.petrickfaria.minemon.entity.SpeciesBehaviorProfiles.isAquatic(slug);
            var source = h.spawn(ModEntities.SPECIES.get(slug).get(), water ? new BlockPos(11, 1, 11) : new BlockPos(8, 1, 7));
            source.tame(owner);
            source.setPokemonLevel(5);
            source.setShiny(definition.shinyTexture() != null);
            UUID id = source.getUUID();
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POKEBALL.get()));
            check(storeFromHand(owner, source).consumesAction(), "Could not recall " + slug);
            check(level.getEntity(id) == null && roster.count(owner.getUUID()) == 0
                    && roster.capturedCount(owner.getUUID()) == 1, "Incorrect stored roster for " + slug);
            var item = FixtureData.roundTrip(owner);
            BlockPos floor = water ? new BlockPos(11, 0, 11) : new BlockPos(8, 0, 7);
            stranger.setItemInHand(InteractionHand.MAIN_HAND, item.copy());
            check(!releaseFromHand(h, stranger, floor).consumesAction(), "Foreign release accepted for " + slug);
            owner.setItemInHand(InteractionHand.MAIN_HAND, item);
            check(releaseFromHand(h, owner, floor).consumesAction(), "Could not release " + slug);
            check(level.getEntity(id) instanceof MinemonCreature restored && restored.isOwnedBy(owner)
                    && restored.getSpeciesSlug().equals(slug) && restored.getPokemonLevel() == 5
                    && restored.isShiny() == (definition.shinyTexture() != null)
                    && roster.count(owner.getUUID()) == 1 && roster.capturedCount(owner.getUUID()) == 1,
                    "Identity, progression, variant or active slot changed for " + slug);
            level.getEntity(id).discard();
            check(roster.capturedCount(owner.getUUID()) == 0, "Final discard did not clear test roster for " + slug);
            System.out.println("[CATALOG CAPTURE] " + slug + ",stored,owner-only,restored");
        }
        stranger.discard();
        owner.discard();
        h.succeed();
    }

    public static void johtoEvolutionRetainsOwnerAndProgress(GameTestHelper h) {
        floor(h);
        var owner = player(h, h.absolutePos(new BlockPos(4, 1, 4)));
        var level = h.getLevel();
        var roster = ActivePokemonData.get(level);
        for (var entry : PokecSpecies.ordered()) {
            if (entry.evolvesFrom() == null) continue;
            var parent = PokecSpecies.get(entry.evolvesFrom());
            if (parent.number() <= 151 && entry.number() <= 151) continue;
            var source = h.spawn(ModEntities.SPECIES.get(parent.slug()).get(), new BlockPos(8, 1, 7));
            source.tame(owner);
            int evolutionLevel = br.com.petrickfaria.minemon.pokec.PokemonEvolutionRules.requiredLevel(parent.slug());
            source.setPokemonProgressHalfUnits(evolutionLevel, 3);
            int storedExperience = source.getPokemonExperienceHalfUnits();
            source.setShiny(true);
            source.setCustomName(net.minecraft.network.chat.Component.literal("Evolução"));
            var evolved = br.com.petrickfaria.minemon.entity.PokemonEvolution.evolve(owner, source, entry.slug());
            check(evolved != null && evolved.isOwnedBy(owner) && evolved.isShiny()
                    && evolved.getPokemonLevel() == evolutionLevel && evolved.getPokemonExperienceHalfUnits() == storedExperience
                    && evolved.getName().getString().equals("Evolução") && !source.isAlive()
                    && PokecPlayerData.isUnlocked(owner, entry.slug()) && roster.count(owner.getUUID()) == 1
                    && roster.capturedCount(owner.getUUID()) == 1,
                    "Evolution failed to retain companion data for " + parent.slug() + " -> " + entry.slug());
            evolved.discard();
            System.out.println("[CATALOG EVOLUTION] " + parent.slug() + "," + entry.slug() + ",preserved");
        }
        owner.discard();
        h.succeed();
    }

    public static void trainerLimitAndBallIdentity(GameTestHelper h) {
        floor(h);
        ServerPlayer owner = player(h, h.absolutePos(new BlockPos(6, 1, 5)));
        var first = h.spawn(ModEntities.BULBASAUR.get(), new BlockPos(4, 1, 5));
        first.tame(owner);
        UUID firstId = first.getUUID();
        var level = h.getLevel();
        var roster = ActivePokemonData.get(level);

        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POKEBALL.get()));
        check(storeFromHand(owner, first).consumesAction(), "First companion must be stored");
        check(roster.count(owner.getUUID()) == 0 && roster.capturedCount(owner.getUUID()) == 1,
                "An occupied ball counts against captures and frees the active slot");
        var firstBall = FixtureData.roundTrip(owner);
        var chest = new net.minecraft.world.SimpleContainer(27);
        chest.setItem(0, firstBall);

        var second = h.spawn(ModEntities.SPECIES.get("pikachu").get(), new BlockPos(8, 1, 5));
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MASTER_BALL.get()));
        check(!storeFromHand(owner, second).consumesAction() && second.isAlive(),
                "A capture in a chest must still fill trainer level one's capacity");

        PokecPlayerData.addTrainerXp(owner, 10000);
        check(storeFromHand(owner, second).consumesAction(), "Higher trainer level must allow another capture");
        var secondBall = FixtureData.roundTrip(owner);
        check(roster.capturedCount(owner.getUUID()) == 2, "Stored wild Pokémon must also count");
        owner.setItemInHand(InteractionHand.MAIN_HAND, chest.removeItemNoUpdate(0));
        check(releaseFromHand(h, owner, new BlockPos(4, 0, 5)).consumesAction(),
                "Release the first companion from its persisted ball");
        var released = (MinemonCreature) level.getEntity(firstId);
        check(released != null && released.isOwnedBy(owner), "Release must keep the original UUID and owner");

        // Admin/legacy fixture provides a second owned companion in a ball.
        var partner = h.spawn(ModEntities.SPECIES.get("charmander").get(), new BlockPos(8, 1, 6));
        partner.tame(owner);
        UUID partnerId = partner.getUUID();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MASTER_BALL.get()));
        check(storeFromHand(owner, partner).consumesAction(), "Recall the second owned companion");
        ItemStack partnerBall = FixtureData.roundTrip(owner);
        owner.setItemInHand(InteractionHand.MAIN_HAND, partnerBall);
        check(!releaseFromHand(h, owner, new BlockPos(9, 0, 5)).consumesAction()
                && level.getEntity(firstId) == released && PokeballItem.isOccupied(partnerBall),
                "Only one owned companion can be active even at high trainer level");
        released.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK);
        check(!releaseFromHand(h, owner, new BlockPos(9, 0, 5)).consumesAction(),
                "Unloading a companion must keep its active slot reserved");
        released.revive();
        check(level.addFreshEntity(released), "Reload the original companion");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POKEBALL.get()));
        check(storeFromHand(owner, released).consumesAction(), "Recall must free the active slot");
        var freshlyRecalled = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, partnerBall);
        check(releaseFromHand(h, owner, new BlockPos(9, 0, 5)).consumesAction()
                && level.getEntity(partnerId) != null, "Now release the other companion");
        owner.setItemInHand(InteractionHand.MAIN_HAND, firstBall.copy());
        check(!releaseFromHand(h, owner, new BlockPos(5, 0, 5)).consumesAction(),
                "Old duplicate token must remain invalid");
        var drop = new net.minecraft.world.entity.item.ItemEntity(level, owner.getX(), owner.getY(), owner.getZ(), secondBall);
        level.addFreshEntity(drop);
        check(roster.capturedCount(owner.getUUID()) == 3, "Dropping an occupied ball must preserve capacity");
        drop.hurtServer(level, level.damageSources().lava(), 10);
        check(roster.capturedCount(owner.getUUID()) == 2, "Confirmed lava destruction must free capacity");
        owner.setItemInHand(InteractionHand.MAIN_HAND, freshlyRecalled);
        var emptyCrafting = new net.minecraft.world.SimpleContainer(4);
        check(owner.getInventory().clearOrCountMatchingItems(PokeballItem::isOccupied,0,emptyCrafting) == 1
                && roster.capturedCount(owner.getUUID()) == 2, "Clear's count-only mode must keep records");
        check(owner.getInventory().clearOrCountMatchingItems(PokeballItem::isOccupied,1,emptyCrafting) == 1
                && roster.capturedCount(owner.getUUID()) == 1, "Explicit inventory destruction frees just the removed record");
        var finalPokemon = (MinemonCreature) level.getEntity(partnerId);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.POKEBALL.get()));
        check(storeFromHand(owner, finalPokemon).consumesAction(), "Store the remaining Pokémon for an expiry test");
        ItemStack expiring = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var despawning = new net.minecraft.world.entity.item.ItemEntity(level, owner.getX(), owner.getY()+1, owner.getZ(), expiring);
        despawning.lifespan = 1;
        despawning.setNeverPickUp();
        check(level.addFreshEntity(despawning), "Spawn the occupied item");
        h.runAfterDelay(5, () -> {
            check(despawning.isRemoved() && roster.capturedCount(owner.getUUID()) == 0,
                    "Natural item expiry must end the stored Pokémon record");
            owner.discard();
            h.succeed();
        });
    }

    public static void creativeTrashFreesStarterCapacity(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        var owner = player(h, h.absolutePos(new BlockPos(8, 1, 5)));
        var starterItem = ModItems.EGGS.get("charmander").get();
        check(PokecPlayerData.claimStarter(owner, "charmander"), "Claim a starter before capturing any other Pokémon");
        owner.setItemInHand(InteractionHand.MAIN_HAND, br.com.petrickfaria.minemon.item.PokecOwnedSpawnEggItem.ownedStack(
                starterItem.getDefaultInstance(), owner.getUUID(), owner.getGameProfile().name()));
        var floor = h.absolutePos(new BlockPos(5, 0, 5));
        var hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, .5, 0), net.minecraft.core.Direction.UP, floor, false);
        check(starterItem.useOn(new net.minecraft.world.item.context.UseOnContext(owner, InteractionHand.MAIN_HAND, hit))
                .consumesAction(), "Hatch the starter");
        var starter = level.getEntitiesOfClass(MinemonCreature.class, new net.minecraft.world.phys.AABB(floor).inflate(4),
                pokemon -> pokemon.isOwnedBy(owner)).getFirst();
        owner.setItemInHand(InteractionHand.MAIN_HAND, PokeballItem.emptyBall());
        check(storeFromHand(owner, starter).consumesAction(), "Recall the starter");
        var ball = owner.getMainHandItem();
        var record = PokeballItem.readStoredEntity(ball);
        var roster = ActivePokemonData.get(level);
        var other = h.spawn(ModEntities.SPECIES.get("pikachu").get(), new BlockPos(8, 1, 7));
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MASTER_BALL.get()));
        check(!storeFromHand(owner, other).consumesAction(), "The stored starter must fill level one's capacity");
        check(!PokeballItem.discardFromCreativeTrash(owner, -1, record.identity(), record.token()),
                "A survival player cannot submit a Creative trash request");
        owner.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        owner.getInventory().setItem(3, ball);
        check(!PokeballItem.discardFromCreativeTrash(owner, 39, record.identity(), UUID.randomUUID()),
                "The specific ball token must match");
        check(!PokeballItem.discardFromCreativeTrash(owner, -1, record.identity(), record.token()),
                "A cursor request cannot erase a ball that is still in a server slot");
        check(PokeballItem.discardFromCreativeTrash(owner, 39, record.identity(), record.token()),
                "Explicit Creative trash must clear the registered slot");
        check(!PokeballItem.discardFromCreativeTrash(owner, -1, record.identity(), record.token())
                && roster.capturedCount(owner.getUUID()) == 0 && roster.count(owner.getUUID()) == 0,
                "A repeated deletion must not change capacity or active ownership");
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        check(storeFromHand(owner, other).consumesAction() && roster.capturedCount(owner.getUUID()) == 1,
                "The Master Ball must capture again as soon as the legitimate slot is available");
        owner.discard();
        h.succeed();
    }

    public static void recoverLostBallWithoutDuplicatingPokemon(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        var owner = player(h, h.absolutePos(new BlockPos(8, 1, 5)));
        var pokemon = h.spawn(ModEntities.SPECIES.get("pikachu").get(), new BlockPos(6, 1, 5));
        pokemon.tame(owner);
        pokemon.setPokemonLevel(5);
        var identity = pokemon.getUUID();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MASTER_BALL.get()));
        check(storeFromHand(owner, pokemon).consumesAction(), "Create the world snapshot before simulating the lost item");
        var oldBall = owner.getMainHandItem().copy();
        var firstRead = PokeballItem.readStoredEntity(oldBall);
        UUID oldToken = firstRead.token();
        firstRead.entityData().remove("UUID");
        check(PokeballItem.readStoredEntity(oldBall).identity().equals(identity),
                "Reading and editing a snapshot must not mutate the original item data");
        var roster = ActivePokemonData.get(level);
        check(!PokeballItem.recoverStoredPokemon(owner, identity), "A present ball must not be replaced");
        // This simulates an old deletion that never notified the server. The
        // identical saved state is also possible when a chest is unloaded.
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var levelWithoutBall = PokemonBallLedger.get(level);
        roster.reconcileDestroyed(owner.getUUID(), levelWithoutBall);
        check(roster.capturedCount(owner.getUUID()) == 1, "Missing items must not unconditionally erase valid Pokémon");
        check(PokeballItem.recoverStoredPokemon(owner, identity), "Explicit recovery should replace the missing ball");
        var recovered = owner.getInventory().getNonEquipmentItems().stream().filter(PokeballItem::isOccupied)
                .findFirst().orElseThrow();
        check(recovered.is(ModItems.MASTER_BALL.get()) && levelWithoutBall.isConsumed(oldToken)
                && PokeballItem.readStoredEntity(recovered).identity().equals(identity)
                && PokeballItem.readStored(recovered).level() == 5,
                "Recovery must retain ball type, UUID and level while invalidating the original token");
        check(!PokeballItem.recoverStoredPokemon(owner, identity) && !PokeballItem.destroyStored(oldBall, level),
                "Repeated recovery and destruction of an obsolete copy must not affect the current ball");
        check(roster.capturedCount(owner.getUUID()) == 1, "Recovery cannot add a slot or a second Pokémon");
        UUID anotherCapture = UUID.randomUUID();
        roster.store(owner.getUUID(), anotherCapture, "eevee", 2);
        check(PokeballItem.destroyStored(recovered, level), "Explicit destruction of the recovered copy should succeed");
        roster.reconcileDestroyed(owner.getUUID(), levelWithoutBall);
        roster.store(owner.getUUID(), identity, "pikachu", 5);
        roster.reconcileDestroyed(owner.getUUID(), levelWithoutBall);
        check(roster.isStored(owner.getUUID(), anotherCapture) && !roster.isStored(owner.getUUID(), identity),
                "Inserting a stale identity invalidates the previous reconciliation for that trainer");
        roster.remove(owner.getUUID(), anotherCapture);
        check(ActivePokemonData.hasCapacity(owner) && !roster.isStored(owner.getUUID(), identity),
                "The saved destruction marker repairs a stale roster");
        owner.discard();
        h.succeed();
    }

    public static void kraftCityModEntity(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        var owner = player(h, h.absolutePos(new BlockPos(6, 1, 6)));
        var type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(
                net.minecraft.resources.Identifier.parse("residenciasaldeoes:soldier_zombie"));
        var original = (net.minecraft.world.entity.Mob) type.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        var spawn = h.absolutePos(new BlockPos(8, 1, 7));
        original.snapTo(spawn.getX() + .5, spawn.getY(), spawn.getZ() + .5, 0, 0);
        original.setNoAi(true);
        original.setCustomName(net.minecraft.network.chat.Component.literal("KraftCity soldier fixture"));
        original.setHealth(7.0F);
        original.getPersistentData().putInt("ValidationLevel", 5);
        check(level.addFreshEntity(original), "Spawn entity with KraftCity registry id");
        var identity = original.getUUID();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MASTER_BALL.get()));
        check(storeFromHand(owner, original).consumesAction(), "Store a Mob registered by KraftCity");
        owner.setItemInHand(InteractionHand.MAIN_HAND, FixtureData.roundTrip(owner));
        check(releaseFromHand(h, owner, new BlockPos(8, 0, 7)).consumesAction(), "Release the KraftCity-specific entity");
        var restored = level.getEntity(identity);
        check(restored instanceof net.minecraft.world.entity.Mob mob && mob.getType() == type && mob.isNoAi()
                && mob.getHealth() == 7.0F
                && mob.getPersistentData().getIntOr("ValidationLevel", 0) == 5,
                "Foreign type, UUID, health and persistent data must match");
        owner.discard();
        System.out.println("PASS KRAFTCITY ENTITY: soldier_zombie type, UUID, health and persistent tag");
        h.succeed();
    }

    public static void kraftCityAquarist(GameTestHelper h) throws Exception {
        kraftCityAquarist(h, false);
    }

    public static void kraftCityStoreForRestart(GameTestHelper h) throws Exception {
        kraftCityAquarist(h, true);
    }

    private static void kraftCityAquarist(GameTestHelper h, boolean prepareRestart) throws Exception {
        floor(h);
        var level = h.getLevel();
        var owner = player(h, h.absolutePos(new BlockPos(6, 1, 6)));
        var worker = h.spawn(net.minecraft.world.entity.EntityType.VILLAGER, new BlockPos(7, 1, 5));
        var identity = worker.getUUID();
        Class<?> residenceClass = Class.forName("br.com.residenciasaldeoes.data.ResidenceData");
        Object residence = residenceClass.getMethod("get", ServerLevel.class).invoke(null, level);
        Class<?> employmentClass = Class.forName("br.com.kraftcity.employment.EmploymentData");
        Object employment = employmentClass.getMethod("get", ServerLevel.class).invoke(null, level);
        Class<?> professionClass = Class.forName("br.com.kraftcity.employment.Profession");
        Object profession = professionClass.getField("AQUARIST").get(null);
        Class<?> sectorClass = Class.forName("br.com.kraftcity.employment.Profession$Sector");
        Object sector = sectorClass.getField("INDUSTRIAL").get(null);
        BlockPos home = h.absolutePos(new BlockPos(4, 1, 4));
        BlockPos post = h.absolutePos(new BlockPos(8, 1, 4));
        var blocks = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        level.setBlockAndUpdate(home, blocks.getValue(net.minecraft.resources.Identifier.parse("residenciasaldeoes:ancora_residencial")).defaultBlockState());
        level.setBlockAndUpdate(post, blocks.getValue(net.minecraft.resources.Identifier.parse("residenciasaldeoes:work_aquarist")).defaultBlockState());
        check("ok".equals(residenceClass.getMethod("link", ServerLevel.class, BlockPos.class,
                net.minecraft.world.entity.npc.villager.Villager.class).invoke(residence, level, home, worker)), "Link original residence");
        var workBlock = level.getBlockEntity(post);
        check(workBlock != null, "KraftCity profession block is present");
        Object station = employmentClass.getMethod("create", sectorClass, ServerLevel.class, BlockPos.class)
                .invoke(employment, sector, level, post);
        Class<?> stationClass = station.getClass();
        stationClass.getField("worker").set(station, identity);
        stationClass.getField("profession").set(station, profession);
        workBlock.getClass().getMethod("bind", UUID.class).invoke(workBlock, stationClass.getField("id").get(station));
        var professionId = (net.minecraft.resources.Identifier) professionClass.getMethod("id").invoke(profession);
        Class<?> workforceClass = Class.forName("br.com.kraftcity.workforce.WorkforceData");
        Object workforce = workforceClass.getMethod("get", ServerLevel.class).invoke(null, level);
        workforceClass.getMethod("setLevel", UUID.class, net.minecraft.resources.Identifier.class, int.class)
                .invoke(workforce, identity, professionId, 5);
        var assigned = employmentClass.getMethod("assigned", UUID.class);
        worker.getInventory().setItem(0, new ItemStack(net.minecraft.world.item.Items.WHEAT, 7));
        worker.getPersistentData().putString("MasterBallFixture", "Aquarista nível 5");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MASTER_BALL.get()));
        var click = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific(
                owner, InteractionHand.MAIN_HAND, worker, Vec3.ZERO);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(click);
        check(click.isCanceled() && click.getCancellationResult().consumesAction(), "Master Ball must take priority over the employee menu");
        ItemStack occupied = FixtureData.roundTrip(owner);
        check(PokeballItem.isOccupied(occupied) && level.getEntity(identity) == null, "Worker becomes physically absent");
        check(assigned.invoke(employment, identity) == station
                && !(boolean) stationClass.getMethod("canHire").invoke(station), "The original position stays reserved");
        if (prepareRestart) {
            BlockPos chest = h.absolutePos(new BlockPos(7, 1, 7));
            level.setBlockAndUpdate(chest, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            ((net.minecraft.world.Container) level.getBlockEntity(chest)).setItem(0, occupied);
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            java.nio.file.Files.writeString(java.nio.file.Path.of("master-ball-restart.txt"), chest.getX()+" "+chest.getY()+" "+chest.getZ()
                    +" "+owner.getUUID()+" "+identity+" "+professionId+" "+post.getX()+" "+post.getY()+" "+post.getZ());
            owner.discard();
            level.getServer().saveEverything(true, true, true);
            h.succeed();
            return;
        }
        owner.setItemInHand(InteractionHand.MAIN_HAND, occupied);
        check(releaseFromHand(h, owner, new BlockPos(7, 0, 5)).consumesAction(), "Release the original worker");
        var restored = (net.minecraft.world.entity.npc.villager.Villager) level.getEntity(identity);
        check(restored != null && restored.getInventory().getItem(0).getCount() == 7 && assigned.invoke(employment, identity) == station
                && restored.getPersistentData().getStringOr("MasterBallFixture", "").equals("Aquarista nível 5"),
                "Release restores original resident, inventory and assignment");
        Object progress = workforceClass.getMethod("progress", UUID.class, net.minecraft.resources.Identifier.class)
                .invoke(workforce, identity, professionId);
        check((int) progress.getClass().getMethod("level").invoke(progress) == 5, "Worker level survives release");
        check(storeFromHand(owner, restored).consumesAction(), "Store the same worker again");
        ItemStack lostBall = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var drop = new net.minecraft.world.entity.item.ItemEntity(level, owner.getX(), owner.getY(), owner.getZ(), lostBall);
        level.addFreshEntity(drop);
        var staleCopy = lostBall.copy();
        drop.hurtServer(level, level.damageSources().lava(), 10);
        check(level.getEntity(identity) == null && assigned.invoke(employment, identity) == null
                && (boolean) stationClass.getMethod("canHire").invoke(station), "Confirmed loss ends the assignment");
        owner.setItemInHand(InteractionHand.MAIN_HAND, staleCopy);
        check(!releaseFromHand(h, owner, new BlockPos(7, 0, 5)).consumesAction(), "A destroyed record cannot be resurrected");
        owner.discard();
        System.out.println("PASS KRAFTCITY AQUARIST: work UUID, level 5, inventory, reserved post, release, lava loss, no duplicate");
        h.succeed();
    }

    public static void masterBallStoresAndRestoresSerializableWildMobs(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        var cow=h.spawn(net.minecraft.world.entity.EntityType.COW,BlockPos.containing(5,1,7));
        cow.setNoAi(true);cow.setHealth(4.0F);cow.setCustomName(net.minecraft.network.chat.Component.literal("Stored Cow"));
        ItemStack masterBall=new ItemStack(ModItems.MASTER_BALL.get());owner.setItemInHand(InteractionHand.MAIN_HAND,masterBall);
        var capture=ModItems.MASTER_BALL.get().interactLivingEntity(masterBall,owner,cow,InteractionHand.MAIN_HAND);
        ItemStack occupied=owner.getMainHandItem();
        var stored=PokeballItem.readStoredEntity(occupied);
        check(capture.consumesAction()&&stored!=null,"Master Ball should store a serializable wild Mob");
        check(!cow.isAlive()&&stored.entityType().equals("minecraft:cow")
                &&stored.entityData().getFloatOr("Health", 0F)==4.0F,"capturing preserves mob type and full saved health without leaving the source entity");
        owner.getInventory().setItem(9,occupied.copy());
        PokecMenu menu=new PokecMenu(21,owner.getInventory(),p);owner.containerMenu=menu;
        check(!PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.STAGE_POKEBALL,0xB04L)
                &&PokeballItem.isOccupied(owner.getMainHandItem()),"PokéC rejects a Master Ball containing a non-Pokémon Mob without consuming it");
        menu.removed(owner);
        owner.getInventory().setItem(9,ItemStack.EMPTY);
        var hit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(BlockPos.containing(5,0,5))),net.minecraft.core.Direction.UP,
                h.absolutePos(BlockPos.containing(5,0,5)),false);
        var release=ModItems.MASTER_BALL.get().useOn(new net.minecraft.world.item.context.UseOnContext(owner,InteractionHand.MAIN_HAND,hit));
        check(release.consumesAction()&&!PokeballItem.isOccupied(owner.getMainHandItem()),"releasing a saved Mob empties and retains the Master Ball");
        var cows=h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class,
                net.minecraft.world.phys.AABB.encapsulatingFullBlocks(h.absolutePos(BlockPos.containing(3,1,3)),h.absolutePos(BlockPos.containing(12,5,8))),
                entity->entity.hasCustomName()&&entity.getCustomName().getString().equals("Stored Cow"));
        check(cows.size()==1&&cows.get(0).getHealth()==4.0F,"Master Ball restores one wild mob with its custom name and health");
        owner.discard();h.succeed();
    }

    public static void pokecConversionRequiresConfirmationAndConsumesTokenOnce(GameTestHelper h){
        floor(h);BlockPos p=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,p);ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature creature=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(8,1,5));creature.tame(owner);creature.setPokemonLevel(1);
        ItemStack ball=new ItemStack(ModItems.POKEBALL.get());owner.setItemInHand(InteractionHand.MAIN_HAND,ball);
        check(ModItems.POKEBALL.get().interactLivingEntity(ball,owner,creature,InteractionHand.MAIN_HAND).consumesAction(),"test Pokémon should be captured before conversion");
        ItemStack filledBall=owner.getMainHandItem().copy();owner.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        PokecMenu menu=new PokecMenu(20,owner.getInventory(),p);owner.containerMenu=menu;
        owner.getInventory().setItem(9,new ItemStack(ModItems.POKEBALL.get()));
        check(!PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.STAGE_POKEBALL,0xAFFL),"an empty Pokébola cannot be staged as a stored Pokémon");
        ItemStack foreignBall=filledBall.copy();net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,foreignBall,tag -> tag.getCompoundOrEmpty("MinemonStoredPokemon").store("Owner", net.minecraft.core.UUIDUtil.CODEC,UUID.randomUUID()));
        owner.getInventory().setItem(9,foreignBall);
        check(!PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.STAGE_POKEBALL,0xAFEL),"PokéC rejects a stored Pokémon owned by another player");
        check(PokeballItem.isOccupied(owner.getInventory().getItem(9)),"a rejected foreign Pokébola remains untouched");
        owner.getInventory().setItem(9,filledBall);
        check(PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.STAGE_POKEBALL,0xB00L),"filled player-owned Pokébola should be staged");
        check(menu.conversionPreview()!=null&&menu.conversionPreview().base()>=3&&menu.conversionPreview().base()<=13,"PokéC previews the 3–13 base from stage, rarity, level, and type");
        UUID token=PokeballItem.readStored(menu.conversionBall()).token();int minimum=menu.conversionPreview().minimum(),maximum=menu.conversionPreview().maximum();
        check(PokeballItem.isOccupied(menu.conversionBall()),"staging must not consume the Pokémon");
        check(PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.REQUEST_CONVERSION,0xB01L),"first confirmation request should open a short confirmation window");
        check(PokeballItem.isOccupied(menu.conversionBall()),"requesting confirmation must leave the stored Pokémon intact");
        check(PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.CONFIRM_CONVERSION,0xB02L),"confirmed conversion should complete");
        int result=menu.conversionResult();
        check(result>=minimum&&result<=maximum,"nature return must use the configured 75–100 percent integer range");
        check(menu.conversionOutput().isEmpty(),"conversion must deliver souls directly without keeping a PokéC result slot");
        check(owner.getInventory().getNonEquipmentItems().stream().filter(stack->ModItems.SOULS.values().stream().anyMatch(item->stack.is(item.get()))).mapToInt(ItemStack::getCount).sum()==result,
                "confirmed conversion must place its rolled souls directly in the player's inventory");
        check(!PokeballItem.isOccupied(menu.conversionBall()),"confirmed conversion leaves an empty Pokébola");
        check(PokemonBallLedger.get(h.getLevel()).isConsumed(token),"spent token cannot be converted or released a second time");
        check(!PokecTransactions.perform(owner,p,"bulbasaur",PokecTransactions.Action.CONFIRM_CONVERSION,0xB03L),"a second confirm cannot roll or deliver souls again");
        menu.removed(owner);
        long returned=owner.getInventory().getNonEquipmentItems().stream().filter(stack->stack.is(ModItems.POKEBALL.get())).mapToLong(ItemStack::getCount).sum();
        long souls=owner.getInventory().getNonEquipmentItems().stream().filter(stack->ModItems.SOULS.values().stream().anyMatch(item->stack.is(item.get()))).mapToLong(ItemStack::getCount).sum();
        check(returned==1,"closing PokéC returns the reusable empty Pokébola exactly once");
        check(souls==result,"closing PokéC safely returns only the souls actually rolled");
        owner.discard();h.succeed();
    }

    public static void pokecPlayerInventoryQuickMoveUsesVanillaRangesWithoutDuplication(GameTestHelper h){
        floor(h);ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(22,owner.getInventory(),h.absolutePos(BlockPos.containing(5,1,5)));
        owner.containerMenu=menu;
        check(menu.slots.size()==40,"PokéC must expose 36 player slots plus four terminal slots");
        owner.getInventory().setItem(9,new ItemStack(Blocks.DIRT,7));
        ItemStack movedToHotbar=menu.quickMoveStack(owner,0);
        check(movedToHotbar.getCount()==7,"shift-click should return the moved original stack");
        check(owner.getInventory().getItem(9).isEmpty(),"main-inventory source slot should be emptied");
        check(owner.getInventory().getItem(0).is(Blocks.DIRT.asItem())&&owner.getInventory().getItem(0).getCount()==7,
                "main-inventory stack should move to the hotbar");
        check(owner.getInventory().getNonEquipmentItems().stream().filter(stack->stack.is(Blocks.DIRT.asItem())).mapToInt(ItemStack::getCount).sum()==7,
                "shift-click must not duplicate the moved stack");

        owner.getInventory().setItem(0,new ItemStack(Blocks.OAK_LOG,4));
        ItemStack movedToMain=menu.quickMoveStack(owner,27);
        check(movedToMain.getCount()==4,"hotbar shift-click should return the moved original stack");
        check(owner.getInventory().getItem(0).isEmpty(),"hotbar source slot should be emptied");
        check(owner.getInventory().getItem(9).is(Blocks.OAK_LOG.asItem())&&owner.getInventory().getItem(9).getCount()==4,
                "hotbar stack should move into the main inventory");
        check(owner.getInventory().getNonEquipmentItems().stream().filter(stack->stack.is(Blocks.OAK_LOG.asItem())).mapToInt(ItemStack::getCount).sum()==4,
                "reverse shift-click must not duplicate the moved stack");
        owner.discard();h.succeed();
    }
    // Preserve legacy combat arena placement by sharing the existing persistence batch.

    public static void terminalSlotsSupportVanillaClicksAndPartialSpeciesDeposits(GameTestHelper h){
        floor(h);BlockPos pos=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,pos);
        ServerPlayer p=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(31,p.getInventory(),pos);p.containerMenu=menu;
        p.getInventory().setItem(9,new ItemStack(Blocks.DIRT,12));
        menu.clicked(0,1,net.minecraft.world.inventory.ClickType.PICKUP,p);
        check(menu.getCarried().getCount()==6&&menu.slots.get(0).getItem().getCount()==6,"right click splits vanilla stack");
        menu.clicked(1,1,net.minecraft.world.inventory.ClickType.PICKUP,p);
        check(menu.slots.get(1).getItem().getCount()==1&&menu.getCarried().getCount()==5,"right click places one item");
        menu.clicked(2,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        check(menu.getCarried().isEmpty()&&menu.slots.get(2).getItem().getCount()==5,"left click places remainder");
        menu.clicked(2,2,net.minecraft.world.inventory.ClickType.SWAP,p);
        check(p.getInventory().getItem(2).getCount()==5&&menu.slots.get(2).getItem().isEmpty(),"number key swaps with hotbar");
        menu.clicked(0,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        menu.clicked(-999,0,net.minecraft.world.inventory.ClickType.QUICK_CRAFT,p);
        menu.clicked(3,1,net.minecraft.world.inventory.ClickType.QUICK_CRAFT,p);
        menu.clicked(4,1,net.minecraft.world.inventory.ClickType.QUICK_CRAFT,p);
        menu.clicked(-999,2,net.minecraft.world.inventory.ClickType.QUICK_CRAFT,p);
        check(menu.slots.get(3).getItem().getCount()==3&&menu.slots.get(4).getItem().getCount()==3&&menu.getCarried().isEmpty(),"vanilla left drag distributes evenly");
        menu.selectSpecies(p,"gastly");
        var type=SoulType.fromSpeciesType(PokecSpecies.get("gastly").primaryType());
        var soul=ModItems.SOULS.get(type.id()).get();int cost=PokecEconomy.get().souls("gastly");
        p.getInventory().setItem(9,new ItemStack(soul,10));menu.quickMoveStack(p,0);
        check(menu.slots.get(36).getItem().getCount()==10,"shift click moves actual soul stack to input");
        check(menu.terminal.unlock()&&PokecPlayerData.deposited(p,"gastly")==10,"partial deposit consumes only inserted souls");
        check(!PokecPlayerData.isUnlocked(p,"gastly"),"partial deposit does not unlock early");
        menu.selectSpecies(p,"abra");check(PokecPlayerData.deposited(p,"abra")==0,"deposits are species specific");
        menu.removed(p);menu=new PokecMenu(32,p.getInventory(),pos);p.containerMenu=menu;menu.selectSpecies(p,"gastly");
        check(PokecPlayerData.deposited(p,"gastly")==10,"committed souls survive reopening terminal");
        for(int left=cost-10;left>0;){
            int remaining=cost-PokecPlayerData.deposited(p,"gastly");
            p.getInventory().setItem(9,new ItemStack(soul,64));menu.quickMoveStack(p,0);
            int inserted=Math.min(64,remaining);
            check(menu.slots.get(36).getItem().getCount()==inserted,"shift click is capped at outstanding cost");
            check(menu.terminal.unlock(),"remaining deposit accepted");left-=inserted;
        }
        check(PokecPlayerData.isUnlocked(p,"gastly")&&menu.slots.get(36).getItem().isEmpty(),"exact cost unlocks and empties soul slot");
        check(PokecPlayerData.spawnEnabled(p,"gastly"),"unlocked species defaults to enabled spawn");
        PokecPlayerData.toggleSpawn(p,"gastly");
        check(!PokecPlayerData.spawnEnabled(p,"gastly")&&PokecPlayerData.spawnEnabled(p,"abra"),"spawn toggle changes only selected species");
        menu.removed(p);p.discard();h.succeed();
    }

    public static void terminalPurchaseResultChargesOnceAndReturnsUnspentPayment(GameTestHelper h){
        floor(h);BlockPos pos=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,pos);
        ServerPlayer p=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(33,p.getInventory(),pos);p.containerMenu=menu;PokecPlayerData.unlock(p,"oddish");menu.selectSpecies(p,"oddish");
        int price=PokecEconomy.get().coins("oddish");
        p.getInventory().setItem(9,new ItemStack(ModItems.POKE_COIN.get(),64));menu.quickMoveStack(p,0);menu.broadcastChanges();
        check(menu.slots.get(36).getItem().getCount()==price&&p.getInventory().getItem(9).getCount()==64-price,"coin shift click inserts exact purchase cost");
        check(menu.slots.get(37).getItem().is(ModItems.EGGS.get("oddish").get()),"funded purchase previews selected egg");
        check(!menu.slots.get(37).mayPlace(new ItemStack(Blocks.DIRT)),"purchase output rejects inserted items");
        menu.clicked(37,0,net.minecraft.world.inventory.ClickType.PICKUP,p);menu.broadcastChanges();
        check(menu.getCarried().is(ModItems.EGGS.get("oddish").get())&&menu.getCarried().getCount()==1,"result gives exactly one egg");
        check(menu.slots.get(36).getItem().isEmpty()&&menu.slots.get(37).getItem().isEmpty(),"taking result spends coins and clears preview");
        menu.clicked(2,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        menu.clicked(37,0,net.minecraft.world.inventory.ClickType.PICKUP,p);
        check(menu.getCarried().isEmpty(),"empty result cannot be taken again");
        p.getInventory().setItem(9,new ItemStack(ModItems.POKE_COIN.get(),3));menu.quickMoveStack(p,0);menu.removed(p);
        PokecTransactions.recoverEscrow(p);
        check(p.getInventory().getNonEquipmentItems().stream().filter(s->s.is(ModItems.POKE_COIN.get())).mapToInt(ItemStack::getCount).sum()==3,"closing and recovery return unpaid coins only once");
        p.discard();h.succeed();
    }

    public static void terminalReleaseKeepsBothBallTypesAndRejectsSpentTokens(GameTestHelper h){
        floor(h);BlockPos pos=h.absolutePos(BlockPos.containing(5,1,5));terminal(h,pos);
        ServerPlayer p=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        PokecMenu menu=new PokecMenu(34,p.getInventory(),pos);p.containerMenu=menu;
        for(var ballItem:java.util.List.of(ModItems.POKEBALL.get(),ModItems.MASTER_BALL.get())){
            MinemonCreature creature=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(8,1,5));creature.tame(p);creature.setPokemonLevel(4);
            ItemStack ball=new ItemStack(ballItem);p.setItemInHand(InteractionHand.MAIN_HAND,ball);
            check(ballItem.interactLivingEntity(ball,p,creature,InteractionHand.MAIN_HAND).consumesAction(),"fixture captures owned Pokémon");
            ItemStack filled=p.getMainHandItem().copy();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            menu.slots.get(38).set(filled);menu.broadcastChanges();
            check(!menu.slots.get(39).hasItem()&&PokeballItem.isOccupied(menu.slots.get(38).getItem()),"insertion previews without releasing");
            var preview=PokemonSoulConversion.preview("charmander",4);
            int before=playerSoulCount(p);
            check(menu.terminal.release(),"Liberar commits release");
            check(menu.slots.get(38).getItem().is(ballItem)&&!PokeballItem.isOccupied(menu.slots.get(38).getItem()),"original ball remains empty in input");
            int reward=playerSoulCount(p)-before;
            check(reward>=preview.minimum()&&reward<=preview.maximum(),"release gives the configured total soul yield across its rolled types");
            check(!menu.terminal.release(),"repeated release cannot duplicate reward");
            menu.quickMoveStack(p,39);menu.quickMoveStack(p,38);
            menu.slots.get(38).set(filled.copy());
            check(!menu.terminal.release(),"replayed consumed ball token cannot produce another reward");menu.slots.get(38).set(ItemStack.EMPTY);
        }
        menu.removed(p);p.discard();h.succeed();
    }

    public static void companionOnlyAttacksTheWildTargetItsOwnerHits(GameTestHelper h) {
        floor(h);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature companion=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(5,1,5));
        MinemonCreature first=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(9,1,5));
        MinemonCreature second=h.spawn(ModEntities.SPECIES.get("squirtle").get(),BlockPos.containing(10,1,5));
        companion.tame(owner);companion.setOwnerUUID(owner.getUUID());
        check(!companion.canAttack(first)&&!companion.canAttack(second),"a nearby wild Pokémon is not a target before its owner hits one");
        companion.focusPlayerTarget(first);
        check(companion.canAttack(first)&&!companion.canAttack(second),"a direct owner hit focuses the companion on that wild Pokémon alone");
        companion.discard();first.discard();second.discard();owner.discard();h.succeed();
    }

    public static void defeatedWildCanBeLootedByOneDirectLeftClick(GameTestHelper h) {
        floor(h);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature wild=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(8,1,5));
        var data=wild.getPersistentData();data.putBoolean("MinemonWildEncounter",true);
        data.store("MinemonEncounterOwner", net.minecraft.core.UUIDUtil.CODEC,owner.getUUID());data.putString("MinemonEncounterState","downed");
        wild.setWildEncounter(true);wild.setWildEncounterOwner(owner.getUUID());wild.setEncounterDowned(true);
        var hit=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(wild,new net.neoforged.neoforge.common.damagesource.DamageContainer(owner.damageSources().playerAttack(owner),1.0F));
        PokecEvents.playerPokemonAttack(hit);
        check(hit.isCanceled()&&wild.isRemoved(),"one direct left-click collects and removes the defeated wild without opening a menu");
        int collected=owner.getInventory().getNonEquipmentItems().stream().filter(stack->ModItems.SOULS.values().stream().anyMatch(item->stack.is(item.get()))).mapToInt(ItemStack::getCount).sum();
        check(collected>0,"loot is delivered into the owner's inventory");
        var duplicate=new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(wild,new net.neoforged.neoforge.common.damagesource.DamageContainer(owner.damageSources().playerAttack(owner),1.0F));
        PokecEvents.playerPokemonAttack(duplicate);
        int after=owner.getInventory().getNonEquipmentItems().stream().filter(stack->ModItems.SOULS.values().stream().anyMatch(item->stack.is(item.get()))).mapToInt(ItemStack::getCount).sum();
        check(after==collected,"repeated attacks cannot duplicate the reward");
        owner.discard();h.succeed();
    }

    public static void spawnEggEncounterCreditsLethalBlowToCompanion(GameTestHelper h) {
        floor(h);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature attacker=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(5,1,5));
        MinemonCreature wild=h.spawn(ModEntities.SPECIES.get("charmander").get(),BlockPos.containing(8,1,5));
        attacker.tame(owner);attacker.setOwnerUUID(owner.getUUID());wild.setHealth(1.0F);
        WildEncounterManager.registerSpawnEggEncounter(wild,owner);
        int oldLevel=attacker.getPokemonLevel(),oldXp=attacker.getPokemonExperience();
        int oldTrainerLevel=PokecPlayerData.trainerLevel(owner);
        double oldTrainerXp=PokecPlayerData.trainerXp(owner);
        int rewardHalfUnits=br.com.petrickfaria.minemon.entity.PokemonProgression.xpRewardHalfUnitsForWildRarity(
                wild.getPokemonRarity(),br.com.petrickfaria.minemon.config.MinemonConfig.POKEMON_XP_PER_ZOMBIE.get());
        check(WildEncounterManager.enterDowned(wild,attacker.damageSources().mobAttack(attacker)),"lethal companion hit downs an owned spawn-egg encounter");
        check(wild.getPersistentData().getBooleanOr("MinemonCompanionXpHandled", false),"spawn-egg lethal blow is recorded by the exactly-once XP handler");
        check(attacker.getPokemonLevel()>oldLevel||attacker.getPokemonExperience()>oldXp,
                "spawn-egg lethal blow awards rarity-scaled Pokémon XP");
        check(PokecPlayerData.trainerLevel(owner)>oldTrainerLevel||PokecPlayerData.trainerXp(owner)>oldTrainerXp,
                "trainer receives the additional ten percent share");
        double awardedTrainerXp=PokecPlayerData.trainerXp(owner);
        int awardedLevel=attacker.getPokemonLevel(),awardedXp=attacker.getPokemonExperience();
        WildEncounterManager.awardCompanionExperience(wild,attacker.damageSources().mobAttack(attacker));
        check(attacker.getPokemonLevel()==awardedLevel&&attacker.getPokemonExperience()==awardedXp,"the same encounter cannot award companion XP twice");
        check(PokecPlayerData.trainerXp(owner)==awardedTrainerXp,"the same encounter cannot award trainer XP twice");
        attacker.discard();wild.discard();owner.discard();h.succeed();
    }

    public static void masterBallStoresWildEncounterWithoutDomesticatingIt(GameTestHelper h) {
        floor(h);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature wild=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(8,1,5));
        wild.getPersistentData().putBoolean("MinemonWildEncounter",true);
        wild.getPersistentData().store("MinemonEncounterOwner", net.minecraft.core.UUIDUtil.CODEC,UUID.randomUUID());
        wild.getPersistentData().putString("MinemonEncounterState","active");
        wild.setCustomName(net.minecraft.network.chat.Component.literal("Stored Wild Pokémon"));
        wild.setHealth(3.0F);
        ItemStack ball=new ItemStack(ModItems.MASTER_BALL.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND,ball);
        var result=ModItems.MASTER_BALL.get().interactLivingEntity(ball,owner,wild,InteractionHand.MAIN_HAND);
        var stored=PokeballItem.readStoredEntity(owner.getMainHandItem());
        check(result.consumesAction()&&stored!=null,"Master Ball stores a wild encounter without conventional capture rolls");
        var forgeData=stored.entityData().getCompoundOrEmpty("NeoForgeData");
        check(forgeData.getBooleanOr("MinemonWildEncounter", false)
                &&forgeData.getStringOr("MinemonEncounterState", "").equals("active"),
                "Master Ball preserves wild encounter state in entity NBT");
        check(stored.entityData().getBooleanOr("Tame", false)==false,
                "stored wild encounter remains untamed in the saved entity data");
        var releaseHit=new BlockHitResult(Vec3.atCenterOf(h.absolutePos(BlockPos.containing(5,0,5))),
                net.minecraft.core.Direction.UP,h.absolutePos(BlockPos.containing(5,0,5)),false);
        var release=ModItems.MASTER_BALL.get().useOn(new net.minecraft.world.item.context.UseOnContext(
                owner,InteractionHand.MAIN_HAND,releaseHit));
        var restored=h.getLevel().getEntitiesOfClass(MinemonCreature.class,
                net.minecraft.world.phys.AABB.encapsulatingFullBlocks(h.absolutePos(BlockPos.containing(3,1,3)),h.absolutePos(BlockPos.containing(12,5,8))),
                entity->entity.hasCustomName()&&entity.getCustomName().getString().equals("Stored Wild Pokémon"));
        check(release.consumesAction()&&restored.size()==1
                &&!restored.get(0).isTame()
                &&restored.get(0).getPersistentData().getBooleanOr("MinemonWildEncounter", false),
                "released Master Ball restores the wild encounter without domesticating it");
        owner.discard();h.succeed();
    }

    public static void ordinaryMobKillAwardsCompanionAndTrainerExperienceOnce(GameTestHelper h) {
        floor(h);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature attacker=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(5,1,5));
        var zombie=h.spawn(net.minecraft.world.entity.EntityType.ZOMBIE,BlockPos.containing(8,1,5));
        attacker.tame(owner);attacker.setOwnerUUID(owner.getUUID());
        int expected=zombie.getExperienceReward((net.minecraft.server.level.ServerLevel)zombie.level(),null);
        WildEncounterManager.awardCompanionExperience(zombie,attacker.damageSources().mobAttack(attacker));
        check(zombie.getPersistentData().getBooleanOr("MinemonCompanionXpHandled", false),"ordinary mob XP award is marked exactly once");
        check(expected<=0||(attacker.getPokemonLevel()>1||attacker.getPokemonExperience()>0),
                "companion receives ordinary mob XP");
        double expectedTrainer=Math.max(0,expected)*0.1D;
        check(Math.abs(PokecPlayerData.trainerXp(owner)-expectedTrainer)<1.0E-9D,
                "trainer receives exactly ten percent of ordinary mob XP");
        double before=PokecPlayerData.trainerXp(owner);
        WildEncounterManager.awardCompanionExperience(zombie,attacker.damageSources().mobAttack(attacker));
        check(PokecPlayerData.trainerXp(owner)==before,"duplicate mob death handling does not award trainer XP twice");
        owner.discard();zombie.discard();attacker.discard();h.succeed();
    }

    public static void encounterCapsMatchRequestedLimits(GameTestHelper h) {
        check(WildEncounterManager.MAX_ACTIVE==25,"active encounter cap is twenty-five");
        check(WildEncounterManager.MAX_DOWNED==10,"downed encounter cap is ten");
        h.succeed();
    }

    public static void captureCommitsOnlyAfterTheBallAnimationCompletes(GameTestHelper h) {
        floor(h);
        ServerPlayer owner=player(h,h.absolutePos(BlockPos.containing(7,1,5)));
        MinemonCreature wild=h.spawn(ModEntities.SPECIES.get("bulbasaur").get(),BlockPos.containing(8,1,5));
        var data=wild.getPersistentData();data.putBoolean("MinemonWildEncounter",true);
        data.store("MinemonEncounterOwner", net.minecraft.core.UUIDUtil.CODEC,owner.getUUID());data.putString("MinemonEncounterState","downed");
        wild.setWildEncounter(true);wild.setWildEncounterOwner(owner.getUUID());wild.setEncounterDowned(true);
        WildEncounterManager.markCapturePending(wild);
        check(CaptureBallProjectile.launch((net.minecraft.server.level.ServerLevel)h.getLevel(),owner,wild,true,false,false,InteractionHand.MAIN_HAND),"capture animation projectile should spawn");
        check(WildEncounterManager.isDowned(wild)&&!wild.isTame()&&!wild.isRemoved(),"capture must remain uncommitted during the ball animation");
        h.runAfterDelay(65,()->{
            check(wild.isRemoved(),"successful capture removes the wild only after animation completion");
            check(PokeballItem.isOccupied(owner.getMainHandItem()),"completed capture delivers one occupied Pokébola to the source slot");
            check(PokeballItem.readStoredEntity(owner.getMainHandItem())!=null,"the delivered ball contains the captured Pokémon");
            owner.discard();h.succeed();
        });
    }

    private PokecGameTests(){}
}
