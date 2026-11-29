package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** A mod packet, written by {@link #write} and read by the reader registered in {@code ModNetworking}. */
public interface Payload
{
    void write(FriendlyByteBuf buf);
}
