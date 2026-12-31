package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.Minemon;
import br.com.petrickfaria.minemon.pokec.TrainerProgression;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.systems.RenderSystem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;

/** Separate Trainer Pokémon experience strip, positioned above the vanilla XP bar. */
@net.neoforged.fml.common.EventBusSubscriber(modid = Minemon.MOD_ID, value = Dist.CLIENT)
public final class TrainerHud {
    private static volatile int level = 1;
    private static volatile double xp;

    public static void update(int nextLevel, double nextXp) {
        level = Math.max(1, Math.min(TrainerProgression.MAX_LEVEL, nextLevel));
        xp = Double.isFinite(nextXp) ? Math.max(0.0D, nextXp) : 0.0D;
    }

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CONTEXTUAL_INFO_BAR, Identifier.fromNamespaceAndPath(Minemon.MOD_ID, "trainer"), TrainerHud::render);
    }

    private static void render(net.minecraft.client.gui.GuiGraphics gui, net.minecraft.client.DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) return;
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();
        int x = width / 2 - 91, y = height - 48;
        double needed = TrainerProgression.xpToNext(level);
        float progress = Double.isInfinite(needed) ? 1.0F : (float)Math.min(1.0D, xp / needed);
        var pipeline = net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED;
        gui.blitSprite(pipeline, Identifier.withDefaultNamespace("hud/experience_bar_background"), x, y, 182, 5);
        int fill = Math.round(progress * 182);
        if (fill > 0) gui.blitSprite(pipeline, Identifier.withDefaultNamespace("hud/experience_bar_progress"), 182, 5, 0, 0, x, y, fill, 5, 0xFF00BFFF);
        String label = "Treinador Pokémon Lv. " + level;
        gui.drawCenteredString(minecraft.font, label, width / 2, y - 10, 0xFFFFFFFF);
    }

    private TrainerHud() { }
}
