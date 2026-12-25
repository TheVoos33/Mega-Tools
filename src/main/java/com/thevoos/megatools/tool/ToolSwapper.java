package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.LastSwap;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapOrigin;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.menu.ToolMenu;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.player.PlayerDestroyItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server side of auto-swap. Swapping out moves a stored tool into the hand and stores the original tool
 * inside it ({@code SwapOrigin}); swapping back restores the original tool and returns the swapped-out tool
 * to its storage slot.
 */
public final class ToolSwapper
{
    /** Slot value requesting a swap back. */
    public static final int SWAP_BACK = -1;
    /** Slot value requesting a swap to the last tool swapped to. */
    public static final int SWAP_LAST = -2;

    /** Tools to give back at the end of the tick, carried by swapped-out tools that broke. */
    private static final Map<ServerPlayer, List<ItemStack>> PENDING_RESTORES = new HashMap<>();

    private ToolSwapper()
    {
    }

    public static void handleSwap(ServerPlayer player, int requestedSlot)
    {
        // The menu holds a copy of the storage; close it so the same tool can't also be taken out of it.
        if (player.containerMenu instanceof ToolMenu)
            player.closeContainer();

        SwapOriginGuard.check(player); // the held tool may have lost its data since the last tick
        ItemStack held = player.getMainHandItem();

        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(held);
        if (origin != null)
        {
            swapBack(player, held, origin);
            return;
        }
        if (requestedSlot == SWAP_BACK)
            return;

        if (!(held.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasAutoSwap())
            return;

        int size = multiTool.getTier().storageSlots();
        NonNullList<ItemStack> storage = ToolData.getStorage(held, size);
        if (requestedSlot == SWAP_LAST)
        {
            requestedSlot = findLastSwapped(held, storage);
            if (requestedSlot < 0)
            {
                LastSwap last = ModDataComponents.LAST_SWAP.get(held);
                player.displayClientMessage(last == null || last.item() == Items.AIR
                        ? Component.translatable("message.megatools.no_last_tool")
                        : Component.translatable("message.megatools.last_tool_gone", last.item().getDescription()), true);
                return;
            }
        }
        if (requestedSlot < 0 || requestedSlot >= size)
            return; // slot indices from the client are untrusted

        ItemStack stored = storage.get(requestedSlot);
        if (stored.isEmpty())
            return;

        ItemStack megaTool = held.copy();
        storage.set(requestedSlot, ItemStack.EMPTY);
        ToolData.setStorage(megaTool, storage);
        ModDataComponents.LAST_SWAP.set(megaTool, new LastSwap(requestedSlot, stored.getItem()));

        ItemStack swappedOut = stored.copy();
        ModDataComponents.SWAP_ORIGIN.set(swappedOut, new SwapOrigin(megaTool, requestedSlot));
        player.setItemInHand(InteractionHand.MAIN_HAND, swappedOut);

        playSwapSound(player);
    }

    private static void swapBack(ServerPlayer player, ItemStack held, SwapOrigin origin)
    {
        if (!LostToolTracker.claim(origin))
        {
            ModDataComponents.SWAP_ORIGIN.remove(held);
            player.displayClientMessage(Component.translatable("message.megatools.already_recovered",
                    origin.tool().getHoverName()), true);
            return;
        }
        ItemStack megaTool = origin.tool().copy();
        ItemStack returned = held.copy();
        ModDataComponents.SWAP_ORIGIN.remove(returned);

        if (megaTool.getItem() instanceof MultiToolItem multiTool)
        {
            int size = multiTool.getTier().storageSlots();
            NonNullList<ItemStack> storage = ToolData.getStorage(megaTool, size);

            // The original slot if still free, otherwise the first free slot.
            int target = origin.slot() >= 0 && origin.slot() < size && storage.get(origin.slot()).isEmpty()
                    ? origin.slot() : firstEmpty(storage);
            if (target >= 0)
            {
                storage.set(target, returned);
                ToolData.setStorage(megaTool, storage);
                returned = ItemStack.EMPTY;
            }
        }

        player.setItemInHand(InteractionHand.MAIN_HAND, megaTool);
        giveOrDrop(player, returned); // only if storage is full
        playSwapSound(player);
    }

    /** Queues the carried tool when a swapped-out tool breaks from durability loss; called just before it shrinks. */
    public static void onToolBreaking(ItemStack stack, @Nullable LivingEntity owner)
    {
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(stack);
        if (origin != null && owner != null && !owner.level().isClientSide() && LostToolTracker.claim(origin))
            queueRestore(owner, origin.tool().copy());
    }

    /** Queues the carried tool when a swapped-out tool is destroyed in a way that skips durability loss. */
    public static void onItemDestroyed(PlayerDestroyItemEvent event)
    {
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.getEvenIfEmpty(event.getOriginal());
        if (origin != null && event.getEntity() instanceof ServerPlayer player && LostToolTracker.claim(origin))
            queueRestore(player, origin.tool().copy());
    }

    /** Gives back the queued tools once vanilla has finished clearing the broken tool's hand. */
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END)
            return;
        if (PENDING_RESTORES.isEmpty())
            return;
        Map<ServerPlayer, List<ItemStack>> pending = new HashMap<>(PENDING_RESTORES);
        PENDING_RESTORES.clear();
        pending.forEach((player, tools) -> tools.forEach(tool -> restore(player, tool)));
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        // runs before the player is saved, so the tool is saved with them
        if (event.getEntity() instanceof ServerPlayer player)
        {
            List<ItemStack> tools = PENDING_RESTORES.remove(player);
            if (tools != null)
                tools.forEach(tool -> restore(player, tool));
        }
    }

    public static void onServerStopped(ServerStoppedEvent event)
    {
        PENDING_RESTORES.clear();
    }

    /**
     * Queues the tool for a player, or drops it for any other entity. A break that also fires the destroy event
     * queues the same tool twice, so an equal queued tool is skipped.
     */
    private static void queueRestore(LivingEntity owner, ItemStack tool)
    {
        if (owner instanceof ServerPlayer player)
        {
            List<ItemStack> tools = PENDING_RESTORES.computeIfAbsent(player, p -> new ArrayList<>());
            if (tools.stream().noneMatch(queued -> ItemStack.matches(queued, tool)))
                tools.add(tool);
        }
        else if (owner.level() instanceof ServerLevel)
            owner.spawnAtLocation(tool);
    }

    /** Returns whether the stack is a Mega Tool or a swapped-out tool carrying one. */
    public static boolean holdsMegaTool(ItemStack stack)
    {
        if (MultiToolItem.isMegaTool(stack))
            return true;
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(stack);
        return origin != null && MultiToolItem.isMegaTool(origin.tool());
    }

    /** Returns whether the stack is a swapped-out tool whose carried tool is immune to the fire damage {@code source}. */
    public static boolean carriesFireproofTool(ItemStack stack, DamageSource source)
    {
        if (!source.is(DamageTypeTags.IS_FIRE))
            return false;
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(stack);
        return origin != null && !origin.tool().getItem().canBeHurtBy(source);
    }

    /** Puts the tool in the empty main hand, or else in the inventory, and tells the player; drops it if they died. */
    private static void restore(Player player, ItemStack tool)
    {
        if (!player.isAlive())
            player.drop(tool, false);
        else if (player.getMainHandItem().isEmpty())
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        else
            giveOrDrop(player, tool);
        player.displayClientMessage(Component.translatable("message.megatools.swap_restored", tool.getHoverName()), true);
    }

    /** Returns the storage slot of the last swapped-to tool: its previous slot if it's still there, else the first match. */
    private static int findLastSwapped(ItemStack tool, NonNullList<ItemStack> storage)
    {
        LastSwap last = ModDataComponents.LAST_SWAP.get(tool);
        if (last == null || last.item() == Items.AIR) // air: the tool's mod was removed
            return -1;
        if (last.slot() >= 0 && last.slot() < storage.size() && storage.get(last.slot()).is(last.item()))
            return last.slot();
        for (int i = 0; i < storage.size(); i++)
            if (storage.get(i).is(last.item()))
                return i;
        return -1;
    }

    private static int firstEmpty(NonNullList<ItemStack> items)
    {
        for (int i = 0; i < items.size(); i++)
            if (items.get(i).isEmpty()) return i;
        return -1;
    }

    private static void giveOrDrop(Player player, ItemStack stack)
    {
        if (!stack.isEmpty() && !player.getInventory().add(stack))
            player.drop(stack, false);
    }

    private static void playSwapSound(Player player)
    {
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5F, 1.4F);
    }
}