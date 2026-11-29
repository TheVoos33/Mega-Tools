package com.thevoos.megatools.mixin;

import com.thevoos.megatools.tool.MegaToolMining;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces the result of {@code Player#getDestroySpeed} for the mod's tools (see {@code MegaToolMining}). The
 * result is computed after every BreakSpeed listener; the raised priority also runs this after other
 * mods' injections at the same point.
 */
@Mixin(value = Player.class, priority = 1500)
public abstract class PlayerMixin
{
    @Inject(method = "getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)F", at = @At("RETURN"), cancellable = true)
    private void megatools$finalDigSpeed(BlockState state, @Nullable BlockPos pos, CallbackInfoReturnable<Float> cir)
    {
        float speed = cir.getReturnValueF();
        float replaced = MegaToolMining.finalDigSpeed((Player) (Object) this, state, pos, speed);
        if (replaced != speed)
            cir.setReturnValue(replaced);
    }
}
