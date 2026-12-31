package br.com.petrickfaria.minemon.entity;

import br.com.petrickfaria.minemon.registry.ModBlockEntities;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.registry.ModEntities;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Stationary, saved incubation timer. The hatchling is created directly as an adult. */
public final class BreedingEggBlockEntity extends BlockEntity {
    private String species = "";
    private UUID owner;
    private String elementType="normal";
    public String elementType(){return elementType;}
    public static final int INCUBATION_TICKS = 12_000;
    private int remainingTicks = INCUBATION_TICKS;
    private boolean hatched;

    public BreedingEggBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BREEDING_EGG.get(), pos, state);
    }
    public void initialize(String species, UUID owner, int incubationTicks) {
        this.species = species;
        this.elementType=EggAppearance.choose(br.com.petrickfaria.minemon.pokec.PokemonTreatTypes.forSpecies(species),
                (this.level==null?net.minecraft.util.RandomSource.create():this.level.random).nextBoolean());
        this.owner = owner;
        this.remainingTicks = Math.max(1, incubationTicks);
        this.hatched = false;
        setChanged();
        if(this.level!=null)this.level.sendBlockUpdated(this.worldPosition,getBlockState(),getBlockState(),3);
    }
    public String species() { return species; }
    public UUID owner() { return owner; }
    public int remainingTicks() { return remainingTicks; }
    public static void serverTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, BreedingEggBlockEntity egg) {
        if (!(level instanceof ServerLevel server) || egg.hatched || egg.species.isBlank()) return;
        if (egg.remainingTicks > 0) {
            egg.remainingTicks--;
            egg.setChanged();
            if (egg.remainingTicks > 0) return;
        }
        egg.tryHatch(server, pos);
    }
    /** Client-only visual clock. The server remains authoritative for hatching and persistence. */
    public static void clientTick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, BreedingEggBlockEntity egg) {
        if (egg.species.isBlank() || egg.hatched || egg.remainingTicks <= 0) return;
        egg.remainingTicks--;
    }
    private void tryHatch(ServerLevel level, BlockPos pos) {
        var registryType = ModEntities.SPECIES.get(species);
        if (registryType == null || owner == null) return;
        var roster = br.com.petrickfaria.minemon.pokec.ActivePokemonData.get(level);
        var remoteTrainer = level.getServer().getPlayerList().getPlayer(owner);
        var trainer = level.getPlayerByUUID(owner) instanceof net.minecraft.server.level.ServerPlayer localTrainer
                ? localTrainer : remoteTrainer;
        int capacity = trainer == null ? 1 : br.com.petrickfaria.minemon.pokec.PokecPlayerData.trainerLevel(trainer);
        if (!roster.canActivate(owner, null) || !roster.hasCapacity(owner, capacity)) {
            // The finished egg remains intact until both slots are available.
            remainingTicks = 20;
            setChanged();
            return;
        }
        MinemonCreature pokemon = registryType.get().create(level,net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
        if (pokemon == null) return;
        BlockPos safe = safePosition(level, pokemon, pos);
        if (safe == null) { pokemon.discard(); remainingTicks = 20; setChanged(); return; }

        hatched = true;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        pokemon.snapTo(safe.getX() + 0.5D, safe.getY(), safe.getZ() + 0.5D, 0, 0);
        pokemon.setAge(0);
        pokemon.setPokemonLevel(1);
        pokemon.setOwnerUUID(owner);
        pokemon.setTame(true,true);
        pokemon.setOrderedToSit(false);
        if (!level.addFreshEntity(pokemon)) {
            pokemon.discard();
            level.setBlock(pos, ModBlocks.BREEDING_EGG.get().defaultBlockState(), 3);
            BlockEntity restored = level.getBlockEntity(pos);
            if (restored instanceof BreedingEggBlockEntity replacement) { replacement.initialize(species, owner, 20); replacement.elementType=this.elementType; replacement.setChanged(); }
        }
    }
    private static BlockPos safePosition(ServerLevel level, Entity entity, BlockPos origin) {
        for (int radius = 0; radius <= 2; radius++)
            for (int dx = -radius; dx <= radius; dx++)
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    BlockPos feet = origin.offset(dx, 0, dz);
                    BlockPos floor = feet.below();
                    if (!level.getWorldBorder().isWithinBounds(feet)
                            || !level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                            || level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
                            || !level.getFluidState(feet).isEmpty() || !level.getFluidState(feet.above()).isEmpty()) continue;
                    double x = feet.getX() + 0.5D, y = feet.getY(), z = feet.getZ() + 0.5D;
                    AABB box = entity.getBoundingBox().move(x - entity.getX(), y - entity.getY(), z - entity.getZ());
                    if (level.noCollision(entity, box)) return feet;
                }
        return null;
    }
    @Override protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putString("Species", species);
        tag.putString("EggElement",elementType);
        if (owner != null) tag.store("Owner", net.minecraft.core.UUIDUtil.CODEC, owner);
        tag.putInt("RemainingTicks", remainingTicks);
        tag.putBoolean("Hatched", hatched);
    }
    @Override public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries){return this.saveWithoutMetadata(registries);}
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket(){return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);}
    @Override public void loadAdditional(net.minecraft.world.level.storage.ValueInput tag) {
        super.loadAdditional(tag);
        species = tag.getStringOr("Species", "");
        elementType=tag.keySet().contains("EggElement")?tag.getStringOr("EggElement", ""):EggAppearance.choose(br.com.petrickfaria.minemon.pokec.PokemonTreatTypes.forSpecies(species),(java.util.Objects.hash(species,worldPosition)&1)==1);
        owner = tag.read("Owner", net.minecraft.core.UUIDUtil.CODEC).isPresent() ? tag.read("Owner", net.minecraft.core.UUIDUtil.CODEC).orElse(null) : null;
        remainingTicks = Math.max(0, tag.getIntOr("RemainingTicks", 0));
        hatched = tag.getBooleanOr("Hatched", false);
    }
}
