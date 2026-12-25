package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Attached to a tool swapped out of a tool's storage. Holds the complete original tool and the storage slot
 * the swapped-out tool came from, so swapping back restores both.
 *
 * <p>{@link #tool()} must not be modified; copy it first.
 *
 * @param tool the original tool
 * @param slot the storage slot the swapped-out tool came from
 * @param id   identifies this swap, to recover the tool if it is lost; null if an older version swapped it out
 */
public record SwapOrigin(ItemStack tool, int slot, @Nullable UUID id)
{
    public static final Codec<SwapOrigin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("tool").forGetter(SwapOrigin::tool),
            Codec.INT.fieldOf("slot").forGetter(SwapOrigin::slot),
            UUIDUtil.CODEC.optionalFieldOf("id").forGetter(origin -> Optional.ofNullable(origin.id()))
    ).apply(instance, (tool, slot, id) -> new SwapOrigin(tool, slot, id.orElse(null))));

    /**
     * Creates the data of a new swap, with its own id.
     *
     * @param tool the original tool
     * @param slot the storage slot the swapped-out tool came from
     */
    public SwapOrigin(ItemStack tool, int slot)
    {
        this(tool, slot, UUID.randomUUID());
    }

    /**
     * Returns this data with a new id.
     *
     * @return a copy with its own id
     */
    public SwapOrigin withNewId()
    {
        return new SwapOrigin(tool, slot);
    }

    // ItemStack uses identity equality; compare contents instead.
    @Override
    public boolean equals(Object o)
    {
        return o instanceof SwapOrigin other && slot == other.slot && Objects.equals(id, other.id)
                && ItemStack.matches(tool, other.tool);
    }

    @Override
    public int hashCode()
    {
        return 31 * ModComponent.hashStack(tool) + slot;
    }
}
