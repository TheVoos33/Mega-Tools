package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** Client to server: the Mega Tool breaks the block being dug now. Sent just before vanilla's dig packet. */
public record MegaToolBreakPayload() implements Payload
{
    public static final MegaToolBreakPayload INSTANCE = new MegaToolBreakPayload();

    @Override
    public void write(FriendlyByteBuf buf)
    {
    }
}
