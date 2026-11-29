package com.thevoos.megatools.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.thevoos.megatools.KeyNames;
import com.thevoos.megatools.tool.AbilityToggles;
import com.thevoos.megatools.MegaTools;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/**
 * Key bindings: four on the same key distinguished by modifiers, plus one unbound binding per ability
 * toggle.
 */
public final class ModKeyMappings
{
    /** Key binding category, shown as "Mega Tools". */
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(MegaTools.id("megatools"));

    /** Ctrl + R: open the tool GUI. */
    public static final KeyMapping OPEN_GUI = new KeyMapping(KeyNames.OPEN_GUI,
            KeyConflictContext.IN_GAME, KeyModifier.CONTROL, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    /** Alt + R: load the other enchantment plate. */
    public static final KeyMapping SWITCH_PLATE = new KeyMapping(KeyNames.SWITCH_PLATE,
            KeyConflictContext.IN_GAME, KeyModifier.ALT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    /** R: swap to the pre-selected stored tool, or back. */
    public static final KeyMapping SWAP_TOOL = new KeyMapping(KeyNames.SWAP_TOOL,
            KeyConflictContext.IN_GAME, KeyModifier.NONE, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    /** Shift + R: swap to the last stored tool swapped to. */
    public static final KeyMapping SWAP_LAST = new KeyMapping(KeyNames.SWAP_LAST,
            KeyConflictContext.IN_GAME, KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY);

    /** Ability toggle bindings, indexed by {@code ToolSettings} bit; unbound by default. */
    public static final KeyMapping[] TOGGLES = createToggles();

    private ModKeyMappings() {}

    private static KeyMapping[] createToggles()
    {
        KeyMapping[] keys = new KeyMapping[AbilityToggles.NAMES.length];
        for (int i = 0; i < keys.length; i++)
            keys[i] = new KeyMapping(KeyNames.TOGGLE_PREFIX + AbilityToggles.NAMES[i], KeyConflictContext.IN_GAME,
                    KeyModifier.NONE, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, CATEGORY);
        return keys;
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event)
    {
        event.registerCategory(CATEGORY);
        event.register(OPEN_GUI);
        event.register(SWITCH_PLATE);
        event.register(SWAP_TOOL);
        event.register(SWAP_LAST);
        for (KeyMapping toggle : TOGGLES)
            event.register(toggle);
    }

    /** Returns whether the binding's modifier is held, so plain R isn't counted for the modifier variants. */
    public static boolean modifierMatches(KeyMapping mapping)
    {
        KeyModifier modifier = mapping.getKeyModifier();
        if (modifier == KeyModifier.NONE)
            return !Minecraft.getInstance().hasControlDown() && !Minecraft.getInstance().hasShiftDown() && !Minecraft.getInstance().hasAltDown();
        return modifier.isActive(mapping.getKeyConflictContext());
    }

    /**
     * Returns whether a toggle binding's modifier is held. A binding without a modifier matches whatever is
     * held, so it works while sneaking or sprinting.
     */
    public static boolean toggleModifierMatches(KeyMapping mapping)
    {
        KeyModifier modifier = mapping.getKeyModifier();
        return modifier == KeyModifier.NONE || modifier.isActive(mapping.getKeyConflictContext());
    }
}
