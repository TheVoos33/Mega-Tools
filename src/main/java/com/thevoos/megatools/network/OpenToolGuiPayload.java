package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** Client to server: open the held tool's menu. */
public record OpenToolGuiPayload() implements Payload
{
    public static final OpenToolGuiPayload INSTANCE = new OpenToolGuiPayload();

    @Override
    public void write(FriendlyByteBuf buf)
    {
    }
}
