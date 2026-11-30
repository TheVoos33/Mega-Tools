package com.thevoos.megatools.client;

import com.thevoos.megatools.Config;
import com.thevoos.megatools.GuideCompat;
import com.thevoos.megatools.items.ModItems;
import com.thevoos.megatools.items.MultiToolItem;
import com.thevoos.megatools.tool.AbilityToggles;
import com.thevoos.megatools.items.ToolTier;
import com.thevoos.megatools.menu.GuiLayout;
import com.thevoos.megatools.menu.MenuStyle;
import com.thevoos.megatools.menu.ToolMenu;
import com.thevoos.megatools.network.OpenSwapRulesPayload;
import com.thevoos.megatools.network.OpenToolGuiPayload;
import com.thevoos.megatools.network.RenameToolPayload;
import com.thevoos.megatools.network.SwapToolPayload;
import com.thevoos.megatools.tool.ToolData;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.util.ARGB;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Tool menu screen. The title is an edit box that renames the tool, with the settings and optional guide
 * buttons at its right. Toggle buttons show a check or cross besides the colour. Slots: Support Tool and
 * torches left of the buttons, plates on the right (the loaded one outlined in gold), storage below.
 * Pressing R over a stored tool swaps to it.
 *
 * <p>The icon style ({@link GuiLayout#ofIcons}) uses {@link IconToggleButton}s and differs only in layout.
 * Panels and slots are drawn from vanilla's chest texture, so resource packs restyle them.
 */
public class ToolScreen extends AbstractContainerScreen<ToolMenu>
{
    // index i = button id = ToolSettings flag 1 << i
    private static final String[] TOGGLE_KEYS = AbilityToggles.NAMES;
    /** Button id of the light toggle under the torch slot. */
    private static final int LIGHT_BUTTON = 8;
    /** Button ids of the first row. */
    private static final int BREAK_BUTTON = 9;
    private static final int ATTACK_BUTTON = 10;
    private static final int LIGHT_BUTTON_W = 18;
    private static final int LIGHT_BUTTON_H = 10;
    /** Height that fits between the last button row and the storage. */
    private static final int SWAP_RULES_BUTTON_H = 10;
    private static final String ON_SYMBOL = "\u2714 ";
    private static final String OFF_SYMBOL = "\u2716 ";
    private static final int TOGGLE_H = 16;
    private static final int LABEL_COLOR = 0xFF404040;
    private static final int HINT_COLOR = 0xFF707070;
    /** Shown in the Support Tool row while its slot is empty. */
    private static final Component SUPPORT_HINT = Component.translatable("gui.megatools.support_hint");

    // Per screen, so they are never built before items are registered.
    private final ItemStack lightPlaceholder = new ItemStack(Items.TORCH);
    private final ItemStack platePlaceholder = new ItemStack(ModItems.ENCHANTMENT_PLATE.get());
    private final ItemStack supportPlaceholder = new ItemStack(ModItems.SUPPORT_TOOL.get());

    private final Button[] toggleButtons = new Button[TOGGLE_KEYS.length];
    private EditBox nameField;
    private String lastSentName = "";
    private int lastFlags = -1;
    private boolean lastSupport;
    /** Width the storage label may use before reaching the Custom Rule button. */
    private int storageLabelRoom = Integer.MAX_VALUE;
    /** The open settings popup, or null; it receives input while open. */
    private @Nullable SettingsPopup settings;

    public ToolScreen(ToolMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title, menu.getLayout().width(), menu.getLayout().height());
    }

    /** Builds the client layout, measuring this tier's toggle labels with the current font. */
    public static GuiLayout createLayout(ToolTier tier)
    {
        // ASK falls back to classic.
        if (Config.MENU_STYLE.get() == MenuStyle.ICONS)
            return GuiLayout.ofIcons(tier);

        Font font = Minecraft.getInstance().font;
        int gridW = 0;
        int lastRowW = 0;
        int topRowW = 0;
        for (int i = 0; i < TOGGLE_KEYS.length; i++)
        {
            if (!tier.hasToggle(i) || i == LIGHT_BUTTON)
                continue;
            int w = Math.max(font.width(toggleLabel(i, true)), font.width(toggleLabel(i, false)));
            if (i < 6)
                gridW = Math.max(gridW, w);
            else if (isTopRowToggle(i))
                topRowW = Math.max(topRowW, w);
            else
                lastRowW = Math.max(lastRowW, w);
        }
        int hintW = tier.supportTools() ? font.width(SUPPORT_HINT) : 0;
        return GuiLayout.of(tier, gridW, lastRowW, hintW, topRowW);
    }

    /** Returns the toggle label with a check in green or a cross in red. */
    private static Component toggleLabel(int buttonId, boolean enabled)
    {
        return Component.literal(enabled ? ON_SYMBOL : OFF_SYMBOL)
                .append(Component.translatable("gui.megatools.toggle." + TOGGLE_KEYS[buttonId]))
                .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    @Override
    protected void init()
    {
        super.init(); // computes leftPos and topPos

        boolean guide = GuideCompat.isLoaded();
        if (guide)
            addRenderableWidget(Button.builder(Component.literal("?"),
                            b -> GuideCompat.open(minecraft.player, "tool_menu.md"))
                    .bounds(leftPos + imageWidth - 18, topPos + 4, 12, 12)
                    .tooltip(Tooltip.create(Component.translatable("gui.megatools.open_guide")))
                    .build());

        int gearX = leftPos + imageWidth - 18 - (guide ? GearButton.SIZE + 2 : 0);
        GearButton gear = addRenderableWidget(new GearButton(gearX, topPos + 4, Component.translatable("gui.megatools.settings"),
                b -> openSettings()));
        gear.setTooltip(Tooltip.create(Component.translatable("gui.megatools.settings.open")));

        String currentName = menu.getTool().getHoverName().getString();
        nameField = new EditBox(this.font, leftPos + 10, topPos + 6, gearX - 4 - (leftPos + 10), 10,
                Component.translatable("gui.megatools.rename"));
        nameField.setBordered(false);
        nameField.setMaxLength(RenameToolPayload.MAX_LENGTH);
        nameField.setTextColor(0xFFFFFFFF);
        nameField.setValue(currentName);
        lastSentName = currentName;
        addRenderableWidget(nameField);

        // Break and Attack on the first row, toggles 0-5 in a three-wide grid, then Place Torch, shared with
        // Delayed Break on the Mega Tool. Widths come from the measured layout.
        ToolTier tier = menu.getTier();
        GuiLayout layout = menu.getLayout();
        if (layout.icons())
            addIconToggles(tier);
        int lastRowY = topPos + GuiLayout.TOP + (tier.toggleRows() - 1) * GuiLayout.ROW;
        int lastRowIndex = 0;
        for (int i = 0; i < TOGGLE_KEYS.length && !layout.icons(); i++)
        {
            if (!tier.hasToggle(i) || i == LIGHT_BUTTON)
                continue;
            final int buttonId = i;
            int x, y, width;
            if (i < 6)
            {
                x = leftPos + layout.toggleX() + (i % 3) * (layout.toggleW() + GuiLayout.TOGGLE_GAP);
                y = topPos + GuiLayout.TOP + (GuiLayout.GRID_ROW + i / 3) * GuiLayout.ROW;
                width = layout.toggleW();
            }
            else if (isTopRowToggle(i))
            {
                x = leftPos + layout.toggleX() + (i - BREAK_BUTTON) * (layout.halfToggleW() + GuiLayout.TOGGLE_GAP);
                y = topPos + GuiLayout.TOP;
                width = layout.halfToggleW();
            }
            else
            {
                x = leftPos + layout.toggleX() + lastRowIndex++ * (layout.lastRowToggleW() + GuiLayout.TOGGLE_GAP);
                y = lastRowY;
                width = layout.lastRowToggleW();
            }
            toggleButtons[i] = addRenderableWidget(Button.builder(Component.empty(), b -> onToggle(buttonId))
                    .bounds(x, y, width, TOGGLE_H)
                    .build());
        }

        if (tier.hasToggle(LIGHT_BUTTON))
            toggleButtons[LIGHT_BUTTON] = addRenderableWidget(Button.builder(Component.empty(), b -> onToggle(LIGHT_BUTTON))
                    .bounds(leftPos + layout.lightX() - 1, topPos + layout.lightY() + 18, LIGHT_BUTTON_W, LIGHT_BUTTON_H)
                    .build());

        if (tier.hasAutoSwap())
        {
            Component label = Component.translatable("gui.megatools.swap_rules.button");
            int width = font.width(label) + 8;
            storageLabelRoom = layout.storageX() + GuiLayout.STORAGE_COLUMNS * 18 - 1 - width - 3 - layout.storageLabelX();
            addRenderableWidget(Button.builder(label, b -> openSwapRules())
                    .bounds(leftPos + layout.storageX() + GuiLayout.STORAGE_COLUMNS * 18 - 1 - width,
                            topPos + layout.storageLabelY() - 1, width, SWAP_RULES_BUTTON_H)
                    .tooltip(Tooltip.create(Component.translatable("gui.megatools.swap_rules.open")))
                    .build());
        }
        lastFlags = -1;
        refreshToggles();

        if (settings != null)
            settings.layout(width, height, font); // a resize keeps the popup open
    }

    private void openSettings()
    {
        settings = new SettingsPopup(menu.getLayout().icons() ? MenuStyle.ICONS : MenuStyle.CLASSIC, this::closeSettings);
        settings.layout(width, height, font);
        if (nameField.isFocused())
        {
            commitRename();
            nameField.setFocused(false);
        }
    }

    /** Closes the popup; if the menu style changed, the server reopens the menu. */
    private void closeSettings()
    {
        if (settings == null)
            return;
        boolean reopen = settings.menuStyleChanged(); // only true after Done
        settings = null;
        if (reopen && minecraft != null && minecraft.player != null && minecraft.player.getMainHandItem().getItem() instanceof MultiToolItem)
        {
            commitRename(); // before the menu changes, so the new name isn't lost
            ClientPacketDistributor.sendToServer(OpenToolGuiPayload.INSTANCE);
        }
    }

    /** Icon menu, first row; Delayed Break is skipped on the paxels. */
    private static final int[] ICON_ROW_0_BUTTONS = {BREAK_BUTTON, ATTACK_BUTTON, 6, 0, 1, 2};
    /** Icon menu, second row: Place Torch and the Support Tool abilities. */
    private static final int[] ICON_ROW_1_BUTTONS = {7, 3, 4, 5};

    /** Adds the icon menu's toggles. */
    private void addIconToggles(ToolTier tier)
    {
        int[][] rows = {ICON_ROW_0_BUTTONS, ICON_ROW_1_BUTTONS};
        for (int row = 0; row < rows.length; row++)
        {
            int column = 0;
            for (int buttonId : rows[row])
            {
                if (!tier.hasToggle(buttonId))
                    continue;
                int x = leftPos + GuiLayout.ICON_X + column++ * 18;
                int y = topPos + (row == 0 ? GuiLayout.ICON_ROW_0 : GuiLayout.ICON_ROW_1);
                toggleButtons[buttonId] = addRenderableWidget(new IconToggleButton(x, y, toggleIcon(buttonId, tier),
                        Component.translatable("gui.megatools.toggle." + TOGGLE_KEYS[buttonId]), b -> onToggle(buttonId)));
            }
        }
    }

    /** Returns the item shown for a toggle; paxel abilities show the tool of the menu's tier. */
    private static ItemStack toggleIcon(int buttonId, ToolTier tier)
    {
        return new ItemStack(switch (buttonId)
        {
            case BREAK_BUTTON -> switch (tier) { case STONE -> Items.STONE_PICKAXE; case IRON -> Items.IRON_PICKAXE; case DIAMOND -> Items.DIAMOND_PICKAXE; default -> Items.NETHERITE_PICKAXE; };
            case ATTACK_BUTTON -> switch (tier) { case STONE -> Items.STONE_SWORD; case IRON -> Items.IRON_SWORD; case DIAMOND -> Items.DIAMOND_SWORD; default -> Items.NETHERITE_SWORD; };
            case 0 -> switch (tier) { case STONE -> Items.STONE_AXE; case IRON -> Items.IRON_AXE; case DIAMOND -> Items.DIAMOND_AXE; default -> Items.NETHERITE_AXE; };
            case 1 -> switch (tier) { case STONE -> Items.STONE_SHOVEL; case IRON -> Items.IRON_SHOVEL; case DIAMOND -> Items.DIAMOND_SHOVEL; default -> Items.NETHERITE_SHOVEL; };
            case 2 -> switch (tier) { case STONE -> Items.STONE_HOE; case IRON -> Items.IRON_HOE; case DIAMOND -> Items.DIAMOND_HOE; default -> Items.NETHERITE_HOE; };
            case 3 -> Items.SHEARS;
            case 4 -> Items.BRUSH;
            case 5 -> Items.FLINT_AND_STEEL;
            case 6 -> Items.CLOCK;
            default -> Items.TORCH; // 7: Place Torch
        });
    }

    /** Asks the server to open the Swap Rules menu of the same tool. */
    private void openSwapRules()
    {
        commitRename(); // before the menu changes, so the new name isn't lost
        ClientPacketDistributor.sendToServer(OpenSwapRulesPayload.INSTANCE);
    }

    /** Keeps an unconfirmed name across the widget rebuild. */
    @Override
    public void resize(int width, int height)
    {
        String typed = nameField.getValue();
        boolean focused = nameField.isFocused();
        String sent = lastSentName;
        super.resize(width, height); // runs init() again
        nameField.setValue(typed);
        lastSentName = sent;
        if (focused)
            setFocused(nameField);
    }

    /** Returns whether the toggle needs a Support Tool. */
    private static boolean isSupportToggle(int buttonId)
    {
        return buttonId >= 3 && buttonId <= 5;
    }

    /** Returns whether the toggle is on the first row (Break, Attack). */
    private static boolean isTopRowToggle(int buttonId)
    {
        return buttonId == BREAK_BUTTON || buttonId == ATTACK_BUTTON;
    }

    /** Returns whether the toggle's flag is stored inverted. */
    private static boolean isInvertedToggle(int buttonId)
    {
        return buttonId == LIGHT_BUTTON || isTopRowToggle(buttonId);
    }

    /** Sends a menu button click; the server flips the flag in ToolMenu#clickMenuButton. */
    private void onToggle(int buttonId)
    {
        if (minecraft != null && minecraft.gameMode != null)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
    }

    /** Updates the toggle labels and tooltips from the synced settings and greys out Support Tool toggles without one. */
    private void refreshToggles()
    {
        ItemStack tool = menu.getTool();
        int flags = ToolData.getSettings(tool).flags();
        boolean support = ToolData.hasSupportTool(tool);
        if (flags == lastFlags && support == lastSupport)
            return;
        lastFlags = flags;
        lastSupport = support;

        for (int i = 0; i < toggleButtons.length; i++)
        {
            Button button = toggleButtons[i];
            if (button == null)
                continue;
            boolean set = (flags & (1 << i)) != 0;
            boolean enabled = isInvertedToggle(i) != set; // e.g. the light flag is stored as LIGHT_OFF
            String key = "gui.megatools.toggle." + TOGGLE_KEYS[i];
            Component description = Component.translatable(key + ".desc",
                    Component.translatable(enabled ? "gui.megatools.enabled" : "gui.megatools.disabled"));
            if (button instanceof IconToggleButton icon)
            {
                // Icon buttons have no text, so the tooltip starts with the name.
                boolean unlocked = !isSupportToggle(i) || support;
                icon.setOn(enabled);
                icon.active = unlocked;
                Component name = Component.translatable(key).withStyle(ChatFormatting.BOLD);
                icon.setTooltip(Tooltip.create(Component.empty().append(name).append("\n")
                        .append(unlocked ? description : SUPPORT_HINT)));
                continue;
            }
            button.visible = !isSupportToggle(i) || support;
            button.setMessage(i == LIGHT_BUTTON
                    ? Component.literal(enabled ? ON_SYMBOL.trim() : OFF_SYMBOL.trim()).withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED)
                    : toggleLabel(i, enabled));
            button.setTooltip(Tooltip.create(description));
        }
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        refreshToggles();
    }

    private void commitRename()
    {
        String value = nameField.getValue().trim();
        if (!value.equals(lastSentName))
        {
            lastSentName = value;
            ClientPacketDistributor.sendToServer(new RenameToolPayload(value));
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        // R over a stored tool or plate is handled earlier by KeyboardHandlerMixin.
        int keyCode = event.key();
        if (settings != null)
        {
            // Esc closes the popup, not the menu; other keys stay in the popup.
            if (keyCode == GLFW.GLFW_KEY_ESCAPE)
                closeSettings();
            else
                settings.keyPressed(event);
            return true;
        }
        if (nameField.isFocused())
        {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)
            {
                commitRename();
                nameField.setFocused(false);
                return true;
            }
            // Swallow other keys so typing doesn't close the screen or move items.
            if (keyCode != GLFW.GLFW_KEY_ESCAPE)
                return nameField.keyPressed(event) || nameField.canConsumeInput();
        }
        return super.keyPressed(event);
    }

    /**
     * Handles R over a stored tool or plate; called by {@code KeyboardHandlerMixin} before the screen and other
     * mods. For a tool, the screen closes before the swap packet is sent, so the server closes the menu first and
     * the tool can't also be taken from the open storage. For a plate, the plate is loaded and the screen stays.
     *
     * @return whether the key was consumed
     */
    public boolean tryQuickSwap(KeyEvent event)
    {
        if (settings != null || nameField.isFocused())
            return false; // typing in the name field
        if (!ModKeyMappings.SWAP_TOOL.matches(event) || !ModKeyMappings.modifierMatches(ModKeyMappings.SWAP_TOOL))
            return false;
        if (hoveredSlot instanceof ToolMenu.PlateSlot plateSlot && plateSlot.hasItem())
        {
            onToggle(ToolMenu.LOAD_PLATE_BUTTON + plateSlot.getContainerSlot());
            return true;
        }
        if (!(hoveredSlot instanceof ToolMenu.StorageSlot storageSlot) || !storageSlot.hasItem())
            return false;

        int storageIndex = storageSlot.getContainerSlot();
        onClose();
        ClientPacketDistributor.sendToServer(new SwapToolPayload(storageIndex));
        return true;
    }

    /** Adds the swap hint to stored tools' tooltips. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack)
    {
        List<Component> tooltip = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot instanceof ToolMenu.StorageSlot)
        {
            tooltip = new ArrayList<>(tooltip);
            tooltip.add(Component.translatable("gui.megatools.quick_swap_hint",
                    ModKeyMappings.SWAP_TOOL.getTranslatedKeyMessage()).withStyle(ChatFormatting.GOLD));
        }
        else if (hoveredSlot instanceof ToolMenu.PlateSlot plateSlot
                && plateSlot.getContainerSlot() != ToolData.getSettings(menu.getTool()).activePlate())
        {
            tooltip = new ArrayList<>(tooltip);
            tooltip.add(Component.translatable("gui.megatools.load_plate_hint",
                    ModKeyMappings.SWAP_TOOL.getTranslatedKeyMessage()).withStyle(ChatFormatting.GOLD));
        }
        return tooltip;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (settings != null)
        {
            // A click outside closes the popup without reaching the menu.
            if (settings.isInside(event.x(), event.y()))
                settings.mouseClicked(event, doubleClick);
            else
                closeSettings();
            return true;
        }
        // Clicking elsewhere confirms the rename.
        if (nameField.isFocused() && !nameField.isMouseOver(event.x(), event.y()))
        {
            commitRename();
            nameField.setFocused(false);
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if (settings != null)
        {
            settings.mouseReleased(event);
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy)
    {
        if (settings != null)
        {
            settings.mouseDragged(event, dx, dy);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY)
    {
        if (settings == null)
            return super.mouseScrolled(x, y, scrollX, scrollY);
        settings.mouseScrolled(x, y, scrollY);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        return settings != null || super.charTyped(event);
    }

    @Override
    public void removed()
    {
        commitRename(); // closing confirms the rename
        settings = null; // the menu closed under the popup: nothing is saved
        super.removed();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        if (settings != null)
        {
            // Draw the menu without hover state, then the popup above it.
            super.extractRenderState(graphics, -1, -1, partialTick);
            graphics.nextStratum();
            settings.extract(graphics, font, width, height, mouseX, mouseY, partialTick);
            return;
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick); // also queues the item tooltips

        // hints for empty special slots and the title
        if (hoveredSlot instanceof ToolMenu.LightSlot lightSlot && !lightSlot.hasItem())
        {
            graphics.setTooltipForNextFrame(font, Component.translatable("gui.megatools.light_slot"), mouseX, mouseY);
        }
        else if (hoveredSlot instanceof ToolMenu.SupportSlot supportSlot && !supportSlot.hasItem())
        {
            graphics.setTooltipForNextFrame(font, Component.translatable("gui.megatools.support_slot"), mouseX, mouseY);
        }
        else if (hoveredSlot instanceof ToolMenu.PlateSlot plateSlot && !plateSlot.hasItem())
        {
            boolean primary = plateSlot.getContainerSlot() == ToolData.PRIMARY;
            graphics.setTooltipForNextFrame(font, primary ? Component.translatable("gui.megatools.plate.primary")
                    : Component.translatable("gui.megatools.plate.secondary", ModKeyMappings.SWITCH_PLATE.getTranslatedKeyMessage()),
                    mouseX, mouseY);
        }
        else if (!nameField.isFocused() && nameField.isMouseOver(mouseX, mouseY))
        {
            graphics.setTooltipForNextFrame(font, Component.translatable("gui.megatools.rename_hint"), mouseX, mouseY);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        GuiLayout layout = menu.getLayout();

        drawPanel(graphics, x, y, imageWidth, imageHeight);
        graphics.fill(x + 6, y + 4, x + imageWidth - 6, y + 16, menu.getTier().accentColor());

        // with faded placeholders in empty special slots
        for (Slot slot : menu.slots)
        {
            drawSlot(graphics, x + slot.x - 1, y + slot.y - 1);
            if (!slot.hasItem())
            {
                if (slot instanceof ToolMenu.LightSlot)
                    drawGhostItem(graphics, lightPlaceholder, x + slot.x, y + slot.y);
                else if (slot instanceof ToolMenu.PlateSlot)
                    drawGhostItem(graphics, platePlaceholder, x + slot.x, y + slot.y);
                else if (slot instanceof ToolMenu.SupportSlot)
                    drawGhostItem(graphics, supportPlaceholder, x + slot.x, y + slot.y);
            }
        }

        // outline the loaded plate's slot
        if (menu.getTier().hasEnchantPlates())
        {
            int active = ToolData.getSettings(menu.getTool()).activePlate();
            int plateX = active == ToolData.PRIMARY ? layout.plate0X() : layout.plate1X();
            int plateY = active == ToolData.PRIMARY ? layout.plate0Y() : layout.plate1Y();
            graphics.outline(x + plateX - 2, y + plateY - 2, 20, 20, 0xFFE8B923);
        }
    }

    /** Draws the section labels; the title is the edit box. */
    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        GuiLayout layout = menu.getLayout();
        // hint where the Support Tool toggles would be
        if (menu.getTier().supportTools() && !lastSupport && !layout.icons())
        {
            int rowY = GuiLayout.TOP + GuiLayout.SUPPORT_ROW * GuiLayout.ROW;
            graphics.text(font, SUPPORT_HINT, layout.toggleX() + (layout.gridW() - font.width(SUPPORT_HINT)) / 2,
                    rowY + 4, HINT_COLOR, false);
        }
        if (layout.storageRows() > 0)
        {
            // Long translations are cut off before the Custom Rule button.
            String label = Component.translatable("gui.megatools.tool_storage").getString();
            if (font.width(label) > storageLabelRoom)
                label = font.plainSubstrByWidth(label, Math.max(0, storageLabelRoom - font.width("..."))) + "...";
            graphics.text(font, label, layout.storageLabelX(), layout.storageLabelY(), LABEL_COLOR, false);
        }
        graphics.text(font, playerInventoryTitle, layout.invLabelX(), layout.invLabelY(), LABEL_COLOR, false);
    }

    /** Vanilla's chest texture (176 x 222 on a 256 x 256 sheet), from which panels and slots are drawn. */
    private static final Identifier CONTAINER_TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int TEX_W = 176;
    private static final int TEX_H = 222;
    /** Border thickness, including the corners. */
    private static final int EDGE = 7;
    /** U of the plain strip under the top border. */
    private static final int PLAIN_U = EDGE;
    private static final int PLAIN_V = EDGE;
    private static final int PLAIN_W = TEX_W - 2 * EDGE;
    private static final int PLAIN_H = 10;
    /** U of the first slot, 18 x 18 with its frame. */
    private static final int SLOT_U = 7;
    private static final int SLOT_V = 17;

    /** Draws a panel of any size in the vanilla container style. */
    static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h)
    {
        int right = x + w - EDGE;
        int bottom = y + h - EDGE;
        // middle and edges, tiled
        for (int ty = y + EDGE; ty < bottom; ty += PLAIN_H)
        {
            int th = Math.min(PLAIN_H, bottom - ty);
            for (int tx = x + EDGE; tx < right; tx += PLAIN_W)
                g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, tx, ty, PLAIN_U, PLAIN_V, Math.min(PLAIN_W, right - tx), th, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, x, ty, 0, PLAIN_V, EDGE, th, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, right, ty, TEX_W - EDGE, PLAIN_V, EDGE, th, 256, 256);
        }
        for (int tx = x + EDGE; tx < right; tx += PLAIN_W)
        {
            int tw = Math.min(PLAIN_W, right - tx);
            g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, tx, y, PLAIN_U, 0, tw, EDGE, 256, 256);
            g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, tx, bottom, PLAIN_U, TEX_H - EDGE, tw, EDGE, 256, 256);
        }
        g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, x, y, 0, 0, EDGE, EDGE, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, right, y, TEX_W - EDGE, 0, EDGE, EDGE, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, x, bottom, 0, TEX_H - EDGE, EDGE, EDGE, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, right, bottom, TEX_W - EDGE, TEX_H - EDGE, EDGE, EDGE, 256, 256);
    }

    /** Draws an item with the slot background half-transparent over it, as a placeholder. */
    static void drawGhostItem(GuiGraphicsExtractor g, ItemStack stack, int x, int y)
    {
        g.fakeItem(stack, x, y);
        // drawn after the item, so it lands on top
        g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, x, y, SLOT_U + 1, SLOT_V + 1, 16, 16, 256, 256,
                ARGB.white(0.63F));
    }

    /** Draws an 18x18 slot like the vanilla chest's. */
    static void drawSlot(GuiGraphicsExtractor g, int x, int y)
    {
        g.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_TEXTURE, x, y, SLOT_U, SLOT_V, 18, 18, 256, 256);
    }
}
