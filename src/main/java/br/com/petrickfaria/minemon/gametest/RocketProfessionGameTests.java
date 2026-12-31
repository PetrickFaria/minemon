package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.registry.ModItems;
import br.com.petrickfaria.minemon.registry.ModVillagers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;


public final class RocketProfessionGameTests {
    private static void check(GameTestHelper helper, boolean value, String message) {
        if (!value) helper.fail(message);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            helper.setBlock(BlockPos.containing(x, 0, z), Blocks.STONE);
            for (int y = 1; y < 7; y++) helper.setBlock(BlockPos.containing(x, y, z), Blocks.AIR);
        }
    }

    private static Villager unemployed(GameTestHelper helper, BlockPos position) {
        Villager villager = helper.spawn(EntityType.VILLAGER, position);
        villager.setVillagerData(villager.getVillagerData().withType(villager.registryAccess(),VillagerType.PLAINS)
                .withProfession(villager.registryAccess(),VillagerProfession.NONE));
        return villager;
    }

    private static void awaitProfession(GameTestHelper helper, Villager villager, BlockPos workstation, int remaining) {
        if (villager.getVillagerData().profession().value() == ModVillagers.ROCKET.get()) {
            var jobSite = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE);
            check(helper, jobSite.isPresent() && jobSite.get().pos().equals(workstation),
                    "Rocket profession must retain the claimed workstation POI; jobSite=" + jobSite
                            + ", potential=" + villager.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE));
            check(helper, villager.getOffers().isEmpty(), "Rocket villagers must have no trade offers in this version");
            CompoundTag saved = new CompoundTag();
            saved.merge(FixtureData.write(villager));
            Villager reloaded = EntityType.VILLAGER.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            check(helper, reloaded != null, "vanilla villager must be constructible for the persistence check");
            FixtureData.read(reloaded,saved);
            check(helper, reloaded.getVillagerData().profession().value() == ModVillagers.ROCKET.get(),
                    "Rocket profession must survive vanilla villager NBT save/load");
            helper.succeed();
            return;
        }
        if (remaining <= 0) {
            helper.fail("adult unemployed villager did not naturally claim the accessible Rocket workstation; profession="
                    + villager.getVillagerData().profession().value() + ", jobSite="
                    + villager.getBrain().getMemory(MemoryModuleType.JOB_SITE)
                    + ", potentialJobSite=" + villager.getBrain().getMemory(MemoryModuleType.POTENTIAL_JOB_SITE)
                    + ", villagerPos=" + villager.position()
                    + ", station=" + workstation
                    + ", navigationDone=" + villager.getNavigation().isDone()
                    + ", navigationTarget=" + villager.getNavigation().getTargetPos()
                    + ", baby=" + villager.isBaby()
                    + ", villagerAiDisabled=" + villager.isNoAi()
                    + ", activeActivity=" + villager.getBrain().getActiveNonCoreActivity());
            return;
        }
        helper.runAfterDelay(10, () -> awaitProfession(helper, villager, workstation, remaining - 10));
    }

    public static void adultUnemployedVillagerClaimsRocketWorkstationNaturally(GameTestHelper helper) {
        floor(helper);
        // Keep the vanilla villager inside the prepared POI acquisition arena.
        // Without the boundary, random idle wandering can take it beyond the
        // prepared floor and outside the workstation-search area (observed in CI).
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            if (x == 0 || x == 15 || z == 0 || z == 15) {
                for (int y = 1; y <= 3; y++) helper.setBlock(BlockPos.containing(x, y, z), Blocks.STONE);
            }
        }
        helper.getLevel().setDayTime(5000L);
        BlockPos workstation = BlockPos.containing(6, 1, 6);
        helper.setBlock(workstation, ModBlocks.ROCKET_BLOCK.get());
        helper.setBlock(workstation.below(), Blocks.STONE);
        Villager villager = unemployed(helper, BlockPos.containing(6, 1, 8));
        BlockPos absoluteWorkstation = helper.absolutePos(workstation);
        helper.runAfterDelay(10, () -> {
            var poi = helper.getLevel().getPoiManager().getType(absoluteWorkstation);
            check(helper, poi.isPresent() && poi.get().value() == ModVillagers.ROCKET_POI.get(),
                    "Rocket block state must be indexed as the registered Rocket POI; found " + poi);
            awaitProfession(helper, villager, absoluteWorkstation, 340);
        });
    }

    public static void oneStationIsNotClaimedByTwoVillagers(GameTestHelper helper) {
        floor(helper);
        helper.getLevel().setDayTime(5000L);
        BlockPos workstation = BlockPos.containing(6, 1, 6);
        helper.setBlock(workstation, ModBlocks.ROCKET_BLOCK.get());
        helper.setBlock(workstation.below(), Blocks.STONE);
        Villager first = unemployed(helper, BlockPos.containing(5, 1, 8));
        Villager second = unemployed(helper, BlockPos.containing(7, 1, 8));
        helper.runAfterDelay(300, () -> {
            List<Villager> rocketWorkers = List.of(first, second).stream()
                    .filter(v -> v.getVillagerData().profession().value() == ModVillagers.ROCKET.get()).toList();
            check(helper, rocketWorkers.size() == 1,
                    "a one-ticket Rocket POI must have exactly one owner; claimed=" + rocketWorkers.size());
            var claimed = rocketWorkers.get(0).getBrain().getMemory(MemoryModuleType.JOB_SITE);
            check(helper, claimed.isPresent() && claimed.get().pos().equals(helper.absolutePos(workstation)),
                    "the sole Rocket villager must remember this workstation");
            helper.succeed();
        });
    }

    private static void awaitStationRelease(GameTestHelper helper, Villager villager, BlockPos workstation, int remaining) {
        var jobSite = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (jobSite.isEmpty() || !jobSite.get().pos().equals(workstation)) {
            check(helper, helper.getLevel().getPoiManager().getType(workstation).isEmpty(),
                    "breaking the Rocket block must remove its registered POI");
            helper.succeed();
            return;
        }
        if (remaining <= 0) {
            helper.fail("vanilla villager brain retained a job-site memory after the Rocket workstation was removed: " + jobSite);
            return;
        }
        helper.runAfterDelay(10, () -> awaitStationRelease(helper, villager, workstation, remaining - 10));
    }

    public static void removingRocketBlockReleasesTheVanillaJobSiteMemory(GameTestHelper helper) {
        floor(helper);
        // Match the natural-claim fixture: keep random idle wandering inside
        // the prepared POI arena until the villager acquires its workstation.
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            if (x == 0 || x == 15 || z == 0 || z == 15) {
                for (int y = 1; y <= 3; y++) helper.setBlock(BlockPos.containing(x, y, z), Blocks.STONE);
            }
        }
        helper.getLevel().setDayTime(5000L);
        BlockPos workstation = BlockPos.containing(6, 1, 6);
        helper.setBlock(workstation, ModBlocks.ROCKET_BLOCK.get());
        helper.setBlock(workstation.below(), Blocks.STONE);
        Villager villager = unemployed(helper, BlockPos.containing(6, 1, 8));
        helper.runAfterDelay(10, () -> {
            if (villager.getVillagerData().profession().value() == ModVillagers.ROCKET.get()) {
                helper.setBlock(workstation, Blocks.AIR);
                awaitStationRelease(helper, villager, helper.absolutePos(workstation), 400);
                return;
            }
            awaitProfessionForRemoval(helper, villager, workstation, 350);
        });
    }

    private static void awaitProfessionForRemoval(GameTestHelper helper, Villager villager, BlockPos workstation, int remaining) {
        if (villager.getVillagerData().profession().value() == ModVillagers.ROCKET.get()) {
            helper.setBlock(workstation, Blocks.AIR);
            awaitStationRelease(helper, villager, helper.absolutePos(workstation), 400);
            return;
        }
        if (remaining <= 0) {
            helper.fail("villager did not claim the Rocket block before its station-removal test");
            return;
        }
        helper.runAfterDelay(10, () -> awaitProfessionForRemoval(helper, villager, workstation, remaining - 10));
    }

    public static void existingProfessionsBabiesAndNitwitsAreNotConverted(GameTestHelper helper) {
        floor(helper);
        helper.getLevel().setDayTime(5000L);
        BlockPos workstation = BlockPos.containing(6, 1, 6);
        BlockPos farmerWorkstation = BlockPos.containing(3, 1, 8);
        helper.setBlock(workstation, ModBlocks.ROCKET_BLOCK.get());
        helper.setBlock(workstation.below(), Blocks.STONE);
        helper.setBlock(farmerWorkstation, Blocks.COMPOSTER);
        Villager farmer = helper.spawn(EntityType.VILLAGER, BlockPos.containing(4, 1, 8));
        farmer.setVillagerData(farmer.getVillagerData().withProfession(farmer.registryAccess(),VillagerProfession.FARMER));
        // A traded farmer retains its profession even before its POI ticket is acquired.
        farmer.setVillagerXp(1);
        farmer.getBrain().setMemory(MemoryModuleType.JOB_SITE,
                net.minecraft.core.GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(farmerWorkstation)));
        Villager nitwit = helper.spawn(EntityType.VILLAGER, BlockPos.containing(6, 1, 9));
        nitwit.setVillagerData(nitwit.getVillagerData().withProfession(nitwit.registryAccess(),VillagerProfession.NITWIT));
        Villager baby = unemployed(helper, BlockPos.containing(8, 1, 8));
        baby.setBaby(true);
        helper.runAfterDelay(100, () -> {
            check(helper, farmer.getVillagerData().profession().value() != ModVillagers.ROCKET.get(),
                    "an existing profession must not be replaced by Rocket; actual="
                            + farmer.getVillagerData().profession().value());
            check(helper, nitwit.getVillagerData().profession().is(VillagerProfession.NITWIT),
                    "nitwits must never acquire a job-site profession");
            check(helper, baby.isBaby() && baby.getVillagerData().profession().is(VillagerProfession.NONE),
                    "villager babies must remain unemployed");
            helper.succeed();
        });
    }

    public static void inaccessibleRocketBlockIsNotClaimed(GameTestHelper helper) {
        floor(helper);
        helper.getLevel().setDayTime(5000L);
        BlockPos workstation = BlockPos.containing(5, 1, 5);
        for (int x = 3; x <= 7; x++) for (int y = 1; y <= 4; y++) {
            helper.setBlock(BlockPos.containing(x, y, 3), Blocks.STONE);
            helper.setBlock(BlockPos.containing(x, y, 7), Blocks.STONE);
        }
        for (int z = 3; z <= 7; z++) for (int y = 1; y <= 4; y++) {
            helper.setBlock(BlockPos.containing(3, y, z), Blocks.STONE);
            helper.setBlock(BlockPos.containing(7, y, z), Blocks.STONE);
        }
        helper.setBlock(workstation, ModBlocks.ROCKET_BLOCK.get());
        Villager villager = unemployed(helper, BlockPos.containing(5, 1, 9));
        helper.runAfterDelay(300, () -> {
            check(helper, villager.getVillagerData().profession().is(VillagerProfession.NONE),
                    "a Rocket workstation without an accessible path must not be claimed");
            check(helper, villager.getBrain().getMemory(MemoryModuleType.JOB_SITE).isEmpty(),
                    "an inaccessible workstation must not be stored as the villager's job-site memory");
            helper.succeed();
        });
    }

    public static void rocketBlockProfessionAndPoiAreRegistered(GameTestHelper helper) {
        BlockState state = ModBlocks.ROCKET_BLOCK.get().defaultBlockState();
        check(helper, state.isSolid(), "Rocket workstation must be a normal solid block");
        check(helper, ModItems.ROCKET_BLOCK.get().getDefaultInstance().is(ModBlocks.ROCKET_BLOCK.get().asItem()),
                "Rocket workstation must have its own inventory item");
        check(helper, net.minecraft.resources.Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "rocket")
                        .equals(net.minecraft.core.registries.BuiltInRegistries.POINT_OF_INTEREST_TYPE.getKey(ModVillagers.ROCKET_POI.get())),
                "Rocket point of interest must be registered under the Minemon Rocket key");
        check(helper, net.minecraft.resources.Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "rocket")
                        .equals(net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION.getKey(ModVillagers.ROCKET.get())),
                "Rocket profession must be registered under the Minemon Rocket key");
        helper.succeed();
    }

    private RocketProfessionGameTests() {}
}
