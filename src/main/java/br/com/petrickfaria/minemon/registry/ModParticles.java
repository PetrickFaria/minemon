package br.com.petrickfaria.minemon.registry;

import br.com.petrickfaria.minemon.Minemon;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Client-rendered Cobblemon particle adaptations used by species models. */
public final class ModParticles {
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.PARTICLE_TYPE, Minemon.MOD_ID);
    public static final Supplier<SimpleParticleType> GASTLY_GHOSTLY_SMOKE =
            PARTICLE_TYPES.register("gastly_ghostly_smoke", () -> new SimpleParticleType(false));

        public static final Supplier<SimpleParticleType> GASTLY_SMALL_SMOKE=PARTICLE_TYPES.register("gastly_small_smoke",()->new SimpleParticleType(false));
    private ModParticles() {}
}
