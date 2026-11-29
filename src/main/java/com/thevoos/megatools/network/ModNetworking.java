package com.thevoos.megatools.network;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.tool.MegaToolPoke;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Function;

/** Registers the mod's packets. The server validates every client packet before acting on it. */
public final class ModNetworking
{
    private ModNetworking() {}

    /** Protocol version; bump when a packet format changes. */
    private static final String PROTOCOL = "6";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(MegaTools.id("main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static int nextId = 0;

    /** Registers the packets; called from the mod constructor. */
    public static void register()
    {
        toServer(OpenToolGuiPayload.class, buf -> OpenToolGuiPayload.INSTANCE, ServerPayloadHandler::handleOpenGui);
        toServer(SwitchPlatePayload.class, buf -> SwitchPlatePayload.INSTANCE, ServerPayloadHandler::handleSwitchPlate);
        toServer(SwapToolPayload.class, SwapToolPayload::read, ServerPayloadHandler::handleSwapTool);
        toServer(RenameToolPayload.class, RenameToolPayload::read, ServerPayloadHandler::handleRename);
        toServer(MegaToolBreakPayload.class, buf -> MegaToolBreakPayload.INSTANCE, ServerPayloadHandler::handleMegaToolBreak);
        toServer(OpenSwapRulesPayload.class, buf -> OpenSwapRulesPayload.INSTANCE, ServerPayloadHandler::handleOpenSwapRules);
        toServer(SetSwapRulesPayload.class, SetSwapRulesPayload::read, ServerPayloadHandler::handleSetSwapRules);
        toServer(ApplyDefaultRulesPayload.class, ApplyDefaultRulesPayload::read, ServerPayloadHandler::handleApplyDefaultRules);
        toServer(ShaderLightPayload.class, ShaderLightPayload::read, ServerPayloadHandler::handleShaderLight);
        toServer(ToggleAbilityPayload.class, ToggleAbilityPayload::read, ServerPayloadHandler::handleToggleAbility);
        toServer(OneHitHardBlocksPayload.class, OneHitHardBlocksPayload::read, ServerPayloadHandler::handleOneHitHardBlocks);

        // MegaToolPoke has no client-only imports, so this is safe on a dedicated server.
        toClient(MegaToolPokePayload.class, MegaToolPokePayload::read,
                (payload, context) -> context.enqueueWork(() -> MegaToolPoke.triggerRemote(payload.entityId())));
        toClient(ToolStatsPayload.class, ToolStatsPayload::read, ToolStatsPayload::handle);
    }

    private static <T extends Payload> void toServer(Class<T> type, Function<FriendlyByteBuf, T> reader, BiConsumer<T, PayloadContext> handler)
    {
        add(type, reader, handler, NetworkDirection.PLAY_TO_SERVER);
    }

    private static <T extends Payload> void toClient(Class<T> type, Function<FriendlyByteBuf, T> reader, BiConsumer<T, PayloadContext> handler)
    {
        add(type, reader, handler, NetworkDirection.PLAY_TO_CLIENT);
    }

    // Handlers move their work to the main thread themselves.
    private static <T extends Payload> void add(Class<T> type, Function<FriendlyByteBuf, T> reader, BiConsumer<T, PayloadContext> handler, NetworkDirection direction)
    {
        CHANNEL.messageBuilder(type, nextId++, direction)
                .encoder(Payload::write)
                .decoder(reader)
                .consumerNetworkThread((payload, context) ->
                {
                    handler.accept(payload, new PayloadContext(context.get()));
                    context.get().setPacketHandled(true);
                })
                .add();
    }
}
