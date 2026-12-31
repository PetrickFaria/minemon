package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.registry.ModEntities;
import br.com.petrickfaria.minemon.registry.ModParticles;
import br.com.petrickfaria.minemon.menu.ModMenus;
import br.com.petrickfaria.minemon.menu.PokecScreen;
import br.com.petrickfaria.minemon.menu.RocketTradeScreen;
import br.com.petrickfaria.minemon.menu.PokemonInfoScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.gui.screens.MenuScreens;

@net.neoforged.fml.common.EventBusSubscriber(modid = Minemon.MOD_ID, value = Dist.CLIENT)
public final class ClientEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        MotionQueries.register();
        event.registerEntityRenderer(ModEntities.ELEMENTAL_PROJECTILE.get(),ElementalProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.CAPTURE_BALL.get(),CaptureBallRenderer::new);
        for (var type : ModEntities.SPECIES.values()) event.registerEntityRenderer(type.get(), MinemonRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.GASTLY_GHOSTLY_SMOKE.get(), GastlySmokeParticle.Provider::new);
        event.registerSpriteSet(ModParticles.GASTLY_SMALL_SMOKE.get(), sprites -> new GastlySmokeParticle.Provider(sprites, true));
    }

    @SubscribeEvent
    public static void registerScreens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event){
            event.register(ModMenus.POKEC.get(), PokecScreen::new);
            event.register(ModMenus.ROCKET_TRADE.get(), RocketTradeScreen::new);
            event.register(ModMenus.POKEMON_INFO.get(), PokemonInfoScreen::new);
    }

    @SubscribeEvent public static void eggBlockColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Block event){
        event.register((state,world,pos,tint)->{
            if(tint!=0)return 0xFFFFFF;
            String type=world!=null&&pos!=null&&world.getBlockEntity(pos) instanceof br.com.petrickfaria.minemon.entity.BreedingEggBlockEntity egg?egg.elementType():"normal";
            return br.com.petrickfaria.minemon.entity.EggAppearance.color(type);
        },br.com.petrickfaria.minemon.registry.ModBlocks.BREEDING_EGG.get());
    }
    @SubscribeEvent public static void eggItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.ItemTintSources event){
        event.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(Minemon.MOD_ID,"egg"), EggTint.CODEC);
    }

    private record EggTint() implements net.minecraft.client.color.item.ItemTintSource {
        static final com.mojang.serialization.MapCodec<EggTint> CODEC = com.mojang.serialization.MapCodec.unit(new EggTint());
        public com.mojang.serialization.MapCodec<EggTint> type(){ return CODEC; }
        public int calculate(net.minecraft.world.item.ItemStack stack, net.minecraft.client.multiplayer.ClientLevel level,
                             net.minecraft.world.entity.LivingEntity entity){
            var data = stack.get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA);
            return 0xff000000 | br.com.petrickfaria.minemon.entity.EggAppearance.color(
                data == null ? "normal" : data.copyTagWithoutId().getStringOr("EggElement","normal"));
        }
    }
    private ClientEvents() {}
}
