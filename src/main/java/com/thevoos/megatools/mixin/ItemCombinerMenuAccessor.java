package com.thevoos.megatools.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accessor for the input and result containers of item combiner menus (anvil, smithing table). */
@Mixin(ItemCombinerMenu.class)
public interface ItemCombinerMenuAccessor
{
    @Accessor("inputSlots")
    Container megatools$getInputSlots();

    @Accessor("resultSlots")
    ResultContainer megatools$getResultSlots();
}
