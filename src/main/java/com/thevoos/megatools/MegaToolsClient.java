package com.thevoos.megatools;

import com.thevoos.megatools.client.ClientEvents;
import com.thevoos.megatools.client.DynamicLightsCompat;
import com.thevoos.megatools.client.AllthemodiumGuide;
import com.thevoos.megatools.client.ClientCommands;
import com.thevoos.megatools.client.FlatTextures;
import com.thevoos.megatools.client.PlateIndicator;
import com.thevoos.megatools.client.MegaToolArmPose;
import com.thevoos.megatools.client.MegaToolClientExtensions;
import com.thevoos.megatools.client.ModKeyMappings;
import com.thevoos.megatools.client.ToolHudOverlay;
import com.thevoos.megatools.client.ToolScreen;
import com.thevoos.megatools.client.ToolStatsAccess;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.tool.MegaToolMining;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Client entry point: registers key bindings, screens, overlays, render extensions and client listeners. */
@Mod(value = MegaTools.MODID, dist = Dist.CLIENT)
public class MegaToolsClient
{
    public MegaToolsClient(IEventBus modEventBus, ModContainer container)
    {
        MegaToolMining.setClientAttackDownSupplier(() ->
        {
            Minecraft mc = Minecraft.getInstance();
            return mc.options != null && mc.screen == null && mc.options.keyAttack.isDown();
        });

        // Registered early so dynamic lights mods find it before collecting their light sources.
        DynamicLightsCompat.init();

        ToolMenu.setClientLayoutFactory(ToolScreen::createLayout);

        container.registerExtensionPoint(IConfigScreenFactory.class,
                (mod, parent) -> new ConfigurationScreen(mod, parent, ToolStatsAccess::section));

        modEventBus.addListener(ModKeyMappings::onRegisterKeyMappings);
        modEventBus.addListener(ClientEvents::onRegisterScreens);
        modEventBus.addListener(ToolHudOverlay::onRegisterGuiLayers);
        modEventBus.addListener(MegaToolClientExtensions::onRegisterClientExtensions);
        modEventBus.addListener(AllthemodiumGuide::onAddPackFinders);
        modEventBus.addListener(FlatTextures::onAddPackFinders);
        modEventBus.addListener(PlateIndicator::onRegisterItemDecorations);
        modEventBus.addListener(MegaToolArmPose::onRegisterRenderStateModifiers);

        NeoForge.EVENT_BUS.addListener(ClientEvents::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientCommands::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onMouseButton);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onInteractionKey);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onMouseScroll);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onLoggingIn);
        NeoForge.EVENT_BUS.addListener(ClientEvents::onAttackEntity);
    }
}
