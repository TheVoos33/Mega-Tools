package com.thevoos.megatools.tool;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.items.ModTags;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.network.MegaToolBreakPayload;
import com.thevoos.megatools.network.MegaToolPokePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.TriState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Mega Tool mining. Breakable blocks break in one hit, ignoring mining penalties and other mods' speed
 * changes. With Delayed Break on, holding the attack button waits {@code megaToolHoldDelayTicks} between
 * breaks, while each new click breaks immediately. Blocks in {@code #megatools:not_mineable} are mined
 * like with an empty hand, and with Allthemodium a tier can't break ores it is too weak for.
 *
 * <p>The client decides when a block breaks and sends {@link MegaToolBreakPayload} just before vanilla's
 * dig packet; the server grants exactly that break. The speed is set through {@code PlayerMixin} on the
 * result of {@code Player#getDestroySpeed} rather than a BreakSpeed listener, so other listeners can't
 * override it.
 */
public final class MegaToolMining
{
    private static final float INSTANT_SPEED = 1.0E7F;
    private static final long NEVER = Long.MIN_VALUE / 4;
    /** How many server ticks a break granted by {@link MegaToolBreakPayload} stays valid. */
    private static final int SERVER_PERMIT_TICKS = 5;

    // Client state, only used on the client thread.
    private static long clientLastBreak = NEVER;
    private static long clientFreshUntil = NEVER;
    /** Whether the attack button is held; supplied by the client entry point. */
    private static BooleanSupplier clientAttackDown = () -> false;
    /**
     * True while the client game tick runs. Mining only happens in the tick, while HUD mods query the speed
     * during rendering, so only in-tick calls may consume a click or start the delay.
     */
    private static boolean clientInTick;

    // Server state: game tick until which a break granted by the client is valid, per player.
    private static final Map<UUID, Long> SERVER_PERMIT_UNTIL = new HashMap<>();

    private MegaToolMining() {}

    public static void setClientInTick(boolean inTick) { clientInTick = inTick; }

    public static void setClientAttackDownSupplier(BooleanSupplier supplier) { clientAttackDown = supplier; }

    public static boolean isMegaTool(ItemStack stack)
    {
        return stack.getItem() instanceof MultiToolItem multiTool && multiTool.getTier().isMega();
    }

    /**
     * Returns the speed {@code Player#getDestroySpeed} should return, given the speed it computed; unchanged when
     * the held item isn't one of the mod's tools.
     */
    public static float finalDigSpeed(Player player, BlockState state, @Nullable BlockPos pos, float speed)
    {
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof MultiToolItem multiTool))
            return speed;
        if (speed < 0.0F)
            return speed; // a BreakSpeed listener cancelled the event: the block stays protected
        if (MultiToolItem.isBroken(held))
            return 0.0F;
        // Breaking off: only blocks an empty hand breaks instantly still break, at the normal speed.
        if (ToolData.hasFlag(held, ToolSettings.BREAK_OFF))
            return pos != null && DisabledToolHandler.breaksInstantlyByHand(player.level(), pos, state) ? speed : 0.0F;
        if (!multiTool.getTier().isMega())
            return speed;

        if (player.getAbilities().instabuild)
            return speed;
        if (multiTool.getTier().tooWeakFor(state))
            return 0.0F; // Allthemodium ore this tier is too weak for
        if (state.is(ModTags.NOT_MINEABLE))
            return speed; // not the correct tool: mines like an empty hand

        boolean client = player.level().isClientSide();
        // Progress is speed / hardness, so speed 0 on a zero-hardness block gives NaN, which on the client keeps
        // the block from ever breaking. These blocks must never get speed 0.
        boolean zeroHardness = isZeroHardness(player, state, Optional.ofNullable(pos));

        if (!client)
        {
            // Each dig packet is checked separately, so -1 is safe for zero hardness: -1 / 0 is -Infinity.
            boolean granted = !ToolData.hasFlag(held, ToolSettings.DELAYED_BREAK)
                    || player.level().getGameTime() <= SERVER_PERMIT_UNTIL.getOrDefault(player.getUUID(), NEVER);
            return granted ? INSTANT_SPEED : zeroHardness ? -1.0F : 0.0F;
        }

        if (zeroHardness)
            return INSTANT_SPEED; // the client applies the delay for these blocks in onLeftClickBlock

        return clientPermitsBreak(player, held) ? INSTANT_SPEED : 0.0F;
    }

    /**
     * Returns whether a block may break now on the client. For real mining, a permitted break starts the
     * delay, plays the poke and tells the server.
     */
    private static boolean clientPermitsBreak(Player player, ItemStack held)
    {
        boolean delayed = ToolData.hasFlag(held, ToolSettings.DELAYED_BREAK);
        long now = player.level().getGameTime();
        int delay = Config.MEGA_TOOL_HOLD_DELAY_TICKS.get();
        boolean permitted = !delayed
                || now <= clientFreshUntil
                || now - clientLastBreak >= delay
                || now == clientLastBreak; // vanilla may ask twice in the breaking tick

        if (permitted && isClientMining(player) && now != clientLastBreak)
        {
            // The block finishes in this call chain; tell the server before vanilla sends its dig packet.
            clientLastBreak = now;
            clientFreshUntil = NEVER; // a click permits one immediate break
            MegaToolPoke.triggerLocal();
            if (delayed)
                ClientPacketDistributor.sendToServer(MegaToolBreakPayload.INSTANCE);
        }
        return permitted;
    }

    private static boolean isZeroHardness(Player player, BlockState state, Optional<BlockPos> pos)
    {
        return pos.isPresent() && state.getDestroySpeed(player.level(), pos.get()) == 0.0F;
    }

    /** Returns whether this is real mining: in the game tick, with the button held or just clicked. */
    private static boolean isClientMining(Player player)
    {
        return clientInTick
                && (clientAttackDown.getAsBoolean() || player.level().getGameTime() <= clientFreshUntil);
    }

    /** Resets the client timers when joining a world, since they use that world's game time. */
    public static void resetClient()
    {
        clientLastBreak = NEVER;
        clientFreshUntil = NEVER;
    }

    /** Records a fresh attack button press with a Mega Tool. */
    public static void markClientFreshClick(long gameTime)
    {
        clientFreshUntil = gameTime + 2;
    }

    /** Grants the break announced by {@link MegaToolBreakPayload}. */
    public static void grantServerBreak(Player player)
    {
        SERVER_PERMIT_UNTIL.put(player.getUUID(), player.level().getGameTime() + SERVER_PERMIT_TICKS);
    }

    /**
     * Applies the hold delay to zero-hardness blocks on the client, whose speed can't be 0. Setting useItem to
     * FALSE skips the mining for this tick.
     */
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event)
    {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (!isMegaTool(held))
            return;

        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!event.getLevel().isClientSide() || player.getAbilities().instabuild
                || MultiToolItem.isBroken(held) || ToolData.hasFlag(held, ToolSettings.BREAK_OFF))
            return; // handled by DisabledToolHandler
        if (((MultiToolItem) held.getItem()).getTier().tooWeakFor(state))
        {
            // No mining, but the block still receives the click.
            event.setUseItem(TriState.FALSE);
            player.sendOverlayMessage(Component.translatable(state.is(ModTags.NEEDS_VIBRANIUM_MEGA_TOOL)
                    ? "message.megatools.needs_vibranium_mega_tool" : "message.megatools.needs_allthemodium_mega_tool")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }
        PlayerInteractEvent.LeftClickBlock.Action action = event.getAction();
        if (action != PlayerInteractEvent.LeftClickBlock.Action.START && action != PlayerInteractEvent.LeftClickBlock.Action.CLIENT_HOLD)
            return;
        if (event.getUseItem().isFalse() || state.is(ModTags.NOT_MINEABLE)
                || !isZeroHardness(player, state, Optional.of(event.getPos())))
            return;

        if (!clientPermitsBreak(player, held))
            event.setUseItem(TriState.FALSE);
    }

    /** Uses up the granted break and shows the poke to other players. */
    public static void onBlockBroken(BreakBlockEvent event)
    {
        Player player = event.getPlayer();
        if (player == null || !isMegaTool(player.getMainHandItem()))
            return;
        if (event.getLevel().isClientSide())
            return; // the rest is server bookkeeping
        SERVER_PERMIT_UNTIL.remove(player.getUUID());
        broadcastPoke(player);
    }

    /** Shows the poke of a Mega Tool hit to other players. */
    public static void onAttackEntity(AttackEntityEvent event)
    {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (!player.level().isClientSide() && isMegaTool(held) && !MultiToolItem.isBroken(held))
            broadcastPoke(player); // not reached for hits DisabledToolHandler cancelled
    }

    /** Sends the poke animation to players tracking this player. */
    private static void broadcastPoke(Player player)
    {
        PacketDistributor.sendToPlayersTrackingEntity(player, new MegaToolPokePayload(player.getId()));
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        SERVER_PERMIT_UNTIL.remove(event.getEntity().getUUID());
    }

    /** Clears permits, since game time starts over in the next world. */
    public static void onServerStopped(ServerStoppedEvent event)
    {
        SERVER_PERMIT_UNTIL.clear();
    }
}
