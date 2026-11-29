package com.thevoos.megatools.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

/** Accessor for the player an item entity is reserved for. */
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor
{
    @Accessor("target")
    UUID megatools$getTarget();
}
