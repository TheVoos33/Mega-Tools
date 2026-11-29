package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.StoredTorches;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.mixin.ItemEntityAccessor;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.Event;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Puts picked-up torches into the torch slot of a tool that already holds that torch type, instead of the
 * inventory. Tools are filled in order: main hand, off hand, then inventory. Nothing is redirected while a
 * tool menu is open, since it holds its own copy of the torch slot.
 */
public final class TorchPickup
{
    private TorchPickup() {}

    /** Redirects a torch pickup before vanilla handles it. */
    public static void onItemPickup(EntityItemPickupEvent event)
    {
        Player player = event.getEntity();
        ItemEntity entity = event.getItem();
        ItemStack stack = entity.getItem();
        if (player.level().isClientSide() || event.isCanceled() || event.getResult() == Event.Result.ALLOW
                || !LightSources.isTorch(stack) || player.containerMenu instanceof ToolMenu)
            return;
        // The same conditions vanilla checks; the pickup delay is checked before the event.
        UUID target = ((ItemEntityAccessor) entity).megatools$getTarget();
        if (entity.hasPickUpDelay() || (target != null && !target.equals(player.getUUID())))
            return;

        Item item = stack.getItem();
        int before = stack.getCount();
        for (ItemStack tool : toolsWithTorches(player.getInventory(), stack))
        {
            ItemStack stored = ToolData.getTorches(tool);
            int moved = Math.min(StoredTorches.MAX - stored.getCount(), stack.getCount());
            if (moved <= 0)
                continue;
            ToolData.setTorches(tool, stored.copyWithCount(stored.getCount() + moved));
            stack.shrink(moved);
            if (stack.isEmpty())
                break;
        }
        int taken = before - stack.getCount();
        if (taken == 0)
            return;

        // pickup animation, sound and statistics like vanilla
        player.take(entity, taken);
        player.awardStat(Stats.ITEM_PICKED_UP.get(item), taken);
        if (stack.isEmpty())
        {
            entity.discard();
            stack.setCount(taken);
            player.onItemPickup(entity);
            event.setCanceled(true);
        }
        // otherwise vanilla picks up the rest
    }

    /** Returns the tools whose torch slot holds this torch type and isn't full, in pickup order. */
    private static List<ItemStack> toolsWithTorches(Inventory inventory, ItemStack torch)
    {
        List<ItemStack> tools = new ArrayList<>();
        addIfMatching(tools, inventory.getSelected(), torch);
        addIfMatching(tools, inventory.offhand.get(0), torch);
        for (ItemStack stack : inventory.items)
            if (stack != inventory.getSelected())
                addIfMatching(tools, stack, torch);
        return tools;
    }

    private static void addIfMatching(List<ItemStack> tools, ItemStack tool, ItemStack torch)
    {
        if (!(tool.getItem() instanceof MultiToolItem))
            return;
        ItemStack stored = ToolData.getTorches(tool);
        if (!stored.isEmpty() && stored.getCount() < StoredTorches.MAX && ItemStack.isSameItemSameTags(stored, torch))
            tools.add(tool);
    }
}
