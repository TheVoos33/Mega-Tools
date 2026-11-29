package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/**
 * The stored tool a tool last swapped to, used by "swap to last tool". The slot is tried first, then the
 * first stored tool of the same item.
 */
public record LastSwap(int slot, Item item)
{
    /** Item codec that reads an unknown id as air instead of failing, so a removed mod can't break the tool. */
    private static final Codec<Item> LENIENT_ITEM = ResourceLocation.CODEC.xmap(BuiltInRegistries.ITEM::get, BuiltInRegistries.ITEM::getKey);

    public static final Codec<LastSwap> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("slot").forGetter(LastSwap::slot),
            LENIENT_ITEM.fieldOf("item").forGetter(LastSwap::item)
    ).apply(instance, LastSwap::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, LastSwap> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LastSwap::slot,
            ByteBufCodecs.registry(Registries.ITEM), LastSwap::item,
            LastSwap::new);
}
