package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.*;

final class FixtureData {
    static CompoundTag write(net.minecraft.world.entity.Entity entity) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }
    static void read(net.minecraft.world.entity.Entity entity, CompoundTag tag) {
        entity.load(TagValueInput.create(ProblemReporter.DISCARDING, entity.registryAccess(), tag));
    }
    static void read(net.minecraft.world.level.block.entity.BlockEntity entity, CompoundTag tag, net.minecraft.gametest.framework.GameTestHelper h) {
        entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, h.getLevel().registryAccess(), tag));
    }
    static net.minecraft.world.item.ItemStack roundTrip(net.minecraft.server.level.ServerPlayer owner) {
        var ops = owner.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var codec = net.minecraft.world.item.ItemStack.CODEC;
        return codec.parse(ops,codec.encodeStart(ops,owner.getMainHandItem()).getOrThrow()).getOrThrow();
    }
    static void save(MinemonCreature entity, CompoundTag tag) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.addAdditionalSaveData(output);
        tag.merge(output.buildResult());
    }
    static void load(MinemonCreature entity, CompoundTag tag) {
        entity.readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, entity.registryAccess(), tag));
    }
}
