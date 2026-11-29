package com.thevoos.megatools.recipe;

import com.google.gson.JsonObject;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/**
 * Shaped recipe ({@code megatools:crafting_shaped_carry_over}) that carries the tool ingredient's contents
 * and settings over to the result. Same JSON as {@code minecraft:crafting_shaped}.
 */
public class CarryOverShapedRecipe extends ShapedRecipe implements PreservesToolData
{
    // ShapedRecipe#getResultItem needs registry access.
    private final ItemStack carryResult;

    /** Creates a carry-over recipe from a parsed vanilla shaped recipe. */
    public CarryOverShapedRecipe(ShapedRecipe parsed)
    {
        super(parsed.getId(), parsed.getGroup(), parsed.category(), parsed.getWidth(), parsed.getHeight(),
                parsed.getIngredients(), parsed.getResultItem(RegistryAccess.EMPTY), parsed.showNotification());
        this.carryResult = parsed.getResultItem(RegistryAccess.EMPTY);
    }

    /** Matches only if the tool's contents fit in the result. */
    @Override
    public boolean matches(CraftingContainer input, Level level)
    {
        return super.matches(input, level) && ToolCarryOver.canCarryOver(input, carryResult);
    }

    /** Copies the tool's data onto the result. */
    @Override
    public ItemStack assemble(CraftingContainer input, RegistryAccess registries)
    {
        ItemStack result = super.assemble(input, registries);
        ToolCarryOver.apply(input, result);
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return ModRecipes.SHAPED_CARRY_OVER.get();
    }

    /** Serializer with the same JSON and network format as {@code minecraft:crafting_shaped}. */
    public static class Serializer implements RecipeSerializer<CarryOverShapedRecipe>
    {
        @Override
        public CarryOverShapedRecipe fromJson(ResourceLocation id, JsonObject json)
        {
            return new CarryOverShapedRecipe(RecipeSerializer.SHAPED_RECIPE.fromJson(id, json));
        }

        @Override
        public CarryOverShapedRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buf)
        {
            return new CarryOverShapedRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(id, buf));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, CarryOverShapedRecipe recipe)
        {
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buf, recipe);
        }
    }
}
