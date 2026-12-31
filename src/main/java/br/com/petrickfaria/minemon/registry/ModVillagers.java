package br.com.petrickfaria.minemon.registry;

import br.com.petrickfaria.minemon.Minemon;
import com.google.common.collect.ImmutableSet;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Vanilla villager job-site and profession registries for Minemon. */
public final class ModVillagers {
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.POINT_OF_INTEREST_TYPE, Minemon.MOD_ID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.VILLAGER_PROFESSION, Minemon.MOD_ID);

    public static final net.neoforged.neoforge.registries.DeferredHolder<PoiType,PoiType> ROCKET_POI = POI_TYPES.register("rocket", () ->
            new PoiType(ImmutableSet.copyOf(ModBlocks.ROCKET_BLOCK.get().getStateDefinition().getPossibleStates()), 1, 1));

    public static final net.neoforged.neoforge.registries.DeferredHolder<VillagerProfession,VillagerProfession> ROCKET = PROFESSIONS.register("rocket", () ->
            new VillagerProfession(net.minecraft.network.chat.Component.translatable("entity.minecraft.villager.minemon_gen1.rocket"),
                    poi -> poi.is(ROCKET_POI.getKey()),
                    poi -> poi.is(ROCKET_POI.getKey()),
                    ImmutableSet.of(),
                    ImmutableSet.of(),
                    SoundEvents.VILLAGER_WORK_CARTOGRAPHER));

    public static void register(IEventBus modEventBus) {
        POI_TYPES.register(modEventBus);
        PROFESSIONS.register(modEventBus);
    }

    private ModVillagers() {}
}
