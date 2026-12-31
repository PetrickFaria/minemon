package br.com.petrickfaria.minemon.gametest;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

final class ValidationWorld {
    static void open(Minecraft mc, boolean reopen) {
        String id = "minemon-validation";
        var flows = mc.createWorldOpenFlows();
        if (reopen) {
            flows.openWorld(id, () -> { throw new IllegalStateException("Failed to reopen " + id); });
            return;
        }
        if (new java.io.File(mc.gameDirectory, "saves/"+id+"/level.dat").exists())
            throw new IllegalStateException("Use a fresh run directory or reopen the saved validation world");
        var config = WorldDataConfiguration.DEFAULT;
        var settings = new LevelSettings(id, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                new GameRules(config.enabledFeatures()), config);
        flows.createFreshLevel(id, settings, new WorldOptions(30220261024L,false,false),
                WorldPresets::createFlatWorldDimensions, mc.screen);
    }

    static java.util.Collection<ItemStack> tab(){
        var creative=br.com.petrickfaria.minemon.registry.ModItems.MINEMON_TAB.get();
        creative.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
                WorldDataConfiguration.DEFAULT.enabledFeatures(),true,
                net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY)));
        return creative.getDisplayItems();
    }
    static boolean missing(Identifier id) {
        return Minecraft.getInstance().getModelManager().getItemModel(id) instanceof MissingItemModel;
    }
    static final class ItemState extends ItemStackRenderState {
        LayerRenderState first;
        @Override public LayerRenderState newLayer(){
            var layer=super.newLayer();
            if(first==null)first=layer;
            return layer;
        }
    }
    static ItemState item(ItemStack stack){
        var mc=Minecraft.getInstance();
        var id=stack.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
        if(id==null||missing(id))throw new IllegalStateException("Missing item "+stack);
        var state=new ItemState();
        mc.getItemModelResolver().updateForTopItem(state,stack,net.minecraft.world.item.ItemDisplayContext.GUI,mc.level,mc.player,0);
        if(state.isEmpty())throw new IllegalStateException("Empty model "+stack);
        return state;
    }
    static int[] colors(ItemState state){return state.first.prepareTintLayers(0);}
    static java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> quads(ItemState state){return state.first.prepareQuadList();}
}
