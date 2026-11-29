package com.thevoos.megatools.component;

/** The mod's item stack data, each saved in the item's NBT through {@link ModComponent}. */
public final class ModDataComponents
{
    /** Ability toggles and the loaded enchantment plate. */
    public static final ModComponent<ToolSettings> TOOL_SETTINGS = new ModComponent<>("tool_settings", ToolSettings.CODEC);

    /** Tool storage contents. */
    public static final ModComponent<ItemContainerContents> TOOL_STORAGE = new ModComponent<>("tool_storage", LenientContents.CODEC);

    /** The two enchantment plate slots: index 0 is primary, 1 is secondary. */
    public static final ModComponent<ItemContainerContents> ENCHANTMENT_PLATES = new ModComponent<>("enchantment_plates", LenientContents.CODEC);

    /** The Support Tool slot; a Support Tool in it enables the shears, brush and flint and steel abilities. */
    public static final ModComponent<ItemContainerContents> SUPPORT_TOOL = new ModComponent<>("support_tool", LenientContents.CODEC);

    /** The torches in the torch slot (up to 256). */
    public static final ModComponent<StoredTorches> TORCHES = new ModComponent<>("torches", StoredTorches.CODEC);

    /** Legacy single-item light slot, kept so old tools load; migrated by {@code MultiToolItem#inventoryTick}. */
    public static final ModComponent<ItemContainerContents> TOOL_LIGHT = new ModComponent<>("tool_light", LenientContents.CODEC);

    /** The stored tool this tool last swapped to. */
    public static final ModComponent<LastSwap> LAST_SWAP = new ModComponent<>("last_swap", LastSwap.CODEC);

    /** Custom swap rules: which blocks pre-select which stored tool. */
    public static final ModComponent<SwapRules> SWAP_RULES = new ModComponent<>("swap_rules", SwapRules.CODEC);

    /**
     * Default rules already copied into {@link #SWAP_RULES}, so a default the player removed isn't added again.
     */
    public static final ModComponent<SwapRules> APPLIED_DEFAULT_RULES = new ModComponent<>("applied_default_rules", SwapRules.APPLIED_CODEC);

    /** Set on a tool swapped out of storage; holds the tool to restore. */
    public static final ModComponent<SwapOrigin> SWAP_ORIGIN = new ModComponent<>("swap_origin", SwapOrigin.CODEC);

    private ModDataComponents() {}
}
