package br.com.petrickfaria.minemon.registry;
import br.com.petrickfaria.minemon.Minemon;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;
public final class ModRecipes {
 public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(net.minecraft.core.registries.BuiltInRegistries.RECIPE_SERIALIZER,Minemon.MOD_ID);
 public static final Supplier<RecipeSerializer<br.com.petrickfaria.minemon.item.EmptyBallUpgradeRecipe>> EMPTY_BALL_UPGRADE=SERIALIZERS.register("empty_ball_upgrade",br.com.petrickfaria.minemon.item.EmptyBallUpgradeRecipe.Serializer::new);
 private ModRecipes(){}
}
