package br.com.petrickfaria.minemon.item;

import net.minecraft.world.item.Item;

public final class PokemonTreatItem extends Item {
    private final PokemonTreatType treatType;
    public PokemonTreatItem(PokemonTreatType treatType, Properties properties) {
        super(properties);
        this.treatType = treatType;
    }
    public PokemonTreatType getTreatType() { return treatType; }

    @Override
    public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltip,
                                net.minecraft.world.item.TooltipFlag flag) {
        tooltip.accept(net.minecraft.network.chat.Component.translatable("tooltip.minemon.breeding.stored"));
    }
}
