package com.thevoos.megatools.recipe;

import com.mojang.serialization.MapCodec;
import com.thevoos.megatools.MegaTools;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Serializers of the carry-over recipes, which use the vanilla crafting recipe type. */
public final class ModRecipes
{
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MegaTools.MODID);

    // Typed as the vanilla base class, because ShapedRecipe and ShapelessRecipe#getSerializer must return a
    // serializer of exactly that class. The codecs only handle the mod's own recipe objects.
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapedRecipe>> SHAPED_CARRY_OVER =
            SERIALIZERS.register("crafting_shaped_carry_over",
                    () -> serializer(CarryOverShapedRecipe.CODEC, CarryOverShapedRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShapelessRecipe>> SHAPELESS_CARRY_OVER =
            SERIALIZERS.register("crafting_shapeless_carry_over",
                    () -> serializer(CarryOverShapelessRecipe.CODEC, CarryOverShapelessRecipe.STREAM_CODEC));

    /** Creates a serializer for subclass S typed as its vanilla base class B. */
    @SuppressWarnings({"unchecked", "deprecation"})
    private static <B extends Recipe<?>, S extends B> RecipeSerializer<B> serializer(MapCodec<S> codec,
                                                                                     StreamCodec<RegistryFriendlyByteBuf, S> streamCodec)
    {
        return new RecipeSerializer<>((MapCodec<B>) (MapCodec<?>) codec, (StreamCodec<RegistryFriendlyByteBuf, B>) (StreamCodec<?, ?>) streamCodec);
    }

    private ModRecipes() {}

    public static void register(IEventBus eventBus)
    {
        SERIALIZERS.register(eventBus);
    }
}
