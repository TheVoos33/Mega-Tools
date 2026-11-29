package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Attached to a tool swapped out of a tool's storage. Holds the complete original tool and the storage slot
 * the swapped-out tool came from, so swapping back restores both.
 *
 * <p>{@link #tool()} must not be modified; copy it first.
 */
public record SwapOrigin(ItemStack tool, int slot)
{
    public static final Codec<SwapOrigin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("tool").forGetter(SwapOrigin::tool),
            Codec.INT.fieldOf("slot").forGetter(SwapOrigin::slot)
    ).apply(instance, SwapOrigin::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SwapOrigin> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, SwapOrigin::tool,
            ByteBufCodecs.VAR_INT, SwapOrigin::slot,
            SwapOrigin::new);

    // ItemStack uses identity equality; compare contents instead.
    @Override
    public boolean equals(Object o)
    {
        return o instanceof SwapOrigin other && slot == other.slot && ItemStack.matches(tool, other.tool);
    }

    @Override
    public int hashCode()
    {
        return 31 * ItemStack.hashItemAndComponents(tool) + slot;
    }
}
