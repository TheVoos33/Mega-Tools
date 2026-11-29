package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** The torches in a torch slot, stored as type and count because the count (up to 256) exceeds a stack's limit. */
public record StoredTorches(ItemStack type, int count)
{
    public static final int MAX = 256;

    public static final Codec<StoredTorches> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("type").forGetter(StoredTorches::type),
            Codec.intRange(1, MAX).fieldOf("count").forGetter(StoredTorches::count)
    ).apply(instance, StoredTorches::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, StoredTorches> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, StoredTorches::type,
            ByteBufCodecs.VAR_INT, StoredTorches::count,
            StoredTorches::new);

    /** Returns the torches as one stack, which may exceed the normal stack size. */
    public ItemStack asStack()
    {
        return type.copyWithCount(count);
    }

    // ItemStack uses identity equality; compare contents instead.
    @Override
    public boolean equals(Object o)
    {
        return o instanceof StoredTorches other && count == other.count && ItemStack.isSameItemSameComponents(type, other.type);
    }

    @Override
    public int hashCode()
    {
        return 31 * ItemStack.hashItemAndComponents(type) + count;
    }
}
