package br.com.petrickfaria.minemon.item;

import java.util.UUID;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import br.com.petrickfaria.minemon.entity.MinemonCreature;
import br.com.petrickfaria.minemon.pokec.WildEncounterManager;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;

/** Spawn egg used by PokéC; the owner tag is only present on purchased eggs. */
public final class PokecOwnedSpawnEggItem extends SpawnEggItem {
    public PokecOwnedSpawnEggItem(Supplier<? extends EntityType<? extends Mob>> type, int baseColor, int spotColor, Properties properties) {
        super(properties.spawnEgg(type.get()));
    }

    public static ItemStack ownedStack(ItemStack template, UUID owner, String ownerName) {
        ItemStack stack = template.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.store("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC, owner);
            tag.putString("MinemonPokecOwnerName", ownerName);
        });
        return stack;
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)
                || !(context.getPlayer() instanceof ServerPlayer player)) return super.useOn(context);
        return spawnWithinLimits(level, player, context.getItemInHand(), context.getClickedPos(),
                () -> super.useOn(context));
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer owner))
            return super.use(level, player, hand);
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock))
            return super.use(level, player, hand);
        return spawnWithinLimits(server, owner, player.getItemInHand(hand), hit.getBlockPos(),
                () -> super.use(level, player, hand));
    }

    private InteractionResult spawnWithinLimits(ServerLevel level, ServerPlayer player, ItemStack egg,
                                                 net.minecraft.core.BlockPos origin,
                                                 Supplier<InteractionResult> spawn) {
        CompoundTag tag = egg.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        UUID eggOwner = tag.read("MinemonPokecOwner", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        if (eggOwner != null) {
            if (!eggOwner.equals(player.getUUID())) return InteractionResult.FAIL;
            PokeballItem.countLegacyInventory(player);
            var roster = ActivePokemonData.get(level);
            String message = !ActivePokemonData.hasCapacity(player) ? "capture_capacity"
                    : !roster.canActivate(eggOwner, null) ? "active_pokemon" : null;
            if (message != null) {
                player.displayClientMessage(Component.translatable("message.minemon." + message), true);
                return InteractionResult.FAIL;
            }
        }
        EntityType<?> type = getType(egg);
        AABB area = new AABB(origin).inflate(4.0D);
        Set<UUID> existing = level.getEntitiesOfClass(MinemonCreature.class, area,
                pokemon -> pokemon.getType() == type).stream().map(MinemonCreature::getUUID)
                .collect(java.util.stream.Collectors.toSet());
        InteractionResult result = spawn.get();
        if (!result.consumesAction()) return result;
        var spawned = level.getEntitiesOfClass(MinemonCreature.class, area,
                        pokemon -> pokemon.getType() == type && !existing.contains(pokemon.getUUID()))
                .stream().min(java.util.Comparator.comparingDouble(pokemon -> pokemon.distanceToSqr(
                        origin.getX() + .5D, origin.getY() + .5D,
                        origin.getZ() + .5D)));
        if(eggOwner==null)spawned.ifPresent(pokemon -> WildEncounterManager.registerSpawnEggEncounter(pokemon, player));
        else spawned.ifPresent(pokemon->{
            pokemon.tame(player);
            pokemon.setOwnerUUID(player.getUUID());
            pokemon.applyManagedBehavior("follow");
        });
        return result;
    }
}
