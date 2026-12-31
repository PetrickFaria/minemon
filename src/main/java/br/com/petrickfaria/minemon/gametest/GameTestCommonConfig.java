package br.com.petrickfaria.minemon.gametest;

import br.com.petrickfaria.minemon.config.MinemonConfig;

final class GameTestCommonConfig implements AutoCloseable {
    private final int chance = MinemonConfig.TAME_CHANCE_PERCENT.get();
    static GameTestCommonConfig isolate() { return new GameTestCommonConfig(); }
    @Override public void close() {
        MinemonConfig.TAME_CHANCE_PERCENT.set(chance);
        MinemonConfig.SPEC.afterReload();
    }
}
