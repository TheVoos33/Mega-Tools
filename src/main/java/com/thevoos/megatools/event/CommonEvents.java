package com.thevoos.megatools.event;

import com.thevoos.megatools.command.MegaToolsCommand;
import com.thevoos.megatools.items.EnchantmentPlateItem;
import com.thevoos.megatools.recipe.ToolCarryOver;
import com.thevoos.megatools.tool.AnvilGuard;
import com.thevoos.megatools.tool.DisabledToolHandler;
import com.thevoos.megatools.tool.MegaToolMining;
import com.thevoos.megatools.tool.ToolLightManager;
import com.thevoos.megatools.tool.PlateHelper;
import com.thevoos.megatools.tool.ToolSwapper;
import com.thevoos.megatools.tool.TorchPickup;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/** Registers the gameplay listeners on the game event bus; runs on both sides. */
public final class CommonEvents
{
    private CommonEvents() {}

    public static void register()
    {
        NeoForge.EVENT_BUS.addListener(MegaToolMining::onBlockBroken);
        NeoForge.EVENT_BUS.addListener(MegaToolMining::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(MegaToolMining::onAttackEntity);
        NeoForge.EVENT_BUS.addListener(MegaToolMining::onLogout);
        NeoForge.EVENT_BUS.addListener(MegaToolMining::onServerStopped);

        NeoForge.EVENT_BUS.addListener(PlateHelper::onAnvilUpdate);
        NeoForge.EVENT_BUS.addListener(EnchantmentPlateItem::onTagsUpdated);

        NeoForge.EVENT_BUS.addListener(ToolSwapper::onItemDestroyed);
        NeoForge.EVENT_BUS.addListener(ToolSwapper::onServerTick);
        NeoForge.EVENT_BUS.addListener(ToolSwapper::onLogout);
        NeoForge.EVENT_BUS.addListener(ToolSwapper::onServerStopped);
        NeoForge.EVENT_BUS.addListener(AnvilGuard::onAnvilUpdate);

        NeoForge.EVENT_BUS.addListener(DisabledToolHandler::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DisabledToolHandler::onAttackEntity); // before the Mega Tool's poke
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, DisabledToolHandler::onBlockBroken); // before MegaToolMining consumes the granted break

        NeoForge.EVENT_BUS.addListener(ToolLightManager::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onServerTick);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onLogout);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onChangeDimension);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onDeath);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onServerStopping);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onServerStopped);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onChunkSent);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onChunkUnwatch);
        NeoForge.EVENT_BUS.addListener(ToolLightManager::onBlockPlaced);     // a tool light inside a portal frame stops the portal from forming

        NeoForge.EVENT_BUS.addListener(TorchPickup::onItemPickup);

        NeoForge.EVENT_BUS.addListener(ToolCarryOver::onItemCrafted);

        NeoForge.EVENT_BUS.addListener(com.thevoos.megatools.network.ToolStatsPayload::onPlayerLoggedIn);

        NeoForge.EVENT_BUS.addListener(MegaToolsCommand::onRegisterCommands);
    }
}
