package br.com.petrickfaria.minemon.mixin;

import br.com.petrickfaria.minemon.item.PokeballItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V", ordinal = 1))
    private void minemon$confirmAgeExpiry(ItemEntity item, Operation<Void> discard) {
        // This call is reached only after NeoForge grants any lifespan extension.
        if (item.level() instanceof ServerLevel level) PokeballItem.destroyStored(item.getItem(), level);
        discard.call(item);
    }
}
