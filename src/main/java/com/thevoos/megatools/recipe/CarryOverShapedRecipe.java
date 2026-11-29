package com.thevoos.megatools.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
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
    private final ShapedRecipePattern carryPattern;
    private final ItemStack carryResult;

    public CarryOverShapedRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern,
                                 ItemStack result, boolean showNotification)
    {
        super(group, category, pattern, result, showNotification);
        this.carryPattern = pattern;
        this.carryResult = result;
    }

    /** Matches only if the tool's contents fit in the result. */
    @Override
    public boolean matches(CraftingInput input, Level level)
    {
        return super.matches(input, level) && ToolCarryOver.canCarryOver(input, carryResult);
    }

    /** Copies the tool's data onto the result. */
    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries)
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

    public static final MapCodec<CarryOverShapedRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.optionalFieldOf("group", "").forGetter(ShapedRecipe::getGroup),
            CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapedRecipe::category),
            ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.carryPattern),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.carryResult),
            Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(ShapedRecipe::showNotification)
    ).apply(instance, CarryOverShapedRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CarryOverShapedRecipe> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ShapedRecipe::getGroup,
            CraftingBookCategory.STREAM_CODEC, ShapedRecipe::category,
            ShapedRecipePattern.STREAM_CODEC, r -> r.carryPattern,
            ItemStack.STREAM_CODEC, r -> r.carryResult,
            ByteBufCodecs.BOOL, ShapedRecipe::showNotification,
            CarryOverShapedRecipe::new);
}
