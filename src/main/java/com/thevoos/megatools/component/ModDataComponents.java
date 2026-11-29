package com.thevoos.megatools.component;

import com.thevoos.megatools.MegaTools;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Data component types stored on the mod's item stacks. */
public final class ModDataComponents
{
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MegaTools.MODID);

    /** Ability toggles and the loaded enchantment plate. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ToolSettings>> TOOL_SETTINGS =
            COMPONENTS.register("tool_settings", () -> DataComponentType.<ToolSettings>builder()
                    .persistent(ToolSettings.CODEC)
                    .networkSynchronized(ToolSettings.STREAM_CODEC)
                    .build());

    /** Tool storage contents. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> TOOL_STORAGE =
            COMPONENTS.register("tool_storage", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(LenientContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** The two enchantment plate slots: index 0 is primary, 1 is secondary. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> ENCHANTMENT_PLATES =
            COMPONENTS.register("enchantment_plates", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(LenientContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** The Support Tool slot; a Support Tool in it enables the shears, brush and flint and steel abilities. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> SUPPORT_TOOL =
            COMPONENTS.register("support_tool", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(LenientContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** The torches in the torch slot (up to 256). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<StoredTorches>> TORCHES =
            COMPONENTS.register("torches", () -> DataComponentType.<StoredTorches>builder()
                    .persistent(StoredTorches.CODEC)
                    .networkSynchronized(StoredTorches.STREAM_CODEC)
                    .build());

    /** Legacy single-item light slot, kept so old tools load; migrated by {@code MultiToolItem#inventoryTick}. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> TOOL_LIGHT =
            COMPONENTS.register("tool_light", () -> DataComponentType.<ItemContainerContents>builder()
                    .persistent(LenientContents.CODEC)
                    .networkSynchronized(ItemContainerContents.STREAM_CODEC)
                    .build());

    /** The stored tool this tool last swapped to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LastSwap>> LAST_SWAP =
            COMPONENTS.register("last_swap", () -> DataComponentType.<LastSwap>builder()
                    .persistent(LastSwap.CODEC)
                    .networkSynchronized(LastSwap.STREAM_CODEC)
                    .build());

    /** Custom swap rules: which blocks pre-select which stored tool. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SwapRules>> SWAP_RULES =
            COMPONENTS.register("swap_rules", () -> DataComponentType.<SwapRules>builder()
                    .persistent(SwapRules.CODEC)
                    .networkSynchronized(SwapRules.STREAM_CODEC)
                    .build());

    /**
     * Default rules already copied into {@link #SWAP_RULES}, so a default the player removed isn't added again.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SwapRules>> APPLIED_DEFAULT_RULES =
            COMPONENTS.register("applied_default_rules", () -> DataComponentType.<SwapRules>builder()
                    .persistent(SwapRules.APPLIED_CODEC)
                    .networkSynchronized(SwapRules.APPLIED_STREAM_CODEC)
                    .build());

    /** Set on a tool swapped out of storage; holds the tool to restore. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SwapOrigin>> SWAP_ORIGIN =
            COMPONENTS.register("swap_origin", () -> DataComponentType.<SwapOrigin>builder()
                    .persistent(SwapOrigin.CODEC)
                    .networkSynchronized(SwapOrigin.STREAM_CODEC)
                    .build());

    private ModDataComponents() {}

    public static void register(IEventBus eventBus)
    {
        COMPONENTS.register(eventBus);
    }
}
