package com.thevoos.megatools.mixin;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clears the anvil output before it is recomputed. Forge returns early when AnvilUpdateEvent is cancelled
 * and leaves the previous output in place, which could be taken and consume the new right-hand input.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin
{
    @Inject(method = "createResult", at = @At("HEAD"))
    private void megatools$clearResult(CallbackInfo ci)
    {
        ((ItemCombinerMenuAccessor) this).megatools$getResultSlots().setItem(0, ItemStack.EMPTY);
    }
}
