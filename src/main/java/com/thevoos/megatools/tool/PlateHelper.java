package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.items.EnchantmentPlateItem;
import com.thevoos.megatools.items.MultiToolItem;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/** Enchantment Plate logic: filling plates in an anvil and loading them onto tools. */
public final class PlateHelper
{
    private PlateHelper() {}

    public static void onAnvilUpdate(AnvilUpdateEvent event)
    {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!(left.getItem() instanceof EnchantmentPlateItem) || !right.is(Items.ENCHANTED_BOOK))
            return;

        ItemEnchantments base = EnchantmentPlateItem.getStoredEnchantments(left);
        ItemEnchantments added = EnchantmentPlateItem.onlyAllowed(
                right.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
        // Vanilla's anvil logic must never handle a plate: it would check compatibility against the plate's empty
        // normal enchantments. Cancelling empties the output.
        if (added.isEmpty())
        {
            event.setCanceled(true);
            return;
        }

        ItemEnchantments merged = merge(base, added);
        if (merged.equals(base))
        {
            event.setCanceled(true); // nothing new: conflicting or already at that level
            return;
        }

        ItemStack output = left.copy();
        EnchantmentPlateItem.setStored(output, merged);

        // This output replaces vanilla's, so apply the typed name here.
        String name = event.getName();
        if (name != null)
        {
            if (StringUtil.isBlank(name))
                output.remove(DataComponents.CUSTOM_NAME);
            else if (!name.equals(left.getHoverName().getString()))
                output.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }

        // One level per accepted enchantment level, kept below "Too Expensive!".
        int cost = 1;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : added.entrySet())
            cost += Math.max(1, entry.getIntValue());

        event.setOutput(output);
        event.setCost(Math.min(cost, 39));
        event.setMaterialCost(1);
    }

    /**
     * Merges like an anvil: equal levels go up by one, up to the enchantment's max level; otherwise the higher
     * level wins, so levels above the max are kept. Enchantments incompatible with the plate's are skipped.
     */
    private static ItemEnchantments merge(ItemEnchantments base, ItemEnchantments added)
    {
        ItemEnchantments.Mutable result = new ItemEnchantments.Mutable(base);
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : added.entrySet())
        {
            Holder<Enchantment> enchantment = entry.getKey();
            int level = entry.getIntValue();

            boolean compatible = true;
            for (Holder<Enchantment> existing : result.keySet())
            {
                if (!existing.equals(enchantment) && !Enchantment.areCompatible(existing, enchantment))
                {
                    compatible = false;
                    break;
                }
            }
            if (!compatible)
                continue;

            int current = result.getLevel(enchantment);
            int newLevel = current == level && level < enchantment.value().getMaxLevel()
                    ? level + 1
                    : Math.max(current, level);
            result.set(enchantment, newLevel);
        }
        return result.toImmutable();
    }

    public static void switchPlate(ServerPlayer player)
    {
        ItemStack tool = player.getMainHandItem();
        if (!(tool.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasEnchantPlates())
            return;
        int target = ToolData.getSettings(tool).activePlate() == ToolData.PRIMARY ? ToolData.SECONDARY : ToolData.PRIMARY;
        loadPlate(player, tool, target);
    }

    /** Loads the plate in slot {@code target} onto the tool. Returns false, with a message, if the slot is empty. */
    public static boolean loadPlate(ServerPlayer player, ItemStack tool, int target)
    {
        if (!(tool.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasEnchantPlates())
            return false;

        ToolSettings settings = ToolData.getSettings(tool);
        ToolData.syncLoadedPlate(tool); // the unloaded plate keeps only what the tool still has
        NonNullList<ItemStack> plates = ToolData.getPlates(tool);
        ItemStack plate = plates.get(target);

        if (plate.isEmpty())
        {
            player.displayClientMessage(Component.translatable("message.megatools.plate_slot_empty",
                    Component.translatable(target == ToolData.PRIMARY ? "gui.megatools.primary" : "gui.megatools.secondary")), true);
            return false;
        }

        ToolData.setSettings(tool, settings.withActivePlate(target));
        ToolData.applyActivePlate(tool);

        player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message.megatools.plate_loaded", plateDisplayName(plate)), true);
        return true;
    }

    /**
     * Returns the name for the "loaded" message: a renamed plate's name, otherwise its enchantments. A component,
     * so it is translated on the client.
     */
    public static Component plateDisplayName(ItemStack plate)
    {
        if (plate.has(DataComponents.CUSTOM_NAME))
            return plate.getHoverName();

        MutableComponent list = Component.empty();
        boolean first = true;
        for (Object2IntMap.Entry<Holder<Enchantment>> entry : EnchantmentPlateItem.getStoredEnchantments(plate).entrySet())
        {
            if (!first) list.append(", ");
            list.append(Enchantment.getFullname(entry.getKey(), entry.getIntValue()));
            first = false;
        }
        return first ? plate.getHoverName() : list;
    }
}
