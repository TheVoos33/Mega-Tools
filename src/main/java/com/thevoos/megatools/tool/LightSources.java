package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.StoredTorches;
import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.items.ModTags;
import com.thevoos.megatools.items.MultiToolItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseTorchBlock;

/** Torch slot checks. Called every tick and frame, so they read the torch component without copying. */
public final class LightSources
{
    private LightSources() {}

    /**
     * Returns whether the item counts as a torch: it is in {@code #megatools:torches}, places a
     * {@code BaseTorchBlock}, or is a block item with the id "torch" or ending in "_torch".
     */
    public static boolean isTorch(ItemStack stack)
    {
        if (stack.isEmpty())
            return false;
        if (stack.is(ModTags.TORCHES))
            return true;
        if (!(stack.getItem() instanceof BlockItem blockItem))
            return false;
        if (blockItem.getBlock() instanceof BaseTorchBlock)
            return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.equals("torch") || path.endsWith("_torch");
    }

    /** Returns whether the stack is one of the mod's tools with torches and its light on. */
    public static boolean givesLight(ItemStack stack)
    {
        if (!(stack.getItem() instanceof MultiToolItem))
            return false;
        StoredTorches torches = stack.get(ModDataComponents.TORCHES.get());
        return torches != null && isTorch(torches.type()) && !ToolData.hasFlag(stack, ToolSettings.LIGHT_OFF);
    }

    /** Returns whether the player holds a lit tool in either hand. */
    public static boolean isHoldingLight(Player player)
    {
        return givesLight(player.getMainHandItem()) || givesLight(player.getOffhandItem());
    }
}
