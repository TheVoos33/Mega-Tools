package com.thevoos.megatools.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Shapeless recipe ({@code megatools:crafting_shapeless_carry_over}) that carries the tool ingredient's
 * contents and settings over to the result. Same JSON as {@code minecraft:crafting_shapeless}.
 *
 * <p>If the result is the same item as the tool, it is a repair recipe instead (see {@link ToolRepair}):
 * it only matches a damaged tool and returns that tool with durability restored.
 */
public class CarryOverShapelessRecipe extends ShapelessRecipe implements PreservesToolData
{
    private static final int MAX_INGREDIENTS = 9;

    // ShapelessRecipe's own fields aren't accessible.
    private final ItemStackTemplate carryResult;
    private final List<Ingredient> carryIngredients;
    /**
     * The result as a stack, used only by matches(). Created lazily because recipes are read before item
     * components are bound.
     */
    private ItemStack resultForChecks;

    public CarryOverShapelessRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo,
                                    ItemStackTemplate result, List<Ingredient> ingredients)
    {
        super(commonInfo, bookInfo, result, ingredients);
        this.carryResult = result;
        this.carryIngredients = ingredients;
    }

    private ItemStack resultForChecks()
    {
        if (resultForChecks == null)
            resultForChecks = carryResult.create();
        return resultForChecks;
    }

    @Override
    public boolean matches(CraftingInput input, Level level)
    {
        // Repair: only a damaged tool matches, so materials aren't used on a fully repaired tool.
        ItemStack repairing = ToolCarryOver.findSameTool(input.items(), resultForChecks().getItem());
        if (!repairing.isEmpty())
            return ToolRepair.layout(input.items(), carryIngredients, resultForChecks().getItem()) != null;
        if (!super.matches(input, level))
            return false;
        return ToolCarryOver.canCarryOver(input, resultForChecks());
    }

    @Override
    public ItemStack assemble(CraftingInput input)
    {
        // Repair: returns the tool itself, so everything on it is kept.
        ToolRepair.Layout repair = ToolRepair.layout(input.items(), carryIngredients, resultForChecks().getItem());
        if (repair != null)
            return repair.repaired();
        ItemStack result = super.assemble(input);
        ToolCarryOver.apply(input, result);
        return result;
    }

    /** For repairs, returns materials the tool no longer needs. */
    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input)
    {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        ToolRepair.Layout repair = ToolRepair.layout(input.items(), carryIngredients, resultForChecks().getItem());
        if (repair != null)
            repair.returnUnused(input.items(), remaining);
        return remaining;
    }

    @Override
    public RecipeSerializer<ShapelessRecipe> getSerializer()
    {
        return ModRecipes.SHAPELESS_CARRY_OVER.get();
    }

    public static final MapCodec<CarryOverShapelessRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.carryResult),
            Codec.lazyInitialized(() -> Ingredient.CODEC.listOf(1, MAX_INGREDIENTS)).fieldOf("ingredients").forGetter(r -> r.carryIngredients)
    ).apply(instance, CarryOverShapelessRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CarryOverShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> r.bookInfo,
            ItemStackTemplate.STREAM_CODEC, r -> r.carryResult,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), r -> r.carryIngredients,
            CarryOverShapelessRecipe::new);
}
