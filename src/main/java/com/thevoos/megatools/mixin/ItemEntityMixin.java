package com.thevoos.megatools.mixin;

import com.thevoos.megatools.tool.ToolSwapper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes a dropped swapped-out tool as fire resistant as the tool it carries, and a dropped Mega Tool (or a
 * swapped-out tool carrying one) immune to damage. Despawning is unchanged.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin
{
    @Inject(method = "fireImmune", at = @At("RETURN"), cancellable = true)
    private void megatools$fireImmune(CallbackInfoReturnable<Boolean> cir)
    {
        ItemEntity self = (ItemEntity) (Object) this;
        if (!cir.getReturnValueZ() && ToolSwapper.carriesFireproofTool(self.getItem(), self.damageSources().inFire()))
            cir.setReturnValue(true);
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void megatools$hurtServer(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> cir)
    {
        if (resists(((ItemEntity) (Object) this).getItem(), source))
            cir.setReturnValue(false);
    }

    @Inject(method = "hurtClient", at = @At("HEAD"), cancellable = true)
    private void megatools$hurtClient(DamageSource source, CallbackInfoReturnable<Boolean> cir)
    {
        if (resists(((ItemEntity) (Object) this).getItem(), source))
            cir.setReturnValue(false);
    }

    /** Returns whether the dropped stack ignores {@code source}; void and {@code /kill} still destroy a Mega Tool, as they do invulnerable entities. */
    private static boolean resists(ItemStack stack, DamageSource source)
    {
        return ToolSwapper.carriesFireproofTool(stack, source)
                || ToolSwapper.holdsMegaTool(stack) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
