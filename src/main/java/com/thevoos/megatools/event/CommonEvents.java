package com.thevoos.megatools.event;

import com.thevoos.megatools.command.MegaToolsCommand;
import com.thevoos.megatools.items.EnchantmentPlateItem;
import com.thevoos.megatools.recipe.ToolCarryOver;
import com.thevoos.megatools.tool.AnvilGuard;
import com.thevoos.megatools.tool.DisabledToolHandler;
import com.thevoos.megatools.tool.LostToolTracker;
import com.thevoos.megatools.tool.MegaToolMining;
import com.thevoos.megatools.tool.ToolLightManager;
import com.thevoos.megatools.tool.PlateHelper;
import com.thevoos.megatools.tool.SwapOriginGuard;
import com.thevoos.megatools.tool.ToolSwapper;
import com.thevoos.megatools.tool.TorchPickup;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.common.MinecraftForge;

/** Registers the gameplay listeners on the game event bus; runs on both sides. */
public final class CommonEvents
{
    private CommonEvents() {}

    public static void register()
    {
        MinecraftForge.EVENT_BUS.addListener(MegaToolMining::onBlockBroken);
        MinecraftForge.EVENT_BUS.addListener(MegaToolMining::onLeftClickBlock);
        MinecraftForge.EVENT_BUS.addListener(MegaToolMining::onAttackEntity);
        MinecraftForge.EVENT_BUS.addListener(MegaToolMining::onLogout);
        MinecraftForge.EVENT_BUS.addListener(MegaToolMining::onServerStopped);

        MinecraftForge.EVENT_BUS.addListener(PlateHelper::onAnvilUpdate);
        MinecraftForge.EVENT_BUS.addListener(EnchantmentPlateItem::onTagsUpdated);

        MinecraftForge.EVENT_BUS.addListener(ToolSwapper::onItemDestroyed);
        MinecraftForge.EVENT_BUS.addListener(ToolSwapper::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(ToolSwapper::onLogout);
        MinecraftForge.EVENT_BUS.addListener(ToolSwapper::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(SwapOriginGuard::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(SwapOriginGuard::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(SwapOriginGuard::onLogout);
        MinecraftForge.EVENT_BUS.addListener(SwapOriginGuard::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(LostToolTracker::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(LostToolTracker::onEntityJoin);
        MinecraftForge.EVENT_BUS.addListener(LostToolTracker::onLogout);
        MinecraftForge.EVENT_BUS.addListener(LostToolTracker::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(LostToolTracker::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(AnvilGuard::onAnvilUpdate);

        MinecraftForge.EVENT_BUS.addListener(DisabledToolHandler::onLeftClickBlock);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, DisabledToolHandler::onAttackEntity); // before the Mega Tool's poke
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, DisabledToolHandler::onBlockBroken); // before MegaToolMining consumes the granted break

        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onPlayerTick);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onServerTick);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onLogout);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onChangeDimension);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onDeath);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onServerStopped);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onChunkSent);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onChunkUnwatch);
        MinecraftForge.EVENT_BUS.addListener(ToolLightManager::onBlockPlaced);     // a tool light inside a portal frame stops the portal from forming

        MinecraftForge.EVENT_BUS.addListener(TorchPickup::onItemPickup);

        MinecraftForge.EVENT_BUS.addListener(ToolCarryOver::onItemCrafted);

        MinecraftForge.EVENT_BUS.addListener(com.thevoos.megatools.network.ToolStatsPayload::onPlayerLoggedIn);

        MinecraftForge.EVENT_BUS.addListener(MegaToolsCommand::onRegisterCommands);
    }
}
