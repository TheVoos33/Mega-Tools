package com.thevoos.megatools.mixin.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.thevoos.megatools.client.ToolScreen;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Handles the quick-swap key in the mod's screens before anything else, so recipe viewers that read key
 * presses first (EMI shows recipes on R) don't take it. Other keys are unaffected.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin
{
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void megatools$quickSwapFirst(long window, int action, KeyEvent event, CallbackInfo ci)
    {
        if (action == GLFW.GLFW_PRESS
                && minecraft.screen instanceof ToolScreen toolScreen
                && window == minecraft.getWindow().handle()
                && !InputConstants.isKeyDown(minecraft.getWindow(), GLFW.GLFW_KEY_F3) // F3 debug combinations
                && toolScreen.tryQuickSwap(event))
            ci.cancel();
    }
}
