package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.block.PokecBlock;
import br.com.petrickfaria.minemon.menu.PokecScreen;
import br.com.petrickfaria.minemon.pokec.PokecPlayerData;
import br.com.petrickfaria.minemon.pokec.PokemonRegion;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;

/** Checks the real terminal, owner-scoped packets, and a second-process world reopen. */
final class PokecRegionsClientSmokeTest {
    private static final boolean REOPEN = Boolean.getBoolean("minemon.clientSmokeRegionsReopen");
    private static final int KANTO_COUNT = 48;
    private static final List<String> OTHER_SPECIES = List.of("chikorita", "treecko", "shinx", "snivy", "inkay", "cyclizar");
    private static boolean openingWorld, openingTerminal, done;
    private static int phase, ticks;
    private static volatile boolean captureReady;
    private static List<UUID> beforeCapture;

    static void tick(ClientTickEvent.Post event) {
        if (done) return;
        var mc = Minecraft.getInstance();
        if (++ticks > 1600) throw new IllegalStateException("Timed out checking regional PokéC at phase " + phase);
        if (mc.level == null || mc.player == null) {
            if (!openingWorld && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                openingWorld = true;
                ValidationWorld.open(mc, REOPEN);
            }
            return;
        }
        var server = mc.getSingleplayerServer();
        if (server == null) return;
        if (!openingTerminal) {
            openingTerminal = true;
            var id = mc.player.getUUID();
            server.execute(() -> {
                var player = server.getPlayerList().getPlayer(id);
                if (!REOPEN) {
                    PokecPlayerData.claimStarter(player, "pikachu");
                    PokecPlayerData.addTrainerXp(player, 50000);
                }
                openTerminal(player);
            });
            return;
        }
        if (!(mc.screen instanceof PokecScreen screen) || !screen.starterChosenForSmokeTest()) return;
        try {
            if (REOPEN) {
                if (!screen.collectionOpenForSmokeTest()) screen.toggleCollectionForSmokeTest();
                if (screen.visibleRosterForSmokeTest().size() != KANTO_COUNT + OTHER_SPECIES.size() + 1) return;
                var saved = Files.readAllLines(Path.of("pokec-collection-fixture.txt"));
                check(screen.visibleRosterForSmokeTest().stream().map(UUID::toString).toList().equals(saved),
                        "Captured individual identities or order changed on restart");
                checkRegions(screen, true);
                finish(mc, "PASS POKEC REGIONS REOPEN: identical captured UUIDs, regional counts and saved filtering.");
                return;
            }

            if (phase == 0) {
                check(screen.toggleCollectionForSmokeTest(), "Could not open the captured Pokémon inventory");
                check(screen.regionForSmokeTest() == PokemonRegion.ALL, "Default inventory tab is not Todos");
                for (var region : PokemonRegion.values()) {
                    check(screen.selectRegionForSmokeTest(region), "Could not click " + region);
                    check(screen.visibleRosterForSmokeTest().isEmpty(), "An uncaptured Pokémon was listed in " + region);
                }
                screen.selectRegionForSmokeTest(PokemonRegion.ALL);
                phase = 1;
                var id = mc.player.getUUID();
                server.execute(() -> {
                    var owner = server.getPlayerList().getPlayer(id);
                    for (int i = 0; i < KANTO_COUNT; i++) recall(owner, "pikachu", i == 1);
                    for (var slug : OTHER_SPECIES) recall(owner, slug, false);
                });
                return;
            }
            if (phase == 1 && screen.visibleRosterForSmokeTest().size() == KANTO_COUNT + OTHER_SPECIES.size()) {
                checkRegions(screen, false);
                screen.selectRegionForSmokeTest(PokemonRegion.KANTO);
                check(screen.clickCaptureRowForSmokeTest(0), "Could not select a captured individual");
                var selected = screen.selectedCaptureForSmokeTest();
                check(selected != null, "Captured row lost its UUID");
                for (int i = 0; i < 10; i++) screen.scrollCollectionForSmokeTest(-1);
                check(screen.collectionScrollForSmokeTest() > 0, "Captured list did not scroll");
                check(selected.equals(screen.selectedCaptureForSmokeTest()), "Scrolling moved the selected individual");
                for (int i = 0; i < 3; i++) {
                    screen.selectRegionForSmokeTest(PokemonRegion.PALDEA);
                    screen.selectRegionForSmokeTest(PokemonRegion.KANTO);
                }
                check(selected.equals(screen.selectedCaptureForSmokeTest()), "Changing tabs changed the selected UUID");
                screen.selectRegionForSmokeTest(PokemonRegion.ALL);
                beforeCapture = screen.visibleRosterForSmokeTest();
                phase = 2;
                var id = mc.player.getUUID();
                server.execute(() -> {
                    recall(server.getPlayerList().getPlayer(id), "inkay", false);
                    captureReady = true;
                });
                return;
            }
            if (phase == 2 && captureReady && screen.visibleRosterForSmokeTest().size() == beforeCapture.size()+1) {
                var after = screen.visibleRosterForSmokeTest();
                check(after.containsAll(beforeCapture), "A capture replaced a previously stored individual");
                checkRegions(screen, true);
                Files.write(Path.of("pokec-collection-fixture.txt"), after.stream().map(UUID::toString).toList());
                mc.options.guiScale().set(mc.options.guiScale().get() == 2 ? 1 : 2);
                phase = 3;
                return;
            }
            if (phase == 3) {
                screen.selectRegionForSmokeTest(PokemonRegion.PALDEA);
                check(screen.visibleRosterForSmokeTest().size() == 1, "Regional tabs failed after GUI scaling");
                finish(mc,"PASS POKEC REGIONS: empty view, seven regions, duplicates, UUID selection, scroll, rapid tabs, GUI scale and capture while open.");
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Regional PokéC validation failed", ex);
        }
    }

    private static void openTerminal(ServerPlayer player) {
        var level = player.level();
        var pos = player.blockPosition().relative(Direction.SOUTH, 2);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var block = ModBlocks.POKEC.get();
        var base = block.defaultBlockState().setValue(PokecBlock.HALF, DoubleBlockHalf.LOWER);
        level.setBlockAndUpdate(pos, base);
        level.setBlockAndUpdate(pos.above(), base.setValue(PokecBlock.HALF, DoubleBlockHalf.UPPER));
        base.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }

    private static void recall(ServerPlayer owner, String slug, boolean shiny) {
        var level = owner.level();
        var pokemon = ModEntities.SPECIES.get(slug).get().create(level, EntitySpawnReason.TRIGGERED);
        check(pokemon != null, "Could not create " + slug);
        pokemon.setShiny(shiny);
        pokemon.snapTo(owner.getX()+2, owner.getY(), owner.getZ()+2, 0, 0);
        check(level.addFreshEntity(pokemon), "Could not spawn " + slug);
        pokemon.tame(owner);
        var ball = ModItems.POKEBALL.get();
        var empty = new ItemStack(ball);
        var previous = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, empty);
        check(ball.interactLivingEntity(empty, owner, pokemon, InteractionHand.MAIN_HAND).consumesAction(),
                "Could not store " + slug);
        var filled = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, previous);
        if (!owner.getInventory().add(filled)) {
            var storage = owner.getEnderChestInventory();
            for (int slot = 0; slot < storage.getContainerSize(); slot++) {
                if (storage.getItem(slot).isEmpty()) {
                    storage.setItem(slot, filled);
                    return;
                }
            }
            throw new IllegalStateException("Fixture needs an empty storage slot");
        }
    }

    private static void checkRegions(PokecScreen screen, boolean afterCapture) {
        var expected = new EnumMap<PokemonRegion, Integer>(PokemonRegion.class);
        for (var region : PokemonRegion.values()) expected.put(region, 1);
        expected.put(PokemonRegion.KANTO, KANTO_COUNT);
        expected.put(PokemonRegion.KALOS, afterCapture ? 2 : 1);
        expected.put(PokemonRegion.ALL, KANTO_COUNT + OTHER_SPECIES.size() + (afterCapture ? 1 : 0));
        screen.selectRegionForSmokeTest(PokemonRegion.ALL);
        var all = screen.visibleRosterForSmokeTest();
        var seen = new java.util.HashSet<UUID>();
        for (var tab : PokemonRegion.values()) {
            if (tab == PokemonRegion.ALL) continue;
            check(screen.selectRegionForSmokeTest(tab), "Missing tab " + tab);
            var visible = screen.visibleRosterForSmokeTest();
            check(visible.size() == expected.get(tab) && all.containsAll(visible), "Unexpected count for " + tab);
            var slug = tab == PokemonRegion.KANTO ? "pikachu" : OTHER_SPECIES.get(tab.ordinal()-2);
            check(screen.visibleSpeciesForSmokeTest().stream().allMatch(slug::equals), "Wrong species in " + tab);
            for (var id : visible) check(seen.add(id), "An individual appeared in multiple regions");
        }
        check(seen.size() == expected.get(PokemonRegion.ALL), "Regional counts do not match Todos");
        screen.selectRegionForSmokeTest(PokemonRegion.ALL);
    }

    private static void finish(Minecraft mc, String result) throws java.io.IOException {
        System.out.println(result);
        Files.writeString(Path.of(REOPEN ? "client-validation-regions-reopen.txt" : "client-validation-regions.txt"), result+"\n");
        done = true;
        mc.stop();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
