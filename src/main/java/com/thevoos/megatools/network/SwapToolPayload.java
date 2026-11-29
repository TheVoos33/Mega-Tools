package com.thevoos.megatools.network;

import com.thevoos.megatools.MegaTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: swap to the stored tool in {@code slot}, or use {@code ToolSwapper.SWAP_BACK} /
 * {@code ToolSwapper.SWAP_LAST}.
 */
public record SwapToolPayload(int slot) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<SwapToolPayload> TYPE = new CustomPacketPayload.Type<>(MegaTools.id("swap_tool"));
    public static final StreamCodec<ByteBuf, SwapToolPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SwapToolPayload::slot,
            SwapToolPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
