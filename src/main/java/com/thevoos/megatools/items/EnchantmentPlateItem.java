package com.thevoos.megatools.items;

import com.thevoos.megatools.KeyNames;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enchantment Plate: holds enchantments for a tool, like an enchanted book. It is enchanted at an enchanting
 * table or with books in an anvil (see {@code PlateHelper}), and only accepts enchantments that a sword,
 * pickaxe, axe, shovel, hoe, shears, brush or flint and steel supports.
 *
 * <p>Enchantments are kept in the stored enchantments component. The normal enchantments component stays
 * present but empty, because vanilla only considers items with it enchantable.
 */
public class EnchantmentPlateItem extends Item
{
    /** Enchanting table enchantability. */
    private static final int ENCHANTMENT_VALUE = 14;

    public EnchantmentPlateItem(Item.Properties properties)
    {
        super(properties.stacksTo(1).rarity(Rarity.UNCOMMON));
    }

    /** Reference tools used to decide which enchantments a plate accepts; created lazily. */
    private static volatile List<ItemStack> referenceTools;
    /** Cache for {@link #allows}, cleared when tags reload. Shared by the client and integrated server. */
    private static final Map<Holder<Enchantment>, Boolean> ALLOWED = new ConcurrentHashMap<>();

    /** Returns whether the enchantment supports any of the tools a paxel replaces. */
    public static boolean allows(Holder<Enchantment> enchantment)
    {
        Boolean cached = ALLOWED.get(enchantment);
        if (cached == null)
        {
            cached = computeAllows(enchantment);
            ALLOWED.put(enchantment, cached);
        }
        return cached;
    }

    private static boolean computeAllows(Holder<Enchantment> enchantment)
    {
        List<ItemStack> tools = referenceTools;
        if (tools == null)
            referenceTools = tools = List.of(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.DIAMOND_SHOVEL),
                    new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_HOE),
                    new ItemStack(Items.SHEARS), new ItemStack(Items.BRUSH), new ItemStack(Items.FLINT_AND_STEEL));
        for (ItemStack tool : tools)
            if (enchantment.value().isSupportedItem(tool))
                return true;
        return false;
    }

    /** Clears the {@link #allows} cache when tags are reloaded. */
    public static void onTagsUpdated(TagsUpdatedEvent event)
    {
        ALLOWED.clear();
    }

    /** Returns whether a plate accepts every enchantment in the set. */
    private static boolean allAllowed(ItemEnchantments enchantments)
    {
        for (Holder<Enchantment> enchantment : enchantments.keySet())
            if (!allows(enchantment))
                return false;
        return true;
    }

    /** Returns the enchantments a plate accepts; the same instance if nothing is removed. */
    public static ItemEnchantments onlyAllowed(ItemEnchantments enchantments)
    {
        if (allAllowed(enchantments))
            return enchantments;
        ItemEnchantments.Mutable result = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet())
            if (allows(entry.getKey()))
                result.set(entry.getKey(), entry.getIntValue());
        return result.toImmutable();
    }

    /**
     * Returns the plate's enchantments: the stored ones plus any not yet moved from the normal component,
     * limited to the ones a plate accepts.
     */
    public static ItemEnchantments getStoredEnchantments(ItemStack plate)
    {
        ItemEnchantments stored = plate.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        ItemEnchantments direct = plate.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (direct.isEmpty())
            return onlyAllowed(stored);
        ItemEnchantments.Mutable merged = new ItemEnchantments.Mutable(stored);
        direct.entrySet().forEach(e -> merged.upgrade(e.getKey(), e.getIntValue()));
        return onlyAllowed(merged.toImmutable());
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment)
    {
        return allows(enchantment);
    }

    /** An unenchanted plate can be enchanted at an enchanting table. */
    @Override
    public boolean isEnchantable(ItemStack stack)
    {
        return stack.getCount() == 1 && getStoredEnchantments(stack).isEmpty();
    }

    @Override
    public int getEnchantmentValue()
    {
        return ENCHANTMENT_VALUE;
    }

    /** Stores enchanting table enchantments as stored enchantments, like a book. */
    @Override
    public ItemStack applyEnchantments(ItemStack stack, List<EnchantmentInstance> enchantments)
    {
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(getStoredEnchantments(stack));
        for (EnchantmentInstance instance : enchantments)
            if (allows(instance.enchantment))
                stored.upgrade(instance.enchantment, instance.level);
        setStored(stack, stored.toImmutable());
        return stack;
    }

    /**
     * Moves normal enchantments (from {@code /enchant} or other mods) into the stored ones and drops any a
     * plate doesn't accept.
     */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected)
    {
        if (level.isClientSide())
            return;
        ItemEnchantments direct = stack.get(DataComponents.ENCHANTMENTS);
        ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (direct == null || !direct.isEmpty() || !allAllowed(stored)) // avoids allocating every tick
            setStored(stack, getStoredEnchantments(stack));
    }

    /** Sets the stored enchantments and resets the normal component to its empty default. */
    public static void setStored(ItemStack plate, ItemEnchantments enchantments)
    {
        plate.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty())
            plate.remove(DataComponents.STORED_ENCHANTMENTS);
        else
            plate.set(DataComponents.STORED_ENCHANTMENTS, enchantments);
    }

    @Override
    public boolean isFoil(ItemStack stack)
    {
        return !getStoredEnchantments(stack).isEmpty() || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        if (getStoredEnchantments(stack).isEmpty())
            tooltip.add(Component.translatable("tooltip.megatools.plate.empty").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.megatools.plate.usage", Component.keybind(KeyNames.OPEN_GUI)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
