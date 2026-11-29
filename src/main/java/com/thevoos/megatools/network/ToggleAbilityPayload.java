package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** Client to server: flip the ability toggle with this {@code ToolSettings} bit on the held tool. */
public record ToggleAbilityPayload(int bit) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        buf.writeVarInt(bit);
    }

    public static ToggleAbilityPayload read(FriendlyByteBuf buf)
    {
        return new ToggleAbilityPayload(buf.readVarInt());
    }
}
