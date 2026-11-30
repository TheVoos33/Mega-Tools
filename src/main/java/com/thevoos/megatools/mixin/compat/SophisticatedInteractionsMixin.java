package com.thevoos.megatools.mixin.compat;

import com.thevoos.megatools.client.SwapRulesScreen;
import com.thevoos.megatools.client.ToolScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Keeps Sophisticated Inventory Interactions' search, sort and transfer controls out of the Mega Tools menus,
 * where they cover the title bar buttons and would move the special slots. Optional mixin: does nothing
 * without that mod or if its method changed.
 */
@Pseudo
@Mixin(targets = "net.p3pp3rf1y.sophisticatedinventoryinteractions.client.ScreenInteractionInjector", remap = false)
public abstract class SophisticatedInteractionsMixin
{
    @Inject(method = "getOrResolveScreenContext", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void megatools$skipOwnScreens(AbstractContainerScreen<?> screen, CallbackInfoReturnable<Optional<?>> cir)
    {
        if (screen instanceof ToolScreen || screen instanceof SwapRulesScreen)
            cir.setReturnValue(Optional.empty());
    }
}
