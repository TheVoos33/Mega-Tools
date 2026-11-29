package com.thevoos.megatools.items;

import com.thevoos.megatools.StartupConfig;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

/**
 * Features of each tool tier. Attack damage, attack speed, durability and mining speed come from
 * {@code StartupConfig} when the item is registered. The Allthemodium Mega Tool tiers exist only when
 * Allthemodium is installed and differ in attack damage and which blocks they are the right tool for.
 */
public enum ToolTier
{
    //      config section               vanilla speed storage support plates incorrect-for-drops tag             GUI accent   repair item
    STONE  (StartupConfig.STONE_PAXEL,   4.0F,  0,      true,   true,  BlockTags.INCORRECT_FOR_STONE_TOOL,     0xFF5E5E5E, () -> Ingredient.of(ItemTags.STONE_TOOL_MATERIALS)),
    IRON   (StartupConfig.IRON_PAXEL,    6.0F,  9,      true,   true,  BlockTags.INCORRECT_FOR_IRON_TOOL,      0xFF6B7782, () -> Ingredient.of(Items.IRON_INGOT)),
    DIAMOND(StartupConfig.DIAMOND_PAXEL, 8.0F,  18,     true,   true,  BlockTags.INCORRECT_FOR_DIAMOND_TOOL,   0xFF1D8A86, () -> Ingredient.of(Items.DIAMOND)),
    NETHERITE(StartupConfig.NETHERITE_PAXEL, 9.0F, 27,  true,   true,  BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 0xFF4A3B3D, () -> Ingredient.of(Items.NETHERITE_INGOT)),
    MEGA   (StartupConfig.MEGA_TOOL,     12.0F, 36,     true,   true,  BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 0xFF3E2050, () -> Ingredient.EMPTY),
    MEGA_ALLTHEMODIUM(StartupConfig.MEGA_TOOL_ALLTHEMODIUM, 12.0F, 36, true, true, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 0xFF9A4A1C, () -> Ingredient.EMPTY),
    MEGA_VIBRANIUM   (StartupConfig.MEGA_TOOL_VIBRANIUM,    12.0F, 36, true, true, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 0xFF116165, () -> Ingredient.EMPTY),
    MEGA_UNOBTAINIUM (StartupConfig.MEGA_TOOL_UNOBTAINIUM,  12.0F, 36, true, true, BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 0xFF422992, () -> Ingredient.EMPTY);

    private final StartupConfig.ToolValues config;
    private final float vanillaSpeed;
    private final int storageSlots;
    private final boolean supportTools;
    private final boolean enchantPlates;
    private final TagKey<Block> incorrectBlocksForDrops;
    private final int accentColor;
    private final Supplier<Ingredient> repairIngredient;

    ToolTier(StartupConfig.ToolValues config, float vanillaSpeed, int storageSlots,
             boolean supportTools, boolean enchantPlates, TagKey<Block> incorrectBlocksForDrops,
             int accentColor, Supplier<Ingredient> repairIngredient)
    {
        this.config = config;
        this.vanillaSpeed = vanillaSpeed;
        this.storageSlots = storageSlots;
        this.supportTools = supportTools;
        this.enchantPlates = enchantPlates;
        this.incorrectBlocksForDrops = incorrectBlocksForDrops;
        this.accentColor = accentColor;
        this.repairIngredient = repairIngredient;
    }

    // Config values; available from item registration onwards.

    /** Returns the maximum durability; 0 means unbreakable. */
    public int durability() { return config.durability.get(); }

    /** Returns the vanilla tier speed multiplied by the configured multiplier. */
    public float miningSpeed()
    {
        double multiplier = config.miningSpeedMultiplier != null
                ? config.miningSpeedMultiplier.get()
                : StartupConfig.ToolValues.DEFAULT_SPEED_MULTIPLIER;
        return (float) (vanillaSpeed * multiplier);
    }

    /** Returns the total attack damage. */
    public float attackDamage() { return config.attackDamage.get().floatValue(); }

    /** Returns the attacks per second. */
    public float attackSpeed() { return config.attackSpeed.get().floatValue(); }

    public int storageSlots() { return storageSlots; }
    /** Returns whether the tier has a Support Tool slot. */
    public boolean supportTools() { return supportTools; }
    /** Returns whether the tier has enchantment plate slots. */
    public boolean hasEnchantPlates() { return enchantPlates; }
    /**
     * Returns whether this tier has the toggle for {@code ToolSettings} bit {@code bit}. Shear, Brush and
     * Ignite need a Support Tool slot; Delayed Break is Mega Tool only.
     */
    public boolean hasToggle(int bit)
    {
        return switch (bit)
        {
            case 0, 1, 2, 7, 8, 9, 10 -> true;
            case 3, 4, 5 -> supportTools;
            case 6 -> isMega();
            default -> false;
        };
    }

    /** Returns the number of toggle button rows in the tool menu. */
    public int toggleRows() { return 1 + (supportTools ? 2 : 1) + 1; }
    /** Returns whether the tier can auto-swap, which needs tool storage. */
    public boolean hasAutoSwap() { return storageSlots > 0; }
    public TagKey<Block> incorrectBlocksForDrops() { return incorrectBlocksForDrops; }
    /** Returns the tool menu's title bar colour. */
    public int accentColor() { return accentColor; }
    public Ingredient repairIngredient() { return repairIngredient.get(); }
    /** Returns whether this is a Mega Tool tier. */
    public boolean isMega()
    {
        return this == MEGA || this == MEGA_ALLTHEMODIUM || this == MEGA_VIBRANIUM || this == MEGA_UNOBTAINIUM;
    }

    /**
     * Returns whether this Mega Tool tier is too weak for the block (the {@code needs_*_mega_tool} tags, which
     * follow Allthemodium's tool tier tags). Always false for paxels.
     */
    public boolean tooWeakFor(BlockState state)
    {
        return switch (this)
        {
            case MEGA -> state.is(ModTags.NEEDS_ALLTHEMODIUM_MEGA_TOOL);
            case MEGA_ALLTHEMODIUM -> state.is(ModTags.NEEDS_VIBRANIUM_MEGA_TOOL);
            case MEGA_VIBRANIUM -> state.is(ModTags.NEEDS_UNOBTAINIUM_MEGA_TOOL);
            default -> false;
        };
    }
}
