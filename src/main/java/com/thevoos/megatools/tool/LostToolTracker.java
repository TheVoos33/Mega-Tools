package com.thevoos.megatools.tool;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapOrigin;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Notices when a swapped-out tool, or the tool it carries, disappears because of a bug, and lets the player recover
 * the carried tool with {@code /megatools recover}.
 *
 * <p>Every tick it notes the swapped-out tools in each player's inventory, cursor and open screen. One that is gone
 * from all of them is lost, unless it was dropped, broke, was swapped back or used in a recipe, was left behind in a
 * screen that closed, or its player died. What happens to a dropped tool is never a loss, such as burning in lava.
 *
 * <p>A tool stored without a slot, as in an ME terminal, looks lost too. That is harmless: it is forgotten when the
 * tool is seen again, and recovering voids the stored one (see {@link LostTools}).
 */
public final class LostToolTracker
{
    /** Ticks a tool must be gone before it counts as lost, for mods that take a moment to move an item. */
    private static final int CONFIRM_TICKS = 20;

    /** The swapped-out tools each player had at the end of the last tick, by swap id. */
    private static final Map<UUID, Map<UUID, Seen>> SEEN = new HashMap<>();
    /** Tools that are gone but not yet for {@link #CONFIRM_TICKS}, by swap id. */
    private static final Map<UUID, Missing> MISSING = new HashMap<>();
    /** Swap ids that were dropped or gave back their tool since the last check. */
    private static final Set<UUID> ACCOUNTED_FOR = new HashSet<>();

    /** A carried tool and the open screen its swapped-out tool was in, or null if the player had it. */
    private record Seen(SwapOrigin origin, @Nullable AbstractContainerMenu menu) {}

    /** A missing carried tool, the player who had it last and the ticks until it counts as lost. */
    private record Missing(UUID owner, SwapOrigin origin, int ticksLeft) {}

    private LostToolTracker() {}

    /**
     * Must be called before a swapped-out tool gives back the tool it carries.
     *
     * @param origin the carried tool
     * @return false if it was already recovered, so it must not be given back again
     */
    public static boolean claim(SwapOrigin origin)
    {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || origin.id() == null)
            return true;
        LostTools tools = LostTools.get(server);
        if (tools.isRecovered(origin.id()))
            return false;
        // At once, so it can't also be recovered in this tick.
        tools.found(origin.id());
        MISSING.remove(origin.id());
        ACCOUNTED_FOR.add(origin.id());
        return true;
    }

    /**
     * Returns whether the carried tool was already recovered.
     *
     * @param server the running server
     * @param origin the carried tool
     * @return whether its swapped-out tool must lose it
     */
    public static boolean isRecovered(MinecraftServer server, SwapOrigin origin)
    {
        return origin.id() != null && LostTools.get(server).isRecovered(origin.id());
    }

    /**
     * Checks every player's tools at the end of the tick.
     *
     * @param event the server tick
     */
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase == TickEvent.Phase.END)
            update(event.getServer(), event.getServer().getPlayerList().getPlayers());
    }

    /**
     * Accounts for a swapped-out tool that is dropped or loaded as an item in the world.
     *
     * @param event the entity that joins a level
     */
    public static void onEntityJoin(EntityJoinLevelEvent event)
    {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ItemEntity entity))
            return;
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(entity.getItem());
        if (origin != null && !claim(origin))
            ModDataComponents.SWAP_ORIGIN.remove(entity.getItem());
    }

    /**
     * Stops watching a player's tools; they are saved with the player.
     *
     * @param event the logout
     */
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        SEEN.remove(event.getEntity().getUUID());
    }

    /**
     * Saves the tools that are still missing as lost, before the world is saved.
     *
     * @param event the server stop
     */
    public static void onServerStopping(ServerStoppingEvent event)
    {
        LostTools tools = LostTools.get(event.getServer());
        MISSING.values().forEach(missing -> tools.add(missing.owner(), missing.origin()));
        MISSING.clear();
    }

    /**
     * Forgets everything about the stopped world.
     *
     * @param event the server stop
     */
    public static void onServerStopped(ServerStoppedEvent event)
    {
        SEEN.clear();
        MISSING.clear();
        ACCOUNTED_FOR.clear();
    }

    /** Compares the players' tools with those of the last call; once per tick. */
    static void update(MinecraftServer server, List<ServerPlayer> players)
    {
        LostTools tools = LostTools.get(server);
        Map<UUID, Map<UUID, Seen>> before = new HashMap<>();
        for (ServerPlayer player : players)
        {
            Map<UUID, Seen> previous = SEEN.remove(player.getUUID());
            // Dying may move items into a grave, and creative players delete items on purpose.
            if (!player.isAlive() || player.getAbilities().instabuild)
                continue;
            if (previous != null)
                before.put(player.getUUID(), previous);
            Map<UUID, Seen> now = scan(player, tools);
            if (!now.isEmpty())
                SEEN.put(player.getUUID(), now);
        }

        // Only now, as a tool may have gone from one player to another.
        for (Map<UUID, Seen> seen : SEEN.values())
            for (UUID id : seen.keySet())
            {
                ACCOUNTED_FOR.add(id);
                MISSING.remove(id);
                tools.found(id);
            }
        for (ServerPlayer player : players)
            before.getOrDefault(player.getUUID(), Map.of()).forEach((id, seen) ->
            {
                boolean screenClosed = seen.menu() != null && seen.menu() != player.containerMenu;
                if (!screenClosed && !ACCOUNTED_FOR.contains(id))
                    MISSING.putIfAbsent(id, new Missing(player.getUUID(), seen.origin(), CONFIRM_TICKS));
            });
        ACCOUNTED_FOR.clear();

        if (!MISSING.isEmpty())
            confirmMissing(tools);
    }

    /** Returns the swapped-out tools in the player's inventory, cursor and open screen, by swap id. */
    private static Map<UUID, Seen> scan(ServerPlayer player, LostTools tools)
    {
        SwapOriginGuard.check(player); // a held tool may be about to get its data back
        Map<UUID, Seen> found = new HashMap<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            note(inventory.getItem(i), null, tools, found);
        AbstractContainerMenu menu = player.containerMenu;
        note(menu.getCarried(), null, tools, found);
        for (Slot slot : menu.slots)
            if (slot.container != inventory)
                note(slot.getItem(), menu, tools, found);
        return found;
    }

    /** Adds the stack to the found tools if it is a swapped-out tool, or takes a recovered tool out of it. */
    private static void note(ItemStack stack, @Nullable AbstractContainerMenu menu, LostTools tools,
            Map<UUID, Seen> found)
    {
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(stack);
        if (origin == null)
            return;
        if (origin.id() == null) // swapped out by an older version
        {
            origin = origin.withNewId();
            ModDataComponents.SWAP_ORIGIN.set(stack, origin);
        }
        if (tools.isRecovered(origin.id()))
            ModDataComponents.SWAP_ORIGIN.remove(stack);
        else
            found.putIfAbsent(origin.id(), new Seen(origin, menu));
    }

    /** Counts down the missing tools and saves those that stay missing as lost. */
    private static void confirmMissing(LostTools tools)
    {
        for (Iterator<Map.Entry<UUID, Missing>> it = MISSING.entrySet().iterator(); it.hasNext(); )
        {
            Map.Entry<UUID, Missing> entry = it.next();
            Missing missing = entry.getValue();
            if (missing.ticksLeft() > 1)
            {
                entry.setValue(new Missing(missing.owner(), missing.origin(), missing.ticksLeft() - 1));
                continue;
            }
            it.remove();
            tools.add(missing.owner(), missing.origin());
            MegaTools.LOGGER.info("{} of player {} was lost with its swapped-out tool (swap {})",
                    missing.origin().tool().getHoverName().getString(), missing.owner(), entry.getKey());
        }
    }
}
