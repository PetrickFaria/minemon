package br.com.petrickfaria.minemon.block;

import br.com.petrickfaria.minemon.entity.BreedingEggBlockEntity;
import br.com.petrickfaria.minemon.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.client.resources.model.Material;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class BreedingEggBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.box(0.25D, 0.0D, 0.25D, 0.75D, 0.5D, 0.75D);
    private static final com.mojang.serialization.MapCodec<BreedingEggBlock> CODEC = simpleCodec(BreedingEggBlock::new);
    public BreedingEggBlock(BlockBehaviour.Properties properties) { super(properties); }
    @Override protected com.mojang.serialization.MapCodec<BreedingEggBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getFluidState(pos).isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return ModBlockEntities.BREEDING_EGG.get().create(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if(level.isClientSide())return createTickerHelper(type,ModBlockEntities.BREEDING_EGG.get(),BreedingEggBlockEntity::clientTick);
        return createTickerHelper(type,ModBlockEntities.BREEDING_EGG.get(),BreedingEggBlockEntity::serverTick);
    }
    @Override public net.minecraft.world.item.ItemStack getCloneItemStack(LevelReader level,BlockPos pos,BlockState state,boolean includeData,net.minecraft.world.entity.player.Player player){
        var stack=new net.minecraft.world.item.ItemStack(br.com.petrickfaria.minemon.registry.ModItems.BREEDING_EGG.get());
        if(level.getBlockEntity(pos) instanceof BreedingEggBlockEntity egg)stack.set(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA, net.minecraft.world.item.component.TypedEntityData.of(egg.getType(),egg.saveWithoutMetadata(level.registryAccess())));
        return stack;
    }

}
