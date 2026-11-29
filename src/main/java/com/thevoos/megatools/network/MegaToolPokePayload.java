package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/** Server to client: the player with this entity id poked with a Mega Tool; plays the third-person animation. */
public record MegaToolPokePayload(int entityId) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        buf.writeVarInt(entityId);
    }

    public static MegaToolPokePayload read(FriendlyByteBuf buf)
    {
        return new MegaToolPokePayload(buf.readVarInt());
    }
}
