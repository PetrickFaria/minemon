package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.client.MinemonRenderer;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.menu.PokecScreen;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import br.com.petrickfaria.minemon.pokec.PokecPlayerData;
import br.com.petrickfaria.minemon.pokec.PokemonRegion;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

final class PokemonFormsClientSmokeTest {
    private static final boolean REOPEN = Boolean.getBoolean("minemon.clientSmokeFormsReopen");
    private static final Path IDENTITIES = Path.of("pokec-form-identities.txt");
    private static final Set<String> renderedInWorld = new HashSet<>();
    private static boolean openingWorld, openingTerminal, done;
    private static int phase, ticks, blockedAt;
    private static UUID shayminId, zygardeId;
    private static ItemStack zygardeBall;
    private static BlockPos roof;
    private static volatile boolean serverReady;
    private static volatile RuntimeException serverFailure;

    static void tick() {
        if (done) return;
        if (serverFailure != null) throw serverFailure;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            if (!openingWorld && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                openingWorld = true;
                ValidationWorld.open(mc, REOPEN);
            }
            return;
        }
        check(++ticks < 1500, "Timed out testing Pokémon forms at phase " + phase + " world meshes " + renderedInWorld);
        if (!openingTerminal) {
            openingTerminal = true;
            MinemonRenderer.validationObserver = (entity, model) -> {
                if (!entity.isPokecPreview() && !entity.textureForm().isEmpty()
                        && model.getModelResource(entity).getPath().contains(entity.appearance().slug())
                        && model.getTextureResource(entity).getPath().endsWith(entity.appearance().slug()
                                + (entity.isShiny() ? "_shiny.png" : ".png"))) {
                    renderedInWorld.add(entity.appearance().slug());
                }
            };
            onServer(mc, PokemonFormsClientSmokeTest::open);
            return;
        }
        if (!(mc.screen instanceof PokecScreen screen) || !screen.starterChosenForSmokeTest() || !serverReady) return;
        if (!screen.collectionOpenForSmokeTest()) screen.toggleCollectionForSmokeTest();
        check(screen.catalogSizeForSmokeTest() == 433, "Forms changed the species count");

        if (REOPEN) {
            if (phase == 0 && select(screen, PokemonRegion.SINNOH, shayminId)
                    && !screen.selectedCaptureActiveForSmokeTest() && ready(screen, "sky", "shaymin-sky")) {
                check(screen.clickFormForSmokeTest(), "Stored form control is missing");
                phase = 1;
            }
            if (phase == 1 && select(screen, PokemonRegion.KALOS, zygardeId) && screen.selectedCaptureActiveForSmokeTest()
                    && ready(screen, "complete", "zygarde-complete") && renderedInWorld.contains("zygarde-complete")) {
                finish(mc, "PASS POKEMON FORMS REOPEN: stored Sky Shaymin and active Complete Zygarde, with the same UUIDs.");
            }
            return;
        }

        switch (phase) {
            case 0 -> {
                if (select(screen, PokemonRegion.SINNOH, shayminId) && screen.selectedCaptureActiveForSmokeTest()) {
                    check(screen.selectedTextureFormForSmokeTest().isEmpty(), "Shaymin must begin in Land Forme");
                    check(screen.clickFormForSmokeTest(), "Could not select Shaymin's alternate form");
                    phase = 1;
                }
            }
            case 1 -> {
                if (ready(screen, "sky", "shaymin-sky") && renderedInWorld.contains("shaymin-sky") && skyIsAirborne(mc)) {
                    phase = 2;
                    serverReady = false;
                    onServer(mc, PokemonFormsClientSmokeTest::swapActivePokemon);
                }
            }
            case 2 -> {
                // The server can release it before the captured roster delivers the active row.
                if (select(screen, PokemonRegion.KALOS, zygardeId) && screen.selectedCaptureActiveForSmokeTest()) {
                    check(screen.selectedTextureFormForSmokeTest().isEmpty(), "Zygarde must begin in 50% Forme");
                    check(screen.clickFormForSmokeTest(), "Could not select Zygarde 10%");
                    phase = 3;
                }
            }
            case 3 -> {
                if (ready(screen, "ten_percent", "zygarde-10") && renderedInWorld.contains("zygarde-10")) {
                    serverReady = false;
                    phase = 4;
                    onServer(mc, owner -> {
                        var pokemon = pokemon(owner, zygardeId);
                        check(Math.abs(pokemon.getBbHeight() - 1.2F) < 0.001F, "Zygarde 10% kept the old collision box");
                        roof = pokemon.blockPosition().above(2);
                        owner.level().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
                        serverReady = true;
                    });
                }
            }
            case 4 -> {
                check(screen.clickFormForSmokeTest(), "Could not request Complete Zygarde under the roof");
                blockedAt = ticks;
                phase = 5;
            }
            case 5 -> {
                if (ticks - blockedAt < 30) return;
                check("ten_percent".equals(screen.selectedTextureFormForSmokeTest()), "Zygarde grew into a solid block");
                serverReady = false;
                phase = 6;
                onServer(mc, owner -> {
                    check("ten_percent".equals(pokemon(owner, zygardeId).textureForm()), "Server ignored the collision check");
                    owner.level().removeBlock(roof, false);
                    serverReady = true;
                });
            }
            case 6 -> {
                check(screen.clickFormForSmokeTest(), "Could not request Complete Zygarde in open space");
                phase = 7;
            }
            case 7 -> {
                if (ready(screen, "complete", "zygarde-complete") && renderedInWorld.contains("zygarde-complete")) {
                    serverReady = false;
                    phase = 8;
                    onServer(mc, owner -> {
                        var pokemon = pokemon(owner, zygardeId);
                        check(Math.abs(pokemon.getBbHeight() - 4.5F) < 0.001F, "Complete Zygarde kept the old collision box");
                        check(ActivePokemonData.get(owner.level()).entries(owner.getUUID()).size() == 1,
                                "Form change occupied a second active slot");
                        serverReady = true;
                    });
                }
            }
            case 8 -> {
                if (select(screen, PokemonRegion.SINNOH, shayminId)
                        && !screen.selectedCaptureActiveForSmokeTest() && ready(screen, "sky", "shaymin-sky")) {
                    finish(mc, "PASS POKEMON FORMS: three rendered forms, flight, owner guard, safe resizing, "
                            + "one active slot and the original Shaymin form in its Pokéball.");
                }
            }
            default -> throw new IllegalStateException("Unexpected forms phase " + phase);
        }
    }

    private static void open(ServerPlayer owner) {
        var level = owner.level();
        if (REOPEN) {
            try {
                var ids = Files.readAllLines(IDENTITIES);
                shayminId = UUID.fromString(ids.getFirst());
                zygardeId = UUID.fromString(ids.getLast());
            } catch (IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            check("complete".equals(pokemon(owner, zygardeId).textureForm()), "Live Zygarde lost Complete Forme after restart");
            check(ActivePokemonData.get(level).entries(owner.getUUID()).size() == 1, "Active cap changed after restart");
        } else {
            level.setDayTime(6000L);
            PokecPlayerData.claimStarter(owner, "pikachu");
            PokecRegionsFixture.recall(owner, "zygarde", false);
            var roster = ActivePokemonData.get(level).collection(owner);
            zygardeId = roster.stream().filter(row -> row.species().equals("zygarde")).findFirst().orElseThrow().id();
            zygardeBall = owner.getInventory().getItem(0);
            check(zygardeBall.is(ModItems.POKEBALL.get()), "Zygarde's ball was not in the first hotbar slot");

            var shaymin = ModEntities.SPECIES.get("shaymin").get().create(level, EntitySpawnReason.TRIGGERED);
            shaymin.setShiny(true);
            shaymin.snapTo(owner.getX() + 3, owner.getY(), owner.getZ() + 5, 0, 0);
            check(level.addFreshEntity(shaymin), "Could not spawn Shaymin");
            shaymin.tame(owner);
            shayminId = shaymin.getUUID();
            check(!shaymin.cycleOwnedModelForm(FakePlayerFactory.getMinecraft(level)), "Another trainer changed Shaymin's form");
            owner.teleportTo(level, owner.getX(), owner.getY(), owner.getZ(), Set.of(), -30, 0, false);
        }
        PokecRegionsFixture.openTerminal(owner);
        serverReady = true;
    }

    private static void swapActivePokemon(ServerPlayer owner) {
        var shaymin = pokemon(owner, shayminId);
        var ball = ModItems.POKEBALL.get();
        var floor = owner.blockPosition().offset(4, -1, 6);
        for (var pos : BlockPos.betweenClosed(floor.offset(-2, 0, -2), floor.offset(2, 0, 2))) {
            owner.level().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        var hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        owner.setItemInHand(InteractionHand.MAIN_HAND, zygardeBall);
        var use = new UseOnContext(owner, InteractionHand.MAIN_HAND, hit);
        check(!ball.useOn(use).consumesAction(), "Released a second active Pokémon");

        var empty = new ItemStack(ball);
        owner.setItemInHand(InteractionHand.MAIN_HAND, empty);
        check(ball.interactLivingEntity(empty, owner, shaymin, InteractionHand.MAIN_HAND).consumesAction(),
                "Could not recall Sky Shaymin");
        var stored = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, zygardeBall);
        check(ball.useOn(use).consumesAction(), "Could not release Zygarde after recalling Shaymin");
        check(owner.getInventory().add(stored), "Could not keep Shaymin's filled ball");
        var zygarde = pokemon(owner, zygardeId);
        zygarde.setNoAi(true);
        zygarde.snapTo(floor.getX() + 0.5, floor.getY() + 1, floor.getZ() + 0.5, 0, 0);
        serverReady = true;
    }

    private static boolean select(PokecScreen screen, PokemonRegion region, UUID pokemon) {
        screen.selectRegionForSmokeTest(region);
        if (!screen.visibleRosterForSmokeTest().equals(List.of(pokemon))) return false;
        if (!pokemon.equals(screen.selectedCaptureForSmokeTest())) screen.clickCaptureRowForSmokeTest(0);
        return pokemon.equals(screen.selectedCaptureForSmokeTest());
    }

    private static boolean ready(PokecScreen screen, String form, String asset) {
        var animation = screen.previewAnimationForSmokeTest(asset);
        if (!form.equals(screen.selectedTextureFormForSmokeTest()) || animation == null
                || !animation.startsWith("animation." + asset + ".") || !screen.previewCalibratedForSmokeTest(asset)) return false;
        screen.verifyVisiblePreviewForSmokeTest(asset);
        return true;
    }

    private static boolean skyIsAirborne(Minecraft mc) {
        for (var entity : mc.level.entitiesForRendering()) {
            if (entity instanceof MinemonCreature shaymin && entity.getUUID().equals(shayminId)) {
                return shaymin.isFlyingSpecies() && shaymin.isNoGravity() && !shaymin.onGround();
            }
        }
        return false;
    }

    private static MinemonCreature pokemon(ServerPlayer owner, UUID id) {
        if (owner.level().getEntity(id) instanceof MinemonCreature pokemon) return pokemon;
        throw new IllegalStateException("Active Pokémon missing " + id);
    }

    private static void onServer(Minecraft mc, java.util.function.Consumer<ServerPlayer> operation) {
        var server = mc.getSingleplayerServer();
        var playerId = mc.player.getUUID();
        server.execute(() -> {
            try {
                operation.accept(server.getPlayerList().getPlayer(playerId));
            } catch (RuntimeException failure) {
                serverFailure = failure;
            }
        });
    }

    private static void finish(Minecraft mc, String message) {
        try {
            if (!REOPEN) Files.write(IDENTITIES, List.of(shayminId.toString(), zygardeId.toString()));
            Files.writeString(Path.of(REOPEN ? "client-validation-forms-reopen.txt" : "client-validation-forms.txt"), message + "\n");
        } catch (IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
        System.out.println(message);
        done = true;
        mc.stop();
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
