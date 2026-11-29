package com.thevoos.megatools.client;

import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import com.thevoos.megatools.MegaTools;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Draws the auto-swap preview left of the hotbar: the candidates for the targeted block, with the selected
 * one in a double gold frame, or the tool a held swapped-out tool swaps back to. Stays clear of the off-hand
 * slot and the attack indicator.
 */
public final class ToolHudOverlay
{
    private static final int CELL = 20;      // item plus 2px padding on each side
    private static final int STRIDE = 22;    // cell plus gap
    private static final int GOLD = 0xFFE8B923;
    private static final int GREY = 0xFF8A8A8A;

    private ToolHudOverlay() {}

    public static void onRegisterGuiOverlays(RegisterGuiOverlaysEvent event)
    {
        event.registerAbove(VanillaGuiOverlay.HOTBAR.id(), "auto_swap_indicator",
                (gui, graphics, partialTick, width, height) -> render(graphics));
    }

    private static void render(GuiGraphics graphics)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.player.isSpectator())
            return;

        ItemStack swapBack = AutoSwapClient.getSwapBackIcon(mc.player);
        List<ItemStack> candidates = swapBack.isEmpty() ? AutoSwapClient.getCandidates() : List.of(swapBack);
        if (candidates.isEmpty())
            return;
        int selected = swapBack.isEmpty() ? AutoSwapClient.getSelectedIndex() : 0;

        int centerX = graphics.guiWidth() / 2;
        int rightEdge = centerX - 91 - 4;
        if (mc.player.getMainArm() == HumanoidArm.RIGHT)
        {
            if (!mc.player.getOffhandItem().isEmpty())
                rightEdge = centerX - 91 - 29 - 4;   // off-hand slot
        }
        else if (mc.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR)
        {
            rightEdge = centerX - 91 - 22 - 4;       // attack indicator
        }

        // As many columns as fit; extra rows grow upward.
        int columns = Math.max(1, Math.min(candidates.size(), (rightEdge - 4) / STRIDE));
        int rows = (candidates.size() + columns - 1) / columns;
        int bottomY = graphics.guiHeight() - CELL - 1;

        for (int i = 0; i < candidates.size(); i++)
        {
            int x = rightEdge - CELL - (i % columns) * STRIDE;
            int y = bottomY - (i / columns) * STRIDE;
            boolean isSelected = i == selected;

            graphics.fill(x, y, x + CELL, y + CELL, 0x90000000);
            if (isSelected)
            {
                graphics.renderOutline(x - 1, y - 1, CELL + 2, CELL + 2, GOLD); // double frame
                graphics.renderOutline(x, y, CELL, CELL, GOLD);
            }
            else
            {
                graphics.renderOutline(x, y, CELL, CELL, GREY);
            }
            graphics.renderItem(candidates.get(i), x + 2, y + 2);
        }

        Component hint = ModKeyMappings.SWAP_TOOL.getTranslatedKeyMessage().copy();
        if (candidates.size() > 1)
            hint = Component.translatable("hud.megatools.cycle_hint", hint, selected + 1, candidates.size());
        int textY = bottomY - (rows - 1) * STRIDE - 11;
        graphics.drawString(mc.font, hint, rightEdge - mc.font.width(hint), textY, 0xFFFFFF, true);
    }
}
