package com.thevoos.megatools;

import com.thevoos.megatools.client.ClientEvents;
import com.thevoos.megatools.client.DynamicLightsCompat;
import com.thevoos.megatools.client.AllthemodiumGuide;
import com.thevoos.megatools.client.ClientCommands;
import com.thevoos.megatools.client.FlatTextures;
import com.thevoos.megatools.client.PlateIndicator;
import com.thevoos.megatools.client.MegaToolArmPose;
import com.thevoos.megatools.client.ModKeyMappings;
import com.thevoos.megatools.client.ToolHudOverlay;
import com.thevoos.megatools.client.ToolScreen;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.tool.MegaToolMining;
import net.minecraft.client.Minecraft;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;

/** Client setup, only loaded on the physical client. */
public final class MegaToolsClient
{
    private MegaToolsClient() {}

    public static void init(IEventBus modEventBus)
    {
        MegaToolMining.setClientAttackDownSupplier(() ->
        {
            Minecraft mc = Minecraft.getInstance();
            return mc.options != null && mc.screen == null && mc.options.keyAttack.isDown();
        });

        // Registered early so dynamic lights mods find it before collecting their light sources.
        DynamicLightsCompat.init();

        ToolMenu.setClientLayoutFactory(ToolScreen::createLayout);

        // Must be added to the ArmPose enum before any player model is drawn.
        MegaToolArmPose.init();

        modEventBus.addListener(ModKeyMappings::onRegisterKeyMappings);
        modEventBus.addListener(ClientEvents::onClientSetup);
        modEventBus.addListener(ToolHudOverlay::onRegisterGuiOverlays);
        modEventBus.addListener(AllthemodiumGuide::onAddPackFinders);
        modEventBus.addListener(FlatTextures::onAddPackFinders);
        modEventBus.addListener(PlateIndicator::onRegisterItemDecorations);

        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onClientTickPre);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ClientCommands::onRegisterClientCommands);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onMouseButton);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onInteractionKey);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onMouseScroll);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onItemTooltip);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onLoggingIn);
        MinecraftForge.EVENT_BUS.addListener(ClientEvents::onAttackEntity);
    }
}
