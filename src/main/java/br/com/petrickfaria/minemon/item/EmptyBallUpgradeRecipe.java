package br.com.petrickfaria.minemon.item;

import br.com.petrickfaria.minemon.registry.ModItems;
import br.com.petrickfaria.minemon.registry.ModRecipes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** A customized or occupied ball must never be consumed as raw material. */
public final class EmptyBallUpgradeRecipe extends ShapedRecipe {
    private EmptyBallUpgradeRecipe(ShapedRecipe recipe) {
        super(recipe.group(), recipe.category(), recipe.pattern,
                recipe.assemble(CraftingInput.EMPTY, HolderLookup.Provider.create(java.util.stream.Stream.empty())),
                recipe.showNotification());
    }

    @Override public boolean matches(CraftingInput input, Level level) {
        if (!super.matches(input, level)) return false;
        for (var stack : input.items()) {
            if (stack.is(ModItems.POKEBALL.get()) && (PokeballItem.isOccupied(stack)
                    || stack.has(DataComponents.CUSTOM_DATA) || !stack.getComponentsPatch().isEmpty())) return false;
        }
        return true;
    }

    @Override public RecipeSerializer<EmptyBallUpgradeRecipe> getSerializer() {
        return ModRecipes.EMPTY_BALL_UPGRADE.get();
    }

    public static final class Serializer implements RecipeSerializer<EmptyBallUpgradeRecipe> {
        @Override public MapCodec<EmptyBallUpgradeRecipe> codec() {
            return ShapedRecipe.Serializer.CODEC.xmap(EmptyBallUpgradeRecipe::new, recipe -> recipe);
        }
        @Override public StreamCodec<RegistryFriendlyByteBuf, EmptyBallUpgradeRecipe> streamCodec() {
            return ShapedRecipe.Serializer.STREAM_CODEC.map(EmptyBallUpgradeRecipe::new, recipe -> recipe);
        }
    }
}
