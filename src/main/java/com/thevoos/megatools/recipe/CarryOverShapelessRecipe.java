package com.thevoos.megatools.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

/**
 * Shapeless recipe ({@code megatools:crafting_shapeless_carry_over}) that carries the tool ingredient's
 * contents and settings over to the result. Same JSON as {@code minecraft:crafting_shapeless}.
 *
 * <p>If the result is the same item as the tool, it is a repair recipe instead (see {@link ToolRepair}):
 * it only matches a damaged tool and returns that tool with durability restored.
 */
public class CarryOverShapelessRecipe extends ShapelessRecipe implements PreservesToolData
{
    private final ItemStack carryResult;

    /** Creates a carry-over recipe from a parsed vanilla shapeless recipe. */
    public CarryOverShapelessRecipe(ShapelessRecipe parsed)
    {
        super(parsed.getId(), parsed.getGroup(), parsed.category(), parsed.getResultItem(RegistryAccess.EMPTY), parsed.getIngredients());
        this.carryResult = parsed.getResultItem(RegistryAccess.EMPTY);
    }

    @Override
    public boolean matches(CraftingContainer input, Level level)
    {
        // Repair: only a damaged tool matches, so materials aren't used on a fully repaired tool.
        ItemStack repairing = ToolCarryOver.findSameTool(input.getItems(), carryResult.getItem());
        if (!repairing.isEmpty())
            return ToolRepair.layout(input.getItems(), getIngredients(), carryResult.getItem()) != null;
        if (!super.matches(input, level))
            return false;
        return ToolCarryOver.canCarryOver(input, carryResult);
    }

    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries)
    {
        // Repair: returns the tool itself, so everything on it is kept.
        ToolRepair.Layout repair = ToolRepair.layout(input.getItems(), getIngredients(), carryResult.getItem());
        if (repair != null)
            return repair.repaired();
        ItemStack result = super.assemble(input, registries);
        ToolCarryOver.apply(input, result);
        return result;
    }

    /** For repairs, returns materials the tool no longer needs. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer input)
    {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        ToolRepair.Layout repair = ToolRepair.layout(input.getItems(), getIngredients(), carryResult.getItem());
        if (repair != null)
            repair.returnUnused(input.getItems(), remaining);
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return ModRecipes.SHAPELESS_CARRY_OVER.get();
    }

    /** Serializer with the same JSON and network format as {@code minecraft:crafting_shapeless}. */
    public static class Serializer implements RecipeSerializer<CarryOverShapelessRecipe>
    {
        @Override
        public CarryOverShapelessRecipe fromJson(ResourceLocation id, JsonObject json)
        {
            return new CarryOverShapelessRecipe(RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json));
        }

        @Override
        public CarryOverShapelessRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf)
        {
            return new CarryOverShapelessRecipe(RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, CarryOverShapelessRecipe recipe)
        {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buf, recipe);
        }
    }
}
