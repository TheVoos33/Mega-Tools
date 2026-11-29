package com.thevoos.megatools.network;

import com.thevoos.megatools.MegaTools;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player's one-hit hard blocks setting. Sent on joining and whenever it changes. */
public record OneHitHardBlocksPayload(boolean oneHit) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<OneHitHardBlocksPayload> TYPE = new CustomPacketPayload.Type<>(MegaTools.id("one_hit_hard_blocks"));
    public static final StreamCodec<ByteBuf, OneHitHardBlocksPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, OneHitHardBlocksPayload::oneHit,
            OneHitHardBlocksPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
