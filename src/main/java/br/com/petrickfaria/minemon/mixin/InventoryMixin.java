package br.com.petrickfaria.minemon.mixin;

import br.com.petrickfaria.minemon.item.PokeballItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Inventory.class)
abstract class InventoryMixin {
    @Shadow @Final public Player player;

    /** The clear operation consumes stacks in-place, including the held cursor stack. */
    @WrapMethod(method = "clearOrCountMatchingItems")
    private int minemon$confirmBallCleared(Predicate<ItemStack> predicate, int limit,
                                         Container crafting, Operation<Integer> original) {
        if (limit == 0 || !(player instanceof ServerPlayer owner))
            return original.call(predicate, limit, crafting);

        Map<ItemStack, ItemStack> matchedBalls = new IdentityHashMap<>();
        Predicate<ItemStack> observeMatch = stack -> {
            boolean matches = predicate.test(stack);
            if (matches && PokeballItem.isOccupied(stack))
                matchedBalls.putIfAbsent(stack, stack.copy());
            return matches;
        };
        int removed = original.call(observeMatch, limit, crafting);
        if (removed > 0) {
            matchedBalls.forEach((previous, copy) -> {
                if (previous.isEmpty()) PokeballItem.destroyStored(copy, owner.level());
            });
        }
        return removed;
    }
}
