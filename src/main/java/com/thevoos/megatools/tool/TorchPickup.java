package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.StoredTorches;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.menu.ToolMenu;
import net.minecraft.stats.Stats;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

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
    public static void onItemPickup(ItemEntityPickupEvent.Pre event)
    {
        Player player = event.getPlayer();
        ItemEntity entity = event.getItemEntity();
        ItemStack stack = entity.getItem();
        if (player.level().isClientSide() || event.canPickup().isFalse() || !LightSources.isTorch(stack)
                || player.containerMenu instanceof ToolMenu)
            return;
        // The same conditions vanilla checks, unless another mod forced the pickup.
        UUID target = entity.getTarget();
        if (!event.canPickup().isTrue() && (entity.hasPickUpDelay() || (target != null && !target.equals(player.getUUID()))))
            return;

        Item item = stack.getItem();
        int before = stack.getCount();
        for (ItemStack tool : toolsWithTorches(player, stack))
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
            event.setCanPickup(TriState.FALSE);
        }
        // otherwise vanilla picks up the rest
    }

    /** Returns the tools whose torch slot holds this torch type and isn't full, in pickup order. */
    private static List<ItemStack> toolsWithTorches(Player player, ItemStack torch)
    {
        List<ItemStack> tools = new ArrayList<>();
        Inventory inventory = player.getInventory();
        addIfMatching(tools, inventory.getSelectedItem(), torch);
        addIfMatching(tools, player.getOffhandItem(), torch);
        for (ItemStack stack : inventory.getNonEquipmentItems())
            if (stack != inventory.getSelectedItem())
                addIfMatching(tools, stack, torch);
        return tools;
    }

    private static void addIfMatching(List<ItemStack> tools, ItemStack tool, ItemStack torch)
    {
        if (!(tool.getItem() instanceof MultiToolItem))
            return;
        ItemStack stored = ToolData.getTorches(tool);
        if (!stored.isEmpty() && stored.getCount() < StoredTorches.MAX && ItemStack.isSameItemSameComponents(stored, torch))
            tools.add(tool);
    }
}
