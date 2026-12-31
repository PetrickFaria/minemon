package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.entity.MinemonCreature;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.*;

final class FixtureData {
    static CompoundTag write(MinemonCreature entity) {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }
    static void read(MinemonCreature entity, CompoundTag tag) {
        entity.load(TagValueInput.create(ProblemReporter.DISCARDING, entity.registryAccess(), tag));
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
