package br.com.petrickfaria.minemon;

import br.com.petrickfaria.minemon.config.MinemonConfig;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModItems;
import br.com.petrickfaria.minemon.registry.ModParticles;
import br.com.petrickfaria.minemon.registry.ModBlocks;
import br.com.petrickfaria.minemon.registry.ModVillagers;
import br.com.petrickfaria.minemon.menu.ModMenus;
import br.com.petrickfaria.minemon.sound.CustomSoundFolders;
import br.com.petrickfaria.minemon.network.MinemonNetwork;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.bus.api.IEventBus;

@Mod(Minemon.MOD_ID)
public final class Minemon {
    public static final String MOD_ID = "minemon_gen1";

    public Minemon(IEventBus bus, net.neoforged.fml.ModContainer container) {
        ModItems.TABS.register(bus);
        ModEntities.ENTITIES.register(bus);
        ModParticles.PARTICLE_TYPES.register(bus);
        ModBlocks.BLOCKS.register(bus);
        br.com.petrickfaria.minemon.registry.ModBlockEntities.TYPES.register(bus);
        ModVillagers.register(bus);
        br.com.petrickfaria.minemon.registry.ModRecipes.SERIALIZERS.register(bus);
        ModItems.ITEMS.register(bus);
        ModItems.TREAT_ITEMS.register(bus);
        ModMenus.MENUS.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, MinemonConfig.SPEC);
        bus.addListener(MinemonNetwork::register);
        CustomSoundFolders.createAll();
    }
}
