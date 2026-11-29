package com.thevoos.megatools.client;

import com.thevoos.megatools.MegaTools;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.SwapRules;
import com.thevoos.megatools.menu.SwapRulesMenu;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.network.ApplyDefaultRulesPayload;
import com.thevoos.megatools.network.OpenToolGuiPayload;
import com.thevoos.megatools.network.SetSwapRulesPayload;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Swap Rules screen, opened from the tool menu. The top lists the stored tools; a tool that has rules but
 * isn't stored is shown faded. Below are the 2 x 9 filter slots of the selected tool's whitelist or
 * blacklist.
 *
 * <p>A filter is set by clicking a slot with an item, Shift-clicking an inventory item or dragging from
 * JEI or EMI; nothing is used up. Clicking a filter cycles its mode (block, tag "#", mod "@"), scrolling picks
 * another tag and right-clicking removes it. Copy and Paste move all rules between tools, and Save the file
 * writes them to {@code megatools-saved-rules.json}.
 *
 * <p>Every change is sent to the server as the complete rule list; the screen shows its own copy until
 * the server syncs back.
 */
public class SwapRulesScreen extends AbstractContainerScreen<SwapRulesMenu>
{
    private static final int LABEL_COLOR = 0x404040;
    private static final int HINT_COLOR = 0x707070;
    private static final int GOLD = 0xFFE8B923;
    private static final int MOD_BLUE = 0xFF2F7BE0;
    private static final int TAG_PURPLE = 0xFFA24BD6;
    /** Number of tags listed at once in a tag filter's tooltip. */
    private static final int TAG_LINES = 9;
    private static final int HOVER = 0x80FFFFFF;
    private static final int DROP_TARGET = 0x8822BB33;
    /** Tint behind the filter slots while the blacklist is shown. */
    private static final int BLACKLIST_TINT = 0x50FF2020;
    private static final int STATUS_TICKS = 40;

    /** Copied rules; static so they outlive the screen. */
    private static Clipboard clipboard;

    /** @param appliedDefaults the default rules the copied tool had received */
    private record Clipboard(SwapRules rules, SwapRules appliedDefaults) {}

    /** One cell of the stored-tool selector. */
    private record Entry(ResourceLocation id, ItemStack icon, boolean stored) {}

    private final List<Entry> entries = new ArrayList<>();
    private final Map<ResourceLocation, ItemStack> icons = new HashMap<>();
    private final Map<ResourceLocation, List<ResourceLocation>> blockTags = new HashMap<>();
    private ResourceLocation selectedTool;
    /** Whether the filter slots show the blacklist instead of the whitelist. */
    private boolean blacklist;
    /** The synced rules plus changes the server hasn't confirmed yet. */
    private SwapRules rules = SwapRules.EMPTY;
    private SwapRules lastSynced;
    // Lookups used while drawing, rebuilt when the rules or the selection change.
    private SwapRules cachedRules;
    private ResourceLocation cachedTool;
    private boolean cachedBlacklist;
    private List<SwapRules.Rule> selectedRules = List.of();
    /** Filters per stored tool in the shown list. */
    private final Map<ResourceLocation, Integer> filterCounts = new HashMap<>();
    private Button pasteButton;
    private Button listButton;
    private Component status;
    private int statusTicks;

    public SwapRulesScreen(SwapRulesMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = SwapRulesMenu.WIDTH;
        this.imageHeight = menu.height();
    }

    @Override
    protected void init()
    {
        super.init(); // computes leftPos and topPos

        addRenderableWidget(Button.builder(Component.literal("<"),
                        b -> PacketDistributor.sendToServer(OpenToolGuiPayload.INSTANCE)) // the server reopens the tool menu
                .bounds(leftPos + 7, topPos + 4, 12, 12)
                .tooltip(Tooltip.create(Component.translatable("gui.megatools.swap_rules.back")))
                .build());

        Component paste = Component.translatable("gui.megatools.swap_rules.paste");
        int pasteW = font.width(paste) + 8;
        int pasteX = leftPos + imageWidth - 7 - pasteW;
        pasteButton = addRenderableWidget(Button.builder(paste, b -> paste())
                .bounds(pasteX, topPos + 4, pasteW, 12)
                .build());

        Component copy = Component.translatable("gui.megatools.swap_rules.copy");
        int copyW = font.width(copy) + 8;
        addRenderableWidget(Button.builder(copy, b -> copy())
                .bounds(pasteX - 2 - copyW, topPos + 4, copyW, 12)
                .tooltip(Tooltip.create(Component.translatable("gui.megatools.swap_rules.copy.desc")))
                .build());

        int listW = Math.max(font.width(Component.translatable("gui.megatools.swap_rules.whitelist")),
                font.width(Component.translatable("gui.megatools.swap_rules.blacklist"))) + 8;
        int gridRight = leftPos + SwapRulesMenu.LEFT - 1 + SwapRulesMenu.COLUMNS * 18;
        listButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleList())
                .bounds(gridRight - listW, topPos + menu.filterLabelY() - 2, listW, 12)
                .build());

        Component save = Component.translatable("gui.megatools.swap_rules.save");
        int saveW = font.width(save) + 8;
        addRenderableWidget(Button.builder(save, b -> saveFile())
                .bounds(gridRight - saveW, topPos + menu.invLabelY() - 2, saveW, 12)
                .tooltip(Tooltip.create(Component.translatable("gui.megatools.swap_rules.save.desc",
                        DefaultSwapRules.SAVED_FILE_NAME, DefaultSwapRules.FILE_NAME)))
                .build());

        refreshPasteButton();
        refreshListButton();
        refresh();
    }

    /** Writes this tool's rules to {@code megatools-saved-rules.json} and posts a chat link to the file. */
    private void saveFile()
    {
        try
        {
            Path path = DefaultSwapRules.save(rules);
            showStatus("gui.megatools.swap_rules.saved");
            Component link = Component.literal(path.getFileName().toString()).withStyle(style -> style
                    .withUnderlined(true).withColor(ChatFormatting.GREEN)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, path.toAbsolutePath().toString())));
            minecraft.player.displayClientMessage(Component.translatable("message.megatools.rules_saved",
                    rules.rules().size(), link, DefaultSwapRules.FILE_NAME), false);
        }
        catch (Exception e)
        {
            MegaTools.LOGGER.error("Could not save the custom rules to {}", DefaultSwapRules.SAVED_FILE_NAME, e);
            showStatus("gui.megatools.swap_rules.save_failed");
        }
    }

    private void toggleList()
    {
        blacklist = !blacklist;
        refreshListButton();
    }

    private void refreshListButton()
    {
        listButton.setMessage(blacklist
                ? Component.translatable("gui.megatools.swap_rules.blacklist").withStyle(ChatFormatting.RED)
                : Component.translatable("gui.megatools.swap_rules.whitelist"));
        listButton.setTooltip(Tooltip.create(Component.translatable(blacklist
                ? "gui.megatools.swap_rules.blacklist.desc" : "gui.megatools.swap_rules.whitelist.desc")));
    }

    private void refreshPasteButton()
    {
        pasteButton.active = clipboard != null;
        pasteButton.setTooltip(Tooltip.create(Component.translatable(clipboard != null
                ? "gui.megatools.swap_rules.paste.desc" : "gui.megatools.swap_rules.paste.empty")));
    }

    private void copy()
    {
        clipboard = new Clipboard(rules, ToolData.getAppliedDefaults(menu.getTool()));
        refreshPasteButton();
        showStatus("gui.megatools.swap_rules.copied");
    }

    private void paste()
    {
        if (clipboard == null)
            return;
        apply(clipboard.rules());
        if (!clipboard.appliedDefaults().isEmpty())
            PacketDistributor.sendToServer(new ApplyDefaultRulesPayload(clipboard.appliedDefaults(), SwapRules.EMPTY));
        showStatus("gui.megatools.swap_rules.pasted");
    }

    /** Shows a status message in place of the title for two seconds. */
    private void showStatus(String key)
    {
        status = Component.translatable(key);
        statusTicks = STATUS_TICKS;
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        if (statusTicks > 0)
            statusTicks--;
        refresh();
    }

    /** Adopts newly synced rules and rebuilds the stored-tool cells. */
    private void refresh()
    {
        ItemStack tool = menu.getTool();
        SwapRules synced = ToolData.getSwapRules(tool);
        if (!synced.equals(lastSynced))
        {
            lastSynced = synced;
            rules = synced;
        }

        // Stored tools first, each kind once, then tools that only have rules.
        entries.clear();
        Set<ResourceLocation> seen = new HashSet<>();
        ItemContainerContents storage = tool.getOrDefault(ModDataComponents.TOOL_STORAGE.get(), ItemContainerContents.EMPTY);
        for (ItemStack stored : storage.nonEmptyItems())
        {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stored.getItem());
            if (seen.add(id))
                entries.add(new Entry(id, stored, true));
        }
        for (ResourceLocation id : rules.tools())
            if (seen.add(id))
                entries.add(new Entry(id, icon(id), false));
        while (entries.size() > menu.selectorCells())
            entries.removeLast();

        if (selectedEntry() == null)
            selectedTool = entries.isEmpty() ? null : entries.getFirst().id();
        listButton.visible = selectedTool != null;
    }

    private Entry selectedEntry()
    {
        if (selectedTool != null)
            for (Entry entry : entries)
                if (entry.id().equals(selectedTool))
                    return entry;
        return null;
    }

    /** Stores the new rules locally and sends them to the server. */
    private void apply(SwapRules changed)
    {
        if (changed.equals(rules))
            return;
        rules = changed;
        PacketDistributor.sendToServer(new SetSwapRulesPayload(changed));
        playClick();
    }

    private void playClick()
    {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /** Returns the icon for an item id, or a barrier if the item doesn't exist. */
    private ItemStack icon(ResourceLocation id)
    {
        return icons.computeIfAbsent(id, key ->
        {
            Item item = BuiltInRegistries.ITEM.get(key); // air if unknown
            return new ItemStack(item == Items.AIR ? Items.BARRIER : item);
        });
    }

    /** Returns the tags of the block this item places, sorted by name; empty if it places none. */
    private List<ResourceLocation> blockTags(ResourceLocation itemId)
    {
        return blockTags.computeIfAbsent(itemId, key ->
        {
            Block block = Block.byItem(BuiltInRegistries.ITEM.get(key));
            if (block == Blocks.AIR)
                return List.of();
            return block.builtInRegistryHolder().tags().map(TagKey::location).sorted().toList();
        });
    }

    /**
     * Refreshes the cached filters and filter counts. {@code SwapRules} is immutable and replaced on every
     * change, so comparing references detects changes.
     */
    private void updateCache()
    {
        boolean countsChanged = rules != cachedRules || blacklist != cachedBlacklist;
        if (!countsChanged && Objects.equals(selectedTool, cachedTool))
            return;
        if (countsChanged)
            filterCounts.clear();
        cachedRules = rules;
        cachedBlacklist = blacklist;
        cachedTool = selectedTool;
        selectedRules = selectedTool == null ? List.of() : shownRules();
    }

    /** Returns the shown list of the selected tool; uncached, so drawing uses {@code selectedRules}. */
    private List<SwapRules.Rule> shownRules()
    {
        return rules.forTool(selectedTool, blacklist);
    }

    private int filterCount(ResourceLocation tool)
    {
        return filterCounts.computeIfAbsent(tool, id -> rules.forTool(id, blacklist).size());
    }

    private static boolean exists(ResourceLocation id)
    {
        return BuiltInRegistries.ITEM.containsKey(id);
    }

    private Component itemName(ResourceLocation id)
    {
        return exists(id) ? icon(id).getHoverName() : Component.literal(id.toString());
    }

    private static String modName(String namespace)
    {
        return ModList.get().getModContainerById(namespace)
                .map(container -> container.getModInfo().getDisplayName())
                .orElse(namespace);
    }

    // Filter slot access, also used by the JEI and EMI plugins.

    /** Returns the screen areas of the filter slots; empty while no stored tool is selected. */
    public List<Rect2i> getFilterAreas()
    {
        List<Rect2i> areas = new ArrayList<>();
        if (selectedTool != null)
            for (int i = 0; i < SwapRulesMenu.FILTER_SLOTS; i++)
                areas.add(new Rect2i(filterX(i), filterY(i), 16, 16));
        return areas;
    }

    /** Sets filter slot {@code index} of the shown list, replacing it or adding a filter if the slot is free. */
    public void setFilter(int index, ItemStack stack)
    {
        if (selectedTool != null && !stack.isEmpty())
            apply(rules.withTarget(selectedTool, blacklist, index, BuiltInRegistries.ITEM.getKey(stack.getItem())));
    }

    /** Adds the item as a filter of the shown list. */
    public void addFilter(ItemStack stack)
    {
        setFilter(SwapRulesMenu.FILTER_SLOTS, stack);
    }

    /** Highlights every filter slot as a drop target. */
    public void renderDropTargets(GuiGraphics graphics)
    {
        for (Rect2i area : getFilterAreas())
            graphics.fill(RenderType.guiOverlay(), area.getX(), area.getY(),
                    area.getX() + area.getWidth(), area.getY() + area.getHeight(), DROP_TARGET);
    }

    private int filterX(int index)
    {
        return leftPos + SwapRulesMenu.LEFT + (index % SwapRulesMenu.COLUMNS) * 18;
    }

    private int filterY(int index)
    {
        return topPos + menu.filterY() + (index / SwapRulesMenu.COLUMNS) * 18;
    }

    private int selectorX(int index)
    {
        return leftPos + SwapRulesMenu.LEFT + (index % SwapRulesMenu.COLUMNS) * 18;
    }

    private int selectorY(int index)
    {
        return topPos + SwapRulesMenu.SELECTOR_Y + (index / SwapRulesMenu.COLUMNS) * 18;
    }

    /** Returns the index of the 18x18 cell under the mouse in a 9-wide grid at {@code gridY}, or -1. */
    private int cellAt(double mouseX, double mouseY, int gridY, int cells)
    {
        double dx = mouseX - (leftPos + SwapRulesMenu.LEFT - 1);
        double dy = mouseY - (topPos + gridY - 1);
        if (dx < 0 || dy < 0 || dx >= SwapRulesMenu.COLUMNS * 18)
            return -1;
        int index = (int) (dy / 18) * SwapRulesMenu.COLUMNS + (int) (dx / 18);
        return index < cells ? index : -1;
    }

    private int selectorAt(double mouseX, double mouseY)
    {
        return cellAt(mouseX, mouseY, SwapRulesMenu.SELECTOR_Y, entries.size());
    }

    private int filterAt(double mouseX, double mouseY)
    {
        return cellAt(mouseX, mouseY, menu.filterY(), SwapRulesMenu.FILTER_SLOTS);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        int entry = selectorAt(mouseX, mouseY);
        if (entry >= 0)
        {
            selectedTool = entries.get(entry).id();
            playClick();
            return true;
        }

        int filter = filterAt(mouseX, mouseY);
        if (filter >= 0)
        {
            if (selectedTool == null || (button != 0 && button != 1))
                return true;
            ItemStack carried = menu.getCarried();
            List<SwapRules.Rule> mine = shownRules();
            if (!carried.isEmpty())
                setFilter(filter, carried);                               // stays on the cursor: nothing is used up
            else if (filter < mine.size())
                apply(button == 0
                        ? rules.cycleMode(selectedTool, blacklist, filter, blockTags(mine.get(filter).target()))
                        : rules.without(selectedTool, blacklist, filter));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Scrolling over a tag filter picks the previous or next tag of its block. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        int filter = filterAt(mouseX, mouseY);
        if (filter >= 0 && selectedTool != null && scrollY != 0)
        {
            List<SwapRules.Rule> mine = shownRules();
            if (filter < mine.size() && mine.get(filter).mode() == SwapRules.Mode.TAG)
            {
                SwapRules.Rule rule = mine.get(filter);
                List<ResourceLocation> tags = blockTags(rule.target());
                if (!tags.isEmpty())
                {
                    // Up: previous, down: next. An unknown tag (-1) starts at the first.
                    int current = tags.indexOf(rule.tag().orElse(null));
                    int next = current < 0 ? 0 : Math.floorMod(current + (scrollY > 0 ? -1 : 1), tags.size());
                    apply(rules.withTag(selectedTool, blacklist, filter, tags.get(next)));
                }
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Shift-clicking an inventory item adds it as a filter. */
    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type)
    {
        if (type == ClickType.QUICK_MOVE)
        {
            if (slot != null && slot.hasItem() && !(slot instanceof ToolMenu.LockedSlot))
                addFilter(slot.getItem());
            return;
        }
        super.slotClicked(slot, slotId, mouseButton, type);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);

        if (!menu.getCarried().isEmpty())
            return;
        updateCache();
        List<Component> lines = new ArrayList<>();
        int entry = selectorAt(mouseX, mouseY);
        int filter = filterAt(mouseX, mouseY);
        if (entry >= 0)
            entryTooltip(entries.get(entry), lines);
        else if (filter >= 0 && selectedTool != null)
            filterTooltip(filter, lines);
        if (!lines.isEmpty())
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    private void entryTooltip(Entry entry, List<Component> lines)
    {
        lines.add(entry.stored() ? entry.icon().getHoverName() : itemName(entry.id()));
        if (!entry.stored())
            lines.add(Component.translatable("gui.megatools.swap_rules.not_stored").withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("gui.megatools.swap_rules.filter_count", rules.forTool(entry.id(), false).size())
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.megatools.swap_rules.blacklist_count", rules.forTool(entry.id(), true).size())
                .withStyle(ChatFormatting.GRAY));
    }

    private void filterTooltip(int index, List<Component> lines)
    {
        List<SwapRules.Rule> mine = selectedRules;
        if (index >= mine.size())
        {
            lines.add(Component.translatable("gui.megatools.swap_rules.empty_slot"));
            lines.add(Component.translatable("gui.megatools.swap_rules.empty_slot.shift").withStyle(ChatFormatting.GRAY));
            return;
        }

        SwapRules.Rule rule = mine.get(index);
        List<ResourceLocation> tags = blockTags(rule.target());
        lines.add(itemName(rule.target()));
        if (rule.blacklist())
            lines.add(Component.translatable("gui.megatools.swap_rules.blacklisted").withStyle(ChatFormatting.RED));
        switch (rule.mode())
        {
            case ITEM ->
            {
                lines.add(Component.translatable("gui.megatools.swap_rules.mode.item").withStyle(ChatFormatting.GREEN));
                // An item that places no block matches while it is the part under the crosshair.
                if (Block.byItem(icon(rule.target()).getItem()) == Blocks.AIR)
                    lines.add(Component.translatable("gui.megatools.swap_rules.not_a_block").withStyle(ChatFormatting.YELLOW));
                lines.add(Component.translatable(tags.isEmpty()
                        ? "gui.megatools.swap_rules.hint.to_mod" : "gui.megatools.swap_rules.hint.to_tag").withStyle(ChatFormatting.GRAY));
            }
            case TAG ->
            {
                ResourceLocation tag = rule.tag().orElseThrow();
                lines.add(Component.translatable("gui.megatools.swap_rules.mode.tag", "#" + tag).withStyle(ChatFormatting.LIGHT_PURPLE));
                tagList(tags, tags.indexOf(tag), lines);
                lines.add(Component.translatable("gui.megatools.swap_rules.hint.to_mod").withStyle(ChatFormatting.GRAY));
            }
            case MOD ->
            {
                lines.add(Component.translatable("gui.megatools.swap_rules.mode.mod", modName(rule.target().getNamespace()))
                        .withStyle(ChatFormatting.AQUA));
                lines.add(Component.translatable("gui.megatools.swap_rules.hint.to_item").withStyle(ChatFormatting.GRAY));
            }
        }
        lines.add(Component.translatable("gui.megatools.swap_rules.hint.remove").withStyle(ChatFormatting.GRAY));
    }

    /**
     * Adds the block's tags to the tooltip with the chosen one marked. Long lists show {@link #TAG_LINES}
     * around the chosen tag.
     */
    private static void tagList(List<ResourceLocation> tags, int chosen, List<Component> lines)
    {
        if (tags.size() < 2)
            return;
        lines.add(Component.translatable("gui.megatools.swap_rules.hint.scroll", Math.max(chosen, 0) + 1, tags.size())
                .withStyle(ChatFormatting.GRAY));
        int from = Math.max(0, Math.min(chosen - TAG_LINES / 2, tags.size() - TAG_LINES));
        int to = Math.min(tags.size(), from + TAG_LINES);
        if (from > 0)
            lines.add(Component.literal("  ...").withStyle(ChatFormatting.DARK_GRAY));
        for (int i = from; i < to; i++)
            lines.add(Component.literal((i == chosen ? "> #" : "  #") + tags.get(i))
                    .withStyle(i == chosen ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
        if (to < tags.size())
            lines.add(Component.literal("  ...").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
    {
        int x = leftPos;
        int y = topPos;
        updateCache();

        ToolScreen.drawPanel(graphics, x, y, imageWidth, imageHeight);
        graphics.fill(x + 6, y + 4, x + imageWidth - 6, y + 16, menu.getTier().accentColor());

        int hoveredEntry = selectorAt(mouseX, mouseY);
        for (int i = 0; i < menu.selectorCells(); i++)
        {
            int cx = selectorX(i);
            int cy = selectorY(i);
            ToolScreen.drawSlot(graphics, cx - 1, cy - 1);
            if (i >= entries.size())
                continue;
            Entry entry = entries.get(i);
            if (entry.stored())
                graphics.renderItem(entry.icon(), cx, cy);
            else
                ToolScreen.drawGhostItem(graphics, entry.icon(), cx, cy);
            int count = filterCount(entry.id());
            if (count > 0)
                graphics.renderItemDecorations(font, entry.icon(), cx, cy, String.valueOf(count));
            if (i == hoveredEntry)
                graphics.fill(RenderType.guiOverlay(), cx, cy, cx + 16, cy + 16, HOVER);
        }
        // Draw the selection outline last, so neighbouring slot frames don't cover it.
        for (int i = 0; i < entries.size(); i++)
            if (entries.get(i).id().equals(selectedTool))
                graphics.renderOutline(selectorX(i) - 2, selectorY(i) - 2, 20, 20, GOLD);

        List<SwapRules.Rule> mine = selectedRules;
        int hoveredFilter = selectedTool == null ? -1 : filterAt(mouseX, mouseY);
        for (int i = 0; i < SwapRulesMenu.FILTER_SLOTS; i++)
        {
            int fx = filterX(i);
            int fy = filterY(i);
            ToolScreen.drawSlot(graphics, fx - 1, fy - 1);
            if (blacklist)
                graphics.fill(fx, fy, fx + 16, fy + 16, BLACKLIST_TINT);
            if (i < mine.size())
            {
                SwapRules.Rule rule = mine.get(i);
                ItemStack icon = icon(rule.target());
                graphics.renderItem(icon, fx, fy);
                if (rule.mode() != SwapRules.Mode.ITEM)
                {
                    boolean tag = rule.mode() == SwapRules.Mode.TAG;
                    graphics.renderOutline(fx - 1, fy - 1, 18, 18, tag ? TAG_PURPLE : MOD_BLUE);
                    graphics.renderItemDecorations(font, icon, fx, fy, tag ? "#" : "@");
                }
            }
            if (i == hoveredFilter)
                graphics.fill(RenderType.guiOverlay(), fx, fy, fx + 16, fy + 16, HOVER);
        }

        for (Slot slot : menu.slots)
            ToolScreen.drawSlot(graphics, x + slot.x - 1, y + slot.y - 1);
    }

    /** Draws the title and section labels. */
    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        graphics.drawString(font, statusTicks > 0 ? status : title, 23, 6, 0xFFFFFF, true);
        graphics.drawString(font, Component.translatable("gui.megatools.swap_rules.tools"),
                SwapRulesMenu.LEFT, SwapRulesMenu.SELECTOR_LABEL_Y, LABEL_COLOR, false);

        Entry selected = selectedEntry();
        if (selected == null)
            graphics.drawString(font, Component.translatable("gui.megatools.swap_rules.no_tools"),
                    SwapRulesMenu.LEFT, menu.filterLabelY(), HINT_COLOR, false);
        else
        {
            Component name = selected.stored() ? selected.icon().getHoverName() : itemName(selected.id());
            String label = Component.translatable(blacklist
                    ? "gui.megatools.swap_rules.blacklist_for" : "gui.megatools.swap_rules.filters_for", name).getString();
            int room = listButton.getX() - leftPos - SwapRulesMenu.LEFT - 4;
            if (font.width(label) > room)
                label = font.plainSubstrByWidth(label, room - font.width("...")) + "...";
            graphics.drawString(font, label, SwapRulesMenu.LEFT, menu.filterLabelY(), LABEL_COLOR, false);
        }
        graphics.drawString(font, playerInventoryTitle, SwapRulesMenu.LEFT, menu.invLabelY(), LABEL_COLOR, false);
    }
}
