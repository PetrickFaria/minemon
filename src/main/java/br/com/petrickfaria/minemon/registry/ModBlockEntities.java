package br.com.petrickfaria.minemon.registry;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.entity.BreedingEggBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES =
            DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE, Minemon.MOD_ID);
    public static final Supplier<BlockEntityType<BreedingEggBlockEntity>> BREEDING_EGG =
            TYPES.register("breeding_egg", () -> new BlockEntityType<>(BreedingEggBlockEntity::new,
                    ModBlocks.BREEDING_EGG.get()));
    private ModBlockEntities() {}
}
