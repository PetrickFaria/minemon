package br.com.petrickfaria.minemon.client;

import br.com.petrickfaria.minemon.menu.PokemonManagerScreen;
import br.com.petrickfaria.minemon.pokec.ActivePokemonData;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;

import java.util.List;

/** Client-only entry point for opening the Pokémon roster screen from a sync packet. */
public final class PokemonManagementClient {
    private PokemonManagementClient() { }

    public static void open(List<ActivePokemonData.Entry> entries) {
        Minecraft.getInstance().setScreen(new PokemonManagerScreen(entries));
    }
}
