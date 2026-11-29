package com.thevoos.megatools.client;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.items.ModItems;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Draws the loaded plate at the bottom right of a tool's slot: the first letter of a renamed plate's name,
 * otherwise the plate slot number. Hidden without a loaded plate or with {@code plateIndicator} off.
 */
public final class PlateIndicator implements IItemDecorator
{
    private static final PlateIndicator INSTANCE = new PlateIndicator();
    private static final int GOLD = 0xFFE8B923;
    /** Text scale. */
    private static final float SCALE = 0.8F;

    private PlateIndicator() {}

    /** Registers the indicator for every tool. */
    public static void onRegisterItemDecorations(RegisterItemDecorationsEvent event)
    {
        ModItems.ITEMS.getEntries().forEach(holder ->
        {
            if (holder.get() instanceof MultiToolItem tool && tool.getTier().hasEnchantPlates())
                event.register(tool, INSTANCE);
        });
    }

    @Override
    public boolean render(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y)
    {
        if (!Config.PLATE_INDICATOR.get())
            return false;
        String label = label(stack);
        if (label == null)
            return false;
        // Anchored at the slot's bottom right like vanilla's stack count.
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 17, y + 17);
        graphics.pose().scale(SCALE, SCALE);
        graphics.text(font, label, -font.width(label), -8, GOLD, true);
        graphics.pose().popMatrix();
        return false;
    }

    /** Returns the indicator text, or null if no plate is loaded. */
    static String label(ItemStack tool)
    {
        int active = Mth.clamp(ToolData.getSettings(tool).activePlate(), ToolData.PRIMARY, ToolData.SECONDARY);
        ItemStack plate = ToolData.getPlates(tool).get(active);
        if (plate.isEmpty())
            return null;
        if (plate.has(DataComponents.CUSTOM_NAME))
        {
            String name = plate.getHoverName().getString();
            for (int i = 0; i < name.length(); i = name.offsetByCodePoints(i, 1))
            {
                int c = name.codePointAt(i);
                if (Character.isLetterOrDigit(c))
                    return new String(Character.toChars(Character.toUpperCase(c)));
            }
        }
        return String.valueOf(active + 1);
    }
}
