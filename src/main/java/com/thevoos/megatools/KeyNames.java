package com.thevoos.megatools;

/**
 * Key binding names, which are also their translation keys. Kept in common code so tooltips can show
 * the current binding with {@code Component.keybind}. The key mappings are in {@code ModKeyMappings}.
 */
public final class KeyNames
{
    public static final String OPEN_GUI = "key.megatools.open_gui";
    public static final String SWITCH_PLATE = "key.megatools.switch_plate";
    public static final String SWAP_TOOL = "key.megatools.swap_tool";
    public static final String SWAP_LAST = "key.megatools.swap_last";
    /** Prefix of the ability toggle key names; followed by an entry of {@code AbilityToggles.NAMES}. */
    public static final String TOGGLE_PREFIX = "key.megatools.toggle.";

    private KeyNames() {}
}
