package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.network.MinemonNetwork;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID,value=Dist.CLIENT)
public final class PokemonManagerKey {
    public static final KeyMapping OPEN = new KeyMapping("key.minemon.pokemon_manager", GLFW.GLFW_KEY_P, KeyMapping.Category.register(net.minecraft.resources.Identifier.fromNamespaceAndPath("minemon_gen1","minemon")));
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) { event.register(OPEN); }

    @net.neoforged.fml.common.EventBusSubscriber(modid=Minemon.MOD_ID,value=Dist.CLIENT)
    public static final class Ticks {
        @SubscribeEvent public static void clientTick(ClientTickEvent.Post event) {
            if(!OPEN.consumeClick())return;
            var minecraft=net.minecraft.client.Minecraft.getInstance();
            if(minecraft.player!=null && minecraft.level!=null && minecraft.screen==null)MinemonNetwork.requestPokemonManagement();
        }
    }
    private PokemonManagerKey() { }
}
