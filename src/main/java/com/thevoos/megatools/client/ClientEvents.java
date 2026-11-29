package com.thevoos.megatools.client;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapOrigin;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.menu.MenuStyle;
import com.thevoos.megatools.menu.ModMenus;
import com.thevoos.megatools.network.OpenToolGuiPayload;
import com.thevoos.megatools.network.SwapToolPayload;
import com.thevoos.megatools.network.SwitchPlatePayload;
import com.thevoos.megatools.network.ToggleAbilityPayload;
import com.thevoos.megatools.tool.AbilityToggles;
import com.thevoos.megatools.tool.MegaToolMining;
import com.thevoos.megatools.tool.MegaToolPoke;
import com.thevoos.megatools.tool.ToolSwapper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Client event handlers. */
public final class ClientEvents
{
    private ClientEvents() {}

    public static void onRegisterScreens(RegisterMenuScreensEvent event)
    {
        event.register(ModMenus.TOOL_MENU.get(), ToolScreen::new);
        event.register(ModMenus.SWAP_RULES_MENU.get(), SwapRulesScreen::new);
    }

    /** Start of the client tick; vanilla mining runs between this and the post event. */
    public static void onClientTickPre(ClientTickEvent.Pre event)
    {
        MegaToolMining.setClientInTick(true);
    }

    /** Updates auto-swap pre-selection, sends changed settings to the server and handles the mod's keys. */
    public static void onClientTick(ClientTickEvent.Post event)
    {
        MegaToolMining.setClientInTick(false); // HUD rendering after this isn't mining

        Minecraft mc = Minecraft.getInstance();
        MegaToolClientExtensions.tickEquip(mc);
        ShaderLightClient.tick(mc);
        if (mc.player == null || mc.level == null)
        {
            AutoSwapClient.clear();
            return;
        }

        AutoSwapClient.update(mc);
        MegaToolMining.syncClientSetting();

        // Drain all click counters so presses don't queue up.
        boolean openGui = false, switchPlate = false, swapTool = false, swapLast = false;
        while (ModKeyMappings.OPEN_GUI.consumeClick()) openGui = true;
        while (ModKeyMappings.SWITCH_PLATE.consumeClick()) switchPlate = true;
        while (ModKeyMappings.SWAP_TOOL.consumeClick()) swapTool = true;
        while (ModKeyMappings.SWAP_LAST.consumeClick()) swapLast = true;
        int toggles = 0; // bit i set when toggle key i was pressed
        for (int i = 0; i < ModKeyMappings.TOGGLES.length; i++)
            while (ModKeyMappings.TOGGLES[i].consumeClick()) toggles |= 1 << i;

        if (mc.screen != null)
            return;

        if (toggles != 0 && AbilityToggles.toolHand(mc.player) != null)
            for (int i = 0; i < ModKeyMappings.TOGGLES.length; i++)
                if ((toggles & 1 << i) != 0 && ModKeyMappings.toggleModifierMatches(ModKeyMappings.TOGGLES[i]))
                    ClientPacketDistributor.sendToServer(new ToggleAbilityPayload(i));

        ItemStack held = mc.player.getMainHandItem();

        if (openGui && ModKeyMappings.modifierMatches(ModKeyMappings.OPEN_GUI))
        {
            if (held.getItem() instanceof MultiToolItem)
            {
                // First open: let the player choose a menu, then open it.
                if (Config.MENU_STYLE.get() == MenuStyle.ASK)
                    mc.setScreen(new MenuStyleScreen());
                else
                    ClientPacketDistributor.sendToServer(OpenToolGuiPayload.INSTANCE);
            }
            return;
        }

        if (switchPlate && ModKeyMappings.modifierMatches(ModKeyMappings.SWITCH_PLATE))
        {
            if (held.getItem() instanceof MultiToolItem multiTool && multiTool.getTier().hasEnchantPlates())
                ClientPacketDistributor.sendToServer(SwitchPlatePayload.INSTANCE);
            return;
        }

        // Holding a swapped-out tool, this swaps back like R.
        if (swapLast && ModKeyMappings.modifierMatches(ModKeyMappings.SWAP_LAST))
        {
            if (held.has(ModDataComponents.SWAP_ORIGIN.get()))
                ClientPacketDistributor.sendToServer(new SwapToolPayload(ToolSwapper.SWAP_BACK));
            else if (held.getItem() instanceof MultiToolItem multiTool && multiTool.getTier().hasAutoSwap())
                ClientPacketDistributor.sendToServer(new SwapToolPayload(ToolSwapper.SWAP_LAST));
            return;
        }

        if (swapTool && ModKeyMappings.modifierMatches(ModKeyMappings.SWAP_TOOL))
            handleSwapKey(mc, held);
    }

    private static void handleSwapKey(Minecraft mc, ItemStack held)
    {
        if (held.has(ModDataComponents.SWAP_ORIGIN.get()))
        {
            ClientPacketDistributor.sendToServer(new SwapToolPayload(ToolSwapper.SWAP_BACK));
            return;
        }
        if (held.getItem() instanceof MultiToolItem multiTool && multiTool.getTier().hasAutoSwap())
        {
            int slot = AutoSwapClient.getPreselectedSlot();
            if (slot >= 0)
                ClientPacketDistributor.sendToServer(new SwapToolPayload(slot));
            else
                mc.player.sendOverlayMessage(Component.translatable("message.megatools.no_tool_selected"));
        }
    }

    /** A fresh attack press with the Mega Tool may break a block immediately, even within the hold delay. */
    public static void onMouseButton(InputEvent.MouseButton.Pre event)
    {
        Minecraft mc = Minecraft.getInstance();
        if (event.getAction() != GLFW.GLFW_PRESS || mc.screen != null || mc.player == null || mc.level == null)
            return;
        if (!mc.options.keyAttack.matchesMouse(new MouseButtonEvent(0.0D, 0.0D, event.getMouseButtonInfo())))
            return;
        if (!MegaToolMining.isMegaTool(mc.player.getMainHandItem()))
            return;

        MegaToolMining.markClientFreshClick(mc.level.getGameTime());
        MegaToolPoke.pressLocal(); // keep the tool tilted through a quick click
    }

    /** Records a right click with the Mega Tool, so the following ability swing plays (see MegaToolPoke). */
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getHand() != InteractionHand.MAIN_HAND
                || !MegaToolMining.isMegaTool(mc.player.getMainHandItem()))
            return;
        if (event.isUseItem())
            MegaToolPoke.markUseInput();
        else if (event.isAttack())
            MegaToolPoke.markAttackInput();
    }

    /** Shift + scroll cycles the auto-swap candidates instead of the hotbar. */
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || !Minecraft.getInstance().hasShiftDown() || event.getScrollDeltaY() == 0)
            return;
        // up: next, down: previous
        if (AutoSwapClient.cycle(event.getScrollDeltaY() > 0 ? 1 : -1))
            event.setCanceled(true);
    }

    /** Plays the poke when hitting an entity with the Mega Tool. */
    public static void onAttackEntity(AttackEntityEvent event)
    {
        ItemStack held = event.getEntity().getMainHandItem();
        if (event.getEntity().level().isClientSide() && MegaToolMining.isMegaTool(held) && !MultiToolItem.isBroken(held))
            MegaToolPoke.triggerLocal();
    }

    /** Re-reads the alias and default rule files on every join. */
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event)
    {
        ToolAliases.reload();
        DefaultSwapRules.reload();
        AutoSwapClient.clear(); // forces a new pre-selection with the new files
        MegaToolPoke.clearRemote();
        MegaToolMining.resetClient();   // hold-delay timers use the old world's game time
        ShaderLightClient.reset();
    }

    /** Warns that a swapped-out tool is carrying the tool it was swapped out of. */
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        SwapOrigin origin = event.getItemStack().get(ModDataComponents.SWAP_ORIGIN.get());
        if (origin != null)
        {
            event.getToolTip().add(Component.translatable("tooltip.megatools.swapped",
                    origin.tool().getHoverName(), ModKeyMappings.SWAP_TOOL.getTranslatedKeyMessage())
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
