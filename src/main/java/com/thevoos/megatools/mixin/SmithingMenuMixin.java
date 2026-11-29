package com.thevoos.megatools.mixin;

import com.thevoos.megatools.items.MultiToolItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Resets durability when a tool is upgraded to another tier in a smithing table. Everything else is copied,
 * but the old tool's wear shouldn't carry over to a tool with a different maximum durability.
 */
@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin
{
    @Inject(method = "createResult", at = @At("TAIL"))
    private void megatools$freshUpgradedTool(CallbackInfo ci)
    {
        ItemCombinerMenuAccessor menu = (ItemCombinerMenuAccessor) this;
        ItemStack result = menu.megatools$getResultSlots().getItem(0);
        ItemStack base = menu.megatools$getInputSlots().getItem(1);
        if (result.getItem() instanceof MultiToolItem && base.getItem() instanceof MultiToolItem && result.getItem() != base.getItem())
            result.remove(DataComponents.DAMAGE);
    }
}
