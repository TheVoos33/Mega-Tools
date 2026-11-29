package com.thevoos.megatools.network;

import com.thevoos.megatools.tool.MegaToolPoke;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers the mod's packets. The server validates every client packet before acting on it. */
public final class ModNetworking
{
    private ModNetworking() {}

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event)
    {
        // Protocol version; bump when a packet format changes.
        PayloadRegistrar registrar = event.registrar("6");

        registrar.playToServer(OpenToolGuiPayload.TYPE, OpenToolGuiPayload.STREAM_CODEC, ServerPayloadHandler::handleOpenGui);
        registrar.playToServer(SwitchPlatePayload.TYPE, SwitchPlatePayload.STREAM_CODEC, ServerPayloadHandler::handleSwitchPlate);
        registrar.playToServer(SwapToolPayload.TYPE, SwapToolPayload.STREAM_CODEC, ServerPayloadHandler::handleSwapTool);
        registrar.playToServer(RenameToolPayload.TYPE, RenameToolPayload.STREAM_CODEC, ServerPayloadHandler::handleRename);
        registrar.playToServer(MegaToolBreakPayload.TYPE, MegaToolBreakPayload.STREAM_CODEC, ServerPayloadHandler::handleMegaToolBreak);
        registrar.playToServer(OpenSwapRulesPayload.TYPE, OpenSwapRulesPayload.STREAM_CODEC, ServerPayloadHandler::handleOpenSwapRules);
        registrar.playToServer(SetSwapRulesPayload.TYPE, SetSwapRulesPayload.STREAM_CODEC, ServerPayloadHandler::handleSetSwapRules);
        registrar.playToServer(ApplyDefaultRulesPayload.TYPE, ApplyDefaultRulesPayload.STREAM_CODEC, ServerPayloadHandler::handleApplyDefaultRules);
        registrar.playToServer(ShaderLightPayload.TYPE, ShaderLightPayload.STREAM_CODEC, ServerPayloadHandler::handleShaderLight);
        registrar.playToServer(OneHitHardBlocksPayload.TYPE, OneHitHardBlocksPayload.STREAM_CODEC, ServerPayloadHandler::handleOneHitHardBlocks);
        registrar.playToServer(ToggleAbilityPayload.TYPE, ToggleAbilityPayload.STREAM_CODEC, ServerPayloadHandler::handleToggleAbility);

        // MegaToolPoke has no client-only imports, so this is safe on a dedicated server.
        registrar.playToClient(MegaToolPokePayload.TYPE, MegaToolPokePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> MegaToolPoke.triggerRemote(payload.entityId())));
        registrar.playToClient(ToolStatsPayload.TYPE, ToolStatsPayload.STREAM_CODEC, ToolStatsPayload::handle);
    }
}
