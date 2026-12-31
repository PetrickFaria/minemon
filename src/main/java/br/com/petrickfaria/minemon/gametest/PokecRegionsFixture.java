package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.block.PokecBlock;
import br.com.petrickfaria.minemon.pokec.PokecPlayerData;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "minemon_gen1")
public final class PokecRegionsFixture {
    private static final boolean MULTIPLAYER = Boolean.getBoolean("minemon.clientSmokeRegionsMultiplayer");
    private static boolean opened;

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (!MULTIPLAYER || opened || !event.getServer().isDedicatedServer()) return;
        var manager = event.getServer().getPlayerList();
        var red = manager.getPlayerByName("MinemonRed");
        var blue = manager.getPlayerByName("MinemonBlue");
        if (red == null || blue == null || red.tickCount < 50 || blue.tickCount < 50) return;
        opened = true;
        PokecPlayerData.claimStarter(red, "pikachu");
        PokecPlayerData.claimStarter(blue, "pikachu");
        recall(red, "treecko", false);
        recall(blue, "cyclizar", false);
        openTerminal(red);
        openTerminal(blue);
    }

    static void openTerminal(ServerPlayer player) {
        var level = player.level();
        var pos = player.blockPosition().relative(Direction.SOUTH, 2);
        level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        var block = ModBlocks.POKEC.get();
        var base = block.defaultBlockState().setValue(PokecBlock.HALF, DoubleBlockHalf.LOWER);
        level.setBlockAndUpdate(pos, base);
        level.setBlockAndUpdate(pos.above(), base.setValue(PokecBlock.HALF, DoubleBlockHalf.UPPER));
        base.useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }

    static void recall(ServerPlayer owner, String slug, boolean shiny) {
        var filled = filledBall(owner, slug, shiny);
        if (owner.getInventory().add(filled)) return;
        var storage = owner.getEnderChestInventory();
        for (int slot = 0; slot < storage.getContainerSize(); slot++) {
            if (storage.getItem(slot).isEmpty()) {
                storage.setItem(slot, filled);
                return;
            }
        }
        throw new IllegalStateException("Fixture needs an empty storage slot");
    }

    static void storeCatalog(ServerPlayer owner) {
        var level = owner.level();
        var origin = owner.blockPosition().relative(Direction.NORTH, 4);
        var definitions = br.com.petrickfaria.minemon.entity.SpeciesDefinitions.ALL.values().stream().toList();
        for (int index = 0; index < definitions.size(); index++) {
            var pos = origin.east(index / 27);
            if (index % 27 == 0) level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
            var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity) level.getBlockEntity(pos);
            var definition = definitions.get(index);
            barrel.setItem(index % 27, filledBall(owner, definition.slug(), definition.shinyTexture() != null));
        }
    }

    private static ItemStack filledBall(ServerPlayer owner, String slug, boolean shiny) {
        var level = owner.level();
        var pokemon = ModEntities.SPECIES.get(slug).get().create(level, EntitySpawnReason.TRIGGERED);
        if (pokemon == null) throw new IllegalStateException("Could not create " + slug);
        pokemon.setShiny(shiny || slug.equals("deerling"));
        if (slug.equals("deerling")) pokemon.setTextureForm("winter");
        pokemon.snapTo(owner.getX() + 2, owner.getY(), owner.getZ() + 2, 0, 0);
        if (!level.addFreshEntity(pokemon)) throw new IllegalStateException("Could not spawn " + slug);
        pokemon.tame(owner);
        var ball = ModItems.POKEBALL.get();
        var empty = new ItemStack(ball);
        var previous = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, empty);
        if (!ball.interactLivingEntity(empty, owner, pokemon, InteractionHand.MAIN_HAND).consumesAction()) {
            throw new IllegalStateException("Could not store " + slug);
        }
        var filled = owner.getMainHandItem();
        owner.setItemInHand(InteractionHand.MAIN_HAND, previous);
        return filled;
    }
}
