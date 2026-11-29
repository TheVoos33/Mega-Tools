package com.thevoos.megatools.network;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.component.SwapRules;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the complete new rule list of the held tool. The server sanitizes it before storing. */
public record SetSwapRulesPayload(SwapRules rules) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<SetSwapRulesPayload> TYPE = new CustomPacketPayload.Type<>(MegaTools.id("set_swap_rules"));
    public static final StreamCodec<ByteBuf, SetSwapRulesPayload> STREAM_CODEC = StreamCodec.composite(
            SwapRules.STREAM_CODEC, SetSwapRulesPayload::rules,
            SetSwapRulesPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
