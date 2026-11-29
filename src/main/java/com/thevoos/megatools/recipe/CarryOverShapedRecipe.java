package com.thevoos.megatools.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

/**
 * Shaped recipe ({@code megatools:crafting_shaped_carry_over}) that carries the tool ingredient's contents
 * and settings over to the result. Same JSON as {@code minecraft:crafting_shaped}.
 */
public class CarryOverShapedRecipe extends ShapedRecipe implements PreservesToolData
{
    // ShapedRecipe's own field isn't accessible.
    private final ItemStackTemplate carryResult;
    /**
     * The result as a stack, used only by matches(). Created lazily because recipes are read before item
     * components are bound.
     */
    private ItemStack resultForChecks;

    public CarryOverShapedRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo,
                                 ShapedRecipePattern pattern, ItemStackTemplate result)
    {
        super(commonInfo, bookInfo, pattern, result);
        this.carryResult = result;
    }

    /** Matches only if the tool's contents fit in the result. */
    private ItemStack resultForChecks()
    {
        if (resultForChecks == null)
            resultForChecks = carryResult.create();
        return resultForChecks;
    }

    @Override
    public boolean matches(CraftingInput input, Level level)
    {
        return super.matches(input, level) && ToolCarryOver.canCarryOver(input, resultForChecks());
    }

    /** Copies the tool's data onto the result. */
    @Override
    public ItemStack assemble(CraftingInput input)
    {
        ItemStack result = super.assemble(input);
        ToolCarryOver.apply(input, result);
        return result;
    }

    @Override
    public RecipeSerializer<ShapedRecipe> getSerializer()
    {
        return ModRecipes.SHAPED_CARRY_OVER.get();
    }

    public static final MapCodec<CarryOverShapedRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.pattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.carryResult)
    ).apply(instance, CarryOverShapedRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CarryOverShapedRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> r.bookInfo,
            ShapedRecipePattern.STREAM_CODEC, r -> r.pattern,
            ItemStackTemplate.STREAM_CODEC, r -> r.carryResult,
            CarryOverShapedRecipe::new);
}
