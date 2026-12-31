package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.item.PokemonTreatItem;
import br.com.petrickfaria.minemon.item.PokeballItem;
import br.com.petrickfaria.minemon.item.PokemonBallLedger;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import br.com.petrickfaria.minemon.pokec.PokecPlayerData;
import br.com.petrickfaria.minemon.pokec.TrainerProgression;
import net.minecraft.world.item.ItemStack;
import br.com.petrickfaria.minemon.item.PokemonTreatType;
import br.com.petrickfaria.minemon.pokec.PokemonTreatTypes;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.entity.BreedingEggBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;


public final class PokemonTreatGameTests {
    private static final Set<ServerPlayer> TEST_PLAYERS = new HashSet<>();
    @net.neoforged.bus.api.SubscribeEvent
    public static void tickPlayers(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {

        TEST_PLAYERS.removeIf(net.minecraft.world.entity.Entity::isRemoved);
        for (ServerPlayer player : TEST_PLAYERS) player.doTick();
    }
    private static void check(GameTestHelper h, boolean condition, String message) { if (!condition) h.fail(message); }
    private static void floor(GameTestHelper h) {
        for (int x=0;x<16;x++) for(int z=0;z<16;z++) {
            h.setBlock(BlockPos.containing(x,0,z), Blocks.STONE);
            for(int y=1;y<7;y++) h.setBlock(BlockPos.containing(x,y,z), Blocks.AIR);
        }
    }
    private static ServerPlayer player(GameTestHelper h, BlockPos pos, GameType mode) {
        ServerPlayer p = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(), "TreatTester"),net.minecraft.server.level.ClientInformation.createDefault());
        p.connection = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "TreatConnection")).connection;
        p.setGameMode(mode); p.tickCount=100;
        BlockPos at=h.absolutePos(pos); p.snapTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        h.getLevel().addNewPlayer(p); TEST_PLAYERS.add(p); return p;
    }
    private static MinemonCreature spawn(GameTestHelper h, String slug, BlockPos pos) {
        return h.spawn(ModEntities.SPECIES.get(slug).get(), pos);
    }
    private static void tame(MinemonCreature mob, ServerPlayer owner) { mob.tame(owner); mob.setOrderedToSit(false); }

    public static void allSeventeenTreatItemsAndModernTypeOverrides(GameTestHelper h) {
        check(h, ModItems.TREATS.size()==18, "Exactly 18 treats must be registered");
        for (PokemonTreatType type : PokemonTreatType.values()) {
            var item=ModItems.TREATS.get(type).get();
            var id=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            check(h, id!=null && id.getNamespace().equals("minemon") && id.getPath().equals(type.itemId()), "Wrong treat registry id for "+type);
            check(h, item.getDefaultInstance().getMaxStackSize()==64, "Treats must stack to 64: "+type);
            check(h, item instanceof PokemonTreatItem, "Treat must carry its type: "+type);
        }
        check(h, PokemonTreatTypes.accepts("charizard","fire")&&PokemonTreatTypes.accepts("charizard","flying"), "Both modern Charizard types must match");
        check(h, PokemonTreatTypes.accepts("gengar","ghost")&&PokemonTreatTypes.accepts("gengar","poison"), "Both Gengar types must match");
        check(h, PokemonTreatTypes.accepts("gyarados","water")&&PokemonTreatTypes.accepts("gyarados","flying"), "Both Gyarados types must match");
        check(h, PokemonTreatTypes.accepts("pidgey","normal")&&PokemonTreatTypes.accepts("pidgey","flying"), "Pidgey must accept treats for both its Normal and Flying types");
        check(h, PokemonTreatTypes.accepts("clefairy","fairy")&&PokemonTreatTypes.accepts("jigglypuff","fairy")&&PokemonTreatTypes.accepts("mrmime","fairy"), "Modern Fairy types must match");
        check(h, PokemonTreatTypes.accepts("magnemite","steel")&&PokemonTreatTypes.accepts("magneton","steel"), "Modern Steel types must match");
        check(h, PokemonTreatTypes.accepts("bulbasaur","grass")&&PokemonTreatTypes.accepts("oddish","grass"), "Grass treats must match Grass Pokémon");
        check(h, !PokemonTreatTypes.accepts("bulbasaur","fire"), "Incompatible types must not match");
        h.succeed();
    }

    public static void compatibleGrassTreatTamesAndBoneDoesNot(GameTestHelper h) {
        floor(h);
        var tameArena=net.minecraft.world.phys.AABB.encapsulatingFullBlocks(h.absolutePos(BlockPos.ZERO),h.absolutePos(BlockPos.containing(16,12,16))).inflate(16);
        h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,tameArena,
            candidate->candidate.getType().getCategory()==net.minecraft.world.entity.MobCategory.MONSTER)
            .forEach(net.minecraft.world.entity.Entity::discard);
        ServerPlayer owner=player(h,BlockPos.containing(3,1,3),GameType.SURVIVAL);
        MinemonCreature bulbasaur=spawn(h,"bulbasaur",BlockPos.containing(5,1,5));
        try (var ignored=GameTestCommonConfig.isolate()) {
            br.com.petrickfaria.minemon.config.MinemonConfig.TAME_CHANCE_PERCENT.set(100);
            br.com.petrickfaria.minemon.config.MinemonConfig.SPEC.afterReload();
            check(h,br.com.petrickfaria.minemon.config.MinemonConfig.TAME_CHANCE_PERCENT.get()==100,
                    "The guaranteed-taming fixture must retain 100% after a config cache reload");
            var bone=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE,2);
            owner.setItemInHand(InteractionHand.MAIN_HAND,bone);
            bulbasaur.mobInteract(owner,InteractionHand.MAIN_HAND);
            check(h,!bulbasaur.isTame()&&bone.getCount()==2,"Bone must not tame or be consumed");
            var grass=ModItems.TREATS.get(PokemonTreatType.GRASS).get().getDefaultInstance();
            owner.setItemInHand(InteractionHand.MAIN_HAND,grass);
            int configuredChance=br.com.petrickfaria.minemon.config.MinemonConfig.TAME_CHANCE_PERCENT.get();
            bulbasaur.mobInteract(owner,InteractionHand.MAIN_HAND);
            check(h,bulbasaur.isTame()&&owner.getUUID().equals(bulbasaur.getOwnerUUID()),
                "Compatible grass treat must tame and assign owner; chanceBefore="+configuredChance
                +" chanceAfter="+br.com.petrickfaria.minemon.config.MinemonConfig.TAME_CHANCE_PERCENT.get()
                +" target="+bulbasaur.getTarget()+" active="+br.com.petrickfaria.minemon.pokec.ActivePokemonData.get(h.getLevel()).count(owner.getUUID())
                +" health="+bulbasaur.getHealth()+" stack="+grass);
            check(h,grass.isEmpty(),"Successful treat taming consumes one treat");
        }
        h.succeed();
    }

    public static void treatHealsOnlyCompatibleOwnedPokemonAndConsumesOne(GameTestHelper h) {
        floor(h); ServerPlayer owner=player(h,BlockPos.containing(3,1,3),GameType.SURVIVAL);
        MinemonCreature charizard=spawn(h,"charizard",BlockPos.containing(5,1,5)); tame(charizard,owner);
        charizard.setHealth(10.0F);
        var fire=ModItems.TREATS.get(PokemonTreatType.FIRE).get().getDefaultInstance(); owner.setItemInHand(InteractionHand.MAIN_HAND,fire);
        charizard.mobInteract(owner,InteractionHand.MAIN_HAND);
        check(h, charizard.getHealth()==14.0F, "Fire treat must restore 4 health");
        check(h, fire.getCount()==0, "One valid survival use must consume one treat");
        var water=ModItems.TREATS.get(PokemonTreatType.AQUATIC).get().getDefaultInstance(); owner.setItemInHand(InteractionHand.MAIN_HAND,water);
        float health=charizard.getHealth(); charizard.mobInteract(owner,InteractionHand.MAIN_HAND);
        check(h, charizard.getHealth()==health&&water.getCount()==1, "An incompatible treat must have no effect and not be consumed");
        h.succeed();
    }

    public static void fullHealthTreatStartsBreedingWithoutConsumingInCreative(GameTestHelper h) {
        floor(h); ServerPlayer owner=player(h,BlockPos.containing(3,1,3),GameType.CREATIVE);
        MinemonCreature first=spawn(h,"charizard",BlockPos.containing(5,1,5)); tame(first,owner);
        var fire=ModItems.TREATS.get(PokemonTreatType.FIRE).get().getDefaultInstance(); owner.setItemInHand(InteractionHand.MAIN_HAND,fire);
        first.mobInteract(owner,InteractionHand.MAIN_HAND);
        check(h, first.isInLove(), "Compatible full-health adult should enter love mode");
        check(h, fire.getCount()==1, "Creative use must not consume the treat");
        MinemonCreature second=spawn(h,"metapod",BlockPos.containing(6,1,5)); tame(second,owner);
        var bug=ModItems.TREATS.get(PokemonTreatType.BUG).get().getDefaultInstance(); owner.setItemInHand(InteractionHand.MAIN_HAND,bug);
        second.mobInteract(owner,InteractionHand.MAIN_HAND);
        check(h,second.isInLove(),"A different species must accept its own compatible treat");
        check(h,bug.getCount()==1,"Creative use must not consume the second parent's treat");
        check(h, first.canMate(second), "Different species with the same owner and separate compatible treats should be able to mate");
        h.succeed();
    }

    public static void breedWithOneActivePokemon(GameTestHelper h) {
        floor(h);
        var level = h.getLevel();
        level.setDayTime(1000);
        var trainer = player(h, new BlockPos(5, 1, 3), GameType.SURVIVAL);
        UUID owner = trainer.getUUID();
        var roster = ActivePokemonData.get(level);
        PokecPlayerData.addTrainerXp(trainer, TrainerProgression.xpToNext(1));

        var partner = spawn(h, "squirtle", new BlockPos(7, 1, 5));
        tame(partner, trainer);
        var partnerBall = recall(h, trainer, partner);
        var capture = PokeballItem.readStoredEntity(partnerBall);
        check(h,level.getEntity(partner.getUUID()) == null && roster.count(owner) == 0,
                "The stored parent must leave the world before the active parent is created");
        var active = spawn(h, "charmander", new BlockPos(5, 1, 5));
        tame(active, trainer);
        active.setNoAi(true);
        active.setNoGravity(true);
        BlockPos origin = active.blockPosition();
        trainer.setItemInHand(InteractionHand.OFF_HAND, partnerBall);

        var fireTreat = new ItemStack(ModItems.TREATS.get(PokemonTreatType.FIRE).get(), 2);
        trainer.setItemInHand(InteractionHand.MAIN_HAND, fireTreat);
        trainer.interactOn(active, InteractionHand.MAIN_HAND);
        check(h,active.isInLove() && fireTreat.getCount() == 1, "Normal feeding prepares the active parent");
        trainer.setShiftKeyDown(true);
        trainer.interactOn(active, InteractionHand.MAIN_HAND);
        check(h,fireTreat.getCount() == 1 && active.isInLove() && nearbyEggs(level, origin).isEmpty(),
                "A treat for the active parent must not be consumed by an incompatible stored parent");

        var waterTreat = new ItemStack(ModItems.TREATS.get(PokemonTreatType.AQUATIC).get(), 2);
        trainer.setItemInHand(InteractionHand.MAIN_HAND, waterTreat);
        trainer.interactOn(active, InteractionHand.MAIN_HAND);
        check(h,roster.capturedCount(owner) == 2 && waterTreat.getCount() == 2 && nearbyEggs(level, origin).isEmpty(),
                "Breeding at the total capture limit must keep the treat, parents and slots intact");
        PokecPlayerData.addTrainerXp(trainer, TrainerProgression.xpToNext(2));

        // An unsuccessful placement must leave the stored parent's timer and the active parent's readiness intact.
        for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) level.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.AIR.defaultBlockState());
        trainer.interactOn(active, InteractionHand.MAIN_HAND);
        check(h,waterTreat.getCount() == 2 && active.isInLove() && nearbyEggs(level, origin).isEmpty(),
                "No safe placement means no cooldown, egg or treat consumption");
        for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++) level.setBlockAndUpdate(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState());

        trainer.interactOn(active, InteractionHand.MAIN_HAND);
        var eggs = nearbyEggs(level, origin);
        check(h,eggs.size() == 1 && waterTreat.getCount() == 1 && roster.count(owner) == 1
                && roster.capturedCount(owner) == 2 && level.getEntity(partner.getUUID()) == null,
                "One egg costs one additional treat without releasing the partner or consuming its ball");
        var egg = eggs.getFirst();
        var eggPos = egg.getBlockPos();
        String species = egg.species();
        check(h,owner.equals(egg.owner()) && (species.equals("charmander") || species.equals("squirtle"))
                && egg.remainingTicks() == 12000, "Egg must inherit a valid lineage and use the existing saved incubation time");
        var ledger = PokemonBallLedger.get(level);
        long now = level.getGameTime();
        var reloaded = PokemonBallLedger.load(ledger.save(new net.minecraft.nbt.CompoundTag()));
        int cooldown = active.getAge();
        check(h,cooldown > 0
                && reloaded.body(capture.identity(), capture.token(), now).getIntOr("Age", 0) == cooldown
                && reloaded.body(capture.identity(), capture.token(), now + cooldown).getIntOr("Age", -1) == 0,
                "Both parents must cool down and the stored timer must persist in world data");

        trainer.setItemInHand(InteractionHand.OFF_HAND, partnerBall.copy());
        active.setAge(0);
        active.setInLove(trainer);
        trainer.interactOn(active, InteractionHand.MAIN_HAND);
        check(h,waterTreat.getCount() == 1 && nearbyEggs(level, origin).size() == 1,
                "A copied ball must share the authoritative cooldown and produce no extra egg");
        trainer.setItemInHand(InteractionHand.OFF_HAND, partnerBall);
        trainer.setShiftKeyDown(false);
        active.resetLove();
        active.setAge(cooldown);

        // A capture after laying the egg can fill the remaining space. Hatching must check both limits.
        var wild = spawn(h, "pidgey", new BlockPos(8, 1, 5));
        var master = new ItemStack(ModItems.MASTER_BALL.get());
        trainer.setItemInHand(InteractionHand.MAIN_HAND, master);
        check(h,master.getItem().interactLivingEntity(master, trainer, wild, InteractionHand.MAIN_HAND).consumesAction(),
                "Fill the last capture slot with a stored wild Pokémon");
        var extra = trainer.getMainHandItem();
        egg.initialize(species, owner, 1);
        h.runAfterDelay(5, () -> {
            check(h,level.getBlockEntity(eggPos) == egg && egg.remainingTicks() == 0 && roster.count(owner) == 1,
                    "Ready incubation cannot introduce a second active Pokémon");
            var activeBall = recall(h, trainer, active);
            trainer.getInventory().placeItemBackInInventory(activeBall);
        });
        h.runAfterDelay(25, () -> {
            check(h,level.getBlockEntity(eggPos) == egg && roster.count(owner) == 0 && roster.capturedCount(owner) == 3,
                    "After recall a full capture roster still blocks hatching");
            check(h,PokeballItem.destroyStored(extra, level), "Free one capture slot");
        });
        h.runAfterDelay(50, () -> {
            check(h,level.getBlockState(eggPos).isAir() && roster.count(owner) == 1 && roster.capturedCount(owner) == 3,
                    "Exactly one hatchling appears only when both slots are free");
            check(h,level.getEntity(partner.getUUID()) == null && PokeballItem.isOccupied(trainer.getOffhandItem()),
                    "The second parent remains stored through incubation");
            trainer.discard();
            h.succeed();
        });
    }

    private static ItemStack recall(GameTestHelper h, ServerPlayer owner, MinemonCreature pokemon) {
        var ball = new ItemStack(ModItems.POKEBALL.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, ball);
        check(h,ball.getItem().interactLivingEntity(ball, owner, pokemon, InteractionHand.MAIN_HAND).consumesAction(),
                "Recall owned Pokémon to its ball");
        return owner.getMainHandItem();
    }

    private static List<BreedingEggBlockEntity> nearbyEggs(net.minecraft.server.level.ServerLevel level, BlockPos origin) {
        var eggs = new ArrayList<BreedingEggBlockEntity>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-2, 0, -2), origin.offset(2, 2, 2)))
            if (level.getBlockEntity(pos) instanceof BreedingEggBlockEntity egg) eggs.add(egg);
        return eggs;
    }

    public static void successfulBreedingCreatesOneOwnedIncubatingEggWithCooldown(GameTestHelper h) {
        floor(h); ServerPlayer owner=player(h,BlockPos.containing(3,1,3),GameType.SURVIVAL);
        MinemonCreature first=spawn(h,"charizard",BlockPos.containing(5,1,5)); tame(first,owner);
        MinemonCreature second=spawn(h,"blastoise",BlockPos.containing(7,1,5)); tame(second,owner);
        first.setInLove(owner); second.setInLove(owner);
        check(h,first.canMate(second),"Different evolution lines owned by the same player should be compatible");
        first.spawnChildFromBreeding(h.getLevel(),second);
        BlockPos eggPos=null;
        BlockPos origin=first.blockPosition();
        for(BlockPos candidate:BlockPos.betweenClosed(origin.offset(-3,0,-3),origin.offset(3,1,3)))
            if(h.getLevel().getBlockState(candidate).is(ModBlocks.BREEDING_EGG.get())){eggPos=candidate.immutable();break;}
        check(h,eggPos!=null,"One cross-species breeding event must create one physical egg instead of a baby entity");
        BlockPos eggPosition=eggPos==null?origin:eggPos;
        var blockEntity=eggPos==null?null:h.getLevel().getBlockEntity(eggPos);
        if(!(blockEntity instanceof BreedingEggBlockEntity egg)){h.fail("Physical breeding egg must have persistent incubation data");return;}
        String babySpecies=egg.species();
        check(h, babySpecies.equals("charmander")||babySpecies.equals("squirtle"),"Charizard and Blastoise must produce only their initial forms");
        check(h,owner.getUUID().equals(egg.owner()), "Incubating egg must preserve the parents' owner");
        check(h,egg.remainingTicks()==12_000,"New breeding eggs must incubate for exactly 12000 effective ticks");
        List<MinemonCreature> babies=h.getLevel().getEntitiesOfClass(MinemonCreature.class, first.getBoundingBox().inflate(8), MinemonCreature::isBaby);
        check(h,babies.isEmpty(),"Breeding must not spawn a baby Pokémon alongside the egg");
        check(h, first.getAge()==6000&&second.getAge()==6000, "Adult cooldown should default to 6000 ticks");
        check(h, !first.canMate(second), "Adults on cooldown must not breed again");
        check(h,h.getLevel().getFluidState(eggPosition).isEmpty()
                &&h.getLevel().getBlockState(eggPosition.below()).isFaceSturdy(h.getLevel(),eggPosition.below(),net.minecraft.core.Direction.UP),
                "Physical egg must be centered on a dry, supported floor position");
        egg.initialize(babySpecies,owner.getUUID(),2);
        var hatchArea = first.getBoundingBox().inflate(8);
        h.runAfterDelay(4,()->{
            check(h,h.getLevel().getBlockEntity(eggPosition)==egg,"Egg must wait while an active slot is occupied");
            br.com.petrickfaria.minemon.pokec.PokecPlayerData.addTrainerXp(owner, 10000);
            for (var parent : java.util.List.of(first, second)) {
                var ball = new net.minecraft.world.item.ItemStack(ModItems.POKEBALL.get());
                owner.setItemInHand(InteractionHand.MAIN_HAND, ball);
                check(h, ball.getItem().interactLivingEntity(ball, owner, parent, InteractionHand.MAIN_HAND).consumesAction(),
                        "Recall the parents before hatching");
            }
        });
        h.runAfterDelay(30,()->{
            List<MinemonCreature> hatched=h.getLevel().getEntitiesOfClass(MinemonCreature.class,hatchArea,
                    pokemon->pokemon.getSpeciesSlug().equals(babySpecies));
            check(h,!h.getLevel().getBlockState(eggPosition).is(ModBlocks.BREEDING_EGG.get()),"Egg block must disappear after incubation");
            check(h,hatched.size()==1&&!hatched.get(0).isBaby()&&owner.getUUID().equals(hatched.get(0).getOwnerUUID()),
                    "Egg must hatch once into one owned adult of the selected initial species");
            h.succeed();
        });
    }

    public static void differentOwnersAndMythicalsCannotBreed(GameTestHelper h) {
        floor(h); ServerPlayer one=player(h,BlockPos.containing(2,1,2),GameType.SURVIVAL); ServerPlayer two=player(h,BlockPos.containing(3,1,2),GameType.SURVIVAL);
        MinemonCreature owned=spawn(h,"pikachu",BlockPos.containing(5,1,5)); tame(owned,one); owned.setInLove(one);
        MinemonCreature otherOwner=spawn(h,"charizard",BlockPos.containing(6,1,5)); tame(otherOwner,two); otherOwner.setInLove(two);
        check(h, !owned.canMate(otherOwner), "Different species belonging to different owners must not breed");
        MinemonCreature mewtwo=spawn(h,"mewtwo",BlockPos.containing(8,1,5)); tame(mewtwo,one); mewtwo.setInLove(one);
        MinemonCreature mewtwoPartner=spawn(h,"mewtwo",BlockPos.containing(9,1,5)); tame(mewtwoPartner,one); mewtwoPartner.setInLove(one);
        check(h, !mewtwo.canMate(mewtwoPartner), "Mewtwo must remain excluded from breeding");
        MinemonCreature mew=spawn(h,"mew",BlockPos.containing(10,1,5)); tame(mew,one); mew.setInLove(one);
        MinemonCreature mewPartner=spawn(h,"mew",BlockPos.containing(11,1,5)); tame(mewPartner,one); mewPartner.setInLove(one);
        check(h,!mew.canMate(mewPartner),"Mew must remain excluded from breeding");
        MinemonCreature articuno=spawn(h,"articuno",BlockPos.containing(12,1,5)); tame(articuno,one); articuno.setInLove(one);
        MinemonCreature articunoPartner=spawn(h,"articuno",BlockPos.containing(13,1,5)); tame(articunoPartner,one); articunoPartner.setInLove(one);
        check(h,!articuno.canMate(articunoPartner),"Legendary birds must remain excluded from breeding");
        h.succeed();
    }
    private PokemonTreatGameTests() {}
}
