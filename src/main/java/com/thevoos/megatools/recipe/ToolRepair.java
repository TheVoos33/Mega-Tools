package com.thevoos.megatools.recipe;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Repair through a carry-over recipe whose result is the tool itself. Each material restores 1/n of the
 * durability for a recipe with n materials. A craft takes one material per occupied slot; materials the
 * tool no longer needs are returned through the remaining items.
 */
public final class ToolRepair
{
    private ToolRepair() {}

    /**
     * A repair laid out in a crafting grid.
     *
     * @param tool          the damaged tool; read only
     * @param materials     the number of materials in the recipe
     * @param materialSlots grid indexes of the slots holding materials
     */
    public record Layout(ItemStack tool, int materials, List<Integer> materialSlots)
    {
        /** Returns the durability {@code count} materials restore, rounded up. */
        private int repairedBy(int count)
        {
            return (int) Math.ceil((double) tool.getMaxDamage() * count / materials);
        }

        /** Returns how many materials this craft uses: one per slot, at most as many as needed. */
        public int used()
        {
            int needed = (int) Math.ceil((double) tool.getDamageValue() * materials / tool.getMaxDamage());
            return Math.min(materialSlots.size(), Math.max(1, needed));
        }

        /** Returns the repaired tool; everything else on it is kept. */
        public ItemStack repaired()
        {
            ItemStack repaired = tool.copyWithCount(1);
            repaired.setDamageValue(Math.max(0, tool.getDamageValue() - repairedBy(used())));
            return repaired;
        }

        /** Returns one material for every slot the craft doesn't use. */
        public void returnUnused(List<ItemStack> grid, NonNullList<ItemStack> remaining)
        {
            for (int i = used(); i < materialSlots.size(); i++)
            {
                int slot = materialSlots.get(i);
                remaining.set(slot, grid.get(slot).copyWithCount(1));
            }
        }
    }

    /**
     * Returns the repair in this grid, or null: exactly one damaged {@code tool} and up to n material slots
     * that every material ingredient accepts.
     */
    public static @Nullable Layout layout(List<ItemStack> grid, List<Ingredient> ingredients, Item tool)
    {
        List<Ingredient> materials = materials(ingredients, tool);
        if (materials == null || materials.isEmpty())
            return null;
        ItemStack target = ItemStack.EMPTY;
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < grid.size(); i++)
        {
            ItemStack stack = grid.get(i);
            if (stack.isEmpty())
                continue;
            if (stack.is(tool))
            {
                if (!target.isEmpty())
                    return null;
                target = stack;
                continue;
            }
            for (Ingredient material : materials)
                if (!material.test(stack))
                    return null;
            slots.add(i);
        }
        if (target.isEmpty() || !target.isDamaged() || target.getMaxDamage() <= 0 || slots.isEmpty() || slots.size() > materials.size())
            return null;
        return new Layout(target, materials.size(), List.copyOf(slots));
    }

    /** Returns the material ingredients (all but the tool's), or null if no ingredient is the tool. */
    private static @Nullable List<Ingredient> materials(List<Ingredient> ingredients, Item tool)
    {
        List<Ingredient> materials = new ArrayList<>(ingredients);
        ItemStack toolStack = new ItemStack(tool);
        for (int i = 0; i < materials.size(); i++)
            if (materials.get(i).test(toolStack))
            {
                materials.remove(i);
                return materials;
            }
        return null;
    }
}
