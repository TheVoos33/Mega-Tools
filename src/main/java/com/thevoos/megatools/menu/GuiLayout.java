package com.thevoos.megatools.menu;

import com.thevoos.megatools.items.ToolTier;

/**
 * Pixel layout of the tool menu, shared by {@code ToolMenu} (slot positions) and {@code ToolScreen}
 * (drawing). Computed per tier. Classic layout:
 *
 * <pre>
 *   [ tool name                                   ]
 *          [  Break   ] [  Attack  ]
 *          [Strip ] [Path  ] [Till  ]
 *   [Supp] [Shear ] [Brush ] [Ignite] [Plate 1]
 *   [Torc] [Delayed Br] [Place Torch] [Plate 2]
 *   [ok]   light toggle under the torch slot
 *          Tool Storage (9 per row)
 *          Inventory and hotbar
 * </pre>
 *
 * Buttons are sized to their labels and the menu is at least 176 wide; wider content is centred. The
 * server uses default label widths, which is fine because it never uses pixel positions.
 *
 * <p>The icon layout ({@link #ofIcons}) is chest wide with 18x18 icon buttons on the inventory's columns.
 * Coordinates are relative to the menu's top-left corner; slot coordinates are the 16x16 item position.
 */
public record GuiLayout(boolean icons, int width, int toggleRows, int toggleX, int toggleW, int lastRowToggleW, int halfToggleW, int gridW,
                        int plate0X, int plate0Y, int plate1X, int plate1Y, int lightX, int lightY, int supportX, int supportY,
                        int storageX, int storageLabelY, int storageY, int storageRows,
                        int storageLabelX, int invLabelX, int invX, int invLabelY, int invY, int hotbarY, int height)
{
    public static final int MIN_WIDTH = 176;
    /** Storage columns; matches the inventory so the columns line up. */
    public static final int STORAGE_COLUMNS = 9;
    public static final int TOGGLE_GAP = 2;
    public static final int TOP = 18;
    public static final int ROW = 18;
    /** First row of the three-wide toggle grid; row 0 holds Break and Attack. */
    public static final int GRID_ROW = 1;
    /** Row of the Support Tool toggles. */
    public static final int SUPPORT_ROW = GRID_ROW + 1;
    /** Distance from the panel edge to a side slot's frame. */
    private static final int SIDE_MARGIN = 7;
    /** Item x of the slot column left of the buttons. */
    private static final int SLOT_COLUMN_X = SIDE_MARGIN + 1;
    /** Gap between a side slot's frame and the buttons. */
    private static final int SLOT_BUTTON_GAP = 3;
    /** X of the first button column. */
    private static final int TOGGLE_X = SIDE_MARGIN + 18 + SLOT_BUTTON_GAP;
    private static final int MIN_TOGGLE_W = 44;
    /** Horizontal padding around a button label. */
    private static final int LABEL_PADDING = 8;

    // Icon layout: 18x18 cells on the inventory's columns.
    /** Frame x of icon column 0, aligned with the inventory's first slot. */
    public static final int ICON_X = 7;
    /** Frame y of the first icon row. */
    public static final int ICON_ROW_0 = 19;
    public static final int ICON_ROW_1 = ICON_ROW_0 + 18 + 2;
    /** First column of the 2x2 slot block on the right: plates on top, torches and Support Tool below. */
    private static final int ICON_SLOT_COLUMN = 7;

    /** Returns the icon layout. */
    public static GuiLayout ofIcons(ToolTier tier)
    {
        int leftX = ICON_X + ICON_SLOT_COLUMN * 18 + 1;
        int rightX = leftX + 18;
        int row0 = ICON_ROW_0 + 1;
        int row1 = ICON_ROW_1 + 1;
        int afterTop = row1 + 17 + 10 + 4;                // slot, light button and spacing

        int storageRows = (tier.storageSlots() + STORAGE_COLUMNS - 1) / STORAGE_COLUMNS;
        int storageLabelY = afterTop;
        int storageY = storageLabelY + 10;
        int cursor = storageRows > 0 ? storageY + storageRows * 18 + 4 : afterTop;
        int invLabelY = cursor;
        int invY = cursor + 10;
        int hotbarY = invY + 3 * 18 + 4;
        int height = hotbarY + 18 + 6;
        int invX = ICON_X + 1;
        return new GuiLayout(true, MIN_WIDTH, 2, 0, 0, 0, 0, 0,
                leftX, row0, rightX, row0, leftX, row1, rightX, row1,
                invX, storageLabelY, storageY, storageRows,
                invX, invX, invX, invLabelY, invY, hotbarY, height);
    }

    /** Returns the classic layout with default label widths. */
    public static GuiLayout of(ToolTier tier)
    {
        return of(tier, 0, 0, 0, 0);
    }

    /**
     * Returns the classic layout.
     *
     * @param gridLabelW    widest label of the toggle grid, in pixels
     * @param lastRowLabelW widest label of the last row (Delayed Break, Place Torch)
     * @param rowTextW      widest text drawn across a grid row
     * @param topRowLabelW  widest label of the first row (Break, Attack)
     */
    public static GuiLayout of(ToolTier tier, int gridLabelW, int lastRowLabelW, int rowTextW, int topRowLabelW)
    {
        int lastRowCount = tier.hasToggle(6) ? 2 : 1;
        int cellW = Math.max(MIN_TOGGLE_W, gridLabelW + LABEL_PADDING);
        int lastRowNeeded = lastRowCount * (lastRowLabelW + LABEL_PADDING) + (lastRowCount - 1) * TOGGLE_GAP;
        int topRowNeeded = 2 * (topRowLabelW + LABEL_PADDING) + TOGGLE_GAP;
        int gridW = Math.max(Math.max(3 * cellW + 2 * TOGGLE_GAP, Math.max(lastRowNeeded, topRowNeeded)), rowTextW + LABEL_PADDING);
        cellW = (gridW - 2 * TOGGLE_GAP + 2) / 3; // widen the cells so both rows end at the same x
        // Two buttons split (grid - gap) evenly only if cellW is even.
        if (cellW % 2 != 0)
            cellW++;
        gridW = 3 * cellW + 2 * TOGGLE_GAP;
        int halfToggleW = (gridW - TOGGLE_GAP) / 2;
        int lastRowToggleW = lastRowCount == 2 ? halfToggleW : gridW;

        int gridEnd = TOGGLE_X + gridW;
        int contentW = tier.hasEnchantPlates()
                ? gridEnd + SLOT_BUTTON_GAP + 18 + SIDE_MARGIN
                : gridEnd + SIDE_MARGIN;
        int width = Math.max(MIN_WIDTH, contentW);
        int topShift = (width - contentW) / 2;
        int toggleX = TOGGLE_X + topShift;
        int slotColumnX = SLOT_COLUMN_X + topShift;
        int plateX = toggleX + gridW + SLOT_BUTTON_GAP + 1;
        int offset = (width - MIN_WIDTH) / 2;

        int toggleRows = tier.toggleRows();
        int afterToggles = TOP + toggleRows * ROW + 2;
        int lightY = TOP + (toggleRows - 1) * ROW;
        int supportY = TOP + SUPPORT_ROW * ROW;

        int storageRows = (tier.storageSlots() + STORAGE_COLUMNS - 1) / STORAGE_COLUMNS;
        int storageLabelY = afterToggles;
        int storageY = storageLabelY + 10;
        int cursor = storageRows > 0 ? storageY + storageRows * 18 + 4 : afterToggles;

        int invLabelY = cursor;
        int invY = cursor + 10;
        int hotbarY = invY + 3 * 18 + 4;
        int height = hotbarY + 18 + 6;

        int invX = offset + 8;
        int storageX = invX;
        // The first label shares its row with the light button; keep it from overlapping.
        int firstLabelX = Math.max(invX, toggleX);
        int storageLabelX = firstLabelX;
        int invLabelX = storageRows > 0 ? invX : firstLabelX;
        return new GuiLayout(false, width, toggleRows, toggleX, cellW, lastRowToggleW, halfToggleW, gridW,
                plateX, supportY, plateX, lightY, slotColumnX, lightY, slotColumnX, supportY,
                storageX, storageLabelY, storageY, storageRows,
                storageLabelX, invLabelX, invX, invLabelY, invY, hotbarY, height);
    }
}
