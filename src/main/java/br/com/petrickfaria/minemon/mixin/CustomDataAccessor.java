package br.com.petrickfaria.minemon.mixin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CustomData.class)
public interface CustomDataAccessor {
    /** The component owns this tag. Callers must copy before modifying it. */
    @Accessor("tag")
    CompoundTag minemon$readOnlyTag();
}
