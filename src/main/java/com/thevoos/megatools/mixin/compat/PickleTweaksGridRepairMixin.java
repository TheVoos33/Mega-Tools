package com.thevoos.megatools.mixin.compat;

import com.thevoos.megatools.items.MultiToolItem;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the mod's tools to PickleTweaks' Grid Repair blacklist, which would otherwise bypass the mod's own
 * repair recipes. Optional mixin: does nothing without PickleTweaks or if its method changed.
 */
@Pseudo
@Mixin(targets = "com.blakebr0.pickletweaks.feature.crafting.GridRepairHelper", remap = false)
public abstract class PickleTweaksGridRepairMixin
{
    @Inject(method = "isBlacklisted", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void megatools$ownRepairRecipes(Item item, CallbackInfoReturnable<Boolean> cir)
    {
        if (item instanceof MultiToolItem)
            cir.setReturnValue(true);
    }
}
