package com.thevoos.megatools.mixin;

import com.thevoos.megatools.tool.ToolSwapper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Gives back the tool carried by a swapped-out tool that breaks from durability loss. Many breaks, such as
 * shearing a pumpkin or beehive, fire no destroy-item event.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin
{
    @Inject(method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void megatools$restoreCarriedTool(int amount, ServerLevel level, @Nullable LivingEntity owner, Consumer<Item> onBreak, CallbackInfo ci)
    {
        ToolSwapper.onToolBreaking((ItemStack) (Object) this, owner);
    }
}
