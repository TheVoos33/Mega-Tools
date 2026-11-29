package com.thevoos.megatools;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/**
 * Optional GuideME integration. The guide itself is data driven and loaded by GuideME when present;
 * this class only detects GuideME and calls its API by reflection, so there is no hard dependency.
 */
public final class GuideCompat
{
    public static final String MOD_ID = "guideme";
    public static final ResourceLocation GUIDE = MegaTools.id("guide");

    private static Boolean loaded;
    private static Method openGuide;
    private static Method pageAnchor;

    private GuideCompat() {}

    public static boolean isLoaded()
    {
        if (loaded == null)
            loaded = ModList.get().isLoaded(MOD_ID);
        return loaded;
    }

    /** Returns the Mega Tools guide book, or EMPTY without GuideME. */
    public static ItemStack createGuideItem()
    {
        if (!isLoaded())
            return ItemStack.EMPTY;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(MOD_ID, "guide"));
        if (item == null || item == Items.AIR)
            return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(item);
        stack.getOrCreateTag().putString("guideId", GUIDE.toString());
        return stack;
    }

    /** Opens the guide at {@code page} (for example "tool_menu.md"), or at its start page if null. */
    public static void open(Player player, String page)
    {
        if (!isLoaded())
            return;
        try
        {
            if (openGuide == null)
            {
                Class<?> guides = Class.forName("guideme.GuidesCommon");
                Class<?> anchor = Class.forName("guideme.PageAnchor");
                openGuide = guides.getMethod("openGuide", Player.class, ResourceLocation.class, anchor);
                pageAnchor = anchor.getMethod("page", ResourceLocation.class);
            }
            Object anchor = pageAnchor.invoke(null, MegaTools.id(page == null ? "index.md" : page));
            openGuide.invoke(null, player, GUIDE, anchor);
        }
        catch (ReflectiveOperationException | LinkageError e)
        {
            MegaTools.LOGGER.warn("Couldn't open the Mega Tools guide through GuideME", e);
        }
    }
}
