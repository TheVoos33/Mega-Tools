package com.thevoos.megatools.client;

import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapOrigin;
import com.thevoos.megatools.component.SwapRules;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.thevoos.megatools.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Client side of auto-swap pre-selection. The storage is only searched when the target or the held tool,
 * its storage or its rules change.
 *
 * <p>Candidates, in order:
 * <ol>
 *   <li>Stored tools named by the tool's swap rules for the block: exact block (including the part under
 *       the crosshair, see {@link #pickedItem}), then tag, then mod rules. A blacklist rule excludes its tool
 *       unless a whitelist rule at the same or a more exact level names it.</li>
 *   <li>Stored tools from the mod of something attached to the block (see {@code BlockAttachments}), then
 *       from the block's own mod or aliased to it (see {@code ToolAliases}). Vanilla blocks are skipped
 *       here.</li>
 * </ol>
 * The first candidate is selected; Shift + scroll cycles through them.
 */
public final class AutoSwapClient
{
    private static final List<Integer> candidateSlots = new ArrayList<>();
    private static final List<ItemStack> candidates = new ArrayList<>();
    private static int selected = 0;
    /** Stored tool ids a blacklist rule excludes for the current block. */
    private static final Set<ResourceLocation> blocked = new HashSet<>();

    private static Block lastBlock = null;              // null when not looking at a block
    private static int lastHotbarSlot = -1;
    private static ItemStack lastHeld = ItemStack.EMPTY;
    private static ItemContainerContents lastStorage = null;
    private static SwapRules lastRules = SwapRules.EMPTY;
    private static List<String> lastAttached = List.of(); // mod ids attached to the targeted block
    private static Item lastPicked = Items.AIR;           // what pick block gives for the targeted spot

    /** Ticks after which attachments and the picked part are looked up again. */
    private static final int LOOK_REFRESH = 10;
    private static BlockPos lookPos = null;               // null when nothing was looked up
    private static Direction lookFace = null;
    private static int lookCell = -1;                     // 1/16 cell of the block the crosshair is in
    private static BlockState lookState = null;
    private static boolean lookWantsPick = false;
    private static int lookAge = 0;
    private static List<String> lookAttached = List.of();
    private static Item lookPicked = Items.AIR;

    /** Ticks the swap-back icon stays after the held tool lost its data, until the server has put it back. */
    private static final int CARRIED_GRACE = 10;
    private static ItemStack carriedTool = ItemStack.EMPTY; // tool carried by the last held swapped-out tool
    private static Item carrier = Items.AIR;                // that swapped-out tool
    private static int carrierSlot = -1;                    // its hotbar slot
    private static int carriedAge = 0;                      // ticks since its data was last seen

    private AutoSwapClient() {}

    /** Updates the pre-selection; called every client tick. */
    public static void update(Minecraft mc)
    {
        if (mc.player == null || mc.level == null)
        {
            clear();
            return;
        }

        ItemStack held = mc.player.getMainHandItem();
        int hotbarSlot = mc.player.getInventory().selected;
        rememberCarriedTool(held, hotbarSlot);
        ItemContainerContents storage = ModDataComponents.TOOL_STORAGE.get(held);
        SwapRules rules = ToolData.getSwapRules(held);
        BlockHitResult hit = targetedBlock(mc);
        Block block = hit == null ? null : mc.level.getBlockState(hit.getBlockPos()).getBlock();
        // Only tools with storage can swap, so only they pay for a closer look at the target.
        boolean canSwap = hit != null && held.getItem() instanceof MultiToolItem multiTool && multiTool.getTier().hasAutoSwap();
        if (canSwap)
            lookAtTarget(mc, hit, !rules.isEmpty()); // only rules use the picked part
        else
            forgetLook();
        List<String> attached = canSwap ? lookAttached : List.of();
        Item picked = canSwap ? lookPicked : Items.AIR;

        boolean changed = block != lastBlock
                || hotbarSlot != lastHotbarSlot
                || held.getItem() != lastHeld.getItem()
                || !Objects.equals(storage, lastStorage)
                || !rules.equals(lastRules)
                || !attached.equals(lastAttached)
                || picked != lastPicked;
        if (!changed)
        {
            // Same contents, possibly a new object: keep the newest so later ticks hit equals()' identity check.
            lastStorage = storage;
            lastRules = rules;
            return;
        }

        lastBlock = block;
        lastHotbarSlot = hotbarSlot;
        lastHeld = held;
        lastStorage = storage;
        lastRules = rules;
        lastAttached = attached;
        lastPicked = picked;
        // The Swap Rules screen sends its own complete rule lists.
        if (!(mc.screen instanceof SwapRulesScreen))
            DefaultSwapRules.offer(held, storage);
        rescan(held, block, attached, picked);
    }

    /**
     * Looks up the target's attachments and picked part, which call into other mods, only when the crosshair
     * moved to another 1/16 cell, face or block state, or after {@link #LOOK_REFRESH} ticks.
     */
    private static void lookAtTarget(Minecraft mc, BlockHitResult hit, boolean wantsPick)
    {
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        int cell = cell(hit.getLocation(), pos);
        if (pos.equals(lookPos) && hit.getDirection() == lookFace && cell == lookCell && state == lookState
                && wantsPick == lookWantsPick && ++lookAge < LOOK_REFRESH)
            return;
        lookPos = pos.immutable();
        lookFace = hit.getDirection();
        lookCell = cell;
        lookState = state;
        lookWantsPick = wantsPick;
        lookAge = 0;
        lookAttached = BlockAttachments.modsAt(mc.level, mc.player, hit);
        lookPicked = wantsPick ? pickedItem(mc, hit) : Items.AIR;
    }

    private static void forgetLook()
    {
        lookPos = null;
        lookFace = null;
        lookState = null;
        lookAttached = List.of();
        lookPicked = Items.AIR;
    }

    /** Returns the index of the 1/16 cell of the block at {@code pos} that contains the point. */
    private static int cell(Vec3 point, BlockPos pos)
    {
        int x = Mth.clamp(Mth.floor((point.x - pos.getX()) * 16), 0, 16);
        int y = Mth.clamp(Mth.floor((point.y - pos.getY()) * 16), 0, 16);
        int z = Mth.clamp(Mth.floor((point.z - pos.getZ()) * 16), 0, 16);
        return (x * 17 + y) * 17 + z;
    }

    /** Returns the targeted block hit, or null. */
    private static BlockHitResult targetedBlock(Minecraft mc)
    {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        return mc.level.getBlockState(hit.getBlockPos()).isAir() ? null : hit;
    }

    /**
     * Returns the item pick block gives for the targeted spot, or air. Blocks made of parts return the part
     * under the crosshair, so a rule can name e.g. a P2P tunnel.
     */
    private static Item pickedItem(Minecraft mc, BlockHitResult hit)
    {
        try
        {
            BlockPos pos = hit.getBlockPos();
            return mc.level.getBlockState(pos).getCloneItemStack(hit, mc.level, pos, mc.player).getItem();
        }
        catch (RuntimeException e)
        {
            return Items.AIR; // another mod's block failed: treat it as a block without parts
        }
    }

    private static void rescan(ItemStack held, Block block, List<String> attached, Item picked)
    {
        candidateSlots.clear();
        candidates.clear();
        blocked.clear();
        selected = 0;

        if (block == null || !(held.getItem() instanceof MultiToolItem multiTool) || !multiTool.getTier().hasAutoSwap())
            return;

        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(block);
        String blockMod = blockId.getNamespace();
        NonNullList<ItemStack> storage = ToolData.getStorage(held, multiTool.getTier().storageSlots());

        addRuleMatches(ToolData.getSwapRules(held), storage, block, blockId, BuiltInRegistries.ITEM.getKey(picked));

        // Attached mods first, then the block's own mod.
        for (String mod : attached)
            addModMatches(storage, mod);
        // Vanilla blocks only get candidates from rules and attachments.
        if (!ResourceLocation.DEFAULT_NAMESPACE.equals(blockMod))
            addModMatches(storage, blockMod);
    }

    /** Adds stored tools from this mod or aliased to it, in storage order, unless blacklisted. */
    private static void addModMatches(NonNullList<ItemStack> storage, String mod)
    {
        for (int i = 0; i < storage.size(); i++)
        {
            ItemStack stored = storage.get(i);
            if (stored.isEmpty() || candidateSlots.contains(i))
                continue;
            ResourceLocation toolId = BuiltInRegistries.ITEM.getKey(stored.getItem());
            if (blocked.contains(toolId))
                continue;
            if (mod.equals(toolId.getNamespace()) || ToolAliases.matches(toolId, mod))
                addCandidate(i, stored);
        }
    }

    /**
     * Adds stored tools these rules name for the block: exact block, then tag, then mod rules. At each level
     * whitelist rules are applied before blacklist rules, so a whitelist wins at the same level and a tool
     * decided at a more exact level stays decided.
     */
    private static void addRuleMatches(SwapRules rules, NonNullList<ItemStack> storage, Block block,
                                       ResourceLocation blockId, ResourceLocation pickedId)
    {
        if (rules.isEmpty())
            return;
        ResourceLocation blockItemId = BuiltInRegistries.ITEM.getKey(block.asItem());
        for (SwapRules.Mode mode : SwapRules.Mode.values())
        {
            for (SwapRules.Rule rule : rules.rules())
                if (!rule.blacklist() && rule.mode() == mode && !blocked.contains(rule.tool())
                        && rule.matches(block, blockId, blockItemId, pickedId))
                    addStoredTool(storage, rule.tool());
            for (SwapRules.Rule rule : rules.rules())
                if (rule.blacklist() && rule.mode() == mode && rule.matches(block, blockId, blockItemId, pickedId))
                    blocked.add(rule.tool()); // no effect on an existing candidate
        }
    }

    /** Adds every stored tool with this item id that isn't a candidate yet. */
    private static void addStoredTool(NonNullList<ItemStack> storage, ResourceLocation toolId)
    {
        for (int i = 0; i < storage.size(); i++)
        {
            ItemStack stored = storage.get(i);
            if (!stored.isEmpty() && !candidateSlots.contains(i)
                    && BuiltInRegistries.ITEM.getKey(stored.getItem()).equals(toolId))
                addCandidate(i, stored);
        }
    }

    private static void addCandidate(int slot, ItemStack stored)
    {
        candidateSlots.add(slot);
        candidates.add(stored);
    }

    /** Moves the selection. Returns whether it moved, in which case the scroll should be consumed. */
    public static boolean cycle(int direction)
    {
        if (candidates.size() < 2)
            return false;
        selected = Math.floorMod(selected + direction, candidates.size());
        return true;
    }

    /** Returns the storage slot of the selected candidate, or -1. */
    public static int getPreselectedSlot()
    {
        return candidateSlots.isEmpty() ? -1 : candidateSlots.get(selected);
    }

    public static List<ItemStack> getCandidates()
    {
        return Collections.unmodifiableList(candidates);
    }

    public static int getSelectedIndex()
    {
        return selected;
    }

    /**
     * Remembers the tool carried by the held tool. Some tools clear all of their NBT when used; the server puts the
     * carried tool back ({@code SwapOriginGuard}), and until then the icon would flicker.
     */
    private static void rememberCarriedTool(ItemStack held, int hotbarSlot)
    {
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(held);
        if (origin != null)
        {
            carriedTool = origin.tool();
            carrier = held.getItem();
            carrierSlot = hotbarSlot;
            carriedAge = 0;
        }
        else if (!isCarrier(held, hotbarSlot) || ++carriedAge > CARRIED_GRACE)
            forgetCarriedTool();
    }

    private static void forgetCarriedTool()
    {
        carriedTool = ItemStack.EMPTY;
        carrier = Items.AIR;
        carrierSlot = -1;
        carriedAge = 0;
    }

    /** Returns whether this is still the remembered swapped-out tool, in the same slot. */
    private static boolean isCarrier(ItemStack held, int hotbarSlot)
    {
        return !carriedTool.isEmpty() && hotbarSlot == carrierSlot && held.is(carrier);
    }

    /** Returns the tool a held swapped-out tool swaps back to, or EMPTY. */
    public static ItemStack getSwapBackIcon(Player player)
    {
        SwapOrigin origin = ModDataComponents.SWAP_ORIGIN.get(player.getMainHandItem());
        if (origin != null)
            return origin.tool();
        return isCarrier(player.getMainHandItem(), player.getInventory().selected) ? carriedTool : ItemStack.EMPTY;
    }

    public static void clear()
    {
        candidateSlots.clear();
        candidates.clear();
        blocked.clear();
        selected = 0;
        lastBlock = null;
        lastHotbarSlot = -1;
        lastHeld = ItemStack.EMPTY;
        lastStorage = null;
        lastRules = SwapRules.EMPTY;
        lastAttached = List.of();
        lastPicked = Items.AIR;
        forgetLook();
        forgetCarriedTool();
    }
}
