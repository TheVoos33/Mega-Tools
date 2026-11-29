package com.thevoos.megatools.component;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Decoder;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.DynamicOps;
import com.thevoos.megatools.MegaTools;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Codec for a tool's item slots in vanilla's {@code ItemContainerContents} format, decoded slot by slot so
 * an unreadable item (for example from a removed mod) is skipped and logged instead of failing the whole
 * component.
 */
public final class LenientContents
{
    private LenientContents() {}

    public static final Codec<ItemContainerContents> CODEC = Codec.of(ItemContainerContents.CODEC, new Decoder<>()
    {
        @Override
        public <T> DataResult<Pair<ItemContainerContents, T>> decode(DynamicOps<T> ops, T input)
        {
            return ops.getStream(input).map(slots ->
            {
                List<ItemStack> items = new ArrayList<>();
                slots.forEach(element ->
                {
                    Dynamic<T> slot = new Dynamic<>(ops, element);
                    int index = slot.get("slot").asInt(-1);
                    if (index < 0 || index > 255)
                        return;
                    Optional<ItemStack> stack = slot.get("item").result().flatMap(item -> ItemStack.CODEC.parse(item)
                            .resultOrPartial(error -> MegaTools.LOGGER.warn("Skipping an item stored in a Mega Tools tool that can't be loaded: {}", error)));
                    if (stack.isEmpty() || stack.get().isEmpty())
                        return;
                    while (items.size() <= index)
                        items.add(ItemStack.EMPTY);
                    items.set(index, stack.get());
                });
                return Pair.of(ItemContainerContents.fromItems(items), input);
            });
        }
    }, "MegaToolsContents");
}
