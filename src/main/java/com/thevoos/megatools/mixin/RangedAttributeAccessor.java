package com.thevoos.megatools.mixin;

import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accessor used to raise the attack damage attribute's upper limit. */
@Mixin(RangedAttribute.class)
public interface RangedAttributeAccessor
{
    @Mutable
    @Accessor("maxValue")
    void megatools$setMaxValue(double maxValue);
}
