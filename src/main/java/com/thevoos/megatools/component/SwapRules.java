package com.thevoos.megatools.component;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Custom swap rules of one tool. Each rule pre-selects a stored tool for a block: by the block itself
 * ({@link Mode#ITEM}), one of its tags ({@link Mode#TAG}) or its mod ({@link Mode#MOD}). Every stored tool
 * has a whitelist and a blacklist; when both match a block, the more exact filter wins, and the whitelist
 * wins at the same level.
 *
 * <p>Items are stored as ids so rules for removed mods still load. Instances are immutable, and the order
 * of a list matches the order of its filter slots.
 */
public record SwapRules(List<Rule> rules)
{
    /** Filter slots per stored tool and list. */
    public static final int MAX_PER_TOOL = 18;
    /** Maximum number of rules on one tool. */
    public static final int MAX_TOTAL = 1024;

    /** Maximum number of entries in the applied default rules list. */
    public static final int MAX_APPLIED = 2048;

    public static final SwapRules EMPTY = new SwapRules(List.of());

    /** What a filter matches, ordered from most to least exact. */
    public enum Mode
    {
        /** The target block only. */
        ITEM("item"),
        /** Every block with the rule's block tag. */
        TAG("tag"),
        /** Every block from the target's mod. */
        MOD("mod");

        private static final Mode[] VALUES = values();
        private final String name;

        Mode(String name)
        {
            this.name = name;
        }

        /** Returns the mode with this name, or ITEM for unknown names. */
        static Mode byName(String name)
        {
            for (Mode mode : VALUES)
                if (mode.name.equals(name))
                    return mode;
            return ITEM;
        }

        static Mode byId(int id)
        {
            return id >= 0 && id < VALUES.length ? VALUES[id] : ITEM;
        }

        static final Codec<Mode> CODEC = Codec.STRING.xmap(Mode::byName, mode -> mode.name);
    }

    /** Cached block tag keys of tag rules. */
    private static final Map<ResourceLocation, TagKey<Block>> BLOCK_TAGS = new ConcurrentHashMap<>();

    private static TagKey<Block> blockTag(ResourceLocation id)
    {
        if (BLOCK_TAGS.size() > 512)
            BLOCK_TAGS.clear();
        return BLOCK_TAGS.computeIfAbsent(id, tagId -> TagKey.create(Registries.BLOCK, tagId));
    }

    /**
     * @param tag       the block tag of a TAG rule; empty for other modes
     * @param blacklist true for a blacklist filter, false for a whitelist filter
     */
    public record Rule(ResourceLocation tool, ResourceLocation target, Mode mode, Optional<ResourceLocation> tag, boolean blacklist)
    {
        /** {@code blacklist} is omitted for whitelist rules. */
        public static final Codec<Rule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("tool").forGetter(Rule::tool),
                ResourceLocation.CODEC.fieldOf("target").forGetter(Rule::target),
                Mode.CODEC.optionalFieldOf("mode", Mode.ITEM).forGetter(Rule::mode),
                ResourceLocation.CODEC.optionalFieldOf("tag").forGetter(Rule::tag),
                Codec.BOOL.optionalFieldOf("blacklist", false).forGetter(Rule::blacklist)
        ).apply(instance, Rule::new));

        /** Only TAG rules have a tag; a TAG rule without one becomes an ITEM rule. */
        public Rule
        {
            if (mode == Mode.TAG && tag.isEmpty())
                mode = Mode.ITEM;
            else if (mode != Mode.TAG && tag.isPresent())
                tag = Optional.empty();
        }

        /** Creates a whitelist rule. */
        public Rule(ResourceLocation tool, ResourceLocation target, Mode mode, Optional<ResourceLocation> tag)
        {
            this(tool, target, mode, tag, false);
        }

        /** Creates a whitelist rule for the target block. */
        public Rule(ResourceLocation tool, ResourceLocation target)
        {
            this(tool, target, Mode.ITEM, Optional.empty());
        }

        /** Creates a rule for the target block in the given list. */
        public Rule(ResourceLocation tool, ResourceLocation target, boolean blacklist)
        {
            this(tool, target, Mode.ITEM, Optional.empty(), blacklist);
        }

        /** Returns this rule with another mode and tag. */
        public Rule withMode(Mode mode, Optional<ResourceLocation> tag)
        {
            return new Rule(tool, target, mode, tag, blacklist);
        }

        /**
         * @param block       the targeted block
         * @param blockId     its registry id
         * @param blockItemId the id of its item, or minecraft:air
         * @param pickedId    the id of the pick-block item at the targeted spot, which for multipart blocks is the part
         */
        public boolean matches(Block block, ResourceLocation blockId, ResourceLocation blockItemId, ResourceLocation pickedId)
        {
            return switch (mode)
            {
                case ITEM -> target.equals(blockItemId) || target.equals(blockId) || target.equals(pickedId);
                case TAG -> block.builtInRegistryHolder().is(blockTag(tag.orElseThrow()));
                case MOD -> target.getNamespace().equals(blockId.getNamespace());
            };
        }
    }

    /** Disk codec; decoded lists are sanitized. */
    public static final Codec<SwapRules> CODEC = Rule.CODEC.listOf().xmap(list -> new SwapRules(list).sanitized(), SwapRules::rules);

    /** Codec for the applied default rules list, which is stored as is. */
    public static final Codec<SwapRules> APPLIED_CODEC = Rule.CODEC.listOf().xmap(SwapRules::new, SwapRules::rules);

    /** Writes the network format; the server sanitizes what it receives. */
    public void write(FriendlyByteBuf buf)
    {
        buf.writeVarInt(rules.size());
        for (Rule rule : rules)
        {
            buf.writeResourceLocation(rule.tool());
            buf.writeResourceLocation(rule.target());
            buf.writeVarInt(rule.mode().ordinal());
            buf.writeOptional(rule.tag(), FriendlyByteBuf::writeResourceLocation);
            buf.writeBoolean(rule.blacklist());
        }
    }

    public static SwapRules read(FriendlyByteBuf buf, int max)
    {
        int size = buf.readVarInt();
        if (size < 0 || size > max)
            throw new io.netty.handler.codec.DecoderException("Too many swap rules: " + size + " (max " + max + ")");
        List<Rule> rules = new ArrayList<>(size);
        for (int i = 0; i < size; i++)
            rules.add(new Rule(buf.readResourceLocation(), buf.readResourceLocation(), Mode.byId(buf.readVarInt()),
                    buf.readOptional(FriendlyByteBuf::readResourceLocation), buf.readBoolean()));
        return new SwapRules(rules);
    }

    public SwapRules
    {
        rules = List.copyOf(rules);
    }

    public boolean isEmpty()
    {
        return rules.isEmpty();
    }

    /** Returns the whitelist or blacklist rules of one stored tool, in filter slot order. */
    public List<Rule> forTool(ResourceLocation tool, boolean blacklist)
    {
        List<Rule> result = new ArrayList<>();
        for (Rule rule : rules)
            if (rule.tool().equals(tool) && rule.blacklist() == blacklist)
                result.add(rule);
        return result;
    }

    /** Returns every tool that has at least one rule, in first-rule order. */
    public Set<ResourceLocation> tools()
    {
        Set<ResourceLocation> result = new LinkedHashSet<>();
        for (Rule rule : rules)
            result.add(rule.tool());
        return result;
    }

    /**
     * Puts {@code target} into filter slot {@code index} of a tool's list, replacing the filter there (a MOD
     * filter keeps its mode) or appending a new one. Does nothing if the list already has that target or is full.
     */
    public SwapRules withTarget(ResourceLocation tool, boolean blacklist, int index, ResourceLocation target)
    {
        List<Rule> mine = forTool(tool, blacklist);
        for (Rule rule : mine)
            if (rule.target().equals(target))
                return this;

        List<Rule> changed = new ArrayList<>(rules);
        if (index >= 0 && index < mine.size())
            changed.set(globalIndex(tool, blacklist, index), mine.get(index).mode() == Mode.MOD
                    ? new Rule(tool, target, Mode.MOD, Optional.empty(), blacklist)
                    : new Rule(tool, target, blacklist)); // the tag belonged to the old target
        else if (mine.size() < MAX_PER_TOOL && rules.size() < MAX_TOTAL)
            changed.add(new Rule(tool, target, blacklist));
        else
            return this;
        return new SwapRules(changed);
    }

    /**
     * Advances filter {@code index} to its next mode: ITEM, then TAG, then MOD.
     *
     * @param blockTags the block tags of the filter's target; TAG is skipped if empty
     */
    public SwapRules cycleMode(ResourceLocation tool, boolean blacklist, int index, List<ResourceLocation> blockTags)
    {
        int global = globalIndex(tool, blacklist, index);
        if (global < 0)
            return this;
        Rule old = rules.get(global);
        Rule next = switch (old.mode())
        {
            case ITEM -> blockTags.isEmpty()
                    ? old.withMode(Mode.MOD, Optional.empty())
                    : old.withMode(Mode.TAG, Optional.of(blockTags.get(0)));
            case TAG -> old.withMode(Mode.MOD, Optional.empty());
            case MOD -> old.withMode(Mode.ITEM, Optional.empty());
        };
        List<Rule> changed = new ArrayList<>(rules);
        changed.set(global, next);
        return new SwapRules(changed);
    }

    /** Makes filter {@code index} a TAG filter for {@code tag}. */
    public SwapRules withTag(ResourceLocation tool, boolean blacklist, int index, ResourceLocation tag)
    {
        int global = globalIndex(tool, blacklist, index);
        if (global < 0)
            return this;
        Rule old = rules.get(global);
        Rule next = old.withMode(Mode.TAG, Optional.of(tag));
        if (next.equals(old))
            return this;
        List<Rule> changed = new ArrayList<>(rules);
        changed.set(global, next);
        return new SwapRules(changed);
    }

    /** Removes filter {@code index}; later filters in that list move up. */
    public SwapRules without(ResourceLocation tool, boolean blacklist, int index)
    {
        int global = globalIndex(tool, blacklist, index);
        if (global < 0)
            return this;
        List<Rule> changed = new ArrayList<>(rules);
        changed.remove(global);
        return new SwapRules(changed);
    }

    /** Returns these rules followed by {@code extra}, skipping rules whose list already has the target or is full. */
    public SwapRules withAll(SwapRules extra)
    {
        if (extra.isEmpty())
            return this;
        List<Rule> all = new ArrayList<>(rules);
        all.addAll(extra.rules());
        return new SwapRules(all).sanitized();
    }

    /**
     * Returns a copy within every limit: no duplicate targets in a list, at most {@link #MAX_PER_TOOL} per list
     * and {@link #MAX_TOTAL} in total.
     */
    public SwapRules sanitized()
    {
        List<Rule> clean = new ArrayList<>();
        Set<Rule> seen = new HashSet<>();
        Map<ListKey, Integer> perList = new HashMap<>();
        for (Rule rule : rules)
        {
            if (clean.size() >= MAX_TOTAL)
                break;
            if (!seen.add(new Rule(rule.tool(), rule.target(), rule.blacklist())))
                continue;
            if (perList.merge(new ListKey(rule.tool(), rule.blacklist()), 1, Integer::sum) > MAX_PER_TOOL)
                continue;
            clean.add(rule);
        }
        return clean.size() == rules.size() ? this : new SwapRules(clean);
    }

    /** Identifies one filter list: the whitelist or blacklist of a stored tool. */
    private record ListKey(ResourceLocation tool, boolean blacklist) {}

    /** Returns the index in {@link #rules} of the {@code index}-th rule of a tool's list, or -1. */
    private int globalIndex(ResourceLocation tool, boolean blacklist, int index)
    {
        if (index < 0)
            return -1;
        int seen = 0;
        for (int i = 0; i < rules.size(); i++)
            if (rules.get(i).tool().equals(tool) && rules.get(i).blacklist() == blacklist && seen++ == index)
                return i;
        return -1;
    }
}
