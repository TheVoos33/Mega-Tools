package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Client to server: whether a shader pack is active. While it is, the shader lights the held tool and the
 * server places no light blocks for this player. Sent on join and on change.
 */
public record ShaderLightPayload(boolean shaderActive) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        buf.writeBoolean(shaderActive);
    }

    public static ShaderLightPayload read(FriendlyByteBuf buf)
    {
        return new ShaderLightPayload(buf.readBoolean());
    }
}
