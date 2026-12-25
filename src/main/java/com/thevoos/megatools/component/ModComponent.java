package com.thevoos.megatools.component;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.Codec;
import com.thevoos.megatools.MegaTools;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * A piece of mod data on an item stack, written with its codec into the stack's NBT under
 * {@code {MegaTools: {<name>: ...}}}. Mirrors the 1.21 data component methods with the stack passed in.
 *
 * <p>Decoded values are cached per NBT tag object, since reads happen every tick and frame. Every write and
 * every stack copy creates new tag objects, so a cached value can't outlive its data. Values must not be
 * modified.
 *
 * <p>An empty stack has no data, as in 1.21. In 1.20.1 a stack that was dropped or taken from a slot can stay there
 * with a count of 0 and all of its NBT, so reading it would duplicate what it carried.
 */
public final class ModComponent<T>
{
    /** Root key of the mod's data in an item's NBT. */
    public static final String ROOT = "MegaTools";
    /** Cached for unreadable data, since the cache can't hold null. */
    private static final Object UNREADABLE = new Object();

    private final String name;
    private final Codec<T> codec;
    /** Maps a tag, by identity, to its decoded value. Thread-safe, as both sides use it. */
    private final Cache<Tag, Object> decoded = CacheBuilder.newBuilder().weakKeys().maximumSize(512).build();

    public ModComponent(String name, Codec<T> codec)
    {
        this.name = name;
        this.codec = codec;
    }

    public String name()
    {
        return name;
    }

    /** Returns the value on this stack, or null if it is empty, has none or it can't be read. */
    public @Nullable T get(ItemStack stack)
    {
        return stack.isEmpty() ? null : getEvenIfEmpty(stack);
    }

    /**
     * Returns the value on this stack like {@link #get}, also if its count is 0. Only for a stack that was used up,
     * never for one that may have been moved.
     *
     * @param stack the used up stack
     * @return the value, or null if it has none or it can't be read
     */
    @SuppressWarnings("unchecked")
    public @Nullable T getEvenIfEmpty(ItemStack stack)
    {
        CompoundTag root = stack.getTagElement(ROOT);
        if (root == null)
            return null;
        Tag tag = root.get(name);
        if (tag == null)
            return null;
        Object value = decoded.getIfPresent(tag);
        if (value == null)
        {
            value = codec.parse(NbtOps.INSTANCE, tag)
                    .resultOrPartial(error -> MegaTools.LOGGER.warn("Ignoring unreadable Mega Tools data '{}' on {}: {}", name, stack, error))
                    .map(Object.class::cast)
                    .orElse(UNREADABLE);
            decoded.put(tag, value);
        }
        return value == UNREADABLE ? null : (T) value;
    }

    public T getOrDefault(ItemStack stack, T fallback)
    {
        T value = get(stack);
        return value != null ? value : fallback;
    }

    public boolean has(ItemStack stack)
    {
        if (stack.isEmpty())
            return false;
        CompoundTag root = stack.getTagElement(ROOT);
        return root != null && root.contains(name);
    }

    public void set(ItemStack stack, T value)
    {
        Objects.requireNonNull(value, name);
        Tag tag = codec.encodeStart(NbtOps.INSTANCE, value)
                .resultOrPartial(error -> MegaTools.LOGGER.error("Can't save Mega Tools data '{}': {}", name, error))
                .orElse(null);
        if (tag != null)
            stack.getOrCreateTagElement(ROOT).put(name, tag);
    }

    public void remove(ItemStack stack)
    {
        CompoundTag root = stack.getTagElement(ROOT);
        if (root == null)
            return;
        root.remove(name);
        if (root.isEmpty())
            stack.removeTagKey(ROOT);
    }

    /** Returns a hash of an item and its NBT. */
    public static int hashStack(ItemStack stack)
    {
        return stack.isEmpty() ? 0 : 31 * stack.getItem().hashCode() + Objects.hashCode(stack.getTag()) + stack.getCount();
    }
}
