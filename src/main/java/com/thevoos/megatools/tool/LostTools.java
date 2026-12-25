package com.thevoos.megatools.tool;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.component.SwapOrigin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The world's list of carried tools that were lost with their swapped-out tool, and the ids of those that players
 * recovered. A recovered id is void for good: if its swapped-out tool turns up again, it no longer gives back a
 * tool, so recovering can't duplicate one.
 */
public final class LostTools extends SavedData
{
    /** Most lost tools kept per player; the oldest is forgotten first. */
    public static final int MAX_PER_PLAYER = 20;

    private static final String FILE = MegaTools.MODID + "_lost_tools";
    private static final String LOST = "lost";
    private static final String RECOVERED = "recovered";
    private static final String OWNER = "owner";
    private static final String ORIGIN = "origin";

    /** Lost tools by swap id, oldest first. */
    private final Map<UUID, Lost> lost = new LinkedHashMap<>();
    private final Set<UUID> recovered = new HashSet<>();

    /**
     * A lost carried tool.
     *
     * @param owner  the player who had it last
     * @param origin the carried tool, with its swap id
     */
    public record Lost(UUID owner, SwapOrigin origin) {}

    private LostTools() {}

    /**
     * Returns the list of a world.
     *
     * @param server the running server
     * @return the list, saved with the Overworld
     */
    public static LostTools get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(LostTools::load, LostTools::new, FILE);
    }

    /**
     * Returns whether the tool with this swap id was already recovered.
     *
     * @param id the swap id
     * @return whether its swapped-out tool must not give back a tool
     */
    public boolean isRecovered(UUID id)
    {
        return recovered.contains(id);
    }

    /**
     * Returns a player's lost tools.
     *
     * @param owner the player's id
     * @return a new list, oldest first
     */
    public List<Lost> of(UUID owner)
    {
        return lost.values().stream().filter(entry -> entry.owner().equals(owner)).toList();
    }

    /**
     * Adds a lost tool, unless it was already recovered.
     *
     * @param owner  the player who had it last
     * @param origin the carried tool, with a swap id
     */
    public void add(UUID owner, SwapOrigin origin)
    {
        if (isRecovered(origin.id()))
            return;
        List<Lost> owned = of(owner);
        if (owned.size() >= MAX_PER_PLAYER)
            lost.remove(owned.get(0).origin().id());
        lost.put(origin.id(), new Lost(owner, origin));
        setDirty();
    }

    /**
     * Forgets a lost tool because its swapped-out tool turned up.
     *
     * @param id the swap id
     */
    public void found(UUID id)
    {
        if (lost.remove(id) != null)
            setDirty();
    }

    /**
     * Removes a lost tool from the list and voids its swap id. The caller gives the tool to the player.
     *
     * @param id the swap id
     */
    public void recover(UUID id)
    {
        lost.remove(id);
        recovered.add(id);
        setDirty();
    }

    private static LostTools load(CompoundTag tag)
    {
        LostTools tools = new LostTools();
        for (Tag id : tag.getList(RECOVERED, Tag.TAG_INT_ARRAY))
            tools.recovered.add(NbtUtils.loadUUID(id));
        for (Tag element : tag.getList(LOST, Tag.TAG_COMPOUND))
        {
            CompoundTag entry = (CompoundTag) element;
            SwapOrigin.CODEC.parse(NbtOps.INSTANCE, entry.get(ORIGIN))
                    .resultOrPartial(error -> MegaTools.LOGGER.warn("Ignoring an unreadable lost tool: {}", error))
                    .filter(origin -> origin.id() != null)
                    .ifPresent(origin -> tools.lost.put(origin.id(), new Lost(entry.getUUID(OWNER), origin)));
        }
        return tools;
    }

    @Override
    public CompoundTag save(CompoundTag tag)
    {
        ListTag recoveredTags = new ListTag();
        recovered.forEach(id -> recoveredTags.add(NbtUtils.createUUID(id)));
        tag.put(RECOVERED, recoveredTags);

        ListTag lostTags = new ListTag();
        for (Lost entry : lost.values())
            SwapOrigin.CODEC.encodeStart(NbtOps.INSTANCE, entry.origin())
                    .resultOrPartial(error -> MegaTools.LOGGER.error("Can't save a lost tool: {}", error))
                    .ifPresent(origin ->
                    {
                        CompoundTag lostTag = new CompoundTag();
                        lostTag.putUUID(OWNER, entry.owner());
                        lostTag.put(ORIGIN, origin);
                        lostTags.add(lostTag);
                    });
        tag.put(LOST, lostTags);
        return tag;
    }
}
