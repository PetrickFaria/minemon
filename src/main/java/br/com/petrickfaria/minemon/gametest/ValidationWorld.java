package br.com.petrickfaria.minemon.gametest;

import net.minecraft.client.Minecraft;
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
}
