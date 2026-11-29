package com.thevoos.megatools.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Settings button of the tool menu's title bar: a vanilla button with a gear drawn pixel by pixel. */
final class GearButton extends Button
{
    static final int SIZE = 12;
    /** 8x8 gear pattern. */
    private static final String[] GEAR = {
            "...##...",
            ".######.",
            ".##..##.",
            "###..###",
            "###..###",
            ".##..##.",
            ".######.",
            "...##...",
    };

    GearButton(int x, int y, Component name, OnPress onPress)
    {
        super(x, y, SIZE, SIZE, name, onPress, DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick)
    {
        super.renderWidget(g, mouseX, mouseY, partialTick); // the name is drawn as the gear, see renderString
        int color = !active ? 0xFFA0A0A0 : isHoveredOrFocused() ? 0xFFFFFFA0 : 0xFFFFFFFF;
        int left = getX() + (width - 8) / 2;
        int top = getY() + (height - 8) / 2;
        for (int row = 0; row < GEAR.length; row++)
            for (int col = 0; col < GEAR[row].length(); col++)
                if (GEAR[row].charAt(col) == '#')
                {
                    g.fill(left + col + 1, top + row + 1, left + col + 2, top + row + 2, 0xFF3F3F3F); // shadow, like button text
                    g.fill(left + col, top + row, left + col + 1, top + row + 1, color);
                }
    }

    /** Draws the gear instead of the name, which is only used for narration and the tooltip. */
    @Override
    public void renderString(GuiGraphics g, Font font, int color) {}
}
