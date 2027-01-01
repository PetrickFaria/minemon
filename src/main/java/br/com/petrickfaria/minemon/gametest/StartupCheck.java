package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.client.MinemonModel;
import br.com.petrickfaria.minemon.entity.SpeciesDefinitions;
import br.com.petrickfaria.minemon.registry.ModEntities;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import software.bernie.geckolib.cache.GeckoLibResources;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;

@EventBusSubscriber(modid=Minemon.MOD_ID, value=Dist.CLIENT)
public final class StartupCheck {
    private static boolean done;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) throws Exception {
        var mc = Minecraft.getInstance();
        if (done || !Boolean.getBoolean("minemon.startupCheck") || mc.getOverlay()!=null || !(mc.screen instanceof TitleScreen)) return;
        done=true;
        if (ModEntities.SPECIES.isEmpty() || !ModEntities.SPECIES.keySet().equals(SpeciesDefinitions.ALL.keySet()))
            throw new IllegalStateException("Registration does not match the runtime catalog");
        int clips=0;
        var rendererModel = new MinemonModel();
        int forms = 0;
        for (var definition : SpeciesDefinitions.ALL.values()) {
            ModEntities.SPECIES.get(definition.slug()).get();
            clips += checkAssets(mc, rendererModel, definition);
            for (var form : definition.modelForms().values()) {
                clips += checkAssets(mc, rendererModel, form);
                forms++;
            }
        }
        System.out.println("MINEMON STARTUP PASS species="+ModEntities.SPECIES.size()+" clips="+clips+" forms="+forms);
        mc.stop();
    }

    private static int checkAssets(Minecraft mc, MinemonModel rendererModel, SpeciesDefinitions.Definition d) throws Exception {
        int clips = 0;
        var model = id(d.model().replace("assets/minemon/geo/", "").replace(".geo.json",""));
        var file = id(d.animation().replace("assets/minemon/animations/","").replace(".animation.json",""));
        var texture = id(d.texture().replace("assets/minemon/",""));
        if (!GeckoLibResources.getBakedModels().cache().containsKey(model) || mc.getResourceManager().getResource(texture).isEmpty())
            throw new IllegalStateException("Missing model or texture for "+d.slug());
        if (model.getPath().contains("_pokecube_mobs/") && !hasSurface(rendererModel.getBakedModel(model).topLevelBones()))
            throw new IllegalStateException("No baked mesh surface for " + d.slug());
        if (d.shinyTexture() != null && mc.getResourceManager().getResource(id(
                d.shinyTexture().replace("assets/minemon/", ""))).isEmpty())
            throw new IllegalStateException("Missing shiny texture for " + d.slug());
        var baked = GeckoLibResources.getBakedAnimations().cache().get(file);
        for (var binding : d.clips().entrySet()) {
            if (d.nationalPokedexNumber() <= 151 && !binding.getValue().contains(".minemon_kanto_")
                    && !binding.getValue().contains(".minemon_legendary_")) continue;
            if (baked == null || baked.getAnimation(binding.getValue()) == null)
                throw new IllegalStateException("Missing " + binding.getKey() + " clip for " + d.slug());
        }
        try (var reader = mc.getResourceManager().openAsReader(id(d.animation().replace("assets/minemon/", "geckolib/")))) {
            var expected = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("animations");
            for(String name : expected.keySet()) {
                if (baked==null || baked.getAnimation(name)==null) throw new IllegalStateException("Missing animation "+name);
                clips++;
            }
        }
        return clips;
    }

    private static boolean hasSurface(GeoBone[] bones) {
        for (var bone : bones) {
            if (bone instanceof CuboidGeoBone cuboid && cuboid.cubes.length != 0 || hasSurface(bone.children())) return true;
        }
        return false;
    }

    private static Identifier id(String path){return Identifier.fromNamespaceAndPath(Minemon.MOD_ID,path);}
}
