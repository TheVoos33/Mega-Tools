package com.thevoos.megatools.menu;

import java.util.ArrayList;
import java.util.List;
import com.thevoos.megatools.component.ModDataComponents;
import com.thevoos.megatools.component.StoredTorches;
import com.thevoos.megatools.component.ToolSettings;
import com.thevoos.megatools.items.EnchantmentPlateItem;
import com.thevoos.megatools.items.ModTags;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.items.SupportToolItem;
import com.thevoos.megatools.items.ToolTier;
import com.thevoos.megatools.tool.LightSources;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.server.level.ServerPlayer;
import com.thevoos.megatools.tool.PlateHelper;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Function;

/**
 * Menu of the tool screen. The tool stays in the hotbar; its slots are copied into containers whose
 * changes are written back to the tool's components. The tool's hotbar slot is locked while open.
 * Toggle buttons use vanilla's menu button packet with the button id as the {@code ToolSettings} bit.
 */
public class ToolMenu extends AbstractContainerMenu
{
    private final Player player;
    private final int toolSlot;
    /**
     * The stack the menu was opened for. If it is replaced, the menu closes, because its containers hold this
     * stack's contents and writing them elsewhere would duplicate items.
     */
    private final ItemStack openedTool;
    private final ToolTier tier;
    private final GuiLayout layout;
    private final SimpleContainer plates = new SimpleContainer(ToolData.PLATE_SLOTS);
    private final SimpleContainer support = new SimpleContainer(1);
    private final SimpleContainer storage;
    /** Torch slot container; holds up to 256 items. */
    private final SimpleContainer light = new SimpleContainer(1)
    {
        @Override
        public int getMaxStackSize()
        {
            return StoredTorches.MAX;
        }

    };

    private final int supportIndex;     // -1 if the tier has no Support Tool slot
    private final int lightIndex;
    private final int storageStart;
    private final int containerSlotCount;

    /**
     * Builds the layout. On the client it is replaced to use real label widths; the server keeps the defaults
     * because it never uses pixel positions.
     */
    private static Function<ToolTier, GuiLayout> clientLayoutFactory = GuiLayout::of;

    public static void setClientLayoutFactory(Function<ToolTier, GuiLayout> factory) { clientLayoutFactory = factory; }

    /** Client factory; reads the tool's hotbar slot. */
    public static ToolMenu fromNetwork(int containerId, Inventory playerInventory, FriendlyByteBuf extraData)
    {
        int toolSlot = extraData.readVarInt();
        return new ToolMenu(containerId, playerInventory, toolSlot, clientLayoutFactory);
    }

    /** Creates the server menu. */
    public ToolMenu(int containerId, Inventory playerInventory, int toolSlot)
    {
        this(containerId, playerInventory, toolSlot, GuiLayout::of);
    }

    private ToolMenu(int containerId, Inventory playerInventory, int toolSlot, Function<ToolTier, GuiLayout> layoutFactory)
    {
        super(ModMenus.TOOL_MENU.get(), containerId);
        this.player = playerInventory.player;
        this.toolSlot = Mth.clamp(toolSlot, 0, Inventory.getSelectionSize() - 1);

        ItemStack tool = playerInventory.getItem(this.toolSlot);
        this.openedTool = tool;
        this.tier = tool.getItem() instanceof MultiToolItem multiTool ? multiTool.getTier() : ToolTier.STONE;
        this.layout = layoutFactory.apply(tier);
        this.storage = new SimpleContainer(tier.storageSlots());

        if (tier.hasEnchantPlates())
        {
            ToolData.syncLoadedPlate(tool); // enchantments other mods removed from the tool leave the plate too
            NonNullList<ItemStack> savedPlates = ToolData.getPlates(tool);
            for (int i = 0; i < ToolData.PLATE_SLOTS; i++) plates.setItem(i, savedPlates.get(i));
        }
        NonNullList<ItemStack> savedStorage = ToolData.getStorage(tool, tier.storageSlots());
        for (int i = 0; i < tier.storageSlots(); i++) storage.setItem(i, savedStorage.get(i));
        light.setItem(0, ToolData.getTorches(tool));
        if (tier.supportTools())
            support.setItem(0, ToolData.getSupportTool(tool));

        // Added after loading so loading doesn't trigger a write.
        plates.addListener(this::onContainerChanged);
        support.addListener(this::onContainerChanged);
        storage.addListener(this::onContainerChanged);
        light.addListener(this::onContainerChanged);

        if (tier.hasEnchantPlates())
        {
            addSlot(new PlateSlot(plates, ToolData.PRIMARY, layout.plate0X(), layout.plate0Y()));
            addSlot(new PlateSlot(plates, ToolData.SECONDARY, layout.plate1X(), layout.plate1Y()));
        }

        supportIndex = tier.supportTools() ? slots.size() : -1;
        if (tier.supportTools())
            addSlot(new SupportSlot(support, 0, layout.supportX(), layout.supportY()));

        lightIndex = slots.size();
        addSlot(new LightSlot(light, 0, layout.lightX(), layout.lightY()));

        storageStart = slots.size();
        for (int i = 0; i < tier.storageSlots(); i++)
        {
            int x = layout.storageX() + (i % GuiLayout.STORAGE_COLUMNS) * 18;
            int y = layout.storageY() + (i / GuiLayout.STORAGE_COLUMNS) * 18;
            addSlot(new StorageSlot(storage, i, x, y));
        }
        containerSlotCount = slots.size();

        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                addSlot(new Slot(playerInventory, col + row * 9 + 9, layout.invX() + col * 18, layout.invY() + row * 18));

        // hotbar; the tool's slot is locked
        for (int col = 0; col < 9; col++)
        {
            if (col == this.toolSlot)
                addSlot(new LockedSlot(playerInventory, col, layout.invX() + col * 18, layout.hotbarY()));
            else
                addSlot(new Slot(playerInventory, col, layout.invX() + col * 18, layout.hotbarY()));
        }
    }

    /** Returns the tool in its hotbar slot; synced stacks are replaced, so it is looked up each time. */
    public ItemStack getTool()
    {
        return player.getInventory().getItem(toolSlot);
    }

    public ToolTier getTier() { return tier; }
    public GuiLayout getLayout() { return layout; }
    public int getToolSlot() { return toolSlot; }

    /** Writes the changed container back to the tool. */
    private void onContainerChanged(Container container)
    {
        ItemStack tool = getTool();
        if (!(tool.getItem() instanceof MultiToolItem))
            return;
        if (!player.level().isClientSide() && tool != openedTool)
            return;

        if (container == light)
            ToolData.setTorches(tool, light.getItem(0));
        else if (container == support)
            ToolData.setSupportTool(tool, support.getItem(0));
        else if (container == storage)
            ToolData.setStorage(tool, contents(storage));
        else if (container == plates)
        {
            ToolData.setPlates(tool, contents(plates));
            ToolData.applyActivePlate(tool);
        }
    }

    private static final int SUPPORT_FLAGS = ToolSettings.SHEAR | ToolSettings.BRUSH | ToolSettings.IGNITE;

    /** Button id base for loading a plate: {@code LOAD_PLATE_BUTTON + slot}. */
    public static final int LOAD_PLATE_BUTTON = 100;

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (id == LOAD_PLATE_BUTTON + ToolData.PRIMARY || id == LOAD_PLATE_BUTTON + ToolData.SECONDARY)
            return loadPlate(player, id - LOAD_PLATE_BUTTON);

        if (!tier.hasToggle(id))
            return false;

        ItemStack tool = getTool();
        if (!(tool.getItem() instanceof MultiToolItem))
            return false;
        if ((1 << id & SUPPORT_FLAGS) != 0 && !ToolData.hasSupportTool(tool))
            return false;

        ToolData.setSettings(tool, ToolData.getSettings(tool).toggle(1 << id));
        return true; // synced to the client by broadcastChanges()
    }

    private boolean loadPlate(Player player, int target)
    {
        ItemStack tool = getTool();
        if (!tier.hasEnchantPlates() || !(player instanceof ServerPlayer serverPlayer) || !(tool.getItem() instanceof MultiToolItem))
            return false;
        if (!PlateHelper.loadPlate(serverPlayer, tool, target))
            return false;
        // Loading writes the tool's enchantments back onto the old plate; mirror that in the slots.
        NonNullList<ItemStack> saved = ToolData.getPlates(tool);
        for (int i = 0; i < ToolData.PLATE_SLOTS; i++)
            if (!ItemStack.matches(plates.getItem(i), saved.get(i)))
                plates.setItem(i, saved.get(i));
        return true; // synced to the client by broadcastChanges()
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player)
    {
        // The number key of the tool's own hotbar slot would swap the tool out.
        if (clickType == ClickType.SWAP && button == toolSlot)
            return;
        // A swap moves the whole stack; more torches than a normal stack would be an invalid stack in the
        // inventory, so they must be taken out by clicking.
        if (clickType == ClickType.SWAP && slotId == lightIndex)
        {
            ItemStack torches = light.getItem(0);
            if (torches.getCount() > torches.getMaxStackSize())
                return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    private static List<ItemStack> contents(Container container)
    {
        List<ItemStack> items = new ArrayList<>(container.getContainerSize());
        for (int i = 0; i < container.getContainerSize(); i++)
            items.add(container.getItem(i));
        return items;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        Slot slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int invStart = containerSlotCount;
        int invEnd = slots.size();

        if (index < containerSlotCount)
        {
            if (!moveItemStackTo(stack, invStart, invEnd, true))
                return ItemStack.EMPTY;
        }
        else
        {
            boolean moved = false;
            if (tier.hasEnchantPlates() && stack.getItem() instanceof EnchantmentPlateItem)
                moved = moveItemStackTo(stack, 0, ToolData.PLATE_SLOTS, false);
            if (!moved && supportIndex >= 0 && stack.getItem() instanceof SupportToolItem)
                moved = moveItemStackTo(stack, supportIndex, supportIndex + 1, false);
            if (!moved && LightSources.isTorch(stack))
                moved = moveItemStackTo(stack, lightIndex, lightIndex + 1, false);
            if (!moved && StorageSlot.canStore(stack))
                moved = moveItemStackTo(stack, storageStart, containerSlotCount, false);
            if (!moved)
                return ItemStack.EMPTY;
        }

        if (stack.isEmpty())
            slot.set(ItemStack.EMPTY);
        else
            slot.setChanged();

        if (stack.getCount() == original.getCount())
            return ItemStack.EMPTY;

        slot.onTake(player, stack);
        return original;
    }

    /** Valid while the same tool stack is still selected. */
    @Override
    public boolean stillValid(Player player)
    {
        return player.getInventory().selected == toolSlot && getTool() == openedTool
                && openedTool.getItem() instanceof MultiToolItem;
    }

    /** Slot that accepts only Enchantment Plates. */
    public static class PlateSlot extends Slot
    {
        public PlateSlot(Container container, int index, int x, int y)
        {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return stack.getItem() instanceof EnchantmentPlateItem;
        }

        @Override
        public int getMaxStackSize()
        {
            return 1;
        }
    }

    /** Slot that accepts only the Support Tool. */
    public static class SupportSlot extends Slot
    {
        public SupportSlot(Container container, int index, int x, int y)
        {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return stack.getItem() instanceof SupportToolItem;
        }

        @Override
        public int getMaxStackSize()
        {
            return 1;
        }
    }

    /** Torch slot: holds up to 256 torches but hands out at most one normal stack at a time. */
    public static class LightSlot extends Slot
    {
        public LightSlot(Container container, int index, int x, int y)
        {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return LightSources.isTorch(stack);
        }

        @Override
        public int getMaxStackSize()
        {
            return StoredTorches.MAX;
        }

        @Override
        public int getMaxStackSize(ItemStack stack)
        {
            return StoredTorches.MAX;
        }

        @Override
        public ItemStack remove(int amount)
        {
            ItemStack inSlot = getItem();
            return super.remove(inSlot.isEmpty() ? amount : Math.min(amount, inSlot.getMaxStackSize()));
        }
    }

    /**
     * Tool storage slot. Accepts one item with {@code #megatools:storable_item}, never the mod's own tools,
     * plates or swapped-out tools.
     */
    public static class StorageSlot extends Slot
    {
        public StorageSlot(Container container, int index, int x, int y)
        {
            super(container, index, x, y);
        }

        public static boolean canStore(ItemStack stack)
        {
            if (stack.isEmpty()
                    || stack.getItem() instanceof MultiToolItem
                    || stack.getItem() instanceof EnchantmentPlateItem
                    || ModDataComponents.SWAP_ORIGIN.has(stack))
                return false;

            return stack.is(ModTags.STORABLE_ITEM);
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return canStore(stack);
        }

        @Override
        public int getMaxStackSize()
        {
            return 1;
        }
    }

    /** The locked hotbar slot of the open tool. */
    public static class LockedSlot extends Slot
    {
        public LockedSlot(Container container, int index, int x, int y)
        {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPickup(Player player)
        {
            return false;
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return false;
        }
    }
}
