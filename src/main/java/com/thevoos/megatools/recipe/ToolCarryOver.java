package com.thevoos.megatools.recipe;

import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapOrigin;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.items.ToolTier;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Moves a tool ingredient's data into the result of a carry-over recipe: settings, storage, swap rules,
 * torches, Support Tool, plates and name. Durability is not carried over.
 *
 * <p>No items are lost: a carry-over recipe doesn't match if the result can't hold the contents or two
 * ingredients have contents, and {@link #onItemCrafted} refunds contents consumed by other recipes and
 * returns tools carried by consumed swapped-out tools.
 */
public final class ToolCarryOver
{
    private ToolCarryOver() {}

    /** Returns the tool ingredient to copy from: the first with contents, else the first tool, or EMPTY. */
    private static ItemStack findSource(CraftingInput input)
    {
        ItemStack firstTool = ItemStack.EMPTY;
        for (ItemStack stack : input.items())
        {
            if (!(stack.getItem() instanceof MultiToolItem))
                continue;
            if (hasContents(stack))
                return stack;
            if (firstTool.isEmpty())
                firstTool = stack;
        }
        return firstTool;
    }

    /** Returns whether the contents fit in the result. */
    public static boolean canCarryOver(CraftingInput input, ItemStack result)
    {
        int toolsWithContents = 0;
        for (ItemStack stack : input.items())
            if (stack.getItem() instanceof MultiToolItem && hasContents(stack))
                toolsWithContents++;
        if (toolsWithContents == 0)
            return true;
        if (toolsWithContents > 1)
            return false;

        ItemStack source = findSource(input);
        if (!(result.getItem() instanceof MultiToolItem resultTool))
            return false;

        ToolTier resultTier = resultTool.getTier();
        if (storedItems(source).size() > resultTier.storageSlots())
            return false;
        if (!resultTier.supportTools() && ToolData.hasAnyItem(source.get(ModDataComponents.SUPPORT_TOOL.get())))
            return false;
        return resultTier.hasEnchantPlates() || ToolData.getPlates(source).stream().allMatch(ItemStack::isEmpty);
    }

    /** Copies the source tool's data onto the result. */
    public static void apply(CraftingInput input, ItemStack result)
    {
        ItemStack source = findSource(input);
        if (source.isEmpty() || !(result.getItem() instanceof MultiToolItem resultTool))
            return;
        ToolTier resultTier = resultTool.getTier();

        if (source.has(ModDataComponents.TOOL_SETTINGS.get()))
            ToolData.setSettings(result, ToolData.getSettings(source));
        if (source.has(DataComponents.CUSTOM_NAME))
            result.set(DataComponents.CUSTOM_NAME, source.get(DataComponents.CUSTOM_NAME));

        // Keep slot positions when they fit, otherwise pack into the first slots.
        if (resultTier.storageSlots() > 0 && sourceTier(source).storageSlots() > 0)
        {
            NonNullList<ItemStack> sourceStorage = ToolData.getStorage(source, sourceTier(source).storageSlots());
            NonNullList<ItemStack> target = NonNullList.withSize(resultTier.storageSlots(), ItemStack.EMPTY);
            boolean positionsFit = true;
            for (int i = resultTier.storageSlots(); i < sourceStorage.size(); i++)
                if (!sourceStorage.get(i).isEmpty()) positionsFit = false;

            if (positionsFit)
            {
                for (int i = 0; i < Math.min(sourceStorage.size(), target.size()); i++)
                    target.set(i, sourceStorage.get(i).copy());
            }
            else
            {
                List<ItemStack> items = storedItems(source);
                for (int i = 0; i < items.size(); i++)
                    target.set(i, items.get(i).copy());
            }
            ToolData.setStorage(result, target);
        }

        // Rules refer to items, so they survive repacked slots.
        if (resultTier.hasAutoSwap())
        {
            ToolData.setSwapRules(result, ToolData.getSwapRules(source));
            // prevents removed defaults from being added again
            ToolData.setAppliedDefaults(result, ToolData.getAppliedDefaults(source));
        }

        ToolData.setTorches(result, ToolData.getTorches(source));

        if (resultTier.supportTools())
            ToolData.setSupportTool(result, ToolData.getSupportTool(source));

        // Load the active plate onto the new tool.
        if (resultTier.hasEnchantPlates())
        {
            ToolData.setPlates(result, ToolData.getPlatesSynced(source));
            ToolData.applyActivePlate(result);
        }
    }

    /**
     * Refunds the contents of tools consumed by recipes that don't carry them over, and returns tools carried
     * by consumed swapped-out tools. Fires before the ingredients are consumed.
     */
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event)
    {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !(event.getInventory() instanceof CraftingContainer grid))
            return;
        // Fires for every craft; skip the recipe lookup unless relevant.
        boolean swappedOut = containsSwappedOutTool(grid);
        if (!swappedOut && !containsToolWithContents(grid))
            return;

        CraftingInput input = grid.asCraftInput();
        Optional<RecipeHolder<CraftingRecipe>> recipe =
                player.level().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, player.level());
        if (recipe.isEmpty())
            return;
        CraftingRecipe value = recipe.get().value();

        if (swappedOut)
            returnSwapOrigins(player, grid, remainingItems(value, input), event.getCrafting());

        if (value instanceof PreservesToolData)
            return;
        // the recipe returns the tool
        if (remainingItems(value, input).stream().anyMatch(s -> s.getItem() instanceof MultiToolItem))
            return;

        boolean refunded = false;
        for (int i = 0; i < grid.getContainerSize(); i++)
        {
            ItemStack stack = grid.getItem(i);
            if (!(stack.getItem() instanceof MultiToolItem) || !hasContents(stack))
                continue;

            List<ItemStack> refund = new ArrayList<>(storedItems(stack));
            for (ItemStack plate : ToolData.getPlatesSynced(stack))
                if (!plate.isEmpty()) refund.add(plate);
            ItemStack torches = ToolData.getTorches(stack);
            if (!torches.isEmpty())
                refund.add(torches);
            ItemStack support = ToolData.getSupportTool(stack);
            if (!support.isEmpty())
                refund.add(support);
            for (ItemStack item : refund)
            {
                // Refund in normal stack sizes; up to 256 torches don't fit one stack.
                int left = item.getCount();
                while (left > 0)
                {
                    ItemStack copy = item.copyWithCount(Math.min(left, item.getMaxStackSize()));
                    left -= copy.getCount();
                    if (!player.getInventory().add(copy))
                        player.drop(copy, false);
                }
            }

            // So the contents can't exist twice.
            stack.remove(ModDataComponents.TOOL_STORAGE.get());
            stack.remove(ModDataComponents.ENCHANTMENT_PLATES.get());
            stack.remove(ModDataComponents.TORCHES.get());
            stack.remove(ModDataComponents.SUPPORT_TOOL.get());
            refunded = true;
        }
        if (refunded)
            player.displayClientMessage(Component.translatable("message.megatools.contents_returned"), true);
    }

    /** Returns the tool in the grid that is the same item as the result, or EMPTY. */
    public static ItemStack findSameTool(List<ItemStack> grid, net.minecraft.world.item.Item resultItem)
    {
        if (!(resultItem instanceof MultiToolItem))
            return ItemStack.EMPTY;
        for (ItemStack stack : grid)
            if (stack.is(resultItem))
                return stack;
        return ItemStack.EMPTY;
    }

    /** Returns the recipe's remaining items; side-effect free for every recipe used here. */
    private static List<ItemStack> remainingItems(CraftingRecipe recipe, CraftingInput input)
    {
        return recipe.getRemainingItems(input);
    }

    private static ToolTier sourceTier(ItemStack tool)
    {
        return ((MultiToolItem) tool.getItem()).getTier();
    }

    private static List<ItemStack> storedItems(ItemStack tool)
    {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : ToolData.getStorage(tool, sourceTier(tool).storageSlots()))
            if (!stack.isEmpty()) items.add(stack);
        return items;
    }

    /** Returns whether the tool holds stored tools, plates, torches or a Support Tool, without copying. */
    private static boolean hasContents(ItemStack tool)
    {
        return ToolData.hasAnyItem(tool.get(ModDataComponents.TOOL_STORAGE.get()))
                || ToolData.hasAnyItem(tool.get(ModDataComponents.ENCHANTMENT_PLATES.get()))
                || tool.has(ModDataComponents.TORCHES.get())
                || ToolData.hasAnyItem(tool.get(ModDataComponents.SUPPORT_TOOL.get()));
    }

    /** Returns the tools carried by swapped-out tools the recipe consumes to the player. */
    private static void returnSwapOrigins(Player player, CraftingContainer grid, List<ItemStack> remaining, ItemStack crafted)
    {
        // the carried tool survives in the result or a remaining item
        if (crafted.has(ModDataComponents.SWAP_ORIGIN.get())
                || remaining.stream().anyMatch(s -> s.has(ModDataComponents.SWAP_ORIGIN.get())))
            return;

        for (int i = 0; i < grid.getContainerSize(); i++)
        {
            ItemStack stack = grid.getItem(i);
            SwapOrigin origin = stack.get(ModDataComponents.SWAP_ORIGIN.get());
            if (origin == null)
                continue;
            ItemStack tool = origin.tool().copy();
            stack.remove(ModDataComponents.SWAP_ORIGIN.get()); // so it can't exist twice
            player.displayClientMessage(Component.translatable("message.megatools.swap_restored", tool.getHoverName()), true);
            if (!player.getInventory().add(tool))
                player.drop(tool, false);
        }
    }

    private static boolean containsSwappedOutTool(CraftingContainer grid)
    {
        for (int i = 0; i < grid.getContainerSize(); i++)
            if (grid.getItem(i).has(ModDataComponents.SWAP_ORIGIN.get()))
                return true;
        return false;
    }

    private static boolean containsToolWithContents(CraftingContainer grid)
    {
        for (int i = 0; i < grid.getContainerSize(); i++)
        {
            ItemStack stack = grid.getItem(i);
            if (stack.getItem() instanceof MultiToolItem && hasContents(stack))
                return true;
        }
        return false;
    }
}
