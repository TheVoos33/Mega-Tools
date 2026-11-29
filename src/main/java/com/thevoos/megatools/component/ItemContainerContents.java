package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable contents of a small container stored on a tool. A stand-in for the 1.21 component of the same
 * name, saved in the tool's NBT through {@code ModComponent}.
 */
public final class ItemContainerContents
{
    public static final ItemContainerContents EMPTY = new ItemContainerContents(List.of());

    /** One filled slot as saved. */
    private record Slot(int slot, ItemStack item)
    {
        static final Codec<Slot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, 255).fieldOf("slot").forGetter(Slot::slot),
                ItemStack.CODEC.fieldOf("item").forGetter(Slot::item)
        ).apply(instance, Slot::new));
    }

    /** Strict format; {@code LenientContents} reads it more leniently. */
    public static final Codec<ItemContainerContents> CODEC = Slot.CODEC.listOf().xmap(ItemContainerContents::fromSlots, ItemContainerContents::asSlots);

    /** Every slot up to the last filled one; empty slots are EMPTY. Never modified. */
    private final List<ItemStack> items;

    private ItemContainerContents(List<ItemStack> items)
    {
        this.items = items;
    }

    /** Returns contents holding copies of the stacks, without trailing empty slots. */
    public static ItemContainerContents fromItems(List<ItemStack> stacks)
    {
        int size = stacks.size();
        while (size > 0 && stacks.get(size - 1).isEmpty())
            size--;
        if (size == 0)
            return EMPTY;
        List<ItemStack> copies = new ArrayList<>(size);
        for (int i = 0; i < size; i++)
            copies.add(stacks.get(i).copy());
        return new ItemContainerContents(Collections.unmodifiableList(copies));
    }

    static ItemContainerContents fromSlots(List<Slot> slots)
    {
        List<ItemStack> items = new ArrayList<>();
        for (Slot slot : slots)
        {
            while (items.size() <= slot.slot())
                items.add(ItemStack.EMPTY);
            items.set(slot.slot(), slot.item());
        }
        return fromItems(items);
    }

    private List<Slot> asSlots()
    {
        List<Slot> slots = new ArrayList<>();
        for (int i = 0; i < items.size(); i++)
            if (!items.get(i).isEmpty())
                slots.add(new Slot(i, items.get(i)));
        return slots;
    }

    /** Copies the stored stacks into {@code destination}, up to its size. */
    public void copyInto(NonNullList<ItemStack> destination)
    {
        for (int i = 0; i < destination.size(); i++)
            destination.set(i, i < items.size() ? items.get(i).copy() : ItemStack.EMPTY);
    }

    /** Returns the filled slots without copying; read only. */
    public Iterable<ItemStack> nonEmptyItems()
    {
        return () -> items.stream().filter(stack -> !stack.isEmpty()).iterator();
    }

    @Override
    public boolean equals(Object o)
    {
        if (this == o)
            return true;
        if (!(o instanceof ItemContainerContents other) || items.size() != other.items.size())
            return false;
        for (int i = 0; i < items.size(); i++)
            if (!ItemStack.matches(items.get(i), other.items.get(i)))
                return false;
        return true;
    }

    @Override
    public int hashCode()
    {
        int hash = 0;
        for (ItemStack stack : items)
            hash = 31 * hash + ModComponent.hashStack(stack);
        return hash;
    }
}
