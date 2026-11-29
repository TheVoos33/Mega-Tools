package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;
import com.thevoos.megatools.component.SwapRules;

/**
 * Client to server: default rules from the player's {@code megatools-default-rules.json} that the held
 * tool hasn't received yet. The server ignores the packet if the tool already has every rule in {@code applied}.
 *
 * @param applied the default rules as written in the file, recorded on the tool so each is copied only once
 * @param add     the filters to add to the tool; empty when only {@code applied} is updated
 */
public record ApplyDefaultRulesPayload(SwapRules applied, SwapRules add) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        applied.write(buf);
        add.write(buf);
    }

    public static ApplyDefaultRulesPayload read(FriendlyByteBuf buf)
    {
        return new ApplyDefaultRulesPayload(SwapRules.read(buf, SwapRules.MAX_APPLIED), SwapRules.read(buf, SwapRules.MAX_TOTAL));
    }
}
