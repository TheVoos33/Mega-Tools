package com.thevoos.megatools.tool;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.block.ModBlocks;
import com.thevoos.megatools.block.ToolLightBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.phys.Vec3;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Server side of held-tool lighting. While a player holds a lit tool, one invisible {@code ToolLightBlock}
 * at level 15 follows them: at the head if free, otherwise at the feet, above the head or next to head and
 * feet. Lights only replace air or still water and are placed without neighbour updates.
 *
 * <p>To avoid flicker, a light only moves once the eyes are {@link #CELL_HYSTERESIS} into another block, a
 * replaced light stays on for {@link #FADE_TICKS}, and in dense vegetation the current light is kept while
 * within {@link #KEEP_REACH}. Players with an active shader pack get no light block.
 *
 * <p>A client applies the light of freshly received chunks with a delay and can miss changes made in that
 * time, so the light of recently sent chunks is re-sent after a change (see {@link #noteLightChange}).
 */
public final class ToolLightManager
{
    /** Block update flags: send to clients without neighbour or shape updates. */
    public static final int SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /** Light level of every tool light. */
    public static final int LIGHT_LEVEL = 15;
    /** Ticks a replaced light stays on after its successor is placed. */
    private static final int FADE_TICKS = 4;
    /** How far the eyes must be inside another block before the light moves. */
    private static final double CELL_HYSTERESIS = 0.3;
    /** When no spot near the head is free, the current light is kept within this distance. */
    private static final int KEEP_REACH = 2;
    /** Ticks after a chunk was sent during which light changes in it are re-sent. */
    private static final int RESYNC_WINDOW = 300;
    /** Ticks changes are collected before the light is re-sent. */
    private static final int RESYNC_DELAY = 5;
    /** Maximum inside width and height of a Nether portal frame. */
    private static final int PORTAL_SIZE = 21;
    /** Distance a level 15 light reaches. */
    private static final int LIGHT_REACH = LIGHT_LEVEL - 1;

    private record LightKey(ResourceKey<Level> dimension, BlockPos pos) {}

    /** The light a player currently uses; {@code pos} is null when there is none. */
    private static final class PlayerLight
    {
        final ResourceKey<Level> dimension;
        BlockPos pos;

        PlayerLight(ResourceKey<Level> dimension)
        {
            this.dimension = dimension;
        }

        boolean uses(LightKey key)
        {
            return dimension == key.dimension() && key.pos().equals(pos);
        }
    }

    private static final Map<UUID, PlayerLight> PLAYERS = new HashMap<>();
    /** Lights no longer used, mapped to the server tick at which they are removed. */
    private static final Map<LightKey, Long> FADING = new HashMap<>();
    /** Players whose shader pack lights their held tool. */
    private static final Set<UUID> SHADER_LIGHT = new HashSet<>();
    /** Per player: recently sent chunks, mapped to the server tick they were sent. */
    private static final Map<UUID, Long2LongOpenHashMap> RECENT_CHUNKS = new HashMap<>();
    /** Per player: chunks whose block light is to be re-sent. */
    private static final Map<UUID, Long2ObjectOpenHashMap<Resync>> RESYNC = new HashMap<>();

    /** Block light sections of one chunk to re-send to one player. */
    private static final class Resync
    {
        final ResourceKey<Level> dimension;
        final BitSet sections = new BitSet();
        long due;

        Resync(ResourceKey<Level> dimension)
        {
            this.dimension = dimension;
        }
    }

    private ToolLightManager() {}

    public static void onPlayerTick(TickEvent.PlayerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END)
            return;
        // Fake players never get lights: nothing would remove them.
        if (!(event.player instanceof ServerPlayer player) || player instanceof FakePlayer)
            return;

        // Runs for every player every tick, so the cheap held-item check comes first.
        boolean lit = Config.HELD_LIGHT.get() && LightSources.isHoldingLight(player) && player.isAlive() && !player.isSpectator()
                && !SHADER_LIGHT.contains(player.getUUID());
        if (!lit)
        {
            if (!PLAYERS.isEmpty())
                release(player.server, PLAYERS.remove(player.getUUID()));
            return;
        }

        ServerLevel world = player.serverLevel();
        PlayerLight light = PLAYERS.get(player.getUUID());
        if (light == null || light.dimension != world.dimension())
        {
            // New dimension: start over; the old light fades out.
            release(player.server, light);
            light = new PlayerLight(world.dimension());
            PLAYERS.put(player.getUUID(), light);
        }

        BlockPos next = findPosition(world, player, player.getEyePosition(), light.pos);
        if (!Objects.equals(next, light.pos))
        {
            BlockPos old = light.pos;
            light.pos = next;
            if (next != null)
                place(world, next);   // place the new light before the old one fades
            if (old != null)
                fadeOut(player.server, new LightKey(world.dimension(), old), player.server.getTickCount());
        }
    }

    /** Removes lights whose fade time has passed. */
    public static void onServerTick(TickEvent.ServerTickEvent event)
    {
        if (event.phase != TickEvent.Phase.END)
            return;
        MinecraftServer server = event.getServer();
        if (!RECENT_CHUNKS.isEmpty() || !RESYNC.isEmpty())
            tickResync(server);
        if (FADING.isEmpty())
            return;
        long now = server.getTickCount();
        Iterator<Map.Entry<LightKey, Long>> it = FADING.entrySet().iterator();
        while (it.hasNext())
        {
            Map.Entry<LightKey, Long> entry = it.next();
            if (entry.getValue() > now)
                continue;
            it.remove();
            if (!isInUse(entry.getKey()))
                clearBlock(server, entry.getKey());
        }
    }

    /**
     * Returns the light position: head, feet, above the head, then the cells around head and feet, facing
     * direction first. Null if none is free.
     */
    private static BlockPos findPosition(ServerLevel world, ServerPlayer player, Vec3 eye, BlockPos current)
    {
        // Hysteresis: keep the current light while the eyes are still near its block.
        if (current != null && nearCell(current, eye, CELL_HYSTERESIS) && isToolLight(world.getBlockState(current)))
            return current;

        BlockPos head = BlockPos.containing(eye);
        if (isFree(world, head))
            return head;
        BlockPos feet = player.blockPosition();
        if (isFree(world, feet))
            return feet;
        BlockPos above = head.above();
        if (isFree(world, above))
            return above;
        Direction facing = player.getDirection();
        for (BlockPos center : new BlockPos[]{head, feet})
            for (int i = 0; i < 4; i++)
            {
                BlockPos pos = center.relative(around(facing, i));
                if (isFree(world, pos))
                    return pos;
            }

        // Nothing free: keep the current light while it is still close.
        if (current != null && isToolLight(world.getBlockState(current))
                && Math.max(Math.abs(current.getX() - head.getX()),
                            Math.max(Math.abs(current.getY() - head.getY()), Math.abs(current.getZ() - head.getZ()))) <= KEEP_REACH)
            return current;
        return null;
    }

    /** Returns a horizontal direction by index: facing, behind, right, left. */
    private static Direction around(Direction facing, int index)
    {
        return switch (index)
        {
            case 0 -> facing;
            case 1 -> facing.getOpposite();
            case 2 -> facing.getClockWise();
            default -> facing.getCounterClockWise();
        };
    }

    /** Returns whether the eyes are inside {@code cell} grown by {@code margin} on every side. */
    private static boolean nearCell(BlockPos cell, Vec3 eye, double margin)
    {
        return eye.x >= cell.getX() - margin && eye.x < cell.getX() + 1 + margin
                && eye.y >= cell.getY() - margin && eye.y < cell.getY() + 1 + margin
                && eye.z >= cell.getZ() - margin && eye.z < cell.getZ() + 1 + margin;
    }

    /** Returns whether a light can go here: air, a still water source or an existing tool light. */
    private static boolean isFree(ServerLevel world, BlockPos pos)
    {
        BlockState state = world.getBlockState(pos);
        return state.isAir() || isToolLight(state) || (state.is(Blocks.WATER) && state.getFluidState().isSource());
    }

    private static boolean isToolLight(BlockState state)
    {
        return state.is(ModBlocks.TOOL_LIGHT.get());
    }

    private static void place(ServerLevel world, BlockPos pos)
    {
        if (!FADING.isEmpty())
            FADING.remove(new LightKey(world.dimension(), pos)); // reused before it faded out
        BlockState state = world.getBlockState(pos);
        if (isToolLight(state))
        {
            if (state.getValue(ToolLightBlock.LEVEL) != LIGHT_LEVEL)
            {
                world.setBlock(pos, state.setValue(ToolLightBlock.LEVEL, LIGHT_LEVEL), SET_FLAGS);
                noteLightChange(world, pos);
            }
            return;
        }
        boolean inWater = state.is(Blocks.WATER);
        world.setBlock(pos, ModBlocks.TOOL_LIGHT.get().defaultBlockState()
                .setValue(ToolLightBlock.LEVEL, LIGHT_LEVEL)
                .setValue(ToolLightBlock.WATERLOGGED, inWater), SET_FLAGS);
        noteLightChange(world, pos);
    }

    /** Lets the light fade out unless another player still uses it. */
    private static void fadeOut(MinecraftServer server, LightKey key, long now)
    {
        if (server != null && !isInUse(key))
            FADING.put(key, now + FADE_TICKS);
    }

    /**
     * Removes the player's light immediately (logout, death, dimension change). Fading needs more ticks, which
     * a closing singleplayer world doesn't get, so the light would be saved with the world.
     */
    private static void removeNow(MinecraftServer server, PlayerLight light)
    {
        if (light == null || server == null || light.pos == null)
            return;
        LightKey key = new LightKey(light.dimension, light.pos);
        light.pos = null;
        FADING.remove(key);
        if (!isInUse(key))
            clearBlock(server, key);
    }

    /** Lets the player's light fade out. */
    private static void release(MinecraftServer server, PlayerLight light)
    {
        if (light == null || server == null || light.pos == null)
            return;
        BlockPos pos = light.pos;
        light.pos = null; // so isInUse no longer counts it
        fadeOut(server, new LightKey(light.dimension, pos), server.getTickCount());
    }

    private static void clearBlock(MinecraftServer server, LightKey key)
    {
        ServerLevel world = server.getLevel(key.dimension());
        if (world == null || !world.isLoaded(key.pos()))
            return; // unloaded: the block's scheduled tick removes it when the chunk loads
        BlockState state = world.getBlockState(key.pos());
        if (isToolLight(state))
        {
            world.setBlock(key.pos(), ToolLightBlock.emptyState(state), SET_FLAGS);
            noteLightChange(world, key.pos());
        }
    }

    /**
     * Removes tool lights inside the frame a fire was placed in. A Nether portal only forms if the whole inside
     * of the frame is air, and a tool light isn't. The player's light is placed again on their next tick.
     */
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event)
    {
        if (PLAYERS.isEmpty() && FADING.isEmpty())
            return;
        if (!(event.getLevel() instanceof ServerLevel world) || !(event.getPlacedBlock().getBlock() instanceof BaseFireBlock))
            return;
        BlockPos fire = event.getPos();

        // Cheap check first: is any light in one of the two upright planes through the fire?
        boolean alongX = false, alongZ = false;
        for (PlayerLight light : PLAYERS.values())
            if (light.dimension == world.dimension() && light.pos != null && inPortalReach(light.pos, fire))
            {
                alongX |= light.pos.getZ() == fire.getZ();
                alongZ |= light.pos.getX() == fire.getX();
            }
        for (LightKey key : FADING.keySet())
            if (key.dimension() == world.dimension() && inPortalReach(key.pos(), fire))
            {
                alongX |= key.pos().getZ() == fire.getZ();
                alongZ |= key.pos().getX() == fire.getX();
            }
        if (!alongX && !alongZ)
            return;

        Set<BlockPos> inFrame = new HashSet<>();
        if (alongX)
            lightsInFrame(world, fire, Direction.Axis.X, inFrame);
        if (alongZ)
            lightsInFrame(world, fire, Direction.Axis.Z, inFrame);
        if (inFrame.isEmpty())
            return;

        for (PlayerLight light : PLAYERS.values())
            if (light.dimension == world.dimension() && light.pos != null && inFrame.contains(light.pos))
                light.pos = null; // placed again on the player's next tick
        FADING.keySet().removeIf(key -> key.dimension() == world.dimension() && inFrame.contains(key.pos()));
        for (BlockPos pos : inFrame)
        {
            BlockState state = world.getBlockState(pos);
            world.setBlock(pos, ToolLightBlock.emptyState(state), SET_FLAGS);
            noteLightChange(world, pos);
        }
    }

    /** Returns whether {@code pos} is within portal size of the fire on every axis. */
    private static boolean inPortalReach(BlockPos pos, BlockPos fire)
    {
        return Math.abs(pos.getX() - fire.getX()) < PORTAL_SIZE
                && Math.abs(pos.getY() - fire.getY()) < PORTAL_SIZE
                && Math.abs(pos.getZ() - fire.getZ()) < PORTAL_SIZE;
    }

    /**
     * Collects the tool lights inside the frame around {@code fire} for a portal along {@code axis}: the open
     * cells connected to the fire in that plane. Collects nothing if the area is larger than a portal can be.
     */
    private static void lightsInFrame(ServerLevel world, BlockPos fire, Direction.Axis axis, Set<BlockPos> result)
    {
        Direction side = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction[] steps = {Direction.UP, Direction.DOWN, side, side.getOpposite()};
        int fireAlong = fire.get(axis);
        int minAlong = fireAlong, maxAlong = fireAlong, minY = fire.getY(), maxY = fire.getY();

        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        List<BlockPos> lights = new ArrayList<>();
        visited.add(fire);
        queue.add(fire);
        while (!queue.isEmpty())
        {
            BlockPos pos = queue.poll();
            for (Direction step : steps)
            {
                BlockPos next = pos.relative(step);
                if (visited.contains(next))
                    continue;
                BlockState state = world.getBlockState(next);
                boolean light = isToolLight(state);
                if (!light && !state.isAir() && !state.is(BlockTags.FIRE) && !state.is(Blocks.NETHER_PORTAL))
                    continue; // solid: the area ends here
                minAlong = Math.min(minAlong, next.get(axis));
                maxAlong = Math.max(maxAlong, next.get(axis));
                minY = Math.min(minY, next.getY());
                maxY = Math.max(maxY, next.getY());
                if (maxAlong - minAlong >= PORTAL_SIZE || maxY - minY >= PORTAL_SIZE)
                    return; // too big for a portal
                visited.add(next);
                queue.add(next);
                if (light)
                    lights.add(next);
            }
        }
        result.addAll(lights);
    }

    private static boolean isInUse(LightKey key)
    {
        for (PlayerLight light : PLAYERS.values())
            if (light.uses(key))
                return true;
        return false;
    }

    /** Returns whether a light at this position is used or fading; asked by the block's self-check. */
    public static boolean isActiveLight(ServerLevel world, BlockPos pos)
    {
        LightKey key = new LightKey(world.dimension(), pos);
        return FADING.containsKey(key) || isInUse(key);
    }

    /** Records a chunk sent to a player; skipped while held lights are disabled. */
    public static void onChunkSent(ChunkWatchEvent.Watch event)
    {
        if (!Config.HELD_LIGHT.get())
            return;
        RECENT_CHUNKS.computeIfAbsent(event.getPlayer().getUUID(), id -> new Long2LongOpenHashMap())
                .put(event.getPos().toLong(), event.getLevel().getServer().getTickCount());
    }

    /** Forgets a chunk the player no longer tracks. */
    public static void onChunkUnwatch(ChunkWatchEvent.UnWatch event)
    {
        UUID id = event.getPlayer().getUUID();
        long chunk = event.getPos().toLong();
        Long2LongOpenHashMap recent = RECENT_CHUNKS.get(id);
        if (recent != null)
            recent.remove(chunk);
        Long2ObjectOpenHashMap<Resync> pending = RESYNC.get(id);
        if (pending != null)
            pending.remove(chunk);
    }

    /**
     * Schedules a re-send of block light to players who received a chunk reached by this light change within
     * the last {@link #RESYNC_WINDOW} ticks.
     */
    public static void noteLightChange(ServerLevel world, BlockPos pos)
    {
        if (RECENT_CHUNKS.isEmpty())
            return;
        MinecraftServer server = world.getServer();
        long now = server.getTickCount();
        int minX = SectionPos.blockToSectionCoord(pos.getX() - LIGHT_REACH), maxX = SectionPos.blockToSectionCoord(pos.getX() + LIGHT_REACH);
        int minZ = SectionPos.blockToSectionCoord(pos.getZ() - LIGHT_REACH), maxZ = SectionPos.blockToSectionCoord(pos.getZ() + LIGHT_REACH);

        for (Map.Entry<UUID, Long2LongOpenHashMap> entry : RECENT_CHUNKS.entrySet())
        {
            if (!anyRecent(entry.getValue(), minX, maxX, minZ, maxZ, now))
                continue;
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || player.serverLevel() != world)
                continue;

            LevelLightEngine engine = world.getLightEngine();
            int minIndex = Math.max(0, SectionPos.blockToSectionCoord(pos.getY() - LIGHT_REACH) - engine.getMinLightSection());
            int maxIndex = Math.min(engine.getLightSectionCount() - 1,
                    SectionPos.blockToSectionCoord(pos.getY() + LIGHT_REACH) - engine.getMinLightSection());
            if (minIndex > maxIndex)
                continue;
            Long2ObjectOpenHashMap<Resync> pending = RESYNC.computeIfAbsent(entry.getKey(), id -> new Long2ObjectOpenHashMap<>());
            for (int x = minX; x <= maxX; x++)
                for (int z = minZ; z <= maxZ; z++)
                {
                    if (!isSentTo(world, player, x, z))
                        continue;
                    Resync resync = pending.computeIfAbsent(ChunkPos.asLong(x, z), c -> new Resync(world.dimension()));
                    resync.sections.set(minIndex, maxIndex + 1);
                    resync.due = now + RESYNC_DELAY; // later changes push it back, so the last one is included
                }
        }
    }

    /**
     * Returns whether this chunk is sent to the player, like {@code ChunkMap#getPlayers} for one player.
     * That method builds a list of every player on each call.
     */
    private static boolean isSentTo(ServerLevel world, ServerPlayer player, int x, int z)
    {
        SectionPos section = player.getLastSectionPos();
        int viewDistance = Mth.clamp(world.getServer().getPlayerList().getViewDistance(), 2, 32); // as ChunkMap#setViewDistance
        return ChunkMap.isChunkInRange(x, z, section.x(), section.z(), viewDistance);
    }

    private static boolean anyRecent(Long2LongOpenHashMap recent, int minX, int maxX, int minZ, int maxZ, long now)
    {
        for (int x = minX; x <= maxX; x++)
            for (int z = minZ; z <= maxZ; z++)
            {
                long sent = recent.getOrDefault(ChunkPos.asLong(x, z), Long.MIN_VALUE);
                if (sent != Long.MIN_VALUE && now - sent <= RESYNC_WINDOW)
                    return true;
            }
        return false;
    }

    /** Forgets old chunk sends and sends the light updates that are due. */
    private static void tickResync(MinecraftServer server)
    {
        long now = server.getTickCount();
        if (now % 20 == 0)
        {
            RECENT_CHUNKS.values().forEach(recent -> recent.long2LongEntrySet().removeIf(e -> now - e.getLongValue() > RESYNC_WINDOW));
            RECENT_CHUNKS.values().removeIf(Long2LongOpenHashMap::isEmpty);
        }

        Iterator<Map.Entry<UUID, Long2ObjectOpenHashMap<Resync>>> players = RESYNC.entrySet().iterator();
        while (players.hasNext())
        {
            Map.Entry<UUID, Long2ObjectOpenHashMap<Resync>> entry = players.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null)
            {
                players.remove();
                continue;
            }
            var chunks = entry.getValue().long2ObjectEntrySet().iterator();
            while (chunks.hasNext())
            {
                var chunk = chunks.next();
                Resync resync = chunk.getValue();
                if (resync.due > now)
                    continue;
                ChunkPos pos = new ChunkPos(chunk.getLongKey()); // read before remove() invalidates the entry
                chunks.remove();
                ServerLevel world = server.getLevel(resync.dimension);
                if (world == null || player.serverLevel() != world)
                    continue;
                // The light engine catches up every tick and resyncs wait RESYNC_DELAY ticks, so the light is ready.
                if (isSentTo(world, player, pos.x, pos.z))
                    player.connection.send(new ClientboundLightUpdatePacket(pos, world.getLightEngine(), new BitSet(), resync.sections));
            }
            if (entry.getValue().isEmpty())
                players.remove();
        }
    }

    /** Records whether the player's shader pack lights the held tool; applied on the player's next tick. */
    public static void setShaderLight(ServerPlayer player, boolean shaderActive)
    {
        if (shaderActive)
            SHADER_LIGHT.add(player.getUUID());
        else
            SHADER_LIGHT.remove(player.getUUID());
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event)
    {
        SHADER_LIGHT.remove(event.getEntity().getUUID());
        RECENT_CHUNKS.remove(event.getEntity().getUUID());
        RESYNC.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player)
            removeNow(player.server, PLAYERS.remove(player.getUUID()));
    }

    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
            removeNow(player.server, PLAYERS.remove(player.getUUID()));
    }

    public static void onDeath(LivingDeathEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
            removeNow(player.server, PLAYERS.remove(player.getUUID()));
    }

    /** Forgets all state once the server has stopped; the static maps outlive a singleplayer world. */
    public static void onServerStopped(ServerStoppedEvent event)
    {
        PLAYERS.clear();
        FADING.clear();
        SHADER_LIGHT.clear();
        RECENT_CHUNKS.clear();
        RESYNC.clear();
    }

    /** Removes every light before the world saves. */
    public static void onServerStopping(ServerStoppingEvent event)
    {
        MinecraftServer server = event.getServer();
        List<LightKey> all = new ArrayList<>(FADING.keySet());
        for (PlayerLight light : PLAYERS.values())
            if (light.pos != null)
                all.add(new LightKey(light.dimension, light.pos));
        PLAYERS.clear();
        SHADER_LIGHT.clear();
        FADING.clear();
        for (LightKey key : all)
            clearBlock(server, key);
    }
}
