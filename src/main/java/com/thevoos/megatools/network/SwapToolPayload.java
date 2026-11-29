package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Client to server: swap to the stored tool in {@code slot}, or use {@code ToolSwapper.SWAP_BACK} /
 * {@code ToolSwapper.SWAP_LAST}.
 */
public record SwapToolPayload(int slot) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        buf.writeVarInt(slot);
    }

    public static SwapToolPayload read(FriendlyByteBuf buf)
    {
        return new SwapToolPayload(buf.readVarInt());
    }
}
