package com.thevoos.megatools.network;

import net.minecraft.network.FriendlyByteBuf;
import com.thevoos.megatools.component.SwapRules;

/** Client to server: the complete new rule list of the held tool. The server sanitizes it before storing. */
public record SetSwapRulesPayload(SwapRules rules) implements Payload
{
    @Override
    public void write(FriendlyByteBuf buf)
    {
        rules.write(buf);
    }

    public static SetSwapRulesPayload read(FriendlyByteBuf buf)
    {
        return new SetSwapRulesPayload(SwapRules.read(buf, SwapRules.MAX_TOTAL));
    }
}
