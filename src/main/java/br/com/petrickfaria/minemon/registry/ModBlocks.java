package br.com.petrickfaria.minemon.registry;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.block.PokecBlock;
import br.com.petrickfaria.minemon.block.RocketBlock;
import br.com.petrickfaria.minemon.block.BreedingEggBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.BLOCK,Minemon.MOD_ID);
    public static final Supplier<Block> POKEC=BLOCKS.register("pokec",id->new PokecBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK,id)).strength(4.0F,6.0F).sound(SoundType.METAL).lightLevel(state -> state.getValue(PokecBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? 8 : 4).noOcclusion()));
    public static final Supplier<Block> BREEDING_EGG=BLOCKS.register("breeding_egg",id -> new BreedingEggBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK,id)).strength(.3F).noOcclusion().sound(SoundType.METAL)));
    public static final Supplier<Block> ROCKET_BLOCK=BLOCKS.register("rocket_block",id->new RocketBlock(Block.Properties.of().setId(ResourceKey.create(Registries.BLOCK,id)).strength(4.0F,6.0F).sound(SoundType.METAL)));
    private ModBlocks(){}
}
