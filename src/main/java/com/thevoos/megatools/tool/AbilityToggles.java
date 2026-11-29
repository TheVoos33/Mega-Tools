package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.items.MultiToolItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Ability toggle hotkeys: each flips the same {@code ToolSettings} bit as the menu button with that id. */
public final class AbilityToggles
{
    /**
     * Toggle names, indexed by {@code ToolSettings} bit. Used for the lang keys {@code gui.megatools.toggle.<name>}
     * and {@code key.megatools.toggle.<name>}.
     */
    public static final String[] NAMES = {"strip", "path", "till", "shear", "brush", "ignite", "delayed_break",
            "place_torch", "light", "break", "attack"};

    /** Toggles that need a Support Tool. */
    public static final int SUPPORT_FLAGS = ToolSettings.SHEAR | ToolSettings.BRUSH | ToolSettings.IGNITE;
    /** Toggles stored inverted, so they default to on. */
    private static final int INVERTED_FLAGS = ToolSettings.LIGHT_OFF | ToolSettings.BREAK_OFF | ToolSettings.ATTACK_OFF;

    private AbilityToggles() {}

    /** Returns whether toggle {@code bit} is on, accounting for inverted flags. */
    public static boolean isEnabled(ToolSettings settings, int bit)
    {
        return ((INVERTED_FLAGS & 1 << bit) != 0) != settings.has(1 << bit);
    }

    /** Returns the hand holding one of the mod's tools, main hand first, or null. */
    public static InteractionHand toolHand(Player player)
    {
        if (player.getMainHandItem().getItem() instanceof MultiToolItem)
            return InteractionHand.MAIN_HAND;
        if (player.getOffhandItem().getItem() instanceof MultiToolItem)
            return InteractionHand.OFF_HAND;
        return null;
    }

    /** Flips a toggle on the held tool and shows its new state. */
    public static void toggle(ServerPlayer player, int bit)
    {
        if (bit < 0 || bit >= NAMES.length)
            return;
        InteractionHand hand = toolHand(player);
        if (hand == null)
            return;
        ItemStack tool = player.getItemInHand(hand);
        Component name = Component.translatable("gui.megatools.toggle." + NAMES[bit]);

        if (!((MultiToolItem) tool.getItem()).getTier().hasToggle(bit))
        {
            player.displayClientMessage(Component.translatable("message.megatools.toggle_not_on_tool", name), true);
            return;
        }
        if ((SUPPORT_FLAGS & 1 << bit) != 0 && !ToolData.hasSupportTool(tool))
        {
            player.displayClientMessage(Component.translatable("message.megatools.toggle_needs_support", name), true);
            return;
        }

        ToolSettings settings = ToolData.getSettings(tool).toggle(1 << bit);
        ToolData.setSettings(tool, settings);
        boolean on = isEnabled(settings, bit);
        player.displayClientMessage(Component.translatable("message.megatools.toggled", name,
                Component.translatable(on ? "gui.megatools.enabled" : "gui.megatools.disabled")
                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED)), true);
    }
}
