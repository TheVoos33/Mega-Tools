package com.thevoos.megatools.network;

import com.thevoos.megatools.component.SwapRules;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.menu.SwapRulesMenu;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.tool.MegaToolMining;
import com.thevoos.megatools.tool.AbilityToggles;
import com.thevoos.megatools.tool.PlateHelper;
import com.thevoos.megatools.tool.ToolData;
import com.thevoos.megatools.tool.ToolLightManager;
import com.thevoos.megatools.tool.ToolSwapper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringUtil;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Server handlers of the client packets; game state is only changed on the server thread. */
public final class ServerPayloadHandler
{
    private ServerPayloadHandler() {}

    /** Opens the held tool's menu. */
    public static void handleOpenGui(OpenToolGuiPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (!(context.player() instanceof ServerPlayer player))
                return;
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof MultiToolItem))
                return;

            closeOpenMenuQuietly(player); // when coming from the Swap Rules menu
            int toolSlot = player.getInventory().getSelectedSlot();
            player.openMenu(
                    new SimpleMenuProvider((containerId, inventory, p) -> new ToolMenu(containerId, inventory, toolSlot), held.getHoverName()),
                    buf -> buf.writeVarInt(toolSlot)); // read by ToolMenu#fromNetwork
        });
    }

    /**
     * Closes the open menu on the server only. Letting {@code openMenu} close it would close the client screen
     * first, which recenters the mouse pointer when switching between the two tool menus.
     */
    private static void closeOpenMenuQuietly(ServerPlayer player)
    {
        if (player.containerMenu != player.inventoryMenu)
            player.doCloseContainer(); // returns the cursor item to the inventory
    }

    /** Opens the held tool's Swap Rules menu in place of the tool menu. */
    public static void handleOpenSwapRules(OpenSwapRulesPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (!(context.player() instanceof ServerPlayer player))
                return;
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasAutoSwap())
                return;

            closeOpenMenuQuietly(player); // when coming from the tool menu
            int toolSlot = player.getInventory().getSelectedSlot();
            player.openMenu(
                    new SimpleMenuProvider((containerId, inventory, p) -> new SwapRulesMenu(containerId, inventory, toolSlot),
                            Component.translatable("gui.megatools.swap_rules")),
                    buf -> buf.writeVarInt(toolSlot)); // read by SwapRulesMenu#fromNetwork
        });
    }

    /** Stores new swap rules on the held tool. */
    public static void handleSetSwapRules(SetSwapRulesPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (!(context.player() instanceof ServerPlayer player))
                return;
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasAutoSwap())
                return;
            ToolData.setSwapRules(held, payload.rules().sanitized());
        });
    }

    /** Records the default rules on the held tool and adds the ones it hasn't received yet. */
    public static void handleApplyDefaultRules(ApplyDefaultRulesPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (!(context.player() instanceof ServerPlayer player))
                return;
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasAutoSwap())
                return;

            Set<SwapRules.Rule> applied = new LinkedHashSet<>(ToolData.getAppliedDefaults(held).rules());
            boolean anyNew = false;
            for (SwapRules.Rule rule : payload.applied().rules())
                if (applied.size() < SwapRules.MAX_APPLIED && applied.add(rule))
                    anyNew = true;
            if (!anyNew)
                return; // nothing new: a default is never added twice
            ToolData.setAppliedDefaults(held, new SwapRules(List.copyOf(applied)));
            ToolData.setSwapRules(held, ToolData.getSwapRules(held).withAll(payload.add()));
        });
    }

    /** Stops or resumes light blocks for a player whose shader pack lights the held tool. */
    public static void handleShaderLight(ShaderLightPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (context.player() instanceof ServerPlayer player)
                ToolLightManager.setShaderLight(player, payload.shaderActive());
        });
    }

    /** Switches between the primary and secondary plate. */
    public static void handleSwitchPlate(SwitchPlatePayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (context.player() instanceof ServerPlayer player)
                PlateHelper.switchPlate(player);
        });
    }

    /** Flips an ability toggle on the held tool. */
    public static void handleToggleAbility(ToggleAbilityPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (context.player() instanceof ServerPlayer player)
                AbilityToggles.toggle(player, payload.bit());
        });
    }

    /** Swaps to a stored tool or back. */
    public static void handleSwapTool(SwapToolPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (context.player() instanceof ServerPlayer player)
                ToolSwapper.handleSwap(player, payload.slot());
        });
    }

    /** Renames the held tool; a blank or default name removes the custom name. */
    public static void handleRename(RenameToolPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (!(context.player() instanceof ServerPlayer player))
                return;
            ItemStack held = player.getMainHandItem();
            if (!(held.getItem() instanceof MultiToolItem))
                return;

            String name = StringUtil.filterText(payload.name()).trim();
            if (name.length() > RenameToolPayload.MAX_LENGTH)
                name = name.substring(0, RenameToolPayload.MAX_LENGTH);

            String defaultName = held.getItem().getName(held).getString();
            if (name.isEmpty() || name.equals(defaultName))
                held.remove(DataComponents.CUSTOM_NAME);
            else
                held.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        });
    }

    /** Grants the Mega Tool break the client announced. */
    public static void handleMegaToolBreak(MegaToolBreakPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() ->
        {
            if (context.player() instanceof ServerPlayer player && MegaToolMining.isMegaTool(player.getMainHandItem()))
                MegaToolMining.grantServerBreak(player);
        });
    }

    /** Records the player's one-hit hard blocks setting. */
    public static void handleOneHitHardBlocks(OneHitHardBlocksPayload payload, IPayloadContext context)
    {
        context.enqueueWork(() -> MegaToolMining.setServerOneHitHardBlocks(context.player(), payload.oneHit()));
    }
}
