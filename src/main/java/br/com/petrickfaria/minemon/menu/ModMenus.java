package br.com.petrickfaria.minemon.menu;
import br.com.petrickfaria.minemon.Minemon;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModMenus {
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS=DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.MENU,Minemon.MOD_ID);
    public static final Supplier<net.minecraft.world.inventory.MenuType<PokecMenu>> POKEC=MENUS.register("pokec",()->IMenuTypeExtension.create(PokecMenu::new));
    public static final Supplier<net.minecraft.world.inventory.MenuType<RocketTradeMenu>> ROCKET_TRADE=MENUS.register("rocket_trade",()->IMenuTypeExtension.create(RocketTradeMenu::new));
    public static final Supplier<net.minecraft.world.inventory.MenuType<PokemonInfoMenu>> POKEMON_INFO=MENUS.register("pokemon_info",()->IMenuTypeExtension.create(PokemonInfoMenu::new));
    private ModMenus(){}
}
