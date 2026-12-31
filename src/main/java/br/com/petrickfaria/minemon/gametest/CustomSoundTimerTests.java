package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.gametest.framework.GameTestHelper;
import java.util.UUID;


public final class CustomSoundTimerTests {

    public static void createsFoldersFromNationalDex(GameTestHelper helper) {
        try {
            br.com.petrickfaria.minemon.sound.CustomSoundFolders.createAll();
            var root = br.com.petrickfaria.minemon.sound.CustomSoundFolders.root();
            try (var folders = java.nio.file.Files.list(root)) {
                long count = folders.filter(path -> java.nio.file.Files.isDirectory(path, java.nio.file.LinkOption.NOFOLLOW_LINKS)).count();
                long expected = br.com.petrickfaria.minemon.entity.SpeciesDefinitions.ALL.size();
                if (count != expected) helper.fail("expected " + expected + " folders, found " + count);
            }
            for (var definition : br.com.petrickfaria.minemon.entity.SpeciesDefinitions.ALL.values()) {
                var path = br.com.petrickfaria.minemon.sound.CustomSoundFolders.folder(definition);
                if (!java.nio.file.Files.isDirectory(path, java.nio.file.LinkOption.NOFOLLOW_LINKS))
                    helper.fail("missing directory for National Pokédex #" + definition.nationalPokedexNumber() + ": " + path.getFileName());
            }
            helper.succeed();
        } catch (Exception failure) { helper.fail("folder setup failed: " + failure); }
    }

    public static void customSoundIntervalsStayBetweenOneAndFiveMinutes(GameTestHelper helper) {
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            helper.setBlock(BlockPos.containing(x, 3, z), Blocks.STONE);
            for (int y = 4; y <= 8; y++) helper.setBlock(BlockPos.containing(x, y, z), Blocks.AIR);
        }
        helper.getLevel().setDayTime(1000);
        MinemonCreature first = helper.spawn(ModEntities.BULBASAUR.get(), BlockPos.containing(5, 4, 5));
        MinemonCreature second = helper.spawn(ModEntities.BULBASAUR.get(), BlockPos.containing(8, 4, 5));
        first.setSleeping(true);
        helper.runAfterDelay(2, () -> {
            int firstDelay = first.customSoundTicksForValidation();
            int secondDelay = second.customSoundTicksForValidation();
            if (firstDelay < 18 || firstDelay > 200 || secondDelay < 18 || secondDelay > 200)
                helper.fail("entities loaded during daytime need independent 20..200 tick dawn delays");
            if (!first.customSoundDayActiveForValidation() || !second.customSoundDayActiveForValidation())
                helper.fail("daytime entities must have an active scheduler, including sleeping Pokémon");

            first.setSleeping(true);
            first.resetCustomSoundTimerAndPlay();
            if (!first.isSleeping()) helper.fail("custom playback must not wake an already sleeping Pokémon");
            if (!withinOneToFiveMinutes(first.customSoundTicksForValidation()))
                helper.fail("daytime click must cancel the dawn delay and choose 1200..6000 ticks");
            second.setCustomSoundTicksForValidation(1);
            helper.runAfterDelay(2, () -> {
                if (!withinIntervalAfterTwoTicks(first.customSoundTicksForValidation())
                        || !withinIntervalAfterTwoTicks(second.customSoundTicksForValidation()))
                    helper.fail("automatic playback and interaction reset must leave timers in the 1200..6000 tick range");

                second.setCustomSoundTicksForValidation(1);
                helper.runAfterDelay(2, () -> {
                    if (!withinIntervalAfterTwoTicks(second.customSoundTicksForValidation()))
                        helper.fail("a new 3..5 minute interval must be selected after every automatic playback");
                    helper.getLevel().setDayTime(18000);
                    MinemonCreature loadedAtNight = helper.spawn(ModEntities.SPECIES.get("pikachu").get(), BlockPos.containing(11, 4, 5));
                    helper.runAfterDelay(2, () -> {
                        if (first.customSoundTicksForValidation() != 0 || second.customSoundTicksForValidation() != 0)
                            helper.fail("night must suspend and discard both pending timers");
                        if (loadedAtNight.customSoundTicksForValidation() != 0 || loadedAtNight.customSoundDayActiveForValidation())
                            helper.fail("entities loaded during night must not schedule custom sounds");
                        second.resetCustomSoundTimerAndPlay();
                        if (second.customSoundTicksForValidation() != 0)
                            helper.fail("nighttime click must not schedule or play custom audio");

                        helper.getLevel().setDayTime(1000);
                        helper.runAfterDelay(2, () -> {
                            if (first.customSoundTicksForValidation() < 18 || first.customSoundTicksForValidation() > 200
                                    || second.customSoundTicksForValidation() < 18 || second.customSoundTicksForValidation() > 200
                                    || loadedAtNight.customSoundTicksForValidation() < 18 || loadedAtNight.customSoundTicksForValidation() > 200)
                                helper.fail("dawn after night must schedule fresh randomized delays");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    public static void onlySuccessfulRecoveryOrBreedingCanTriggerManualSound(GameTestHelper helper) {
        helper.getLevel().setWeatherParameters(6000, 0, false, false);
        helper.getLevel().setDayTime(1000);
        helper.runAfterDelay(2, () -> verifyRecoverySound(helper));
    }

    private static void verifyRecoverySound(GameTestHelper helper) {
        MinemonCreature creature = helper.spawn(ModEntities.BULBASAUR.get(), BlockPos.containing(5, 1, 5));
        float initialHealth = creature.getHealth();
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "MinemonSoundTester"),net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "MinemonSoundConnection")).connection;
        player.setGameMode(GameType.SURVIVAL);
        player.snapTo(7.5D, 1.0D, 5.5D, 0.0F, 0.0F);
        helper.getLevel().addNewPlayer(player);

        creature.setCustomSoundTicksForValidation(1);
        NeoForge.EVENT_BUS.post(new AttackEntityEvent(player, creature));
        if (creature.customSoundTicksForValidation() != 1 || creature.getHealth() != initialHealth)
            helper.fail("left-click attack event must not play custom audio, reset its timer, or change damage");

        var offHand = new PlayerInteractEvent.EntityInteract(player, InteractionHand.OFF_HAND, creature);
        NeoForge.EVENT_BUS.post(offHand);
        if (offHand.isCanceled() || creature.customSoundTicksForValidation() != 1)
            helper.fail("off-hand right-click must not cancel interaction or trigger a duplicate sound");

        var mainHand = new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, creature);
        NeoForge.EVENT_BUS.post(mainHand);
        int resetTicks = creature.customSoundTicksForValidation();
        if (mainHand.isCanceled() || resetTicks != 1)
            helper.fail("a generic main-hand interaction must not play a sound or reset the natural timer");
        if (creature.getHealth() != initialHealth)
            helper.fail("right-clicking must not damage the Pokémon");

        creature.tame(player);
        creature.setHealth(initialHealth - 1.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND,
                br.com.petrickfaria.minemon.registry.ModItems.TREATS
                        .get(br.com.petrickfaria.minemon.item.PokemonTreatType.GRASS).get().getDefaultInstance());
        creature.mobInteract(player, InteractionHand.MAIN_HAND);
        if (creature.getHealth() <= initialHealth - 1.0F || creature.customSoundTicksForValidation() != 1)
            helper.fail("a living Pokémon's healing treat must heal without forcing a manual sound");

        creature.die(creature.damageSources().generic());
        if (!creature.isDefeated()) helper.fail("the recovery fixture must enter the defeated state");
        player.setItemInHand(InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(
                        br.com.petrickfaria.minemon.registry.ModItems.TREATS
                                .get(br.com.petrickfaria.minemon.item.PokemonTreatType.GRASS).get(), 64));
        int recoveryTreats = 0;
        while (creature.isDefeated() && recoveryTreats++ < 64) {
            creature.mobInteract(player, InteractionHand.MAIN_HAND);
            if (creature.isDefeated() && creature.customSoundTicksForValidation() != 1)
                helper.fail("recovery treats must not play sound before the Pokémon is revived");
        }
        if (creature.isDefeated() || !withinOneToFiveMinutes(creature.customSoundTicksForValidation()))
            helper.fail("expected the daytime scheduler after successful recovery, defeated=" + creature.isDefeated()
                    + " daytime=" + creature.isCustomSoundDaytime() + " ticks=" + creature.customSoundTicksForValidation());

        player.discard();
        helper.succeed();
    }

    private static boolean withinOneToFiveMinutes(int ticks) {
        return ticks >= 1200 && ticks <= 6000;
    }

    private static boolean withinIntervalAfterTwoTicks(int ticks) {
        return ticks >= 1198 && ticks <= 6000;
    }

    private CustomSoundTimerTests() {}
}
