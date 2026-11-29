package com.thevoos.megatools;

import com.thevoos.megatools.menu.MenuStyle;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

import java.util.Locale;

/** Common config ({@code config/megatools-common.toml}). */
public class Config
{
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final int HOLD_DELAY_MIN = 1;
    public static final int HOLD_DELAY_MAX = 200;

    /** Ticks between breaks while the attack button is held with a Mega Tool that has Delayed Break on. */
    public static final ModConfigSpec.IntValue MEGA_TOOL_HOLD_DELAY_TICKS = BUILDER
            .comment("Ticks between block breaks while holding left click with the Mega Tool (20 = 1 second).",
                     "Only applies while the tool's \"Delayed Break\" toggle is ON. Rapid individual clicks are never delayed.")
            .defineInRange("megaToolHoldDelayTicks", 10, HOLD_DELAY_MIN, HOLD_DELAY_MAX); // 0.5 seconds

    /** Whether the player's Mega Tools break hard blocks that no tool is right for in one hit; sent to the server. */
    public static final ModConfigSpec.BooleanValue MEGA_TOOL_ONE_HIT_HARD_BLOCKS = BUILDER
            .comment("Whether the Mega Tools break hard blocks that no tool is right for in one hit, such as reinforced deepslate,",
                     "trial spawners and vaults. false: they are mined like with an empty hand.",
                     "A setting of your own game: a server uses each player's own choice.")
            .define("megaToolOneHitHardBlocks", true);

    /** Server switch for the light blocks placed around players holding a tool with torches. */
    public static final ModConfigSpec.BooleanValue HELD_LIGHT = BUILDER
            .comment("Whether a held tool with torches in its torch slot lights the area around the player.",
                     "The light is an invisible block that moves with the player; every move is a light update for the",
                     "server and for nearby players. Large servers can switch it off here (read by the server).",
                     "Shader packs with handheld lighting still light the player's own surroundings.")
            .define("heldLight", true);

    /** Which tool menu the player uses; ASK lets them choose the next time a menu opens. */
    public static final ModConfigSpec.EnumValue<MenuStyle> MENU_STYLE = BUILDER
            .comment("Which tool menu to show: CLASSIC (wide, buttons with text) or ICONS (compact, buttons with item icons).",
                     "ASK shows both the next time a tool menu is opened and lets you pick one.",
                     "A setting of your own game: a server ignores it, every player picks their own.")
            .defineEnum("menuStyle", MenuStyle.ASK);

    /** How the Mega Tools are animated while mining and attacking. */
    public static final ModConfigSpec.EnumValue<MegaToolAnimation> MEGA_TOOL_ANIMATION = BUILDER
            .comment("How the Mega Tools are animated while mining and attacking, with the 3D model and with the flat textures.",
                     "POKE: the tool turns forward and pokes the block. VANILLA: the normal swing of every other tool.",
                     "A setting of your own game: a server ignores it, every player picks their own.")
            .defineEnum("megaToolAnimation", MegaToolAnimation.POKE);

    /** Whether a tool's slot shows its loaded Enchantment Plate. */
    public static final ModConfigSpec.BooleanValue PLATE_INDICATOR = BUILDER
            .comment("Whether a tool's slot (hotbar and inventories) shows its loaded Enchantment Plate at the bottom right:",
                     "the first letter of the plate's name if it was renamed, otherwise 1 or 2.",
                     "A setting of your own game: a server ignores it, every player picks their own.")
            .define("plateIndicator", true);

    /** Values of {@link #MEGA_TOOL_ANIMATION}. */
    public enum MegaToolAnimation implements TranslatableEnum
    {
        /** The tool turns forward and pokes the block. */
        POKE,
        /** The vanilla tool swing. */
        VANILLA;

        @Override
        public Component getTranslatedName()
        {
            return Component.translatable("megatools.mega_tool_animation." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Returns whether the poke animation is selected. */
    public static boolean pokeAnimation()
    {
        return MEGA_TOOL_ANIMATION.get() == MegaToolAnimation.POKE;
    }

    static final ModConfigSpec SPEC = BUILDER.build();
}
