package com.thevoos.megatools;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.file.Path;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/**
 * Tool stats ({@code config/megatools-startup.toml}). Read in the mod constructor because the values are
 * baked into the items at registration, before common configs load. Changes need a restart, and the file
 * is not synced, so clients and server must use the same file.
 *
 * <p>{@code miningSpeedMultiplier} is relative to the matching vanilla tier (stone 4.0, iron 6.0, diamond
 * 8.0, netherite 9.0). The Mega Tools always break instantly and have no mining speed. {@code attackSpeed}
 * is attacks per second.
 */
public final class StartupConfig
{
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    /** Current file format version; {@link #update()} migrates older files. */
    private static final int VERSION = 3;
    private static final double OLD_MEGA_TOOL_DAMAGE = 22.0;
    private static final double OLD_MEGA_TOOL_SPEED = 3.0;
    private static final double OLD_NETHERITE_PAXEL_SPEED = 2.5;

    public static final ForgeConfigSpec.IntValue CONFIG_VERSION = BUILDER
            .comment("Format of this file, used to update it after a Mega Tools update. Don't change it.")
            .defineInRange("configVersion", 1, 1, Integer.MAX_VALUE);

    //                                                     section         name             damage atk/s durability has mining speed
    public static final ToolValues STONE_PAXEL   = new ToolValues(BUILDER, "stone_paxel",   "Stone Paxel",   10.0, 1.6,  655,  true);
    public static final ToolValues IRON_PAXEL    = new ToolValues(BUILDER, "iron_paxel",    "Iron Paxel",    14.0, 2.0,  1616, true);
    public static final ToolValues DIAMOND_PAXEL = new ToolValues(BUILDER, "diamond_paxel", "Diamond Paxel", 18.0, 2.5,  8171, true);
    public static final ToolValues NETHERITE_PAXEL = new ToolValues(BUILDER, "netherite_paxel", "Netherite Paxel", 22.0, 3.0, 10155, true);
    public static final ToolValues MEGA_TOOL     = new ToolValues(BUILDER, "mega_tool",     "Mega Tool",     28.0, 3.5,  0,    false);
    // Allthemodium Mega Tool tiers; only used when Allthemodium is installed.
    public static final ToolValues MEGA_TOOL_ALLTHEMODIUM = new ToolValues(BUILDER, "mega_tool_allthemodium",
            "Mega Tool - Allthemodium (only with the Allthemodium mod)", 38.0, 3.5, 0, false);
    public static final ToolValues MEGA_TOOL_VIBRANIUM = new ToolValues(BUILDER, "mega_tool_vibranium",
            "Mega Tool - Vibranium (only with the Allthemodium mod)", 48.0, 3.5, 0, false);
    public static final ToolValues MEGA_TOOL_UNOBTAINIUM = new ToolValues(BUILDER, "mega_tool_unobtainium",
            "Mega Tool - Unobtainium (only with the Allthemodium mod)", 60.0, 3.5, 0, false);

    /** Every tool in a fixed order, used by {@code ToolStatsPayload} to compare server and client values. */
    public static final List<ToolValues> ALL = List.of(STONE_PAXEL, IRON_PAXEL, DIAMOND_PAXEL, NETHERITE_PAXEL,
            MEGA_TOOL, MEGA_TOOL_ALLTHEMODIUM, MEGA_TOOL_VIBRANIUM, MEGA_TOOL_UNOBTAINIUM);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    public static final String FILE_NAME = MegaTools.MODID + "-startup.toml";

    /** Reads the file, creating it with defaults and correcting invalid or missing values. */
    static void load()
    {
        Path path = FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
        CommentedFileConfig file = CommentedFileConfig.builder(path)
                .sync()
                .preserveInsertionOrder()
                .onFileNotFound(FileNotFoundAction.CREATE_EMPTY)
                .writingMode(WritingMode.REPLACE)
                .build();
        try
        {
            file.load();
        }
        catch (ParsingException e)
        {
            throw new IllegalStateException("config/" + FILE_NAME + " is not a valid TOML file. Fix or delete it. " + e.getMessage(), e);
        }
        SPEC.setConfig(file); // saves the file if values or comments were filled in
        file.save();
        update(); // raises outdated default values
    }

    private StartupConfig() {}

    /**
     * Migrates an older file: values still at an outdated default are raised to the current default; values
     * that were changed are kept.
     */
    private static void update()
    {
        int version = CONFIG_VERSION.get();
        if (version >= VERSION)
            return;
        if (version < 2)
            raiseOldDefault(MEGA_TOOL.attackDamage, OLD_MEGA_TOOL_DAMAGE, "Mega Tool attack damage");
        raiseOldDefault(NETHERITE_PAXEL.attackSpeed, OLD_NETHERITE_PAXEL_SPEED, "Netherite Paxel attack speed");
        for (ToolValues mega : List.of(MEGA_TOOL, MEGA_TOOL_ALLTHEMODIUM, MEGA_TOOL_VIBRANIUM, MEGA_TOOL_UNOBTAINIUM))
            raiseOldDefault(mega.attackSpeed, OLD_MEGA_TOOL_SPEED, "attack speed of " + mega.name);
        CONFIG_VERSION.set(VERSION);
        SPEC.save();
    }

    private static void raiseOldDefault(ForgeConfigSpec.DoubleValue value, double oldDefault, String what)
    {
        if (value.get() != oldDefault)
            return;
        value.set(value.getDefault());
        MegaTools.LOGGER.info("megatools-startup.toml: {} raised from {} to {} (new default)", what, oldDefault, value.getDefault());
    }

    /** The stats of one tool, stored in its own config section. */
    public static final class ToolValues
    {
        public static final double DEFAULT_SPEED_MULTIPLIER = 1.2;

        /** Config section name. */
        public final String name;
        public final ForgeConfigSpec.DoubleValue attackDamage;
        public final ForgeConfigSpec.DoubleValue attackSpeed;
        public final ForgeConfigSpec.IntValue durability;
        /** Mining speed multiplier; null for the Mega Tools, which always mine instantly. */
        public final ForgeConfigSpec.DoubleValue miningSpeedMultiplier;

        private ToolValues(ForgeConfigSpec.Builder builder, String section, String displayName,
                           double defaultDamage, double defaultAttackSpeed, int defaultDurability, boolean hasSpeed)
        {
            this.name = section;
            builder.comment(displayName + " stats (restart required after changes)").push(section);

            attackDamage = builder
                    .comment("Total attack damage, as shown in the tooltip.")
                    .defineInRange("attackDamage", defaultDamage, 1.0, 10_000.0);

            attackSpeed = builder
                    .comment("Attacks per second, as shown in the tooltip. 1.6 = sword speed,",
                             "0.8 = slow like an axe, 4.0 = no cooldown (like an empty hand).")
                    .defineInRange("attackSpeed", defaultAttackSpeed, 0.1, 20.0);

            if (hasSpeed)
            {
                durability = builder
                        .comment("Maximum durability. Default = combined durability of the vanilla tools it replaces.")
                        .defineInRange("durability", defaultDurability, 1, 1_000_000);
                miningSpeedMultiplier = builder
                        .comment("Mining speed relative to the vanilla tool of the same tier.",
                                 "1.2 = 20% faster (default), 0.5 = half as fast, 2.0 = twice as fast, 0 = cannot mine.")
                        .defineInRange("miningSpeedMultiplier", DEFAULT_SPEED_MULTIPLIER, 0.0, 2.0);
            }
            else
            {
                durability = builder
                        .comment("Maximum durability. 0 = unbreakable (default).")
                        .defineInRange("durability", defaultDurability, 0, 1_000_000);
                miningSpeedMultiplier = null;
            }

            builder.pop();
        }
    }
}
