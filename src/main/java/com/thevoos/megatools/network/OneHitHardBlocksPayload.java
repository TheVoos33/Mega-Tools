package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** Client to server: the player's one-hit hard blocks setting. Sent on joining and whenever it changes. */
public record OneHitHardBlocksPayload(boolean oneHit) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        buf.writeBoolean(oneHit);
    }

    public static OneHitHardBlocksPayload read(FriendlyByteBuf buf)
    {
        return new OneHitHardBlocksPayload(buf.readBoolean());
    }
}
