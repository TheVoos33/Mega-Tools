package com.thevoos.megatools.network;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.component.SwapRules;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client to server: default rules from the player's {@code megatools-default-rules.json} that the held
 * tool hasn't received yet. The server ignores the packet if the tool already has every rule in {@code applied}.
 *
 * @param applied the default rules as written in the file, recorded on the tool so each is copied only once
 * @param add     the filters to add to the tool; empty when only {@code applied} is updated
 */
public record ApplyDefaultRulesPayload(SwapRules applied, SwapRules add) implements CustomPacketPayload
{
    public static final CustomPacketPayload.Type<ApplyDefaultRulesPayload> TYPE = new CustomPacketPayload.Type<>(MegaTools.id("apply_default_rules"));
    public static final StreamCodec<ByteBuf, ApplyDefaultRulesPayload> STREAM_CODEC = StreamCodec.composite(
            SwapRules.APPLIED_STREAM_CODEC, ApplyDefaultRulesPayload::applied,
            SwapRules.STREAM_CODEC, ApplyDefaultRulesPayload::add,
            ApplyDefaultRulesPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type()
    {
        return TYPE;
    }
}
