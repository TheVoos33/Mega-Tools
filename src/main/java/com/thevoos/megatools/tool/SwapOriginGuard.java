package com.thevoos.megatools.tool;

import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapOrigin;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps the tool carried by a held swapped-out tool when another mod clears that tool's NBT. ExtendedAE's ME
 * Wireless Setup Kit and AE2's Memory Card remove all of their NBT to forget what they copied, which would delete
 * the carried tool with it.
 *
 * <p>Clearing the NBT keeps the same {@link ItemStack} object in the hand, while swapping back or moving the tool
 * away puts another one there. So the carried tool is only put back on the very stack that lost it, and can't be
 * duplicated.
 */
public final class SwapOriginGuard
{
    private static final InteractionHand[] HANDS = InteractionHand.values();

    /** The swapped-out tools in each player's hands, by hand; a hand without one is null. */
    private static final Map<ServerPlayer, Held[]> HELD = new HashMap<>();

    /** A swapped-out tool in a hand and the data it must keep. */
    private record Held(ItemStack stack, SwapOrigin origin) {}

    private SwapOriginGuard() {}

    /**
     * Checks the hands of players holding a swapped-out tool at the start of the tick. Players' actions are handled
     * between ticks, so this puts a carried tool back before its loss is sent to the client.
     *
     * @param event the server tick
     */
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.START || HELD.isEmpty())
            return;
        HELD.keySet().removeIf(ServerPlayer::isRemoved); // respawning replaces the player object
        List.copyOf(HELD.keySet()).forEach(SwapOriginGuard::check); // a copy, as check changes the map
    }

    /**
     * Checks the player's hands at the end of their tick.
     *
     * @param event the player tick
     */
    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player)
            check(player);
    }

    /**
     * Checks the player's hands before they are saved, and forgets the player.
     *
     * @param event the logout
     */
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            check(player);
            HELD.remove(player);
        }
    }

    /**
     * Forgets every player.
     *
     * @param event the server stop
     */
    public static void onServerStopped(ServerStoppedEvent event)
    {
        HELD.clear();
    }

    /**
     * Puts back the carried tool on a held swapped-out tool that lost it, and remembers what the hands hold now.
     *
     * @param player the player whose hands are checked
     */
    public static void check(ServerPlayer player)
    {
        Held[] held = HELD.get(player);
        boolean restored = false;
        boolean any = false;
        for (InteractionHand hand : HANDS)
        {
            ItemStack stack = player.getItemInHand(hand);
            Held before = held == null ? null : held[hand.ordinal()];
            if (before != null && before.stack() == stack && !stack.isEmpty()
                    && !ModDataComponents.SWAP_ORIGIN.has(stack)
                    && !LostToolTracker.isRecovered(player.server, before.origin()))
            {
                ModDataComponents.SWAP_ORIGIN.set(stack, before.origin());
                restored = true;
            }

            SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(stack);
            if (origin == null)
            {
                if (held != null)
                    held[hand.ordinal()] = null;
                continue;
            }
            if (origin.id() == null) // here, so that data put back later has the same id
            {
                origin = origin.withNewId();
                ModDataComponents.SWAP_ORIGIN.set(stack, origin);
                origin = ModDataComponents.SWAP_ORIGIN.get(stack);
            }
            any = true;
            if (held == null)
            {
                held = new Held[HANDS.length];
                HELD.put(player, held);
            }
            if (before == null || before.stack() != stack || before.origin() != origin)
                held[hand.ordinal()] = new Held(stack, origin);
        }
        if (!any && held != null)
            HELD.remove(player);
        // The client may have cleared its own copy, a change the server can't see.
        if (restored)
            player.containerMenu.sendAllDataToRemote();
    }
}
