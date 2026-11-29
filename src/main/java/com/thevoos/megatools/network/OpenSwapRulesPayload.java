package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** Client to server: open the held tool's Swap Rules menu. */
public record OpenSwapRulesPayload() implements Payload
{
    public static final OpenSwapRulesPayload INSTANCE = new OpenSwapRulesPayload();

    @Override
    public void write(FriendlyByteBuf buf)
    {
    }
}
